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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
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
import androidx.compose.ui.geometry.Offset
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
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.Song
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

private val VOICE_QUICK_PROMPTS = listOf(
    "Tamil songs",
    "90s Tamil classics",
    "Telugu hits",
    "AR Rahman melody",
    "Anirudh trending",
    "Hindi chill",
    "Workout energy",
)

private enum class VoiceCommandAction { PLAY, PAUSE, NEXT, PREVIOUS }

private data class ParsedVoiceInput(
    val command: VoiceCommandAction? = null,
    val searchQuery: String = "",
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
                .replace(Regex("^(hey isai|ok isai|isai|play me|play some|play|search for|search|find me|find|put on)\\s+", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s+(play pannu|podu|songs play|please)$", RegexOption.IGNORE_CASE), "")
                .trim()
            ParsedVoiceInput(searchQuery = stripped.ifBlank { clean })
        }
    }
}

/**
 * Floating iOS Siri-inspired Liquid Glass voice music assistant.
 * Renders live spoken transcript at the top, playable song cards underneath,
 * and a sleek `+` / `Ask Isai` / glowing animated Mic bar at the bottom.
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
    var spokenText by remember { mutableStateOf("") }
    var typedInput by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("Tap the mic and ask for any song") }
    var rmsLevel by remember { mutableFloatStateOf(0f) }
    var isSearching by remember { mutableStateOf(false) }
    var songs by remember { mutableStateOf<List<Song>>(emptyList()) }
    var showSuggestions by remember { mutableStateOf(true) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    fun performSearch(rawQuery: String) {
        val parsed = parseVoiceInput(rawQuery)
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
        val query = parsed.searchQuery.trim()
        if (query.isEmpty()) return

        spokenText = rawQuery.trim()
        typedInput = query
        showSuggestions = false
        searchJob?.cancel()
        searchJob = scope.launch {
            isSearching = true
            statusText = "Searching songs for \"$query\"..."
            val firstAttempt = YtMusicRepository.searchPage(query, SearchFilter.SONGS, anonymous = false)
            var found = firstAttempt.getOrNull()?.rows.orEmpty().mapNotNull { row ->
                when (row) {
                    is SearchResult.TopTrack -> row.song
                    is SearchResult.Track -> row.song
                    is SearchResult.Browse -> null
                }
            }
            if (found.isEmpty()) {
                val fallback = YtMusicRepository.searchPage(query, SearchFilter.ALL, anonymous = false)
                found = fallback.getOrNull()?.rows.orEmpty().mapNotNull { row ->
                    when (row) {
                        is SearchResult.TopTrack -> row.song
                        is SearchResult.Track -> row.song
                        is SearchResult.Browse -> null
                    }
                }
            }
            songs = found.distinctBy { it.videoId }.take(12)
            isSearching = false
            statusText = when {
                firstAttempt.isFailure && songs.isEmpty() -> "Couldn't reach music search. Check your connection."
                songs.isEmpty() -> "No songs found for \"$query\". Try another voice query."
                else -> "Top matches for \"$query\""
            }
        }
    }

    fun stopListening() {
        runCatching { recognizer?.stopListening() }
        isListening = false
        rmsLevel = 0f
    }

    fun startListening() {
        if (!speechAvailable) {
            statusText = "Voice recognition unavailable — type your song below"
            return
        }
        haptics.play(Haptic.Select)
        showSuggestions = false
        runCatching {
            val sr = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { created ->
                created.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isListening = true
                        statusText = "Listening..."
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
                        if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                            statusText = if (songs.isEmpty()) "Didn't catch that — tap the mic to try again" else "Tap mic to search again"
                        } else if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                            statusText = "Microphone permission is required for voice search"
                        } else if (error == SpeechRecognizer.ERROR_NETWORK || error == SpeechRecognizer.ERROR_NETWORK_TIMEOUT) {
                            statusText = "Network error — check internet or type below"
                        } else {
                            statusText = "Tap the mic to speak again"
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        isListening = false
                        rmsLevel = 0f
                        val text = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()
                        if (text.isNotEmpty()) {
                            spokenText = text
                            typedInput = text
                            performSearch(text)
                        } else {
                            statusText = "Didn't hear any words — tap the mic to try again"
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
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask Isai for a song...")
            }
            sr.startListening(intent)
            isListening = true
            statusText = "Listening..."
        }.onFailure {
            isListening = false
            speechAvailable = false
            statusText = "Voice recognition unavailable — type your song below"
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
            showSuggestions = true
            if (hasAudioPermission) {
                startListening()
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
        enter = fadeIn(tween(220)) + slideInVertically(tween(340, easing = FastOutSlowInEasing)) { it / 5 },
        exit = fadeOut(tween(180)) + slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it / 5 },
        modifier = modifier,
    ) {
        val infinite = rememberInfiniteTransition(label = "siriAura")
        val sweepShift by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(4200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "siriSweep",
        )
        val idlePulse by infinite.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "siriPulse",
        )
        val smoothedRms by animateFloatAsState(
            targetValue = if (isListening) (0.28f + rmsLevel * 0.72f) else 0f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "siriRms",
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        stopListening()
                        onDismiss()
                    },
                ),
        ) {
            // Subtle Siri-like luminous border around screen edges while listening
            SiriEdgeGlow(
                active = isListening || isSearching,
                intensity = if (isListening) 0.55f + smoothedRms * 0.45f else if (isSearching) 0.45f else 0.22f,
                phase = sweepShift,
                modifier = Modifier.fillMaxSize(),
            )

            // Floating Siri-inspired Liquid Glass panel rising cleanly above the bottom dock
            val cardShape = RoundedCornerShape(30.dp)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .imePadding()
                    .padding(start = 14.dp, end = 14.dp, bottom = 92.dp)
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF0A0F1D).copy(alpha = 0.88f),
                                Color(0xFF0D1426).copy(alpha = 0.90f),
                                Color(0xFF070A12).copy(alpha = 0.94f),
                            ),
                        ),
                    )
                    .border(
                        width = if (isListening) 1.5.dp else 1.dp,
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color(0xFF0A84FF).copy(alpha = if (isListening) 0.95f else 0.40f),
                                Color(0xFFBF5AF2).copy(alpha = if (isListening) 0.90f else 0.35f),
                                Color(0xFFFF375F).copy(alpha = if (isListening) 0.85f else 0.28f),
                                Color(0xFF64D2FF).copy(alpha = if (isListening) 0.95f else 0.38f),
                                Color(0xFF0A84FF).copy(alpha = if (isListening) 0.95f else 0.40f),
                            ),
                        ),
                        shape = cardShape,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(horizontal = 18.dp, vertical = 18.dp),
            ) {
                // Header row: Siri glowing emblem + status + close button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF0A84FF), Color(0xFFBF5AF2), Color(0xFFFF375F)),
                                ),
                            ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = if (isListening) "Listening…" else statusText,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                        color = Color.White.copy(alpha = 0.70f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable {
                                stopListening()
                                onDismiss()
                            },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Prominent animated Siri orb + live transcript headline
                val displayTranscript = spokenText.ifBlank {
                    when (voiceMode) {
                        "listen" -> if (isListening) "Listening to music around you…" else "Tap mic & play a song to match lyrics"
                        "sing" -> if (isListening) "Sing or hum a few lyric lines…" else "Sing lyrics to find the exact track"
                        else -> if (isListening) "Speak a song, artist, or mood…" else "Ask Isai to play any song."
                    }
                }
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
                            color = if (active) Color(0xFF040914) else Color.White.copy(alpha = 0.78f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (active) Color(0xFF64D2FF) else Color.White.copy(alpha = 0.09f),
                                )
                                .clickable {
                                    voiceMode = id
                                    spokenText = ""
                                    statusText = when (id) {
                                        "listen" -> "Hold near speaker — matching heard lyrics"
                                        "sing" -> "Sing a memorable lyric line"
                                        else -> "Speak a song, language, or mood"
                                    }
                                    if (hasAudioPermission) startListening()
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = buildAnnotatedString {
                        val words = displayTranscript.split(" ")
                        words.forEachIndexed { idx, word ->
                            if (idx > 0) append(" ")
                            val highlight = spokenText.isNotBlank() && idx == words.lastIndex
                            withStyle(
                                SpanStyle(
                                    color = if (spokenText.isBlank()) Color.White.copy(alpha = 0.55f)
                                    else if (highlight) Color(0xFF64D2FF) else Color.White,
                                    fontWeight = if (spokenText.isBlank()) FontWeight.Medium else FontWeight.Bold,
                                ),
                            ) {
                                append(word)
                            }
                        }
                    },
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 23.sp,
                        lineHeight = 29.sp,
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(Modifier.height(14.dp))

                // Quick suggestion chips when idle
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
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                                color = Color.White.copy(alpha = 0.90f),
                                maxLines = 1,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(percent = 50))
                                    .background(Color.White.copy(alpha = 0.11f))
                                    .border(0.6.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(percent = 50))
                                    .clickable {
                                        stopListening()
                                        performSearch(prompt)
                                    }
                                    .padding(horizontal = 13.dp, vertical = 7.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                }

                // Song results card stack (matching Siri card underneath transcript)
                if (isSearching) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(120.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color.White.copy(alpha = 0.08f)),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator(
                                color = Color(0xFF0A84FF),
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = "Finding best matches…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.85f),
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                } else if (songs.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 290.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF1A1D28).copy(alpha = 0.90f))
                            .border(0.6.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp)),
                    ) {
                        LazyColumn(
                            contentPadding = PaddingValues(vertical = 6.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            items(songs, key = { it.videoId }) { song ->
                                VoiceSongResultRow(
                                    song = song,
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
                    Spacer(Modifier.height(14.dp))
                }

                // Bottom Siri control bar: [+]  [ Ask Isai ... ]  [ Mic ]
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    // Left circular '+' button (reset / quick prompts)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                            .clickable {
                                haptics.play(Haptic.Select)
                                stopListening()
                                spokenText = ""
                                typedInput = ""
                                songs = emptyList()
                                showSuggestions = true
                                statusText = "Tap a suggestion or speak any song"
                            },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New prompt",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    // Center glass pill text field ('Ask Isai')
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .clip(RoundedCornerShape(percent = 50))
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(percent = 50))
                            .padding(horizontal = 16.dp),
                    ) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (typedInput.isEmpty()) {
                                Text(
                                    text = "Ask Isai",
                                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.5.sp),
                                    color = Color.White.copy(alpha = 0.55f),
                                )
                            }
                            BasicTextField(
                                value = typedInput,
                                onValueChange = { typedInput = it },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = Color.White,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                cursorBrush = SolidColor(Color(0xFF0A84FF)),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        keyboard?.hide()
                                        stopListening()
                                        performSearch(typedInput)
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
                                tint = Color(0xFF0A84FF),
                                modifier = Modifier
                                    .size(20.dp)
                                    .clickable {
                                        keyboard?.hide()
                                        stopListening()
                                        performSearch(typedInput)
                                    },
                            )
                        }
                    }

                    // Right glowing animated Mic orb button
                    val micScale = if (isListening) 1f + smoothedRms * 0.14f + (idlePulse - 1f) * 0.4f else 1f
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
                                if (isListening) {
                                    Brush.linearGradient(
                                        listOf(Color(0xFF0A84FF), Color(0xFFBF5AF2), Color(0xFFFF375F)),
                                    )
                                } else {
                                    Brush.linearGradient(
                                        listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.10f)),
                                    )
                                },
                            )
                            .border(
                                width = 1.dp,
                                color = if (isListening) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.24f),
                                shape = CircleShape,
                            )
                            .clickable {
                                keyboard?.hide()
                                if (isListening) {
                                    stopListening()
                                    if (typedInput.isNotBlank()) performSearch(typedInput)
                                } else if (hasAudioPermission) {
                                    startListening()
                                } else {
                                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (isListening) "Stop listening" else "Speak",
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
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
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
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
                color = Color.White.copy(alpha = 0.65f),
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
                .background(Color(0xFF0A84FF).copy(alpha = 0.22f)),
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Play",
                tint = Color(0xFF64D2FF),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SiriEdgeGlow(
    active: Boolean,
    intensity: Float,
    phase: Float,
    modifier: Modifier = Modifier,
) {
    val alpha by animateFloatAsState(
        targetValue = if (active) intensity.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(260),
        label = "siriEdgeAlpha",
    )
    Canvas(modifier = modifier) {
        if (alpha <= 0.01f) return@Canvas
        val w = size.width
        val h = size.height
        val shiftX = w * phase
        val brush = Brush.linearGradient(
            colors = listOf(
                Color(0xFF0A84FF).copy(alpha = alpha * 0.65f),
                Color(0xFFBF5AF2).copy(alpha = alpha * 0.58f),
                Color(0xFFFF375F).copy(alpha = alpha * 0.55f),
                Color(0xFF64D2FF).copy(alpha = alpha * 0.62f),
            ),
            start = Offset(-w * 0.4f + shiftX, 0f),
            end = Offset(w * 0.6f + shiftX, h * 0.6f),
        )
        drawRect(
            brush = brush,
            style = Stroke(width = 12.dp.toPx()),
        )
    }
}
