package com.example.security

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle

enum class BiometricStatus {
    AVAILABLE,
    NOT_ENROLLED,
    HW_UNAVAILABLE,
    UNSUPPORTED
}

data class BiometricCapabilities(
    val status: BiometricStatus,
    val hasFingerprint: Boolean,
    val hasFace: Boolean,
    val hasIris: Boolean,
    val allowedAuthenticators: Int
) {
    val isAvailable: Boolean get() = status == BiometricStatus.AVAILABLE
    val hasAnyHardware: Boolean get() = hasFingerprint || hasFace || hasIris || status != BiometricStatus.UNSUPPORTED
}

object BiometricHelper {

    private const val STRONG_AND_WEAK =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK

    fun findFragmentActivity(context: Context): FragmentActivity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is FragmentActivity) return current
            current = current.baseContext
        }
        return current as? FragmentActivity
    }

    fun getCapabilities(context: Context): BiometricCapabilities {
        val pm = runCatching { context.packageManager }.getOrNull()
        val hasFingerprint = pm?.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT) == true
        val hasFace = pm?.hasSystemFeature(PackageManager.FEATURE_FACE) == true
        val hasIris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            pm?.hasSystemFeature(PackageManager.FEATURE_IRIS) == true
        } else {
            false
        }

        return try {
            val manager = BiometricManager.from(context)
            val combined = runCatching { manager.canAuthenticate(STRONG_AND_WEAK) }.getOrNull()
            when (combined) {
                BiometricManager.BIOMETRIC_SUCCESS -> {
                    BiometricCapabilities(
                        status = BiometricStatus.AVAILABLE,
                        hasFingerprint = hasFingerprint,
                        hasFace = hasFace,
                        hasIris = hasIris,
                        allowedAuthenticators = STRONG_AND_WEAK
                    )
                }
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                    // Check if weak-only or strong-only has an enrolled modality
                    val weak = runCatching { manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) }.getOrNull()
                    val strong = runCatching { manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) }.getOrNull()
                    when {
                        weak == BiometricManager.BIOMETRIC_SUCCESS -> BiometricCapabilities(
                            status = BiometricStatus.AVAILABLE,
                            hasFingerprint = hasFingerprint,
                            hasFace = hasFace,
                            hasIris = hasIris,
                            allowedAuthenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK
                        )
                        strong == BiometricManager.BIOMETRIC_SUCCESS -> BiometricCapabilities(
                            status = BiometricStatus.AVAILABLE,
                            hasFingerprint = hasFingerprint,
                            hasFace = hasFace,
                            hasIris = hasIris,
                            allowedAuthenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG
                        )
                        else -> BiometricCapabilities(
                            status = BiometricStatus.NOT_ENROLLED,
                            hasFingerprint = hasFingerprint,
                            hasFace = hasFace,
                            hasIris = hasIris,
                            allowedAuthenticators = STRONG_AND_WEAK
                        )
                    }
                }
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE,
                BiometricManager.BIOMETRIC_STATUS_UNKNOWN -> {
                    // Fallback check on weak-only (some OEMs only accept BIOMETRIC_WEAK for Face Unlock)
                    val weak = runCatching { manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) }.getOrNull()
                    when (weak) {
                        BiometricManager.BIOMETRIC_SUCCESS -> BiometricCapabilities(
                            status = BiometricStatus.AVAILABLE,
                            hasFingerprint = hasFingerprint,
                            hasFace = hasFace,
                            hasIris = hasIris,
                            allowedAuthenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK
                        )
                        BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricCapabilities(
                            status = BiometricStatus.NOT_ENROLLED,
                            hasFingerprint = hasFingerprint,
                            hasFace = hasFace,
                            hasIris = hasIris,
                            allowedAuthenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK
                        )
                        else -> BiometricCapabilities(
                            status = BiometricStatus.HW_UNAVAILABLE,
                            hasFingerprint = hasFingerprint,
                            hasFace = hasFace,
                            hasIris = hasIris,
                            allowedAuthenticators = STRONG_AND_WEAK
                        )
                    }
                }
                else -> {
                    val weak = runCatching { manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) }.getOrNull()
                    if (weak == BiometricManager.BIOMETRIC_SUCCESS) {
                        BiometricCapabilities(
                            status = BiometricStatus.AVAILABLE,
                            hasFingerprint = hasFingerprint,
                            hasFace = hasFace,
                            hasIris = hasIris,
                            allowedAuthenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK
                        )
                    } else if (weak == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) {
                        BiometricCapabilities(
                            status = BiometricStatus.NOT_ENROLLED,
                            hasFingerprint = hasFingerprint,
                            hasFace = hasFace,
                            hasIris = hasIris,
                            allowedAuthenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK
                        )
                    } else {
                        BiometricCapabilities(
                            status = BiometricStatus.UNSUPPORTED,
                            hasFingerprint = hasFingerprint,
                            hasFace = hasFace,
                            hasIris = hasIris,
                            allowedAuthenticators = STRONG_AND_WEAK
                        )
                    }
                }
            }
        } catch (_: Throwable) {
            BiometricCapabilities(
                status = BiometricStatus.UNSUPPORTED,
                hasFingerprint = hasFingerprint,
                hasFace = hasFace,
                hasIris = hasIris,
                allowedAuthenticators = STRONG_AND_WEAK
            )
        }
    }

    fun canAuthenticate(context: Context): Boolean = getCapabilities(context).isAvailable

    fun openBiometricEnrollSettings(context: Context): Boolean {
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(
                    Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                        putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED, STRONG_AND_WEAK)
                    }
                )
            }
            add(Intent(Settings.ACTION_SECURITY_SETTINGS))
            add(Intent(Settings.ACTION_SETTINGS))
        }
        for (intent in candidates) {
            if (context !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val started = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (started) return true
        }
        return false
    }

    fun showPrompt(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        negativeButtonText: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (activity.isFinishing || activity.isDestroyed) return
        if (!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        val fmUnavailable = runCatching {
            activity.supportFragmentManager.isDestroyed || activity.supportFragmentManager.isStateSaved
        }.getOrDefault(true)
        if (fmUnavailable) return
        try {
            val caps = getCapabilities(activity)
            val authenticators = if (caps.isAvailable) caps.allowedAuthenticators else STRONG_AND_WEAK
            val executor = ContextCompat.getMainExecutor(activity)
            val prompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        super.onAuthenticationSucceeded(result)
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        super.onAuthenticationError(errorCode, errString)
                        if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                            errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                            errorCode != BiometricPrompt.ERROR_CANCELED
                        ) {
                            onError(errString.toString())
                        }
                    }
                }
            )

            val safeTitle = title.ifBlank { "Unlock" }
            val safeNegative = negativeButtonText.ifBlank { "Use PIN" }
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(safeTitle)
                .setSubtitle(subtitle)
                .setNegativeButtonText(safeNegative)
                .setConfirmationRequired(false)
                .setAllowedAuthenticators(authenticators)
                .build()

            prompt.authenticate(info)
        } catch (t: Throwable) {
            onError(t.message ?: "Biometric unavailable")
        }
    }
}
