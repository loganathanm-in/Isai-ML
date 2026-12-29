package com.music.bitchord.auth

import android.content.Context
import com.music.bitchord.data.Http
import com.music.bitchord.data.IsaiMLCloudSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.SecureRandom

/**
 * Isai ML ID Configuration — pre-wired with live Firebase (music-app-3acbb),
 * EmailJS Template (template_on7qyf6), Public Key (4__VVmVwLLvBuFcMh), and
 * your strict 2-Superadmin UID allowlist.
 * Note: emailJsServiceId can be set live from Isai ML Admin without rebuilding!
 */
object PulseMLAuthConfig {
    const val FIREBASE_API_KEY: String = "AIzaSyDJhUiKfXCeiTYkDl7Wf_Kxcq3g_wipdzc"
    const val FIREBASE_PROJECT_ID: String = "music-app-3acbb"

    // Safe client-side EmailJS keys (NEVER embed Private Key in mobile apps!)
    const val EMAILJS_SERVICE_ID: String = ""
    const val EMAILJS_TEMPLATE_ID: String = "template_on7qyf6"
    const val EMAILJS_PUBLIC_KEY: String = "4__VVmVwLLvBuFcMh"

    val SUPERADMIN_UIDS = setOf(
        "DOYb4r6E9bVwa4Ve4S1g0I0sTB62",
        "5yhp1U1ODVPQBEpyNDUGDjt0jmT2",
    )

    val ADMIN_EMAILS = setOf(
        "lokesh152005@gmail.com",
        "loganathan082008@gmail.com",
    )

    val hasFirebase: Boolean
        get() = FIREBASE_API_KEY.isNotBlank() && FIREBASE_PROJECT_ID.isNotBlank()

    fun effectiveServiceId(): String =
        EMAILJS_SERVICE_ID.ifBlank { IsaiMLCloudSync.cachedEmailJsServiceId() }.trim()

    val hasLiveEmailOtp: Boolean
        get() = effectiveServiceId().isNotBlank() &&
            EMAILJS_TEMPLATE_ID.isNotBlank() &&
            EMAILJS_PUBLIC_KEY.isNotBlank()

    fun isAdminEmail(email: String?): Boolean =
        email?.trim()?.lowercase()?.let { it in ADMIN_EMAILS } == true
}

@Serializable
data class PulseMLUser(
    val uid: String,
    val name: String,
    val email: String,
    val role: String = "user",
    val verified: Boolean = true,
    val authMethod: String = "email",
) {
    val isAdmin: Boolean get() = role == "admin" || role == "superadmin"
}

data class PulseMLAuthResult(
    val ok: Boolean,
    val user: PulseMLUser? = null,
    val error: String? = null,
)

data class PulseMLOtpResult(
    val ok: Boolean,
    val testCodeHint: String? = null,
    val error: String? = null,
)

object PulseMLAuthStore {
    private const val PREFS = "pulseml_account"
    private const val KEY_USER = "user_json"
    private val json = Json { ignoreUnknownKeys = true }

    private val _currentUser = MutableStateFlow<PulseMLUser?>(null)
    val currentUser: StateFlow<PulseMLUser?> = _currentUser.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        loaded = true
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_USER, null)
        if (!raw.isNullOrBlank()) {
            _currentUser.value = runCatching { json.decodeFromString<PulseMLUser>(raw) }.getOrNull()
        }
    }

    fun save(context: Context, user: PulseMLUser?) {
        loaded = true
        _currentUser.value = user
        val ed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (user == null) ed.remove(KEY_USER) else ed.putString(KEY_USER, json.encodeToString(user))
        ed.apply()
        if (user != null) {
            IsaiMLCloudSync.syncUserProfile(context, user)
        }
    }
}

object PulseMLAuthService {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val json = Json { ignoreUnknownKeys = true }
    private val rng = SecureRandom()

