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
import kotlinx.coroutines.delay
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
 * Cinematic cold-launch splash intro matching the red/pink 3D note + wordmark:
 * expanding sonic pulse rings, soft bouncing note arrival, gliding wordmark reveal,
 * and smooth scale-out transition into Home.
 */
@Composable
fun IsaiMLSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
) {
    val noteScale = remember { Animatable(0.42f) }
    val noteAlpha = remember { Animatable(0f) }
    val noteOffsetY = remember { Animatable(28f) }
    val ringProgress = remember { Animatable(0f) }
    val wordAlpha = remember { Animatable(0f) }
    val wordOffsetY = remember { Animatable(22f) }
    val exitScale = remember { Animatable(1f) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        noteAlpha.animateTo(1f, tween(280, easing = FastOutSlowInEasing))
        noteOffsetY.animateTo(0f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow))
        noteScale.animateTo(1f, spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessLow))
        ringProgress.animateTo(1f, tween(680, easing = FastOutSlowInEasing))
        wordAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        wordOffsetY.animateTo(0f, tween(360, easing = FastOutSlowInEasing))
        delay(540)
        exitScale.animateTo(1.06f, tween(320, easing = FastOutSlowInEasing))
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(380, easing = FastOutSlowInEasing)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = exitScale.value
                    scaleY = exitScale.value
                }
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF470C22),
                            Color(0xFF14050C),
                            Color(0xFF030205),
                        ),
                        radius = 1280f,
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(210.dp)) {
                        val p = ringProgress.value
                        // Two expanding harmonic ripple rings behind the note
                        for (i in 0..1) {
                            val rp = ((p - i * 0.24f) / 0.76f).coerceIn(0f, 1f)
                            if (rp > 0f && rp < 1f) {
                                drawCircle(
                                    color = Color(0xFFFF4070).copy(alpha = (1f - rp) * 0.42f),
                                    radius = size.minDimension * (0.20f + rp * 0.34f),
                                    style = Stroke(width = (1.6.dp).toPx()),
                                )
                            }
                        }
                        // Warm luminous brand glow halo
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFF2D62).copy(alpha = noteAlpha.value * 0.50f),
                                    Color(0xFFFF7598).copy(alpha = noteAlpha.value * 0.16f),
                                    Color.Transparent,
                                ),
                            ),
                        )
                    }
                    Image(
                        painter = painterResource(R.drawable.isaiml_note_mark),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(104.dp)
                            .graphicsLayer {
                                scaleX = noteScale.value
                                scaleY = noteScale.value
                                alpha = noteAlpha.value
                                translationY = noteOffsetY.value
                            },
                    )
                }
                Spacer(Modifier.height(14.dp))
                Image(
                    painter = painterResource(R.drawable.isaiml_wordmark),
                    contentDescription = "Isai ML",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .width(204.dp)
                        .graphicsLayer {
                            alpha = wordAlpha.value
                            translationY = wordOffsetY.value
                            scaleX = 0.94f + wordAlpha.value * 0.06f
                            scaleY = 0.94f + wordAlpha.value * 0.06f
                        },
                )
            }
        }
    }
}
