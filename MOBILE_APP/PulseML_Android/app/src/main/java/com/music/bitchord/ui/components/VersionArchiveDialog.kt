package com.music.bitchord.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.music.bitchord.BuildConfig
import com.music.bitchord.data.AppUpdateChecker
import com.music.bitchord.data.Http
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

data class ArchivedVersionEntry(
    val version: String,
    val title: String,
    val date: String,
    val features: List<String>,
    val downloadUrl: String,
    val isCurrent: Boolean = false,
)

private val BUILT_IN_ARCHIVE_DEFAULTS = listOf(
    ArchivedVersionEntry(
        version = "1.12",
        title = "Isai ML v1.12 (Build 48)",
        date = "Dec 2026",
        features = listOf(
            "Liquid Glass navigation bar with animated Siri Voice Orb",
            "Voice Search, Listen & Find, and Sing a Song lyric matching",
            "iOS-style Settings icons, custom Find Your Mood & red/pink rebrand",
            "Admin-controlled REPLAY'26 & Version Archive installer",
        ),
        downloadUrl = "",
        isCurrent = true,
    ),
    ArchivedVersionEntry(
        version = "1.11",
        title = "Isai ML v1.11 (Build 45)",
        date = "Dec 2026",
        features = listOf(
            "Original BitChord-derived lossless streaming & Automix support",
            "Replay year stories & Listen Together party mode",
            "Classic monochrome Settings layout & Radio tab",
        ),
        downloadUrl = "https://github.com/loganathanm-in/Isai-ML/releases",
    ),
)

