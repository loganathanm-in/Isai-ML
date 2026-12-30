package com.innovationhacks.pulseml.admin

import kotlinx.serialization.Serializable

@Serializable
data class AdminSession(
    val uid: String,
    val email: String,
    val name: String,
    val role: String,
    val idToken: String = "",
    val refreshToken: String = "",
    val isTestMode: Boolean = false,
) {
    val isSuperAdmin: Boolean get() = role == "superadmin"
}

@Serializable
data class AnalyticsSummary(
    val totalDownloads: Long = 0,
    val totalPlays: Long = 0,
    val activeListenersNow: Long = 0,
    val registeredUsers: Long = 0,
    val versionCounts: Map<String, Long> = emptyMap(),
)

@Serializable
data class AppUpdateConfig(
    val latestVersion: String = "1.12",
    val latestBuild: Int = 48,
    val downloadUrl: String = "",
    val previousVersionUrl: String = "",
    val releaseNotes: String = "Performance boosts, Liquid Glass refinements & bug fixes.",
    val forceUpdate: Boolean = false,
    val isPublished: Boolean = false,
)

enum class FestivalType(val key: String, val label: String) {
    NONE("none", "Default"),
    CHRISTMAS("christmas", "Christmas Snow"),
    NEW_YEAR("newYear", "New Year Gold"),
    DIWALI("diwali", "Diwali Lamps"),
    PONGAL("pongal", "Pongal Harvest"),
    VALENTINE("valentine", "Valentine Glow");

    companion object {
        fun fromKey(k: String?): FestivalType =
            entries.firstOrNull { it.key.equals(k, ignoreCase = true) } ?: NONE
    }
}

@Serializable
data class FestivalConfig(
    val type: String = "none",
    val bannerTitle: String = "Isai ML Season",
    val bannerSubtitle: String = "Fresh mixes curated for you",
    val enableParticles: Boolean = true,
    val useCustomLogo: Boolean = false,
    val customLogoUrl: String = "",
    val bannerImageUrl: String = "",
    val startDate: String = "",
    val endDate: String = "",
)

@Serializable
data class ApiSlotConfig(
    val index: Int = 0,
    val label: String = "Backup API #1",
    val endpoint: String = "",
    val key: String = "",
    val status: String = "standby",
)

@Serializable
data class ApiPoolConfig(
    val activeSlot: Int = 0,
    val autoFailover: Boolean = true,
    val slots: List<ApiSlotConfig> = (0..4).map {
        ApiSlotConfig(index = it, label = "Backup API #${it + 1}", status = if (it == 0) "active" else "standby")
    },
)

@Serializable
data class ApiHealthAlert(
    val slotId: String = "slot_0",
    val status: String = "failed",
    val errorCode: String = "",
    val errorMessage: String = "",
    val appVersion: String = "",
    val reportedAt: String = "",
)

@Serializable
data class WrappedOverride(
    val uid: String = "",
    val year: String = "2026",
    val title: String = "",
    val subtitle: String = "",
    val customMessage: String = "",
    val featuredTrackIds: String = "",
    val bannerUrl: String = "",
)

@Serializable
data class RemoteConfig(
    val announcementEnabled: Boolean = false,
    val announcementText: String = "",
    val announcementUrl: String = "",
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "Isai ML is upgrading servers. Back in a few minutes!",
    val listenTogetherServer: String = "https://music.loganathanm.in",
    val emailJsServiceId: String = "",
    val previousVersionUrl: String = "",
    val replayWrappedEnabled: Boolean = false,
    val replayYear: String = "2026",
    val importSpotify: Boolean = true,
    val importJioSaavn: Boolean = true,
    val importWynk: Boolean = true,
    val importAppleMusic: Boolean = true,
    val importYouTubeMusic: Boolean = true,
)

@Serializable
data class UserRecord(
    val uid: String,
    val name: String,
    val email: String,
    val role: String = "user",
    val disabled: Boolean = false,
    val appVersion: String = "1.12",
    val platform: String = "android",
    val playsCount: Long = 0,
)

@Serializable
data class AuditEntry(
    val id: String,
    val action: String,
    val detail: String,
    val actorEmail: String,
    val timestampLabel: String,
)

data class AdminDashboardState(
    val analytics: AnalyticsSummary = AnalyticsSummary(),
    val update: AppUpdateConfig = AppUpdateConfig(),
    val festival: FestivalConfig = FestivalConfig(),
    val remote: RemoteConfig = RemoteConfig(),
    val apiPool: ApiPoolConfig = ApiPoolConfig(),
    val apiAlerts: List<ApiHealthAlert> = emptyList(),
    val users: List<UserRecord> = emptyList(),
    val auditLogs: List<AuditEntry> = emptyList(),
    val isLiveCloud: Boolean = false,
    val syncStatus: String = "Testing Mode",
)
