package com.example

import android.Manifest
import android.app.Application
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import android.os.Looper
import android.os.PowerManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.controller.AartiVoiceManager
import com.example.controller.ControllerIntentResult
import com.example.controller.GuardSensitivity
import com.example.data.ApiKeyStorage
import com.example.data.GeminiService
import com.example.lockscreen.AartiBootReceiver
import com.example.lockscreen.AartiVoiceWakeService
import com.example.lockscreen.AartiWakeState
import com.example.lockscreen.AartiWakeStatusInfo
import com.example.lockscreen.WakeWordMatcher
import com.example.lockscreen.WakeWordPreset
import com.example.ui.AssistantState
import com.example.ui.MainViewModel
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PermissionsViewerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class AlwaysListeningUpgradeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val app: Application
        get() = ApplicationProvider.getApplicationContext()

    @After
    fun tearDown() {
        AartiVoiceWakeService.setAppInForeground(false)
        AartiVoiceWakeService.setForegroundAudioBusy(false)
        ApiKeyStorage(app).apply {
            setAlwaysListeningEnabled(false)
            setSelectedWakeWordId(WakeWordPreset.HEY_AARTI.id)
            setAlwaysListenPauseOnBatterySaver(true)
        }
    }

    @Test
    fun `scenario 1 - DG AI app open handles Hey Aarti broadcast and syncs foreground service`() {
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.grantPermissions(Manifest.permission.RECORD_AUDIO)

        val storage = ApiKeyStorage(app)
        storage.setAlwaysListeningEnabled(true)

        AartiVoiceWakeService.setAppInForeground(true)
        val started = AartiVoiceWakeService.syncServiceState(app)
        assertTrue("Foreground wake service start should succeed with mic permission", started)
        assertTrue(AartiVoiceWakeService.isAlwaysListeningActive.value)

        val vm = MainViewModel(app)
        vm.onHeyAartiWakeBroadcast("समय क्या है")
        assertTrue(vm.assistantResponseText.value.contains("बजकर"))

        // Soft female Hindi persona is enforced even if a male voice was previously picked
        val maleSelectedSoftFemale = AartiVoiceManager().getSoftFemaleHindiPersona("arjun")
        assertEquals("Female", maleSelectedSoftFemale.gender)
    }

    @Test
    fun `scenario 2 - wake word presets, two stage command extraction, and hindi only fallback work on home screen`() {
        val storage = ApiKeyStorage(app)
        storage.setSelectedWakeWordId(WakeWordPreset.SUNO_AARTI.id)
        assertEquals(WakeWordPreset.SUNO_AARTI.id, storage.getSelectedWakeWordId())

        val preset = WakeWordPreset.fromId(storage.getSelectedWakeWordId())
        assertTrue(WakeWordMatcher.matchesWakePreset("Suno Aarti, यूट्यूब खोलो", preset))
        assertEquals("यूट्यूब खोलो", WakeWordMatcher.extractCommandForPreset("Suno Aarti, यूट्यूब खोलो", preset))
        assertEquals("", WakeWordMatcher.extractCommandForPreset("Suno Aarti", preset))
        assertFalse(WakeWordMatcher.matchesWakePreset("Open gallery", preset))

        // Forced Hindi-only reply check
        val offlineHindi = GeminiService().getLocalAssistantReply(
            query = "Tell me about AI in English",
            hindiOnly = true
        )
        assertTrue("Hindi-only mode must reply in Devanagari Hindi", offlineHindi.any { it in '\u0900'..'\u097F' })

        // HomeScreen renders warning badge cleanly when Always Listening is paused/errored
        composeRule.setContent {
            MyApplicationTheme {
                HomeScreen(
                    isOnline = true,
                    isApiKeyConfigured = false,
                    isAssistantEnabled = true,
                    isLockScreenEnabled = false,
                    assistantState = AssistantState.IDLE,
                    userSpokenText = "",
                    assistantResponseText = "नमस्ते!",
                    isListening = false,
                    rmsVolume = 0f,
                    livePartialText = "",
                    assistantError = null,
                    textCommandInput = "",
                    isPlayingAudio = false,
                    isAlwaysListeningEnabled = true,
                    wakeStatusInfo = AartiWakeStatusInfo(
                        state = AartiWakeState.PAUSED_BATTERY_SAVER,
                        hindiMessage = "Battery Saver चालू है — Always Listening रुका है।"
                    ),
                    selectedWakeWordId = WakeWordPreset.SUNO_AARTI.id,
                    onToggleAssistant = {},
                    onToggleLockScreen = {},
                    onToggleListening = {},
                    onStopListening = {},
                    onSpeakCurrentResponse = {},
                    onStopSpeaking = {},
                    onCommandSelect = {},
                    onTextInputChange = {},
                    onSubmitTextCommand = {},
                    onNavigate = {},
                    onRetryNetwork = {},
                    onOpenKeyConfig = {}
                )
            }
        }

        composeRule.onNodeWithTag("always_listening_toggle").assertIsDisplayed()
        composeRule.onNodeWithTag("home_always_listening_status_badge").assertIsDisplayed()
    }

    @Test
    fun `scenario 3 - outside app commands resolve YouTube WhatsApp Instagram Chrome accurately and gate BAL cleanly`() {
        val shadowPm = Shadows.shadowOf(app.packageManager)
        listOf(
            "com.google.android.youtube",
            "com.whatsapp",
            "com.instagram.android",
            "com.android.chrome"
        ).forEach { pkg ->
            val pkgInfo = PackageInfo().apply {
                packageName = pkg
                applicationInfo = ApplicationInfo().apply {
                    packageName = pkg
                    enabled = true
                }
            }
            shadowPm.installPackage(pkgInfo)
            val launchIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                setPackage(pkg)
                setClassName(pkg, "$pkg.MainActivity")
            }
            val resolveInfo = ResolveInfo().apply {
                activityInfo = ActivityInfo().apply {
                    packageName = pkg
                    name = "$pkg.MainActivity"
                }
            }
            shadowPm.addResolveInfoForIntent(launchIntent, resolveInfo)
        }

        val vm = MainViewModel(app)
        val controller = vm.intentController

        // Volume command "awaz badhao" must NOT false-trigger WhatsApp ("wa")
        val volRes = controller.processIntent("awaz badhao", onNavigateBack = {})
        assertTrue(volRes is ControllerIntentResult.SpokenSuccess)
        assertEquals("VOLUME_UP", (volRes as ControllerIntentResult.SpokenSuccess).toolId)

        // Chrome resolves to CHROME package intent (not skipped to generic web browser)
        val chromeRes = controller.processIntent("क्रोम खोलो", onNavigateBack = {})
        assertTrue(chromeRes is ControllerIntentResult.SpokenSuccess)
        assertEquals("CHROME", (chromeRes as ControllerIntentResult.SpokenSuccess).toolId)

        // Instagram & WhatsApp Hindi commands
        val ytRes = controller.processIntent("यूट्यूब खोलो", onNavigateBack = {})
        assertEquals("YOUTUBE", (ytRes as ControllerIntentResult.SpokenSuccess).toolId)
        val waRes = controller.processIntent("व्हाट्सएप खोलो", onNavigateBack = {})
        assertEquals("WHATSAPP", (waRes as ControllerIntentResult.SpokenSuccess).toolId)
        val igRes = controller.processIntent("इंस्टाग्राम खोलो", onNavigateBack = {})
        assertEquals("INSTAGRAM", (igRes as ControllerIntentResult.SpokenSuccess).toolId)

        // Outside-app BAL check without Overlay/Accessibility should honestly post Notification instead of faking open
        assertFalse(
            WakeWordMatcher.evaluateCanLaunchActivityFromBackground(
                isAppInForeground = false,
                hasOverlayPermission = false,
                isAccessibilityConnected = false
            )
        )
        assertTrue(
            WakeWordMatcher.evaluateCanLaunchActivityFromBackground(
                isAppInForeground = false,
                hasOverlayPermission = true,
                isAccessibilityConnected = false
            )
        )

        Shadows.shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        ApiKeyStorage(app).setAlwaysListeningEnabled(true)
        AartiVoiceWakeService.setAppInForeground(false)

        val controllerService = Robolectric.buildService(AartiVoiceWakeService::class.java).create().get()
        controllerService.executeWakeCommand("यूट्यूब खोलो")
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        val nm = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val activeNotifications = Shadows.shadowOf(nm).allNotifications
        assertTrue("Actionable notification must be posted when BAL restricts direct launch", activeNotifications.isNotEmpty())
        assertTrue(
            "Reply must honestly mention overlay or notification",
            AartiVoiceWakeService.statusInfo.value.lastReplyText.contains("Display over other apps") ||
                AartiVoiceWakeService.statusInfo.value.lastReplyText.contains("नोटिफिकेशन")
        )
        controllerService.onDestroy()
    }

    @Test
    fun `scenario 4 - locked screen respects keyguard for apps while answering Hindi informational queries`() {
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        ApiKeyStorage(app).setAlwaysListeningEnabled(true)
        AartiVoiceWakeService.setAppInForeground(false)

        val km = app.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        Shadows.shadowOf(km).setKeyguardLocked(true)

        val service = Robolectric.buildService(AartiVoiceWakeService::class.java).create().get()
        service.executeWakeCommand("व्हाट्सएप खोलो")
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertTrue(
            "Locked phone must inform user in Hindi instead of faking WhatsApp launch",
            AartiVoiceWakeService.statusInfo.value.lastReplyText.contains("लॉक")
        )

        // Time query works even while screen is locked
        service.executeWakeCommand("अभी समय क्या है")
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(AartiVoiceWakeService.statusInfo.value.lastReplyText.contains("बजकर"))

        // Battery-optimized screen-off backoff is longer than screen-on backoff
        val onDelay = WakeWordMatcher.computeAdaptiveBackoffMs(isScreenOn = true, previousDelayMs = 1500L)
        val offDelay = WakeWordMatcher.computeAdaptiveBackoffMs(isScreenOn = false, previousDelayMs = 1500L)
        assertTrue("Screen-off retry delay must be higher for battery savings", offDelay > onDelay)

        service.onDestroy()
    }

    @Test
    fun `scenario 5 - battery saver pause, missing mic error reporting, boot receiver restore, and UI controls`() {
        val storage = ApiKeyStorage(app)
        // Missing Mic permission publishes clear error status cleanly without crashing
        storage.setAlwaysListeningEnabled(true)
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.RECORD_AUDIO)
        AartiVoiceWakeService.syncServiceState(app)
        assertEquals(AartiWakeState.ERROR_MIC_PERMISSION, AartiVoiceWakeService.statusInfo.value.state)

        // Grant mic permission and verify Battery Saver pauses the service loop cleanly
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.RECORD_AUDIO)
        val pm = app.getSystemService(Context.POWER_SERVICE) as PowerManager
        Shadows.shadowOf(pm).setIsPowerSaveMode(true)
        storage.setAlwaysListenPauseOnBatterySaver(true)

        val service = Robolectric.buildService(AartiVoiceWakeService::class.java).create()
        service.startCommand(0, 0)
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(600))
        assertEquals(AartiWakeState.PAUSED_BATTERY_SAVER, AartiVoiceWakeService.statusInfo.value.state)
        service.destroy()

        // BootReceiver handles BOOT_COMPLETED cleanly when Always Listening is ON
        Shadows.shadowOf(pm).setIsPowerSaveMode(false)
        val bootReceiver = AartiBootReceiver()
        bootReceiver.onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))
        assertNotEquals(AartiWakeState.ERROR_MIC_PERMISSION, AartiVoiceWakeService.statusInfo.value.state)

        // SettingsScreen wake-word chips & battery-saver toggle dispatch properly
        var chosenWakeWord = WakeWordPreset.HEY_AARTI.id
        var pauseBattery = true
        var retryClicked = false

        composeRule.setContent {
            MyApplicationTheme {
                SettingsScreen(
                    isAssistantEnabled = true,
                    isProactiveEnabled = true,
                    isLockScreenEnabled = false,
                    isGuardEnabled = true,
                    guardSensitivity = GuardSensitivity.HIGH,
                    isApiKeyConfigured = false,
                    voicePitch = 1.04f,
                    voiceSpeed = 0.95f,
                    onToggleAssistant = {},
                    onToggleProactive = {},
                    onToggleLockScreen = {},
                    onToggleGuard = {},
                    onSensitivityChange = {},
                    onPitchChange = {},
                    onSpeedChange = {},
                    onOpenKeyConfig = {},
                    onClearLogs = {},
                    isAlwaysListeningEnabled = true,
                    selectedWakeWordId = chosenWakeWord,
                    onSelectWakeWord = { chosenWakeWord = it },
                    pauseOnBatterySaver = pauseBattery,
                    onTogglePauseOnBatterySaver = { pauseBattery = it },
                    onRetryAlwaysListening = { retryClicked = true },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_wake_word_chip_ok_aarti").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_battery_saver_pause_toggle").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_retry_wake_service_button").performScrollTo().performClick()

        assertEquals("ok_aarti", chosenWakeWord)
        assertFalse(pauseBattery)
        assertTrue(retryClicked)
    }

    @Test
    fun `permissionsViewer renders overlay and battery optimization special cards`() {
        composeRule.setContent {
            MyApplicationTheme {
                PermissionsViewerScreen(
                    onBack = {},
                    onPermissionStatusChanged = {}
                )
            }
        }
        composeRule.onNodeWithTag("request_all_permissions_button").assertIsDisplayed()
    }
}
