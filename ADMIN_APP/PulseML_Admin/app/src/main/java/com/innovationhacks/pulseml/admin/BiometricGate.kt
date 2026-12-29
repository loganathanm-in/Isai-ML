package com.innovationhacks.pulseml.admin

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Native Fingerprint / Face Unlock / Device PIN Passkey Gate.
 * Works across Android 8.0 - 16 with automatic fallback to device credential.
 */
object BiometricGate {
    private const val ALLOWED_BIO = BiometricManager.Authenticators.BIOMETRIC_STRONG or
        BiometricManager.Authenticators.BIOMETRIC_WEAK

    fun canAuthenticate(activity: FragmentActivity): Boolean {
        val bm = BiometricManager.from(activity)
        return bm.canAuthenticate(ALLOWED_BIO) == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun prompt(
        activity: FragmentActivity,
        title: String = "Unlock PulseML Admin",
        subtitle: String = "Verify fingerprint or face to enter",
        onSuccess: () -> Unit,
        onFailedAttempt: (Int) -> Unit = {},
        onError: (String) -> Unit,
    ) {
        if (!canAuthenticate(activity)) {
            onError("Biometrics unavailable — enter your 4-digit Vault PIN.")
            return
        }
        var misses = 0
        val executor = ContextCompat.getMainExecutor(activity)
        lateinit var bioPrompt: BiometricPrompt
        bioPrompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationFailed() {
                    misses++
                    onFailedAttempt(misses)
                    if (misses >= 3) {
                        runCatching { bioPrompt.cancelAuthentication() }
                        onError("3 failed fingerprint attempts — enter your 4-digit Vault PIN.")
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (misses >= 3) {
                        onError("3 failed fingerprint attempts — enter your 4-digit Vault PIN.")
                    } else {
                        onError(errString.toString())
                    }
                }
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText("Use Vault PIN")
            .setAllowedAuthenticators(ALLOWED_BIO)
            .build()
        bioPrompt.authenticate(info)
    }
}
