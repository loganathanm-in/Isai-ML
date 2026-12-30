package com.music.bitchord.data

import android.content.Context
import android.os.Build
import com.music.bitchord.BuildConfig
import com.music.bitchord.auth.PulseMLAuthConfig
import com.music.bitchord.auth.PulseMLAuthStore
import com.music.bitchord.auth.PulseMLUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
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
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class RemoteUpdateNotice(
    val enabled: Boolean = false,
    val latestVersion: String = "1.12",
    val latestVersionCode: Int = 48,
    val downloadUrl: String = "",
    val previousVersionUrl: String = "",
    val releaseNotes: String = "",
    val forceUpdate: Boolean = false,
) {
    fun isNewerThan(currentCode: Int): Boolean =
        enabled && latestVersionCode > currentCode && downloadUrl.isNotBlank()
}

data class RemoteFestivalState(
    val active: Boolean = false,
    val themeKey: String = "none",
    val festivalName: String = "",
    val bannerText: String = "",
    val particlesEnabled: Boolean = true,
    val showDoodle: Boolean = false,
    val logoUrl: String = "",
    val doodleUrl: String = "",
)

data class RemoteAnnouncementState(
    val enabled: Boolean = false,
    val message: String = "",
    val ctaUrl: String = "",
)

data class RemoteFlagsState(
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val partyServerUrl: String = "https://music.loganathanm.in",
    val emailJsServiceId: String = "",
    val previousVersionUrl: String = "",
    val replayWrappedEnabled: Boolean = false,
    val replayYear: String = "2026",
)

data class ApiFailoverSlot(
    val index: Int,
    val label: String,
    val endpoint: String,
    val key: String,
    val status: String,
)

data class WrappedOverrideState(
    val year: String = "2026",
    val title: String = "",
    val subtitle: String = "",
    val customMessage: String = "",
    val bannerUrl: String = "",
)

/**
 * Live real-time cloud bridge between Isai ML Admin and Isai ML user app
 * over Firebase Spark Free Plan (music-app-3acbb) using pure REST calls.
 */
object IsaiMLCloudSync {
    private const val PREFS = "isaiml_cloud"
    private const val KEY_INSTALL_ID = "install_id"
    private const val KEY_PREV_URL = "prev_version_url"
    private const val KEY_EMAILJS_SVC = "emailjs_service_id"
    private const val DOMAIN = "https://music.loganathanm.in"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun fsBase() =
        "https://firestore.googleapis.com/v1/projects/${PulseMLAuthConfig.FIREBASE_PROJECT_ID}/databases/(default)/documents"

    private fun fsCommitUrl() =
        "https://firestore.googleapis.com/v1/projects/${PulseMLAuthConfig.FIREBASE_PROJECT_ID}/databases/(default)/documents:commit"

    private fun fsDocName(path: String) =
        "projects/${PulseMLAuthConfig.FIREBASE_PROJECT_ID}/databases/(default)/documents/$path"

    private val _update = MutableStateFlow(RemoteUpdateNotice())
    val update: StateFlow<RemoteUpdateNotice> = _update.asStateFlow()

    private val _festival = MutableStateFlow(RemoteFestivalState())
    val festival: StateFlow<RemoteFestivalState> = _festival.asStateFlow()

    private val _announcement = MutableStateFlow(RemoteAnnouncementState())
    val announcement: StateFlow<RemoteAnnouncementState> = _announcement.asStateFlow()

    private val _flags = MutableStateFlow(RemoteFlagsState())
    val flags: StateFlow<RemoteFlagsState> = _flags.asStateFlow()

    private val _apiSlots = MutableStateFlow<List<ApiFailoverSlot>>(emptyList())
    val apiSlots: StateFlow<List<ApiFailoverSlot>> = _apiSlots.asStateFlow()

    private val _activeSlotIndex = MutableStateFlow(0)
    val activeSlotIndex: StateFlow<Int> = _activeSlotIndex.asStateFlow()

    private val _wrappedOverride = MutableStateFlow<WrappedOverrideState?>(null)
    val wrappedOverride: StateFlow<WrappedOverrideState?> = _wrappedOverride.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var anonUid: String = ""

    @Volatile
    private var anonIdToken: String = ""

    fun install(context: Context) {
        appContext = context.applicationContext
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cachedSvc = p.getString(KEY_EMAILJS_SVC, "").orEmpty()
        val cachedPrev = p.getString(KEY_PREV_URL, "").orEmpty()
        if (cachedSvc.isNotBlank() || cachedPrev.isNotBlank()) {
            _flags.value = _flags.value.copy(
                emailJsServiceId = cachedSvc,
                previousVersionUrl = cachedPrev,
            )
        }
        PulseMLAuthStore.load(context)
        refreshAsync(context.applicationContext, sendHeartbeat = true)
    }

