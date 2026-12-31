package com.music.bitchord.car

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.palette.graphics.Palette
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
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
import com.music.bitchord.ui.player.rememberArtworkMesh
import com.music.bitchord.ui.theme.BitChordTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * ML Royal Home — Isai ML Car Edition v4 (myTVS Smart Track AP-92, 4GB/64GB).
 *
 * v4 upgrades built directly from Lokesh's 20-minute car walkthrough:
 *  - ZERO auto-mic on launch & ZERO annoying "tidin-tidin" beeps (strictly manual top-right Mic!).
 *  - Floating draggable Liquid-Glass bubble over Google Maps (CarMapsOverlayService)!
 *  - Auto-Resume Last Song immediately when car starts / app opens!
 *  - Full-Bleed edge-to-edge Magale-style Liquid-Glass Full Player (ZERO vertical seam, ZERO overlapping art icons)!
 *  - Inline scoped Search + Mic inside Devotional, Videos & Saved tabs!
 *  - TRUE endless infinite scrolling across Home, Devotional & Videos!
 *  - Conditional Video button (shown ONLY when a real HD video stream exists & cached!).
 *  - Adaptive full-bleed launcher icons across all 6 colors (fixes white square border on myTVS!).
 *  - Tap-to-show Volume pill (no cluttered permanent volume bar!).
 */
class CarMainActivity : AppCompatActivity() {

    private var permissionCallback: ((Boolean) -> Unit)? = null
    private var activeSpeechRecognizer: SpeechRecognizer? = null
    private var pendingVoiceCallback: ((String?) -> Unit)? = null
    private var hasOverlayPermState = mutableStateOf(false)
    private var triggerVoiceOnResume = mutableStateOf(false)
    private var lastKnownSongForPause: Song? = null
    private var lastKnownPosMsForPause: Long = 0L
    private var lastMicTapMs: Long = 0L
    private var voiceBannerText = mutableStateOf("")
    private var voiceBannerVisible = mutableStateOf(false)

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

