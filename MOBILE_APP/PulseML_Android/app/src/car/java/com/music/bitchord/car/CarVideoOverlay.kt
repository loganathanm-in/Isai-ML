package com.music.bitchord.car

import android.view.SurfaceView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import coil3.compose.AsyncImage
import com.music.bitchord.data.CarAudioFocusBridge
import com.music.bitchord.data.Http
import com.music.bitchord.data.innertube.StreamResolver
import com.music.bitchord.data.model.Song
import com.music.bitchord.ui.theme.SFProDisplay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

data class CachedCarVideoStream(
    val url: String,
    val headers: Map<String, String>,
)

/**
 * Caches resolved H.264 video availability per track so:
 *  - The "Video" pill button ONLY appears when a real video stream exists (ZERO dead spinners!).
 *  - Opening Video mode starts INSTANTLY on cached hits with zero redundant network scrapes!
 */
object CarVideoAvailabilityCache {
    private val resolved = ConcurrentHashMap<String, CachedCarVideoStream>()
    private val unavailable = ConcurrentHashMap.newKeySet<String>()

    fun cached(videoId: String): CachedCarVideoStream? = resolved[videoId]
    fun isKnownUnavailable(videoId: String): Boolean = videoId in unavailable

    suspend fun checkAndCache(videoId: String): CachedCarVideoStream? {
        if (videoId.isBlank() ||
            videoId.startsWith("local:") ||
            videoId.startsWith("content://") ||
            videoId.startsWith("file://")
        ) return null
        resolved[videoId]?.let { return it }
        if (videoId in unavailable) return null

        val hit = withContext(Dispatchers.IO) {
            withTimeoutOrNull(5_500L) {
                runCatching {
                    val s = StreamResolver.newPipeVideo(videoId, maxHeight = 720)
                    if (s != null && s.url.isNotBlank()) {
                        CachedCarVideoStream(s.url, s.headers)
                    } else null
                }.getOrNull()
            }
        }
        if (hit != null) {
            resolved[videoId] = hit
        } else {
            unavailable.add(videoId)
        }
        return hit
    }
}

