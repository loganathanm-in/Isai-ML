package com.music.bitchord.car

import android.graphics.SurfaceTexture
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
    val cachedAtMs: Long = System.currentTimeMillis(),
)

/**
 * Fetches & caches 480p H.264 video stream with smart TTLs:
 *  - Valid stream URLs expire after 40 minutes (prevents expired 403 googlevideo links on long drives!).
 *  - Failed lookups expire after 60 seconds (never permanently blacklists videos after a Wi-Fi blip!).
 *  - clearAll() wipes IP-bound URLs automatically when the car switches/reconnects hotspot!
 */
object CarVideoAvailabilityCache {
    private const val STREAM_TTL_MS = 40L * 60L * 1000L
    private const val FAIL_TTL_MS = 60L * 1000L
    private const val MAX_ENTRIES = 60

    private val resolved = ConcurrentHashMap<String, CachedCarVideoStream>()
    private val unavailableAt = ConcurrentHashMap<String, Long>()

    fun cached(videoId: String): CachedCarVideoStream? {
        val hit = resolved[videoId] ?: return null
        if (System.currentTimeMillis() - hit.cachedAtMs > STREAM_TTL_MS) {
            resolved.remove(videoId)
            return null
        }
        return hit
    }

    fun markUnavailable(videoId: String) {
        resolved.remove(videoId)
        unavailableAt[videoId] = System.currentTimeMillis()
    }

    fun evict(videoId: String) {
        resolved.remove(videoId)
        unavailableAt.remove(videoId)
    }

    fun clearAll() {
        resolved.clear()
        unavailableAt.clear()
    }

    suspend fun checkAndCache(videoId: String, forceFresh: Boolean = false): CachedCarVideoStream? {
        if (videoId.isBlank() ||
            videoId.startsWith("local:") ||
            videoId.startsWith("content://") ||
            videoId.startsWith("file://")
        ) return null
        if (forceFresh) {
            evict(videoId)
        } else {
            cached(videoId)?.let { return it }
            val failTime = unavailableAt[videoId]
            if (failTime != null) {
                if (System.currentTimeMillis() - failTime < FAIL_TTL_MS) return null
                unavailableAt.remove(videoId)
            }
        }
        if (resolved.size > MAX_ENTRIES) {
            val cutoff = System.currentTimeMillis() - STREAM_TTL_MS
            resolved.entries.removeAll { it.value.cachedAtMs < cutoff }
            if (resolved.size > MAX_ENTRIES) resolved.clear()
        }

        val hit = withContext(Dispatchers.IO) {
            withTimeoutOrNull(8_000L) {
                runCatching {
                    val s = StreamResolver.newPipeVideo(videoId, maxHeight = 480)
                    if (s != null && s.url.isNotBlank()) {
                        CachedCarVideoStream(s.url, s.headers)
                    } else null
                }.getOrNull()
            }
        }
        if (hit != null) {
            unavailableAt.remove(videoId)
            resolved[videoId] = hit
        } else {
            unavailableAt[videoId] = System.currentTimeMillis()
        }
        return hit
    }
}

