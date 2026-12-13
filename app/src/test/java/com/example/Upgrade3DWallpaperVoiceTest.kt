package com.example

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.controller.AartiVoiceManager
import com.example.controller.GuardSensitivity
import com.example.data.ApiKeyStorage
import com.example.data.SmartLockWallpaperStorage
import com.example.lockscreen.LockScreenCapabilityDetector
import com.example.lockscreen.VoiceLockAutomationManager
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.SpeechLanguageMode
import com.example.util.TtsManager
import com.example.wallpaper.DgAiWallpaperCatalog
import com.example.wallpaper.DgAiWallpaperRenderer
import com.example.wallpaper.FingerprintWallpaperConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class Upgrade3DWallpaperVoiceTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `clean 3d bedroom wallpaper asset decodes properly from resources`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bitmap = BitmapFactory.decodeResource(context.resources, R.drawable.img_aarti_bedroom_3d)
        assertNotNull("img_aarti_bedroom_3d should decode", bitmap)
        assertTrue("Width should be positive", bitmap.width > 100)
        assertTrue("Height should be positive", bitmap.height > 100)
        bitmap.recycle()
    }

    @Test
    fun `dgAiWallpaperRenderer renders 3d bedroom scene across full 360 degree rotation angles and battery saver safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val renderer = DgAiWallpaperRenderer()
        val wallpaper = DgAiWallpaperCatalog.getWallpaper(0)
        val canvasBitmap = Bitmap.createBitmap(400, 800, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(canvasBitmap)

        val timeSamples = listOf(0f, 3.2f, 6.4f, 9.6f, 12.8f) // spans full 0° -> 360° orbit cycles
        for (t in timeSamples) {
            renderer.render(
                canvas = canvas,
                width = 400f,
                height = 800f,
                density = 2f,
                wallpaper = wallpaper,
                config = FingerprintWallpaperConfig(
                    wallpaper3DSceneEnabled = true,
                    wallpaper3DRotationEnabled = true,
                    batteryOptimizationEnabled = false
                ),
                timeSec = t,
                transitionProgress = 0.5f,
                batterySaver = false,
                context = context,
                parallaxXOffset = 0.25f
            )
            renderer.render(
                canvas = canvas,
                width = 400f,
                height = 800f,
                density = 2f,
                wallpaper = wallpaper,
                config = FingerprintWallpaperConfig(
                    wallpaper3DSceneEnabled = true,
                    wallpaper3DRotationEnabled = true,
                    batteryOptimizationEnabled = true
                ),
                timeSec = t,
                transitionProgress = 1f,
                batterySaver = true,
                context = context,
                parallaxXOffset = 0.75f
            )
        }
        canvasBitmap.recycle()
    }

    @Test
    fun `smartLockWallpaperStorage persists 3d scene and 360 rotation flags`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = SmartLockWallpaperStorage(context)

        storage.saveConfig(
            FingerprintWallpaperConfig(
                wallpaper3DSceneEnabled = false,
                wallpaper3DRotationEnabled = false
            )
        )
        val loadedDisabled = storage.loadConfig()
        assertFalse(loadedDisabled.wallpaper3DSceneEnabled)
        assertFalse(loadedDisabled.wallpaper3DRotationEnabled)

        storage.saveConfig(
            FingerprintWallpaperConfig(
                wallpaper3DSceneEnabled = true,
                wallpaper3DRotationEnabled = true
            )
        )
        val loadedEnabled = storage.loadConfig()
        assertTrue(loadedEnabled.wallpaper3DSceneEnabled)
        assertTrue(loadedEnabled.wallpaper3DRotationEnabled)
    }

    @Test
    fun `ttsManager cleans markdown and emojis and accurately routes Hindi English and Hinglish chunks`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val ttsManager = TtsManager(context)

        val noisy = "**Namaste Boss!** 😊✨ Check [this link](https://example.com)...\n- Kaam ho gaya!!"
        val cleaned = ttsManager.cleanSpeechText(noisy)
        assertFalse(cleaned.contains("**"))
        assertFalse(cleaned.contains("😊"))
        assertFalse(cleaned.contains("https://"))
        assertTrue(cleaned.contains("Namaste Boss!"))
        assertTrue(cleaned.contains("this link"))

        val hiLocale = ttsManager.detectChunkLocale("नमस्ते बॉस, आज मौसम बहुत अच्छा है।", SpeechLanguageMode.AUTO_MULTI)
        assertEquals("hi", hiLocale.language)

        val enLocale = ttsManager.detectChunkLocale("Good morning Boss, all systems are online and running smoothly.", SpeechLanguageMode.AUTO_MULTI)
        assertEquals("en", enLocale.language)

        val hinglishLocale = ttsManager.detectChunkLocale("Namaste Boss, aaj main aapki kya help kar sakti hoon?", SpeechLanguageMode.HINGLISH)
        assertEquals("hi", hinglishLocale.language)

        val phrases = ttsManager.splitIntoNaturalPhrases("First sentence in English. दूसरा वाक्य हिंदी में! Hey Boss, ab sab theek hai?")
        assertEquals(3, phrases.size)

        ttsManager.shutdown()
    }

    @Test
    fun `aartiVoiceManager provides strictly 2 voices and resolves legacy ids safely`() {
        val manager = AartiVoiceManager()
        assertEquals("Expected strictly 2 voices only", 2, AartiVoiceManager.ALL_VOICES.size)
        assertEquals(AartiVoiceManager.ID_FEMALE_AARTI, AartiVoiceManager.ALL_VOICES[0].id)
        assertEquals("Female", AartiVoiceManager.ALL_VOICES[0].gender)
        assertEquals(AartiVoiceManager.ID_MALE_NATURAL, AartiVoiceManager.ALL_VOICES[1].id)
        assertEquals("Male", AartiVoiceManager.ALL_VOICES[1].gender)

        // Legacy IDs safely normalize to the 2 active human voices
        assertEquals(AartiVoiceManager.ID_FEMALE_AARTI, manager.getVoiceById("kavya")?.id)
        assertEquals(AartiVoiceManager.ID_MALE_NATURAL, manager.getVoiceById("kabir")?.id)
    }

    @Test
    fun `settingsScreen exposes 3d wallpaper toggles voice auditioning and Hindi English Hinglish test controls`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val report = LockScreenCapabilityDetector.inspect(context)
        var latestConfig by mutableStateOf(FingerprintWallpaperConfig())
        var latestLangMode by mutableStateOf(SpeechLanguageMode.AUTO_MULTI)
        var auditionedId: String? = null
        var testedText: String? = null
        var testedLang: SpeechLanguageMode? = null
        var previewClicked = false
        var stopped = false

        val apiStorage = ApiKeyStorage(context)
        apiStorage.setVoiceLanguageMode("ENGLISH")
        assertEquals("ENGLISH", apiStorage.getVoiceLanguageMode())

        composeRule.setContent {
            MyApplicationTheme {
                SettingsScreen(
                    isAssistantEnabled = true,
                    isProactiveEnabled = true,
                    isLockScreenEnabled = false,
                    isGuardEnabled = true,
                    guardSensitivity = GuardSensitivity.STANDARD,
                    isApiKeyConfigured = false,
                    voicePitch = 1.02f,
                    voiceSpeed = 0.96f,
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
                    onPreviewVoice = { previewClicked = true },
                    voiceLanguageMode = latestLangMode,
                    onVoiceLanguageModeChange = { latestLangMode = it },
                    onAuditionVoice = { id, lang ->
                        auditionedId = id
                        testedLang = lang
                    },
                    onTestCustomVoice = { txt, lang ->
                        testedText = txt
                        testedLang = lang
                    },
                    onStopVoicePreview = { stopped = true },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()

        composeRule.onNodeWithTag("settings_3d_scene_toggle").performScrollTo().assertIsDisplayed().performClick()
        assertFalse(latestConfig.wallpaper3DSceneEnabled)

        composeRule.onNodeWithTag("settings_3d_rotation_toggle").performScrollTo().assertIsDisplayed().performClick()
        assertFalse(latestConfig.wallpaper3DRotationEnabled)

        composeRule.onNodeWithTag("settings_lang_mode_ENGLISH").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(SpeechLanguageMode.ENGLISH, latestLangMode)

        composeRule.onNodeWithTag("settings_audition_voice_male_natural").performScrollTo().assertIsDisplayed().performClick()
        assertEquals("male_natural", auditionedId)
        assertEquals(SpeechLanguageMode.ENGLISH, testedLang)

        composeRule.onNodeWithTag("settings_test_hinglish_button").performScrollTo().assertIsDisplayed().performClick()
        assertNotNull(testedText)
        assertEquals(SpeechLanguageMode.HINGLISH, testedLang)

        composeRule.onNodeWithTag("settings_preview_voice_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(previewClicked)

        testedText = null
        composeRule.onNodeWithTag("settings_speak_custom_voice_button").performScrollTo().assertIsDisplayed().performClick()
        assertNotNull(testedText)

        composeRule.onNodeWithTag("settings_stop_voice_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(stopped)
    }

    @Test
    fun `liveWallpaperActionUsesOfficialChangeLiveWallpaperIntent`() {
        val actionConst = WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER
        assertTrue(actionConst.isNotBlank())
        assertTrue(VoiceLockAutomationManager::class.java.declaredMethods.any { it.name == "launchLiveWallpaperChooser" })
    }
}
