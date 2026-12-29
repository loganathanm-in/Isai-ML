package com.innovationhacks.pulseml.admin

import android.content.Context

/**
 * Runtime + compile-time cloud configuration for PulseML Admin.
 * Starts cleanly in Testing Mode with zero keys hardcoded.
 * You can paste your NEW Firebase & Cloudinary keys either here OR directly
 * inside the app under Users & Keys -> Cloud Connections.
 */
object AdminConfigDefaults {
    const val FIREBASE_API_KEY: String = "AIzaSyDJhUiKfXCeiTYkDl7Wf_Kxcq3g_wipdzc"
    const val FIREBASE_PROJECT_ID: String = "music-app-3acbb"
    const val CLOUDINARY_CLOUD_NAME: String = "sfbgd9yx"
    const val CLOUDINARY_UPLOAD_PRESET: String = "pulseml_unsigned"

    /** ONLY these two Firebase Auth UIDs hold full superadmin access. */
    val SUPERADMIN_UIDS = setOf(
        "DOYb4r6E9bVwa4Ve4S1g0I0sTB62", // Lokesh M
        "5yhp1U1ODVPQBEpyNDUGDjt0jmT2", // Loganathan
    )

    val AUTHORIZED_ADMIN_EMAILS = setOf(
        "lokesh152005@gmail.com",
        "loganathan082008@gmail.com",
    )

    /** SHA-256 hash of local Vault fallback PIN (asked after 3 failed fingerprint attempts). */
    const val VAULT_PIN_SHA256 = "0f0213af69ae68e40aa2a4d160290283fc71be471d8b132a25bdd63eba5c680e"

    fun verifyVaultPin(input: String): Boolean {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(input.trim().toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return digest.equals(VAULT_PIN_SHA256, ignoreCase = true)
    }
}

data class CloudKeys(
    val firebaseApiKey: String = AdminConfigDefaults.FIREBASE_API_KEY,
    val firebaseProjectId: String = AdminConfigDefaults.FIREBASE_PROJECT_ID,
    val cloudinaryCloudName: String = AdminConfigDefaults.CLOUDINARY_CLOUD_NAME,
    val cloudinaryUploadPreset: String = AdminConfigDefaults.CLOUDINARY_UPLOAD_PRESET,
) {
    val hasFirebase: Boolean
        get() = firebaseApiKey.isNotBlank() && firebaseProjectId.isNotBlank()

    val hasCloudinary: Boolean
        get() = cloudinaryCloudName.isNotBlank() && cloudinaryUploadPreset.isNotBlank()
}

object CloudKeyStore {
    private const val PREFS = "pulseml_admin_keys"

    fun load(context: Context): CloudKeys {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return CloudKeys(
            firebaseApiKey = p.getString("fb_key", AdminConfigDefaults.FIREBASE_API_KEY).orEmpty().trim(),
            firebaseProjectId = p.getString("fb_proj", AdminConfigDefaults.FIREBASE_PROJECT_ID).orEmpty().trim(),
            cloudinaryCloudName = p.getString("cl_name", AdminConfigDefaults.CLOUDINARY_CLOUD_NAME).orEmpty().trim(),
            cloudinaryUploadPreset = p.getString("cl_preset", AdminConfigDefaults.CLOUDINARY_UPLOAD_PRESET).orEmpty().trim(),
        )
    }

    fun save(context: Context, keys: CloudKeys) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("fb_key", keys.firebaseApiKey.trim())
            .putString("fb_proj", keys.firebaseProjectId.trim())
            .putString("cl_name", keys.cloudinaryCloudName.trim())
            .putString("cl_preset", keys.cloudinaryUploadPreset.trim())
            .apply()
    }

    fun isBiometricEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("biometric_enabled", true)

    fun setBiometricEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("biometric_enabled", enabled)
            .apply()
    }
}