    fun generateSixDigitOtp(): String = (100000 + rng.nextInt(900000)).toString()

    suspend fun authenticateEmail(
        isSignUp: Boolean,
        email: String,
        password: String,
        fullName: String = "",
    ): PulseMLAuthResult = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim().lowercase()
        val displayName = fullName.trim().ifBlank {
            cleanEmail.substringBefore('@').replaceFirstChar { it.uppercase() }
        }

        if (!PulseMLAuthConfig.hasFirebase) {
            return@withContext PulseMLAuthResult(
                ok = true,
                user = PulseMLUser(
                    uid = "isai_${cleanEmail.hashCode().toUInt().toString(16)}",
                    name = displayName,
                    email = cleanEmail,
                    role = "user",
                    verified = true,
                    authMethod = "email",
                ),
            )
        }

        val endpoint = if (isSignUp) {
            "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=${PulseMLAuthConfig.FIREBASE_API_KEY}"
        } else {
            "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=${PulseMLAuthConfig.FIREBASE_API_KEY}"
        }
        val payload = buildJsonObject {
            put("email", cleanEmail)
            put("password", password)
            put("returnSecureToken", true)
        }.toString()

        runCatching {
            val req = Request.Builder().url(endpoint).post(payload.toRequestBody(jsonMedia)).build()
            Http.client.newCall(req).execute().use { res ->
                val body = res.body.string()
                val obj = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
                if (!res.isSuccessful) {
                    val msg = obj?.get("error")?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                        ?: "Authentication failed (HTTP ${res.code})"
                    return@use PulseMLAuthResult(ok = false, error = msg.replace('_', ' '))
                }
                val uid = obj?.get("localId")?.jsonPrimitive?.contentOrNull ?: "user"
                val role = if (uid in PulseMLAuthConfig.SUPERADMIN_UIDS) "superadmin" else "user"
                val fbName = obj?.get("displayName")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                PulseMLAuthResult(
                    ok = true,
                    user = PulseMLUser(
                        uid = uid,
                        name = fbName ?: displayName,
                        email = cleanEmail,
                        role = role,
                        verified = true,
                        authMethod = "firebase",
                    ),
                )
            }
        }.getOrElse {
            PulseMLAuthResult(ok = false, error = it.message ?: "Network error during sign-in")
        }
    }

    suspend fun sendEmailOtp(
        email: String,
        name: String,
        code: String,
    ): PulseMLOtpResult = withContext(Dispatchers.IO) {
        val serviceId = PulseMLAuthConfig.effectiveServiceId()
        if (serviceId.isBlank()) {
            // Graceful fallback until EmailJS Service ID is entered in Isai ML Admin
            return@withContext PulseMLOtpResult(ok = true, testCodeHint = code)
        }
        val payload = buildJsonObject {
            put("service_id", serviceId)
            put("template_id", PulseMLAuthConfig.EMAILJS_TEMPLATE_ID)
            put("user_id", PulseMLAuthConfig.EMAILJS_PUBLIC_KEY)
            put(
                "template_params",
                buildJsonObject {
                    put("to_email", email.trim())
                    put("email", email.trim())
                    put("to_name", name.trim().ifBlank { "Isai ML Listener" })
                    put("otp_code", code)
                    put("passcode", code)
                    put("app_name", "Isai ML")
                },
            )
        }.toString()

        runCatching {
            val req = Request.Builder()
                .url("https://api.emailjs.com/api/v1.0/email/send")
                .post(payload.toRequestBody(jsonMedia))
                .build()
            Http.client.newCall(req).execute().use { res ->
                if (res.isSuccessful) {
                    PulseMLOtpResult(ok = true)
                } else {
                    PulseMLOtpResult(ok = false, error = "Email OTP error (HTTP ${res.code})")
                }
            }
        }.getOrElse {
            PulseMLOtpResult(ok = false, error = it.message ?: "Could not send verification email")
        }
    }
}
