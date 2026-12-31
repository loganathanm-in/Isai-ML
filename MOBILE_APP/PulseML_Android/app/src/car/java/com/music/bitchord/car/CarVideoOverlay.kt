package com.music.bitchord.car

import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.media3.common.PlaybackException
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
import com.music.bitchord.ui.components.IsaiMLSiriOrbIcon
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

object CarVideoAvailabilityCache {
    private val resolved = ConcurrentHashMap<String, CachedCarVideoStream>()
    private val unavailable = ConcurrentHashMap.newKeySet<String>()

    fun cached(videoId: String): CachedCarVideoStream? = resolved[videoId]
    fun isKnownUnavailable(videoId: String): Boolean = videoId in unavailable
    fun markUnavailable(videoId: String) {
        resolved.remove(videoId)
        unavailable.add(videoId)
    }

    suspend fun checkAndCache(videoId: String): CachedCarVideoStream? {
        if (videoId.isBlank() ||
            videoId.startsWith("local:") ||
            videoId.startsWith("content://") ||
            videoId.startsWith("file://")
        ) return null
        resolved[videoId]?.let { return it }
        if (videoId in unavailable) return null

        val hit = withContext(Dispatchers.IO) {
            withTimeoutOrNull(5_000L) {
                runCatching {
                    val s = StreamResolver.newPipeVideo(videoId, maxHeight = 720)
                    if (s != null && s.url.isNotBlank()) {
                        CachedCarVideoStream(s.url, s.headers)
                    } else null
                }.getOrNull()
            }
        }
        if (hit != null) resolved[videoId] = hit else unavailable.add(videoId)
        return hit
    }
}

