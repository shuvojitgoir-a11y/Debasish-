package com.example

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.controller.AartiVoiceManager
import com.example.controller.GuardSensitivity
import com.example.data.ApiKeyStorage
import com.example.lockscreen.AartiVoiceWakeService
import com.example.ui.AssistantState
import com.example.ui.MainViewModel
import com.example.ui.Screen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TestingSuiteScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.NetworkHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class RepairVerificationRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `apiKeyStorage persists Hindi voice tuning, always listening, and salted PIN hash`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = ApiKeyStorage(context)

        storage.setPreferredVoiceId("priya")
        assertEquals(AartiVoiceManager.ID_FEMALE_AARTI, storage.getPreferredVoiceId())
        storage.setPreferredVoiceId(AartiVoiceManager.ID_MALE_NATURAL)
        storage.setVoicePitch(1.12f)
        storage.setVoiceSpeed(0.95f)
        storage.setVoiceVolume(0.85f)
        storage.setAlwaysListeningEnabled(true)
        storage.setAppLockEnabled(true)

        assertEquals(AartiVoiceManager.ID_MALE_NATURAL, storage.getPreferredVoiceId())
        assertEquals(1.12f, storage.getVoicePitch(), 0.01f)
        assertEquals(0.95f, storage.getVoiceSpeed(), 0.01f)
        assertEquals(0.85f, storage.getVoiceVolume(), 0.01f)
        assertTrue(storage.isAlwaysListeningEnabled())
        assertTrue(storage.isAppLockEnabled())

        assertFalse("Short PIN must be rejected", storage.setAppPin("12"))
        assertFalse("Non-numeric PIN must be rejected", storage.setAppPin("abcd"))
        assertTrue("Valid 4-digit PIN must succeed", storage.setAppPin("2468"))
        assertTrue(storage.hasAppPin())
        assertFalse(storage.verifyAppPin("0000"))
        assertTrue(storage.verifyAppPin("2468"))

        storage.clearAppPin()
        assertFalse(storage.hasAppPin())
        assertFalse(storage.verifyAppPin("2468"))
    }

    @Test
    fun `heyAarti wake phrase detection and command extraction work in Hindi and English`() {
        assertTrue(AartiVoiceWakeService.isHeyAartiWakePhrase("Hey Aarti"))
        assertTrue(AartiVoiceWakeService.isHeyAartiWakePhrase("हे आरती, समय बताओ"))
        assertTrue(AartiVoiceWakeService.isWakeUnlockCommand("Aarti, mobile ON karo"))
        assertFalse(AartiVoiceWakeService.isHeyAartiWakePhrase("Play music on Spotify"))

        assertEquals("time kya hai", AartiVoiceWakeService.extractPostWakeCommand("Hey Aarti time kya hai"))
        assertEquals("", AartiVoiceWakeService.extractPostWakeCommand("Hey Aarti"))
    }

    @Test
    fun `networkHelper reports offline when no active network exists`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        Shadows.shadowOf(cm).setDefaultNetworkActive(false)
        @Suppress("DEPRECATION")
        Shadows.shadowOf(cm).setActiveNetworkInfo(null)
        val helper = NetworkHelper(context)
        assertFalse("isOnline must return false when activeNetwork is null", helper.isOnline())
    }

    @Test
    fun `mainViewModel navigation backstack unwinds multiple steps and handles PIN unlock`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = MainViewModel(app)

        assertEquals(Screen.Home, vm.currentScreen.value)
        vm.navigateTo(Screen.Menu)
        vm.navigateTo(Screen.Settings)
        vm.navigateTo(Screen.ActionsDirectory)
        assertEquals(Screen.ActionsDirectory, vm.currentScreen.value)

        vm.navigateBack()
        assertEquals(Screen.Settings, vm.currentScreen.value)
        vm.navigateBack()
        assertEquals(Screen.Menu, vm.currentScreen.value)
        vm.navigateBack()
        assertEquals(Screen.Home, vm.currentScreen.value)
        vm.navigateBack()
        assertEquals(Screen.Home, vm.currentScreen.value)

        assertTrue(vm.saveAppPin("1357"))
        vm.setAppLockEnabled(true)
        vm.lockAppNow()
        assertFalse(vm.isAppUnlocked.value)
        assertFalse(vm.unlockAppWithPin("9999"))
        assertFalse(vm.isAppUnlocked.value)
        assertTrue(vm.unlockAppWithPin("1357"))
        assertTrue(vm.isAppUnlocked.value)

        val defaultVoice = AartiVoiceManager.ALL_VOICES.first()
        assertEquals("Female", defaultVoice.gender)
        assertTrue(defaultVoice.sampleGreeting.contains("आरती"))
    }

    @Test
    fun `homeScreen always listening pill renders when enabled`() {
        composeRule.setContent {
            MyApplicationTheme {
                HomeScreen(
                    isOnline = true,
                    isApiKeyConfigured = true,
                    isAssistantEnabled = true,
                    isLockScreenEnabled = false,
                    assistantState = AssistantState.IDLE,
                    userSpokenText = "",
                    assistantResponseText = "नमस्ते! मैं आरती इंडिया हूँ।",
                    isListening = false,
                    rmsVolume = 0f,
                    livePartialText = "",
                    assistantError = null,
                    textCommandInput = "",
                    isPlayingAudio = false,
                    isAlwaysListeningEnabled = true,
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
    }

    @Test
    fun `settingsScreen voice and lock controls render and dispatch callbacks`() {
        var previewClicked = false
        var selectedVoice = "aarti_ortika"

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
                    isAlwaysListeningEnabled = false,
                    voiceVolume = 1.0f,
                    currentVoiceId = selectedVoice,
                    onSelectVoice = { selectedVoice = it },
                    onPreviewVoice = { previewClicked = true },
                    isAppLockEnabled = true,
                    hasAppPin = true,
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("settings_always_listening_toggle").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_app_lock_toggle").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_set_pin_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_preview_voice_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_voice_chip_male_natural").performScrollTo().performClick()

        assertTrue(previewClicked)
        assertEquals(AartiVoiceManager.ID_MALE_NATURAL, selectedVoice)
    }

    @Test
    fun `testingSuiteScreen executes honest runtime checks rather than static pass stubs`() {
        composeRule.setContent {
            MyApplicationTheme {
                TestingSuiteScreen(onBack = {})
            }
        }

        composeRule.waitUntil(timeoutMillis = 6_000L) {
            try {
                composeRule.onNodeWithText("BLOCKED (Permissions/Hardware)", substring = true).assertExists()
                true
            } catch (_: AssertionError) {
                false
            }
        }
        composeRule.onNodeWithTag("rerun_tests_button").assertIsDisplayed()
    }
}
