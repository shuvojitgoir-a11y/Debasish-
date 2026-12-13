package com.example.lockscreen

import android.app.Activity
import android.app.KeyguardManager
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.MainActivity
import com.example.controller.SecurityLogger
import com.example.data.SmartLockWallpaperStorage
import com.example.wallpaper.DgAiFingerprintWallpaperService
import com.example.wallpaper.FingerprintWallpaperConfig

sealed class UnlockFlowOutcome {
    data class AuthenticatedAndOpened(val message: String) : UnlockFlowOutcome()
    data class SystemLockPresented(val message: String) : UnlockFlowOutcome()
    data class FallbackNotice(val message: String) : UnlockFlowOutcome()
    data class FailedOrCancelled(val reason: String) : UnlockFlowOutcome()
}

/**
 * Genuine Android voice-wake & secure lock-screen coordinator.
 *
 * Security invariants:
 * - Never stores, reads, or intercepts user PIN, pattern, password, or biometric data
 * - Never simulates successful authentication
 * - Never bypasses or weakens Android keyguard security
 */
class VoiceLockAutomationManager(
    private val context: Context,
    private val storage: SmartLockWallpaperStorage,
    private val securityLogger: SecurityLogger
) {

    fun executeWakeAndUnlockFlow(
        activity: Activity?,
        config: FingerprintWallpaperConfig = storage.loadConfig(),
        onOutcome: (UnlockFlowOutcome) -> Unit
    ) {
        if (!config.voiceLockAutomationEnabled) {
            onOutcome(
                UnlockFlowOutcome.FallbackNotice(
                    "Voice Lock Automation is currently OFF. Enable it in DG AI Settings first."
                )
            )
            return
        }

        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager

        // 1. Wake screen using official PowerManager / Window flags if enabled & phone is powered ON
        if (config.wakeScreenByVoiceEnabled) {
            try {
                @Suppress("DEPRECATION")
                val wakeLock = pm?.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                    "${context.packageName}:ManualVoiceWake"
                )
                wakeLock?.acquire(3500L)
            } catch (_: Exception) {}

            (activity as? MainActivity)?.applyLockScreenMode(true)
        }

        if (config.openDgAiAfterUnlockEnabled) {
            storage.setPendingOpenDgAiAfterUnlock(true)
        }

        val isLocked = km?.isKeyguardLocked == true

        // 2. Attempt optional swipe-up gesture ONLY if enabled and device Accessibility permits it
        var swipeDispatched = false
        if (isLocked && config.swipeAutomationEnabled) {
            swipeDispatched = AartiLockAccessibilityService.dispatchSwipeUpIfAvailable()
        }

        // 3. Present Android's real PIN, Pattern, Password, or Fingerprint authentication screen
        if (km != null && km.isKeyguardLocked && activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                km.requestDismissKeyguard(
                    activity,
                    object : KeyguardManager.KeyguardDismissCallback() {
                        override fun onDismissSucceeded() {
                            securityLogger.logActionVerification(
                                actionName = "VOICE_UNLOCK_FLOW (KEYGUARD_DISMISS)",
                                verified = true,
                                evidence = "User completed Android lock-screen authentication"
                            )
                            val msg = if (config.openDgAiAfterUnlockEnabled) {
                                "Phone unlocked via system security. Opening DG AI."
                            } else {
                                "Phone unlocked via system security."
                            }
                            onOutcome(UnlockFlowOutcome.AuthenticatedAndOpened(msg))
                        }

                        override fun onDismissError() {
                            onOutcome(
                                UnlockFlowOutcome.FallbackNotice(
                                    "Could not dismiss keyguard automatically. Please unlock using your device PIN, pattern, or fingerprint."
                                )
                            )
                        }

                        override fun onDismissCancelled() {
                            onOutcome(
                                UnlockFlowOutcome.FailedOrCancelled(
                                    "Unlock was cancelled on the system lock screen."
                                )
                            )
                        }
                    }
                )
                onOutcome(
                    UnlockFlowOutcome.SystemLockPresented(
                        if (swipeDispatched) {
                            "Screen woken and swipe gesture dispatched. Complete your real PIN, pattern, or fingerprint unlock."
                        } else {
                            "Screen woken. Please complete your real Android PIN, pattern, or fingerprint unlock."
                        }
                    )
                )
                return
            } catch (e: Exception) {
                securityLogger.logActionVerification(
                    actionName = "VOICE_UNLOCK_FLOW (KEYGUARD_DISMISS)",
                    verified = false,
                    evidence = "Keyguard dismiss unavailable: ${e.message}",
                    fallbackUsed = true
                )
            }
        }

        // 4. If screen is already unlocked or Keyguard dismiss wasn't applicable, trigger Jetpack BiometricPrompt (Fingerprint + Face + Device Credential)
        if (activity != null) {
            val authenticators = allowedAuthenticatorsForApi()
            val canAuth = BiometricManager.from(context).canAuthenticate(authenticators)
            if (canAuth == BiometricManager.BIOMETRIC_SUCCESS) {
                showPlatformBiometricPrompt(activity, config, onOutcome)
                return
            }
        }

        val capability = LockScreenCapabilityDetector.inspect(context)
        onOutcome(
            UnlockFlowOutcome.FallbackNotice(
                if (capability.isDeviceSecure) {
                    "Screen woken. Use your device's Fingerprint, Face, PIN, Pattern, or Password on the lock screen to unlock. ${if (!capability.canDispatchSwipeGesture && config.swipeAutomationEnabled) "Enable DG AI Gesture Helper in Accessibility for swipe support." else ""}"
                } else {
                    "Screen woken. No system PIN, pattern, or biometric lock is configured on this device."
                }
            )
        )
    }

    private fun allowedAuthenticatorsForApi(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }
    }

    fun showPlatformBiometricPrompt(
        activity: Activity,
        config: FingerprintWallpaperConfig = storage.loadConfig(),
        onOutcome: (UnlockFlowOutcome) -> Unit
    ) {
        val fragmentActivity = activity as? FragmentActivity
        if (fragmentActivity == null) {
            onOutcome(
                UnlockFlowOutcome.FallbackNotice(
                    "BiometricPrompt requires a FragmentActivity host. Use your security PIN or system lock screen."
                )
            )
            return
        }

        val authenticators = allowedAuthenticatorsForApi()
        val canAuth = BiometricManager.from(activity).canAuthenticate(authenticators)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            val reason = when (canAuth) {
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                    "No Fingerprint, Face, or device lock is enrolled in Android Settings. Use your DG AI PIN instead."
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                    "No biometric hardware detected on this device. Use your DG AI PIN or device lock."
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                    "Biometric sensor is temporarily busy or unavailable. Try your DG AI PIN."
                else -> "System biometric authentication unavailable right now."
            }
            onOutcome(UnlockFlowOutcome.FallbackNotice(reason))
            return
        }

        try {
            val executor = ContextCompat.getMainExecutor(fragmentActivity)
            val prompt = BiometricPrompt(
                fragmentActivity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        securityLogger.logActionVerification(
                            actionName = "SYSTEM_BIOMETRIC_AUTH (JETPACK_BIOMETRIC_PROMPT)",
                            verified = true,
                            evidence = "Verified by AndroidX BiometricPrompt (Fingerprint / Face / Device Credential)"
                        )
                        val msg = if (config.openDgAiAfterUnlockEnabled) {
                            "Authentication verified! DG AI is unlocked and ready."
                        } else {
                            "Authentication verified via Android Biometric security."
                        }
                        onOutcome(UnlockFlowOutcome.AuthenticatedAndOpened(msg))
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        onOutcome(
                            UnlockFlowOutcome.FailedOrCancelled(
                                errString.toString().ifBlank { "Biometric authentication cancelled or unavailable." }
                            )
                        )
                    }

                    override fun onAuthenticationFailed() {
                        onOutcome(
                            UnlockFlowOutcome.FailedOrCancelled(
                                "Fingerprint or face did not match. Please try again or use PIN."
                            )
                        )
                    }
                }
            )

            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock DG AI")
                .setSubtitle("Verify using Fingerprint, Face Unlock, or Device Lock")
                .setAllowedAuthenticators(authenticators)
                .build()

            prompt.authenticate(promptInfo)
        } catch (e: Exception) {
            onOutcome(
                UnlockFlowOutcome.FallbackNotice(
                    "System authentication prompt is unavailable (${e.message}). Use your DG AI PIN."
                )
            )
        }
    }

    fun openAccessibilitySettings(): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openBatteryOptimizationSettings(): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun requestIgnoreBatteryOptimizations(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        return try {
            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            openBatteryOptimizationSettings()
        }
    }

    fun openOverlayPermissionSettings(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        return try {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                android.net.Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun launchLiveWallpaperChooser(): Pair<Boolean, String> {
        val component = ComponentName(context, DgAiFingerprintWallpaperService::class.java)
        val specificIntent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, component)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(specificIntent)
            return true to "Opened Android Live Wallpaper preview. Tap 'Set wallpaper' and choose Home screen and lock screen."
        } catch (_: Exception) {}

        val chooserIntent = Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(chooserIntent)
            true to "Opened Live Wallpaper chooser. Select 'DG AI 3D Live Wallpaper' for Home & Lock Screen."
        } catch (_: Exception) {
            false to "This launcher restricts direct live wallpaper selection. Open device Wallpaper settings and pick DG AI 3D Live Wallpaper."
        }
    }
}