private suspend fun fetchArchivedVersions(adminPrevUrl: String): List<ArchivedVersionEntry> =
    withContext(Dispatchers.IO) {
        val list = mutableListOf<ArchivedVersionEntry>()
        val json = Json { ignoreUnknownKeys = true }

        // 1. Live GitHub Releases archive for loganathanm-in/Isai-ML
        runCatching {
            val req = Request.Builder()
                .url("https://api.github.com/repos/loganathanm-in/Isai-ML/releases?per_page=20")
                .header("Accept", "application/vnd.github+json")
                .build()
            Http.client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use
                val arr = json.parseToJsonElement(res.body.string()) as? JsonArray ?: return@use
                for (el in arr) {
                    val obj = el as? JsonObject ?: continue
                    val tag = obj["tag_name"]?.jsonPrimitive?.contentOrNull?.removePrefix("v")?.trim().orEmpty()
                    if (tag.isBlank()) continue
                    val name = obj["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: "Isai ML v$tag"
                    val published = obj["published_at"]?.jsonPrimitive?.contentOrNull?.take(10).orEmpty()
                    val body = obj["body"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val features = body.lines()
                        .map { it.trim().removePrefix("-").removePrefix("*").removePrefix("•").trim() }
                        .filter { it.isNotBlank() }
                        .take(8)
                        .ifEmpty { listOf("Published release of Isai ML v$tag.") }
                    val assets = obj["assets"]?.jsonArray.orEmpty().filterIsInstance<JsonObject>()
                    val apkAsset = assets.firstOrNull {
                        it["name"]?.jsonPrimitive?.contentOrNull?.endsWith(".apk", ignoreCase = true) == true &&
                            it["name"]?.jsonPrimitive?.contentOrNull?.contains("admin", ignoreCase = true) != true
                    }
                    val url = apkAsset?.get("browser_download_url")?.jsonPrimitive?.contentOrNull
                        ?: obj["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    list += ArchivedVersionEntry(
                        version = tag,
                        title = name,
                        date = published.ifBlank { "Release" },
                        features = features,
                        downloadUrl = url,
                        isCurrent = tag == BuildConfig.VERSION_NAME,
                    )
                }
            }
        }

        // 2. Include Admin-published archived APK URL if present and not duplicated
        val cleanAdminUrl = adminPrevUrl.trim()
        if (cleanAdminUrl.startsWith("https://") && list.none { it.downloadUrl == cleanAdminUrl }) {
            list.add(
                0,
                ArchivedVersionEntry(
                    version = "Archive",
                    title = "Admin Archived Release",
                    date = "Published by Admin",
                    features = listOf(
                        "Previous stable Isai ML APK published via Isai ML Admin",
                        "Direct APK download & in-app install support",
                    ),
                    downloadUrl = cleanAdminUrl,
                    isCurrent = false,
                ),
            )
        }

        // 3. Fallback curated timeline if GitHub Releases is empty
        if (list.isEmpty()) {
            return@withContext BUILT_IN_ARCHIVE_DEFAULTS
        }
        if (list.none { it.isCurrent }) {
            list.add(0, BUILT_IN_ARCHIVE_DEFAULTS.first())
        }
        list
    }

@Composable
fun VersionArchiveDialog(
    adminPreviousUrl: String,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var versions by remember { mutableStateOf<List<ArchivedVersionEntry>>(emptyList()) }
    var selected by remember { mutableStateOf<ArchivedVersionEntry?>(null) }
    var downloading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(adminPreviousUrl) {
        loading = true
        versions = fetchArchivedVersions(adminPreviousUrl)
        loading = false
    }

    Dialog(
        onDismissRequest = {
            downloadJob?.cancel()
            onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val shape = RoundedCornerShape(28.dp)
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF15151C).copy(alpha = 0.96f),
                            Color(0xFF0D0D12).copy(alpha = 0.98f),
                        ),
                    ),
                )
                .border(0.8.dp, Color.White.copy(alpha = 0.14f), shape)
                .padding(20.dp),
        ) {
            val active = selected
            if (active == null) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFFF375F).copy(alpha = 0.18f)),
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = Color(0xFFFF375F), modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Version Archive", style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Tap any version to view features or install", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp), color = Color.White.copy(alpha = 0.6f))
                    }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .clickable(onClick = onDismiss),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
                Spacer(Modifier.height(16.dp))

                if (loading) {
                    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFFFF375F), strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                    ) {
                        items(versions, key = { "${it.version}-${it.downloadUrl}" }) { item ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = if (item.isCurrent) 0.10f else 0.06f))
                                    .border(
                                        0.7.dp,
                                        if (item.isCurrent) Color(0xFFFF375F).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.10f),
                                        RoundedCornerShape(16.dp),
                                    )
                                    .clickable {
                                        errorMsg = null
                                        progress = 0f
                                        downloading = false
                                        selected = item
                                    }
                                    .padding(horizontal = 14.dp, vertical = 13.dp),
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = item.title,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 14.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (item.isCurrent) {
                                            Text(
                                                text = "INSTALLED",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFFF6B8A),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(0xFFFF375F).copy(alpha = 0.18f))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = "${item.date} · ${item.features.firstOrNull().orEmpty()}",
                                        color = Color.White.copy(alpha = 0.62f),
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = if (item.isCurrent) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = if (item.isCurrent) Color(0xFF30D158) else Color.White.copy(alpha = 0.72f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                ) {
                    Text("Close", color = Color.White.copy(alpha = 0.85f))
                }
            } else {
                // Version details + Features + Install Now / Not Now
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(active.title, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                        Text(active.date, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.5.sp), color = Color.White.copy(alpha = 0.58f))
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "FEATURES IN THIS VERSION",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp, fontSize = 11.sp),
                    color = Color(0xFFFF6B8A),
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(8.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState())
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .padding(14.dp),
                ) {
                    active.features.forEach { line ->
                        Row(verticalAlignment = Alignment.Top) {
                            Text("•", color = Color(0xFFFF375F), fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp))
                            Text(line, color = Color.White.copy(alpha = 0.88f), fontSize = 13.5.sp, lineHeight = 19.sp)
                        }
                    }
                }
                if (downloading) {
                    Spacer(Modifier.height(14.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        color = Color(0xFFFF375F),
                        trackColor = Color.White.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Downloading… ${(progress * 100).toInt()}%",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                }
                if (errorMsg != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(errorMsg!!, fontSize = 12.sp, color = Color(0xFFFF6961))
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            downloadJob?.cancel()
                            downloading = false
                            selected = null
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text("Not Now", color = Color.White.copy(alpha = 0.85f), fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        enabled = !downloading && !active.isCurrent,
                        onClick = {
                            val url = active.downloadUrl.trim()
                            if (url.isBlank()) {
                                Toast.makeText(context, "No APK link available for this version yet.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            if (url.endsWith(".apk", ignoreCase = true)) {
                                downloading = true
                                errorMsg = null
                                progress = 0f
                                downloadJob = scope.launch {
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
                                            val outFile = File(dir, "isaiml-${active.version.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.apk")
                                            val req = Request.Builder().url(url).build()
                                            Http.client.newCall(req).execute().use { res ->
                                                if (!res.isSuccessful) error("HTTP ${res.code}")
                                                val body = res.body ?: error("Empty APK response")
                                                val total = body.contentLength()
                                                var copied = 0L
                                                body.byteStream().use { input ->
                                                    FileOutputStream(outFile).use { output ->
                                                        val buf = ByteArray(64 * 1024)
                                                        while (true) {
                                                            val read = input.read(buf)
                                                            if (read == -1) break
                                                            output.write(buf, 0, read)
                                                            copied += read
                                                            if (total > 0) {
                                                                progress = (copied.toFloat() / total).coerceIn(0f, 1f)
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                            outFile
                                        }
                                    }
                                    downloading = false
                                    result.onSuccess { file ->
                                        AppUpdateChecker.installApk(context, file)
                                    }.onFailure { err ->
                                        errorMsg = "Download failed: ${err.message}"
                                    }
                                }
                            } else {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }.onFailure {
                                    errorMsg = "Could not open release link."
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFF375F),
                            contentColor = Color.White,
                            disabledContainerColor = Color.White.copy(alpha = 0.14f),
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text(
                            text = if (active.isCurrent) "Installed" else if (downloading) "Downloading…" else "Install Now",
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
