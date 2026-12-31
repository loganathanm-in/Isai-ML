package com.music.bitchord.car

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.download.Downloads
import com.music.bitchord.playback.playSongs
import com.music.bitchord.playback.rememberMediaController
import com.music.bitchord.playback.rememberPlayerState
import com.music.bitchord.ui.theme.BitChordTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dedicated Landscape Car Head-Unit Activity for Isai ML Car Edition.
 * Optimized for myTVS Smart Track Edition AP-92 (4GB RAM / 64GB ROM, 2.5D Gorilla Glass).
 *
 * - Offline at cold launch -> lands straight in My Downloads.
 * - Online at cold launch  -> lands on Tamil 80s / 90s / 2000s Classics Home.
 * - Reuses PlaybackService (Media3 ExoPlayer) for crystal-clear audio, Steering Wheel
 *   Controls (SWC), and automatic Google Maps turn-by-turn audio ducking.
 */
class CarMainActivity : AppCompatActivity() {

    private var permissionCallback: ((Boolean) -> Unit)? = null

    private val permissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true ||
            HelloMLVoiceService.hasMicPermission(this)
        permissionCallback?.invoke(micGranted)
        if (micGranted && CarPreferences.alwaysListen.value) {
            HelloMLVoiceService.start(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CarPreferences.init(this)
        AppSettings.setAutoplay(true)

        // Keep screen smoothly awake while Car Dashboard is open in front of Dad!
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideSystemBarsTemporarily()

        requestCarPermissionsIfNeeded()

        setContent {
            val scope = rememberCoroutineScope()
            val controller = rememberMediaController()
            val playerState = rememberPlayerState(controller)

            val savedMap by Downloads.saved.collectAsState()
            val activeDownloads by Downloads.active.collectAsState()
            val voiceStatus by CarVoiceStateBus.status.collectAsState()

            val wakePhrase by CarPreferences.wakePhrase.collectAsState()
            val alwaysListen by CarPreferences.alwaysListen.collectAsState()
            val ttsReply by CarPreferences.ttsReply.collectAsState()
            val autoOffline by CarPreferences.autoOfflineDownloads.collectAsState()
            val duckForVoice by CarPreferences.duckForVoice.collectAsState()
            val leftStripPadDp by CarPreferences.leftStripPadDp.collectAsState()

            var hasMicPermission by remember {
                mutableStateOf(HelloMLVoiceService.hasMicPermission(this@CarMainActivity))
            }
            var isOnline by remember {
                mutableStateOf(HelloMLVoiceService.isOnlineNow(this@CarMainActivity))
            }

            // Smart launch routing: Offline -> My Downloads directly! Online -> Tamil Home!
            var activeTab by remember {
                mutableStateOf(
                    if (!isOnline && autoOffline) CarTab.DOWNLOADS else CarTab.HOME,
                )
            }

            val shelves = remember { mutableStateMapOf<String, List<Song>>() }
            var shelvesLoading by remember { mutableStateOf(false) }
            var downloads by remember { mutableStateOf<List<Song>>(emptyList()) }

            var searchQuery by remember { mutableStateOf("") }
            var searchResults by remember { mutableStateOf<List<Song>>(emptyList()) }
            var searchLoading by remember { mutableStateOf(false) }

            fun loadDownloads() {
                scope.launch {
                    downloads = withContext(Dispatchers.IO) {
                        val dl = runCatching { LocalMediaRepository.getDownloadedSongs(this@CarMainActivity) }
                            .getOrDefault(emptyList())
                        val local = runCatching { LocalMediaRepository.getLocalMusic(this@CarMainActivity) }
                            .getOrDefault(emptyList())
                        (dl + local).distinctBy { it.localUri ?: it.videoId }
                    }
                }
            }

            fun loadTamilShelves() {
                if (!HelloMLVoiceService.isOnlineNow(this@CarMainActivity)) return
                scope.launch {
                    shelvesLoading = true
                    coroutineScope {
                        CarTamilCatalog.SHELVES.map { spec ->
                            async(Dispatchers.IO) {
                                val page = YtMusicRepository.searchPage(
                                    spec.query,
                                    SearchFilter.SONGS,
                                    anonymous = true,
                                ).getOrNull()
                                val raw = page?.rows.orEmpty().mapNotNull { row ->
                                    when (row) {
                                        is SearchResult.TopTrack -> row.song
                                        is SearchResult.Track -> row.song
                                        is SearchResult.Browse -> null
                                    }
                                }
                                spec.id to CarTamilCatalog.filterTamilOnly(raw).take(16)
                            }
                        }.awaitAll().forEach { (id, songs) ->
                            if (songs.isNotEmpty()) shelves[id] = songs
                        }
                    }
                    shelvesLoading = false
                }
            }

            fun runSearch(query: String) {
                val clean = query.trim()
                if (clean.isEmpty()) return
                scope.launch {
                    searchLoading = true
                    if (!isOnline) {
                        val match = downloads.filter {
                            it.title.contains(clean, ignoreCase = true) ||
                                it.artist.contains(clean, ignoreCase = true)
                        }
                        val fuzzy = if (match.isEmpty()) {
                            listOfNotNull(CarTamilCatalog.findBestOfflineMatch(clean, downloads))
                        } else match
                        searchResults = fuzzy
                    } else {
                        val tamilQuery = CarTamilCatalog.tamilifyQuery(clean)
                        val rows = withContext(Dispatchers.IO) {
                            val page = YtMusicRepository.searchPage(tamilQuery, SearchFilter.SONGS, anonymous = true)
                                .getOrNull()
                            val extracted = page?.rows.orEmpty().mapNotNull { row ->
                                when (row) {
                                    is SearchResult.TopTrack -> row.song
                                    is SearchResult.Track -> row.song
                                    is SearchResult.Browse -> null
                                }
                            }
                            CarTamilCatalog.filterTamilOnly(extracted).take(25)
                        }
                        searchResults = rows
                    }
                    searchLoading = false
                }
            }

            // Live Network Watcher for seamless Online <-> Offline transitions mid-drive
            DisposableEffect(Unit) {
                val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
                val callback = object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        runOnUiThread {
                            val nowOnline = HelloMLVoiceService.isOnlineNow(this@CarMainActivity)
                            val wasOffline = !isOnline
                            isOnline = nowOnline
                            if (wasOffline && nowOnline && shelves.isEmpty()) {
                                loadTamilShelves()
                            }
                        }
                    }

                    override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                        runOnUiThread {
                            val nowOnline = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                            isOnline = nowOnline
                        }
                    }

                    override fun onLost(network: Network) {
                        runOnUiThread {
                            isOnline = HelloMLVoiceService.isOnlineNow(this@CarMainActivity)
                        }
                    }
                }
                val req = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                runCatching { cm.registerNetworkCallback(req, callback) }
                onDispose { runCatching { cm.unregisterNetworkCallback(callback) } }
            }

