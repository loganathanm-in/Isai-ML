package com.music.bitchord.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.music.bitchord.R
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.StrokeCap
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Crisp synthesized crystalline voice-assistant activation chime ("ting-whoosh").
 * 100% original procedural audio — zero copyrighted external files.
 */
object IsaiMLVoiceChime {
    fun playActivate() {
        thread(name = "isai-voice-chime", isDaemon = true) {
            runCatching {
                val sampleRate = 24_000
                val durationSec = 0.24
                val numSamples = (sampleRate * durationSec).toInt()
                val pcm = ShortArray(numSamples)
                for (i in 0 until numSamples) {
                    val t = i.toDouble() / sampleRate
                    val attack = (t / 0.014).coerceIn(0.0, 1.0)
                    val decay = exp(-t * 14.0)
                    val env = attack * decay
                    val f1 = 659.25
                    val f2 = 987.77
                    val w2 = ((t - 0.045) / 0.015).coerceIn(0.0, 1.0)
                    val sample = sin(2.0 * PI * f1 * t) * 0.55 + sin(2.0 * PI * f2 * t) * 0.45 * w2
                    pcm[i] = (sample * env * 12_000.0).toInt().coerceIn(-32767, 32767).toShort()
                }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(300)
                track.release()
            }
        }
    }
}

/**
 * Authentic animated iOS Siri-inspired multi-color translucent glass orb for the
 * center navigation tab: layered swirling cyan, electric blue, violet, and
 * rose-pink energy petals orbiting a luminous white core.
 */
@Composable
fun IsaiMLSiriOrbIcon(
    active: Boolean,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier,
) {
    val inf = rememberInfiniteTransition(label = "voiceOrb")
    val spinA by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (active) 2400 else 5600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbSpinA",
    )
    val spinB by inf.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (active) 3200 else 7200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbSpinB",
    )
    val pulse by inf.animateFloat(
        initialValue = if (active) 0.94f else 0.96f,
        targetValue = if (active) 1.12f else 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (active) 760 else 1700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orbPulse",
    )
    val wave by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (active) 1300 else 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbWave",
    )
    Canvas(modifier = modifier.size(size).scale(pulse)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension / 2f
        val orbR = r * 0.80f

        // Expanding subtle aura ripple while listening (or soft breathing idle halo)
        drawCircle(
            brush = Brush.sweepGradient(
                listOf(Color(0xFF00E5FF), Color(0xFF6366F1), Color(0xFFFF2D75), Color(0xFF00E5FF)),
            ),
            radius = r * (0.80f + wave * 0.34f),
            alpha = (1f - wave) * (if (active) 0.65f else 0.25f),
            style = Stroke(width = (if (active) 1.6.dp else 1.0.dp).toPx()),
        )

        // Deep obsidian translucent sphere backdrop
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF1A1F38),
                    Color(0xFF0C1022),
                    Color(0xFF06070F),
                ),
                center = Offset(cx, cy),
                radius = orbR,
            ),
            radius = orbR,
        )

        // Swirling Siri ribbons / petals (Screen blend for authentic additive glow!)
        rotate(spinA, pivot = Offset(cx, cy)) {
            drawOval(
                brush = Brush.linearGradient(
                    listOf(Color(0xFF00F0FF).copy(alpha = 0.85f), Color(0xFF2979FF).copy(alpha = 0.45f)),
                ),
                topLeft = Offset(cx - orbR * 0.72f, cy - orbR * 0.36f),
                size = androidx.compose.ui.geometry.Size(orbR * 1.44f, orbR * 0.72f),
                blendMode = BlendMode.Screen,
            )
            drawOval(
                brush = Brush.linearGradient(
                    listOf(Color(0xFFFF2D75).copy(alpha = 0.88f), Color(0xFF9333EA).copy(alpha = 0.50f)),
                ),
                topLeft = Offset(cx - orbR * 0.36f, cy - orbR * 0.72f),
                size = androidx.compose.ui.geometry.Size(orbR * 0.72f, orbR * 1.44f),
                blendMode = BlendMode.Screen,
            )
        }
        rotate(spinB, pivot = Offset(cx, cy)) {
            drawOval(
                brush = Brush.linearGradient(
                    listOf(Color(0xFF38BDF8).copy(alpha = 0.75f), Color(0xFFC084FC).copy(alpha = 0.75f)),
                ),
                topLeft = Offset(cx - orbR * 0.66f, cy - orbR * 0.34f),
                size = androidx.compose.ui.geometry.Size(orbR * 1.32f, orbR * 0.68f),
                blendMode = BlendMode.Screen,
            )
            drawOval(
                brush = Brush.linearGradient(
                    listOf(Color(0xFF14B8A6).copy(alpha = 0.70f), Color(0xFFFB7185).copy(alpha = 0.70f)),
                ),
                topLeft = Offset(cx - orbR * 0.30f, cy - orbR * 0.64f),
                size = androidx.compose.ui.geometry.Size(orbR * 0.60f, orbR * 1.28f),
                blendMode = BlendMode.Screen,
            )
        }

        // Bright luminous pearl core center (signature Siri gleam)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.98f),
                    Color(0xFFE0F7FF).copy(alpha = 0.68f),
                    Color(0xFFFF85B3).copy(alpha = 0.25f),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = orbR * 0.56f,
            ),
            radius = orbR * 0.56f,
            blendMode = BlendMode.Screen,
        )

        // Crisp glass specular outer rim
        drawCircle(
            brush = Brush.sweepGradient(
                listOf(
                    Color.White.copy(alpha = 0.85f),
                    Color(0xFF00E5FF).copy(alpha = 0.75f),
                    Color(0xFFA855F7).copy(alpha = 0.75f),
                    Color(0xFFFF2D75).copy(alpha = 0.78f),
                    Color.White.copy(alpha = 0.85f),
                ),
            ),
            radius = orbR,
            style = Stroke(width = (1.15.dp).toPx()),
        )
    }
}

