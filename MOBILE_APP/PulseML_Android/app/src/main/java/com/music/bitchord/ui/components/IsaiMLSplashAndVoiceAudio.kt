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
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import kotlinx.coroutines.delay
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Crisp synthesized crystalline voice-assistant activation chime ("ting-whoosh").
 * 100% original procedural audio — zero copyrighted Apple/OpenAI files!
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
                    // Warm ascending harmonic interval (E5 -> B5)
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
 * Animated Siri / Alexa-inspired glowing breathing orb icon for the center
 * bottom-navigation Voice button.
 */
@Composable
fun IsaiMLSiriOrbIcon(
    active: Boolean,
    size: Dp = 28.dp,
    modifier: Modifier = Modifier,
) {
    val inf = rememberInfiniteTransition(label = "voiceOrb")
    val spin by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (active) 2200 else 5600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbSpin",
    )
    val pulse by inf.animateFloat(
        initialValue = if (active) 0.94f else 0.96f,
        targetValue = if (active) 1.10f else 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (active) 850 else 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orbPulse",
    )
    Canvas(modifier = modifier.size(size).scale(pulse)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val r = this.size.minDimension / 2f
        val rad = spin * (PI / 180.0).toFloat()
        val gx = cx + kotlin.math.cos(rad) * r * 0.45f
        val gy = cy + kotlin.math.sin(rad) * r * 0.45f

        // Soft outer sky-blue aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFF38BDF8).copy(alpha = if (active) 0.65f else 0.40f),
                    Color(0xFF0A84FF).copy(alpha = if (active) 0.28f else 0.14f),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = r * 1.18f,
            ),
            radius = r * 1.18f,
        )
        // Translucent orb body
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFE0F2FE),
                    Color(0xFF38BDF8),
                    Color(0xFF0A84FF),
                    Color(0xFF6366F1),
                ),
                center = Offset(gx, gy),
                radius = r * 1.15f,
            ),
            radius = r * 0.80f,
        )
        // Crisp glowing Alexa-inspired sky-blue ring
        drawCircle(
            brush = Brush.sweepGradient(
                colors = listOf(
                    Color(0xFF7DD3FC),
                    Color(0xFF0A84FF),
                    Color(0xFFA78BFA),
                    Color(0xFF38BDF8),
                    Color(0xFF7DD3FC),
                ),
            ),
            radius = r * 0.80f,
            style = Stroke(width = (1.8.dp).toPx()),
        )
        // Center sound sparkle highlight
        drawCircle(
            color = Color.White.copy(alpha = 0.88f),
            radius = r * 0.20f,
            center = Offset(cx - r * 0.14f, cy - r * 0.16f),
        )
    }
}

/**
 * Bold, ultra-smooth cold-launch animated Isai ML brand intro (~1.15s).
 * Lands the clean transparent Isai ML wordmark with soft studio bloom — no Santa hat!
 */
@Composable
fun IsaiMLSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
) {
    val logoScale = remember { Animatable(0.76f) }
    val logoAlpha = remember { Animatable(0f) }
    val tagAlpha = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        logoAlpha.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        logoScale.animateTo(
            1f,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        )
        tagAlpha.animateTo(1f, tween(280))
        delay(520)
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
                            Color(0xFF0C1A36),
                            Color(0xFF050811),
                            Color(0xFF020409),
                        ),
                        radius = 1200f,
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(210.dp).alpha(logoAlpha.value * 0.5f)) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFF0A84FF).copy(alpha = 0.45f),
                                    Color(0xFF38BDF8).copy(alpha = 0.14f),
                                    Color.Transparent,
                                ),
                            ),
                        )
                    }
                    Image(
                        painter = painterResource(R.drawable.isaiml_wordmark),
                        contentDescription = "Isai ML",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .width(216.dp)
                            .scale(logoScale.value)
                            .alpha(logoAlpha.value),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Spatial Sound · Pure Flow",
                    color = Color(0xFFCBD5E1),
                    fontSize = 13.sp,
                    letterSpacing = 2.0.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.alpha(tagAlpha.value),
                )
            }
        }
    }
}
