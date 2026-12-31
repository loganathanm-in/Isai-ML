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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import com.music.bitchord.playback.EqualizerPreset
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
 * LM Royal Home — Isai ML Car Edition (myTVS Smart Track AP-92, 4GB/64GB).
 *
 * - Animated "LM Royal Home" splash screen (zero login screen!).
 * - Offline at cold launch -> Saved Songs directly.
 * - Online at cold launch  -> Tamil 80s / 90s / 2000s Home + golden Devotional tab!
 * - Swipeable art, 1-tap Download + Bulk Save All, Full-Screen HD Video mode,
 *   authentic Google Maps pin launcher, Studio EQ presets, Anti-Stutter Voice Guard.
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

    private fun applyCarEqPreset(name: String) {
        val preset = runCatching { EqualizerPreset.valueOf(name) }.getOrDefault(EqualizerPreset.BASS_BOOST)
        AppSettings.setEqualizerEnabled(preset != EqualizerPreset.FLAT)
        AppSettings.setEqualizerPreset(preset)
        AppSettings.setLoudnessNormalization(true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CarPreferences.init(this)
        AppSettings.setAutoplay(true)
        applyCarEqPreset(CarPreferences.eqPreset.value)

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
            val allowBareHello by CarPreferences.allowBareHello.collectAsState()
            val alwaysListen by CarPreferences.alwaysListen.collectAsState()
            val ttsReply by CarPreferences.ttsReply.collectAsState()
            val autoOffline by CarPreferences.autoOfflineDownloads.collectAsState()
            val duckForVoice by CarPreferences.duckForVoice.collectAsState()
            val allowTelugu by CarPreferences.allowTeluguOnRequest.collectAsState()
            val leftStripPadDp by CarPreferences.leftStripPadDp.collectAsState()
            val nightDimmer by CarPreferences.nightDimmer.collectAsState()
            val eqPreset by CarPreferences.eqPreset.collectAsState()
            val themeStyle by CarPreferences.themeStyle.collectAsState()

            var showSplash by remember { mutableStateOf(true) }
            var videoOpen by remember { mutableStateOf(false) }
            var videoStartSeconds by remember { mutableIntStateOf(0) }

            var hasMicPermission by remember {
                mutableStateOf(HelloMLVoiceService.hasMicPermission(this@CarMainActivity))
            }
            var isOnline by remember {
                mutableStateOf(HelloMLVoiceService.isOnlineNow(this@CarMainActivity))
            }

            var activeTab by remember {
                mutableStateOf(if (!isOnline && autoOffline) CarTab.DOWNLOADS else CarTab.HOME)
            }

            val shelves = remember { mutableStateMapOf<String, List<Song>>() }
            var shelvesLoading by remember { mutableStateOf(false) }

            val devotionalShelves = remember { mutableStateMapOf<String, List<Song>>() }
            var devotionalLoading by remember { mutableStateOf(false) }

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

            fun loadSpecs(
                specs: List<CarShelfSpec>,
                target: MutableMap<String, List<Song>>,
                setLoading: (Boolean) -> Unit,
            ) {
                if (!HelloMLVoiceService.isOnlineNow(this@CarMainActivity)) return
                scope.launch {
                    setLoading(true)
                    coroutineScope {
                        specs.map { spec ->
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
                            if (songs.isNotEmpty()) target[id] = songs
                        }
                    }
                    setLoading(false)
                }
            }

            fun loadHome() = loadSpecs(CarTamilCatalog.SHELVES, shelves) { shelvesLoading = it }
            fun loadDevotional() = loadSpecs(CarTamilCatalog.DEVOTIONAL_SHELVES, devotionalShelves) { devotionalLoading = it }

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
                        searchResults = if (match.isEmpty()) {
                            listOfNotNull(CarTamilCatalog.findBestOfflineMatch(clean, downloads))
                        } else match
                    } else {
                        val wantsTelugu = allowTelugu && CarTamilCatalog.isExplicitlyTelugu(clean)
                        val localized = CarTamilCatalog.localizeQuery(clean, wantsTelugu)
                        val rows = withContext(Dispatchers.IO) {
                            val page = YtMusicRepository.searchPage(localized, SearchFilter.SONGS, anonymous = true)
                                .getOrNull()
                            val extracted = page?.rows.orEmpty().mapNotNull { row ->
                                when (row) {
                                    is SearchResult.TopTrack -> row.song
                                    is SearchResult.Track -> row.song
                                    is SearchResult.Browse -> null
                                }
                            }
                            CarTamilCatalog.filterAllowed(extracted, wantsTelugu).take(25)
                        }
                        searchResults = rows
                    }
                    searchLoading = false
                }
            }

            fun openVideoMode() {
                if (playerState.song == null) return
                videoStartSeconds = (playerState.position.positionMs / 1000L).toInt().coerceAtLeast(0)
                controller?.pause()
                videoOpen = true
            }

            fun closeVideoMode(resumeAudio: Boolean = true) {
                videoOpen = false
                if (resumeAudio) {
                    controller?.let {
                        it.playWhenReady = true
                        it.play()
                    }
                }
            }

            // Network watcher
            DisposableEffect(Unit) {
                val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
                val callback = object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        runOnUiThread {
                            val now = HelloMLVoiceService.isOnlineNow(this@CarMainActivity)
                            val wasOffline = !isOnline
                            isOnline = now
                            if (wasOffline && now) {
                                if (shelves.isEmpty()) loadHome()
                                if (devotionalShelves.isEmpty()) loadDevotional()
                            }
                        }
                    }

                    override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                        runOnUiThread {
                            isOnline = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                        }
                    }

                    override fun onLost(network: Network) {
                        runOnUiThread { isOnline = HelloMLVoiceService.isOnlineNow(this@CarMainActivity) }
                    }
                }
                val req = NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                runCatching { cm.registerNetworkCallback(req, callback) }
                onDispose { runCatching { cm.unregisterNetworkCallback(callback) } }
            }

            LaunchedEffect(Unit) {
                CarVoiceStateBus.navEvents.collect { ev ->
                    when (ev) {
                        CarNavEvent.OPEN_DOWNLOADS -> {
                            videoOpen = false
                            activeTab = CarTab.DOWNLOADS
                            loadDownloads()
                        }
                        CarNavEvent.OPEN_DEVOTIONAL -> {
                            videoOpen = false
                            activeTab = CarTab.DEVOTIONAL
                            if (isOnline && devotionalShelves.isEmpty()) loadDevotional()
                        }
                        CarNavEvent.OPEN_MAPS -> videoOpen = false
                        CarNavEvent.OPEN_VIDEO -> openVideoMode()
                        CarNavEvent.CLOSE_VIDEO -> closeVideoMode(resumeAudio = true)
                    }
                }
            }
            LaunchedEffect(savedMap.size) { loadDownloads() }
            LaunchedEffect(Unit) {
                CarVoiceStateBus.libraryRefresh.collect { loadDownloads() }
            }

            LaunchedEffect(Unit) {
                loadDownloads()
                if (isOnline) {
                    loadHome()
                    loadDevotional()
                }
                if (hasMicPermission && alwaysListen) {
                    HelloMLVoiceService.start(this@CarMainActivity)
                }
            }

            LaunchedEffect(intent, controller) {
                val q = intent?.getStringExtra(android.app.SearchManager.QUERY)?.trim().orEmpty()
                if (q.isNotEmpty() && controller != null) {
                    searchQuery = q
                    runSearch(q)
                }
            }

            BitChordTheme(darkTheme = true) {
                Box(Modifier.fillMaxSize()) {
                    CarDashboardScreen(
                        activeTab = activeTab,
                        onSelectTab = { tab ->
                            activeTab = tab
                            if (tab == CarTab.DOWNLOADS) loadDownloads()
                            if (tab == CarTab.HOME && isOnline && shelves.isEmpty()) loadHome()
                            if (tab == CarTab.DEVOTIONAL && isOnline && devotionalShelves.isEmpty()) loadDevotional()
                        },
                        isOnline = isOnline,
                        playerState = playerState,
                        voiceStatus = voiceStatus,
                        shelves = shelves,
                        shelvesLoading = shelvesLoading,
                        devotionalShelves = devotionalShelves,
                        devotionalLoading = devotionalLoading,
                        downloads = downloads,
                        savedIds = savedMap.keys,
                        activeDownloads = activeDownloads,
                        searchQuery = searchQuery,
                        searchResults = searchResults,
                        searchLoading = searchLoading,
                        onSearchQueryChange = { searchQuery = it },
                        onRunSearch = ::runSearch,
                        onRefreshHome = ::loadHome,
                        onRefreshDevotional = ::loadDevotional,
                        onRefreshDownloads = ::loadDownloads,
                        onPlayFromList = { list, index ->
                            val c = controller ?: return@CarDashboardScreen
                            scope.launch {
                                c.playSongs(list, index)
                                c.playWhenReady = true
                                c.prepare()
                                c.play()
                            }
                        },
                        onTogglePlayPause = {
                            val c = controller ?: return@CarDashboardScreen
                            if (c.isPlaying) c.pause() else {
                                c.playWhenReady = true
                                c.play()
                            }
                        },
                        onNext = {
                            controller?.let {
                                it.seekToNextMediaItem()
                                it.playWhenReady = true
                                it.play()
                            }
                        },
                        onPrevious = {
                            controller?.let {
                                it.seekToPrevious()
                                it.playWhenReady = true
                                it.play()
                            }
                        },
                        onSeekTo = { ms -> controller?.seekTo(ms) },
                        onDownloadSong = { song ->
                            if (song.localUri != null || song.videoId in savedMap) {
                                Toast.makeText(this@CarMainActivity, "Already saved offline!", Toast.LENGTH_SHORT).show()
                            } else if (!isOnline) {
                                Toast.makeText(this@CarMainActivity, "Connect Wi-Fi or hotspot to download.", Toast.LENGTH_SHORT).show()
                            } else {
                                Downloads.enqueue(this@CarMainActivity, song, from = "LM Royal Home")
                                Toast.makeText(this@CarMainActivity, "Saving \"${song.title.take(24)}\"", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onDownloadBulk = { list, label ->
                            if (!isOnline) {
                                Toast.makeText(this@CarMainActivity, "Connect internet to bulk save.", Toast.LENGTH_SHORT).show()
                            } else {
                                val toQueue = list.filter { it.localUri == null && it.videoId !in savedMap }
                                if (toQueue.isEmpty()) {
                                    Toast.makeText(this@CarMainActivity, "All songs in $label are already saved!", Toast.LENGTH_SHORT).show()
                                } else {
                                    toQueue.forEach { Downloads.enqueue(this@CarMainActivity, it, from = label) }
                                    Toast.makeText(this@CarMainActivity, "Saving ${toQueue.size} songs from $label…", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onDeleteDownload = { song ->
                            scope.launch {
                                Downloads.delete(this@CarMainActivity, song.videoId)
                                loadDownloads()
                            }
                        },
                        onOpenVideo = ::openVideoMode,
                        onOpenMaps = {
                            val opened = HelloMLVoiceService.openGoogleMaps(this@CarMainActivity)
                            if (!opened) {
                                Toast.makeText(this@CarMainActivity, "Google Maps not found on this device.", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(this@CarMainActivity, "Music stays playing · Say \"$wakePhrase\" anytime!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onRequestMicAndStartVoice = {
                            permissionCallback = { granted ->
                                hasMicPermission = granted
                                if (granted) HelloMLVoiceService.start(this@CarMainActivity)
                            }
                            requestCarPermissionsIfNeeded(forcePrompt = true)
                        },
                        onTriggerVoiceNow = { HelloMLVoiceService.triggerAwake(this@CarMainActivity) },
                        onToggleVoicePause = { HelloMLVoiceService.togglePause(this@CarMainActivity) },
                        hasMicPermission = hasMicPermission,
                        wakePhrase = wakePhrase,
                        allowBareHello = allowBareHello,
                        alwaysListen = alwaysListen,
                        ttsReply = ttsReply,
                        autoOffline = autoOffline,
                        duckForVoice = duckForVoice,
                        allowTelugu = allowTelugu,
                        leftStripPadDp = leftStripPadDp,
                        nightDimmer = nightDimmer,
                        eqPreset = eqPreset,
                        themeStyle = themeStyle,
                        onSaveWakePhrase = { CarPreferences.setWakePhrase(this@CarMainActivity, it) },
                        onToggleAllowBareHello = { CarPreferences.setAllowBareHello(this@CarMainActivity, it) },
                        onToggleAlwaysListen = { enabled ->
                            CarPreferences.setAlwaysListen(this@CarMainActivity, enabled)
                            if (enabled) HelloMLVoiceService.start(this@CarMainActivity)
                            else HelloMLVoiceService.stop(this@CarMainActivity)
                        },
                        onToggleTtsReply = { CarPreferences.setTtsReply(this@CarMainActivity, it) },
                        onToggleAutoOffline = { CarPreferences.setAutoOfflineDownloads(this@CarMainActivity, it) },
                        onToggleDuckForVoice = { CarPreferences.setDuckForVoice(this@CarMainActivity, it) },
                        onToggleAllowTelugu = { CarPreferences.setAllowTeluguOnRequest(this@CarMainActivity, it) },
                        onChangeLeftStripPad = { CarPreferences.setLeftStripPadDp(this@CarMainActivity, it) },
                        onChangeNightDimmer = { CarPreferences.setNightDimmer(this@CarMainActivity, it) },
                        onChangeEqPreset = { preset ->
                            CarPreferences.setEqPreset(this@CarMainActivity, preset)
                            applyCarEqPreset(preset)
                        },
                        onChangeThemeStyle = { CarPreferences.setThemeStyle(this@CarMainActivity, it) },
                    )

                    // Full-Screen HD Video Song Overlay (keeps audio Downloads compact!)
                    CarVideoPlayerOverlay(
                        visible = videoOpen,
                        song = playerState.song,
                        startPositionSeconds = videoStartSeconds,
                        onClose = { closeVideoMode(resumeAudio = true) },
                        onPrevious = {
                            controller?.let {
                                it.seekToPrevious()
                                it.pause()
                                videoStartSeconds = 0
                            }
                        },
                        onNext = {
                            controller?.let {
                                it.seekToNextMediaItem()
                                it.pause()
                                videoStartSeconds = 0
                            }
                        },
                        onMicTap = {
                            if (hasMicPermission) HelloMLVoiceService.triggerAwake(this@CarMainActivity)
                        },
                    )

                    // Animated Cold-Launch "LM Royal Home" Splash (zero login!)
                    CarSplashOverlay(
                        visible = showSplash,
                        onFinished = { showSplash = false },
                    )
                }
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