    private val overlayPermLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        hasOverlayPermState.value = Settings.canDrawOverlays(this)
        if (hasOverlayPermState.value) {
            Toast.makeText(this, "Floating ML bubble over Maps enabled!", Toast.LENGTH_SHORT).show()
        }
    }

    private val systemVoiceLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { res ->
        val spoken = if (res.resultCode == Activity.RESULT_OK) {
            res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()
        } else null
        pendingVoiceCallback?.invoke(spoken)
        pendingVoiceCallback = null
        if (CarPreferences.alwaysListen.value) HelloMLVoiceService.resumeAfterManual(this)
    }

    private fun applyCarEqPreset(name: String) {
        val preset = runCatching { EqualizerPreset.valueOf(name) }.getOrDefault(EqualizerPreset.BASS_BOOST)
        AppSettings.setEqualizerEnabled(preset != EqualizerPreset.FLAT)
        AppSettings.setEqualizerPreset(preset)
        AppSettings.setLoudnessNormalization(true)
    }

    private fun requestOverlayPermission() {
        if (Settings.canDrawOverlays(this)) {
            hasOverlayPermState.value = true
            Toast.makeText(this, "Already enabled — floating bubble works over Maps!", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName"),
        )
        runCatching { overlayPermLauncher.launch(intent) }.onFailure {
            Toast.makeText(this, "Open Android Settings → Display over other apps → Isai ML Car", Toast.LENGTH_LONG).show()
        }
    }

    private fun launchSystemVoiceDialog(onResult: (String?) -> Unit) {
        pendingVoiceCallback = onResult
        if (CarPreferences.alwaysListen.value) HelloMLVoiceService.pauseForManual(this)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ta-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak Tamil song, Next, Video, or Volume…")
        }
        val launched = runCatching { systemVoiceLauncher.launch(intent) }.isSuccess
        if (!launched) {
            val enIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Say song name, Next, or Volume…")
            }
            val enLaunched = runCatching { systemVoiceLauncher.launch(enIntent) }.isSuccess
            if (!enLaunched) {
                pendingVoiceCallback = null
                Toast.makeText(this, "Install Google Voice / Speech app on head unit.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun flashVoiceBanner(msg: String) {
        voiceBannerText.value = msg
        voiceBannerVisible.value = true
    }

    private fun startActivityVoice(onResult: (String?) -> Unit) {
        // 650ms debounce prevents double "tidin-tidin" & ERROR_RECOGNIZER_BUSY!
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastMicTapMs < 650L) return
        lastMicTapMs = nowMs

        if (!HelloMLVoiceService.hasMicPermission(this)) {
            permissionCallback = { granted -> if (granted) startActivityVoice(onResult) }
            requestCarPermissionsIfNeeded(forcePrompt = true)
            return
        }
        if (CarPreferences.alwaysListen.value) HelloMLVoiceService.pauseForManual(this)
        runCatching { activeSpeechRecognizer?.cancel(); activeSpeechRecognizer?.destroy() }
        activeSpeechRecognizer = null

        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            flashVoiceBanner("Opening voice dialog…")
            launchSystemVoiceDialog(onResult)
            return
        }

        CarVoiceStateBus.update { it.copy(awakeListening = true, statusText = "Listening…") }
        flashVoiceBanner("Listening… speak Tamil song")

        runCatching {
            val sr = SpeechRecognizer.createSpeechRecognizer(this)
            activeSpeechRecognizer = sr
            var gotResult = false
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    CarVoiceStateBus.update { it.copy(awakeListening = true, statusText = "Listening…") }
                    flashVoiceBanner("Listening… speak now")
                }
                override fun onBeginningOfSpeech() {
                    flashVoiceBanner("Hearing your voice…")
                }
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() {
                    flashVoiceBanner("Searching Tamil song…")
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()
                    if (!p.isNullOrEmpty()) flashVoiceBanner("Heard: \"$p\"")
                }
                override fun onResults(results: Bundle?) {
                    gotResult = true
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()
                    CarVoiceStateBus.update { it.copy(awakeListening = false, statusText = "Tap orb to speak") }
                    runCatching { sr.destroy() }
                    activeSpeechRecognizer = null
                    if (!spoken.isNullOrBlank()) {
                        flashVoiceBanner("Playing: \"$spoken\"")
                    } else {
                        flashVoiceBanner("Didn't catch — tap Siri orb again")
                    }
                    onResult(spoken)
                    if (CarPreferences.alwaysListen.value) HelloMLVoiceService.resumeAfterManual(this@CarMainActivity)
                }
                override fun onError(error: Int) {
                    if (gotResult) return
                    CarVoiceStateBus.update { it.copy(awakeListening = false, statusText = "Tap orb to speak") }
                    runCatching { sr.destroy() }
                    activeSpeechRecognizer = null
                    if (error == SpeechRecognizer.ERROR_CLIENT ||
                        error == SpeechRecognizer.ERROR_AUDIO ||
                        error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                        error == SpeechRecognizer.ERROR_SERVER
                    ) {
                        flashVoiceBanner("Opening Google Voice…")
                        launchSystemVoiceDialog(onResult)
                    } else if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                        launchSystemVoiceDialog(onResult)
                    } else {
                        flashVoiceBanner("No speech heard — tap orb again")
                        if (CarPreferences.alwaysListen.value) HelloMLVoiceService.resumeAfterManual(this@CarMainActivity)
                    }
                }
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                val lang = if (HelloMLVoiceService.isOnlineNow(this@CarMainActivity)) "ta-IN" else "en-IN"
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
                if (!HelloMLVoiceService.isOnlineNow(this@CarMainActivity)) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
            }
            sr.startListening(intent)
        }.onFailure {
            launchSystemVoiceDialog(onResult)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_TRIGGER_VOICE, false)) {
            intent.removeExtra(EXTRA_TRIGGER_VOICE)
            triggerVoiceOnResume.value = true
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CarPreferences.init(this)
        AppSettings.setAutoplay(true)
        applyCarEqPreset(CarPreferences.eqPreset.value)
        hasOverlayPermState.value = Settings.canDrawOverlays(this)
        if (intent?.getBooleanExtra(EXTRA_TRIGGER_VOICE, false) == true) {
            intent.removeExtra(EXTRA_TRIGGER_VOICE)
            triggerVoiceOnResume.value = true
        }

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
            val autoResumeLastSong by CarPreferences.autoResumeLastSong.collectAsState()
            val mapsOverlayEnabled by CarPreferences.mapsOverlayEnabled.collectAsState()
            val leftStripPadDp by CarPreferences.leftStripPadDp.collectAsState()
            val bottomBarClearanceDp by CarPreferences.bottomBarClearanceDp.collectAsState()
            val nightDimmer by CarPreferences.nightDimmer.collectAsState()
            val eqPreset by CarPreferences.eqPreset.collectAsState()
            val themeStyle by CarPreferences.themeStyle.collectAsState()
            val appIconColor by CarPreferences.appIconColor.collectAsState()
            val hasOverlayPermission by hasOverlayPermState
            val pendingVoiceFromBubble by triggerVoiceOnResume
            val bannerVisible by voiceBannerVisible
            val bannerText by voiceBannerText

            // Auto-hide voice status banner 3s after finishing listening!
            LaunchedEffect(bannerVisible, bannerText, voiceStatus.awakeListening) {
                if (bannerVisible && !voiceStatus.awakeListening) {
                    delay(2_800L)
                    if (!voiceStatus.awakeListening) voiceBannerVisible.value = false
                }
            }

            var showSplash by remember { mutableStateOf(true) }
            var videoOpen by remember { mutableStateOf(false) }
            var fullPlayerOpen by remember { mutableStateOf(false) }
            var fullPlayerInitialMode by remember { mutableStateOf(FullPlayerRightMode.CONTROLS) }

            var hasMicPermission by remember {
                mutableStateOf(HelloMLVoiceService.hasMicPermission(this@CarMainActivity))
            }
            var isOnline by remember {
                mutableStateOf(HelloMLVoiceService.isOnlineNow(this@CarMainActivity))
            }
            var activeTab by remember {
                mutableStateOf(if (!isOnline && autoOffline) CarTab.DOWNLOADS else CarTab.HOME)
            }

            // Persist last played song cleanly (throttled to ~3s buckets for zero disk churn on AP-92!)
            val saveBucket = playerState.position.positionMs / 3_000L
            LaunchedEffect(playerState.song?.videoId, saveBucket, playerState.isPlaying) {
                val s = playerState.song
                if (s != null) {
                    lastKnownSongForPause = s
                    lastKnownPosMsForPause = playerState.position.positionMs
                    CarPreferences.saveLastSong(this@CarMainActivity, s, playerState.position.positionMs)
                }
            }

            // Auto-Resume Last Song immediately on cold start once MediaController connects!
            var autoResumeTried by remember { mutableStateOf(false) }
            LaunchedEffect(controller, autoResumeLastSong) {
                val c = controller ?: return@LaunchedEffect
                if (autoResumeTried || !autoResumeLastSong) return@LaunchedEffect
                autoResumeTried = true
                if (c.currentMediaItem == null) {
                    val rec = CarPreferences.getLastSong(this@CarMainActivity) ?: return@LaunchedEffect
                    // Use offline copy if available, else stream online!
                    val offlineCopy = withContext(Dispatchers.IO) {
                        runCatching { LocalMediaRepository.getDownloadedSongs(this@CarMainActivity) }
                            .getOrDefault(emptyList())
                            .firstOrNull { it.videoId == rec.song.videoId }
                    }
                    val toPlay = offlineCopy ?: if (HelloMLVoiceService.isOnlineNow(this@CarMainActivity)) rec.song else null
                    if (toPlay != null) {
                        c.playSongs(listOf(toPlay), 0)
                        if (rec.positionMs > 1_500L) c.seekTo(rec.positionMs)
                        c.playWhenReady = true
                        c.prepare()
                        c.play()
                    }
                }
            }

            // Authentic IsaiML.apk ArtworkMeshBackdrop texture (baked off main thread, 0ms RenderEffect, 60fps!)
            val artworkMesh = rememberArtworkMesh(playerState.song?.thumbnailUrl)

            // Dynamic Palette color (used solely for subtle Liquid-Glass left rail tint!)
            var dominantColor by remember { mutableStateOf(Color(0xFF4A182B)) }
            val currentArt = playerState.song?.thumbnailUrl
            LaunchedEffect(currentArt) {
                if (currentArt == null) {
                    dominantColor = Color(0xFF4A182B)
                    return@LaunchedEffect
                }
                val color = withContext(Dispatchers.IO) {
                    runCatching {
                        val loader = SingletonImageLoader.get(this@CarMainActivity)
                        val req = ImageRequest.Builder(this@CarMainActivity)
                            .data(currentArt)
                            .size(64)
                            .allowHardware(false)
                            .build()
                        val res = loader.execute(req)
                        if (res is SuccessResult) {
                            val bmp: Bitmap = res.image.toBitmap()
                            val p = Palette.from(bmp).maximumColorCount(8).generate()
                            val rgb = p.getDarkVibrantColor(p.getMutedColor(p.getDominantColor(0xFF4A182B.toInt())))
                            Color(rgb)
                        } else null
                    }.getOrNull()
                }
                if (color != null) dominantColor = color
            }

            // Endless Home + Endless Devotional + Endless Videos states!
            val homeOrder = remember { mutableStateListOf<CarShelfSpec>().apply { addAll(CarTamilCatalog.SHELVES) } }
            val shelves = remember { mutableStateMapOf<String, List<Song>>() }
            var shelvesLoading by remember { mutableStateOf(false) }
            var loadingMoreHome by remember { mutableStateOf(false) }
            var homeCursor by remember { mutableIntStateOf(0) }

            val devotionalOrder = remember { mutableStateListOf<CarShelfSpec>().apply { addAll(CarTamilCatalog.DEVOTIONAL_SHELVES) } }
            val devotionalShelves = remember { mutableStateMapOf<String, List<Song>>() }
            var devotionalLoading by remember { mutableStateOf(false) }
            var loadingMoreDevotional by remember { mutableStateOf(false) }
            var devotionalCursor by remember { mutableIntStateOf(0) }
            var devotionalQuery by remember { mutableStateOf("") }
            var devotionalSearchResults by remember { mutableStateOf<List<Song>>(emptyList()) }
            var devotionalSearchLoading by remember { mutableStateOf(false) }

            val videoOrder = remember { mutableStateListOf<CarShelfSpec>().apply { addAll(CarTamilCatalog.VIDEO_SHELVES) } }
            val videoShelves = remember { mutableStateMapOf<String, List<Song>>() }
            var videoLoading by remember { mutableStateOf(false) }
            var loadingMoreVideos by remember { mutableStateOf(false) }
            var videoCursor by remember { mutableIntStateOf(0) }
            var videoQuery by remember { mutableStateOf("") }
            var videoSearchResults by remember { mutableStateOf<List<Song>>(emptyList()) }
            var videoSearchLoading by remember { mutableStateOf(false) }

            var downloads by remember { mutableStateOf<List<Song>>(emptyList()) }
            var searchQuery by remember { mutableStateOf("") }
            var searchResults by remember { mutableStateOf<List<Song>>(emptyList()) }
            var searchLoading by remember { mutableStateOf(false) }

            val audioManager = remember { getSystemService(Context.AUDIO_SERVICE) as AudioManager }
            val maxVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
            var volPercent by remember {
                mutableIntStateOf((audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / maxVol).toInt())
            }
            LaunchedEffect(fullPlayerOpen) {
                while (fullPlayerOpen) {
                    volPercent = (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / maxVol).toInt()
                    delay(600L)
                }
            }

            fun loadDownloads() {
                scope.launch {
                    downloads = withContext(Dispatchers.IO) {
                        val dl = runCatching { LocalMediaRepository.getDownloadedSongs(this@CarMainActivity) }.getOrDefault(emptyList())
                        val local = runCatching { LocalMediaRepository.getLocalMusic(this@CarMainActivity) }.getOrDefault(emptyList())
                        (dl + local).distinctBy { it.localUri ?: it.videoId }
                    }
                }
            }

            fun loadSpecs(
                specs: List<CarShelfSpec>,
                filter: SearchFilter,
                target: MutableMap<String, List<Song>>,
                setLoading: (Boolean) -> Unit,
            ) {
                if (!HelloMLVoiceService.isOnlineNow(this@CarMainActivity)) return
                scope.launch {
                    setLoading(true)
                    coroutineScope {
                        specs.map { spec ->
                            async(Dispatchers.IO) {
                                val page = YtMusicRepository.searchPage(spec.query, filter, anonymous = true).getOrNull()
                                val raw = page?.rows.orEmpty().mapNotNull { row ->
                                    when (row) {
                                        is SearchResult.TopTrack -> row.song
                                        is SearchResult.Track -> row.song
                                        is SearchResult.Browse -> null
                                    }
                                }
                                spec.id to CarTamilCatalog.filterTamilOnly(raw).take(14)
                            }
                        }.awaitAll().forEach { (id, songs) ->
                            if (songs.isNotEmpty()) target[id] = songs
                        }
                    }
                    setLoading(false)
                }
            }

            fun loadHome() = loadSpecs(CarTamilCatalog.SHELVES, SearchFilter.SONGS, shelves) { shelvesLoading = it }
            fun loadDevotional() = loadSpecs(CarTamilCatalog.DEVOTIONAL_SHELVES, SearchFilter.SONGS, devotionalShelves) { devotionalLoading = it }
            fun loadVideos() = loadSpecs(CarTamilCatalog.VIDEO_SHELVES, SearchFilter.VIDEOS, videoShelves) { videoLoading = it }

            fun loadMoreFromPool(
                pool: List<CarShelfSpec>,
                order: MutableList<CarShelfSpec>,
                target: MutableMap<String, List<Song>>,
                filter: SearchFilter,
                cursor: Int,
                updateCursor: (Int) -> Unit,
                setLoading: (Boolean) -> Unit,
            ) {
                if (!HelloMLVoiceService.isOnlineNow(this@CarMainActivity)) return
                setLoading(true)
                val suffixes = listOf("evergreen hits", "super hit classics", "golden melodies", "best collection", "nonstop classics")
                val batch = (0 until 3).map { offset ->
                    val idx = cursor + offset
                    val base = pool[idx % pool.size]
                    val cycle = idx / pool.size
                    if (cycle == 0) base else base.copy(
                        id = "${base.id}_$cycle",
                        title = "${base.title} · Vol ${cycle + 1}",
                        query = "${base.query} ${suffixes[cycle % suffixes.size]}",
                    )
                }
                updateCursor(cursor + 3)
                order.addAll(batch)
                scope.launch {
                    coroutineScope {
                        batch.map { spec ->
                            async(Dispatchers.IO) {
                                val page = YtMusicRepository.searchPage(spec.query, filter, anonymous = true).getOrNull()
                                val raw = page?.rows.orEmpty().mapNotNull { row ->
                                    when (row) {
                                        is SearchResult.TopTrack -> row.song
                                        is SearchResult.Track -> row.song
                                        is SearchResult.Browse -> null
                                    }
                                }
                                spec.id to CarTamilCatalog.filterTamilOnly(raw).shuffled().take(14)
                            }
                        }.awaitAll().forEach { (id, songs) ->
                            if (songs.isNotEmpty()) target[id] = songs
                        }
                    }
                    setLoading(false)
                }
            }

            fun runSearch(query: String) {
                val clean = query.trim()
                if (clean.isEmpty()) return
                scope.launch {
                    searchLoading = true
                    if (!isOnline) {
                        val match = downloads.filter { it.title.contains(clean, true) || it.artist.contains(clean, true) }
                        searchResults = if (match.isEmpty()) listOfNotNull(CarTamilCatalog.findBestOfflineMatch(clean, downloads)) else match
                    } else {
                        val wantsTelugu = allowTelugu && CarTamilCatalog.isExplicitlyTelugu(clean)
                        val localized = CarTamilCatalog.localizeQuery(clean, wantsTelugu)
                        searchResults = withContext(Dispatchers.IO) {
                            val page = YtMusicRepository.searchPage(localized, SearchFilter.SONGS, anonymous = true).getOrNull()
                            val extracted = page?.rows.orEmpty().mapNotNull { row ->
                                when (row) {
                                    is SearchResult.TopTrack -> row.song
                                    is SearchResult.Track -> row.song
                                    is SearchResult.Browse -> null
                                }
                            }
                            CarTamilCatalog.filterAllowed(extracted, wantsTelugu).take(25)
                        }
                    }
                    searchLoading = false
                }
            }

            fun runDevotionalSearch(query: String) {
                val clean = query.trim()
                if (clean.isEmpty() || !isOnline) return
                scope.launch {
                    devotionalSearchLoading = true
                    val q = if (clean.contains("devotional", true) || clean.contains("பக்தி")) clean else "$clean tamil devotional songs"
                    devotionalSearchResults = withContext(Dispatchers.IO) {
                        val page = YtMusicRepository.searchPage(q, SearchFilter.SONGS, anonymous = true).getOrNull()
                        val raw = page?.rows.orEmpty().mapNotNull { row ->
                            when (row) {
                                is SearchResult.TopTrack -> row.song
                                is SearchResult.Track -> row.song
                                is SearchResult.Browse -> null
                            }
                        }
                        CarTamilCatalog.filterTamilOnly(raw).take(24)
                    }
                    devotionalSearchLoading = false
                }
            }

            fun runVideoSearch(query: String) {
                val clean = query.trim()
                if (clean.isEmpty() || !isOnline) return
                scope.launch {
                    videoSearchLoading = true
                    val wantsTelugu = allowTelugu && CarTamilCatalog.isExplicitlyTelugu(clean)
                    val q = if (clean.contains("tamil", true) || wantsTelugu) "$clean video" else "$clean tamil video song"
                    videoSearchResults = withContext(Dispatchers.IO) {
                        val page = YtMusicRepository.searchPage(q, SearchFilter.VIDEOS, anonymous = true).getOrNull()
                        val raw = page?.rows.orEmpty().mapNotNull { row ->
                            when (row) {
                                is SearchResult.TopTrack -> row.song
                                is SearchResult.Track -> row.song
                                is SearchResult.Browse -> null
                            }
                        }
                        CarTamilCatalog.filterAllowed(raw, wantsTelugu).take(24)
                    }
                    videoSearchLoading = false
                }
            }

            fun executeSpokenCommand(rawText: String?) {
                val text = rawText?.trim().orEmpty()
                if (text.isEmpty()) return
                val afterWake = CarVoiceCommandParser.stripWakePhrase(text, wakePhrase, allowBareHello) ?: text
                val cmd = CarVoiceCommandParser.parseCommand(afterWake, allowTelugu)
                CarVoiceStateBus.update { it.copy(lastHeard = text, statusText = "Tap Mic to speak") }
                val c = controller
                when (cmd) {
                    is CarVoiceCommand.VolumeDown -> {
                        val next = ((audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / maxVol).toInt() - cmd.stepPercent).coerceIn(0, 100)
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (maxVol * next / 100f).roundToInt(), AudioManager.FLAG_SHOW_UI)
                    }
                    is CarVoiceCommand.VolumeUp -> {
                        val next = ((audioManager.getStreamVolume(AudioManager.STREAM_MUSIC) * 100f / maxVol).toInt() + cmd.stepPercent).coerceIn(0, 100)
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (maxVol * next / 100f).roundToInt(), AudioManager.FLAG_SHOW_UI)
                    }
                    is CarVoiceCommand.VolumeSet -> {
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (maxVol * cmd.percent / 100f).roundToInt(), AudioManager.FLAG_SHOW_UI)
                    }
                    CarVoiceCommand.Mute -> audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI)
                    CarVoiceCommand.Unmute -> audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, (maxVol * 0.55f).roundToInt(), AudioManager.FLAG_SHOW_UI)
                    CarVoiceCommand.Next -> c?.let { it.seekToNextMediaItem(); it.playWhenReady = true; it.play() }
                    CarVoiceCommand.Previous -> c?.let { it.seekToPrevious(); it.playWhenReady = true; it.play() }
                    CarVoiceCommand.Pause -> c?.pause()
                    CarVoiceCommand.Resume -> c?.let { it.playWhenReady = true; it.play() }
                    CarVoiceCommand.OpenDownloads -> { videoOpen = false; fullPlayerOpen = false; activeTab = CarTab.DOWNLOADS; loadDownloads() }
                    CarVoiceCommand.OpenDevotional -> { videoOpen = false; fullPlayerOpen = false; activeTab = CarTab.DEVOTIONAL; if (isOnline && devotionalShelves.isEmpty()) loadDevotional() }
                    CarVoiceCommand.OpenMaps -> {
                        videoOpen = false
                        if (mapsOverlayEnabled && Settings.canDrawOverlays(this@CarMainActivity)) CarMapsOverlayService.show(this@CarMainActivity)
                        HelloMLVoiceService.openGoogleMaps(this@CarMainActivity)
                    }
                    CarVoiceCommand.OpenVideo -> { fullPlayerOpen = false; videoOpen = true }
                    CarVoiceCommand.CloseVideo -> { videoOpen = false }
                    CarVoiceCommand.DownloadCurrent -> playerState.song?.let { s ->
                        if (s.localUri == null) Downloads.enqueue(this@CarMainActivity, s, from = "ML Royal Home")
                    }
                    is CarVoiceCommand.PlaySong -> {
                        scope.launch {
                            val localHit = CarTamilCatalog.findBestOfflineMatch(cmd.query, downloads)
                            if (localHit != null && c != null) {
                                val idx = downloads.indexOfFirst { (it.localUri ?: it.videoId) == (localHit.localUri ?: localHit.videoId) }.coerceAtLeast(0)
                                c.playSongs(downloads, idx)
                                c.playWhenReady = true; c.prepare(); c.play()
                                return@launch
                            }
                            if (!isOnline || c == null) return@launch
                            val localized = CarTamilCatalog.localizeQuery(cmd.query, cmd.allowTelugu)
                            val songs = withContext(Dispatchers.IO) {
                                val p = YtMusicRepository.searchPage(localized, SearchFilter.SONGS, anonymous = true).getOrNull()
                                val raw = p?.rows.orEmpty().mapNotNull { row ->
                                    when (row) {
                                        is SearchResult.TopTrack -> row.song
                                        is SearchResult.Track -> row.song
                                        is SearchResult.Browse -> null
                                    }
                                }
                                CarTamilCatalog.filterAllowed(raw, cmd.allowTelugu).take(20)
                            }
                            if (songs.isNotEmpty()) {
                                c.playSongs(songs, 0)
                                c.playWhenReady = true; c.prepare(); c.play()
                            } else {
                                Toast.makeText(this@CarMainActivity, "No Tamil match for \"${cmd.query}\"", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    CarVoiceCommand.WakeOnly -> Unit
                }
            }

            // Trigger manual voice when tapping Mic from the floating Maps bubble!
            LaunchedEffect(pendingVoiceFromBubble) {
                if (pendingVoiceFromBubble) {
                    triggerVoiceOnResume.value = false
                    delay(260L)
                    startActivityVoice(::executeSpokenCommand)
                }
            }

            // Network watcher
            DisposableEffect(Unit) {
                val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
                val cb = object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        runOnUiThread {
                            val now = HelloMLVoiceService.isOnlineNow(this@CarMainActivity)
                            val wasOff = !isOnline
                            isOnline = now
                            if (wasOff && now) {
                                if (shelves.isEmpty()) loadHome()
                                if (devotionalShelves.isEmpty()) loadDevotional()
                                if (videoShelves.isEmpty()) loadVideos()
                            }
                        }
                    }
                    override fun onLost(network: Network) {
                        runOnUiThread { isOnline = HelloMLVoiceService.isOnlineNow(this@CarMainActivity) }
                    }
                }
                runCatching { cm.registerNetworkCallback(NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(), cb) }
                onDispose { runCatching { cm.unregisterNetworkCallback(cb) } }
            }

            LaunchedEffect(Unit) {
                CarVoiceStateBus.navEvents.collect { ev ->
                    when (ev) {
                        CarNavEvent.OPEN_DOWNLOADS -> { videoOpen = false; fullPlayerOpen = false; activeTab = CarTab.DOWNLOADS; loadDownloads() }
                        CarNavEvent.OPEN_DEVOTIONAL -> { videoOpen = false; fullPlayerOpen = false; activeTab = CarTab.DEVOTIONAL; if (isOnline && devotionalShelves.isEmpty()) loadDevotional() }
                        CarNavEvent.OPEN_MAPS -> { videoOpen = false }
                        CarNavEvent.OPEN_VIDEO -> { fullPlayerOpen = false; videoOpen = true }
                        CarNavEvent.CLOSE_VIDEO -> { videoOpen = false }
                    }
                }
            }
            LaunchedEffect(savedMap.size) { loadDownloads() }
            LaunchedEffect(Unit) { CarVoiceStateBus.libraryRefresh.collect { loadDownloads() } }
            LaunchedEffect(Unit) {
                loadDownloads()
                if (isOnline) {
                    loadHome()
                    loadDevotional()
                    loadVideos()
                }
                // v4: NEVER auto-start mic unless user explicitly turned alwaysListen ON in Settings!
                if (hasMicPermission && alwaysListen) HelloMLVoiceService.start(this@CarMainActivity)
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
                            if (tab == CarTab.VIDEOS && isOnline && videoShelves.isEmpty()) loadVideos()
                        },
                        isOnline = isOnline,
                        dominantColor = dominantColor,
                        artworkMesh = artworkMesh,
                        playerState = playerState,
                        voiceStatus = voiceStatus,
                        homeOrder = homeOrder,
                        shelves = shelves,
                        shelvesLoading = shelvesLoading,
                        loadingMoreHome = loadingMoreHome,
                        onLoadMoreHome = {
                            if (!loadingMoreHome) loadMoreFromPool(CarTamilCatalog.ENDLESS_HOME_POOL, homeOrder, shelves, SearchFilter.SONGS, homeCursor, { homeCursor = it }, { loadingMoreHome = it })
                        },
                        devotionalOrder = devotionalOrder,
                        devotionalShelves = devotionalShelves,
                        devotionalLoading = devotionalLoading,
                        loadingMoreDevotional = loadingMoreDevotional,
                        onLoadMoreDevotional = {
                            if (!loadingMoreDevotional) loadMoreFromPool(CarTamilCatalog.ENDLESS_DEVOTIONAL_POOL, devotionalOrder, devotionalShelves, SearchFilter.SONGS, devotionalCursor, { devotionalCursor = it }, { loadingMoreDevotional = it })
                        },
                        devotionalQuery = devotionalQuery,
                        devotionalSearchResults = devotionalSearchResults,
                        devotionalSearchLoading = devotionalSearchLoading,
                        onDevotionalQueryChange = { devotionalQuery = it },
                        onRunDevotionalSearch = ::runDevotionalSearch,
                        onClearDevotionalSearch = { devotionalQuery = ""; devotionalSearchResults = emptyList() },
                        videoOrder = videoOrder,
                        videoShelves = videoShelves,
                        videoLoading = videoLoading,
                        loadingMoreVideos = loadingMoreVideos,
                        onLoadMoreVideos = {
                            if (!loadingMoreVideos) loadMoreFromPool(CarTamilCatalog.ENDLESS_VIDEO_POOL, videoOrder, videoShelves, SearchFilter.VIDEOS, videoCursor, { videoCursor = it }, { loadingMoreVideos = it })
                        },
                        videoQuery = videoQuery,
                        videoSearchResults = videoSearchResults,
                        videoSearchLoading = videoSearchLoading,
                        onVideoQueryChange = { videoQuery = it },
                        onRunVideoSearch = ::runVideoSearch,
                        onClearVideoSearch = { videoQuery = ""; videoSearchResults = emptyList() },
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
                        onRefreshVideos = ::loadVideos,
                        onRefreshDownloads = ::loadDownloads,
                        onPlayFromList = { list, index ->
                            val c = controller ?: return@CarDashboardScreen
                            scope.launch {
                                c.playSongs(list, index)
                                c.playWhenReady = true; c.prepare(); c.play()
                            }
                        },
                        onPlayVideoFromList = { list, index ->
                            val c = controller ?: return@CarDashboardScreen
                            scope.launch {
                                c.playSongs(list, index)
                                c.playWhenReady = true; c.prepare(); c.play()
                                videoOpen = true
                            }
                        },
                        onTogglePlayPause = {
                            controller?.let { if (it.isPlaying) it.pause() else { it.playWhenReady = true; it.play() } }
                        },
                        onNext = { controller?.let { it.seekToNextMediaItem(); it.playWhenReady = true; it.play() } },
                        onPrevious = { controller?.let { it.seekToPrevious(); it.playWhenReady = true; it.play() } },
                        onSeekTo = { ms -> controller?.seekTo(ms) },
                        onDownloadSong = { song ->
                            if (song.localUri != null || song.videoId in savedMap) Toast.makeText(this@CarMainActivity, "Already saved!", Toast.LENGTH_SHORT).show()
                            else if (!isOnline) Toast.makeText(this@CarMainActivity, "Connect internet to save.", Toast.LENGTH_SHORT).show()
                            else { Downloads.enqueue(this@CarMainActivity, song, from = "ML Royal Home"); Toast.makeText(this@CarMainActivity, "Saving \"${song.title.take(24)}\"", Toast.LENGTH_SHORT).show() }
                        },
                        onDownloadBulk = { list, label ->
                            if (!isOnline) Toast.makeText(this@CarMainActivity, "Connect internet to Save All.", Toast.LENGTH_SHORT).show()
                            else {
                                val toQueue = list.filter { it.localUri == null && it.videoId !in savedMap }
                                if (toQueue.isEmpty()) Toast.makeText(this@CarMainActivity, "All songs in $label already saved!", Toast.LENGTH_SHORT).show()
                                else { toQueue.forEach { Downloads.enqueue(this@CarMainActivity, it, from = label) }; Toast.makeText(this@CarMainActivity, "Saving ${toQueue.size} songs…", Toast.LENGTH_SHORT).show() }
                            }
                        },
                        onDeleteDownload = { song -> scope.launch { Downloads.delete(this@CarMainActivity, song.videoId); loadDownloads() } },
                        onOpenFullPlayer = { mode -> fullPlayerInitialMode = mode; fullPlayerOpen = true },
                        onOpenMaps = {
                            if (mapsOverlayEnabled && Settings.canDrawOverlays(this@CarMainActivity)) {
                                CarMapsOverlayService.show(this@CarMainActivity)
                            }
                            if (!HelloMLVoiceService.openGoogleMaps(this@CarMainActivity)) {
                                Toast.makeText(this@CarMainActivity, "Google Maps not found.", Toast.LENGTH_SHORT).show()
                            } else if (!Settings.canDrawOverlays(this@CarMainActivity)) {
                                Toast.makeText(this@CarMainActivity, "Tip: Allow 'Floating Bubble' in Settings for 1-tap return over Maps!", Toast.LENGTH_LONG).show()
                            }
                        },
                        onManualVoiceAsk = { startActivityVoice(::executeSpokenCommand) },
                        onScopedVoiceAsk = { cb -> startActivityVoice(cb) },
                        onSystemVoiceFallback = { launchSystemVoiceDialog(::executeSpokenCommand) },
                        onToggleVoicePause = { HelloMLVoiceService.togglePause(this@CarMainActivity) },
                        hasMicPermission = hasMicPermission,
                        hasOverlayPermission = hasOverlayPermission,
                        mapsOverlayEnabled = mapsOverlayEnabled,
                        autoResumeLastSong = autoResumeLastSong,
                        wakePhrase = wakePhrase,
                        allowBareHello = allowBareHello,
                        alwaysListen = alwaysListen,
                        ttsReply = ttsReply,
                        autoOffline = autoOffline,
                        duckForVoice = duckForVoice,
                        allowTelugu = allowTelugu,
                        leftStripPadDp = leftStripPadDp,
                        bottomBarClearanceDp = bottomBarClearanceDp,
                        nightDimmer = nightDimmer,
                        eqPreset = eqPreset,
                        themeStyle = themeStyle,
                        appIconColor = appIconColor,
                        onSaveWakePhrase = { CarPreferences.setWakePhrase(this@CarMainActivity, it) },
                        onToggleAllowBareHello = { CarPreferences.setAllowBareHello(this@CarMainActivity, it) },
                        onToggleAlwaysListen = { en ->
                            CarPreferences.setAlwaysListen(this@CarMainActivity, en)
                            if (en) HelloMLVoiceService.start(this@CarMainActivity) else HelloMLVoiceService.stop(this@CarMainActivity)
                        },
                        onToggleTtsReply = { CarPreferences.setTtsReply(this@CarMainActivity, it) },
                        onToggleAutoOffline = { CarPreferences.setAutoOfflineDownloads(this@CarMainActivity, it) },
                        onToggleDuckForVoice = { CarPreferences.setDuckForVoice(this@CarMainActivity, it) },
                        onToggleAllowTelugu = { CarPreferences.setAllowTeluguOnRequest(this@CarMainActivity, it) },
                        onToggleAutoResumeLast = { CarPreferences.setAutoResumeLastSong(this@CarMainActivity, it) },
                        onToggleMapsOverlay = { CarPreferences.setMapsOverlayEnabled(this@CarMainActivity, it) },
                        onRequestOverlayPermission = ::requestOverlayPermission,
                        onChangeLeftStripPad = { CarPreferences.setLeftStripPadDp(this@CarMainActivity, it) },
                        onChangeBottomBarClearance = { CarPreferences.setBottomBarClearanceDp(this@CarMainActivity, it) },
                        onChangeNightDimmer = { CarPreferences.setNightDimmer(this@CarMainActivity, it) },
                        onChangeEqPreset = { p -> CarPreferences.setEqPreset(this@CarMainActivity, p); applyCarEqPreset(p) },
                        onChangeThemeStyle = { CarPreferences.setThemeStyle(this@CarMainActivity, it) },
                        onChangeAppIconColor = { key -> CarPreferences.setAppIconColor(this@CarMainActivity, key) },
                    )

                    // Authentic IsaiML.apk LandscapePlayerLayout Clone (two-column uncropped cover + ArtworkMesh!)
                    CarFullPlayerOverlay(
                        visible = fullPlayerOpen,
                        artworkMesh = artworkMesh,
                        playerState = playerState,
                        savedIds = savedMap.keys,
                        activeDownloads = activeDownloads,
                        volumePercent = volPercent,
                        bottomBarClearanceDp = bottomBarClearanceDp,
                        isOnline = isOnline,
                        voiceListening = voiceStatus.awakeListening,
                        initialMode = fullPlayerInitialMode,
                        onDismiss = { fullPlayerOpen = false },
                        onTogglePlayPause = { controller?.let { if (it.isPlaying) it.pause() else { it.playWhenReady = true; it.play() } } },
                        onNext = { controller?.let { it.seekToNextMediaItem(); it.playWhenReady = true; it.play() } },
                        onPrevious = { controller?.let { it.seekToPrevious(); it.playWhenReady = true; it.play() } },
                        onSeekTo = { ms -> controller?.seekTo(ms) },
                        onDownloadCurrent = { playerState.song?.let { Downloads.enqueue(this@CarMainActivity, it, from = "ML Royal Home") } },
                        onMicTap = { startActivityVoice(::executeSpokenCommand) },
                        onVolumeChange = { pct ->
                            val idx = (maxVol * (pct.coerceIn(0, 100) / 100f)).roundToInt()
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, idx, 0)
                            volPercent = (idx * 100f / maxVol).toInt()
                        },
                        onPlayQueueIndex = { idx ->
                            controller?.let { it.seekTo(idx, 0L); it.playWhenReady = true; it.play() }
                        },
                    )

                    // 480p Smooth-Buffered TextureView HD Video Player (YouTube-style 2.3s auto-hide HUD!)
                    CarVideoPlayerOverlay(
                        visible = videoOpen,
                        song = playerState.song,
                        isPlaying = playerState.isPlaying,
                        voiceListening = voiceStatus.awakeListening,
                        durationMs = playerState.durationMs,
                        audioPositionMs = { playerState.position.positionMs },
                        onSeekTo = { ms -> controller?.seekTo(ms) },
                        bottomBarClearanceDp = bottomBarClearanceDp,
                        onClose = { videoOpen = false },
                        onTogglePlayPause = { controller?.let { if (it.isPlaying) it.pause() else { it.playWhenReady = true; it.play() } } },
                        onPrevious = { controller?.let { it.seekToPrevious(); it.playWhenReady = true; it.play() } },
                        onNext = { controller?.let { it.seekToNextMediaItem(); it.playWhenReady = true; it.play() } },
                        onMicTap = { startActivityVoice(::executeSpokenCommand) },
                    )

                    // Live Animated Siri Voice Status Pill Banner (never silent!)
                    CarVoiceStatusBanner(
                        visible = bannerVisible,
                        listening = voiceStatus.awakeListening,
                        text = bannerText,
                        onTapDismiss = { voiceBannerVisible.value = false },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 18.dp),
                    )

                    // Cold-Launch Animated "ML Royal Home" Splash (zero login!)
                    CarSplashOverlay(
                        visible = showSplash,
                        onFinished = { showSplash = false },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hasOverlayPermState.value = Settings.canDrawOverlays(this)
        // Hide floating bubble while inside Isai ML Car itself!
        CarMapsOverlayService.hide(this)
    }

    override fun onPause() {
        lastKnownSongForPause?.let { s ->
            CarPreferences.saveLastSong(this, s, lastKnownPosMsForPause)
        }
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        // Show floating draggable bubble over Google Maps / Home while leaving app!
        if (CarPreferences.mapsOverlayEnabled.value && Settings.canDrawOverlays(this)) {
            CarMapsOverlayService.show(this)
        }
    }

    override fun onDestroy() {
        runCatching { activeSpeechRecognizer?.destroy() }
        super.onDestroy()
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
            if (!HelloMLVoiceService.hasMicPermission(this@CarMainActivity)) add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(this@CarMainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) add(Manifest.permission.POST_NOTIFICATIONS)
                if (ContextCompat.checkSelfPermission(this@CarMainActivity, Manifest.permission.READ_MEDIA_AUDIO) != PackageManager.PERMISSION_GRANTED) add(Manifest.permission.READ_MEDIA_AUDIO)
            } else {
                if (ContextCompat.checkSelfPermission(this@CarMainActivity, Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }
        if (needed.isNotEmpty() && (forcePrompt || needed.contains(Manifest.permission.RECORD_AUDIO))) {
            permissionsLauncher.launch(needed.toTypedArray())
        }
    }

    companion object {
        const val EXTRA_TRIGGER_VOICE = "extra_trigger_voice"
    }
}
