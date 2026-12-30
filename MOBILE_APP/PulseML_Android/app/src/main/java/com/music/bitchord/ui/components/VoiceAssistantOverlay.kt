package com.music.bitchord.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil3.compose.AsyncImage
import com.music.bitchord.data.Http
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Request
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val VOICE_QUICK_PROMPTS = listOf(
    "Tamil songs",
    "Rathinamo",
    "90s Tamil classics",
    "AR Rahman melody",
    "Anirudh trending",
    "Telugu hits",
    "Workout energy",
)

private val VOICE_LANG_OPTIONS = listOf(
    "auto" to "Auto",
    "ta-IN" to "தமிழ்",
    "en-IN" to "EN",
)

private enum class VoiceCommandAction { PLAY, PAUSE, NEXT, PREVIOUS }

private data class ParsedVoiceInput(
    val command: VoiceCommandAction? = null,
    val searchQuery: String = "",
)

private data class LyricCandidate(
    val trackName: String,
    val artistName: String,
)

private fun parseVoiceInput(raw: String): ParsedVoiceInput {
    val clean = raw.trim().replace(Regex("\\s+"), " ")
    if (clean.isEmpty()) return ParsedVoiceInput()
    val lower = clean.lowercase(Locale.ROOT)
    return when {
        lower in setOf("pause", "stop", "stop music", "pause music", "pause song", "stop song") ->
            ParsedVoiceInput(command = VoiceCommandAction.PAUSE)
        lower in setOf("play", "resume", "resume music", "continue", "unpause") ->
            ParsedVoiceInput(command = VoiceCommandAction.PLAY)
        lower in setOf("next", "next song", "skip", "skip song", "next track") ->
            ParsedVoiceInput(command = VoiceCommandAction.NEXT)
        lower in setOf("previous", "prev", "previous song", "back", "last song") ->
            ParsedVoiceInput(command = VoiceCommandAction.PREVIOUS)
        else -> {
            val stripped = clean
                .replace(Regex("^(hey isai|ok isai|isai|play me|play some|play|search for|search|find me|find|put on|sing)\\s+", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s+(play pannu|podu|songs play|please)$", RegexOption.IGNORE_CASE), "")
                .trim()
            ParsedVoiceInput(searchQuery = stripped.ifBlank { clean })
        }
    }
}

private suspend fun queryLrcLibLyrics(snippet: String): List<LyricCandidate> = withContext(Dispatchers.IO) {
    runCatching {
        val encoded = URLEncoder.encode(snippet, "UTF-8")
        val req = Request.Builder()
            .url("https://lrclib.net/api/search?q=$encoded")
            .header("User-Agent", "IsaiML/1.12 (https://music.loganathanm.in)")
            .build()
        val json = Json { ignoreUnknownKeys = true }
        Http.client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return@use emptyList()
            val arr = json.parseToJsonElement(res.body.string()) as? JsonArray ?: return@use emptyList()
            arr.take(5).mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val track = obj["trackName"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                val artist = obj["artistName"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                if (track.isBlank()) null else LyricCandidate(track, artist)
            }
        }
    }.getOrDefault(emptyList())
}

private fun extractSongs(rows: List<SearchResult>?): List<Song> = rows.orEmpty().mapNotNull { row ->
    when (row) {
        is SearchResult.TopTrack -> row.song
        is SearchResult.Track -> row.song
        is SearchResult.Browse -> null
    }
}

/**
 * Floating iOS Siri-inspired transparent Liquid Glass voice music assistant
 * with full 4-edge Gemini-style flowing glow and working lyric matching for
 * Voice Search, Listen & Find, and Sing a Song.
 */
@Composable
fun VoiceAssistantOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    onPlaySong: (Song) -> Unit,
    onPausePlayback: () -> Unit,
    onResumePlayback: () -> Unit,
    onNextTrack: () -> Unit,
    onPreviousTrack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val keyboard = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var speechAvailable by remember { mutableStateOf(SpeechRecognizer.isRecognitionAvailable(context)) }
    var isListening by remember { mutableStateOf(false) }
    var voiceMode by remember { mutableStateOf("ask") } // ask | listen | sing
    var langMode by remember { mutableStateOf("auto") }
    var spokenText by remember { mutableStateOf("") }
    var typedInput by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("Tap the mic and ask for any song") }
    var rmsLevel by remember { mutableFloatStateOf(0f) }
    var isSearching by remember { mutableStateOf(false) }
    var hasBestMatch by remember { mutableStateOf(false) }
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var showSuggestions by remember { mutableStateOf(true) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    fun performSearch(rawQuery: String, modeOverride: String = voiceMode) {
        val parsed = parseVoiceInput(rawQuery)
        if (modeOverride == "ask") {
            when (parsed.command) {
                VoiceCommandAction.PAUSE -> {
                    statusText = "Paused playback"
                    onPausePlayback()
                    return
                }
                VoiceCommandAction.PLAY -> {
                    statusText = "Resuming playback"
                    onResumePlayback()
                    onDismiss()
                    return
                }
                VoiceCommandAction.NEXT -> {
                    statusText = "Skipping to next song"
                    onNextTrack()
                    return
                }
                VoiceCommandAction.PREVIOUS -> {
                    statusText = "Going to previous song"
                    onPreviousTrack()
                    return
                }
                null -> Unit
            }
        }
        val query = parsed.searchQuery.trim()
        if (query.isEmpty()) return

        spokenText = rawQuery.trim()
        typedInput = query
        showSuggestions = false
        searchJob?.cancel()
        searchJob = scope.launch {
            isSearching = true
            hasBestMatch = false
            val isLyricMode = modeOverride == "listen" || modeOverride == "sing"
            statusText = when (modeOverride) {
                "listen" -> "Matching heard lyrics for \"$query\"…"
                "sing" -> "Finding song from sung lyrics…"
                else -> "Searching songs for \"$query\"…"
            }

            if (isLyricMode) {
                val (lrcHits, ytLyrics, ytDirect) = coroutineScope {
                    val lrc = async { queryLrcLibLyrics(query) }
                    val yl = async { YtMusicRepository.searchPage("$query lyrics", SearchFilter.SONGS, anonymous = false) }
                    val yd = async { YtMusicRepository.searchPage(query, SearchFilter.ALL, anonymous = false) }
                    Triple(lrc.await(), extractSongs(yl.await().getOrNull()?.rows), extractSongs(yd.await().getOrNull()?.rows))
                }
                val bestResolved = mutableListOf<Song>()
                // Resolve top LRCLIB lyric match on YouTube Music for accurate #1 Best Match!
                lrcHits.firstOrNull()?.let { top ->
                    val lookup = "${top.trackName} ${top.artistName}".trim()
                    val resolved = extractSongs(
                        YtMusicRepository.searchPage(lookup, SearchFilter.SONGS, anonymous = false).getOrNull()?.rows,
                    )
                    resolved.firstOrNull()?.let { bestResolved += it }
                }
                val merged = (bestResolved + ytDirect + ytLyrics).distinctBy { it.videoId }.take(12)
                songs = merged
                hasBestMatch = bestResolved.isNotEmpty() || (ytDirect.isNotEmpty() && merged.isNotEmpty())
                isSearching = false
                statusText = when {
                    merged.isEmpty() -> "Couldn't match \"$query\" — try singing a few clearer words"
                    bestResolved.isNotEmpty() -> "Best match found from lyrics!"
                    else -> "Best matches for \"$query\""
                }
            } else {
                val firstAttempt = YtMusicRepository.searchPage(query, SearchFilter.SONGS, anonymous = false)
                var found = extractSongs(firstAttempt.getOrNull()?.rows)
                if (found.isEmpty()) {
                    val fallback = YtMusicRepository.searchPage(query, SearchFilter.ALL, anonymous = false)
                    found = extractSongs(fallback.getOrNull()?.rows)
                }
                songs = found.distinctBy { it.videoId }.take(12)
                hasBestMatch = songs.isNotEmpty()
                isSearching = false
                statusText = when {
                    firstAttempt.isFailure && songs.isEmpty() -> "Couldn't reach music search. Check your connection."
                    songs.isEmpty() -> "No songs found for \"$query\". Try another voice query."
                    else -> "Top matches for \"$query\""
                }
            }
        }
    }

    fun stopListening() {
        runCatching { recognizer?.stopListening() }
        isListening = false
        rmsLevel = 0f
    }

    fun startListening(modeOverride: String = voiceMode, langOverride: String = langMode) {
        if (!speechAvailable) {
            statusText = "Voice recognition unavailable — type lyrics or song below"
            return
        }
        haptics.play(Haptic.Select)
        showSuggestions = false
        runCatching {
            recognizer?.stopListening()
            recognizer?.destroy()
        }
        recognizer = null

        runCatching {
            val sr = SpeechRecognizer.createSpeechRecognizer(context).also { created ->
                created.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isListening = true
                        statusText = when (modeOverride) {
                            "listen" -> "Listening to music around you…"
                            "sing" -> "Sing a few lyric lines…"
                            else -> "Listening…"
                        }
                    }

                    override fun onBeginningOfSpeech() {
                        isListening = true
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        rmsLevel = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) = Unit

                    override fun onEndOfSpeech() {
                        isListening = false
                        rmsLevel = 0f
                    }

                    override fun onError(error: Int) {
                        isListening = false
                        rmsLevel = 0f
                        // If we captured a partial transcript during Sing/Listen, still search it!
                        val partialSaved = spokenText.trim()
                        if ((modeOverride == "listen" || modeOverride == "sing") && partialSaved.length >= 3 &&
                            (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                        ) {
                            performSearch(partialSaved, modeOverride)
                            return
                        }
                        statusText = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                                if (songs.isEmpty()) "Didn't catch words — tap mic or try தமிழ்/EN pill" else "Tap mic to search again"
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                                "Microphone permission is required"
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Network error — check internet or type below"
                            else -> "Tap the mic to speak again"
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        isListening = false
                        rmsLevel = 0f
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                        val text = matches.firstOrNull()?.trim().orEmpty().ifBlank { spokenText.trim() }
                        if (text.isNotEmpty()) {
                            spokenText = text
                            typedInput = text
                            performSearch(text, modeOverride)
                        } else {
                            statusText = "Didn't hear any words — tap mic to try again"
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (partial.isNotEmpty()) {
                            spokenText = partial
                            typedInput = partial
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) = Unit
                })
                recognizer = created
            }

            val isLyricMode = modeOverride == "listen" || modeOverride == "sing"
            val localeTag = when (langOverride) {
                "ta-IN" -> "ta-IN"
                "en-IN" -> "en-IN"
                else -> Locale.getDefault().toLanguageTag()
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                if (isLyricMode) {
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 3500L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 4000L)
                }
                putExtra(RecognizerIntent.EXTRA_PROMPT, if (isLyricMode) "Sing or play song lyrics…" else "Ask Isai for a song…")
            }
            sr.startListening(intent)
            isListening = true
            statusText = when (modeOverride) {
                "listen" -> "Listening to music around you…"
                "sing" -> "Sing a few lyric lines…"
                else -> "Listening…"
            }
        }.onFailure {
            isListening = false
            speechAvailable = false
            statusText = "Voice recognition unavailable — type lyrics or song below"
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            startListening()
        } else {
            statusText = "Allow microphone access to use voice search, or type below"
        }
    }

    LaunchedEffect(visible) {
        if (visible) {
            IsaiMLVoiceChime.playActivate()
            voiceMode = "ask"
            spokenText = ""
            typedInput = ""
            songs = emptyList()
            hasBestMatch = false
            showSuggestions = true
            if (hasAudioPermission) {
                startListening("ask", langMode)
            } else {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        } else {
            searchJob?.cancel()
            stopListening()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            searchJob?.cancel()
            runCatching {
                recognizer?.stopListening()
                recognizer?.destroy()
            }
            recognizer = null
        }
    }

    BackHandler(enabled = visible) {
        stopListening()
        onDismiss()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + slideInVertically(tween(340, easing = FastOutSlowInEasing)) { -it / 5 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { -it / 5 },
        modifier = modifier,
    ) {
        val infinite = rememberInfiniteTransition(label = "geminiAura")
        val phase by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(3800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "geminiPhase",
        )
        val idlePulse by infinite.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "geminiPulse",
        )
        val smoothedRms by animateFloatAsState(
            targetValue = if (isListening) (0.30f + rmsLevel * 0.70f) else 0f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "geminiRms",
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                // Light transparent glass scrim so your page shines right through!
                .background(Color.Black.copy(alpha = 0.28f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        stopListening()
                        onDismiss()
                    },
                ),
        ) {
            // Full mobile 4-edge Gemini-style colorful glowing border!
            GeminiEdgeGlow(
                active = true,
                intensity = if (isListening) 0.78f + smoothedRms * 0.22f else if (isSearching) 0.72f else 0.45f,
                phase = phase,
                modifier = Modifier.fillMaxSize(),
            )

            // True crystal-clear transparent Liquid Glass panel at top!
            val cardShape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp, bottomStart = 30.dp, bottomEnd = 30.dp)
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .imePadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF0E1018).copy(alpha = 0.44f),
                                Color(0xFF121420).copy(alpha = 0.36f),
                                Color(0xFF0A0B12).copy(alpha = 0.46f),
                            ),
                        ),
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.52f),
                                Color(0xFF00D4FF).copy(alpha = 0.32f),
                                Color(0xFFA855F7).copy(alpha = 0.30f),
                                Color(0xFFFF375F).copy(alpha = 0.34f),
                                Color.White.copy(alpha = 0.22f),
                            ),
                        ),
                        shape = cardShape,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                // Header: animated Siri orb + status + Language chip + Close
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    IsaiMLSiriOrbIcon(active = isListening || isSearching, size = 30.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (isListening) statusText else statusText,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    // Compact language switcher (Auto / தமிழ் / EN) for accurate Tamil lyric capture
                    Text(
                        text = VOICE_LANG_OPTIONS.firstOrNull { it.first == langMode }?.second ?: "Auto",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .border(0.6.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                            .clickable {
                                val idx = VOICE_LANG_OPTIONS.indexOfFirst { it.first == langMode }
                                val next = VOICE_LANG_OPTIONS[(idx + 1) % VOICE_LANG_OPTIONS.size].first
                                langMode = next
                                if (isListening) startListening(voiceMode, next)
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable {
                                stopListening()
                                onDismiss()
                            },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                // Mode switcher pills: Voice Search | Listen & Find | Sing a Song
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "ask" to "Voice Search",
                        "listen" to "Listen & Find",
                        "sing" to "Sing a Song",
                    ).forEach { (id, label) ->
                        val active = voiceMode == id
                        Text(
                            text = label,
                            fontSize = 11.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) Color.White else Color.White.copy(alpha = 0.80f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (active) {
                                        Brush.linearGradient(listOf(Color(0xFF3B82F6), Color(0xFFFF375F)))
                                    } else {
                                        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.14f), Color.White.copy(alpha = 0.10f)))
                                    },
                                )
                                .border(
                                    0.6.dp,
                                    Color.White.copy(alpha = if (active) 0.45f else 0.18f),
                                    CircleShape,
                                )
                                .clickable {
                                    voiceMode = id
                                    spokenText = ""
                                    songs = emptyList()
                                    hasBestMatch = false
                                    statusText = when (id) {
                                        "listen" -> "Hold near speaker — matching lyrics…"
                                        "sing" -> "Sing lyrics like \"Rathinamo\"…"
                                        else -> "Speak a song, language, or mood"
                                    }
                                    if (hasAudioPermission) startListening(id, langMode)
                                    else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                val displayTranscript = spokenText.ifBlank {
                    when (voiceMode) {
                        "listen" -> if (isListening) "Listening to song playing…" else "Tap mic & play a song to match lyrics."
                        "sing" -> if (isListening) "Sing a lyric line (e.g. Rathinamo)…" else "Sing lyrics to find the best match."
                        else -> if (isListening) "Speak a song, artist, or mood…" else "Ask Isai to play any song."
                    }
                }
                Text(
                    text = buildAnnotatedString {
                        val words = displayTranscript.split(" ")
                        words.forEachIndexed { idx, word ->
                            if (idx > 0) append(" ")
                            val highlight = spokenText.isNotBlank() && idx == words.lastIndex
                            withStyle(
                                SpanStyle(
                                    color = if (spokenText.isBlank()) Color.White.copy(alpha = 0.72f)
                                    else if (highlight) Color(0xFF7DD3FC) else Color.White,
                                    fontWeight = if (spokenText.isBlank()) FontWeight.Medium else FontWeight.Bold,
                                ),
                            ) {
                                append(word)
                            }
                        }
                    },
                    style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp, lineHeight = 28.sp),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(Modifier.height(12.dp))

                if (showSuggestions && songs.isEmpty() && !isSearching) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        VOICE_QUICK_PROMPTS.forEach { prompt ->
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                                color = Color.White,
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .border(0.6.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(percent = 50))
                                    .clickable {
                                        stopListening()
                                        performSearch(prompt, if (prompt == "Rathinamo") "sing" else voiceMode)
                                    }
                                    .padding(horizontal = 13.dp, vertical = 7.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                if (isSearching) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(0.6.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(22.dp)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                color = Color(0xFF38BDF8),
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = if (voiceMode == "ask") "Finding best matches…" else "Scanning lyrics for best match…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.90f),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                } else if (songs.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 290.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF0E1018).copy(alpha = 0.56f))
                            .border(0.7.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(22.dp)),
                    ) {
                        LazyColumn(
                            contentPadding = PaddingValues(vertical = 6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            itemsIndexed(songs, key = { _, s -> s.videoId }) { index, song ->
                                VoiceSongResultRow(
                                    song = song,
                                    isBestMatch = hasBestMatch && index == 0,
                                    onClick = {
                                        haptics.play(Haptic.Select)
                                        stopListening()
                                        onPlaySong(song)
                                        onDismiss()
                                    },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                // Bottom Siri glass bar: [+]  [ Ask Isai / Type lyrics ]  [ Mic ]
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                            .clickable {
                                haptics.play(Haptic.Select)
                                stopListening()
                                spokenText = ""
                                typedInput = ""
                                songs = emptyList()
                                hasBestMatch = false
                                showSuggestions = true
                                statusText = "Tap a suggestion or speak any song"
                            },
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Reset", tint = Color.White, modifier = Modifier.size(22.dp))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(Color.White.copy(alpha = 0.13f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.26f), RoundedCornerShape(percent = 50))
                            .padding(horizontal = 16.dp),
                    ) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (typedInput.isEmpty()) {
                                Text(
                                    text = if (voiceMode == "ask") "Ask Isai" else "Type lyrics (e.g. Rathinamo)",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 14.5.sp),
                                    color = Color.White.copy(alpha = 0.65f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = typedInput,
                                onValueChange = { typedInput = it },
                                singleLine = true,
                                textStyle = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                                cursorBrush = SolidColor(Color(0xFF38BDF8)),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        keyboard?.hide()
                                        stopListening()
                                        performSearch(typedInput, voiceMode)
                                    },
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (typedInput.isNotBlank()) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable {
                                        keyboard?.hide()
                                        stopListening()
                                        performSearch(typedInput, voiceMode)
                                    },
                            )
                        }
                    }

                    val micScale = if (isListening) 1f + smoothedRms * 0.14f + (idlePulse - 1f) * 0.35f else 1f
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .graphicsLayer {
                                scaleX = micScale
                                scaleY = micScale
                            }
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    if (isListening) listOf(Color(0xFF00D4FF), Color(0xFFA855F7), Color(0xFFFF375F))
                                    else listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.12f)),
                                ),
                            )
                            .border(
                                width = 1.dp,
                                color = if (isListening) Color.White.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.28f),
                                shape = CircleShape,
                            )
                            .clickable {
                                keyboard?.hide()
                                if (isListening) {
                                    stopListening()
                                    if (typedInput.isNotBlank()) performSearch(typedInput, voiceMode)
                                } else if (hasAudioPermission) {
                                    startListening(voiceMode, langMode)
                                } else {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (isListening) "Stop" else "Speak",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceSongResultRow(
    song: Song,
    isBestMatch: Boolean,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isBestMatch) Modifier.background(Color(0xFF38BDF8).copy(alpha = 0.12f)) else Modifier,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        AsyncImage(
            model = song.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.10f)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isBestMatch) {
                    Text(
                        text = "BEST MATCH",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF04101C),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFFA855F7))),
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = buildString {
                    append(song.artist.ifBlank { "Song" })
                    if (!song.durationText.isNullOrBlank()) {
                        append(" · ")
                        append(song.durationText)
                    }
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp),
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Color(0xFFFF375F).copy(alpha = 0.25f)),
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Play",
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Full mobile 4-edge flowing Gemini-style luminous colorful glow border.
 * Sweeps cyan -> electric blue -> violet -> rose pink -> warm amber smoothly
 * around all four rounded screen edges with a soft outer bloom + sharp core stroke.
 */
