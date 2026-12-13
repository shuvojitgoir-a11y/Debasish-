package com.example.lockscreen

import android.Manifest
import android.app.KeyguardManager
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.core.content.ContextCompat

data class DeviceLockCapabilityReport(
    val androidVersionLabel: String,
    val manufacturerLabel: String,
    val isPoweredOffWakeSupported: Boolean = false,
    val isScreenWakeApiSupported: Boolean,
    val isKeyguardLockedNow: Boolean,
    val isDeviceSecure: Boolean,
    val biometricStatusLabel: String,
    val isBiometricReady: Boolean,
    val isKeyguardDismissSupported: Boolean,
    val isAccessibilitySwipeEnabled: Boolean,
    val canDispatchSwipeGesture: Boolean,
    val isLiveWallpaperSupported: Boolean,
    val isMicPermissionGranted: Boolean,
    val isWakeServiceActive: Boolean,
    val isOverlayPermissionGranted: Boolean = false,
    val isIgnoringBatteryOptimizations: Boolean = false,
    val compatibilitySummary: String,
    val fallbackGuidance: String
)

object LockScreenCapabilityDetector {

    fun inspect(context: Context): DeviceLockCapabilityReport {
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val wallpaperManager = context.getSystemService(Context.WALLPAPER_SERVICE) as? WallpaperManager
        val pm = context.packageManager

        val isDeviceSecure = keyguardManager?.isDeviceSecure ?: false
        val isKeyguardLocked = keyguardManager?.isKeyguardLocked ?: false
        val isDismissSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O

        val (biometricReady, biometricLabel) = evaluateBiometricSupport(context, pm, isDeviceSecure)
        val isAccessibilityEnabled = isAccessibilityServiceEnabled(context)
        val canSwipeGesture = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isAccessibilityEnabled
        val isLiveWallpaperSupported = try {
            wallpaperManager?.isWallpaperSupported == true &&
                pm.hasSystemFeature(PackageManager.FEATURE_LIVE_WALLPAPER)
        } catch (_: Exception) {
            true
        }
        val isMicGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val manufacturer = Build.MANUFACTURER?.trim().orEmpty().ifBlank { "Android" }
        val model = Build.MODEL?.trim().orEmpty()
        val androidLabel = "Android ${Build.VERSION.RELEASE ?: Build.VERSION.SDK_INT} (API ${Build.VERSION.SDK_INT})"

        val oemNote = buildOemCompatibilityNote(manufacturer, canSwipeGesture, isMicGranted)

        val fallback = buildString {
            append("Power-off limitation: Normal Android apps cannot power on a completely shut-down phone. ")
            if (!isAccessibilityEnabled) {
                append("Swipe Automation requires enabling 'DG AI Lock Screen Gesture Helper' in Android Accessibility Settings; otherwise DG AI falls back to the system Keyguard / Biometric unlock prompt. ")
            }
            if (!isDeviceSecure) {
                append("No system PIN, pattern, or password is set; Android will allow direct screen dismiss when woken. ")
            } else {
                append("Your real Android PIN, pattern, password, or fingerprint is always required to unlock and is never stored or bypassed by DG AI.")
            }
        }.trim()

        return DeviceLockCapabilityReport(
            androidVersionLabel = androidLabel,
            manufacturerLabel = "$manufacturer $model".trim(),
            isPoweredOffWakeSupported = false,
            isScreenWakeApiSupported = true,
            isKeyguardLockedNow = isKeyguardLocked,
            isDeviceSecure = isDeviceSecure,
            biometricStatusLabel = biometricLabel,
            isBiometricReady = biometricReady,
            isKeyguardDismissSupported = isDismissSupported,
            isAccessibilitySwipeEnabled = isAccessibilityEnabled,
            canDispatchSwipeGesture = canSwipeGesture,
            isLiveWallpaperSupported = isLiveWallpaperSupported,
            isMicPermissionGranted = isMicGranted,
            isWakeServiceActive = AartiVoiceWakeService.isRunning.value,
            isOverlayPermissionGranted = canDrawOverlays(context),
            isIgnoringBatteryOptimizations = isIgnoringBatteryOptimizations(context),
            compatibilitySummary = oemNote,
            fallbackGuidance = fallback
        )
    }

    fun canDrawOverlays(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                Settings.canDrawOverlays(context)
            } catch (_: Exception) {
                false
            }
        } else {
            true
        }
    }

    private fun evaluateBiometricSupport(
        context: Context,
        pm: PackageManager,
        isDeviceSecure: Boolean
    ): Pair<Boolean, String> {
        val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }
        val hasFingerprint = pm.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        val hasFace = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            pm.hasSystemFeature(PackageManager.FEATURE_FACE)
        val sensorSummary = buildList {
            if (hasFingerprint) add("Fingerprint")
            if (hasFace) add("Face")
        }.joinToString(" & ").ifBlank { "Biometric" }

        return try {
            val bm = BiometricManager.from(context)
            when (bm.canAuthenticate(authenticators)) {
                BiometricManager.BIOMETRIC_SUCCESS -> true to "$sensorSummary + Device Lock Ready"
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                    isDeviceSecure to if (isDeviceSecure) "PIN / Pattern Ready ($sensorSummary not enrolled)" else "Hardware present, no fingerprint/face/PIN enrolled"
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                    isDeviceSecure to if (isDeviceSecure) "PIN / Pattern / Password Ready (No Biometric Sensor)" else "No Lock Configured"
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                    false to "Biometric sensor temporarily unavailable"
                else -> isDeviceSecure to "System Lock Status Detected"
            }
        } catch (_: Exception) {
            when {
                hasFingerprint && isDeviceSecure -> true to "Fingerprint & System Lock Available"
                isDeviceSecure -> true to "PIN / Pattern / Password Available"
                else -> false to "No Screen Lock Configured"
            }
        }
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        if (AartiLockAccessibilityService.isServiceConnected.value) return true
        return try {
            val expected = ComponentName(context, AartiLockAccessibilityService::class.java).flattenToString()
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            enabledServices.split(":").any {
                it.equals(expected, ignoreCase = true) ||
                    it.endsWith("/${AartiLockAccessibilityService::class.java.name}", ignoreCase = true)
            }
        } catch (_: Exception) {
            false
        }
    }

    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            pm.isIgnoringBatteryOptimizations(context.packageName)
        } else {
            true
        }
    }

    private fun buildOemCompatibilityNote(
        manufacturer: String,
        canSwipeGesture: Boolean,
        isMicGranted: Boolean
    ): String {
        val lower = manufacturer.lowercase()
        val oemHint = when {
            lower.contains("xiaomi") || lower.contains("redmi") || lower.contains("poco") ->
                "MIUI/HyperOS devices may restrict lock-screen gestures & background wake unless Autostart & Show on Lock Screen are allowed in system app info."
            lower.contains("samsung") ->
                "Samsung One UI supports Keyguard dismiss & Live Wallpaper; background voice wake requires foreground microphone notification while screen is asleep."
            lower.contains("oppo") || lower.contains("realme") || lower.contains("oneplus") || lower.contains("vivo") ->
                "ColorOS/FuntouchOS/OxygenOS may pause background voice wake unless battery optimization is set to Unrestricted."
            else ->
                "Standard Android APIs active. Screen-asleep wake requires device powered ON and Wake Listener active."
        }
        return "$oemHint Swipe Gesture: ${if (canSwipeGesture) "Ready" else "Optional Accessibility Off"} • Mic: ${if (isMicGranted) "Granted" else "Needed"}."
    }
}
