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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.layout.ContentScale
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
 * Bold, Wide, Genuine Liquid Glass LEFT Navigation Rail for myTVS AP-92 Driving!
 *
 * Adapted directly from IsaiML.apk's FloatingTabBar + GlassSelectionPill physics
 * rotated into an ergonomic LEFT rail so Dad can hit every item effortlessly:
 *  - Authentic layered translucent frosted glass tinted live by the song's ArtworkMesh color
 *    with iOS 26 directional specular top/left rim highlights + soft depth shadow.
 *  - Travelling vertical Liquid-Glass Selection Bubble with spring motion, lift scale,
 *    and stretch-squash physics on BOTH tap AND vertical finger drag!
 *  - BIG bold driver-safe touch targets (min 50dp tall each!).
 *  - Standalone circular Liquid Glass Google Maps button pinned cleanly at the bottom.
 */
@Composable
fun CarLiquidGlassLeftRail(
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

    val railShape = remember { RoundedCornerShape(30.dp) }
    val pillShape = remember { RoundedCornerShape(18.dp) }
    val density = LocalDensity.current
    val gapPx = with(density) { 4.dp.toPx() }
    var colSize by remember { mutableStateOf(IntSize.Zero) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val n = tabs.size
    val tabHeightPx = if (colSize.height > 0 && n > 0) (colSize.height - gapPx * (n - 1)) / n else 0f
    val tabStepPx = if (colSize.height > 0 && n > 0) (colSize.height + gapPx) / n else 0f
    val currentTabStepPx by rememberUpdatedState(tabStepPx)

    val pillTargetPx = if (tabStepPx > 0f) selectedIndex * tabStepPx + dragOffset else 0f
    val animatedPillY by animateFloatAsState(
        targetValue = pillTargetPx,
        animationSpec = spring(dampingRatio = 0.70f, stiffness = 320f),
        label = "leftGlassPillY",
    )
    val lag = if (tabStepPx > 0f) (abs(pillTargetPx - animatedPillY) / tabStepPx).coerceIn(0f, 1f) else 0f
    val liftScale by animateFloatAsState(
        targetValue = if (isDragging || lag > 0.08f) 1.07f else 1.0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 380f),
        label = "leftGlassPillLift",
    )

    LaunchedEffect(selectedIndex) { dragOffset = 0f }

    Column(
        modifier = modifier.fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // ---- Main Vertical Liquid Glass Navigation Capsule ----
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .shadow(16.dp, railShape, ambientColor = Color.Black.copy(alpha = 0.55f), spotColor = dominantColor.copy(alpha = 0.40f))
                .clip(railShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.20f),
                            dominantColor.copy(alpha = 0.20f),
                            Color(0xFF0E0B10).copy(alpha = 0.52f),
                        ),
                    ),
                )
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.48f),
                            Color.White.copy(alpha = 0.14f),
                            Color.White.copy(alpha = 0.30f),
                        ),
                    ),
                    shape = railShape,
                )
                .padding(horizontal = 7.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Bold Brand Mark Header
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.isaiml_white_note),
                    contentDescription = "ML CAR",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(28.dp),
                )
                Text(
                    text = "ML CAR",
                    fontFamily = SFProDisplay,
                    color = Color.White,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.W800,
                    letterSpacing = 1.1.sp,
                )
            }

            // Vertical Sliding Liquid-Glass Selection Pill + Big Bold Nav Buttons
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (tabHeightPx > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(with(density) { tabHeightPx.toDp() })
                            .graphicsLayer {
                                translationY = animatedPillY
                                scaleY = (1f + lag * 0.15f) * liftScale
                                scaleX = (1f - lag * 0.06f) * liftScale
                            }
                            .clip(pillShape)
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = if (isDragging) 0.34f else 0.24f),
                                        Color.White.copy(alpha = 0.10f),
                                    ),
                                ),
                            )
                            .border(
                                width = if (isDragging) 1.3.dp else 0.9.dp,
                                brush = Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.72f), Color.White.copy(alpha = 0.20f)),
                                ),
                                shape = pillShape,
                            ),
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth()
                        .onSizeChanged { colSize = it }
                        .pointerInput(Unit) {
                            var totalDrag = 0f
                            var startIdx = currentSelectedIndex
                            detectVerticalDragGestures(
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
                                            .coerceIn(0f, tabs.lastIndex.toFloat())
                                            .roundToInt()
                                        if (target != currentSelectedIndex) currentOnSelect(tabs[target])
                                    }
                                    dragOffset = 0f
                                    isDragging = false
                                },
                                onVerticalDrag = { _, delta ->
                                    val step = currentTabStepPx
                                    if (step <= 0f) return@detectVerticalDragGestures
                                    totalDrag += delta
                                    val absIdx = (startIdx + totalDrag / step)
                                        .coerceIn(0f, tabs.lastIndex.toFloat())
                                    dragOffset = absIdx * step - currentSelectedIndex * step
                                },
                            )
                        },
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    tabs.forEach { tab ->
                        val selected = tab == activeTab
                        val iconTint by animateColorAsState(
                            targetValue = when {
                                selected && tab == CarTab.DEVOTIONAL -> Color(0xFFF5C96B)
                                selected -> Color(0xFFFF375F)
                                else -> Color.White.copy(alpha = 0.80f)
                            },
                            animationSpec = tween(180),
                            label = "railTint",
                        )
                        val popScale by animateFloatAsState(
                            targetValue = if (selected) 1.09f else 1f,
                            animationSpec = spring(dampingRatio = 0.7f, stiffness = 360f),
                            label = "railScale",
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(pillShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { onSelectTab(tab) },
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (tab == CarTab.DEVOTIONAL) {
                                Image(
                                    painter = painterResource(R.drawable.ic_devotional_temple),
                                    contentDescription = "Devotional",
                                    modifier = Modifier
                                        .size(26.dp)
                                        .graphicsLayer { scaleX = popScale; scaleY = popScale },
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
                                    imageVector = icon,
                                    contentDescription = tab.label,
                                    tint = iconTint,
                                    modifier = Modifier
                                        .size(25.dp)
                                        .graphicsLayer { scaleX = popScale; scaleY = popScale },
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (tab == CarTab.DOWNLOADS && downloadsCount > 0) "Saved ($downloadsCount)" else tab.label,
                                fontFamily = SFProDisplay,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.W800 else FontWeight.W600,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // ---- Standalone Bold Liquid Glass Google Maps Button (easy 1-tap while driving!) ----
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .shadow(14.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(alpha = 0.5f))
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.24f),
                            Color(0xFF141118).copy(alpha = 0.60f),
                        ),
                    ),
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.52f), Color.White.copy(alpha = 0.16f)),
                    ),
                    shape = RoundedCornerShape(24.dp),
                )
                .clickable(onClick = onOpenMaps),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_google_maps_pin),
                    contentDescription = "Google Maps",
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Maps",
                    fontFamily = SFProDisplay,
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.W800,
                )
            }
            if (mapsOverlayReady) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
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
