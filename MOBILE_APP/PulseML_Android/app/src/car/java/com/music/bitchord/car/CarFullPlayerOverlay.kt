package com.music.bitchord.car

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.music.bitchord.R
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricsRepository
import com.music.bitchord.download.DownloadState
import com.music.bitchord.playback.PlayerState
import com.music.bitchord.ui.components.IsaiMLSiriOrbIcon
import com.music.bitchord.ui.player.ArtworkMesh
import com.music.bitchord.ui.player.ArtworkMeshBackdrop
import com.music.bitchord.ui.theme.SFProDisplay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private data class CachedCarLyrics(
    val lines: List<LyricLine>,
    val source: String?,
    val fetchedAtMs: Long,
)

private object CarLyricsMemoryCache {
    private const val MAX = 25
    private const val FAIL_TTL_MS = 45_000L
    private val map = LinkedHashMap<String, CachedCarLyrics>(MAX, 0.75f, true)

    @Synchronized
    fun get(videoId: String): CachedCarLyrics? {
        val hit = map[videoId] ?: return null
        if (hit.lines.isEmpty() && System.currentTimeMillis() - hit.fetchedAtMs > FAIL_TTL_MS) {
            map.remove(videoId)
            return null
        }
        return hit
    }

    @Synchronized
    fun put(videoId: String, value: CachedCarLyrics) {
        map[videoId] = value
        if (map.size > MAX) {
            val oldest = map.entries.firstOrNull()?.key
            if (oldest != null) map.remove(oldest)
        }
    }
}

enum class FullPlayerRightMode {
    CONTROLS,
    LYRICS,
    QUEUE,
}

/**
 * STRICT Tamil/English-transliteration lyrics validator.
 * Blocks Hindi (Devanagari), Kannada, Malayalam, and Telugu (unless the song
 * itself is explicitly Telugu!) so wrong-language lyrics NEVER appear!
 */
private fun filterLyricsByLanguage(
    lines: List<LyricLine>,
    songIsTelugu: Boolean,
): List<LyricLine> {
    if (lines.isEmpty()) return emptyList()
    var blockedCount = 0
    for (line in lines) {
        for (ch in line.text) {
            when (ch.code) {
                in 0x0900..0x097F, // Hindi / Devanagari -> ALWAYS BLOCK
                in 0x0C80..0x0CFF, // Kannada -> ALWAYS BLOCK
                in 0x0D00..0x0D7F, // Malayalam -> ALWAYS BLOCK
                -> blockedCount++
                in 0x0C00..0x0C7F -> if (!songIsTelugu) blockedCount++ // Telugu -> ONLY if song is Telugu
            }
        }
    }
    return if (blockedCount >= 3) emptyList() else lines
}

/**
 * AUTHENTIC IsaiML.apk `LandscapePlayerLayout` Clone (v6) for myTVS AP-92 Car!
 *
 *  - Uses the REAL `ArtworkMeshBackdrop` from :sharedUi — exact soft glowing,
 *    saturated dominant-color wash matching red/blue/gold covers with ZERO lag!
 *  - Exact two-column IsaiML.apk landscape layout:
 *      LEFT: Crisp uncropped square album cover (NO overlapping text, NO cut faces!)
 *            + clean big bottom Liquid Glass pills (Lyrics · Queue · Back).
 *      RIGHT: Main controls (Title, Artist, Save, live inline Tamil lyric preview,
 *             scrubber, huge transport, white volume bar) OR crisp Synced Lyrics
 *             (floating cleanly over the blurred ArtworkMesh, NEVER over a sharp photo!)
 *             OR Continue Playing Queue!
 *  - Top-Right corner: ONLY ONE isolated 62dp Siri Voice Orb (safe while driving!).
 *  - NO "Video" button on normal audio songs!
 *  - Swipe down / Pinch-in / Tap square art / Big Bottom-Left "Back" button -> closes!
 *  - Double-tap Left (-10s) / Right (+10s) + Horizontal swipe Next/Prev!
 */
