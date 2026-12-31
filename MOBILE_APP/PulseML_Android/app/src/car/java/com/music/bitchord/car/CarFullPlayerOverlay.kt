package com.music.bitchord.car

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.OndemandVideo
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.music.bitchord.R
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricsRepository
import com.music.bitchord.download.DownloadState
import com.music.bitchord.playback.PlayerState
import com.music.bitchord.ui.components.IsaiMLSiriOrbIcon
import com.music.bitchord.ui.theme.SFProDisplay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

enum class FullPlayerRightMode {
    CONTROLS,
    LYRICS,
    QUEUE,
}

/**
 * Exact IsaiML.apk Landscape Full-Screen Player ("Uyire Un Uyirena" / "Magale" match!)
 *
 * Key v5 fixes:
 *  - ZERO HARD VERTICAL SEAM! Uses BlendMode.DstIn offscreen alpha mask so the artwork
 *    literally DISSOLVES smoothly from alpha=1 -> 0 into the dominant-color backdrop!
 *  - Auto-loads synced Tamil lyrics on song change -> shows live inline preview line
 *    ("நீதான் என் மன்னவா… ›") right under Artist name just like phone IsaiML.apk!
 *  - Smooth dark readability scrim whenever Lyrics/Queue mode is open (zero text clash!).
 *  - Double-tap LEFT (-10s) / RIGHT (+10s) with animated feedback badge!
 *  - Horizontal swipe left/right = Next / Prev, swipe down / pinch-out / BIG 48dp Close = Back!
 *  - Generous safe margins (top=22dp, end=24dp, bottom=bottomBarClearanceDp+14dp) -> ZERO clipping!
 *  - Full-width sleek frosted white Volume slider (exact match of phone landscape!).
 */