            // Handle voice navigation events & library refreshes
            LaunchedEffect(Unit) {
                CarVoiceStateBus.navEvents.collect { ev ->
                    when (ev) {
                        CarNavEvent.OPEN_DOWNLOADS -> {
                            activeTab = CarTab.DOWNLOADS
                            loadDownloads()
                        }
                        CarNavEvent.OPEN_MAPS -> Unit
                    }
                }
            }
            LaunchedEffect(savedMap.size) { loadDownloads() }
            LaunchedEffect(Unit) {
                CarVoiceStateBus.libraryRefresh.collect { loadDownloads() }
            }

            // Initial load
            LaunchedEffect(Unit) {
                loadDownloads()
                if (isOnline) loadTamilShelves()
                if (hasMicPermission && alwaysListen) {
                    HelloMLVoiceService.start(this@CarMainActivity)
                }
            }

            // Also handle "Play <song>" from Android / head unit voice intent
            LaunchedEffect(intent, controller) {
                val query = intent?.getStringExtra(android.app.SearchManager.QUERY)?.trim().orEmpty()
                if (query.isNotEmpty() && controller != null) {
                    searchQuery = query
                    runSearch(query)
                }
            }

            BitChordTheme(darkTheme = true) {
                CarDashboardScreen(
                    activeTab = activeTab,
                    onSelectTab = { tab ->
                        activeTab = tab
                        if (tab == CarTab.DOWNLOADS) loadDownloads()
                        if (tab == CarTab.HOME && isOnline && shelves.isEmpty()) loadTamilShelves()
                    },
                    isOnline = isOnline,
                    playerState = playerState,
                    voiceStatus = voiceStatus,
                    shelves = shelves,
                    shelvesLoading = shelvesLoading,
                    downloads = downloads,
                    savedIds = savedMap.keys,
                    activeDownloads = activeDownloads,
                    searchQuery = searchQuery,
                    searchResults = searchResults,
                    searchLoading = searchLoading,
                    onSearchQueryChange = { searchQuery = it },
                    onRunSearch = ::runSearch,
                    onRefreshHome = ::loadTamilShelves,
                    onRefreshDownloads = ::loadDownloads,
                    onPlayFromList = { list, index ->
                        val c = controller ?: return@CarDashboardScreen
                        scope.launch {
                            c.playSongs(list, index)
                        }
                    },
                    onTogglePlayPause = {
                        val c = controller ?: return@CarDashboardScreen
                        if (c.isPlaying) c.pause() else c.play()
                    },
                    onNext = { controller?.seekToNextMediaItem() },
                    onPrevious = { controller?.seekToPrevious() },
                    onSeekTo = { ms -> controller?.seekTo(ms) },
                    onDownloadSong = { song ->
                        if (song.localUri != null || song.videoId in savedMap) {
                            Toast.makeText(this@CarMainActivity, "Already saved offline!", Toast.LENGTH_SHORT).show()
                        } else if (!isOnline) {
                            Toast.makeText(this@CarMainActivity, "Connect Wi-Fi or hotspot to download.", Toast.LENGTH_SHORT).show()
                        } else {
                            Downloads.enqueue(this@CarMainActivity, song, from = "Isai ML Car")
                            Toast.makeText(this@CarMainActivity, "Downloading \"${song.title.take(26)}\"", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDeleteDownload = { song ->
                        scope.launch {
                            Downloads.delete(this@CarMainActivity, song.videoId)
                            loadDownloads()
                        }
                    },
                    onOpenMaps = {
                        val opened = HelloMLVoiceService.openGoogleMaps(this@CarMainActivity)
                        if (!opened) {
                            Toast.makeText(this@CarMainActivity, "Google Maps not found on this head unit.", Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(this@CarMainActivity, "Music stays playing · Say \"$wakePhrase\" anytime!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onRequestMicAndStartVoice = {
                        permissionCallback = { granted ->
                            hasMicPermission = granted
                            if (granted) {
                                HelloMLVoiceService.start(this@CarMainActivity)
                            }
                        }
                        requestCarPermissionsIfNeeded(forcePrompt = true)
                    },
                    onTriggerVoiceNow = {
                        HelloMLVoiceService.triggerAwake(this@CarMainActivity)
                    },
                    onToggleVoicePause = {
                        HelloMLVoiceService.togglePause(this@CarMainActivity)
                    },
                    hasMicPermission = hasMicPermission,
                    wakePhrase = wakePhrase,
                    alwaysListen = alwaysListen,
                    ttsReply = ttsReply,
                    autoOffline = autoOffline,
                    duckForVoice = duckForVoice,
                    leftStripPadDp = leftStripPadDp,
                    onSaveWakePhrase = { CarPreferences.setWakePhrase(this@CarMainActivity, it) },
                    onToggleAlwaysListen = { enabled ->
                        CarPreferences.setAlwaysListen(this@CarMainActivity, enabled)
                        if (enabled) HelloMLVoiceService.start(this@CarMainActivity)
                        else HelloMLVoiceService.stop(this@CarMainActivity)
                    },
                    onToggleTtsReply = { CarPreferences.setTtsReply(this@CarMainActivity, it) },
                    onToggleAutoOffline = { CarPreferences.setAutoOfflineDownloads(this@CarMainActivity, it) },
                    onToggleDuckForVoice = { CarPreferences.setDuckForVoice(this@CarMainActivity, it) },
                    onChangeLeftStripPad = { CarPreferences.setLeftStripPadDp(this@CarMainActivity, it) },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBarsTemporarily()
    }

    private fun hideSystemBarsTemporarily() {
        val insets = WindowCompat.getInsetsController(window, window.decorView)
        insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets.hide(WindowInsetsCompat.Type.statusBars())
    }

    private fun requestCarPermissionsIfNeeded(forcePrompt: Boolean = false) {
        val needed = buildList {
            if (!HelloMLVoiceService.hasMicPermission(this@CarMainActivity)) {
                add(Manifest.permission.RECORD_AUDIO)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(this@CarMainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
                if (ContextCompat.checkSelfPermission(this@CarMainActivity, Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    add(Manifest.permission.READ_MEDIA_AUDIO)
                }
            } else {
                if (ContextCompat.checkSelfPermission(this@CarMainActivity, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                    add(Manifest.permission.READ_EXTERNAL_STORAGE)
                }
            }
        }
        if (needed.isNotEmpty() && (forcePrompt || needed.contains(Manifest.permission.RECORD_AUDIO))) {
            permissionsLauncher.launch(needed.toTypedArray())
        }
    }
}