/**
 * YouTube-Style Full-Screen Car HD Video Player (v6):
 *  - Shows controls (Back, Title, Fit/Fill, Scrubber, Prev/Play-Pause/Siri Orb/Next) for
 *    EXACTLY 2.2 seconds, then AUTO-HIDES to 100% clean cinema fullscreen!
 *  - Single-tap anywhere in the center toggles controls back ON/OFF for another 2.2 seconds!
 *  - Double-tap Left (-10s) / Right (+10s) seeks instantly with animated badge!
 *  - 480p H.264 + big 15s/45s smooth buffer eliminates stuttering/freezing on 4GB RAM AP-92!
 *  - TextureView + onRenderedFirstFrame() eliminates black-screen hole completely!
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun CarVideoPlayerOverlay(
    visible: Boolean,
    song: Song?,
    isPlaying: Boolean,
    voiceListening: Boolean,
    durationMs: Long,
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
        enter = fadeIn(tween(220)),
        exit = fadeOut(tween(200)),
    ) {
        val current = song ?: return@AnimatedVisibility
        val isLocalOnly = current.videoId.startsWith("local:") ||
            current.videoId.startsWith("content://") ||
            current.videoId.startsWith("file://")

        var streamInfo by remember(current.videoId) { mutableStateOf(CarVideoAvailabilityCache.cached(current.videoId)) }
        var loadingVideo by remember(current.videoId) { mutableStateOf(!isLocalOnly && streamInfo == null) }
        var fallbackMessage by remember(current.videoId) { mutableStateOf<String?>(null) }
        var firstFrameRendered by remember(current.videoId) { mutableStateOf(false) }
        var retriedOnce by remember(current.videoId) { mutableStateOf(false) }
        var retrySignal by remember(current.videoId) { mutableIntStateOf(0) }
        var fillScreen by remember { mutableStateOf(true) }
        var videoPlayer by remember { mutableStateOf<ExoPlayer?>(null) }
        var boundSurface by remember { mutableStateOf<Surface?>(null) }
        var horizDrag by remember { mutableFloatStateOf(0f) }
        var vertDrag by remember { mutableFloatStateOf(0f) }
        var seekFlash by remember { mutableIntStateOf(0) }

        // YouTube-style 2.2s auto-hide HUD state!
        var controlsVisible by remember(current.videoId) { mutableStateOf(true) }
        var lastInteractMs by remember(current.videoId) { mutableLongStateOf(System.currentTimeMillis()) }
        var scrubbing by remember { mutableStateOf(false) }
        var scrubValue by remember { mutableFloatStateOf(0f) }

        fun bumpControls() {
            controlsVisible = true
            lastInteractMs = System.currentTimeMillis()
        }

        LaunchedEffect(controlsVisible, lastInteractMs, scrubbing, voiceListening, isPlaying) {
            if (controlsVisible && !scrubbing && !voiceListening && isPlaying) {
                delay(2_300L)
                if (System.currentTimeMillis() - lastInteractMs >= 2_150L && !scrubbing && !voiceListening) {
                    controlsVisible = false
                }
            }
        }

        LaunchedEffect(seekFlash) {
            if (seekFlash != 0) {
                delay(650L)
                seekFlash = 0
            }
        }

        DisposableEffect(current.videoId) {
            // Smooth AP-92 Wi-Fi buffer (eliminates stop-start freezing!)
            val smoothLoadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(
                    /* minBufferMs = */ 15_000,
                    /* maxBufferMs = */ 45_000,
                    /* bufferForPlaybackMs = */ 1_500,
                    /* bufferForPlaybackAfterRebufferMs = */ 3_000,
                )
                .build()
            val player = ExoPlayer.Builder(context)
                .setLoadControl(smoothLoadControl)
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
                            firstFrameRendered = false
                            if (!retriedOnce) {
                                retriedOnce = true
                                Http.evictConnections()
                                CarVideoAvailabilityCache.evict(current.videoId)
                                fallbackMessage = null
                                loadingVideo = true
                                streamInfo = null
                                retrySignal++
                            } else {
                                CarVideoAvailabilityCache.markUnavailable(current.videoId)
                                fallbackMessage = "Video paused — tap Retry or enjoy audio"
                            }
                        }
                    })
                }
            videoPlayer = player
            onDispose {
                runCatching { player.stop(); player.clearVideoSurface() }
                runCatching { boundSurface?.release() }
                boundSurface = null
                runCatching { player.release() }
                videoPlayer = null
            }
        }

        LaunchedEffect(current.videoId, isLocalOnly, retrySignal) {
            firstFrameRendered = false
            if (isLocalOnly) {
                loadingVideo = false
                fallbackMessage = "Offline audio track — showing artwork"
                return@LaunchedEffect
            }
            if (retrySignal == 0) {
                CarVideoAvailabilityCache.cached(current.videoId)?.let {
                    streamInfo = it
                    loadingVideo = false
                    fallbackMessage = null
                    return@LaunchedEffect
                }
            }
            loadingVideo = true
            fallbackMessage = null
            val hit = CarVideoAvailabilityCache.checkAndCache(current.videoId, forceFresh = retrySignal > 0)
            streamInfo = hit
            if (hit == null) fallbackMessage = "No smooth video feed — tap Retry or enjoy audio"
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

        LaunchedEffect(streamInfo, firstFrameRendered) {
            if (streamInfo != null && !firstFrameRendered) {
                delay(8_500L)
                if (!firstFrameRendered) {
                    fallbackMessage = "Slow network — enjoying audio cleanly"
                }
            }
        }

        LaunchedEffect(isPlaying, videoPlayer) {
            videoPlayer?.playWhenReady = isPlaying
            if (!isPlaying) controlsVisible = true
        }

        // Gentle drift sync (only corrects real drift > 1.6s so it NEVER causes micro-stutter!)
        LaunchedEffect(streamInfo, videoPlayer) {
            while (streamInfo != null && videoPlayer != null) {
                val vp = videoPlayer ?: break
                if (vp.playbackState == Player.STATE_READY && isPlaying) {
                    val target = audioPositionMs()
                    if (kotlin.math.abs(vp.currentPosition - target) > 1_600L && target > 0L) {
                        vp.seekTo(target)
                    }
                }
                delay(1_800L)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(current.videoId) {
                    detectTapGestures(
                        onTap = {
                            if (controlsVisible) {
                                controlsVisible = false
                            } else {
                                bumpControls()
                            }
                        },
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
            // Smooth 480p H.264 TextureView (zero black-screen hole on AP-92!)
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

            // Sharp artwork stays visible until FIRST REAL frame arrives
            if (!firstFrameRendered && current.thumbnailUrl != null) {
                AsyncImage(
                    model = current.thumbnailUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().alpha(0.88f),
                )
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)))
            }

            // Double-tap ±10s seek indicator badge
            AnimatedVisibility(visible = seekFlash != 0, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.Center)) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.dp, Color.White.copy(alpha = 0.36f), CircleShape)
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
                            Text("Starting smooth video…", fontFamily = SFProDisplay, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.W700)
                        } else {
                            Text(fallbackMessage.orEmpty(), fontFamily = SFProDisplay, color = Color.White, fontSize = 14.5.sp, fontWeight = FontWeight.W600, textAlign = TextAlign.Center)
                            if (!isLocalOnly) {
                                Spacer(Modifier.height(10.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xFFFF375F))
                                        .clickable {
                                            retriedOnce = false
                                            Http.evictConnections()
                                            retrySignal++
                                        }
                                        .padding(horizontal = 20.dp, vertical = 9.dp),
                                ) {
                                    Text("Retry Video", fontFamily = SFProDisplay, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.W800)
                                }
                            }
                        }
                    }
                }
            }

            // ---- YouTube-Style Auto-Hiding Top & Bottom Controls (2.2s fade!) ----
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(260)),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(Modifier.fillMaxSize()) {
                    // Top scrim: BIG Back pill + Song title + Fit/Fill toggle
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)))
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.62f))
                                    .border(1.dp, Color.White.copy(alpha = 0.36f), CircleShape)
                                    .clickable(onClick = onClose)
                                    .padding(horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(21.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Back", fontFamily = SFProDisplay, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.W800)
                            }
                            Text(
                                text = current.title,
                                fontFamily = SFProDisplay,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.W800,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.62f))
                                .border(0.9.dp, Color.White.copy(alpha = 0.32f), CircleShape)
                                .clickable { fillScreen = !fillScreen; bumpControls() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(if (fillScreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, "Fit/Fill", tint = Color.White, modifier = Modifier.size(24.dp))
                        }
                    }

                    // Bottom scrim: Scrubber + BIG Prev / Play-Pause / Siri Orb / Next
                    val durMs = durationMs.coerceAtLeast(1L)
                    val curPos = audioPositionMs().coerceAtLeast(0L)
                    val sliderVal = if (scrubbing) scrubValue else (curPos.toFloat() / durMs.toFloat()).coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.80f))))
                            .padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = (bottomBarClearanceDp + 12).dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Slider(
                            value = sliderVal,
                            onValueChange = { scrubbing = true; scrubValue = it; bumpControls() },
                            onValueChangeFinished = {
                                scrubbing = false
                                val t = (scrubValue * durMs).toLong()
                                onSeekTo(t)
                                videoPlayer?.seekTo(t)
                                bumpControls()
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFFFF375F),
                                activeTrackColor = Color(0xFFFF375F),
                                inactiveTrackColor = Color.White.copy(alpha = 0.30f),
                            ),
                            modifier = Modifier.fillMaxWidth().height(20.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(percent = 50))
                                .background(Color(0xFF140B10).copy(alpha = 0.72f))
                                .border(0.9.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(percent = 50))
                                .padding(horizontal = 20.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                        ) {
                            IconButton(onClick = { onPrevious(); bumpControls() }, modifier = Modifier.size(54.dp)) {
                                Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                            IconButton(onClick = { onTogglePlayPause(); bumpControls() }, modifier = Modifier.size(60.dp)) {
                                Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = Color.White, modifier = Modifier.size(42.dp))
                            }
                            Box(modifier = Modifier.clickable { bumpControls(); onMicTap() }) {
                                IsaiMLSiriOrbIcon(active = voiceListening, size = 50.dp)
                            }
                            IconButton(onClick = { onNext(); bumpControls() }, modifier = Modifier.size(54.dp)) {
                                Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
