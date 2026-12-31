package com.music.bitchord.car

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.ui.theme.SFProDisplay
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Animated cold-launch splash screen: "LM Royal Home" with glowing crimson-rose
 * Liquid-Glass radial bloom and white+pink Isai ML note mark (zero login gate!).
 */
@Composable
fun CarSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit,
) {
    val noteScale = remember { Animatable(0.58f) }
    val noteAlpha = remember { Animatable(0f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleOffset = remember { Animatable(1f) }
    val bloomScale = remember { Animatable(0.6f) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        launch {
            bloomScale.animateTo(1.18f, tween(1_100, easing = FastOutSlowInEasing))
        }
        launch {
            noteAlpha.animateTo(1f, tween(360))
        }
        noteScale.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow))
        launch {
            titleAlpha.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
        }
        launch {
            titleOffset.animateTo(0f, tween(480, easing = FastOutSlowInEasing))
        }
        delay(1_150L)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(420, easing = FastOutSlowInEasing)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF060305)),
            contentAlignment = Alignment.Center,
        ) {
            // Subtle warm crimson-rose radial bloom (no floating dot clutter)
            Box(
                modifier = Modifier
                    .size(560.dp)
                    .scale(bloomScale.value)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFF375F).copy(alpha = 0.34f),
                                Color(0xFFE11D48).copy(alpha = 0.14f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.isaiml_note_mark),
                    contentDescription = "LM Royal Home",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(104.dp)
                        .scale(noteScale.value)
                        .alpha(noteAlpha.value),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "LM Royal Home",
                    fontFamily = SFProDisplay,
                    color = Color.White,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.W800,
                    letterSpacing = (-0.8).sp,
                    modifier = Modifier.alpha(titleAlpha.value),
                )
                Spacer(Modifier.height(6.dp))
                Image(
                    painter = painterResource(R.drawable.isaiml_wordmark),
                    contentDescription = "Isai ML",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .width(126.dp)
                        .height(30.dp)
                        .alpha(titleAlpha.value * 0.90f),
                )
            }
        }
    }
}