/**
 * v5 Hardware-Accelerated HD Video Overlay — ZERO BLACK SCREEN!
 *
 * Key fixes vs v4:
 *  - Switched SurfaceView -> TextureView (NEVER punches a black hole on myTVS AP-92!).
 *  - Keeps album artwork at 100% until Player.Listener.onRenderedFirstFrame() fires!
 *  - Auto-handles decode errors cleanly (marks video unavailable & shows clean message).
 *  - Double-tap LEFT = -10s / Double-tap RIGHT = +10s with animated feedback!
 *  - Swipe left/right = Next / Prev, swipe down = Audio Only!
 *  - Animated IsaiMLSiriOrbIcon voice trigger!
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun CarVideoPlayerOverlay(
    visible: Boolean,
    song: Song?,
    isPlaying: Boolean,
    voiceListening: Boolean,
    audioPositionMs: () -> Long,
    onSeekTo: (Long) -> Unit,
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
        var firstFrameRendered by remember(current.videoId) { mutableStateOf(false) }
        var fillScreen by remember { mutableStateOf(true) }
        var videoPlayer by remember { mutableStateOf<ExoPlayer?>(null) }
        var boundSurface by remember { mutableStateOf<Surface?>(null) }
        var horizDrag by remember { mutableFloatStateOf(0f) }
        var vertDrag by remember { mutableFloatStateOf(0f) }
        var seekFlash by remember { mutableIntStateOf(0) } // -10 or +10

        LaunchedEffect(seekFlash) {
            if (seekFlash != 0) {
                delay(650L)
                seekFlash = 0
            }
        }

        DisposableEffect(current.videoId) {
            val fastLoadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(6_000, 20_000, 800, 1_500)
                .build()
            val player = ExoPlayer.Builder(context)
                .setLoadControl(fastLoadControl)
                .build()
                .apply {
                    volume = 0f
                    repeatMode = Player.REPEAT_MODE_OFF
                    addListener(object : Player.Listener {
                        override fun onRenderedFirstFrame() {
                            firstFrameRendered = true
                            fallbackMessage = null
                        }
                        override fun onPlayerError(error: PlaybackException) {
                            CarVideoAvailabilityCache.markUnavailable(current.videoId)
                            firstFrameRendered = false
                            fallbackMessage = "Video unavailable on this head unit — enjoying audio"
                        }
                    })
                }
            videoPlayer = player
            onDispose {
                runCatching { boundSurface?.release() }
                boundSurface = null
                runCatching { player.release() }
                videoPlayer = null
            }
        }

        LaunchedEffect(current.videoId, isLocalOnly) {
            firstFrameRendered = false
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
            if (hit == null) fallbackMessage = "No HD video for this song — playing studio audio"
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

        // Guard against stuck black buffer: if no first frame renders after 7.5s, show clean fallback!
        LaunchedEffect(streamInfo, firstFrameRendered) {
            if (streamInfo != null && !firstFrameRendered) {
                delay(7_500L)
                if (!firstFrameRendered) {
                    fallbackMessage = "Video slow to load — playing audio cleanly"
                }
            }
        }

        LaunchedEffect(isPlaying, videoPlayer) {
            videoPlayer?.playWhenReady = isPlaying
        }

        LaunchedEffect(streamInfo, videoPlayer) {
            while (streamInfo != null && videoPlayer != null) {
                val vp = videoPlayer ?: break
                if (vp.playbackState == Player.STATE_READY && isPlaying) {
                    val target = audioPositionMs()
                    if (kotlin.math.abs(vp.currentPosition - target) > 1_100L && target > 0L) {
                        vp.seekTo(target)
                    }
                }
                delay(1_200L)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A0608))
                .pointerInput(current.videoId) {
                    detectTapGestures(
                        onDoubleTap = { offset ->
                            val delta = if (offset.x < size.width / 2f) -10_000L else +10_000L
                            val nextMs = (audioPositionMs() + delta).coerceAtLeast(0L)
                            onSeekTo(nextMs)
                            videoPlayer?.seekTo(nextMs)
                            seekFlash = if (delta < 0) -10 else 10
                        },
                    )
                }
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
                            if (vertDrag > 125f) onClose()
                            vertDrag = 0f
                        },
                        onDragCancel = { vertDrag = 0f },
                        onVerticalDrag = { _, d -> vertDrag += d },
                    )
                },
        ) {
            // Render TextureView INSIDE Compose hierarchy (fixes black screen hole on AP-92!)
            if (streamInfo != null && videoPlayer != null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AndroidView(
                        modifier = (if (fillScreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth().aspectRatio(16f / 9f))
                            .alpha(if (firstFrameRendered) 1f else 0f),
                        factory = { ctx ->
                            TextureView(ctx).apply {
                                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                        val s = Surface(st)
                                        boundSurface = s
                                        videoPlayer?.setVideoSurface(s)
                                    }
                                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) = Unit
                                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                        videoPlayer?.clearVideoSurface()
                                        runCatching { boundSurface?.release() }
                                        boundSurface = null
                                        return true
                                    }
                                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) = Unit
                                }
                            }
                        },
                        onRelease = {
                            runCatching { videoPlayer?.clearVideoSurface() }
                        },
                    )
                }
            }

            // Sharp artwork stays VISIBLE at 100% until FIRST REAL video frame renders (ZERO black screen!)
            if (!firstFrameRendered && current.thumbnailUrl != null) {
                AsyncImage(
                    model = current.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().alpha(0.90f),
                )
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
            }

            // Double-tap ±10s seek indicator badge
            AnimatedVisibility(visible = seekFlash != 0, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.Center)) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(if (seekFlash < 0) Icons.Rounded.FastRewind else Icons.Rounded.FastForward, null, tint = Color.White, modifier = Modifier.size(28.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (seekFlash < 0) "-10 sec" else "+10 sec", fontFamily = SFProDisplay, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.W800)
                }
            }

            if ((loadingVideo || fallbackMessage != null) && !firstFrameRendered && seekFlash == 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.Black.copy(alpha = 0.64f))
                        .border(0.9.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(22.dp))
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (loadingVideo || (streamInfo != null && fallbackMessage == null)) {
                            CircularProgressIndicator(color = Color(0xFFFF375F), strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
                            Spacer(Modifier.height(10.dp))
                            Text("Starting HD Video…", fontFamily = SFProDisplay, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.W700)
                        } else {
                            Text(fallbackMessage.orEmpty(), fontFamily = SFProDisplay, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.W600, textAlign = TextAlign.Center)
                        }
                    }
                }
            }

            // Top HUD
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)))
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.54f))
                        .border(0.9.dp, Color.White.copy(alpha = 0.26f), CircleShape)
                        .padding(horizontal = 16.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(current.title, fontFamily = SFProDisplay, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.W800, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.width(8.dp))
                    Text("HD", fontFamily = SFProDisplay, color = Color(0xFFFF375F), fontSize = 11.sp, fontWeight = FontWeight.W800)
                }

                Spacer(Modifier.width(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.62f))
                            .border(0.9.dp, Color.White.copy(alpha = 0.34f), CircleShape)
                            .clickable { fillScreen = !fillScreen },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (fillScreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, "Fit/Fill", tint = Color.White, modifier = Modifier.size(25.dp))
                    }
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.74f))
                            .border(1.1.dp, Color.White.copy(alpha = 0.40f), CircleShape)
                            .clickable(onClick = onClose)
                            .padding(horizontal = 22.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Close, "Close Video", tint = Color.White, modifier = Modifier.size(21.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Audio Only", fontFamily = SFProDisplay, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.W800)
                    }
                }
            }

            // Bottom Liquid-Glass Dock cleanly above myTVS bottom bar
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = (bottomBarClearanceDp + 16).dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(Color(0xFF140B10).copy(alpha = 0.72f))
                    .border(0.9.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(percent = 50))
                    .padding(horizontal = 18.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                IconButton(onClick = onPrevious, modifier = Modifier.size(50.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(32.dp))
                }
                IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(54.dp)) {
                    Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = Color.White, modifier = Modifier.size(38.dp))
                }
                Box(modifier = Modifier.clickable(onClick = onMicTap)) {
                    IsaiMLSiriOrbIcon(active = voiceListening, size = 48.dp)
                }
                IconButton(onClick = onNext, modifier = Modifier.size(50.dp)) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(32.dp))
                }
            }
        }
    }
}
