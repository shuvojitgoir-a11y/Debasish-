package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.wallpaper.BackgroundLightingTheme
import com.example.wallpaper.ColorEffectMode
import com.example.wallpaper.DgAiWallpaperCatalog
import com.example.wallpaper.FingerprintPatternCatalog
import com.example.wallpaper.FingerprintWallpaperConfig
import kotlin.random.Random

/**
 * Shared persistent configuration for Voice Lock Automation, Dynamic Fingerprint Overlay,
 * and Futuristic DG AI Live Wallpaper Service. Never stores PIN, pattern, password, or biometric data.
 */
class SmartLockWallpaperStorage(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadConfig(): FingerprintWallpaperConfig {
        val colorModeName = prefs.getString(KEY_COLOR_MODE, ColorEffectMode.RAINBOW_MULTICOLOR.name)
        val colorMode = ColorEffectMode.entries.firstOrNull { it.name == colorModeName }
            ?: ColorEffectMode.RAINBOW_MULTICOLOR

        val bgThemeName = prefs.getString(KEY_BG_THEME, BackgroundLightingTheme.COSMIC_VIOLET.name)
        val bgTheme = BackgroundLightingTheme.entries.firstOrNull { it.name == bgThemeName }
            ?: BackgroundLightingTheme.COSMIC_VIOLET

        return FingerprintWallpaperConfig(
            voiceLockAutomationEnabled = prefs.getBoolean(KEY_VOICE_LOCK_AUTO, false),
            wakeScreenByVoiceEnabled = prefs.getBoolean(KEY_WAKE_SCREEN_BY_VOICE, false),
            swipeAutomationEnabled = prefs.getBoolean(KEY_SWIPE_AUTOMATION, false),
            openDgAiAfterUnlockEnabled = prefs.getBoolean(KEY_OPEN_DG_AFTER_UNLOCK, true),
            fingerprintAnimationEnabled = prefs.getBoolean(KEY_FP_ANIMATION, true),
            fingerprintDesignChangeEnabled = prefs.getBoolean(KEY_FP_DESIGN_CHANGE, true),
            randomDesignMode = prefs.getBoolean(KEY_RANDOM_DESIGN_MODE, true),
            autoWallpaperChangeEnabled = prefs.getBoolean(KEY_AUTO_WALLPAPER_CHANGE, true),
            wallpaperIntervalSeconds = prefs.getInt(KEY_WALLPAPER_INTERVAL_SEC, 90).coerceIn(60, 120),
            patternVariationSeconds = prefs.getInt(KEY_PATTERN_VAR_SECONDS, 4).coerceIn(3, 5),
            animationSpeed = prefs.getFloat(KEY_ANIMATION_SPEED, 1.0f).coerceIn(0.4f, 2.2f),
            fingerprintSizeScale = prefs.getFloat(KEY_FP_SIZE_SCALE, 1.0f).coerceIn(0.6f, 1.4f),
            fingerprintVerticalPosition = prefs.getFloat(KEY_FP_VERTICAL_POS, 0.54f).coerceIn(0.25f, 0.85f),
            colorEffectMode = colorMode,
            fingerprintHue = prefs.getFloat(KEY_FP_HUE, 192f).coerceIn(0f, 360f),
            fingerprintSecondaryHue = prefs.getFloat(KEY_FP_SECONDARY_HUE, 308f).coerceIn(0f, 360f),
            backgroundLightingTheme = bgTheme,
            backgroundHue = prefs.getFloat(KEY_BG_HUE, 272f).coerceIn(0f, 360f),
            currentPatternId = prefs.getInt(KEY_CURRENT_PATTERN_ID, 0).coerceIn(0, FingerprintPatternCatalog.PATTERNS.lastIndex),
            currentWallpaperId = prefs.getInt(KEY_CURRENT_WALLPAPER_ID, 0).coerceIn(0, DgAiWallpaperCatalog.WALLPAPERS.lastIndex),
            showFingerprintOverlay = prefs.getBoolean(KEY_SHOW_FP_OVERLAY, true),
            showDgAiBranding = prefs.getBoolean(KEY_SHOW_DG_BRANDING, true),
            batteryOptimizationEnabled = prefs.getBoolean(KEY_BATTERY_OPTIMIZATION, false),
            wallpaperEpoch = prefs.getLong(KEY_WALLPAPER_EPOCH, 1L),
            wallpaper3DSceneEnabled = prefs.getBoolean(KEY_WALLPAPER_3D_SCENE, true),
            wallpaper3DRotationEnabled = prefs.getBoolean(KEY_WALLPAPER_3D_ROTATION, true)
        )
    }

    fun saveConfig(config: FingerprintWallpaperConfig) {
        prefs.edit()
            .putBoolean(KEY_VOICE_LOCK_AUTO, config.voiceLockAutomationEnabled)
            .putBoolean(KEY_WAKE_SCREEN_BY_VOICE, config.wakeScreenByVoiceEnabled)
            .putBoolean(KEY_SWIPE_AUTOMATION, config.swipeAutomationEnabled)
            .putBoolean(KEY_OPEN_DG_AFTER_UNLOCK, config.openDgAiAfterUnlockEnabled)
            .putBoolean(KEY_FP_ANIMATION, config.fingerprintAnimationEnabled)
            .putBoolean(KEY_FP_DESIGN_CHANGE, config.fingerprintDesignChangeEnabled)
            .putBoolean(KEY_RANDOM_DESIGN_MODE, config.randomDesignMode)
            .putBoolean(KEY_AUTO_WALLPAPER_CHANGE, config.autoWallpaperChangeEnabled)
            .putInt(KEY_WALLPAPER_INTERVAL_SEC, config.wallpaperIntervalSeconds.coerceIn(60, 120))
            .putInt(KEY_PATTERN_VAR_SECONDS, config.patternVariationSeconds.coerceIn(3, 5))
            .putFloat(KEY_ANIMATION_SPEED, config.animationSpeed.coerceIn(0.4f, 2.2f))
            .putFloat(KEY_FP_SIZE_SCALE, config.fingerprintSizeScale.coerceIn(0.6f, 1.4f))
            .putFloat(KEY_FP_VERTICAL_POS, config.fingerprintVerticalPosition.coerceIn(0.25f, 0.85f))
            .putString(KEY_COLOR_MODE, config.colorEffectMode.name)
            .putFloat(KEY_FP_HUE, config.fingerprintHue.coerceIn(0f, 360f))
            .putFloat(KEY_FP_SECONDARY_HUE, config.fingerprintSecondaryHue.coerceIn(0f, 360f))
            .putString(KEY_BG_THEME, config.backgroundLightingTheme.name)
            .putFloat(KEY_BG_HUE, config.backgroundHue.coerceIn(0f, 360f))
            .putInt(KEY_CURRENT_PATTERN_ID, config.currentPatternId.coerceIn(0, FingerprintPatternCatalog.PATTERNS.lastIndex))
            .putInt(KEY_CURRENT_WALLPAPER_ID, config.currentWallpaperId.coerceIn(0, DgAiWallpaperCatalog.WALLPAPERS.lastIndex))
            .putBoolean(KEY_SHOW_FP_OVERLAY, config.showFingerprintOverlay)
            .putBoolean(KEY_SHOW_DG_BRANDING, config.showDgAiBranding)
            .putBoolean(KEY_BATTERY_OPTIMIZATION, config.batteryOptimizationEnabled)
            .putLong(KEY_WALLPAPER_EPOCH, config.wallpaperEpoch)
            .putBoolean(KEY_WALLPAPER_3D_SCENE, config.wallpaper3DSceneEnabled)
            .putBoolean(KEY_WALLPAPER_3D_ROTATION, config.wallpaper3DRotationEnabled)
            .apply()
    }

    fun getRecentPatternHistory(): List<Int> {
        val raw = prefs.getString(KEY_RECENT_HISTORY, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }
    }

    private fun pushPatternHistory(patternId: Int) {
        val updated = (getRecentPatternHistory().filter { it != patternId } + patternId).takeLast(25)
        prefs.edit().putString(KEY_RECENT_HISTORY, updated.joinToString(",")).apply()
    }

    fun getRecentWallpaperHistory(): List<Int> {
        val raw = prefs.getString(KEY_RECENT_WALLPAPER_HISTORY, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }
    }

    private fun pushWallpaperHistory(wallpaperId: Int) {
        val updated = (getRecentWallpaperHistory().filter { it != wallpaperId } + wallpaperId).takeLast(40)
        prefs.edit().putString(KEY_RECENT_WALLPAPER_HISTORY, updated.joinToString(",")).apply()
    }

    /**
     * Advances ONLY the separate fingerprint design + hue variation (every 3-5 seconds)
     * without changing the background wallpaper or wallpaperEpoch.
     */
    fun advancePatternVariation(random: Random = Random.Default): FingerprintWallpaperConfig {
        val current = loadConfig()
        val history = getRecentPatternHistory()
        val nextId = FingerprintPatternCatalog.pickNextPatternId(
            currentId = current.currentPatternId,
            recentHistory = history,
            randomMode = current.randomDesignMode,
            random = random
        )
        pushPatternHistory(nextId)
        val hueShift = if (current.randomDesignMode) 18f + random.nextFloat() * 44f else 24f
        val updated = current.copy(
            currentPatternId = nextId,
            fingerprintHue = (current.fingerprintHue + hueShift) % 360f,
            fingerprintSecondaryHue = (current.fingerprintSecondaryHue + hueShift * 1.4f) % 360f
        )
        saveConfig(updated)
        return updated
    }

    /**
     * Switches ONLY the animated DG AI futuristic wallpaper (choosing from 120 non-repeating
     * designs and updating wallpaper lighting + epoch) while leaving the separate fingerprint
     * design and its independent animation intact.
     */
    fun triggerWallpaperChangeNow(random: Random = Random.Default): FingerprintWallpaperConfig {
        val current = loadConfig()
        val wpHistory = getRecentWallpaperHistory()
        val nextWallpaperId = DgAiWallpaperCatalog.pickNextWallpaperId(
            currentId = current.currentWallpaperId,
            recentHistory = wpHistory,
            randomMode = current.randomDesignMode,
            random = random
        )
        pushWallpaperHistory(nextWallpaperId)
        val wallpaperSpec = DgAiWallpaperCatalog.getWallpaper(nextWallpaperId)
        val bgThemes = BackgroundLightingTheme.entries.filter { it != BackgroundLightingTheme.CUSTOM_HUE }
        val nextBgTheme = if (bgThemes.isNotEmpty()) {
            bgThemes[(nextWallpaperId + random.nextInt(bgThemes.size)) % bgThemes.size]
        } else {
            current.backgroundLightingTheme
        }
        val updated = current.copy(
            currentWallpaperId = nextWallpaperId,
            backgroundLightingTheme = nextBgTheme,
            backgroundHue = wallpaperSpec.primaryHue,
            wallpaperEpoch = current.wallpaperEpoch + 1L
        )
        saveConfig(updated)
        return updated
    }

    fun setPendingOpenDgAiAfterUnlock(pending: Boolean) {
        prefs.edit()
            .putBoolean(KEY_PENDING_OPEN_AFTER_UNLOCK, pending)
            .putLong(KEY_PENDING_UNLOCK_TIMESTAMP, if (pending) System.currentTimeMillis() else 0L)
            .apply()
    }

    fun consumePendingOpenDgAiAfterUnlock(): Boolean {
        val pending = prefs.getBoolean(KEY_PENDING_OPEN_AFTER_UNLOCK, false)
        val ts = prefs.getLong(KEY_PENDING_UNLOCK_TIMESTAMP, 0L)
        val isFresh = pending && (System.currentTimeMillis() - ts) < 120_000L
        if (pending) {
            prefs.edit().putBoolean(KEY_PENDING_OPEN_AFTER_UNLOCK, false).apply()
        }
        return isFresh
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        const val PREFS_NAME = "dg_ai_smart_lock_wallpaper"
        private const val KEY_VOICE_LOCK_AUTO = "voice_lock_auto"
        private const val KEY_WAKE_SCREEN_BY_VOICE = "wake_screen_by_voice"
        private const val KEY_SWIPE_AUTOMATION = "swipe_automation"
        private const val KEY_OPEN_DG_AFTER_UNLOCK = "open_dg_after_unlock"
        private const val KEY_FP_ANIMATION = "fp_animation"
        private const val KEY_FP_DESIGN_CHANGE = "fp_design_change"
        private const val KEY_RANDOM_DESIGN_MODE = "random_design_mode"
        private const val KEY_AUTO_WALLPAPER_CHANGE = "auto_wallpaper_change"
        private const val KEY_WALLPAPER_INTERVAL_SEC = "wallpaper_interval_sec"
        private const val KEY_PATTERN_VAR_SECONDS = "pattern_var_seconds"
        private const val KEY_ANIMATION_SPEED = "animation_speed"
        private const val KEY_FP_SIZE_SCALE = "fp_size_scale"
        private const val KEY_FP_VERTICAL_POS = "fp_vertical_pos"
        private const val KEY_COLOR_MODE = "color_mode"
        private const val KEY_FP_HUE = "fp_hue"
        private const val KEY_FP_SECONDARY_HUE = "fp_secondary_hue"
        private const val KEY_BG_THEME = "bg_theme"
        private const val KEY_BG_HUE = "bg_hue"
        private const val KEY_CURRENT_PATTERN_ID = "current_pattern_id"
        private const val KEY_CURRENT_WALLPAPER_ID = "current_wallpaper_id"
        private const val KEY_SHOW_FP_OVERLAY = "show_fp_overlay"
        private const val KEY_SHOW_DG_BRANDING = "show_dg_branding"
        private const val KEY_BATTERY_OPTIMIZATION = "battery_optimization"
        private const val KEY_WALLPAPER_EPOCH = "wallpaper_epoch"
        private const val KEY_RECENT_HISTORY = "recent_pattern_history"
        private const val KEY_RECENT_WALLPAPER_HISTORY = "recent_wallpaper_history"
        private const val KEY_PENDING_OPEN_AFTER_UNLOCK = "pending_open_after_unlock"
        private const val KEY_PENDING_UNLOCK_TIMESTAMP = "pending_unlock_timestamp"
        private const val KEY_WALLPAPER_3D_SCENE = "wallpaper_3d_scene"
        private const val KEY_WALLPAPER_3D_ROTATION = "wallpaper_3d_rotation"
    }
}
