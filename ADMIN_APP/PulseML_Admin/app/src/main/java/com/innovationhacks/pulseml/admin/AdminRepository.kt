package com.innovationhacks.pulseml.admin

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

object AdminSessionStore {
    private const val PREFS = "pulseml_admin_session"
    private const val KEY = "session"
    private val json = Json { ignoreUnknownKeys = true }

    fun load(context: Context): AdminSession? {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return null
        return runCatching { json.decodeFromString<AdminSession>(raw) }.getOrNull()
    }

    fun save(context: Context, session: AdminSession?) {
        val ed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (session == null) ed.remove(KEY) else ed.putString(KEY, json.encodeToString(session))
        ed.apply()
    }
}

object AdminRepository {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val timeFmt = SimpleDateFormat("dd MMM · HH:mm", Locale.getDefault())

    private fun fsBase(projectId: String) =
        "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents"

    private fun fsCommitUrl(projectId: String) =
        "https://firestore.googleapis.com/v1/projects/$projectId/databases/(default)/documents:commit"

    private fun fsDocName(projectId: String, docPath: String) =
        "projects/$projectId/databases/(default)/documents/$docPath"

    private const val TEST_PREFS = "pulseml_admin_test_state"

    suspend fun signIn(
        context: Context,
        keys: CloudKeys,
        email: String,
        password: String,
    ): Result<AdminSession> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        if (!cleanEmail.contains('@') || password.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("Enter valid admin email & 6+ char password."))
        }

        if (!keys.hasFirebase) {
            if (cleanEmail !in AdminConfigDefaults.AUTHORIZED_ADMIN_EMAILS) {
                return@withContext Result.failure(
                    SecurityException("Unauthorized email. Only approved Isai ML Admin emails can sign in."),
                )
            }
            val s = AdminSession(
                uid = "local_superadmin",
                email = cleanEmail,
                name = "Lokesh M",
                role = "superadmin",
                isTestMode = true,
            )
            AdminSessionStore.save(context, s)
            return@withContext Result.success(s)
        }

        runCatching {
            val url = "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=${keys.firebaseApiKey}"
            val body = buildJsonObject {
                put("email", cleanEmail)
                put("password", password)
                put("returnSecureToken", true)
            }.toString()
            val req = Request.Builder().url(url).post(body.toRequestBody(jsonType)).build()
            val resObj = http.newCall(req).execute().use { res ->
                val text = res.body.string()
                val obj = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
                if (!res.isSuccessful) {
                    val msg = obj?.get("error")?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                        ?: "Sign-in failed (HTTP ${res.code})"
                    throw IllegalStateException(msg.replace('_', ' '))
                }
                obj ?: throw IllegalStateException("Empty auth response")
            }

            val uid = resObj["localId"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val idToken = resObj["idToken"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val refresh = resObj["refreshToken"]?.jsonPrimitive?.contentOrNull.orEmpty()

            // STRICT 2-UID SUPERADMIN ALLOWLIST (Lokesh + Loganathan ONLY!)
            if (uid !in AdminConfigDefaults.SUPERADMIN_UIDS) {
                throw SecurityException(
                    "Access denied: UID $uid is not one of the 2 authorized Isai ML Super Admin accounts.",
                )
            }
            val userDoc = fsGet(keys.firebaseProjectId, "users/$uid", idToken)
            val name = userDoc?.str("name")
                ?: if (uid == "DOYb4r6E9bVwa4Ve4S1g0I0sTB62") "Lokesh M" else "Loganathan M"
            val session = AdminSession(
                uid = uid,
                email = cleanEmail,
                name = name,
                role = "superadmin",
                idToken = idToken,
                refreshToken = refresh,
                isTestMode = false,
            )
            AdminSessionStore.save(context, session)
            session
        }
    }

    suspend fun refreshTokenIfNeeded(
        context: Context,
        keys: CloudKeys,
        session: AdminSession,
    ): AdminSession = withContext(Dispatchers.IO) {
        if (session.isTestMode || !keys.hasFirebase || session.refreshToken.isBlank()) return@withContext session
        runCatching {
            val url = "https://securetoken.googleapis.com/v1/token?key=${keys.firebaseApiKey}"
            val payload = "grant_type=refresh_token&refresh_token=${session.refreshToken}"
            val req = Request.Builder()
                .url(url)
                .post(payload.toRequestBody("application/x-www-form-urlencoded".toMediaType()))
                .build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use session
                val obj = json.parseToJsonElement(res.body.string()).jsonObject
                val newId = obj["id_token"]?.jsonPrimitive?.contentOrNull ?: return@use session
                val newRef = obj["refresh_token"]?.jsonPrimitive?.contentOrNull ?: session.refreshToken
                val updated = session.copy(idToken = newId, refreshToken = newRef)
                AdminSessionStore.save(context, updated)
                updated
            }
        }.getOrDefault(session)
    }

    suspend fun fetchAll(
        context: Context,
        keys: CloudKeys,
        session: AdminSession,
    ): AdminDashboardState = withContext(Dispatchers.IO) {
        if (!keys.hasFirebase || session.isTestMode) {
            return@withContext loadTestState(context)
        }
        val active = refreshTokenIfNeeded(context, keys, session)
        val pid = keys.firebaseProjectId
        val tok = active.idToken

        val analyticsFields = fsGet(pid, "analytics_summary/global", tok)
        val updateFields = fsGet(pid, "app_config/update", tok)
        val festFields = fsGet(pid, "app_config/festival", tok)
        val remoteFields = fsGet(pid, "app_config/remote", tok)
        val announceFields = fsGet(pid, "app_config/announcement", tok)
        val apiPoolFields = fsGet(pid, "app_config/api_pool", tok)
        val flags = remoteFields?.mapFields("flags")
        val apiAlerts = fsList(pid, "api_health", tok).mapNotNull { doc ->
            val f = doc["fields"]?.jsonObject ?: return@mapNotNull null
            val id = doc["name"]?.jsonPrimitive?.contentOrNull?.substringAfterLast('/').orEmpty()
            ApiHealthAlert(
                slotId = f.str("slotId") ?: id,
                status = f.str("status") ?: "failed",
                errorCode = f.str("errorCode").orEmpty(),
                errorMessage = f.str("errorMessage").orEmpty(),
                appVersion = f.str("appVersion").orEmpty(),
                reportedAt = f.ts("reportedAt")?.take(16)?.replace('T', ' ').orEmpty(),
            )
        }.sortedBy { it.slotId }
        val apiPool = if (apiPoolFields != null) {
            val labels = apiPoolFields.mapStr("slotLabels")
            val endpoints = apiPoolFields.mapStr("slotEndpoints")
            val sKeys = apiPoolFields.mapStr("slotKeys")
            val statuses = apiPoolFields.mapStr("slotStatus")
            ApiPoolConfig(
                activeSlot = apiPoolFields.lng("activeSlot")?.toInt()?.coerceIn(0, 4) ?: 0,
                autoFailover = apiPoolFields.bool("autoFailover") ?: true,
                slots = (0..4).map { i ->
                    val sk = "slot_$i"
                    ApiSlotConfig(
                        index = i,
                        label = labels[sk] ?: "Backup API #${i + 1}",
                        endpoint = endpoints[sk].orEmpty(),
                        key = sKeys[sk].orEmpty(),
                        status = statuses[sk] ?: if (i == 0) "active" else "standby",
                    )
                },
            )
        } else ApiPoolConfig()

        val users = fsList(pid, "users", tok).mapNotNull { doc ->
            val f = doc["fields"]?.jsonObject ?: return@mapNotNull null
            val id = doc["name"]?.jsonPrimitive?.contentOrNull?.substringAfterLast('/').orEmpty()
            UserRecord(
                uid = id,
                name = f.str("name") ?: "Listener",
                email = f.str("email").orEmpty(),
                role = f.str("role") ?: "user",
                disabled = f.bool("disabled") ?: false,
                appVersion = f.str("appVersion") ?: "1.12",
                platform = f.str("platform") ?: "android",
                playsCount = f.lng("playsCount") ?: 0L,
            )
        }
        val logs = fsList(pid, "audit_logs", tok).mapNotNull { doc ->
            val f = doc["fields"]?.jsonObject ?: return@mapNotNull null
            AuditEntry(
                id = doc["name"]?.jsonPrimitive?.contentOrNull?.substringAfterLast('/').orEmpty(),
                action = f.str("action").orEmpty(),
                detail = f.str("summary").orEmpty(),
                actorEmail = f.str("actorEmail").orEmpty(),
                timestampLabel = f.ts("createdAt")?.take(16)?.replace('T', ' ').orEmpty(),
            )
        }.sortedByDescending { it.id }.take(20)

        AdminDashboardState(
            analytics = AnalyticsSummary(
                totalDownloads = analyticsFields?.lng("totalDownloads") ?: users.size.toLong(),
                totalPlays = analyticsFields?.lng("totalPlays") ?: users.sumOf { it.playsCount },
                activeListenersNow = analyticsFields?.lng("activeNow") ?: 0L,
                registeredUsers = users.size.toLong(),
                versionCounts = analyticsFields?.mapLong("versionCounts")
                    ?: users.groupingBy { "v${it.appVersion}" }.eachCount().mapValues { it.value.toLong() },
            ),
            update = AppUpdateConfig(
                latestVersion = updateFields?.str("latestVersion") ?: "1.12",
                latestBuild = updateFields?.lng("latestVersionCode")?.toInt() ?: 48,
                downloadUrl = updateFields?.str("downloadUrl").orEmpty(),
                previousVersionUrl = updateFields?.str("releaseUrl").orEmpty(),
                releaseNotes = updateFields?.str("releaseNotes").orEmpty(),
                forceUpdate = updateFields?.bool("forceUpdate") ?: false,
                isPublished = updateFields?.bool("enabled") ?: false,
            ),
            festival = FestivalConfig(
                type = festFields?.str("themeKey") ?: "none",
                bannerTitle = festFields?.str("festivalName") ?: "Isai ML Season",
                bannerSubtitle = festFields?.str("bannerText").orEmpty(),
                enableParticles = festFields?.bool("particlesEnabled") ?: true,
                useCustomLogo = festFields?.bool("showDoodle") ?: false,
                customLogoUrl = festFields?.str("logoUrl").orEmpty(),
                bannerImageUrl = festFields?.str("doodleUrl").orEmpty(),
                startDate = festFields?.ts("startAt")?.take(10).orEmpty(),
                endDate = festFields?.ts("endAt")?.take(10).orEmpty(),
            ),
            remote = RemoteConfig(
                announcementEnabled = announceFields?.bool("enabled") ?: false,
                announcementText = announceFields?.str("message").orEmpty(),
                announcementUrl = announceFields?.str("ctaUrl").orEmpty(),
                maintenanceMode = remoteFields?.bool("maintenanceMode") ?: false,
                maintenanceMessage = remoteFields?.str("maintenanceMessage") ?: "Upgrading servers...",
                listenTogetherServer = remoteFields?.str("partyServerUrl") ?: "https://music.loganathanm.in",
                emailJsServiceId = flags?.str("emailJsServiceId").orEmpty(),
                previousVersionUrl = flags?.str("previousVersionUrl").orEmpty().ifBlank { updateFields?.str("releaseUrl").orEmpty() },
                replayWrappedEnabled = flags?.bool("replayWrappedEnabled") ?: false,
                replayYear = flags?.str("replayYear") ?: "2026",
                importSpotify = flags?.bool("importSpotify") ?: true,
                importJioSaavn = flags?.bool("importJioSaavn") ?: true,
                importWynk = flags?.bool("importWynk") ?: true,
                importAppleMusic = flags?.bool("importAppleMusic") ?: true,
                importYouTubeMusic = flags?.bool("importYouTubeMusic") ?: true,
            ),
            apiPool = apiPool,
            apiAlerts = apiAlerts,
            users = users,
            auditLogs = logs,
            isLiveCloud = true,
            syncStatus = "Live · ${keys.firebaseProjectId}",
        )
    }

    suspend fun publishUpdate(
        context: Context,
        keys: CloudKeys,
        session: AdminSession,
        cfg: AppUpdateConfig,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!keys.hasFirebase || session.isTestMode) {
            saveTestUpdate(context, cfg)
            addTestAudit(context, session.email, "UPDATE_PUBLISHED", "v${cfg.latestVersion} (Build ${cfg.latestBuild})")
            return@withContext Result.success(Unit)
        }
        val fields = buildJsonObject {
            put("enabled", boolVal(cfg.isPublished))
            put("latestVersion", strVal(cfg.latestVersion))
            put("latestVersionCode", intVal(cfg.latestBuild))
            put("downloadUrl", strVal(cfg.downloadUrl))
            put("releaseUrl", strVal(cfg.previousVersionUrl))
            put("releaseNotes", strVal(cfg.releaseNotes))
            put("forceUpdate", boolVal(cfg.forceUpdate))
            put("channel", strVal("stable"))
            put("updatedBy", strVal(session.uid))
            put("updatedByEmail", strVal(session.email))
        }
        fsCommitWithServerTime(
            projectId = keys.firebaseProjectId,
            docPath = "app_config/update",
            idToken = session.idToken,
            fields = fields,
            timeFields = listOf("updatedAt", "publishedAt"),
        ).onSuccess {
            logAudit(keys, session, "UPDATE_PUBLISHED", "app_config/update", "v${cfg.latestVersion} (Build ${cfg.latestBuild})")
        }
    }

    suspend fun pushFestival(
        context: Context,
        keys: CloudKeys,
        session: AdminSession,
        cfg: FestivalConfig,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!keys.hasFirebase || session.isTestMode) {
            saveTestFestival(context, cfg)
            addTestAudit(context, session.email, "FESTIVAL_CHANGED", "${cfg.type} · ${cfg.bannerTitle}")
            return@withContext Result.success(Unit)
        }
        val isActive = cfg.type != "none"
        val fields = buildJsonObject {
            put("enabled", boolVal(isActive))
            put("active", boolVal(isActive))
            put("themeKey", strVal(cfg.type))
            put("festivalName", strVal(cfg.bannerTitle))
            put("bannerText", strVal(cfg.bannerSubtitle))
            put("particlesEnabled", boolVal(cfg.enableParticles))
            put("showDoodle", boolVal(cfg.useCustomLogo))
            put("logoUrl", strVal(cfg.customLogoUrl))
            put("doodleUrl", strVal(cfg.bannerImageUrl))
            if (cfg.startDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
                put("startAt", buildJsonObject { put("timestampValue", "${cfg.startDate}T00:00:00Z") })
            }
            if (cfg.endDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
                put("endAt", buildJsonObject { put("timestampValue", "${cfg.endDate}T23:59:59Z") })
            }
            put("updatedBy", strVal(session.uid))
            put("updatedByEmail", strVal(session.email))
        }
        fsCommitWithServerTime(
            projectId = keys.firebaseProjectId,
            docPath = "app_config/festival",
            idToken = session.idToken,
            fields = fields,
            timeFields = listOf("updatedAt"),
        ).onSuccess {
            logAudit(keys, session, "FESTIVAL_CHANGED", "app_config/festival", "${cfg.type} · ${cfg.bannerTitle}")
        }
    }

    suspend fun pushRemote(
        context: Context,
        keys: CloudKeys,
        session: AdminSession,
        cfg: RemoteConfig,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!keys.hasFirebase || session.isTestMode) {
            saveTestRemote(context, cfg)
            addTestAudit(context, session.email, "REMOTE_CONFIG", "Maintenance=${cfg.maintenanceMode} · Announce=${cfg.announcementEnabled}")
            return@withContext Result.success(Unit)
        }
        val remoteFields = buildJsonObject {
            put("enabled", boolVal(true))
            put("maintenanceMode", boolVal(cfg.maintenanceMode))
            put("maintenanceMessage", strVal(cfg.maintenanceMessage))
            put("partyServerUrl", strVal(cfg.listenTogetherServer))
            put(
                "flags",
                buildJsonObject {
                    put(
                        "mapValue",
                        buildJsonObject {
                            put(
                                "fields",
                                buildJsonObject {
                                    put("replayWrappedEnabled", boolVal(cfg.replayWrappedEnabled))
                                    put("replayYear", strVal(cfg.replayYear))
                                    put("emailJsServiceId", strVal(cfg.emailJsServiceId.trim()))
                                    put("previousVersionUrl", strVal(cfg.previousVersionUrl.trim()))
                                    put("importSpotify", boolVal(cfg.importSpotify))
                                    put("importJioSaavn", boolVal(cfg.importJioSaavn))
                                    put("importWynk", boolVal(cfg.importWynk))
                                    put("importAppleMusic", boolVal(cfg.importAppleMusic))
                                    put("importYouTubeMusic", boolVal(cfg.importYouTubeMusic))
                                },
                            )
                        },
                    )
                },
            )
            put("updatedBy", strVal(session.uid))
            put("updatedByEmail", strVal(session.email))
        }
        val announceFields = buildJsonObject {
            put("enabled", boolVal(cfg.announcementEnabled))
            put("active", boolVal(cfg.announcementEnabled))
            put("message", strVal(cfg.announcementText))
            put("ctaUrl", strVal(cfg.announcementUrl))
            put("updatedBy", strVal(session.uid))
            put("updatedByEmail", strVal(session.email))
        }
        fsCommitWithServerTime(keys.firebaseProjectId, "app_config/remote", session.idToken, remoteFields, listOf("updatedAt"))
            .onSuccess {
                fsCommitWithServerTime(keys.firebaseProjectId, "app_config/announcement", session.idToken, announceFields, listOf("updatedAt"))
                logAudit(keys, session, "REMOTE_CONFIG", "app_config/remote", "Maintenance=${cfg.maintenanceMode} · Announce=${cfg.announcementEnabled}")
            }
    }

    suspend fun updateUserRole(
        context: Context,
        keys: CloudKeys,
        session: AdminSession,
        targetUid: String,
        role: String,
        disabled: Boolean,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!keys.hasFirebase || session.isTestMode) {
            val st = loadTestState(context)
            val updated = st.users.map { if (it.uid == targetUid) it.copy(role = role, disabled = disabled) else it }
            context.getSharedPreferences(TEST_PREFS, Context.MODE_PRIVATE).edit()
                .putString("users", json.encodeToString(updated)).apply()
            addTestAudit(context, session.email, "USER_MODIFIED", "$targetUid -> role=$role disabled=$disabled")
            return@withContext Result.success(Unit)
        }
        val fields = buildJsonObject {
            put("role", strVal(role))
            put("disabled", boolVal(disabled))
        }
        fsCommitWithServerTime(
            projectId = keys.firebaseProjectId,
            docPath = "users/$targetUid",
            idToken = session.idToken,
            fields = fields,
            timeFields = listOf("updatedAt"),
            updateMask = listOf("role", "disabled"),
        ).onSuccess {
            logAudit(keys, session, "USER_MODIFIED", "users/$targetUid", "$targetUid -> role=$role disabled=$disabled")
        }
    }

    suspend fun saveApiPool(
        context: Context,
        keys: CloudKeys,
        session: AdminSession,
        pool: ApiPoolConfig,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!keys.hasFirebase || session.isTestMode) {
            context.getSharedPreferences(TEST_PREFS, Context.MODE_PRIVATE).edit()
                .putString("api_pool", json.encodeToString(pool)).apply()
            addTestAudit(context, session.email, "API_POOL_UPDATED", "Active slot #${pool.activeSlot + 1} · auto=${pool.autoFailover}")
            return@withContext Result.success(Unit)
        }
        val slotLabels = buildJsonObject {
            pool.slots.forEach { put("slot_${it.index}", strVal(it.label.take(75))) }
        }
        val slotEndpoints = buildJsonObject {
            pool.slots.forEach { put("slot_${it.index}", strVal(it.endpoint.trim().take(500))) }
        }
        val slotKeys = buildJsonObject {
            pool.slots.forEach { put("slot_${it.index}", strVal(it.key.trim().take(250))) }
        }
        val slotStatus = buildJsonObject {
            pool.slots.forEach {
                val st = if (it.status in setOf("active", "standby", "failed")) it.status else "standby"
                put("slot_${it.index}", strVal(st))
            }
        }
        val fields = buildJsonObject {
            put("enabled", boolVal(true))
            put("activeSlot", intVal(pool.activeSlot.coerceIn(0, 4)))
            put("autoFailover", boolVal(pool.autoFailover))
            put("slotLabels", buildJsonObject { put("mapValue", buildJsonObject { put("fields", slotLabels) }) })
            put("slotEndpoints", buildJsonObject { put("mapValue", buildJsonObject { put("fields", slotEndpoints) }) })
            put("slotKeys", buildJsonObject { put("mapValue", buildJsonObject { put("fields", slotKeys) }) })
            put("slotStatus", buildJsonObject { put("mapValue", buildJsonObject { put("fields", slotStatus) }) })
            put("updatedBy", strVal(session.uid))
            put("updatedByEmail", strVal(session.email))
        }
        fsCommitWithServerTime(keys.firebaseProjectId, "app_config/api_pool", session.idToken, fields, listOf("updatedAt"))
            .onSuccess {
                logAudit(keys, session, "API_POOL_UPDATED", "app_config/api_pool", "Active slot #${pool.activeSlot + 1}")
            }
    }

    suspend fun clearApiAlert(
        context: Context,
        keys: CloudKeys,
        session: AdminSession,
        slotId: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!keys.hasFirebase || session.isTestMode) {
            return@withContext Result.success(Unit)
        }
        runCatching {
            val req = Request.Builder()
                .url("${fsBase(keys.firebaseProjectId)}/api_health/$slotId")
                .header("Authorization", "Bearer ${session.idToken}")
                .delete()
                .build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful && res.code != 404) {
                    throw IllegalStateException("Clear alert failed (HTTP ${res.code})")
                }
            }
        }
    }

    suspend fun saveWrappedOverride(
        context: Context,
        keys: CloudKeys,
        session: AdminSession,
        ov: WrappedOverride,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!keys.hasFirebase || session.isTestMode) {
            addTestAudit(context, session.email, "WRAPPED_OVERRIDE", "${ov.uid} (${ov.year}): ${ov.title}")
            return@withContext Result.success(Unit)
        }
        val trackArr = ov.featuredTrackIds.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(20)
        val fields = buildJsonObject {
            put("year", strVal(ov.year.take(8)))
            put("title", strVal(ov.title.take(115)))
            put("subtitle", strVal(ov.subtitle.take(230)))
            put("customMessage", strVal(ov.customMessage.take(490)))
            put("bannerUrl", strVal(ov.bannerUrl.trim().take(500)))
            put(
                "featuredTrackIds",
                buildJsonObject {
                    put("arrayValue", buildJsonObject { put("values", buildJsonArray { trackArr.forEach { add(strVal(it.take(64))) } }) })
                },
            )
        }
        fsCommitWithServerTime(keys.firebaseProjectId, "wrapped_overrides/${ov.uid}", session.idToken, fields, listOf("updatedAt"))
            .onSuccess {
                logAudit(keys, session, "WRAPPED_OVERRIDE", "wrapped_overrides/${ov.uid}", "${ov.year} · ${ov.title.take(40)}")
            }
    }

    suspend fun uploadToCloudinary(
        keys: CloudKeys,
        bytes: ByteArray,
        fileName: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!keys.hasCloudinary) {
            return@withContext Result.failure(
                IllegalStateException("Add Cloudinary Cloud Name & Unsigned Upload Preset in Users & Keys first."),
            )
        }
        runCatching {
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("upload_preset", keys.cloudinaryUploadPreset)
                .addFormDataPart("folder", "pulseml_admin")
                .addFormDataPart("file", fileName, bytes.toRequestBody("image/*".toMediaType()))
                .build()
            val req = Request.Builder()
                .url("https://api.cloudinary.com/v1_1/${keys.cloudinaryCloudName}/image/upload")
                .post(body)
                .build()
            http.newCall(req).execute().use { res ->
                val raw = res.body.string()
                if (!res.isSuccessful) throw IllegalStateException("Cloudinary upload failed (HTTP ${res.code})")
                val obj = json.parseToJsonElement(raw).jsonObject
                obj["secure_url"]?.jsonPrimitive?.contentOrNull
                    ?: throw IllegalStateException("Missing secure_url from Cloudinary")
            }
        }
    }

    private fun logAudit(
        keys: CloudKeys,
        session: AdminSession,
        action: String,
        targetPath: String,
        summary: String,
    ) {
        val id = "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
        val fields = buildJsonObject {
            put("actorUid", strVal(session.uid))
            put("actorEmail", strVal(session.email))
            put("actorRole", strVal(session.role))
            put("action", strVal(action))
            put("targetPath", strVal(targetPath))
            put("summary", strVal(summary.take(490)))
        }
        fsCommitWithServerTime(
            projectId = keys.firebaseProjectId,
            docPath = "audit_logs/$id",
            idToken = session.idToken,
            fields = fields,
            timeFields = listOf("createdAt"),
            createOnly = true,
        )
    }

    private fun fsGet(projectId: String, docPath: String, idToken: String): JsonObject? {
        return runCatching {
            val req = Request.Builder()
                .url("${fsBase(projectId)}/$docPath")
                .header("Authorization", "Bearer $idToken")
                .get()
                .build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                json.parseToJsonElement(res.body.string()).jsonObject["fields"]?.jsonObject
            }
        }.getOrNull()
    }

    private fun fsList(projectId: String, collection: String, idToken: String): List<JsonObject> {
        return runCatching {
            val req = Request.Builder()
                .url("${fsBase(projectId)}/$collection?pageSize=100")
                .header("Authorization", "Bearer $idToken")
                .get()
                .build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use emptyList()
                val arr: JsonArray = json.parseToJsonElement(res.body.string()).jsonObject["documents"]?.jsonArray
                    ?: return@use emptyList()
                arr.mapNotNull { it as? JsonObject }
            }
        }.getOrDefault(emptyList())
    }

    private fun fsCommitWithServerTime(
        projectId: String,
        docPath: String,
        idToken: String,
        fields: JsonObject,
        timeFields: List<String>,
        updateMask: List<String>? = null,
        createOnly: Boolean = false,
    ): Result<Unit> = runCatching {
        val docName = fsDocName(projectId, docPath)
        val payload = buildJsonObject {
            put(
                "writes",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put(
                                "update",
                                buildJsonObject {
                                    put("name", docName)
                                    put("fields", fields)
                                },
                            )
                            if (updateMask != null) {
                                put(
                                    "updateMask",
                                    buildJsonObject {
                                        put("fieldPaths", buildJsonArray { updateMask.forEach { add(JsonPrimitive(it)) } })
                                    },
                                )
                            }
                            if (createOnly) {
                                put("currentDocument", buildJsonObject { put("exists", false) })
                            }
                            put(
                                "updateTransforms",
                                buildJsonArray {
                                    timeFields.forEach { tf ->
                                        add(
                                            buildJsonObject {
                                                put("fieldPath", tf)
                                                put("setToServerValue", "REQUEST_TIME")
                                            },
                                        )
                                    }
                                },
                            )
                        },
                    )
                },
            )
        }.toString()

        val req = Request.Builder()
            .url(fsCommitUrl(projectId))
            .header("Authorization", "Bearer $idToken")
            .post(payload.toRequestBody(jsonType))
            .build()
        http.newCall(req).execute().use { res ->
            if (!res.isSuccessful) {
                throw IllegalStateException("Firestore write failed (HTTP ${res.code}): ${res.body.string().take(180)}")
            }
        }
    }

    private fun strVal(v: String) = buildJsonObject { put("stringValue", v) }
    private fun boolVal(v: Boolean) = buildJsonObject { put("booleanValue", v) }
    private fun intVal(v: Int) = buildJsonObject { put("integerValue", v.toString()) }

    private fun JsonObject.str(k: String): String? =
        this[k]?.jsonObject?.get("stringValue")?.jsonPrimitive?.contentOrNull

    private fun JsonObject.ts(k: String): String? =
        this[k]?.jsonObject?.get("timestampValue")?.jsonPrimitive?.contentOrNull

    private fun JsonObject.bool(k: String): Boolean? =
        this[k]?.jsonObject?.get("booleanValue")?.jsonPrimitive?.booleanOrNull

    private fun JsonObject.lng(k: String): Long? =
        this[k]?.jsonObject?.get("integerValue")?.jsonPrimitive?.longOrNull
            ?: this[k]?.jsonObject?.get("doubleValue")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.toLong()

    private fun JsonObject.mapFields(k: String): JsonObject? =
        this[k]?.jsonObject?.get("mapValue")?.jsonObject?.get("fields")?.jsonObject

    private fun JsonObject.mapStr(k: String): Map<String, String> {
        val fields = mapFields(k) ?: return emptyMap()
        return fields.entries.mapNotNull { (key, el: JsonElement) ->
            val v = el.jsonObject["stringValue"]?.jsonPrimitive?.contentOrNull
            if (v != null) key to v else null
        }.toMap()
    }

    private fun JsonObject.mapLong(k: String): Map<String, Long> {
        val fields = mapFields(k) ?: return emptyMap()
        return fields.entries.mapNotNull { (key, el: JsonElement) ->
            val n = el.jsonObject["integerValue"]?.jsonPrimitive?.longOrNull
                ?: el.jsonObject["integerValue"]?.jsonPrimitive?.intOrNull?.toLong()
            if (n != null) key to n else null
        }.toMap()
    }

    private fun loadTestState(context: Context): AdminDashboardState {
        val p = context.getSharedPreferences(TEST_PREFS, Context.MODE_PRIVATE)
        val update = p.getString("update", null)?.let { runCatching { json.decodeFromString<AppUpdateConfig>(it) }.getOrNull() }
            ?: AppUpdateConfig(
                latestVersion = "1.12",
                latestBuild = 48,
                downloadUrl = "https://music.loganathanm.in/IsaiML.apk",
                releaseNotes = "• Exact Liquid Glass UI & Word-Synced Lyrics\n• 3D Flip Isai ML ID Login + OTP + Google Picker\n• Built-in Zero-Key YouTube Music",
                isPublished = false,
            )
        val festival = p.getString("festival", null)?.let { runCatching { json.decodeFromString<FestivalConfig>(it) }.getOrNull() }
            ?: FestivalConfig(type = "pongal", bannerTitle = "Isai ML Pongal Harvest", bannerSubtitle = "Warm festive sunburst doodle ready to push!")
        val remote = p.getString("remote", null)?.let { runCatching { json.decodeFromString<RemoteConfig>(it) }.getOrNull() }
            ?: RemoteConfig()
        val apiPool = p.getString("api_pool", null)?.let { runCatching { json.decodeFromString<ApiPoolConfig>(it) }.getOrNull() }
            ?: ApiPoolConfig()
        val users = p.getString("users", null)?.let { runCatching { json.decodeFromString<List<UserRecord>>(it) }.getOrNull() }
            ?: listOf(
                UserRecord("DOYb4r6E9bVwa4Ve4S1g0I0sTB62", "Lokesh M", "lokesh152005@gmail.com", "superadmin", false, "1.12", "android", 142),
                UserRecord("5yhp1U1ODVPQBEpyNDUGDjt0jmT2", "Loganathan M", "loganathan082008@gmail.com", "superadmin", false, "1.12", "android", 128),
                UserRecord("demo_u1", "Karthik S", "karthik.demo@gmail.com", "user", false, "1.12", "android", 68),
                UserRecord("demo_u2", "Divya R", "divya.demo@gmail.com", "user", false, "1.11", "android", 54),
            )
        val logs = p.getString("logs", null)?.let { runCatching { json.decodeFromString<List<AuditEntry>>(it) }.getOrNull() }
            ?: listOf(
                AuditEntry("1", "APP_INIT", "Testing Mode initialized (sample preview data)", "lokesh152005@gmail.com", timeFmt.format(Date())),
            )
        return AdminDashboardState(
            analytics = AnalyticsSummary(
                totalDownloads = 482,
                totalPlays = 14920,
                activeListenersNow = 19,
                registeredUsers = users.size.toLong(),
                versionCounts = mapOf("v1.12" to 342L, "v1.11" to 96L, "v1.10" to 44L),
            ),
            update = update,
            festival = festival,
            remote = remote,
            apiPool = apiPool,
            users = users,
            auditLogs = logs,
            isLiveCloud = false,
            syncStatus = "Testing Mode · Paste Firebase Keys",
        )
    }

    private fun saveTestUpdate(context: Context, cfg: AppUpdateConfig) =
        context.getSharedPreferences(TEST_PREFS, Context.MODE_PRIVATE).edit().putString("update", json.encodeToString(cfg)).apply()

    private fun saveTestFestival(context: Context, cfg: FestivalConfig) =
        context.getSharedPreferences(TEST_PREFS, Context.MODE_PRIVATE).edit().putString("festival", json.encodeToString(cfg)).apply()

    private fun saveTestRemote(context: Context, cfg: RemoteConfig) =
        context.getSharedPreferences(TEST_PREFS, Context.MODE_PRIVATE).edit().putString("remote", json.encodeToString(cfg)).apply()

    private fun addTestAudit(context: Context, email: String, action: String, detail: String) {
        val p = context.getSharedPreferences(TEST_PREFS, Context.MODE_PRIVATE)
        val existing = p.getString("logs", null)?.let { runCatching { json.decodeFromString<List<AuditEntry>>(it) }.getOrNull() } ?: emptyList()
        val entry = AuditEntry("${System.currentTimeMillis()}", action, detail, email, timeFmt.format(Date()))
        p.edit().putString("logs", json.encodeToString((listOf(entry) + existing).take(20))).apply()
    }
}