    fun songShareUrl(videoId: String): String = "$DOMAIN/song/$videoId"

    fun cachedEmailJsServiceId(): String = _flags.value.emailJsServiceId

    fun activeBackupApiKey(): String? {
        val slots = _apiSlots.value
        val active = slots.firstOrNull { it.index == _activeSlotIndex.value && it.status != "failed" && it.key.isNotBlank() }
        return active?.key ?: slots.firstOrNull { it.status != "failed" && it.key.isNotBlank() }?.key
    }

    fun refreshAsync(context: Context, sendHeartbeat: Boolean = false) {
        scope.launch {
            runCatching {
                fetchPublicConfigs(context)
                ensureAuthToken()
                if (anonIdToken.isNotBlank()) {
                    fetchApiPool(anonIdToken)
                    fetchWrappedOverride(anonUid, anonIdToken)
                    if (sendHeartbeat) {
                        recordDeviceAndInstall(context, isPlaying = false)
                    }
                }
            }
        }
    }

    fun recordTrackPlay(context: Context, trackId: String, artist: String, title: String) {
        IsaiMLTaste.recordPlay(context, title = title, artist = artist)
        scope.launch {
            runCatching {
                ensureAuthToken()
                if (anonIdToken.isBlank()) return@runCatching
                val installId = getInstallId(context)
                val today = dayFmt.format(Date())
                val eventId = "play_${System.currentTimeMillis()}_${installId.take(6)}"
                val fields = buildJsonObject {
                    put("eventId", str(eventId))
                    put("uid", str(anonUid))
                    put("type", str("play"))
                    put("appVersion", str(BuildConfig.VERSION_NAME))
                    put("platform", str("android"))
                    put("installId", str(installId))
                    put("date", str(today))
                    put("trackId", str(trackId.take(60)))
                }
                commitServerTime("install_events/$eventId", anonIdToken, fields, listOf("createdAt"), createOnly = true)
            }
        }
    }

    fun syncUserProfile(context: Context, user: PulseMLUser) {
        scope.launch {
            runCatching {
                ensureAuthToken()
                val uid = anonUid.ifBlank { return@runCatching }
                val fields = buildJsonObject {
                    put("uid", str(uid))
                    put("name", str(user.name.take(75)))
                    put("email", str(user.email.take(150)))
                    put("role", str(if (uid in PulseMLAuthConfig.SUPERADMIN_UIDS) "superadmin" else "user"))
                    put("appVersion", str(BuildConfig.VERSION_NAME))
                    put("platform", str("android"))
                    put("authMethod", str(user.authMethod.take(16).let {
                        if (it in setOf("email", "google", "anonymous", "firebase", "otp")) it else "email"
                    }))
                    put("disabled", bool(false))
                    put("deviceModel", str("${Build.MANUFACTURER} ${Build.MODEL}".take(90)))
                }
                commitServerTime("users/$uid", anonIdToken, fields, listOf("createdAt", "lastActiveAt"))
            }
        }
    }

    /** Instant failover: moves to next healthy backup slot & pushes alert to Admin. */
    fun reportApiFailure(slotIndex: Int, errorCode: String, errorMessage: String) {
        val slots = _apiSlots.value.toMutableList()
        val pos = slots.indexOfFirst { it.index == slotIndex }
        if (pos >= 0) slots[pos] = slots[pos].copy(status = "failed")
        _apiSlots.value = slots
        val next = slots.firstOrNull { it.index != slotIndex && it.status != "failed" && (it.endpoint.isNotBlank() || it.key.isNotBlank()) }
        if (next != null) _activeSlotIndex.value = next.index

        scope.launch {
            runCatching {
                ensureAuthToken()
                if (anonIdToken.isBlank()) return@runCatching
                val safeIdx = slotIndex.coerceIn(0, 4)
                val fields = buildJsonObject {
                    put("slotId", str("slot_$safeIdx"))
                    put("status", str("failed"))
                    put("errorCode", str(errorCode.take(60)))
                    put("errorMessage", str(errorMessage.take(220)))
                    put("appVersion", str(BuildConfig.VERSION_NAME))
                    put("reportedByUid", str(anonUid))
                }
                commitServerTime("api_health/slot_$safeIdx", anonIdToken, fields, listOf("reportedAt"))
            }
        }
    }