/**
 * Silky-smooth 60/120fps cold-launch intro inspired by the Lottie orbital
 * loader (spinning layered bezier sweep ribbons around a gently breathing
 * core emblem), branded with the Isai ML note mark + wordmark.
 *
 * All motion runs in parallel on GPU `graphicsLayer` transforms with cached
 * brushes/strokes (`drawWithCache`) — zero per-frame allocations, zero lag.
 */
@Composable
fun IsaiMLSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val orbScale = remember { Animatable(0.55f) }
    val logoAlpha = remember { Animatable(0f) }
    val wordProgress = remember { Animatable(0f) }
    val exitProgress = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        coroutineScope {
            // 1. Orbital ribbon sweep matching the Lottie bezier phase (0 -> 1 over ~1.05s)
            launch {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
                )
            }
            // 2. Central sphere breathing pop-in (smooth spring, no stutter)
            launch {
                logoAlpha.animateTo(1f, tween(durationMillis = 220, easing = FastOutSlowInEasing))
            }
            launch {
                orbScale.animateTo(
                    targetValue = 1.0f,
                    animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow),
                )
            }
            // 3. Wordmark glides in smoothly while ribbons finish converging
            launch {
                delay(240)
                wordProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                )
            }
        }
        // Brief brand rest, then silky GPU fade + subtle zoom-out into Home
        delay(220)
        exitProgress.animateTo(1f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(durationMillis = 240, easing = FastOutSlowInEasing)),
    ) {
        // Static backdrop drawn once (never recomputed during animation frames).
        val bgBrush = remember {
            Brush.radialGradient(
                colors = listOf(
                    Color(0xFF3A091B),
                    Color(0xFF100409),
                    Color(0xFF030104),
                ),
                radius = 1250f,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val e = exitProgress.value
                    alpha = 1f - e
                    val s = 1f + e * 0.06f
                    scaleX = s
                    scaleY = s
                }
                .background(bgBrush),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier.size(176.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    // Orbital Lottie-style 4-ribbon loader (cached brushes + GPU rotation)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = progress.value
                                // Matches the Lottie 0 -> 810 deg decelerating spin, scaled cleanly
                                rotationZ = p * 540f
                                val breathe = 1f - 0.12f * sin(p * PI.toFloat() * 2f).coerceAtLeast(0f)
                                scaleX = 0.78f + p * 0.22f * breathe
                                scaleY = 0.78f + p * 0.22f * breathe
                                alpha = (1f - (p - 0.78f).coerceAtLeast(0f) / 0.22f).coerceIn(0f, 1f)
                            }
                            .drawWithCache {
                                val strokePx = 7.5.dp.toPx()
                                val thinStrokePx = 5.dp.toPx()
                                val pad = strokePx * 1.4f
                                val arcSize = androidx.compose.ui.geometry.Size(
                                    size.width - pad * 2f,
                                    size.height - pad * 2f,
                                )
                                val innerPad = strokePx * 2.9f
                                val innerSize = androidx.compose.ui.geometry.Size(
                                    size.width - innerPad * 2f,
                                    size.height - innerPad * 2f,
                                )
                                val topLeft = Offset(pad, pad)
                                val innerTopLeft = Offset(innerPad, innerPad)
                                val outerStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                                val innerStroke = Stroke(width = thinStrokePx, cap = StrokeCap.Round)
                                val haloBrush = Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFFF2D62).copy(alpha = 0.36f),
                                        Color(0xFFFF7598).copy(alpha = 0.10f),
                                        Color.Transparent,
                                    ),
                                )
                                onDrawBehind {
                                    val p = progress.value
                                    val sweep = 48f + sin(p * PI.toFloat()) * 115f
                                    drawCircle(brush = haloBrush)
                                    // Deep velvet trail ribbon
                                    drawArc(
                                        color = Color(0xFF7B0E32),
                                        startAngle = 210f,
                                        sweepAngle = sweep * 0.95f,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = outerStroke,
                                    )
                                    // Signature vivid pink/red primary ribbon
                                    drawArc(
                                        color = Color(0xFFFF2D62),
                                        startAngle = 15f,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = outerStroke,
                                    )
                                    // Luminous blush highlight ribbon
                                    drawArc(
                                        color = Color(0xFFFF85A8),
                                        startAngle = 118f,
                                        sweepAngle = sweep * 0.72f,
                                        useCenter = false,
                                        topLeft = innerTopLeft,
                                        size = innerSize,
                                        style = innerStroke,
                                    )
                                    // Crisp white gleam accent ribbon (from Lottie Layer 4/9)
                                    drawArc(
                                        color = Color.White.copy(alpha = 0.92f),
                                        startAngle = 300f,
                                        sweepAngle = sweep * 0.42f,
                                        useCenter = false,
                                        topLeft = innerTopLeft,
                                        size = innerSize,
                                        style = innerStroke,
                                    )
                                }
                            },
                    )

                    // Center pulsing glass sphere housing the Isai ML note mark
                    val sphereBrush = remember {
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF56102A),
                                Color(0xFF210612),
                                Color(0xFF100309),
                            ),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(106.dp)
                            .graphicsLayer {
                                val breathe = 1f - 0.06f * sin(progress.value * PI.toFloat() * 2f)
                                val s = orbScale.value * breathe
                                scaleX = s
                                scaleY = s
                                alpha = logoAlpha.value
                            }
                            .background(
                                brush = sphereBrush,
                                shape = androidx.compose.foundation.shape.CircleShape,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.isaiml_note_mark),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(72.dp),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                Image(
                    painter = painterResource(R.drawable.isaiml_wordmark),
                    contentDescription = "Isai ML",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .width(196.dp)
                        .graphicsLayer {
                            val w = wordProgress.value
                            alpha = w
                            translationY = (1f - w) * 20f
                            val s = 0.94f + w * 0.06f
                            scaleX = s
                            scaleY = s
                        },
                )
            }
        }
    }
}