/**
 * Native hardware-accelerated HD Video Overlay (v4 — fast start, zoom/fill toggle, bigger HUD!).
 *
 * Plays H.264 MP4 silently on ExoPlayer + SurfaceView synced tightly to PlaybackService's
 * studio audio stream. Tuned DefaultLoadControl cuts startup wait dramatically on car Wi-Fi.
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun CarVideoPlayerOverlay(
    visible: Boolean,
    song: Song?,
    isPlaying: Boolean,
    audioPositionMs: () -> Long,
    bottomBarClearanceDp: Int,
    onClose: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onMicTap: () -> Unit,
) {
    val context = LocalContext.current

    DisposableEffect(visible) {
        CarAudioFocusBridge.manualVideoActive = visible
        onDispose { CarAudioFocusBridge.manualVideoActive = false }
    }

    AnimatedVisibility(
        visible = visible && song != null,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        val current = song ?: return@AnimatedVisibility
        val isLocalOnly = current.videoId.startsWith("local:") ||
            current.videoId.startsWith("content://") ||
            current.videoId.startsWith("file://")

        var streamInfo by remember(current.videoId) { mutableStateOf(CarVideoAvailabilityCache.cached(current.videoId)) }
        var loadingVideo by remember(current.videoId) { mutableStateOf(!isLocalOnly && streamInfo == null) }
        var fallbackMessage by remember(current.videoId) { mutableStateOf<String?>(null) }
        var surfaceReady by remember { mutableStateOf(false) }
        var fillScreen by remember { mutableStateOf(true) }
        var videoPlayer by remember { mutableStateOf<ExoPlayer?>(null) }
        var horizDrag by remember { mutableFloatStateOf(0f) }
        var vertDrag by remember { mutableFloatStateOf(0f) }

        DisposableEffect(Unit) {
            val fastLoadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 6_000,
                    /* maxBufferMs = */ 22_000,
                    /* bufferForPlaybackMs = */ 1_000,
                    /* bufferForPlaybackAfterRebufferMs = */ 1_800,
                )
                .build()
            val player = ExoPlayer.Builder(context)
                .setLoadControl(fastLoadControl)
                .build()
                .apply {
                    volume = 0f
                    repeatMode = Player.REPEAT_MODE_OFF
                }
            videoPlayer = player
            onDispose {
                runCatching { player.release() }
                videoPlayer = null
            }
        }

        LaunchedEffect(current.videoId, isLocalOnly) {
            if (isLocalOnly) {
                loadingVideo = false
                fallbackMessage = "Offline audio track — showing artwork"
                return@LaunchedEffect
            }
            CarVideoAvailabilityCache.cached(current.videoId)?.let {
                streamInfo = it
                loadingVideo = false
                fallbackMessage = null
                return@LaunchedEffect
            }
            loadingVideo = true
            fallbackMessage = null
            val hit = CarVideoAvailabilityCache.checkAndCache(current.videoId)
            streamInfo = hit
            if (hit == null) {
                fallbackMessage = "No HD video available — enjoying studio audio"
            }
            loadingVideo = false
        }

        LaunchedEffect(streamInfo, videoPlayer) {
            val info = streamInfo ?: return@LaunchedEffect
            val vp = videoPlayer ?: return@LaunchedEffect
            val dsFactory = OkHttpDataSource.Factory(Http.client)
                .setDefaultRequestProperties(info.headers)
            val source = DefaultMediaSourceFactory(dsFactory)
                .createMediaSource(MediaItem.fromUri(info.url))
            vp.setMediaSource(source)
            vp.seekTo(audioPositionMs().coerceAtLeast(0L))
            vp.prepare()
            vp.playWhenReady = isPlaying
        }

        LaunchedEffect(isPlaying, videoPlayer) {
            videoPlayer?.playWhenReady = isPlaying
        }

        LaunchedEffect(streamInfo, videoPlayer) {
            while (streamInfo != null && videoPlayer != null) {
                val vp = videoPlayer ?: break
                if (vp.playbackState == Player.STATE_READY && isPlaying) {
                    val target = audioPositionMs()
                    val drift = kotlin.math.abs(vp.currentPosition - target)
                    if (drift > 1_100L && target > 0L) {
                        vp.seekTo(target)
                    }
                }
                delay(1_200L)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF070406))
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (horizDrag < -110f) onNext()
                            else if (horizDrag > 110f) onPrevious()
                            horizDrag = 0f
                        },
                        onDragCancel = { horizDrag = 0f },
                        onHorizontalDrag = { _, d -> horizDrag += d },
                    )
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (vertDrag > 130f) onClose()
                            vertDrag = 0f
                        },
                        onDragCancel = { vertDrag = 0f },
                        onVerticalDrag = { _, d -> vertDrag += d },
                    )
                },
        ) {
            if (current.thumbnailUrl != null) {
                AsyncImage(
                    model = current.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().alpha(if (streamInfo != null && surfaceReady) 0.10f else 0.78f),
                )
            }

            if (streamInfo != null && videoPlayer != null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    AndroidView(
                        modifier = if (fillScreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                        factory = { ctx ->
                            SurfaceView(ctx).also { sv ->
                                videoPlayer?.setVideoSurfaceView(sv)
                                surfaceReady = true
                            }
                        },
                        update = { sv ->
                            videoPlayer?.setVideoSurfaceView(sv)
                        },
                        onRelease = { sv ->
                            runCatching { videoPlayer?.clearVideoSurfaceView(sv) }
                        },
                    )
                }
            }

            if (loadingVideo || fallbackMessage != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .border(0.9.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(22.dp))
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (loadingVideo) {
                            CircularProgressIndicator(color = Color(0xFFFF375F), strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Starting HD Video…",
                                fontFamily = SFProDisplay,
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.W700,
                            )
                        } else {
                            Text(
                                text = fallbackMessage.orEmpty(),
                                fontFamily = SFProDisplay,
                                color = Color.White,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.W600,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }

            // Top Floating HUD: Title + Zoom/Fit + BIG Audio Mode Close button!
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.50f))
                        .border(0.9.dp, Color.White.copy(alpha = 0.26f), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = current.title,
                        fontFamily = SFProDisplay,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.W800,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("HD", fontFamily = SFProDisplay, color = Color(0xFFFF375F), fontSize = 11.sp, fontWeight = FontWeight.W800)
                }

                Spacer(Modifier.width(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Zoom / Fit toggle
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.58f))
                            .border(0.9.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                            .clickable { fillScreen = !fillScreen },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (fillScreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            "Fit/Fill",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp),
                        )
                    }

                    // BIG Clear Audio Mode button (easy to tap while driving!)
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.70f))
                            .border(1.dp, Color.White.copy(alpha = 0.36f), CircleShape)
                            .clickable(onClick = onClose)
                            .padding(horizontal = 20.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Close, "Close Video", tint = Color.White, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Audio Only", fontFamily = SFProDisplay, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.W800)
                    }
                }
            }

            // Bottom floating Liquid-Glass pill cleanly above myTVS bottom bar
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = (bottomBarClearanceDp + 16).dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(Color(0xFF140B10).copy(alpha = 0.78f))
                    .border(0.9.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(percent = 50))
                    .padding(horizontal = 16.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                IconButton(onClick = onPrevious, modifier = Modifier.size(50.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(32.dp))
                }
                IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(52.dp)) {
                    Icon(
                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        "Play/Pause",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp),
                    )
                }
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFF375F))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .clickable(onClick = onMicTap),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Mic, "Voice Mic", tint = Color.White, modifier = Modifier.size(26.dp))
                }
                IconButton(onClick = onNext, modifier = Modifier.size(50.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(32.dp))
                }
            }
        }
    }
}
