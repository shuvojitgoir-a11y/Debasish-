package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.controller.AssistantModeManager
import com.example.controller.CallManager
import com.example.controller.ConfirmationManager
import com.example.controller.ControllerIntentResult
import com.example.controller.GuardSensitivity
import com.example.controller.IntentController
import com.example.controller.PhoneControlsManager
import com.example.controller.PhoneGuardManager
import com.example.controller.ProactiveEngine
import com.example.controller.SecurityLogger
import com.example.controller.VerificationManager
import com.example.data.SmartLockWallpaperStorage
import com.example.lockscreen.AartiVoiceWakeService
import com.example.lockscreen.LockScreenCapabilityDetector
import com.example.ui.screens.FingerprintWallpaperPreviewScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.TtsManager
import com.example.wallpaper.ColorEffectMode
import com.example.wallpaper.DgAiWallpaperCatalog
import com.example.wallpaper.FingerprintPatternCatalog
import com.example.wallpaper.FingerprintWallpaperConfig
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class SmartLockWallpaperRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `fingerprintPatternCatalog and dgAiWallpaperCatalog each provide 120 unique non-repeating items`() {
        val patterns = FingerprintPatternCatalog.PATTERNS
        assertEquals(120, patterns.size)
        assertEquals(120, patterns.map { it.id }.toSet().size)
        assertEquals(120, patterns.map { it.name }.toSet().size)

        val wallpapers = DgAiWallpaperCatalog.WALLPAPERS
        assertEquals(120, wallpapers.size)
        assertEquals(120, wallpapers.map { it.id }.toSet().size)
        assertEquals(120, wallpapers.map { it.name }.toSet().size)

        val rng = Random(42)
        val recentWp = mutableListOf<Int>()
        var currentWp = 0
        repeat(40) {
            val next = DgAiWallpaperCatalog.pickNextWallpaperId(
                currentId = currentWp,
                recentHistory = recentWp,
                randomMode = true,
                random = rng
            )
            assertNotEquals(currentWp, next)
            assertFalse("Recently shown wallpaper $next should not repeat", next in recentWp)
            recentWp.add(next)
            currentWp = next
        }
    }

    @Test
    fun `smartLockWallpaperStorage persists 1-2 min intervals, toggles, and enforces wallpaper vs fingerprint independence`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SmartLockWallpaperStorage(context)

        val custom = FingerprintWallpaperConfig(
            voiceLockAutomationEnabled = true,
            wakeScreenByVoiceEnabled = true,
            swipeAutomationEnabled = true,
            openDgAiAfterUnlockEnabled = true,
            fingerprintAnimationEnabled = true,
            fingerprintDesignChangeEnabled = true,
            randomDesignMode = true,
            autoWallpaperChangeEnabled = true,
            wallpaperIntervalSeconds = 120,
            patternVariationSeconds = 4,
            animationSpeed = 1.4f,
            fingerprintSizeScale = 1.2f,
            fingerprintVerticalPosition = 0.65f,
            colorEffectMode = ColorEffectMode.SPECTRUM_COMBINATION,
            showFingerprintOverlay = false,
            showDgAiBranding = true,
            batteryOptimizationEnabled = true
        )
        storage.saveConfig(custom)

        val loaded = storage.loadConfig()
        assertTrue(loaded.voiceLockAutomationEnabled)
        assertTrue(loaded.wakeScreenByVoiceEnabled)
        assertTrue(loaded.swipeAutomationEnabled)
        assertTrue(loaded.openDgAiAfterUnlockEnabled)
        assertEquals(120, loaded.wallpaperIntervalSeconds)
        assertEquals(ColorEffectMode.SPECTRUM_COMBINATION, loaded.colorEffectMode)
        assertFalse(loaded.showFingerprintOverlay)
        assertTrue(loaded.showDgAiBranding)
        assertTrue(loaded.batteryOptimizationEnabled)

        // Advancing fingerprint variation must NOT touch currentWallpaperId or wallpaperEpoch
        val afterVariation = storage.advancePatternVariation(Random(7))
        assertEquals(loaded.wallpaperEpoch, afterVariation.wallpaperEpoch)
        assertEquals(loaded.currentWallpaperId, afterVariation.currentWallpaperId)
        assertNotEquals(loaded.currentPatternId, afterVariation.currentPatternId)

        // Switching wallpaper must advance currentWallpaperId & wallpaperEpoch WITHOUT altering separate fingerprint
        val afterFullChange = storage.triggerWallpaperChangeNow(Random(9))
        assertEquals(loaded.wallpaperEpoch + 1L, afterFullChange.wallpaperEpoch)
        assertNotEquals(afterVariation.currentWallpaperId, afterFullChange.currentWallpaperId)
        assertEquals(afterVariation.currentPatternId, afterFullChange.currentPatternId)

        storage.setPendingOpenDgAiAfterUnlock(true)
        assertTrue(storage.consumePendingOpenDgAiAfterUnlock())
        assertFalse(storage.consumePendingOpenDgAiAfterUnlock())
    }

    @Test
    fun `ttsManager returns cleanly to finished idle state after speaking simulation`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val ttsManager = TtsManager(context)
        val latch = CountDownLatch(1)
        ttsManager.onSpeechFinishedListener = {
            latch.countDown()
        }

        ttsManager.runFallbackSpeakingSimulation("Namaste Boss, DG AI ready hai.", customDurationMs = 120L)
        assertTrue(ttsManager.isPlaying.value)
        assertTrue("Speech should finish and notify listener", latch.await(2, TimeUnit.SECONDS))
        runBlocking {
            withTimeout(1000L) {
                while (ttsManager.isPlaying.value) {
                    kotlinx.coroutines.delay(15L)
                }
            }
        }
        assertFalse(ttsManager.isPlaying.value)
        assertEquals(0f, ttsManager.speechAmplitude.value, 0.001f)
        ttsManager.shutdown()
    }

    @Test
    fun `voiceWakeService and intentController recognize Aarti mobile ON karo command`() {
        assertTrue(AartiVoiceWakeService.isWakeUnlockCommand("Aarti, mobile ON karo."))
        assertTrue(AartiVoiceWakeService.isWakeUnlockCommand("aarti mobile on karo"))
        assertTrue(AartiVoiceWakeService.isWakeUnlockCommand("फोन ऑन करो"))
        assertFalse(AartiVoiceWakeService.isWakeUnlockCommand("play bollywood songs"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val logger = SecurityLogger(context)
        val guard = PhoneGuardManager(context, logger)
        val controller = IntentController(
            context = context,
            verificationManager = VerificationManager(context, logger),
            phoneGuardManager = guard,
            confirmationManager = ConfirmationManager(),
            securityLogger = logger,
            proactiveEngine = ProactiveEngine(context, logger, guard),
            callManager = CallManager(context, logger),
            assistantModeManager = AssistantModeManager(context, logger),
            phoneControlsManager = PhoneControlsManager(context, logger)
        )

        val wakeResult = controller.processIntent("Aarti, mobile ON karo.", onNavigateBack = {})
        assertTrue(wakeResult is ControllerIntentResult.SpokenSuccess)
        assertEquals("VOICE_WAKE_UNLOCK", (wakeResult as ControllerIntentResult.SpokenSuccess).toolId)

        val wallResult = controller.processIntent("Change wallpaper now", onNavigateBack = {})
        assertTrue(wallResult is ControllerIntentResult.SpokenSuccess)
        assertEquals("WALLPAPER_CHANGE_NOW", (wallResult as ControllerIntentResult.SpokenSuccess).toolId)
    }

    @Test
    fun `capabilityDetector accurately reports powered-off limitation and device status`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val report = LockScreenCapabilityDetector.inspect(context)

        assertFalse(report.isPoweredOffWakeSupported)
        assertTrue(report.isScreenWakeApiSupported)
        assertTrue(report.fallbackGuidance.contains("shut-down phone", ignoreCase = true))
        assertTrue(report.androidVersionLabel.contains("Android"))
    }

    @Test
    fun `settingsScreen displays all animated wallpaper automation, separate fingerprint, and battery saver controls`() {
        var latestConfig by mutableStateOf(FingerprintWallpaperConfig())
        var previewClicked = false
        var changeNowClicked = false
        var applyWallpaperClicked = false
        var wakeTestClicked = false
        val context = ApplicationProvider.getApplicationContext<Context>()
        val report = LockScreenCapabilityDetector.inspect(context)

        composeRule.setContent {
            MyApplicationTheme {
                SettingsScreen(
                    isAssistantEnabled = true,
                    isProactiveEnabled = true,
                    isLockScreenEnabled = false,
                    isGuardEnabled = true,
                    guardSensitivity = GuardSensitivity.STANDARD,
                    isApiKeyConfigured = false,
                    voicePitch = 1.0f,
                    voiceSpeed = 1.0f,
                    onToggleAssistant = {},
                    onToggleProactive = {},
                    onToggleLockScreen = {},
                    onToggleGuard = {},
                    onSensitivityChange = {},
                    onPitchChange = {},
                    onSpeedChange = {},
                    onOpenKeyConfig = {},
                    onClearLogs = {},
                    wallpaperConfig = latestConfig,
                    lockCapabilityReport = report,
                    voiceLockStatusMessage = "Ready",
                    onUpdateWallpaperConfig = { latestConfig = it },
                    onRefreshLockCapabilities = {},
                    onOpenAccessibilitySettings = {},
                    onTestWakeUnlockFlow = { wakeTestClicked = true },
                    onOpenSystemBiometricPrompt = {},
                    onPreviewWallpaper = { previewClicked = true },
                    onChangeWallpaperNow = { changeNowClicked = true },
                    onApplyLiveWallpaper = { applyWallpaperClicked = true },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()

        val expectedTags = listOf(
            "settings_voice_lock_auto_toggle",
            "settings_wake_screen_toggle",
            "settings_swipe_auto_toggle",
            "settings_open_after_unlock_toggle",
            "settings_device_capability_card",
            "settings_test_wake_unlock_button",
            "settings_system_biometric_prompt_button",
            "settings_fingerprint_live_preview",
            "settings_show_fp_overlay_toggle",
            "settings_fp_animation_toggle",
            "settings_fp_design_change_toggle",
            "settings_random_design_toggle",
            "settings_auto_wallpaper_toggle",
            "settings_dg_branding_toggle",
            "settings_battery_saver_toggle",
            "settings_interval_chip_60",
            "settings_interval_chip_90",
            "settings_interval_chip_120",
            "settings_anim_speed_slider",
            "settings_fp_size_slider",
            "settings_fp_pos_slider",
            "settings_preview_wallpaper_button",
            "settings_change_wallpaper_now_button",
            "settings_apply_live_wallpaper_button"
        )
        expectedTags.forEach { tag ->
            composeRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        }

        composeRule.onNodeWithText("Color Effects & Independent Lighting").performScrollTo()
        composeRule.onNodeWithTag("settings_color_mode_SINGLE_COLOR").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_color_mode_RAINBOW_MULTICOLOR").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("settings_voice_lock_auto_toggle").performScrollTo().performClick()
        assertTrue(latestConfig.voiceLockAutomationEnabled)

        composeRule.onNodeWithTag("settings_battery_saver_toggle").performScrollTo().performClick()
        assertTrue(latestConfig.batteryOptimizationEnabled)

        composeRule.onNodeWithTag("settings_show_fp_overlay_toggle").performScrollTo().performClick()
        assertFalse(latestConfig.showFingerprintOverlay)

        composeRule.onNodeWithTag("settings_interval_chip_120").performScrollTo().performClick()
        assertEquals(120, latestConfig.wallpaperIntervalSeconds)

        composeRule.onNodeWithTag("settings_test_wake_unlock_button").performScrollTo().performClick()
        assertTrue(wakeTestClicked)

        composeRule.onNodeWithTag("settings_preview_wallpaper_button").performScrollTo().performClick()
        assertTrue(previewClicked)

        composeRule.onNodeWithTag("settings_change_wallpaper_now_button").performScrollTo().performClick()
        assertTrue(changeNowClicked)

        composeRule.onNodeWithTag("settings_apply_live_wallpaper_button").performScrollTo().performClick()
        assertTrue(applyWallpaperClicked)
    }

    @Test
    fun `fingerprintWallpaperPreviewScreen renders animated wallpaper canvas and separate fingerprint status cleanly`() {
        var changedNow = false
        var appliedLive = false
        var backPressed = false

        composeRule.setContent {
            MyApplicationTheme {
                FingerprintWallpaperPreviewScreen(
                    config = FingerprintWallpaperConfig(
                        currentWallpaperId = 2,
                        currentPatternId = 5,
                        colorEffectMode = ColorEffectMode.RAINBOW_MULTICOLOR,
                        showFingerprintOverlay = true,
                        batteryOptimizationEnabled = true
                    ),
                    statusBanner = "Preview Ready",
                    onChangeWallpaperNow = { changedNow = true },
                    onApplyLiveWallpaper = { appliedLive = true },
                    onBack = { backPressed = true }
                )
            }
        }

        composeRule.waitForIdle()

        composeRule.onNodeWithTag("wallpaper_preview_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("wallpaper_preview_canvas").assertIsDisplayed()
        composeRule.onNodeWithText("Wallpaper 3/120 • FP 6/120 • Eco").assertIsDisplayed()
        composeRule.onNodeWithText("Preview Ready").assertIsDisplayed()

        composeRule.onNodeWithTag("preview_change_wallpaper_now_button").assertIsDisplayed().performClick()
        assertTrue(changedNow)

        composeRule.onNodeWithTag("preview_apply_live_wallpaper_button").assertIsDisplayed().performClick()
        assertTrue(appliedLive)

        composeRule.onNodeWithTag("wallpaper_preview_back_button").assertIsDisplayed().performClick()
        assertTrue(backPressed)
    }
}
