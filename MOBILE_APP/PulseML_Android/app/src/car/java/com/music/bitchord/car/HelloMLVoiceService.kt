package com.music.bitchord.car

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.music.bitchord.R
import com.music.bitchord.data.CarAudioFocusBridge
import com.music.bitchord.data.Http
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.download.Downloads
import com.music.bitchord.playback.PlaybackService
import com.music.bitchord.playback.playSongs
import com.music.bitchord.playback.toSong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

data class CarVoiceStatus(
    val running: Boolean = false,
    val pausedByUser: Boolean = false,
    val awakeListening: Boolean = false,
    val busy: Boolean = false,
    val statusText: String = "Say \"Hello ML\" or \"Hello\"",
    val lastHeard: String = "",
    val lastReply: String = "",
    val speechAvailable: Boolean = false,
    val onDeviceOfflineAvailable: Boolean = false,
    val rmsLevel: Float = 0f,
)

enum class CarNavEvent {
    OPEN_DOWNLOADS,
    OPEN_DEVOTIONAL,
    OPEN_MAPS,
    OPEN_VIDEO,
    CLOSE_VIDEO,
}

object CarVoiceStateBus {
    private val _status = MutableStateFlow(CarVoiceStatus())
    val status: StateFlow<CarVoiceStatus> = _status.asStateFlow()

    private val _navEvents = MutableSharedFlow<CarNavEvent>(extraBufferCapacity = 6)
    val navEvents: SharedFlow<CarNavEvent> = _navEvents.asSharedFlow()

    private val _libraryRefresh = MutableSharedFlow<Unit>(extraBufferCapacity = 2)
    val libraryRefresh: SharedFlow<Unit> = _libraryRefresh.asSharedFlow()

    internal fun update(transform: (CarVoiceStatus) -> CarVoiceStatus) {
        _status.value = transform(_status.value)
    }

    internal fun emitNav(event: CarNavEvent) {
        _navEvents.tryEmit(event)
    }

    internal fun emitLibraryRefresh() {
        _libraryRefresh.tryEmit(Unit)
    }
}

/**
 * Upgraded anti-stutter hands-free "Hello ML" / "Hello" background voice service.
 *
 * Key fixes in v2:
 *  - Calm 1,500ms standby restart cycle (fixes aggressive 320ms loop chopping music!).
 *  - Coordinates with PlaybackService via CarAudioFocusBridge so standby SpeechRecognizer
 *    ticks NEVER pause music, while Google Maps turn-by-turn directions STILL duck cleanly to 18%!
 *  - Releases AudioFocus & waits 180ms BEFORE calling playSongs() + explicit playWhenReady=true/play()
 *    so voice-requested songs ("Hello ML muthumani") AUTO-PLAY IMMEDIATELY at full volume!
 *  - Supports strict TAMIL ONLY + on-demand TELUGU (zero Hindi/English/Malayalam/Kannada!).
 *  - Supports Devotional ("Murugan", "Vinayagar", "Amman", "Perumal") & HD Video commands!
 */
