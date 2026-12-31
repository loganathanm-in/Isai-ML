package com.music.bitchord.car

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Mic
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
 * Full-Screen Landscape Liquid-Glass Now Playing v4 — matches Lokesh's phone IsaiML.apk
 * ("Magale" / "Uyirey") layout cleanly:
 *  - ZERO hard vertical split line! Edge-to-edge album artwork feathered smoothly into
 *    the song's dominant Palette color wash!
 *  - ZERO overlapping icons on the album artwork!
 *  - Video button appears ONLY when a real HD video exists online (cached via CarVideoAvailabilityCache).
 *  - Swipe left/right anywhere -> Next / Previous song!
 *  - Swipe down / Pinch-out / BIG Close button -> Back to Home!
 *  - Tap Volume % pill -> sleek floating Liquid-Glass volume slider popup (auto-hides!).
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
        enter = fadeIn() + slideInVertically { it / 4 },
        exit = fadeOut() + slideOutVertically { it / 4 },
    ) {
        val song = playerState.song ?: return@AnimatedVisibility
        val isSaved = song.localUri != null || song.videoId in savedIds
        val dlState = activeDownloads[song.videoId]

        var rightMode by remember(initialMode) { mutableStateOf(initialMode) }
        var lyricsLines by remember(song.videoId) { mutableStateOf<List<LyricLine>>(emptyList()) }
        var lyricsSource by remember(song.videoId) { mutableStateOf<String?>(null) }
        var lyricsLoading by remember(song.videoId) { mutableStateOf(false) }

        var hasRealVideo by remember(song.videoId, isOnline) {
            mutableStateOf(
                isOnline && CarVideoAvailabilityCache.cached(song.videoId) != null,
            )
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

        var scrubbing by remember { mutableStateOf(false) }
        var scrubValue by remember { mutableFloatStateOf(0f) }
        var vertDrag by remember { mutableFloatStateOf(0f) }
        var horizDrag by remember { mutableFloatStateOf(0f) }
        var showVolSlider by remember { mutableStateOf(false) }
        var lastVolTouchMs by remember { mutableStateOf(0L) }

        LaunchedEffect(showVolSlider, lastVolTouchMs) {
            if (showVolSlider) {
                delay(3_200L)
                if (System.currentTimeMillis() - lastVolTouchMs >= 3_000L) {
                    showVolSlider = false
                }
            }
        }

        val posMs = playerState.position.positionMs
        val durMs = playerState.durationMs.coerceAtLeast(1L)
        val sliderPos = if (scrubbing) scrubValue else (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)

        LaunchedEffect(song.videoId, rightMode) {
            if (rightMode != FullPlayerRightMode.LYRICS || lyricsLines.isNotEmpty() || !isOnline) return@LaunchedEffect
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

        val warmBase = Color(
            red = (dominantColor.red * 0.56f).coerceIn(0.08f, 0.44f),
            green = (dominantColor.green * 0.50f).coerceIn(0.05f, 0.36f),
            blue = (dominantColor.blue * 0.48f).coerceIn(0.06f, 0.34f),
            alpha = 1f,
        )
        val warmDeep = Color(
            red = (dominantColor.red * 0.34f).coerceIn(0.05f, 0.28f),
            green = (dominantColor.green * 0.30f).coerceIn(0.04f, 0.24f),
            blue = (dominantColor.blue * 0.30f).coerceIn(0.04f, 0.24f),
            alpha = 1f,
        )

        // Full-bleed edge-to-edge backdrop (NO split box border!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(listOf(warmBase, warmDeep)))
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (zoom < 0.86f) onDismiss()
                    }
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
                            if (vertDrag > 125f) onDismiss()
                            vertDrag = 0f
                        },
                        onDragCancel = { vertDrag = 0f },
                        onVerticalDrag = { _, d -> vertDrag += d },
                    )
                },
        ) {
            // 1. Edge-to-edge background artwork across left ~68% seamlessly feathered to 0% alpha!
            if (song.thumbnailUrl != null) {
                AsyncImage(
                    model = song.thumbnailUrl,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth(0.68f)
                        .fillMaxHeight()
                        .align(Alignment.CenterStart),
                )
            } else {
                Box(
                    Modifier
                        .fillMaxWidth(0.60f)
                        .fillMaxHeight()
                        .align(Alignment.CenterStart),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.isaiml_note_mark),
                        contentDescription = null,
                        modifier = Modifier.size(160.dp),
                    )
                }
            }

            // Ultra-smooth wide horizontal feather gradient (ZERO hard vertical seam — matches Magale!)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.00f to Color.Black.copy(alpha = 0.08f),
                            0.30f to Color.Transparent,
                            0.48f to warmBase.copy(alpha = 0.42f),
                            0.62f to warmBase.copy(alpha = 0.88f),
                            0.74f to warmDeep.copy(alpha = 0.96f),
                            1.00f to warmDeep,
                        ),
                    ),
            )
            // Soft top/bottom atmospheric vignette
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.00f to Color.Black.copy(alpha = 0.24f),
                            0.20f to Color.Transparent,
                            0.82f to Color.Transparent,
                            1.00f to Color.Black.copy(alpha = 0.36f),
                        ),
                    ),
            )

            // 2. Right-side clean Liquid-Glass Control / Lyrics / Queue deck (ZERO clutter on artwork!)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomBarClearanceDp.dp),
            ) {
                Spacer(Modifier.weight(0.92f))

                Column(
                    modifier = Modifier
                        .weight(1.12f)
                        .fillMaxHeight()
                        .padding(start = 10.dp, end = 22.dp, top = 16.dp, bottom = 14.dp),
                ) {
                    // Clean Top Action Bar: Conditional Video + BIG Mic + BIG Back/Close
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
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

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            // ONLY visible when a real HD video stream exists online!
                            if (hasRealVideo && isOnline) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.22f))
                                        .border(0.9.dp, Color.White.copy(alpha = 0.36f), CircleShape)
                                        .clickable(onClick = onOpenVideo)
                                        .padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.OndemandVideo, "Video", tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Video", fontFamily = SFProDisplay, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.W800)
                                }
                            }
                            // BIG Manual Voice Mic button
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(Color(0xFFFF375F), Color(0xFFD91440))))
                                    .border(1.dp, Color.White.copy(alpha = 0.38f), CircleShape)
                                    .clickable(onClick = onMicTap),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Mic, "Voice Mic", tint = Color.White, modifier = Modifier.size(23.dp))
                            }
                            // BIG Clear Collapse button (replaces tiny handle!)
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.16f))
                                    .border(0.9.dp, Color.White.copy(alpha = 0.32f), CircleShape)
                                    .clickable(onClick = onDismiss),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowDown, "Close", tint = Color.White, modifier = Modifier.size(28.dp))
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    AnimatedContent(
                        targetState = rightMode,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "fullRightV4",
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
                                        fontSize = 12.5.sp,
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
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = song.artist,
                                                fontFamily = SFProDisplay,
                                                color = Color.White.copy(alpha = 0.80f),
                                                fontSize = 15.5.sp,
                                                fontWeight = FontWeight.W500,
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
                                                .border(0.9.dp, Color.White.copy(alpha = 0.28f), CircleShape)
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
                                                else -> Icon(Icons.Rounded.Download, "Save", tint = Color.White, modifier = Modifier.size(22.dp))
                                            }
                                        }
                                    }

                                    Spacer(Modifier.height(22.dp))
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
                                            inactiveTrackColor = Color.White.copy(alpha = 0.26f),
                                        ),
                                    )
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(formatFullMs(if (scrubbing) (scrubValue * durMs).toLong() else posMs), fontFamily = SFProDisplay, color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp, fontWeight = FontWeight.W600)
                                        Text(formatFullMs(playerState.durationMs), fontFamily = SFProDisplay, color = Color.White.copy(alpha = 0.78f), fontSize = 12.sp, fontWeight = FontWeight.W600)
                                    }

                                    Spacer(Modifier.height(14.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        IconButton(onClick = onPrevious, modifier = Modifier.size(68.dp)) {
                                            Icon(Icons.Rounded.SkipPrevious, "Prev", tint = Color.White, modifier = Modifier.size(48.dp))
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(76.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.22f))
                                                .border(1.dp, Color.White.copy(alpha = 0.42f), CircleShape)
                                                .clickable(onClick = onTogglePlayPause),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                "Play/Pause",
                                                tint = Color.White,
                                                modifier = Modifier.size(48.dp),
                                            )
                                        }
                                        IconButton(onClick = onNext, modifier = Modifier.size(68.dp)) {
                                            Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(48.dp))
                                        }
                                    }

                                    Spacer(Modifier.height(16.dp))
                                    // Clean Tap-to-Show Volume Pill (keeps screen spacious & classy!)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                    ) {
                                        if (showVolSlider) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.14f))
                                                    .border(0.9.dp, Color.White.copy(alpha = 0.26f), CircleShape)
                                                    .padding(horizontal = 14.dp, vertical = 4.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Color.White, modifier = Modifier.size(20.dp))
                                                Spacer(Modifier.width(10.dp))
                                                Slider(
                                                    value = volumePercent / 100f,
                                                    onValueChange = {
                                                        lastVolTouchMs = System.currentTimeMillis()
                                                        onVolumeChange((it * 100f).toInt())
                                                    },
                                                    colors = SliderDefaults.colors(
                                                        thumbColor = Color.White,
                                                        activeTrackColor = Color.White,
                                                        inactiveTrackColor = Color.White.copy(alpha = 0.28f),
                                                    ),
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text("$volumePercent%", fontFamily = SFProDisplay, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.W800, modifier = Modifier.width(38.dp), textAlign = TextAlign.End)
                                            }
                                        } else {
                                            Row(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(Color.White.copy(alpha = 0.14f))
                                                    .border(0.8.dp, Color.White.copy(alpha = 0.26f), CircleShape)
                                                    .clickable {
                                                        showVolSlider = true
                                                        lastVolTouchMs = System.currentTimeMillis()
                                                    }
                                                    .padding(horizontal = 16.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, "Volume", tint = Color.White, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Volume · $volumePercent%", fontFamily = SFProDisplay, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.W700)
                                            }
                                        }
                                    }
                                }
                            }

                            FullPlayerRightMode.LYRICS -> {
                                val listState = rememberLazyListState()
                                val activeIdx = remember(lyricsLines, posMs) {
                                    lyricsLines.indexOfLast { it.timeMs <= posMs + 160L }.coerceAtLeast(0)
                                }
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
                                                color = Color.White.copy(alpha = 0.68f),
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.W700,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                        else -> {
                                            LazyColumn(
                                                state = listState,
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                                contentPadding = PaddingValues(vertical = 22.dp),
                                            ) {
                                                itemsIndexed(lyricsLines, key = { i, l -> "${l.timeMs}_$i" }) { idx, line ->
                                                    val isNow = idx == activeIdx
                                                    Text(
                                                        text = line.text,
                                                        fontFamily = SFProDisplay,
                                                        color = if (isNow) Color.White else Color.White.copy(alpha = 0.34f),
                                                        fontSize = if (isNow) 25.sp else 19.sp,
                                                        fontWeight = FontWeight.W800,
                                                        lineHeight = 32.sp,
                                                        modifier = Modifier.clickable { onSeekTo(line.timeMs) },
                                                    )
                                                }
                                            }
                                            lyricsSource?.let { src ->
                                                Text(
                                                    text = "Lyrics by $src",
                                                    fontFamily = SFProDisplay,
                                                    color = Color.White.copy(alpha = 0.48f),
                                                    fontSize = 11.sp,
                                                    modifier = Modifier.padding(top = 4.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            FullPlayerRightMode.QUEUE -> {
                                Column(Modifier.fillMaxSize()) {
                                    Text(
                                        text = "Continue Playing",
                                        fontFamily = SFProDisplay,
                                        color = Color.White,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.W800,
                                    )
                                    Text(
                                        text = "${playerState.queue.size} songs in Tamil AutoPlay queue",
                                        fontFamily = SFProDisplay,
                                        color = Color.White.copy(alpha = 0.65f),
                                        fontSize = 12.sp,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(bottom = 14.dp),
                                    ) {
                                        itemsIndexed(playerState.queue, key = { i, q -> "${q.videoId}_$i" }) { idx, qSong ->
                                            val isCur = idx == playerState.queueIndex
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(if (isCur) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.05f))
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
                                                    Text(
                                                        text = qSong.title,
                                                        fontFamily = SFProDisplay,
                                                        color = Color.White,
                                                        fontSize = 14.5.sp,
                                                        fontWeight = if (isCur) FontWeight.W800 else FontWeight.W600,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = qSong.artist,
                                                        fontFamily = SFProDisplay,
                                                        color = Color.White.copy(alpha = 0.68f),
                                                        fontSize = 12.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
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
            .background(if (active) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.10f))
            .border(0.9.dp, Color.White.copy(alpha = if (active) 0.55f else 0.20f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            fontFamily = SFProDisplay,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.W800 else FontWeight.W600,
        )
    }
}

private fun formatFullMs(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L)
    return "${total / 60L}:${(total % 60L).toString().padStart(2, '0')}"
}
