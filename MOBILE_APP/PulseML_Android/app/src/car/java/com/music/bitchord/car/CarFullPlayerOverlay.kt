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
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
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
import com.music.bitchord.data.model.Song
import com.music.bitchord.download.DownloadState
import com.music.bitchord.playback.PlayerState
import com.music.bitchord.ui.theme.SFProDisplay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class FullPlayerRightMode {
    CONTROLS,
    LYRICS,
    QUEUE,
}

/**
 * Full-Screen Landscape Liquid-Glass Now Playing (matches the Magale mobile landscape layout!).
 *
 * - Opened by pinching-out (2-finger zoom) on artwork thumbnail OR tapping Expand.
 * - Left 48%: Sharp full-bleed artwork smoothly feathered into dominant artwork color wash.
 * - Right 52%: Controls / Glowing Word-Synced Tamil Lyrics / Continue Playing Queue.
 * - Dismiss via Swipe Down from center, Pinch-In, or Collapse button.
 * - Zero Modifier.blur() -> silky 60fps on myTVS AP-92 (4GB RAM)!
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

        var scrubbing by remember { mutableStateOf(false) }
        var scrubValue by remember { mutableFloatStateOf(0f) }
        var vertDrag by remember { mutableFloatStateOf(0f) }
        var horizDrag by remember { mutableFloatStateOf(0f) }

        val posMs = playerState.position.positionMs
        val durMs = playerState.durationMs.coerceAtLeast(1L)
        val sliderPos = if (scrubbing) scrubValue else (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)

        // Fetch real synced Tamil lyrics from LyricsRepository when Lyrics mode is opened!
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

        val warmDark = Color(
            red = (dominantColor.red * 0.42f).coerceIn(0.06f, 0.36f),
            green = (dominantColor.green * 0.38f).coerceIn(0.04f, 0.28f),
            blue = (dominantColor.blue * 0.38f).coerceIn(0.05f, 0.28f),
            alpha = 1f,
        )
        val warmMid = Color(
            red = (dominantColor.red * 0.62f).coerceIn(0.10f, 0.50f),
            green = (dominantColor.green * 0.54f).coerceIn(0.07f, 0.40f),
            blue = (dominantColor.blue * 0.50f).coerceIn(0.08f, 0.36f),
            alpha = 1f,
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.horizontalGradient(listOf(warmDark, warmMid, warmDark)))
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (zoom < 0.86f) onDismiss()
                    }
                },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomBarClearanceDp.dp),
            ) {
                // ---- LEFT HALF: Full-Bleed Artwork feathered into warm gradient wash ----
                Box(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (horizDrag < -95f) onNext()
                                    else if (horizDrag > 95f) onPrevious()
                                    horizDrag = 0f
                                },
                                onDragCancel = { horizDrag = 0f },
                                onHorizontalDrag = { _, d -> horizDrag += d },
                            )
                        }
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    if (vertDrag > 120f) onDismiss()
                                    vertDrag = 0f
                                },
                                onDragCancel = { vertDrag = 0f },
                                onVerticalDrag = { _, d -> vertDrag += d },
                            )
                        },
                ) {
                    if (song.thumbnailUrl != null) {
                        AsyncImage(
                            model = song.thumbnailUrl,
                            contentDescription = song.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(Modifier.fillMaxSize().background(warmDark), contentAlignment = Alignment.Center) {
                            Image(
                                painter = painterResource(R.drawable.isaiml_note_mark),
                                contentDescription = null,
                                modifier = Modifier.size(140.dp),
                            )
                        }
                    }

                    // Seamless horizontal feather into right half (exact Magale aesthetic!)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to Color.Transparent,
                                    0.58f to Color.Transparent,
                                    1.0f to warmMid,
                                ),
                            ),
                    )
                    // Subtle bottom scrim for Liquid-Glass pill row
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(110.dp)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.52f)))),
                    )

                    // Top-left Collapse pill (just like YouTube pull-down!)
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(16.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.42f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowDown, "Back", tint = Color.White, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Back", fontFamily = SFProDisplay, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.W600)
                    }

                    // Bottom Frosted Action Dock: Video / Lyrics / Queue / Voice Mic
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlassCircleButton(active = false, onClick = onOpenVideo, enabled = isOnline) {
                            Icon(Icons.Rounded.OndemandVideo, "HD Video", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        GlassCircleButton(
                            active = rightMode == FullPlayerRightMode.LYRICS,
                            onClick = {
                                rightMode = if (rightMode == FullPlayerRightMode.LYRICS) FullPlayerRightMode.CONTROLS
                                else FullPlayerRightMode.LYRICS
                            },
                        ) {
                            Icon(Icons.Rounded.Lyrics, "Lyrics", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        GlassCircleButton(
                            active = rightMode == FullPlayerRightMode.QUEUE,
                            onClick = {
                                rightMode = if (rightMode == FullPlayerRightMode.QUEUE) FullPlayerRightMode.CONTROLS
                                else FullPlayerRightMode.QUEUE
                            },
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, "Up Next", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFF375F))
                                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                                .clickable(onClick = onMicTap),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Mic, "Voice Mic", tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                    }
                }

                // ---- RIGHT HALF: Controls / Synced Lyrics / Continue Playing Queue ----
                Column(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight()
                        .padding(horizontal = 28.dp, vertical = 22.dp),
                ) {
                    // Top grab handle (tap or pull down to collapse!)
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(46.dp)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.42f))
                            .clickable(onClick = onDismiss),
                    )
                    Spacer(Modifier.height(14.dp))

                    AnimatedContent(
                        targetState = rightMode,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "fullPlayerRight",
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
                                        color = Color.White.copy(alpha = 0.65f),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.W500,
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
                                                fontSize = 26.sp,
                                                fontWeight = FontWeight.W800,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = song.artist,
                                                fontFamily = SFProDisplay,
                                                color = Color.White.copy(alpha = 0.78f),
                                                fontSize = 15.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        GlassCircleButton(
                                            active = isSaved,
                                            onClick = onDownloadCurrent,
                                            enabled = !isSaved && dlState !is DownloadState.Running,
                                        ) {
                                            when {
                                                isSaved -> Icon(Icons.Rounded.CheckCircle, "Saved", tint = Color(0xFF34C759))
                                                dlState is DownloadState.Running -> CircularProgressIndicator(
                                                    progress = { dlState.fraction.coerceIn(0.05f, 1f) },
                                                    color = Color.White,
                                                    strokeWidth = 2.4.dp,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                                else -> Icon(Icons.Rounded.Download, "Save Offline", tint = Color.White)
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
                                            inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                                        ),
                                    )
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(formatFullMs(if (scrubbing) (scrubValue * durMs).toLong() else posMs), fontFamily = SFProDisplay, color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
                                        Text(formatFullMs(playerState.durationMs), fontFamily = SFProDisplay, color = Color.White.copy(alpha = 0.72f), fontSize = 12.sp)
                                    }

                                    Spacer(Modifier.height(16.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        IconButton(onClick = onPrevious, modifier = Modifier.size(68.dp)) {
                                            Icon(Icons.Rounded.SkipPrevious, "Prev", tint = Color.White, modifier = Modifier.size(48.dp))
                                        }
                                        IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(84.dp)) {
                                            Icon(
                                                if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                "Play/Pause",
                                                tint = Color.White,
                                                modifier = Modifier.size(66.dp),
                                            )
                                        }
                                        IconButton(onClick = onNext, modifier = Modifier.size(68.dp)) {
                                            Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(48.dp))
                                        }
                                    }

                                    Spacer(Modifier.height(18.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, null, tint = Color.White.copy(alpha = 0.75f), modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Slider(
                                            value = volumePercent / 100f,
                                            onValueChange = { onVolumeChange((it * 100f).toInt()) },
                                            colors = SliderDefaults.colors(
                                                thumbColor = Color.White,
                                                activeTrackColor = Color.White,
                                                inactiveTrackColor = Color.White.copy(alpha = 0.25f),
                                            ),
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "$volumePercent%",
                                            fontFamily = SFProDisplay,
                                            color = Color.White.copy(alpha = 0.85f),
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.W700,
                                            modifier = Modifier.width(38.dp),
                                            textAlign = TextAlign.End,
                                        )
                                    }
                                }
                            }

                            FullPlayerRightMode.LYRICS -> {
                                val listState = rememberLazyListState()
                                val activeIdx = remember(lyricsLines, posMs) {
                                    lyricsLines.indexOfLast { it.timeMs <= posMs + 200L }.coerceAtLeast(0)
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
                                                color = Color.White.copy(alpha = 0.65f),
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.W600,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                        else -> {
                                            LazyColumn(
                                                state = listState,
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(16.dp),
                                                contentPadding = PaddingValues(vertical = 26.dp),
                                            ) {
                                                itemsIndexed(lyricsLines) { idx, line ->
                                                    val isNow = idx == activeIdx
                                                    Text(
                                                        text = line.text,
                                                        fontFamily = SFProDisplay,
                                                        color = if (isNow) Color.White else Color.White.copy(alpha = 0.34f),
                                                        fontSize = if (isNow) 25.sp else 20.sp,
                                                        fontWeight = if (isNow) FontWeight.W800 else FontWeight.W600,
                                                        lineHeight = 32.sp,
                                                        modifier = Modifier.clickable { onSeekTo(line.timeMs) },
                                                    )
                                                }
                                            }
                                            lyricsSource?.let { src ->
                                                Text(
                                                    text = "Lyrics by $src",
                                                    fontFamily = SFProDisplay,
                                                    color = Color.White.copy(alpha = 0.50f),
                                                    fontSize = 11.5.sp,
                                                    modifier = Modifier.padding(top = 6.dp),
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
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.W800,
                                    )
                                    Text(
                                        text = "${playerState.queue.size} songs in Tamil AutoPlay queue",
                                        fontFamily = SFProDisplay,
                                        color = Color.White.copy(alpha = 0.62f),
                                        fontSize = 12.sp,
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        contentPadding = PaddingValues(bottom = 16.dp),
                                    ) {
                                        itemsIndexed(playerState.queue) { idx, qSong ->
                                            val isCur = idx == playerState.queueIndex
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(if (isCur) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                                                    .clickable { onPlayQueueIndex(idx) }
                                                    .padding(horizontal = 8.dp, vertical = 7.dp),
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
                                                        color = Color.White.copy(alpha = 0.65f),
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
private fun GlassCircleButton(
    active: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (active) Color.White.copy(alpha = 0.30f) else Color.Black.copy(alpha = 0.36f))
            .border(0.9.dp, Color.White.copy(alpha = if (active) 0.55f else 0.22f), CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

private fun formatFullMs(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L)
    return "${total / 60L}:${(total % 60L).toString().padStart(2, '0')}"
}