class HelloMLVoiceService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var audioManager: AudioManager
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var toneGen: ToneGenerator? = null
    private var duckFocusRequest: AudioFocusRequest? = null
    private var controller: MediaController? = null

    private var pausedByUser = false
    private var awakeMode = false
    private var oneShotOnly = false
    private var preferEnInVoice = false
    private var oneShotWatchdog: Runnable? = null
    private var awakeDeadlineMs = 0L
    private var executing = false
    private var speakingUntilMs = 0L
    private var destroyed = false
    private var restartScheduled = false
    private var consecutiveErrors = 0
    private var lastPartialText = ""
    private var wakeTriggeredFromPartial = false
    private var savedPreMuteVolume = -1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        CarPreferences.init(this)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        toneGen = runCatching { ToneGenerator(AudioManager.STREAM_NOTIFICATION, 48) }.getOrNull()
        createNotificationChannel()
        initTts()
        connectMediaController()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!hasMicPermission(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        startAsForeground(buildNotification("Listening for \"${CarPreferences.wakePhrase.value}\""))

        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                pausedByUser = !pausedByUser
                CarAudioFocusBridge.voiceStandbyActive = !pausedByUser
                if (pausedByUser) {
                    awakeMode = false
                    CarAudioFocusBridge.voiceAwakeCommand = false
                    stopRecognizer()
                    abandonDuckFocus()
                    CarVoiceStateBus.update {
                        it.copy(
                            running = true,
                            pausedByUser = true,
                            awakeListening = false,
                            rmsLevel = 0f,
                            statusText = "Mic paused · Tap Speak anytime",
                        )
                    }
                    updateNotification("Mic paused — tap Resume anytime")
                } else {
                    CarVoiceStateBus.update {
                        it.copy(
                            running = true,
                            pausedByUser = false,
                            statusText = wakeHint(),
                        )
                    }
                    updateNotification("Listening for \"${CarPreferences.wakePhrase.value}\"")
                    scheduleRestart(600L)
                }
                return START_STICKY
            }
            ACTION_PAUSE_FOR_MANUAL -> {
                awakeMode = false
                CarAudioFocusBridge.voiceAwakeCommand = false
                stopRecognizer()
                abandonDuckFocus()
                pausedByUser = true
                CarAudioFocusBridge.voiceStandbyActive = false
                CarVoiceStateBus.update { it.copy(awakeListening = false, rmsLevel = 0f) }
                return START_STICKY
            }
            ACTION_RESUME_AFTER_MANUAL -> {
                if (CarPreferences.alwaysListen.value) {
                    pausedByUser = false
                    CarAudioFocusBridge.voiceStandbyActive = true
                    CarVoiceStateBus.update { it.copy(pausedByUser = false, statusText = wakeHint()) }
                    scheduleRestart(1_800L)
                }
                return START_STICKY
            }
            ACTION_TRIGGER_AWAKE -> {
                pausedByUser = false
                CarAudioFocusBridge.voiceStandbyActive = true
                enterAwakeMode(speakPrompt = false)
                return START_STICKY
            }
            ACTION_ONE_SHOT_VOICE -> {
                // Silent single command straight over Google Maps (NO continuous loop after!)
                pausedByUser = false
                CarAudioFocusBridge.voiceStandbyActive = true
                oneShotOnly = true
                enterAwakeMode(speakPrompt = false)
                return START_STICKY
            }
            ACTION_RESUME -> {
                pausedByUser = false
                CarAudioFocusBridge.voiceStandbyActive = true
                CarVoiceStateBus.update {
                    it.copy(running = true, pausedByUser = false, statusText = wakeHint())
                }
            }
        }

        // Always start ready ONLY if user explicitly opted into always-on wake word (default OFF in v4!)
        pausedByUser = !CarPreferences.alwaysListen.value
        val srAvailable = SpeechRecognizer.isRecognitionAvailable(this)
        val onDevice = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(this) }.getOrDefault(false)
        } else {
            false
        }
        CarAudioFocusBridge.voiceStandbyActive = !pausedByUser && srAvailable
        CarVoiceStateBus.update {
            it.copy(
                running = true,
                pausedByUser = pausedByUser,
                speechAvailable = srAvailable,
                onDeviceOfflineAvailable = onDevice,
                statusText = if (pausedByUser) "Tap Mic to speak" else if (srAvailable) wakeHint() else "Voice unavailable",
            )
        }
        if (!pausedByUser && srAvailable) {
            scheduleRestart(900L)
        }
        return START_STICKY
    }

    private fun wakeHint(): String {
        val w = CarPreferences.wakePhrase.value.replaceFirstChar { it.uppercase() }
        return if (CarPreferences.allowBareHello.value) "Say \"$w\" or \"Hello\" anytime"
        else "Say \"$w\" anytime"
    }

    private fun initTts() {
        runCatching {
            tts = TextToSpeech(this) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val res = tts?.setLanguage(Locale("en", "IN")) ?: TextToSpeech.LANG_NOT_SUPPORTED
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        tts?.setLanguage(Locale("ta", "IN"))
                    }
                    tts?.setSpeechRate(1.06f)
                    ttsReady = true
                }
            }
        }
    }

    private fun connectMediaController() {
        serviceScope.launch {
            runCatching {
                val token = SessionToken(this@HelloMLVoiceService, ComponentName(this@HelloMLVoiceService, PlaybackService::class.java))
                controller = MediaController.Builder(this@HelloMLVoiceService, token).buildAsync().await()
            }
        }
    }

    private suspend fun ensureController(): MediaController? {
        controller?.let { if (it.isConnected) return it }
        return runCatching {
            val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
            MediaController.Builder(this, token).buildAsync().await().also { controller = it }
        }.getOrNull()
    }

    private fun enterAwakeMode(speakPrompt: Boolean) {
        awakeMode = true
        CarAudioFocusBridge.voiceAwakeCommand = true
        CarAudioFocusBridge.lastVoiceStartMs = System.currentTimeMillis()
        awakeDeadlineMs = System.currentTimeMillis() + 9_500L
        wakeTriggeredFromPartial = false
        lastPartialText = ""
        playChime(ToneGenerator.TONE_PROP_BEEP)
        if (CarPreferences.duckForVoice.value) requestDuckFocus()
        scheduleOneShotWatchdog()
        CarVoiceStateBus.update {
            it.copy(
                running = true,
                pausedByUser = false,
                awakeListening = true,
                statusText = "Listening — tell song, next, video, or volume…",
            )
        }
        updateNotification("Listening for your command…")
        if (speakPrompt && CarPreferences.ttsReply.value) {
            speakShort("Yes, sollunga")
        }
        stopRecognizer()
        scheduleRestart(if (speakPrompt) 800L else 180L)
    }

    private fun scheduleOneShotWatchdog() {
        oneShotWatchdog?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            if (destroyed || executing) return@Runnable
            if (oneShotOnly && !CarPreferences.alwaysListen.value) {
                finishOneShotSession("Tap mic over Maps to try again")
            } else if (awakeMode) {
                exitAwakeMode()
                scheduleRestart(1_200L)
            }
        }
        oneShotWatchdog = r
        mainHandler.postDelayed(r, 11_000L)
    }

    private fun cancelOneShotWatchdog() {
        oneShotWatchdog?.let { mainHandler.removeCallbacks(it) }
        oneShotWatchdog = null
    }

    private fun finishOneShotSession(statusMsg: String = "Tap Mic to speak") {
        cancelOneShotWatchdog()
        oneShotOnly = false
        awakeMode = false
        pausedByUser = true
        CarAudioFocusBridge.voiceAwakeCommand = false
        CarAudioFocusBridge.voiceStandbyActive = false
        stopRecognizer()
        abandonDuckFocus()
        CarVoiceStateBus.update {
            it.copy(awakeListening = false, busy = false, rmsLevel = 0f, statusText = statusMsg)
        }
        if (!CarPreferences.alwaysListen.value) {
            stopSelf()
        }
    }

    private fun exitAwakeMode() {
        cancelOneShotWatchdog()
        awakeMode = false
        CarAudioFocusBridge.voiceAwakeCommand = false
        wakeTriggeredFromPartial = false
        abandonDuckFocus()
        CarVoiceStateBus.update {
            it.copy(awakeListening = false, rmsLevel = 0f, statusText = wakeHint())
        }
        updateNotification("Listening for \"${CarPreferences.wakePhrase.value}\"")
    }

    private fun scheduleRestart(delayMs: Long) {
        if (destroyed || pausedByUser || executing || restartScheduled) return
        restartScheduled = true
        mainHandler.postDelayed({
            restartScheduled = false
            if (destroyed || pausedByUser || executing) return@postDelayed
            if (System.currentTimeMillis() < speakingUntilMs) {
                scheduleRestart(450L)
                return@postDelayed
            }
            if (awakeMode && System.currentTimeMillis() > awakeDeadlineMs) {
                exitAwakeMode()
            }
            startListeningOnce()
        }, delayMs)
    }

    private fun stopRecognizer() {
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    private fun startListeningOnce() {
        if (destroyed || pausedByUser || executing) return
        if (!hasMicPermission(this) || !SpeechRecognizer.isRecognitionAvailable(this)) return
        // Do not fight an active phone call!
        val mode = audioManager.mode
        if (mode == AudioManager.MODE_RINGTONE || mode == AudioManager.MODE_IN_CALL) {
            scheduleRestart(3_000L)
            return
        }
        stopRecognizer()
        CarAudioFocusBridge.lastVoiceStartMs = System.currentTimeMillis()
        CarAudioFocusBridge.voiceStandbyActive = true

        val online = isOnlineNow(this)
        val preferOffline = !online

        runCatching {
            val sr = SpeechRecognizer.createSpeechRecognizer(this).also { created ->
                created.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        consecutiveErrors = 0
                        lastPartialText = ""
                        wakeTriggeredFromPartial = false
                    }

                    override fun onBeginningOfSpeech() = Unit

                    override fun onRmsChanged(rmsdB: Float) {
                        if (awakeMode) {
                            val level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                            CarVoiceStateBus.update { it.copy(rmsLevel = level) }
                        }
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit
                    override fun onEndOfSpeech() = Unit

                    override fun onPartialResults(partialResults: Bundle?) {
                        val candidates = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            .orEmpty()
                        val best = candidates.firstOrNull()?.trim().orEmpty()
                        if (best.isEmpty()) return
                        lastPartialText = best
                        if (!awakeMode && !wakeTriggeredFromPartial) {
                            val wake = CarPreferences.wakePhrase.value
                            val bare = CarPreferences.allowBareHello.value
                            val afterWake = candidates.firstNotNullOfOrNull {
                                CarVoiceCommandParser.stripWakePhrase(it, wake, bare)
                            }
                            if (afterWake != null) {
                                wakeTriggeredFromPartial = true
                                CarVoiceStateBus.update { it.copy(lastHeard = best) }
                                if (afterWake.isEmpty()) {
                                    // Clean wake word! Only duck AFTER full confirmed wake.
                                    enterAwakeMode(speakPrompt = false)
                                } else {
                                    CarVoiceStateBus.update {
                                        it.copy(awakeListening = true, statusText = "Heard: \"$afterWake\"…")
                                    }
                                }
                            }
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        val candidates = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            .orEmpty()
                        val best = candidates.firstOrNull()?.trim().orEmpty().ifBlank { lastPartialText }
                        if (best.isEmpty()) {
                            if (oneShotOnly && !CarPreferences.alwaysListen.value) {
                                finishOneShotSession("Didn't hear — tap mic again")
                                return
                            }
                            if (awakeMode && System.currentTimeMillis() > awakeDeadlineMs) exitAwakeMode()
                            scheduleRestart(1_500L)
                            return
                        }
                        handleTranscript(candidates.ifEmpty { listOf(best) })
                    }

                    override fun onError(error: Int) {
                        val savedPartial = lastPartialText.trim()
                        if (savedPartial.isNotEmpty() &&
                            (awakeMode || wakeTriggeredFromPartial) &&
                            (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                        ) {
                            handleTranscript(listOf(savedPartial))
                            return
                        }
                        // Fallback cleanly if Tamil pack isn't available on this head unit!
                        if ((error == 12 || error == 13) && !preferEnInVoice) {
                            preferEnInVoice = true
                            scheduleRestart(350L)
                            return
                        }
                        val reason = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Audio mic busy"
                            SpeechRecognizer.ERROR_CLIENT -> "Speech client reset"
                            SpeechRecognizer.ERROR_NETWORK -> "Network needed"
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network slow"
                            SpeechRecognizer.ERROR_SERVER -> "Google speech error"
                            SpeechRecognizer.ERROR_NO_MATCH -> ""
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> ""
                            else -> "Mic retry ($error)"
                        }
                        if (oneShotOnly && !CarPreferences.alwaysListen.value) {
                            finishOneShotSession(if (reason.isNotEmpty()) reason else "Didn't catch — tap mic again")
                            return
                        }
                        if (reason.isNotEmpty() && awakeMode) {
                            CarVoiceStateBus.update { it.copy(statusText = reason) }
                        }
                        val waitMs = when (error) {
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                                pausedByUser = true
                                CarAudioFocusBridge.voiceStandbyActive = false
                                CarVoiceStateBus.update {
                                    it.copy(
                                        pausedByUser = true,
                                        awakeListening = false,
                                        statusText = "Allow mic permission to use voice",
                                    )
                                }
                                return
                            }
                            SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                            SpeechRecognizer.ERROR_AUDIO -> {
                                consecutiveErrors++
                                (1_800L * consecutiveErrors.coerceAtMost(4))
                            }
                            SpeechRecognizer.ERROR_NETWORK,
                            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> {
                                consecutiveErrors++
                                2_500L
                            }
                            else -> 1_600L
                        }
                        if (awakeMode && System.currentTimeMillis() > awakeDeadlineMs) {
                            exitAwakeMode()
                        }
                        scheduleRestart(waitMs)
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
                speechRecognizer = created
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                val lang = if (awakeMode && online && !preferEnInVoice) "ta-IN" else "en-IN"
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lang)
                if (preferOffline) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
                if (!awakeMode) {
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 4_000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2_800L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2_000L)
                } else {
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 3_500L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2_000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1_400L)
                }
            }
            sr.startListening(intent)
        }.onFailure {
            scheduleRestart(2_200L)
        }
    }

    private fun handleTranscript(candidates: List<String>) {
        val wake = CarPreferences.wakePhrase.value
        val bare = CarPreferences.allowBareHello.value
        val primary = candidates.firstOrNull()?.trim().orEmpty()

        val afterWake = candidates.firstNotNullOfOrNull {
            CarVoiceCommandParser.stripWakePhrase(it, wake, bare)
        }
        val commandText: String? = when {
            afterWake != null -> afterWake
            awakeMode -> primary
            else -> null
        }

        if (commandText == null) {
            scheduleRestart(1_500L)
            return
        }

        CarVoiceStateBus.update { it.copy(lastHeard = primary) }
        val command = CarVoiceCommandParser.parseCommand(commandText, CarPreferences.allowTeluguOnRequest.value)
        if (command is CarVoiceCommand.WakeOnly) {
            enterAwakeMode(speakPrompt = false)
            return
        }
        executeCommand(command, primary)
    }

    private fun executeCommand(command: CarVoiceCommand, rawHeard: String) {
        executing = true
        awakeMode = false
        CarAudioFocusBridge.voiceAwakeCommand = false
        // Release recognizer AND duck focus FIRST so PlaybackService starts at FULL volume immediately!
        stopRecognizer()
        abandonDuckFocus()

        CarVoiceStateBus.update {
            it.copy(
                busy = true,
                awakeListening = false,
                rmsLevel = 0f,
                lastHeard = rawHeard,
                statusText = "Running command…",
            )
        }
        serviceScope.launch {
            // Brief settle window so Android finishes tearing down SpeechRecognizer audio focus
            delay(180L)
            var reply = ""
            try {
                when (command) {
                    is CarVoiceCommand.VolumeDown -> {
                        val pct = adjustMusicVolume(-command.stepPercent)
                        reply = "Volume $pct%"
                    }
                    is CarVoiceCommand.VolumeUp -> {
                        val pct = adjustMusicVolume(+command.stepPercent)
                        reply = "Volume $pct%"
                    }
                    is CarVoiceCommand.VolumeSet -> {
                        val pct = setMusicVolumePercent(command.percent)
                        reply = "Volume $pct%"
                    }
                    CarVoiceCommand.Mute -> {
                        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                        if (cur > 0) savedPreMuteVolume = cur
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI)
                        reply = "Muted"
                    }
                    CarVoiceCommand.Unmute -> {
                        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                        val restore = if (savedPreMuteVolume > 0) savedPreMuteVolume else (max * 0.55f).toInt().coerceAtLeast(1)
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, restore, AudioManager.FLAG_SHOW_UI)
                        reply = "Sound on"
                    }
                    CarVoiceCommand.Next -> {
                        ensureController()?.let {
                            it.seekToNextMediaItem()
                            it.playWhenReady = true
                            it.play()
                        }
                        reply = "Next song"
                    }
                    CarVoiceCommand.Previous -> {
                        ensureController()?.let {
                            it.seekToPrevious()
                            it.playWhenReady = true
                            it.play()
                        }
                        reply = "Previous song"
                    }
                    CarVoiceCommand.Pause -> {
                        ensureController()?.pause()
                        reply = "Paused"
                    }
                    CarVoiceCommand.Resume -> {
                        ensureController()?.let {
                            it.playWhenReady = true
                            it.play()
                        }
                        reply = "Playing"
                    }
                    CarVoiceCommand.DownloadCurrent -> {
                        val song = ensureController()?.currentMediaItem?.toSong()
                        if (song != null && song.localUri == null) {
                            Downloads.enqueue(this@HelloMLVoiceService, song, from = "Isai ML Car")
                            reply = "Saving ${song.title.take(26)}"
                        } else if (song != null) {
                            reply = "Already saved offline"
                        } else {
                            reply = "No song playing"
                        }
                    }
                    CarVoiceCommand.OpenDownloads -> {
                        CarVoiceStateBus.emitNav(CarNavEvent.OPEN_DOWNLOADS)
                        reply = "Opening Downloads"
                    }
                    CarVoiceCommand.OpenDevotional -> {
                        CarVoiceStateBus.emitNav(CarNavEvent.OPEN_DEVOTIONAL)
                        reply = "Opening Devotional"
                    }
                    CarVoiceCommand.OpenMaps -> {
                        openGoogleMaps(this@HelloMLVoiceService)
                        CarVoiceStateBus.emitNav(CarNavEvent.OPEN_MAPS)
                        reply = "Opening Google Maps"
                    }
                    CarVoiceCommand.OpenVideo -> {
                        CarVoiceStateBus.emitNav(CarNavEvent.OPEN_VIDEO)
                        reply = "Opening Video"
                    }
                    CarVoiceCommand.CloseVideo -> {
                        CarVoiceStateBus.emitNav(CarNavEvent.CLOSE_VIDEO)
                        reply = "Back to Audio"
                    }
                    is CarVoiceCommand.PlaySong -> {
                        reply = resolveAndAutoPlaySong(command.query, command.allowTelugu)
                    }
                    CarVoiceCommand.WakeOnly -> Unit
                }
            } finally {
                executing = false
                playChime(ToneGenerator.TONE_PROP_ACK)
                if (reply.isNotBlank()) {
                    CarVoiceStateBus.update {
                        it.copy(busy = false, lastReply = reply, statusText = reply)
                    }
                    if (CarPreferences.ttsReply.value) {
                        speakShort(reply)
                    }
                } else {
                    CarVoiceStateBus.update { it.copy(busy = false) }
                }
                mainHandler.postDelayed({
                    if (!destroyed && !pausedByUser && !awakeMode) {
                        CarVoiceStateBus.update { it.copy(statusText = wakeHint()) }
                    }
                }, 3_400L)
                // If triggered one-shot from floating Maps bubble (and alwaysListen is OFF), stop service cleanly!
                if (oneShotOnly && !CarPreferences.alwaysListen.value) {
                    finishOneShotSession(reply.ifBlank { "Tap Mic to speak" })
                } else {
                    cancelOneShotWatchdog()
                    scheduleRestart(2_000L)
                }
            }
        }
    }

    private suspend fun resolveAndAutoPlaySong(query: String, allowTelugu: Boolean): String {
        val ctrl = ensureController() ?: return "Player starting — try again"
        // 1. Check My Downloads + head-unit local files FIRST (zero buffer + works offline!)
        val offlineLibrary = withContext(Dispatchers.IO) {
            val dl = runCatching { LocalMediaRepository.getDownloadedSongs(this@HelloMLVoiceService) }.getOrDefault(emptyList())
            val local = runCatching { LocalMediaRepository.getLocalMusic(this@HelloMLVoiceService) }.getOrDefault(emptyList())
            (dl + local).distinctBy { it.localUri ?: it.videoId }
        }
        val offlineMatch = CarTamilCatalog.findBestOfflineMatch(query, offlineLibrary)
        val online = isOnlineNow(this)

        if (!online || offlineMatch != null) {
            if (offlineMatch != null) {
                val startIdx = offlineLibrary.indexOfFirst {
                    (it.localUri ?: it.videoId) == (offlineMatch.localUri ?: offlineMatch.videoId)
                }.coerceAtLeast(0)
                ctrl.playSongs(offlineLibrary, startIdx)
                // Explicit guaranteed auto-play!
                ctrl.playWhenReady = true
                ctrl.prepare()
                ctrl.play()
                CarVoiceStateBus.emitLibraryRefresh()
                return "Playing offline: ${offlineMatch.title.take(28)}"
            }
            return "Offline — \"$query\" not in Downloads"
        }

        // 2. Online strictly-Tamil (or explicit Telugu) YouTube Music search with timeout + socket-evict retry!
        val localizedQuery = CarTamilCatalog.localizeQuery(query, allowTelugu)
        val filtered = withContext(Dispatchers.IO) {
            suspend fun trySearch(filter: SearchFilter): List<com.music.bitchord.data.model.Song> {
                val res = withTimeoutOrNull(9_000L) {
                    val p = YtMusicRepository.searchPage(localizedQuery, filter, anonymous = true).getOrNull()
                    val r = p?.rows.orEmpty().mapNotNull { row ->
                        when (row) {
                            is SearchResult.TopTrack -> row.song
                            is SearchResult.Track -> row.song
                            is SearchResult.Browse -> null
                        }
                    }
                    CarTamilCatalog.filterAllowed(r, allowTelugu)
                }
                return res.orEmpty()
            }
            var hits = trySearch(SearchFilter.SONGS)
            if (hits.isEmpty()) {
                Http.evictConnections()
                hits = trySearch(SearchFilter.SONGS)
            }
            if (hits.isNotEmpty()) return@withContext hits
            trySearch(SearchFilter.ALL)
        }
        if (filtered.isEmpty()) {
            return if (allowTelugu) "No Tamil/Telugu match for \"$query\"" else "No Tamil song found for \"$query\""
        }
        val queue = filtered.take(20)
        ctrl.playSongs(queue, 0)
        // Explicit guaranteed auto-play so Dad NEVER has to tap Play manually!
        ctrl.playWhenReady = true
        ctrl.prepare()
        ctrl.play()
        // Close video overlay if needed? Leave user's video mode choice intact.
        return "Playing ${queue.first().title.take(28)}"
    }

    private fun adjustMusicVolume(deltaPercent: Int): Int {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val step = kotlin.math.max(1, kotlin.math.round(max * (kotlin.math.abs(deltaPercent) / 100f)).toInt())
        val next = (cur + if (deltaPercent >= 0) step else -step).coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, AudioManager.FLAG_SHOW_UI)
        return (next * 100f / max).toInt()
    }

    private fun setMusicVolumePercent(percent: Int): Int {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = kotlin.math.round(max * (percent.coerceIn(0, 100) / 100f)).toInt()
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
        return (target * 100f / max).toInt()
    }

    private fun requestDuckFocus() {
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs)
                .setAcceptsDelayedFocusGain(false)
                .build()
            duckFocusRequest = req
            audioManager.requestAudioFocus(req)
        }
    }

    private fun abandonDuckFocus() {
        duckFocusRequest?.let { req ->
            runCatching { audioManager.abandonAudioFocusRequest(req) }
        }
        duckFocusRequest = null
    }

    private fun playChime(tone: Int) {
        // v4: Silent! Zero annoying "tidin-tidin" beeps while driving.
    }

    private fun speakShort(text: String) {
        if (!ttsReady) return
        speakingUntilMs = System.currentTimeMillis() + (900L + text.length * 42L).coerceAtMost(3_000L)
        runCatching {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "isaiml_car_${System.currentTimeMillis()}")
        }
    }

    private fun startAsForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, CarMainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, HelloMLVoiceService::class.java).setAction(ACTION_TOGGLE_PAUSE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val awakeIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, HelloMLVoiceService::class.java).setAction(ACTION_TRIGGER_AWAKE),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_logo)
            .setContentTitle("ML Royal Home · Car Voice")
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .addAction(0, "Speak", awakeIntent)
            .addAction(0, if (pausedByUser) "Resume" else "Pause Mic", pauseIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "LM Car Hands-Free Voice",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Hands-free Tamil voice commands while driving"
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    override fun onDestroy() {
        destroyed = true
        CarAudioFocusBridge.voiceStandbyActive = false
        CarAudioFocusBridge.voiceAwakeCommand = false
        mainHandler.removeCallbacksAndMessages(null)
        stopRecognizer()
        abandonDuckFocus()
        runCatching { tts?.stop(); tts?.shutdown() }
        runCatching { toneGen?.release() }
        runCatching { controller?.release() }
        serviceScope.cancel()
        CarVoiceStateBus.update {
            it.copy(running = false, awakeListening = false, busy = false, rmsLevel = 0f)
        }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "isaiml_car_voice"
        private const val NOTIF_ID = 4109
        const val ACTION_START = "com.music.bitchord.car.START_VOICE"
        const val ACTION_STOP = "com.music.bitchord.car.STOP_VOICE"
        const val ACTION_TOGGLE_PAUSE = "com.music.bitchord.car.PAUSE_TOGGLE"
        const val ACTION_RESUME = "com.music.bitchord.car.RESUME_VOICE"
        const val ACTION_TRIGGER_AWAKE = "com.music.bitchord.car.TRIGGER_AWAKE"
        const val ACTION_ONE_SHOT_VOICE = "com.music.bitchord.car.ONE_SHOT_VOICE"
        const val ACTION_PAUSE_FOR_MANUAL = "com.music.bitchord.car.PAUSE_FOR_MANUAL"
        const val ACTION_RESUME_AFTER_MANUAL = "com.music.bitchord.car.RESUME_AFTER_MANUAL"

        fun triggerOneShotOverMaps(context: Context) {
            if (!hasMicPermission(context)) return
            val i = Intent(context, HelloMLVoiceService::class.java).setAction(ACTION_ONE_SHOT_VOICE)
            runCatching { ContextCompat.startForegroundService(context, i) }
        }

        fun pauseForManual(context: Context) {
            if (!hasMicPermission(context)) return
            val i = Intent(context, HelloMLVoiceService::class.java).setAction(ACTION_PAUSE_FOR_MANUAL)
            runCatching { ContextCompat.startForegroundService(context, i) }
        }

        fun resumeAfterManual(context: Context) {
            if (!hasMicPermission(context)) return
            val i = Intent(context, HelloMLVoiceService::class.java).setAction(ACTION_RESUME_AFTER_MANUAL)
            runCatching { ContextCompat.startForegroundService(context, i) }
        }

        fun hasMicPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED

        fun isOnlineNow(context: Context): Boolean {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            // Do NOT demand NET_CAPABILITY_VALIDATED — car head units & mobile hotspots
            // frequently drop VALIDATED even while YouTube Music works at full speed!
            val active = cm.activeNetwork
            if (active != null) {
                val caps = cm.getNetworkCapabilities(active)
                if (caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    return true
                }
            }
            return runCatching {
                @Suppress("DEPRECATION")
                cm.allNetworks.any { n ->
                    val caps = cm.getNetworkCapabilities(n)
                    caps != null &&
                        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
                }
            }.getOrDefault(false)
        }

        fun openGoogleMaps(context: Context): Boolean {
            val launch = context.packageManager.getLaunchIntentForPackage("com.google.android.apps.maps")
            return if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(launch) }.isSuccess
            } else {
                false
            }
        }

        fun start(context: Context) {
            if (!hasMicPermission(context)) return
            val i = Intent(context, HelloMLVoiceService::class.java).setAction(ACTION_START)
            runCatching { ContextCompat.startForegroundService(context, i) }
        }

        fun stop(context: Context) {
            runCatching { context.stopService(Intent(context, HelloMLVoiceService::class.java)) }
        }

        fun triggerAwake(context: Context) {
            if (!hasMicPermission(context)) return
            val i = Intent(context, HelloMLVoiceService::class.java).setAction(ACTION_TRIGGER_AWAKE)
            runCatching { ContextCompat.startForegroundService(context, i) }
        }

        fun togglePause(context: Context) {
            if (!hasMicPermission(context)) return
            val i = Intent(context, HelloMLVoiceService::class.java).setAction(ACTION_TOGGLE_PAUSE)
            runCatching { ContextCompat.startForegroundService(context, i) }
        }
    }
}