@Composable
fun CarFullPlayerOverlay(
    visible: Boolean,
    artworkMesh: ArtworkMesh?,
    playerState: PlayerState,
    savedIds: Set<String>,
    activeDownloads: Map<String, DownloadState>,
    volumePercent: Int,
    bottomBarClearanceDp: Int,
    isOnline: Boolean,
    voiceListening: Boolean,
    initialMode: FullPlayerRightMode = FullPlayerRightMode.CONTROLS,
    onDismiss: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onDownloadCurrent: () -> Unit,
    onMicTap: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
) {
    AnimatedVisibility(
        visible = visible && playerState.song != null,
        enter = fadeIn(tween(240)) + slideInVertically { it / 3 },
        exit = fadeOut(tween(220)) + slideOutVertically { it / 3 },
    ) {
        val song = playerState.song ?: return@AnimatedVisibility
        val isSaved = song.localUri != null || song.videoId in savedIds
        val dlState = activeDownloads[song.videoId]

        var rightMode by remember(initialMode) { mutableStateOf(initialMode) }
        var lyricsLines by remember(song.videoId) { mutableStateOf<List<LyricLine>>(emptyList()) }
        var lyricsSource by remember(song.videoId) { mutableStateOf<String?>(null) }
        var lyricsLoading by remember(song.videoId) { mutableStateOf(false) }
        var lyricsBlockedMsg by remember(song.videoId) { mutableStateOf<String?>(null) }

        val songIsTelugu = remember(song.title, song.artist) {
            CarTamilCatalog.isExplicitlyTelugu("${song.title} ${song.artist}")
        }

        // Fetch & STRICTLY filter lyrics with 8s timeout + LRU cache so IO threads never hang!
        LaunchedEffect(song.videoId, isOnline) {
            if (lyricsLines.isNotEmpty() || !isOnline) return@LaunchedEffect
            CarLyricsMemoryCache.get(song.videoId)?.let { cached ->
                if (cached.lines.isNotEmpty()) {
                    lyricsLines = cached.lines
                    lyricsSource = cached.source
                    return@LaunchedEffect
                } else {
                    return@LaunchedEffect
                }
            }
            lyricsLoading = true
            lyricsBlockedMsg = null
            try {
                val res = withContext(Dispatchers.IO) {
                    withTimeoutOrNull(8_000L) {
                        runCatching {
                            LyricsRepository.lyrics(
                                videoId = song.videoId,
                                title = song.title,
                                artist = song.artist,
                                durationMs = playerState.durationMs,
                                album = song.albumName,
                            )
                        }.getOrNull()
                    }
                }
                if (res != null && res.lines.isNotEmpty()) {
                    val clean = filterLyricsByLanguage(res.lines, songIsTelugu)
                    if (clean.isEmpty()) {
                        lyricsLines = emptyList()
                        lyricsBlockedMsg = "Non-Tamil lyrics hidden · Enjoy the song!"
                        CarLyricsMemoryCache.put(song.videoId, CachedCarLyrics(emptyList(), null, System.currentTimeMillis()))
                    } else {
                        lyricsLines = clean
                        lyricsSource = res.source.name
                        CarLyricsMemoryCache.put(song.videoId, CachedCarLyrics(clean, res.source.name, System.currentTimeMillis()))
                    }
                } else {
                    CarLyricsMemoryCache.put(song.videoId, CachedCarLyrics(emptyList(), null, System.currentTimeMillis()))
                }
            } finally {
                lyricsLoading = false
            }
        }

        var scrubbing by remember { mutableStateOf(false) }
        var scrubValue by remember { mutableFloatStateOf(0f) }
        var vertDrag by remember { mutableFloatStateOf(0f) }
        var horizDrag by remember { mutableFloatStateOf(0f) }
        var seekFlash by remember { mutableIntStateOf(0) }

        LaunchedEffect(seekFlash) {
            if (seekFlash != 0) {
                delay(650L)
                seekFlash = 0
            }
        }

        val posMs = playerState.position.positionMs
        val durMs = playerState.durationMs.coerceAtLeast(1L)
        val sliderPos = if (scrubbing) scrubValue else (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
        val activeLyricIdx = remember(lyricsLines, posMs) {
            if (lyricsLines.isEmpty()) -1
            else lyricsLines.indexOfLast { it.timeMs <= posMs + 180L }.coerceAtLeast(0)
        }
        val currentLyricText = if (activeLyricIdx in lyricsLines.indices) lyricsLines[activeLyricIdx].text else ""

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (zoom < 0.86f) onDismiss()
                    }
                }
                .pointerInput(song.videoId) {
                    detectTapGestures(
                        onDoubleTap = { offset ->
                            val delta = if (offset.x < size.width / 2f) -10_000L else +10_000L
                            onSeekTo((posMs + delta).coerceIn(0L, durMs))
                            seekFlash = if (delta < 0) -10 else 10
                        },
                    )
                }
                .pointerInput(song.videoId) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (horizDrag < -105f) onNext()
                            else if (horizDrag > 105f) onPrevious()
                            horizDrag = 0f
                        },
                        onDragCancel = { horizDrag = 0f },
                        onHorizontalDrag = { _, d -> horizDrag += d },
                    )
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (vertDrag > 110f) onDismiss()
                            vertDrag = 0f
                        },
                        onDragCancel = { vertDrag = 0f },
                        onVerticalDrag = { _, d -> vertDrag += d },
                    )
                },
        ) {
            // ---- 1. AUTHENTIC IsaiML.apk Moving Blurred Artwork Mesh Background! ----
            ArtworkMeshBackdrop(
                mesh = artworkMesh,
                modifier = Modifier.fillMaxSize(),
            )
            // Soft readability tint (keeps exact vibrant red/blue/gold glow, razor-sharp white text!)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = if (rightMode == FullPlayerRightMode.CONTROLS) 0.16f else 0.30f),
                                Color.Black.copy(alpha = if (rightMode == FullPlayerRightMode.CONTROLS) 0.24f else 0.42f),
                            ),
                        ),
                    ),
            )

            // Double-tap ±10s flash badge
            AnimatedVisibility(
                visible = seekFlash != 0,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.Center),
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.68f))
                        .border(1.dp, Color.White.copy(alpha = 0.36f), CircleShape)
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(if (seekFlash < 0) Icons.Rounded.FastRewind else Icons.Rounded.FastForward, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (seekFlash < 0) "-10 sec" else "+10 sec", fontFamily = SFProDisplay, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.W800)
                }
            }

            // ---- 2. ISOLATED Top-Right Siri Voice Orb ONLY (ZERO crowded X / Video buttons!) ----
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 18.dp, end = 24.dp)
                    .size(62.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onMicTap),
                contentAlignment = Alignment.Center,
            ) {
                IsaiMLSiriOrbIcon(active = voiceListening, size = 54.dp)
            }

            // ---- 3. Authentic Two-Column `LandscapePlayerLayout` ----
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = 28.dp,
                        end = 28.dp,
                        top = 22.dp,
                        bottom = bottomBarClearanceDp.dp + 16.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // LEFT COLUMN: Crisp Square Album Cover (ZERO overlapping text/cuts!) + Bottom Glass Action Row
                Column(
                    modifier = Modifier
                        .weight(0.92f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        val coverSize = minOf(maxWidth, maxHeight) * 0.90f
                        val shape = RoundedCornerShape(18.dp)
                        Box(
                            modifier = Modifier
                                .size(coverSize)
                                .shadow(24.dp, shape, ambientColor = Color.Black.copy(alpha = 0.65f))
                                .clip(shape)
                                .background(Color.Black.copy(alpha = 0.25f))
                                .border(0.7.dp, Color.White.copy(alpha = 0.22f), shape)
                                .clickable(onClick = onDismiss),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (song.thumbnailUrl != null) {
                                AsyncImage(
                                    model = song.thumbnailUrl,
                                    contentDescription = song.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Image(
                                    painter = painterResource(R.drawable.isaiml_note_mark),
                                    contentDescription = null,
                                    modifier = Modifier.size(coverSize * 0.45f),
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // BIG Driver-Safe Action Bar under Artwork: Back · Lyrics · Queue
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayerGlassPillButton(
                            active = false,
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            label = "Back",
                            onClick = onDismiss,
                        )
                        PlayerGlassPillButton(
                            active = rightMode == FullPlayerRightMode.LYRICS,
                            icon = Icons.Rounded.Lyrics,
                            label = "Lyrics",
                            onClick = {
                                rightMode = if (rightMode == FullPlayerRightMode.LYRICS) FullPlayerRightMode.CONTROLS
                                else FullPlayerRightMode.LYRICS
                            },
                        )
                        PlayerGlassPillButton(
                            active = rightMode == FullPlayerRightMode.QUEUE,
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            label = "Queue",
                            onClick = {
                                rightMode = if (rightMode == FullPlayerRightMode.QUEUE) FullPlayerRightMode.CONTROLS
                                else FullPlayerRightMode.QUEUE
                            },
                        )
                    }
                }

                Spacer(Modifier.width(34.dp))

                // RIGHT COLUMN: Main Controls / Lyrics / Queue (padded below isolated Siri orb!)
                Column(
                    modifier = Modifier
                        .weight(1.08f)
                        .fillMaxHeight()
                        .padding(top = 56.dp, end = 6.dp),
                ) {
                    AnimatedContent(
                        targetState = rightMode,
                        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
                        label = "landscapePaneV6",
                        modifier = Modifier.weight(1f),
                    ) { mode ->
                        when (mode) {
                            FullPlayerRightMode.CONTROLS -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = "Playing from ML Royal Home",
                                        fontFamily = SFProDisplay,
                                        color = Color.White.copy(alpha = 0.68f),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.W600,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = song.title,
                                                fontFamily = SFProDisplay,
                                                color = Color.White,
                                                fontSize = 27.sp,
                                                fontWeight = FontWeight.W800,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                lineHeight = 32.sp,
                                            )
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                text = song.artist,
                                                fontFamily = SFProDisplay,
                                                color = Color.White.copy(alpha = 0.82f),
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.W500,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .clip(CircleShape)
                                                .background(if (isSaved) Color(0xFF34C759).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.16f))
                                                .border(0.9.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                                                .clickable(enabled = !isSaved && dlState !is DownloadState.Running, onClick = onDownloadCurrent),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            when {
                                                isSaved -> Icon(Icons.Rounded.CheckCircle, "Saved", tint = Color(0xFF34C759), modifier = Modifier.size(25.dp))
                                                dlState is DownloadState.Running -> CircularProgressIndicator(
                                                    progress = { dlState.fraction.coerceIn(0.05f, 1f) },
                                                    color = Color.White,
                                                    strokeWidth = 2.6.dp,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                                else -> Icon(Icons.Rounded.Download, "Save Offline", tint = Color.White, modifier = Modifier.size(24.dp))
                                            }
                                        }
                                    }

                                    // Inline Live Tamil Lyric Preview Line (exact IsaiML.apk phone touch!)
                                    if (currentLyricText.isNotBlank()) {
                                        Spacer(Modifier.height(10.dp))
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { rightMode = FullPlayerRightMode.LYRICS }
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = currentLyricText,
                                                fontFamily = SFProDisplay,
                                                color = Color.White.copy(alpha = 0.94f),
                                                fontSize = 15.5.sp,
                                                fontWeight = FontWeight.W700,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            Icon(Icons.Rounded.ChevronRight, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(20.dp))
                                        }
                                    }

                                    Spacer(Modifier.height(16.dp))
                                    Slider(
                                        value = sliderPos,
                                        onValueChange = { scrubbing = true; scrubValue = it },
                                        onValueChangeFinished = {
                                            scrubbing = false
                                            onSeekTo((scrubValue * durMs).toLong())
                                        },
                                        colors = SliderDefaults.colors(
                                            thumbColor = Color.White,
                                            activeTrackColor = Color.White,
                                            inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                                        ),
                                        modifier = Modifier.height(22.dp),
                                    )
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        val nowShow = if (scrubbing) (scrubValue * durMs).toLong() else posMs
                                        Text(formatFullMs(nowShow), fontFamily = SFProDisplay, color = Color.White.copy(alpha = 0.80f), fontSize = 12.5.sp, fontWeight = FontWeight.W600)
                                        Text("-${formatFullMs((playerState.durationMs - nowShow).coerceAtLeast(0L))}", fontFamily = SFProDisplay, color = Color.White.copy(alpha = 0.80f), fontSize = 12.5.sp, fontWeight = FontWeight.W600)
                                    }

                                    Spacer(Modifier.height(12.dp))
                                    // HUGE Driver-Safe Apple Music Transport Controls
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        IconButton(onClick = onPrevious, modifier = Modifier.size(70.dp)) {
                                            Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(52.dp))
                                        }
                                        IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(84.dp)) {
                                            Icon(
                                                if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                "Play/Pause",
                                                tint = Color.White,
                                                modifier = Modifier.size(66.dp),
                                            )
                                        }
                                        IconButton(onClick = onNext, modifier = Modifier.size(70.dp)) {
                                            Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(52.dp))
                                        }
                                    }

                                    Spacer(Modifier.height(12.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(22.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Slider(
                                            value = volumePercent / 100f,
                                            onValueChange = { onVolumeChange((it * 100f).toInt()) },
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color.White,
                                                activeTrackColor = Color.White,
                                                inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                                            ),
                                            modifier = Modifier.weight(1f).height(22.dp),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("$volumePercent%", fontFamily = SFProDisplay, color = Color.White.copy(alpha = 0.88f), fontSize = 13.sp, fontWeight = FontWeight.W700, modifier = Modifier.width(42.dp), textAlign = TextAlign.End)
                                    }
                                }
                            }

                            FullPlayerRightMode.LYRICS -> {
                                val listState = rememberLazyListState()
                                val activeIdx = activeLyricIdx.coerceAtLeast(0)
                                LaunchedEffect(activeIdx, lyricsLines.size) {
                                    if (lyricsLines.isNotEmpty() && activeIdx in lyricsLines.indices) {
                                        listState.animateScrollToItem((activeIdx - 1).coerceAtLeast(0))
                                    }
                                }

                                Column(Modifier.fillMaxSize()) {
                                    when {
                                        lyricsLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            CircularProgressIndicator(color = Color.White)
                                        }
                                        lyricsLines.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text(
                                                text = when {
                                                    !isOnline -> "Connect internet for Tamil lyrics"
                                                    lyricsBlockedMsg != null -> lyricsBlockedMsg.orEmpty()
                                                    else -> "Tamil lyrics not available for this track"
                                                },
                                                fontFamily = SFProDisplay,
                                                color = Color.White.copy(alpha = 0.80f),
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.W700,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                        else -> {
                                            LazyColumn(
                                                state = listState,
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(20.dp),
                                                contentPadding = PaddingValues(vertical = 22.dp),
                                            ) {
                                                itemsIndexed(lyricsLines, key = { i, l -> "${l.timeMs}_$i" }) { idx, line ->
                                                    val isNow = idx == activeIdx
                                                    Text(
                                                        text = line.text,
                                                        fontFamily = SFProDisplay,
                                                        color = if (isNow) Color.White else Color.White.copy(alpha = 0.40f),
                                                        fontSize = if (isNow) 26.sp else 20.sp,
                                                        fontWeight = if (isNow) FontWeight.W800 else FontWeight.W600,
                                                        lineHeight = 34.sp,
                                                        modifier = Modifier.clickable { onSeekTo(line.timeMs) },
                                                    )
                                                }
                                            }
                                            lyricsSource?.let { src ->
                                                Text("Lyrics · $src", fontFamily = SFProDisplay, color = Color.White.copy(alpha = 0.50f), fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }

                            FullPlayerRightMode.QUEUE -> {
                                Column(Modifier.fillMaxSize()) {
                                    Text("Continue Playing", fontFamily = SFProDisplay, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.W800)
                                    Text("${playerState.queue.size} songs in Tamil AutoPlay queue", fontFamily = SFProDisplay, color = Color.White.copy(alpha = 0.72f), fontSize = 12.5.sp)
                                    Spacer(Modifier.height(10.dp))
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(bottom = 12.dp),
                                    ) {
                                        itemsIndexed(playerState.queue, key = { i, q -> "${q.videoId}_$i" }) { idx, qSong ->
                                            val isCur = idx == playerState.queueIndex
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(if (isCur) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f))
                                                    .border(0.6.dp, Color.White.copy(alpha = if (isCur) 0.42f else 0.14f), RoundedCornerShape(16.dp))
                                                    .clickable { onPlayQueueIndex(idx) }
                                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                val ctx = LocalContext.current
                                                val req = remember(qSong.thumbnailUrl) {
                                                    ImageRequest.Builder(ctx)
                                                        .data(qSong.thumbnailUrl)
                                                        .size(128, 128)
                                                        .crossfade(80)
                                                        .build()
                                                }
                                                AsyncImage(
                                                    model = req,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)),
                                                )
                                                Spacer(Modifier.width(12.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(qSong.title, fontFamily = SFProDisplay, color = Color.White, fontSize = 15.sp, fontWeight = if (isCur) FontWeight.W800 else FontWeight.W600, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(qSong.artist, fontFamily = SFProDisplay, color = Color.White.copy(alpha = 0.72f), fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerGlassPillButton(
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(50.dp)
            .clip(CircleShape)
            .background(if (active) Color.White.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.14f))
            .border(
                width = 0.9.dp,
                color = Color.White.copy(alpha = if (active) 0.65f else 0.28f),
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            fontFamily = SFProDisplay,
            color = Color.White,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.W800,
        )
    }
}

private fun formatFullMs(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L)
    return "${total / 60L}:${(total % 60L).toString().padStart(2, '0')}"
}
