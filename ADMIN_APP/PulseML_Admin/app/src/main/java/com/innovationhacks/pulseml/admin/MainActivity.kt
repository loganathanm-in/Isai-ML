package com.innovationhacks.pulseml.admin

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private var lockRequested = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Re-lock vault automatically when returning from background (if Biometric toggle is ON).
        lifecycle.addObserver(
            LifecycleEventObserver { _, event ->
                if (
                    event == Lifecycle.Event.ON_STOP &&
                    AdminSessionStore.load(this) != null &&
                    CloudKeyStore.isBiometricEnabled(this)
                ) {
                    lockRequested.value = true
                }
            },
        )

        val initialSession = AdminSessionStore.load(this)
        if (initialSession != null && CloudKeyStore.isBiometricEnabled(this)) {
            lockRequested.value = true
        }

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = AdminColors.Gold,
                    secondary = AdminColors.Cyan,
                    background = AdminColors.Bg,
                    surface = AdminColors.Surface,
                ),
            ) {
                val scope = rememberCoroutineScope()
                var keys by remember { mutableStateOf(CloudKeyStore.load(this)) }
                var session by remember { mutableStateOf(initialSession) }
                var tab by remember { mutableIntStateOf(0) }
                var dash by remember { mutableStateOf(AdminDashboardState()) }
                var refreshing by remember { mutableStateOf(false) }
                var vaultError by remember { mutableStateOf<String?>(null) }
                var forcePinMode by remember { mutableStateOf(false) }

                fun triggerBiometric() {
                    vaultError = null
                    forcePinMode = false
                    BiometricGate.prompt(
                        activity = this@MainActivity,
                        onSuccess = {
                            lockRequested.value = false
                            vaultError = null
                            forcePinMode = false
                        },
                        onFailedAttempt = { count ->
                            if (count >= 3) forcePinMode = true
                        },
                        onError = { err ->
                            vaultError = err
                            if (err.contains("PIN", ignoreCase = true) || err.contains("unavailable", ignoreCase = true)) {
                                forcePinMode = true
                            }
                        },
                    )
                }

                fun refreshAll() {
                    val s = session ?: return
                    refreshing = true
                    scope.launch {
                        dash = AdminRepository.fetchAll(this@MainActivity, keys, s)
                        refreshing = false
                    }
                }

                LaunchedEffect(session, lockRequested.value) {
                    if (session != null && lockRequested.value) {
                        triggerBiometric()
                    } else if (session != null && !lockRequested.value) {
                        refreshAll()
                    }
                }

                val activeSession = session
                when {
                    activeSession == null -> AdminLoginScreen(
                        keys = keys,
                        onSignedIn = { s ->
                            session = s
                            lockRequested.value = false
                        },
                    )
                    lockRequested.value -> BiometricVaultOverlay(
                        adminEmail = activeSession.email,
                        errorText = vaultError,
                        forcePinMode = forcePinMode,
                        onUnlockBiometric = ::triggerBiometric,
                        onPinUnlocked = {
                            lockRequested.value = false
                            vaultError = null
                            forcePinMode = false
                        },
                        onSignOut = {
                            AdminSessionStore.save(this@MainActivity, null)
                            session = null
                            lockRequested.value = false
                        },
                    )
                    else -> Box(Modifier.fillMaxSize().background(AdminColors.Bg)) {
                        when (tab) {
                            0 -> DashboardTab(
                                state = dash,
                                onRefresh = ::refreshAll,
                                refreshing = refreshing,
                                onClearAlert = { slotId ->
                                    AdminRepository.clearApiAlert(this@MainActivity, keys, activeSession, slotId)
                                },
                            )
                            1 -> UpdatesTab(dash, refreshing, ::refreshAll) {
                                AdminRepository.publishUpdate(this@MainActivity, keys, activeSession, it)
                            }
                            2 -> DoodlesTab(dash, keys, refreshing, ::refreshAll) {
                                AdminRepository.pushFestival(this@MainActivity, keys, activeSession, it)
                            }
                            3 -> RemoteTab(
                                state = dash,
                                refreshing = refreshing,
                                onRefresh = ::refreshAll,
                                onSave = { AdminRepository.pushRemote(this@MainActivity, keys, activeSession, it) },
                                onSavePool = { AdminRepository.saveApiPool(this@MainActivity, keys, activeSession, it) },
                            )
                            else -> UsersKeysTab(
                                state = dash,
                                keys = keys,
                                refreshing = refreshing,
                                onRefresh = ::refreshAll,
                                onUpdateUser = { uid, role, dis ->
                                    AdminRepository.updateUserRole(this@MainActivity, keys, activeSession, uid, role, dis)
                                },
                                onSaveWrappedOverride = { ov ->
                                    AdminRepository.saveWrappedOverride(this@MainActivity, keys, activeSession, ov)
                                },
                                onSaveKeys = { newKeys ->
                                    CloudKeyStore.save(this@MainActivity, newKeys)
                                    keys = newKeys
                                },
                                onLockNow = { lockRequested.value = true },
                                onSignOut = {
                                    AdminSessionStore.save(this@MainActivity, null)
                                    session = null
                                    lockRequested.value = false
                                },
                            )
                        }

                        // Floating Frosted Liquid-Glass Pill Dock (matches Isai ML!)
                        val navItems = listOf(
                            Triple(0, "Deck", Icons.Rounded.Dashboard),
                            Triple(1, "Updates", Icons.Rounded.SystemUpdate),
                            Triple(2, "Doodles", Icons.Rounded.AutoAwesome),
                            Triple(3, "Remote", Icons.Rounded.Tune),
                            Triple(4, "Users", Icons.Rounded.Groups),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(32.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xE80D1528),
                                            Color(0xF0121B32),
                                            Color(0xE80D1528),
                                        ),
                                    ),
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(32.dp))
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                navItems.forEach { (idx, label, icon) ->
                                    val selected = tab == idx
                                    Column(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) {
                                                    Brush.horizontalGradient(listOf(AdminColors.Gold, Color(0xFFFDE68A)))
                                                } else {
                                                    Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                                },
                                            )
                                            .clickable { tab = idx }
                                            .padding(horizontal = 13.dp, vertical = 7.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Icon(
                                            icon,
                                            contentDescription = label,
                                            tint = if (selected) Color(0xFF0A0802) else AdminColors.Muted,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            label,
                                            fontSize = 10.sp,
                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                            color = if (selected) Color(0xFF0A0802) else AdminColors.Muted,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
