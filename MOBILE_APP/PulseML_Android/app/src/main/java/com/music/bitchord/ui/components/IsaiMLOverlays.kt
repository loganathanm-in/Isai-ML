package com.music.bitchord.ui.components

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import coil3.compose.AsyncImage
import com.music.bitchord.data.IsaiMLTaste
import com.music.bitchord.data.RemoteAnnouncementState
import com.music.bitchord.data.RemoteFestivalState
import com.music.bitchord.data.RemoteFlagsState
import com.music.bitchord.data.RemoteUpdateNotice
import kotlin.math.sin

/**
 * Lightweight 60fps Festival Doodle Atmosphere controlled live from Isai ML Admin:
 * Supports Christmas Snow, New Year Gold, Pongal Harvest Warm Sunburst, Diwali & Valentine!
 */
@Composable
fun IsaiMLFestivalOverlay(festival: RemoteFestivalState) {
    if (!festival.active || !festival.particlesEnabled || festival.themeKey == "none") return
    val inf = rememberInfiniteTransition(label = "fest")
    val p by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(11_000, easing = LinearEasing)),
        label = "p",
    )
    val particleColor = when (festival.themeKey) {
        "pongal" -> Color(0xFFFFC14D)
        "newYear" -> Color(0xFFF5C96B)
        "diwali" -> Color(0xFFFF9F43)
        "valentine" -> Color(0xFFF9A8D4)
        else -> Color(0xFFE0F2FE)
    }
    Canvas(Modifier.fillMaxSize()) {
        val count = 24
        for (i in 0 until count) {
            val fx = ((i * 73 % 100) / 100f)
            val fy = (((i * 37 % 100) / 100f) + p * (0.4f + (i % 4) * 0.15f)) % 1f
            val x = (fx * size.width) + sin(p * 6.28f + i) * 18f
            val y = fy * size.height
            val r = 2.5f + (i % 4) * 1.4f
            drawCircle(
                color = particleColor.copy(alpha = 0.20f + (i % 3) * 0.08f),
                radius = r,
                center = Offset(x, y),
            )
        }
    }
}

/** Remote Admin Banner + Announcement pill sitting cleanly at the top when active. */
@Composable
fun IsaiMLRemoteTopBanner(
    festival: RemoteFestivalState,
    announcement: RemoteAnnouncementState,
) {
    val context = LocalContext.current
    var dismissed by remember(announcement.message) { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 4.dp)) {
        if (festival.active && festival.festivalName.isNotBlank()) {
            val grad = when (festival.themeKey) {
                "pongal" -> listOf(Color(0xFF78350F), Color(0xFFCA8A04))
                "newYear" -> listOf(Color(0xFF1E1B4B), Color(0xFF92400E))
                "diwali" -> listOf(Color(0xFF451A03), Color(0xFF9A3412))
                "valentine" -> listOf(Color(0xFF4C0519), Color(0xFF9D174D))
                else -> listOf(Color(0xFF0C4A6E), Color(0xFF1E3A8A))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.horizontalGradient(grad.map { it.copy(alpha = 0.86f) }))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (festival.logoUrl.isNotBlank()) {
                    AsyncImage(
                        model = festival.logoUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(34.dp).clip(CircleShape),
                    )
                    Spacer(Modifier.width(10.dp))
                } else {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = Color(0xFFFDE68A), modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(festival.festivalName, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp)
                    if (festival.bannerText.isNotBlank()) {
                        Text(festival.bannerText, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }
        AnimatedVisibility(visible = announcement.enabled && announcement.message.isNotBlank() && !dismissed) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xE60B1224))
                    .border(1.dp, Color(0xFF22D3EE).copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .clickable {
                        if (announcement.ctaUrl.startsWith("https://")) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, announcement.ctaUrl.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    }
                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(announcement.message, color = Color(0xFFF8FAFC), fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                IconButton(onClick = { dismissed = true }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, null, tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

/** Remote Admin Update Prompt ("Install Now / Later") shown every open when newer build is live. */
@Composable
fun IsaiMLAdminUpdateDialog(
    update: RemoteUpdateNotice,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.65f))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF0E1528))
                .border(1.2.dp, Color(0xFF22D3EE).copy(alpha = 0.4f), RoundedCornerShape(26.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(58.dp).clip(CircleShape).background(Color(0xFF22D3EE).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.SystemUpdate, null, tint = Color(0xFF22D3EE), modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text("Isai ML Update Available", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(4.dp))
            Text("Version ${update.latestVersion} (Build #${update.latestVersionCode})", color = Color(0xFF22D3EE), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Text(
                update.releaseNotes.ifBlank { "Performance improvements & new features are ready." },
                color = Color(0xFFCBD5E1),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(20.dp))
            Button(
                onClick = {
                    val uri = update.downloadUrl.trim().toUri()
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    if (!update.forceUpdate) onDismiss()
                },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22D3EE), contentColor = Color(0xFF040A14)),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text("Install Now", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }
            if (!update.forceUpdate) {
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onDismiss) {
                    Text("Later", color = Color(0xFF94A3B8), fontSize = 13.5.sp)
                }
            }
        }
    }
}

/** Remote Maintenance Screen controlled live from Isai ML Admin. */
@Composable
fun IsaiMLMaintenanceOverlay(flags: RemoteFlagsState) {
    if (!flags.maintenanceMode) return
    Box(
        Modifier.fillMaxSize().background(Color(0xF5050812)).padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Isai ML Upgrading", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(10.dp))
            Text(
                flags.maintenanceMessage.ifBlank { "We'll be right back with fresh updates!" },
                color = Color(0xFFCBD5E1),
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Distinctive Isai ML Bar-Graph Listening Pulse Card inside Library! */
@Composable
fun IsaiMLListeningPulseCard(onOpenReplay: () -> Unit) {
    val context = LocalContext.current
    val totalPlays = remember { IsaiMLTaste.totalPlays(context) }
    val topArtists = remember { IsaiMLTaste.topArtists(context, 4) }
    if (totalPlays == 0 && topArtists.isEmpty()) return

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF0B162C), Color(0xFF0F172A)),
                ),
            )
            .border(1.dp, Color(0xFF22D3EE).copy(alpha = 0.30f), RoundedCornerShape(22.dp))
            .clickable(onClick = onOpenReplay)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Isai ML Listening Pulse", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text("$totalPlays plays", color = Color(0xFF22D3EE), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        val maxC = (topArtists.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
        val colors = listOf(Color(0xFF22D3EE), Color(0xFF3B82F6), Color(0xFF8B5CF6), Color(0xFFF5C96B))
        topArtists.forEachIndexed { idx, (artist, count) ->
            Column {
                Row(Modifier.fillMaxWidth()) {
                    Text(artist, color = Color(0xFFE2E8F0), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("$count×", color = colors[idx % colors.size], fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(3.dp))
                LinearProgressIndicator(
                    progress = { (count.toFloat() / maxC.toFloat()).coerceIn(0.08f, 1f) },
                    color = colors[idx % colors.size],
                    trackColor = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                )
            }
        }
    }
}
