package com.music.bitchord.car

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.R
import com.music.bitchord.ui.components.IsaiMLSiriOrbIcon
import com.music.bitchord.ui.theme.SFProDisplay
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Authentic Apple iOS 26 / IsaiML.apk Draggable Liquid Glass Floating Bottom Bar
 * (adapted directly from FloatingBottomBar.kt + GlassSelectionPill.kt physics!).
 *
 * - Dragging horizontally glides the lifted, stretching & squashing specular glass
 *   selection bubble smoothly across Home | Devotional | Videos | Saved | Search | Settings!
 * - Standalone circular frosted glass Google Maps button sits beside it (exact iOS 26 style!).
 * - Zero expensive RenderEffect crash below API 31 -> silky 60fps on myTVS AP-92!
 */
@Composable
fun CarFloatingLiquidNavBar(
    activeTab: CarTab,
    downloadsCount: Int,
    dominantColor: Color,
    mapsOverlayReady: Boolean,
    onSelectTab: (CarTab) -> Unit,
    onOpenMaps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = CarTab.entries
    val selectedIndex = tabs.indexOf(activeTab).coerceAtLeast(0)
    val currentSelectedIndex by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelectTab)

    val pillShape = remember { RoundedCornerShape(percent = 50) }
    val density = LocalDensity.current
    val gapPx = with(density) { 4.dp.toPx() }
    var rowSize by remember { mutableStateOf(IntSize.Zero) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val n = tabs.size
    val tabWidthPx = if (rowSize.width > 0 && n > 0) (rowSize.width - gapPx * (n - 1)) / n else 0f
    val tabStepPx = if (rowSize.width > 0 && n > 0) (rowSize.width + gapPx) / n else 0f
    val currentTabStepPx by rememberUpdatedState(tabStepPx)

    val pillTargetPx = if (tabStepPx > 0f) selectedIndex * tabStepPx + dragOffset else 0f
    val animatedPillOffset by animateFloatAsState(
        targetValue = pillTargetPx,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 320f),
        label = "carGlassPillX",
    )
    val lag = if (tabStepPx > 0f) (abs(pillTargetPx - animatedPillOffset) / tabStepPx).coerceIn(0f, 1f) else 0f
    val liftScale by animateFloatAsState(
        targetValue = if (isDragging || lag > 0.08f) 1.09f else 1.0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 380f),
        label = "carGlassPillLift",
    )

    LaunchedEffect(selectedIndex) { dragOffset = 0f }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // ---- Main Draggable Liquid Glass Tab Pill ----
        Box(
            modifier = Modifier
                .weight(1f)
                .shadow(14.dp, pillShape, ambientColor = Color.Black.copy(alpha = 0.5f), spotColor = dominantColor.copy(alpha = 0.35f))
                .clip(pillShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.16f),
                            dominantColor.copy(alpha = 0.24f),
                            Color(0xFF0E0B10).copy(alpha = 0.68f),
                        ),
                    ),
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.44f),
                            Color.White.copy(alpha = 0.12f),
                            Color.White.copy(alpha = 0.26f),
                        ),
                    ),
                    shape = pillShape,
                )
                .padding(horizontal = 5.dp, vertical = 4.dp),
        ) {
            // Travelling lifted Liquid-Glass Selection Lens!
            if (tabWidthPx > 0f) {
                Box(
                    modifier = Modifier
                        .width(with(density) { tabWidthPx.toDp() })
                        .height(with(density) { rowSize.height.toDp() })
                        .graphicsLayer {
                            translationX = animatedPillOffset
                            scaleX = (1f + lag * 0.16f) * liftScale
                            scaleY = (1f - lag * 0.08f) * liftScale
                        }
                        .clip(pillShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (isDragging) 0.30f else 0.22f),
                                    Color.White.copy(alpha = 0.10f),
                                ),
                            ),
                        )
                        .border(
                            width = if (isDragging) 1.2.dp else 0.85.dp,
                            brush = Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.65f), Color.White.copy(alpha = 0.18f)),
                            ),
                            shape = pillShape,
                        ),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { rowSize = it }
                    .pointerInput(Unit) {
                        var totalDrag = 0f
                        var startIdx = currentSelectedIndex
                        detectHorizontalDragGestures(
                            onDragStart = {
                                totalDrag = 0f
                                startIdx = currentSelectedIndex
                                isDragging = true
                            },
                            onDragCancel = {
                                dragOffset = 0f
                                isDragging = false
                            },
                            onDragEnd = {
                                val step = currentTabStepPx
                                if (step > 0f) {
                                    val target = (startIdx + totalDrag / step)
                                        .coerceIn(0f, (tabs.lastIndex).toFloat())
                                        .roundToInt()
                                    if (target != currentSelectedIndex) currentOnSelect(tabs[target])
                                }
                                dragOffset = 0f
                                isDragging = false
                            },
                            onHorizontalDrag = { _, delta ->
                                val step = currentTabStepPx
                                if (step <= 0f) return@detectHorizontalDragGestures
                                totalDrag += delta
                                val absIdx = (startIdx + totalDrag / step)
                                    .coerceIn(0f, (tabs.lastIndex).toFloat())
                                dragOffset = absIdx * step - currentSelectedIndex * step
                            },
                        )
                    },
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { tab ->
                    val selected = tab == activeTab
                    val tint by animateColorAsState(
                        targetValue = when {
                            selected && tab == CarTab.DEVOTIONAL -> Color(0xFFF5C96B)
                            selected -> Color(0xFFFF375F)
                            else -> Color.White.copy(alpha = 0.72f)
                        },
                        animationSpec = tween(180),
                        label = "carTabTint",
                    )
                    val popScale by animateFloatAsState(
                        targetValue = if (selected) 1.07f else 1f,
                        animationSpec = spring(dampingRatio = 0.7f, stiffness = 360f),
                        label = "carTabScale",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(pillShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onSelectTab(tab) }
                            .padding(vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (tab == CarTab.DEVOTIONAL) {
                            Image(
                                painter = painterResource(R.drawable.ic_devotional_temple),
                                contentDescription = "Devotional",
                                modifier = Modifier.size(21.dp).graphicsLayer { scaleX = popScale; scaleY = popScale },
                            )
                        } else {
                            val icon = when (tab) {
                                CarTab.HOME -> Icons.Rounded.Home
                                CarTab.VIDEOS -> Icons.Rounded.OndemandVideo
                                CarTab.DOWNLOADS -> Icons.Rounded.DownloadDone
                                CarTab.SEARCH -> Icons.Rounded.Search
                                CarTab.SETTINGS -> Icons.Rounded.Settings
                                CarTab.DEVOTIONAL -> Icons.Rounded.Home
                            }
                            Icon(
                                icon,
                                tab.label,
                                tint = tint,
                                modifier = Modifier.size(21.dp).graphicsLayer { scaleX = popScale; scaleY = popScale },
                            )
                        }
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = if (tab == CarTab.DOWNLOADS && downloadsCount > 0) "Saved ($downloadsCount)" else tab.label,
                            fontFamily = SFProDisplay,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.W800 else FontWeight.W600,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        // ---- Standalone Circular Liquid Glass Google Maps Button (iOS 26 style!) ----
        Box(
            modifier = Modifier
                .size(54.dp)
                .shadow(14.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.5f))
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.22f),
                            Color(0xFF141118).copy(alpha = 0.72f),
                        ),
                    ),
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.48f), Color.White.copy(alpha = 0.14f)),
                    ),
                    shape = CircleShape,
                )
                .clickable(onClick = onOpenMaps),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(R.drawable.ic_google_maps_pin),
                contentDescription = "Google Maps",
                modifier = Modifier.size(28.dp),
            )
            if (mapsOverlayReady) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF34C759))
                        .border(1.dp, Color.White, CircleShape),
                )
            }
        }
    }
}

/**
 * Unmistakable top-center Siri Voice Listening / Result Banner so Dad ALWAYS
 * sees live whether the Mic is listening, what it heard, or if he should tap again!
 */
@Composable
fun CarVoiceStatusBanner(
    visible: Boolean,
    listening: Boolean,
    text: String,
    onTapDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible && text.isNotBlank(),
        enter = fadeIn(tween(180)) + slideInVertically { -it },
        exit = fadeOut(tween(220)) + slideOutVertically { -it },
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier
                .shadow(16.dp, CircleShape)
                .clip(CircleShape)
                .background(Color(0xE8130D14))
                .border(
                    1.dp,
                    Brush.horizontalGradient(
                        listOf(Color(0xFF00E5FF).copy(alpha = 0.65f), Color(0xFFFF375F).copy(alpha = 0.72f)),
                    ),
                    CircleShape,
                )
                .clickable(onClick = onTapDismiss)
                .padding(start = 10.dp, end = 18.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IsaiMLSiriOrbIcon(active = listening, size = 34.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                text = text,
                fontFamily = SFProDisplay,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.W800,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
