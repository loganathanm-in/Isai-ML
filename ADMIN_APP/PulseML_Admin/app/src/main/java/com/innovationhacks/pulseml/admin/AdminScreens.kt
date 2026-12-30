package com.innovationhacks.pulseml.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = AdminColors.Gold,
    unfocusedBorderColor = AdminColors.Border,
    focusedTextColor = AdminColors.Text,
    unfocusedTextColor = AdminColors.Text,
    focusedContainerColor = AdminColors.Bg,
    unfocusedContainerColor = AdminColors.Bg,
    cursorColor = AdminColors.Gold,
    focusedLabelColor = AdminColors.Gold,
    unfocusedLabelColor = AdminColors.Muted,
    focusedLeadingIconColor = AdminColors.Gold,
    unfocusedLeadingIconColor = AdminColors.Muted,
)

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(AdminColors.Surface)
            .border(1.dp, AdminColors.Border, RoundedCornerShape(22.dp))
            .padding(16.dp),
    ) { content() }
}

@Composable
fun StatusPill(text: String, live: Boolean) {
    val c = if (live) AdminColors.Green else AdminColors.Gold
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(CircleShape)
            .background(c.copy(alpha = 0.14f))
            .border(1.dp, c.copy(alpha = 0.35f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Icon(
            if (live) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
            null,
            tint = c,
            modifier = Modifier.size(13.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(text, color = c, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun AdminLoginScreen(
    keys: CloudKeys,
    onSignedIn: (AdminSession) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("lokesh152005@gmail.com") }
    var password by remember { mutableStateOf("") }
    var showPw by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(AdminColors.Gold.copy(alpha = 0.16f), AdminColors.Bg),
                    radius = 1100f,
                ),
            )
            .imePadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(AdminColors.Surface)
                .border(1.2.dp, AdminColors.Gold.copy(alpha = 0.30f), RoundedCornerShape(28.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Image(
                painter = painterResource(R.drawable.isaiml_wordmark),
                contentDescription = "Isai ML Admin",
                contentScale = ContentScale.Fit,
                modifier = Modifier.height(54.dp).fillMaxWidth(0.75f),
            )
            Spacer(Modifier.height(10.dp))
            Text("Admin Command Center", color = AdminColors.Gold, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.6.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                "Strict 2-Owner Vault · Innovation Hacks",
                color = AdminColors.Muted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(10.dp))
            StatusPill(
                text = if (keys.hasFirebase) "Firebase Live Ready" else "Testing Mode · Local Vault",
                live = keys.hasFirebase,
            )
            Spacer(Modifier.height(20.dp))

            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Admin Email") },
                leadingIcon = { Icon(Icons.Rounded.MailOutline, null, Modifier.size(19.dp)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Admin Password (6+ chars)") },
                leadingIcon = { Icon(Icons.Rounded.Lock, null, Modifier.size(19.dp)) },
                trailingIcon = {
                    IconButton(onClick = { showPw = !showPw }) {
                        Icon(
                            if (showPw) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            null,
                            tint = AdminColors.Muted,
                        )
                    }
                },
                singleLine = true,
                visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                shape = RoundedCornerShape(16.dp),
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Text(error!!, color = AdminColors.Red, fontSize = 12.sp, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    error = null
                    loading = true
                    scope.launch {
                        AdminRepository.signIn(context, keys, email, password)
                            .onSuccess { onSignedIn(it) }
                            .onFailure { error = it.message ?: "Login failed" }
                        loading = false
                    }
                },
                enabled = !loading,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AdminColors.Gold, contentColor = Color(0xFF0A0802)),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.2.dp, color = Color(0xFF0A0802))
                else Text("Enter Command Center", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

@Composable
fun BiometricVaultOverlay(
    adminEmail: String,
    errorText: String?,
    forcePinMode: Boolean = false,
    onUnlockBiometric: () -> Unit,
    onPinUnlocked: () -> Unit,
    onSignOut: () -> Unit,
) {
    var showPin by remember(forcePinMode) { mutableStateOf(forcePinMode) }
    var pin by remember { mutableStateOf("") }
    var pinErr by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(AdminColors.Gold.copy(alpha = 0.14f), AdminColors.Bg),
                    radius = 1000f,
                ),
            )
            .imePadding()
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(AdminColors.Gold.copy(alpha = 0.14f))
                    .border(2.dp, AdminColors.Gold.copy(alpha = 0.55f), CircleShape)
                    .clickable(onClick = { showPin = false; onUnlockBiometric() }),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (showPin) Icons.Rounded.Lock else Icons.Rounded.Fingerprint,
                    null,
                    tint = AdminColors.Gold,
                    modifier = Modifier.size(48.dp),
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                if (showPin) "Enter Vault PIN" else "Vault Locked",
                color = AdminColors.Text,
                fontSize = 25.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            Spacer(Modifier.height(6.dp))
            Text(adminEmail, color = AdminColors.Subtext, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                if (showPin) "Enter your 4-digit Isai ML Admin fallback PIN."
                else "Verify fingerprint to open Isai ML Admin (3 misses -> PIN fallback).",
                color = AdminColors.Muted,
                fontSize = 12.5.sp,
                textAlign = TextAlign.Center,
            )
            if (errorText != null && !showPin) {
                Spacer(Modifier.height(12.dp))
                Text(errorText, color = AdminColors.Red, fontSize = 12.sp, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(22.dp))
            if (showPin) {
                OutlinedTextField(
                    value = pin,
                    onValueChange = {
                        val digits = it.filter(Char::isDigit).take(4)
                        pin = digits
                        pinErr = null
                        if (digits.length == 4) {
                            if (AdminConfigDefaults.verifyVaultPin(digits)) {
                                onPinUnlocked()
                            } else {
                                pinErr = "Wrong Vault PIN. Try again."
                                pin = ""
                            }
                        }
                    },
                    label = { Text("4-Digit Vault PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = fieldColors(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (pinErr != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(pinErr!!, color = AdminColors.Red, fontSize = 12.sp)
                }
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = { showPin = false; onUnlockBiometric() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                ) {
                    Icon(Icons.Rounded.Fingerprint, null, Modifier.size(18.dp), tint = AdminColors.Gold)
                    Spacer(Modifier.width(8.dp))
                    Text("Try Fingerprint Again", color = AdminColors.Text)
                }
            } else {
                Button(
                    onClick = onUnlockBiometric,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AdminColors.Gold, contentColor = Color(0xFF0A0802)),
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                ) {
                    Icon(Icons.Rounded.Fingerprint, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Unlock with Fingerprint", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = { showPin = true }) {
                    Text("Enter 4-Digit Vault PIN", color = AdminColors.Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onSignOut) {
                Text("Sign Out", color = AdminColors.Muted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun TopHeader(title: String, state: AdminDashboardState, onRefresh: () -> Unit, refreshing: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(from = 18.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = AdminColors.Text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(4.dp))
            StatusPill(state.syncStatus, state.isLiveCloud)
        }
        IconButton(onClick = onRefresh, enabled = !refreshing) {
            if (refreshing) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = AdminColors.Gold)
            else Icon(Icons.Rounded.Refresh, "Refresh", tint = AdminColors.Gold)
        }
    }
}

private fun Modifier.padding(from: androidx.compose.ui.unit.Dp, top: androidx.compose.ui.unit.Dp) =
    this.padding(start = from, end = from, top = top, bottom = 10.dp)

@Composable
fun DashboardTab(
    state: AdminDashboardState,
    onRefresh: () -> Unit,
    refreshing: Boolean,
    onClearAlert: suspend (String) -> Result<Unit> = { Result.success(Unit) },
) {
    val a = state.analytics
    val scope = rememberCoroutineScope()
    val failedAlerts = state.apiAlerts.filter { it.status == "failed" || it.status == "degraded" }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 110.dp)) {
        TopHeader("Isai ML Deck", state, onRefresh, refreshing)
        Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (failedAlerts.isNotEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(AdminColors.Red.copy(alpha = 0.16f))
                        .border(1.dp, AdminColors.Red.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                        .padding(14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("API FAILOVER ALERT (${failedAlerts.size})", color = AdminColors.Red, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        failedAlerts.forEach { al ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${al.slotId.uppercase()}: ${al.errorCode.ifBlank { al.status }} ${al.errorMessage}".take(85),
                                    color = AdminColors.Text,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { scope.launch { onClearAlert(al.slotId); onRefresh() } }) {
                                    Text("Reset", color = AdminColors.Gold, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatBox("Downloads", a.totalDownloads.toString(), Icons.Rounded.Download, AdminColors.Gold, Modifier.weight(1f))
                StatBox("Live Now", a.activeListenersNow.toString(), Icons.Rounded.Headphones, AdminColors.Green, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatBox("Total Plays", a.totalPlays.toString(), Icons.Rounded.PlayArrow, AdminColors.Cyan, Modifier.weight(1f))
                StatBox("Users", a.registeredUsers.toString(), Icons.Rounded.Groups, AdminColors.Violet, Modifier.weight(1f))
            }

            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Downloads by Version", color = AdminColors.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    val maxVal = (a.versionCounts.values.maxOrNull() ?: 1L).coerceAtLeast(1L)
                    if (a.versionCounts.isEmpty()) {
                        Text("No version analytics yet.", color = AdminColors.Muted, fontSize = 12.5.sp)
                    } else {
                        a.versionCounts.entries.sortedByDescending { it.value }.forEach { (ver, count) ->
                            Column {
                                Row(Modifier.fillMaxWidth()) {
                                    Text(ver, color = AdminColors.Subtext, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.weight(1f))
                                    Text("$count installs", color = AdminColors.Gold, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { (count.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) },
                                    color = AdminColors.Gold,
                                    trackColor = Color.White.copy(alpha = 0.08f),
                                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
                                )
                            }
                        }
                    }
                }
            }

            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Recent Admin Activity", color = AdminColors.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    state.auditLogs.take(6).forEach { entry ->
                        Column(Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth()) {
                                Text(entry.action, color = AdminColors.Cyan, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.weight(1f))
                                Text(entry.timestampLabel, color = AdminColors.Muted, fontSize = 11.sp)
                            }
                            Text(entry.detail, color = AdminColors.Subtext, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBox(label: String, value: String, icon: ImageVector, accent: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(AdminColors.Surface)
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(20.dp))
            .padding(14.dp),
    ) {
        Column {
            Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(10.dp))
            Text(value, color = AdminColors.Text, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text(label, color = AdminColors.Muted, fontSize = 12.sp)
        }
    }
}

@Composable
fun UpdatesTab(
    state: AdminDashboardState,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onPublish: suspend (AppUpdateConfig) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    var ver by remember(state.update) { mutableStateOf(state.update.latestVersion) }
    var buildStr by remember(state.update) { mutableStateOf(state.update.latestBuild.toString()) }
    var url by remember(state.update) { mutableStateOf(state.update.downloadUrl) }
    var prevUrl by remember(state.update) { mutableStateOf(state.update.previousVersionUrl) }
    var notes by remember(state.update) { mutableStateOf(state.update.releaseNotes) }
    var force by remember(state.update) { mutableStateOf(state.update.forceUpdate) }
    var published by remember(state.update) { mutableStateOf(state.update.isPublished) }
    var msg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 110.dp)) {
        TopHeader("App Updates", state, onRefresh, refreshing)
        Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(ver, { ver = it }, label = { Text("Version") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                        OutlinedTextField(buildStr, { buildStr = it.filter(Char::isDigit) }, label = { Text("Build #") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(url, { url = it }, label = { Text("Latest APK / Release URL") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(prevUrl, { prevUrl = it }, label = { Text("Previous / Old Version APK URL (Optional)") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(notes, { notes = it }, label = { Text("What's New (Release Notes)") }, minLines = 3, maxLines = 6, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    ToggleRow("Publish Update Live", published) { published = it }
                    ToggleRow("Force Update (hide Later button)", force) { force = it }
                    if (msg != null) Text(msg!!, color = if (msg!!.startsWith("Err")) AdminColors.Red else AdminColors.Green, fontSize = 12.5.sp)
                    Button(
                        enabled = !busy,
                        onClick = {
                            busy = true; msg = null
                            scope.launch {
                                val cfg = AppUpdateConfig(
                                    latestVersion = ver.trim(),
                                    latestBuild = buildStr.toIntOrNull() ?: 48,
                                    downloadUrl = url.trim(),
                                    previousVersionUrl = prevUrl.trim(),
                                    releaseNotes = notes.trim(),
                                    forceUpdate = force,
                                    isPublished = published,
                                )
                                onPublish(cfg)
                                    .onSuccess { msg = "Update config pushed successfully!"; onRefresh() }
                                    .onFailure { msg = "Error: ${it.message}" }
                                busy = false
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AdminColors.Gold, contentColor = Color(0xFF0A0802)),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Icon(Icons.Rounded.SystemUpdate, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (busy) "Publishing..." else "Publish to All Users", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Live preview of what PulseML.apk users see
            GlassCard {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text("LIVE USER PROMPT PREVIEW", color = AdminColors.Muted, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("Software Update", color = AdminColors.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("Isai ML v$ver is available to download.", color = AdminColors.Subtext, fontSize = 12.5.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(notes.ifBlank { "Bug fixes and improvements." }, color = AdminColors.Muted, fontSize = 12.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Text(if (force) "[ Download Now ]" else "[ Download Now ]  ·  [ Later ]", color = AdminColors.Cyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun DoodlesTab(
    state: AdminDashboardState,
    keys: CloudKeys,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onPush: suspend (FestivalConfig) -> Result<Unit>,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var type by remember(state.festival) { mutableStateOf(state.festival.type) }
    var title by remember(state.festival) { mutableStateOf(state.festival.bannerTitle) }
    var subtitle by remember(state.festival) { mutableStateOf(state.festival.bannerSubtitle) }
    var particles by remember(state.festival) { mutableStateOf(state.festival.enableParticles) }
    var useLogo by remember(state.festival) { mutableStateOf(state.festival.useCustomLogo) }
    var logoUrl by remember(state.festival) { mutableStateOf(state.festival.customLogoUrl) }
    var bannerUrl by remember(state.festival) { mutableStateOf(state.festival.bannerImageUrl) }
    var startDate by remember(state.festival) { mutableStateOf(state.festival.startDate) }
    var endDate by remember(state.festival) { mutableStateOf(state.festival.endDate) }
    var uploadTarget by remember { mutableStateOf("logo") }
    var msg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true; msg = "Uploading to Cloudinary (${keys.cloudinaryCloudName})..."
        scope.launch {
            val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            if (bytes == null) {
                msg = "Error: Could not read image/GIF"
                busy = false
                return@launch
            }
            AdminRepository.uploadToCloudinary(keys, bytes, "isaiml_${uploadTarget}_${System.currentTimeMillis()}")
                .onSuccess { secureUrl ->
                    if (uploadTarget == "logo") logoUrl = secureUrl else bannerUrl = secureUrl
                    msg = "Uploaded to Cloudinary!"
                }
                .onFailure { msg = "Error: ${it.message}" }
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 110.dp)) {
        TopHeader("Festival Studio", state, onRefresh, refreshing)
        Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Select Seasonal Theme", color = AdminColors.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FestivalType.entries.forEach { ft ->
                            FilterChip(
                                selected = type == ft.key,
                                onClick = { type = ft.key },
                                label = { Text(ft.label, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AdminColors.Gold,
                                    selectedLabelColor = Color(0xFF0A0802),
                                ),
                            )
                        }
                    }
                    OutlinedTextField(title, { title = it }, label = { Text("Banner Title") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(subtitle, { subtitle = it }, label = { Text("Banner Subtitle") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(startDate, { startDate = it }, label = { Text("Start YYYY-MM-DD") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                        OutlinedTextField(endDate, { endDate = it }, label = { Text("End YYYY-MM-DD") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                    }
                    ToggleRow("Ambient Snow / Sunburst Particles", particles) { particles = it }
                    ToggleRow("Swap Custom Holiday Logo", useLogo) { useLogo = it }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { uploadTarget = "logo"; picker.launch("image/*") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Upload, null, Modifier.size(16.dp), tint = AdminColors.Gold)
                            Spacer(Modifier.width(6.dp))
                            Text("Logo", color = AdminColors.Text, fontSize = 12.5.sp)
                        }
                        OutlinedButton(
                            onClick = { uploadTarget = "banner"; picker.launch("image/*") },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.Upload, null, Modifier.size(16.dp), tint = AdminColors.Cyan)
                            Spacer(Modifier.width(6.dp))
                            Text("Banner", color = AdminColors.Text, fontSize = 12.5.sp)
                        }
                    }
                    if (logoUrl.isNotBlank() || bannerUrl.isNotBlank()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (logoUrl.isNotBlank()) {
                                AsyncImage(logoUrl, "Custom logo", Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                            }
                            if (bannerUrl.isNotBlank()) {
                                AsyncImage(bannerUrl, "Banner", Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                            }
                        }
                    }
                    if (msg != null) Text(msg!!, color = if (msg!!.startsWith("Err")) AdminColors.Red else AdminColors.Green, fontSize = 12.5.sp)
                    Button(
                        enabled = !busy,
                        onClick = {
                            busy = true; msg = null
                            scope.launch {
                                onPush(FestivalConfig(type, title.trim(), subtitle.trim(), particles, useLogo, logoUrl.trim(), bannerUrl.trim(), startDate.trim(), endDate.trim()))
                                    .onSuccess { msg = "Festival doodle pushed live!"; onRefresh() }
                                    .onFailure { msg = "Error: ${it.message}" }
                                busy = false
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AdminColors.Gold, contentColor = Color(0xFF0A0802)),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (busy) "Syncing..." else "Push Festival Live", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun RemoteTab(
    state: AdminDashboardState,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onSave: suspend (RemoteConfig) -> Result<Unit>,
    onSavePool: suspend (ApiPoolConfig) -> Result<Unit> = { Result.success(Unit) },
) {
    val scope = rememberCoroutineScope()
    var r by remember(state.remote) { mutableStateOf(state.remote) }
    var pool by remember(state.apiPool) { mutableStateOf(state.apiPool) }
    var msg by remember { mutableStateOf<String?>(null) }
    var poolMsg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 110.dp)) {
        TopHeader("Remote Controls", state, onRefresh, refreshing)
        Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Announcements & Maintenance", color = AdminColors.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    ToggleRow("Show Home Notice Banner", r.announcementEnabled) { r = r.copy(announcementEnabled = it) }
                    OutlinedTextField(r.announcementText, { r = r.copy(announcementText = it) }, label = { Text("Announcement Text") }, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(r.announcementUrl, { r = r.copy(announcementUrl = it) }, label = { Text("CTA Link (Optional)") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    ToggleRow("Maintenance Mode", r.maintenanceMode) { r = r.copy(maintenanceMode = it) }
                    OutlinedTextField(r.maintenanceMessage, { r = r.copy(maintenanceMessage = it) }, label = { Text("Maintenance Message") }, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                }
            }
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("App Features, EmailJS & Importers", color = AdminColors.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    OutlinedTextField(r.listenTogetherServer, { r = r.copy(listenTogetherServer = it) }, label = { Text("Listen Together Server URL") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(r.emailJsServiceId, { r = r.copy(emailJsServiceId = it) }, label = { Text("EmailJS Service ID (service_xxxxxx)") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(r.previousVersionUrl, { r = r.copy(previousVersionUrl = it) }, label = { Text("Old Version APK Link (Switch to Old)") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { ToggleRow("Show REPLAY'26 on Home", r.replayWrappedEnabled) { r = r.copy(replayWrappedEnabled = it) } }
                        OutlinedTextField(r.replayYear, { r = it.filter(Char::isDigit).take(4).let { y -> r.copy(replayYear = y) } }, label = { Text("Year") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.width(92.dp))
                    }
                    ToggleRow("Import from Spotify", r.importSpotify) { r = r.copy(importSpotify = it) }
                    ToggleRow("Import from JioSaavn", r.importJioSaavn) { r = r.copy(importJioSaavn = it) }
                    ToggleRow("Import from Wynk / Airtel", r.importWynk) { r = r.copy(importWynk = it) }
                    ToggleRow("Import from Apple Music", r.importAppleMusic) { r = r.copy(importAppleMusic = it) }
                    ToggleRow("Import from YouTube Music", r.importYouTubeMusic) { r = r.copy(importYouTubeMusic = it) }

                    if (msg != null) Text(msg!!, color = if (msg!!.startsWith("Err")) AdminColors.Red else AdminColors.Green, fontSize = 12.5.sp)
                    Button(
                        enabled = !busy,
                        onClick = {
                            busy = true; msg = null
                            scope.launch {
                                onSave(r)
                                    .onSuccess { msg = "Remote flags synced to Isai ML!"; onRefresh() }
                                    .onFailure { msg = "Error: ${it.message}" }
                                busy = false
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AdminColors.Gold, contentColor = Color(0xFF0A0802)),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Text(if (busy) "Saving..." else "Save & Sync Flags", fontWeight = FontWeight.Bold)
                    }
                }
            }
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("5-Slot Backup API Failover Pool", color = AdminColors.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    ToggleRow("Auto-Failover on Limit/Error", pool.autoFailover) { pool = pool.copy(autoFailover = it) }
                    pool.slots.forEachIndexed { idx, slot ->
                        val isAct = pool.activeSlot == idx
                        Column(
                            Modifier.fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(AdminColors.Bg)
                                .border(1.dp, if (isAct) AdminColors.Cyan else AdminColors.Border, RoundedCornerShape(14.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Slot #${idx + 1} · ${slot.label}", color = if (isAct) AdminColors.Cyan else AdminColors.Text, fontWeight = FontWeight.Bold, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
                                TextButton(onClick = { pool = pool.copy(activeSlot = idx) }) {
                                    Text(if (isAct) "ACTIVE" else "SET ACTIVE", color = if (isAct) AdminColors.Green else AdminColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                            OutlinedTextField(
                                slot.endpoint,
                                { v -> pool = pool.copy(slots = pool.slots.toMutableList().also { it[idx] = slot.copy(endpoint = v) }) },
                                label = { Text("HTTPS Endpoint (Optional)") },
                                singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
                            )
                            OutlinedTextField(
                                slot.key,
                                { v -> pool = pool.copy(slots = pool.slots.toMutableList().also { it[idx] = slot.copy(key = v) }) },
                                label = { Text("Backup API Key (Optional)") },
                                singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    if (poolMsg != null) Text(poolMsg!!, color = if (poolMsg!!.startsWith("Err")) AdminColors.Red else AdminColors.Green, fontSize = 12.sp)
                    Button(
                        enabled = !busy,
                        onClick = {
                            busy = true; poolMsg = null
                            scope.launch {
                                onSavePool(pool)
                                    .onSuccess { poolMsg = "Backup API Pool pushed live!"; onRefresh() }
                                    .onFailure { poolMsg = "Error: ${it.message}" }
                                busy = false
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AdminColors.Cyan, contentColor = Color(0xFF040B10)),
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                    ) { Text("Push Failover Pool", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun UsersKeysTab(
    state: AdminDashboardState,
    keys: CloudKeys,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onUpdateUser: suspend (String, String, Boolean) -> Result<Unit>,
    onSaveWrappedOverride: suspend (WrappedOverride) -> Result<Unit> = { Result.success(Unit) },
    onSaveKeys: (CloudKeys) -> Unit,
    onLockNow: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var fbKey by remember(keys) { mutableStateOf(keys.firebaseApiKey) }
    var fbProj by remember(keys) { mutableStateOf(keys.firebaseProjectId) }
    var clName by remember(keys) { mutableStateOf(keys.cloudinaryCloudName) }
    var clPreset by remember(keys) { mutableStateOf(keys.cloudinaryUploadPreset) }
    var bioEnabled by remember { mutableStateOf(CloudKeyStore.isBiometricEnabled(context)) }
    var editingUser by remember { mutableStateOf<UserRecord?>(null) }
    var msg by remember { mutableStateOf<String?>(null) }

    editingUser?.let { target ->
        var wYear by remember(target) { mutableStateOf(state.remote.replayYear) }
        var wTitle by remember(target) { mutableStateOf("${target.name}'s Replay") }
        var wSub by remember(target) { mutableStateOf("Curated just for you on Isai ML") }
        var wMsg by remember(target) { mutableStateOf("") }
        var wTracks by remember(target) { mutableStateOf("") }
        var wStatus by remember { mutableStateOf<String?>(null) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { editingUser = null },
            containerColor = AdminColors.Surface,
            title = { Text("Wrapped Override · ${target.name}", color = AdminColors.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(wYear, { wYear = it.take(8) }, label = { Text("Year") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(wTitle, { wTitle = it }, label = { Text("Custom Title") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(wSub, { wSub = it }, label = { Text("Subtitle") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(wMsg, { wMsg = it }, label = { Text("Personal Message") }, minLines = 2, colors = fieldColors(), shape = RoundedCornerShape(12.dp))
                    OutlinedTextField(wTracks, { wTracks = it }, label = { Text("Featured Track IDs (comma-sep)") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(12.dp))
                    if (wStatus != null) Text(wStatus!!, color = AdminColors.Green, fontSize = 12.sp)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            onSaveWrappedOverride(WrappedOverride(target.uid, wYear, wTitle, wSub, wMsg, wTracks))
                                .onSuccess { wStatus = "Saved!"; editingUser = null; onRefresh() }
                                .onFailure { wStatus = "Error: ${it.message}" }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AdminColors.Gold, contentColor = Color(0xFF0A0802)),
                ) { Text("Push Wrapped", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { editingUser = null }) { Text("Close", color = AdminColors.Muted) }
            },
        )
    }

    val filtered = state.users.filter {
        query.isBlank() || it.name.contains(query, true) || it.email.contains(query, true)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 110.dp)) {
        TopHeader("Users & Keys", state, onRefresh, refreshing)
        Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Registered Users (${state.users.size})", color = AdminColors.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    OutlinedTextField(
                        query, { query = it },
                        placeholder = { Text("Search name or email") },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(18.dp)) },
                        singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth(),
                    )
                    filtered.forEach { u ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(AdminColors.Bg).clickable { editingUser = u }.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(u.name, color = AdminColors.Text, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                                Text("${u.email} · v${u.appVersion} · Tap to edit Wrapped", color = AdminColors.Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (u.role != "superadmin") {
                                TextButton(onClick = { editingUser = u }) {
                                    Text("WRAPPED", color = AdminColors.Cyan, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Text("OWNER", color = AdminColors.Gold, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 10.dp))
                            }
                        }
                    }
                }
            }

            GlassCard {
                ToggleRow("Fingerprint Vault Lock on Resume", bioEnabled) {
                    bioEnabled = it
                    CloudKeyStore.setBiometricEnabled(context, it)
                }
            }

            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Cloud Connections (Free Spark + Cloudinary)", color = AdminColors.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    OutlinedTextField(fbProj, { fbProj = it }, label = { Text("Firebase Project ID") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(fbKey, { fbKey = it }, label = { Text("Firebase Web API Key") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(clName, { clName = it }, label = { Text("Cloudinary Cloud Name") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(clPreset, { clPreset = it }, label = { Text("Cloudinary Unsigned Upload Preset") }, singleLine = true, colors = fieldColors(), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    if (msg != null) Text(msg!!, color = AdminColors.Green, fontSize = 12.sp)
                    Button(
                        onClick = {
                            onSaveKeys(CloudKeys(fbKey.trim(), fbProj.trim(), clName.trim(), clPreset.trim()))
                            msg = "Keys saved! Sign in again to connect live Firestore."
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AdminColors.Cyan, contentColor = Color(0xFF040B10)),
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                    ) { Text("Save Cloud Keys", fontWeight = FontWeight.Bold) }
                }
            }

            GlassCard {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onLockNow, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Security, null, Modifier.size(16.dp), tint = AdminColors.Gold)
                        Spacer(Modifier.width(6.dp))
                        Text("Lock Vault", color = AdminColors.Text, fontSize = 13.sp)
                    }
                    OutlinedButton(onClick = onSignOut, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) {
                        Text("Sign Out", color = AdminColors.Red, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = AdminColors.Subtext, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0A0802), checkedTrackColor = AdminColors.Gold),
        )
    }
}