    private fun fetchPublicConfigs(context: Context) {
        fsGetPublic("app_config/update")?.let { f ->
            _update.value = RemoteUpdateNotice(
                enabled = f.bool("enabled") ?: false,
                latestVersion = f.str("latestVersion") ?: BuildConfig.VERSION_NAME,
                latestVersionCode = f.lng("latestVersionCode")?.toInt() ?: BuildConfig.VERSION_CODE,
                downloadUrl = f.str("downloadUrl") ?: f.str("apkUrl").orEmpty(),
                previousVersionUrl = f.str("releaseUrl").orEmpty(),
                releaseNotes = f.str("releaseNotes").orEmpty(),
                forceUpdate = f.bool("forceUpdate") ?: false,
            )
            if (_update.value.previousVersionUrl.isNotBlank()) {
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY_PREV_URL, _update.value.previousVersionUrl).apply()
            }
        }
        fsGetPublic("app_config/festival")?.let { f ->
            _festival.value = RemoteFestivalState(
                active = f.bool("active") ?: f.bool("enabled") ?: false,
                themeKey = f.str("themeKey") ?: "none",
                festivalName = f.str("festivalName") ?: "",
                bannerText = f.str("bannerText") ?: "",
                particlesEnabled = f.bool("particlesEnabled") ?: true,
                showDoodle = f.bool("showDoodle") ?: false,
                logoUrl = f.str("logoUrl").orEmpty(),
                doodleUrl = f.str("doodleUrl").orEmpty(),
            )
        }
        fsGetPublic("app_config/announcement")?.let { f ->
            _announcement.value = RemoteAnnouncementState(
                enabled = f.bool("enabled") ?: f.bool("active") ?: false,
                message = f.str("message").orEmpty(),
                ctaUrl = f.str("ctaUrl").orEmpty(),
            )
        }
        fsGetPublic("app_config/remote")?.let { f ->
            val fl = f["flags"]?.jsonObject?.get("mapValue")?.jsonObject?.get("fields")?.jsonObject
            val svc = fl?.str("emailJsServiceId").orEmpty()
            val prev = fl?.str("previousVersionUrl").orEmpty().ifBlank { _update.value.previousVersionUrl }
            _flags.value = RemoteFlagsState(
                maintenanceMode = f.bool("maintenanceMode") ?: false,
                maintenanceMessage = f.str("maintenanceMessage").orEmpty(),
                partyServerUrl = f.str("partyServerUrl") ?: "https://music.loganathanm.in",
                emailJsServiceId = svc,
                previousVersionUrl = prev,
                replayWrappedEnabled = fl?.bool("replayWrappedEnabled") ?: false,
                replayYear = fl?.str("replayYear") ?: "2026",
            )
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_EMAILJS_SVC, svc)
                .putString(KEY_PREV_URL, prev)
                .apply()
        }
    }

    private fun fetchApiPool(token: String) {
        fsGetAuth("app_config/api_pool", token)?.let { f ->
            val labels = f.mapStr("slotLabels")
            val endpoints = f.mapStr("slotEndpoints")
            val keys = f.mapStr("slotKeys")
            val statuses = f.mapStr("slotStatus")
            val list = (0..4).mapNotNull { i ->
                val sk = "slot_$i"
                val ep = endpoints[sk].orEmpty()
                val k = keys[sk].orEmpty()
                if (ep.isBlank() && k.isBlank()) null
                else ApiFailoverSlot(
                    index = i,
                    label = labels[sk] ?: "Backup #${i + 1}",
                    endpoint = ep,
                    key = k,
                    status = statuses[sk] ?: "standby",
                )
            }
            _apiSlots.value = list
            _activeSlotIndex.value = f.lng("activeSlot")?.toInt()?.coerceIn(0, 4) ?: 0
        }
    }

    private fun fetchWrappedOverride(uid: String, token: String) {
        if (uid.isBlank()) return
        fsGetAuth("wrapped_overrides/$uid", token)?.let { f ->
            _wrappedOverride.value = WrappedOverrideState(
                year = f.str("year") ?: "2026",
                title = f.str("title").orEmpty(),
                subtitle = f.str("subtitle").orEmpty(),
                customMessage = f.str("customMessage").orEmpty(),
                bannerUrl = f.str("bannerUrl").orEmpty(),
            )
        }
    }

    private fun ensureAuthToken() {
        if (anonIdToken.isNotBlank() && anonUid.isNotBlank()) return
        val url = "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=${PulseMLAuthConfig.FIREBASE_API_KEY}"
        val req = Request.Builder().url(url).post("{\"returnSecureToken\":true}".toRequestBody(jsonType)).build()
        runCatching {
            Http.client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use
                val obj = json.parseToJsonElement(res.body.string()).jsonObject
                anonUid = obj["localId"]?.jsonPrimitive?.contentOrNull.orEmpty()
                anonIdToken = obj["idToken"]?.jsonPrimitive?.contentOrNull.orEmpty()
            }
        }
    }

    private fun recordDeviceAndInstall(context: Context, isPlaying: Boolean) {
        val installId = getInstallId(context)
        val today = dayFmt.format(Date())
        val devFields = buildJsonObject {
            put("uid", str(anonUid))
            put("installId", str(installId))
            put("appVersion", str(BuildConfig.VERSION_NAME))
            put("appVersionCode", integer(BuildConfig.VERSION_CODE))
            put("platform", str("android"))
            put("isPlaying", bool(isPlaying))
            put("deviceModel", str("${Build.MANUFACTURER} ${Build.MODEL}".take(90)))
            put("osVersion", str("Android ${Build.VERSION.RELEASE}"))
        }
        commitServerTime("devices/$installId", anonIdToken, devFields, listOf("lastSeenAt"))

        // Deterministic install event ID — duplicates automatically rejected by Firestore!
        val installEvt = "install_${installId}"
        val evFields = buildJsonObject {
            put("eventId", str(installEvt))
            put("uid", str(anonUid))
            put("type", str("install"))
            put("appVersion", str(BuildConfig.VERSION_NAME))
            put("platform", str("android"))
            put("installId", str(installId))
            put("date", str(today))
        }
        commitServerTime("install_events/$installEvt", anonIdToken, evFields, listOf("createdAt"), createOnly = true)

        val verEvt = "active_${today}_$installId"
        val actFields = buildJsonObject {
            put("eventId", str(verEvt))
            put("uid", str(anonUid))
            put("type", str("active_ping"))
            put("appVersion", str(BuildConfig.VERSION_NAME))
            put("platform", str("android"))
            put("installId", str(installId))
            put("date", str(today))
        }
        commitServerTime("install_events/$verEvt", anonIdToken, actFields, listOf("createdAt"), createOnly = true)
    }

    private fun getInstallId(context: Context): String {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        p.getString(KEY_INSTALL_ID, null)?.let { return it }
        val fresh = "isai_${UUID.randomUUID().toString().replace("-", "").take(20)}"
        p.edit().putString(KEY_INSTALL_ID, fresh).apply()
        return fresh
    }

    private fun fsGetPublic(path: String): JsonObject? = runCatching {
        val req = Request.Builder().url("${fsBase()}/$path").get().build()
        Http.client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return@use null
            json.parseToJsonElement(res.body.string()).jsonObject["fields"]?.jsonObject
        }
    }.getOrNull()

    private fun fsGetAuth(path: String, token: String): JsonObject? = runCatching {
        val req = Request.Builder().url("${fsBase()}/$path").header("Authorization", "Bearer $token").get().build()
        Http.client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return@use null
            json.parseToJsonElement(res.body.string()).jsonObject["fields"]?.jsonObject
        }
    }.getOrNull()

    private fun commitServerTime(
        docPath: String,
        token: String,
        fields: JsonObject,
        timeFields: List<String>,
        createOnly: Boolean = false,
    ) {
        val payload = buildJsonObject {
            put(
                "writes",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("update", buildJsonObject { put("name", fsDocName(docPath)); put("fields", fields) })
                            if (createOnly) put("currentDocument", buildJsonObject { put("exists", false) })
                            put(
                                "updateTransforms",
                                buildJsonArray {
                                    timeFields.forEach { tf ->
                                        add(buildJsonObject { put("fieldPath", tf); put("setToServerValue", "REQUEST_TIME") })
                                    }
                                },
                            )
                        },
                    )
                },
            )
        }.toString()
        val req = Request.Builder().url(fsCommitUrl()).header("Authorization", "Bearer $token").post(payload.toRequestBody(jsonType)).build()
        runCatching { Http.client.newCall(req).execute().use {} }
    }

    private fun str(v: String) = buildJsonObject { put("stringValue", v) }
    private fun bool(v: Boolean) = buildJsonObject { put("booleanValue", v) }
    private fun integer(v: Int) = buildJsonObject { put("integerValue", v.toString()) }

    private fun JsonObject.str(k: String): String? = this[k]?.jsonObject?.get("stringValue")?.jsonPrimitive?.contentOrNull
    private fun JsonObject.bool(k: String): Boolean? = this[k]?.jsonObject?.get("booleanValue")?.jsonPrimitive?.booleanOrNull
    private fun JsonObject.lng(k: String): Long? =
        this[k]?.jsonObject?.get("integerValue")?.jsonPrimitive?.longOrNull
            ?: this[k]?.jsonObject?.get("doubleValue")?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.toLong()
    private fun JsonObject.mapStr(k: String): Map<String, String> {
        val fields = this[k]?.jsonObject?.get("mapValue")?.jsonObject?.get("fields")?.jsonObject ?: return emptyMap()
        return fields.entries.mapNotNull { (key, el) ->
            el.jsonObject["stringValue"]?.jsonPrimitive?.contentOrNull?.let { key to it }
        }.toMap()
    }
}