@Composable
fun CarFullPlayerOverlay(
    visible: Boolean,
    dominantColor: Color,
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
    onOpenVideo: () -> Unit,
    onMicTap: () -> Unit,
    onVolumeChange: (Int) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
) {
    AnimatedVisibility(
        visible = visible && playerState.song != null,
        enter = fadeIn() + slideInVertically { it / 3 },
        exit = fadeOut() + slideOutVertically { it / 3 },
    ) {
        val song = playerState.song ?: return@AnimatedVisibility
        val isSaved = song.localUri != null || song.videoId in savedIds
        val dlState = activeDownloads[song.videoId]

        var rightMode by remember(initialMode) { mutableStateOf(initialMode) }
        var lyricsLines by remember(song.videoId) { mutableStateOf<List<LyricLine>>(emptyList()) }
        var lyricsSource by remember(song.videoId) { mutableStateOf<String?>(null) }
        var lyricsLoading by remember(song.videoId) { mutableStateOf(false) }

        var hasRealVideo by remember(song.videoId, isOnline) {
            mutableStateOf(isOnline && CarVideoAvailabilityCache.cached(song.videoId) != null)
        }
        LaunchedEffect(song.videoId, isOnline) {
            if (!isOnline || song.videoId.startsWith("local:") || song.videoId.startsWith("content://")) {
                hasRealVideo = false
                return@LaunchedEffect
            }
            if (CarVideoAvailabilityCache.cached(song.videoId) != null) {
                hasRealVideo = true
                return@LaunchedEffect
            }
            if (CarVideoAvailabilityCache.isKnownUnavailable(song.videoId)) {
                hasRealVideo = false
                return@LaunchedEffect
            }
            hasRealVideo = CarVideoAvailabilityCache.checkAndCache(song.videoId) != null
        }

        // Pre-fetch Tamil lyrics automatically when Full Player opens -> powers inline preview line!
        LaunchedEffect(song.videoId, isOnline) {
            if (lyricsLines.isNotEmpty() || !isOnline) return@LaunchedEffect
            lyricsLoading = true
            val res = withContext(Dispatchers.IO) {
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
            if (res != null) {
                lyricsLines = res.lines
                lyricsSource = res.source.name
            }
            lyricsLoading = false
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

        // Rich dominant-color atmospheric wash (matches Uyire Un Uyirena / Magale phone look!)
        val toneRich = Color(
            red = (dominantColor.red * 0.72f).coerceIn(0.11f, 0.56f),
            green = (dominantColor.green * 0.64f).coerceIn(0.08f, 0.46f),
            blue = (dominantColor.blue * 0.62f).coerceIn(0.10f, 0.48f),
            alpha = 1f,
        )
        val toneDeep = Color(
            red = (dominantColor.red * 0.36f).coerceIn(0.06f, 0.28f),
            green = (dominantColor.green * 0.32f).coerceIn(0.05f, 0.24f),
            blue = (dominantColor.blue * 0.34f).coerceIn(0.06f, 0.26f),
            alpha = 1f,
        )
        val readingScrimAlpha by animateFloatAsState(
            targetValue = if (rightMode == FullPlayerRightMode.CONTROLS) 0.0f else 0.56f,
            label = "readingScrim",
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(toneRich, toneDeep, Color(0xFF0C090D)),
                    ),
                )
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
                            if (vertDrag > 115f) onDismiss()
                            vertDrag = 0f
                        },
                        onDragCancel = { vertDrag = 0f },
                        onVerticalDrag = { _, d -> vertDrag += d },
                    )
                },
        ) {
            // ---- 1. SEAMLESS ALPHA-MASKED FULL-BLEED ARTWORK (MATHEMATICALLY ZERO HARD LINE!) ----
            if (song.thumbnailUrl != null) {
                AsyncImage(
                    model = song.thumbnailUrl,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .fillMaxHeight()
                        .align(Alignment.CenterStart)
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0.00f to Color.Black,
                                    0.38f to Color.Black,
                                    0.64f to Color.Black.copy(alpha = 0.52f),
                                    0.84f to Color.Black.copy(alpha = 0.14f),
                                    1.00f to Color.Transparent,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        },
                )
            } else {
                Box(
                    Modifier
                        .fillMaxWidth(0.55f)
                        .fillMaxHeight()
                        .align(Alignment.CenterStart),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.isaiml_note_mark),
                        contentDescription = null,
                        modifier = Modifier.size(150.dp),
                    )
                }
            }

            // Soft top/bottom atmospheric vignette + smooth readability scrim for Lyrics/Queue
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color.Black.copy(alpha = 0.24f),
                            0.22f to Color.Transparent,
                            0.78f to Color.Transparent,
                            1.00f to Color.Black.copy(alpha = 0.44f),
                        ),
                    ),
            )
            if (readingScrimAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(toneDeep.copy(alpha = readingScrimAlpha)),
                )
            }

            // Double-tap ±10s animated seek flash badge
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

            // ---- 2. FOREGROUND SAFE-PADDED LAYOUT (ZERO EDGE CUTTING!) ----
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = 24.dp,
                        end = 26.dp,
                        top = 20.dp,
                        bottom = bottomBarClearanceDp.dp + 12.dp,
                    ),
            ) {
                // Left column: artwork shines cleanly + subtle bottom pills ONLY (no overlap on title!)
                Column(
                    modifier = Modifier
                        .weight(0.92f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Bottom,
                    horizontalAlignment = Alignment.Start,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ModeGlassPill(
                            active = rightMode == FullPlayerRightMode.CONTROLS,
                            icon = Icons.Rounded.Tune,
                            label = "Player",
                            onClick = { rightMode = FullPlayerRightMode.CONTROLS },
                        )
                        ModeGlassPill(
                            active = rightMode == FullPlayerRightMode.LYRICS,
                            icon = Icons.Rounded.Lyrics,
                            label = "Lyrics",
                            onClick = { rightMode = FullPlayerRightMode.LYRICS },
                        )
                        ModeGlassPill(
                            active = rightMode == FullPlayerRightMode.QUEUE,
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            label = "Queue",
                            onClick = { rightMode = FullPlayerRightMode.QUEUE },
                        )
                    }
                }

                Spacer(Modifier.width(20.dp))

                // Right column: Top Close/Mic/Video + Controls / Lyrics / Queue
                Column(
                    modifier = Modifier
                        .weight(1.08f)
                        .fillMaxHeight(),
                ) {
                    // Unmistakable Top-Right Controls: Conditional Video + Siri Orb + BIG Close!
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "ML Royal Home",
                            fontFamily = SFProDisplay,
                            color = Color.White.copy(alpha = 0.72f),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.W700,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (hasRealVideo && isOnline) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.22f))
                                        .border(0.9.dp, Color.White.copy(alpha = 0.40f), CircleShape)
                                        .clickable(onClick = onOpenVideo)
                                        .padding(horizontal = 15.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.OndemandVideo, "Video", tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Video", fontFamily = SFProDisplay, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.W800)
                                }
                            }
                            Box(modifier = Modifier.clickable(onClick = onMicTap)) {
                                IsaiMLSiriOrbIcon(active = voiceListening, size = 46.dp)
                            }
                            // BIG Unmistakable Close Button (48dp frosted glass circle!)
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.22f))
                                    .border(1.dp, Color.White.copy(alpha = 0.42f), CircleShape)
                                    .clickable(onClick = onDismiss),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Close, "Close Full Player", tint = Color.White, modifier = Modifier.size(26.dp))
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    AnimatedContent(
                        targetState = rightMode,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "fullRightV5",
                        modifier = Modifier.weight(1f),
                    ) { mode ->
                        when (mode) {
                            FullPlayerRightMode.CONTROLS -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = song.title,
                                                fontFamily = SFProDisplay,
                                                color = Color.White,
                                                fontSize = 26.sp,
                                                fontWeight = FontWeight.W800,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                lineHeight = 31.sp,
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = song.artist,
                                                fontFamily = SFProDisplay,
                                                color = Color.White.copy(alpha = 0.80f),
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.W600,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(CircleShape)
                                                .background(if (isSaved) Color(0xFF34C759).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.16f))
                                                .border(0.9.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                                                .clickable(enabled = !isSaved && dlState !is DownloadState.Running, onClick = onDownloadCurrent),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            when {
                                                isSaved -> Icon(Icons.Rounded.CheckCircle, "Saved", tint = Color(0xFF34C759), modifier = Modifier.size(23.dp))
                                                dlState is DownloadState.Running -> CircularProgressIndicator(
                                                    progress = { dlState.fraction.coerceIn(0.05f, 1f) },
                                                    color = Color.White,
                                                    strokeWidth = 2.4.dp,
                                                    modifier = Modifier.size(21.dp),
                                                )
                                                else -> Icon(Icons.Rounded.Download, "Save Offline", tint = Color.White, modifier = Modifier.size(22.dp))
                                            }
                                        }
                                    }

                                    // Inline Live Tamil Lyric Preview Line (exact phone IsaiML.apk Magale/Adi Penne touch!)
                                    if (currentLyricText.isNotBlank()) {
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { rightMode = FullPlayerRightMode.LYRICS }
                                                .padding(vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = currentLyricText,
                                                fontFamily = SFProDisplay,
                                                color = Color.White.copy(alpha = 0.94f),
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.W700,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false),
                                            )
                                            Icon(Icons.Rounded.ChevronRight, null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(19.dp))
                                        }
                                    }

                                    Spacer(Modifier.height(14.dp))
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
                                        Text(formatFullMs(nowShow), fontFamily = SFProDisplay, color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp, fontWeight = FontWeight.W600)
                                        Text("-${formatFullMs((playerState.durationMs - nowShow).coerceAtLeast(0L))}", fontFamily = SFProDisplay, color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp, fontWeight = FontWeight.W600)
                                    }

                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        IconButton(onClick = onPrevious, modifier = Modifier.size(66.dp)) {
                                            Icon(Icons.Rounded.SkipPrevious, "Prev", tint = Color.White, modifier = Modifier.size(48.dp))
                                        }
                                        IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(76.dp)) {
                                            Icon(
                                                if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                "Play/Pause",
                                                tint = Color.White,
                                                modifier = Modifier.size(58.dp),
                                            )
                                        }
                                        IconButton(onClick = onNext, modifier = Modifier.size(66.dp)) {
                                            Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(48.dp))
                                        }
                                    }

                                    Spacer(Modifier.height(10.dp))
                                    // Full-width sleek frosted white Volume Bar (exact phone IsaiML.apk look!)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Slider(
                                            value = volumePercent / 100f,
                                            onValueChange = { onVolumeChange((it * 100f).toInt()) },
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color.White,
                                                activeTrackColor = Color.White,
                                                inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                                            ),
                                            modifier = Modifier.weight(1f).height(20.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("$volumePercent%", fontFamily = SFProDisplay, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, fontWeight = FontWeight.W700, modifier = Modifier.width(38.dp), textAlign = TextAlign.End)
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
                                                text = if (isOnline) "Lyrics not available for this track"
                                                else "Connect internet to view synced Tamil lyrics",
                                                fontFamily = SFProDisplay,
                                                color = Color.White.copy(alpha = 0.78f),
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.W700,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                        else -> {
                                            LazyColumn(
                                                state = listState,
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(18.dp),
                                                contentPadding = PaddingValues(vertical = 20.dp),
                                            ) {
                                                itemsIndexed(lyricsLines, key = { i, l -> "${l.timeMs}_$i" }) { idx, line ->
                                                    val isNow = idx == activeIdx
                                                    Text(
                                                        text = line.text,
                                                        fontFamily = SFProDisplay,
                                                        color = if (isNow) Color.White else Color.White.copy(alpha = 0.42f),
                                                        fontSize = if (isNow) 25.sp else 19.sp,
                                                        fontWeight = if (isNow) FontWeight.W800 else FontWeight.W600,
                                                        lineHeight = 33.sp,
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
                                    Text("Continue Playing", fontFamily = SFProDisplay, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.W800)
                                    Text("${playerState.queue.size} songs in Tamil AutoPlay queue", fontFamily = SFProDisplay, color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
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
                                                    .border(0.6.dp, Color.White.copy(alpha = if (isCur) 0.42f else 0.12f), RoundedCornerShape(16.dp))
                                                    .clickable { onPlayQueueIndex(idx) }
                                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                AsyncImage(
                                                    model = qSong.thumbnailUrl,
                                                    contentDescription = null,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)),
                                                )
                                                Spacer(Modifier.width(12.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(qSong.title, fontFamily = SFProDisplay, color = Color.White, fontSize = 14.5.sp, fontWeight = if (isCur) FontWeight.W800 else FontWeight.W600, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(qSong.artist, fontFamily = SFProDisplay, color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
private fun ModeGlassPill(
    active: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (active) Color.White.copy(alpha = 0.30f) else Color.Black.copy(alpha = 0.36f))
            .border(0.9.dp, Color.White.copy(alpha = if (active) 0.62f else 0.26f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            fontFamily = SFProDisplay,
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = if (active) FontWeight.W800 else FontWeight.W600,
        )
    }
}

private fun formatFullMs(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L)
    return "${total / 60L}:${(total % 60L).toString().padStart(2, '0')}"
}
