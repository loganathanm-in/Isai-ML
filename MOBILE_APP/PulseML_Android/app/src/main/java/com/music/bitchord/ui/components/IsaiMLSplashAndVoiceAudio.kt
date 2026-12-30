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
 * Always-alive breathing Liquid-Glass Voice Orb for the center bottom-dock tab.
 * Styled to harmonize with Isai ML's obsidian glass + rose/pearl identity (no harsh rainbow).
 */
@Composable
fun IsaiMLSiriOrbIcon(
    active: Boolean,
    size: Dp = 30.dp,
    modifier: Modifier = Modifier,
) {
    val inf = rememberInfiniteTransition(label = "voiceOrb")
    val spin by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (active) 2000 else 4400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbSpin",
    )
    val pulse by inf.animateFloat(
        initialValue = if (active) 0.92f else 0.94f,
        targetValue = if (active) 1.12f else 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (active) 780 else 1550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orbPulse",
    )
    val wave by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbWave",
    )
    Canvas(modifier = modifier.size(size).scale(pulse)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension / 2f
        val rad = spin * (PI / 180.0).toFloat()
        val gx = cx + cos(rad) * r * 0.42f
        val gy = cy + sin(rad) * r * 0.42f

        // Gentle expanding pearl/rose ripple ring so it stays alive even on Home!
        val rippleR = r * (0.78f + wave * 0.44f)
        drawCircle(
            color = Color(0xFFFF375F).copy(alpha = (1f - wave) * (if (active) 0.55f else 0.30f)),
            radius = rippleR,
            style = Stroke(width = (1.1.dp).toPx()),
        )
        // Soft ambient glow halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFF375F).copy(alpha = if (active) 0.58f else 0.36f),
                    Color(0xFFFFFFFF).copy(alpha = 0.08f),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = r * 1.18f,
            ),
            radius = r * 1.18f,
        )
        // Glossy frosted liquid-glass orb body matching Isai ML red/pink/white logo!
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFFFFF),
                    Color(0xFFFF8BA7),
                    Color(0xFFFF2D55),
                    Color(0xFF9F1239),
                ),
                center = Offset(gx, gy),
                radius = r * 1.12f,
            ),
            radius = r * 0.78f,
        )
        // Crisp rotating glass rim highlight
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.90f),
                    Color(0xFFFF375F).copy(alpha = 0.85f),
                    Color(0xFFFFB4C6).copy(alpha = 0.72f),
                    Color.White.copy(alpha = 0.45f),
                    Color.White.copy(alpha = 0.90f),
                ),
            ),
            radius = r * 0.78f,
            style = Stroke(width = (1.6.dp).toPx()),
        )
        // Tiny internal floating wave specular dot
        drawCircle(
            color = Color.White.copy(alpha = 0.92f),
            radius = r * 0.17f,
            center = Offset(cx - r * 0.16f + cos(rad) * r * 0.08f, cy - r * 0.16f),
        )
    }
}

/**
 * Bold animated cold-launch intro showcasing the new red/pink 3D music note mark
 * rising cleanly first, followed by the transparent white+pink "Isai ML" wordmark.
 */
@Composable
fun IsaiMLSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
) {
    val noteScale = remember { Animatable(0.55f) }
    val noteAlpha = remember { Animatable(0f) }
    val wordAlpha = remember { Animatable(0f) }
    val wordOffset = remember { Animatable(18f) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        noteAlpha.animateTo(1f, tween(300, easing = FastOutSlowInEasing))
        noteScale.animateTo(
            1f,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        )
        wordAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        wordOffset.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
        delay(560)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(380, easing = FastOutSlowInEasing)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF3A0A1B),
                            Color(0xFF0A0509),
                            Color(0xFF020204),
                        ),
                        radius = 1250f,
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(170.dp).alpha(noteAlpha.value * 0.52f)) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFF2D55).copy(alpha = 0.55f),
                                    Color(0xFFFF6B8A).copy(alpha = 0.16f),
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
                            .size(98.dp)
                            .scale(noteScale.value)
                            .alpha(noteAlpha.value),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Image(
                    painter = painterResource(R.drawable.isaiml_wordmark),
                    contentDescription = "Isai ML",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .width(196.dp)
                        .alpha(wordAlpha.value)
                        .scale(0.96f + wordAlpha.value * 0.04f),
                )
            }
        }
    }
}