@Composable
private fun GeminiEdgeGlow(
    active: Boolean,
    intensity: Float,
    phase: Float,
    modifier: Modifier = Modifier,
) {
    val alpha by animateFloatAsState(
        targetValue = if (active) intensity.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(240),
        label = "geminiEdgeAlpha",
    )
    Canvas(modifier = modifier) {
        if (alpha <= 0.01f) return@Canvas
        val w = size.width
        val h = size.height
        val angle = phase * 2f * PI.toFloat()
        val sx = w * 0.5f + cos(angle) * w * 0.55f
        val sy = h * 0.5f + sin(angle) * h * 0.55f
        val ex = w * 0.5f - cos(angle) * w * 0.55f
        val ey = h * 0.5f - sin(angle) * h * 0.55f
        val palette = listOf(
            Color(0xFF00D4FF),
            Color(0xFF4285F4),
            Color(0xFF9B72CB),
            Color(0xFFFF375F),
            Color(0xFFFF9F0A),
            Color(0xFF00D4FF),
        )
        val brush = Brush.linearGradient(
            colors = palette.map { it.copy(alpha = alpha) },
            start = Offset(sx, sy),
            end = Offset(ex, ey),
        )
        val corner = 38.dp.toPx()
        // Outer diffused Gemini glow bloom
        drawRoundRect(
            brush = brush,
            topLeft = Offset(0f, 0f),
            size = Size(w, h),
            cornerRadius = CornerRadius(corner, corner),
            alpha = 0.42f,
            style = Stroke(width = 16.dp.toPx()),
        )
        // Mid vibrant halo
        drawRoundRect(
            brush = brush,
            topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
            size = Size(w - 2.dp.toPx(), h - 2.dp.toPx()),
            cornerRadius = CornerRadius(corner, corner),
            alpha = 0.70f,
            style = Stroke(width = 7.dp.toPx()),
        )
        // Crisp luminous inner edge
        drawRoundRect(
            brush = brush,
            topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
            size = Size(w - 4.dp.toPx(), h - 4.dp.toPx()),
            cornerRadius = CornerRadius(corner, corner),
            alpha = 0.96f,
            style = Stroke(width = 2.5.dp.toPx()),
        )
    }
}
