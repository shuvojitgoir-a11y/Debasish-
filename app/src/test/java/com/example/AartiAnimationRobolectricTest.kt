package com.example

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.controller.AartiMoodMode
import com.example.controller.AartiVoiceManager
import com.example.controller.AssistantModeManager
import com.example.controller.CallManager
import com.example.controller.ConfirmationManager
import com.example.controller.ControllerIntentResult
import com.example.controller.IntentController
import com.example.controller.PhoneControlsManager
import com.example.controller.PhoneGuardManager
import com.example.controller.ProactiveEngine
import com.example.controller.SecurityLogger
import com.example.controller.VerificationManager
import com.example.data.ChatHistoryItem
import com.example.data.GeminiService
import com.example.data.JournalEntryItem
import com.example.data.MemoryItem
import com.example.data.PersonalSpaceStorage
import com.example.ui.AssistantState
import com.example.ui.MainViewModel
import com.example.ui.Screen
import com.example.ui.components.FantasyBackdropOverlay
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MenuScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.TtsManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class AartiAnimationRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `ttsManager initializes silent and resets lip sync amplitude on stop`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val ttsManager = TtsManager(context)

        assertFalse(ttsManager.isPlaying.value)
        assertEquals(0f, ttsManager.speechAmplitude.value, 0.001f)
        assertEquals("Namaste Boss", ttsManager.cleanSpeechText("Okay, Namaste Boss"))

        ttsManager.stop()
        assertFalse(ttsManager.isPlaying.value)
        assertEquals(0f, ttsManager.speechAmplitude.value, 0.001f)
        ttsManager.shutdown()
    }

    @Test
    fun `aartiVoiceManager defaults to Cute Female Voice Aarti soft Hindi persona`() {
        val manager = AartiVoiceManager()
        val voice = manager.currentVoice.value
        assertEquals("Cute Female Voice (Aarti)", voice.name)
        assertEquals("Female", voice.gender)
        assertTrue(voice.sampleGreeting.contains("आरती"))
    }

    @Test
    fun `aartiMoodMode matches voice commands and persists via personalSpaceStorage`() {
        assertEquals(AartiMoodMode.HAPPY, AartiMoodMode.findByVoiceQuery("Happy mode on karo"))
        assertEquals(AartiMoodMode.SAD, AartiMoodMode.findByVoiceQuery("Aarti sad mode"))
        assertEquals(AartiMoodMode.LOVE, AartiMoodMode.findByVoiceQuery("लव मोड शुरू करो"))
        assertEquals(AartiMoodMode.HERO, AartiMoodMode.findByVoiceQuery("hero mode activate"))
        assertNull(AartiMoodMode.findByVoiceQuery("aaj ka mausam batao"))

        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = PersonalSpaceStorage(context)

        storage.saveMoodId(AartiMoodMode.LOVE.id)
        assertEquals(AartiMoodMode.LOVE, AartiMoodMode.fromId(storage.getSavedMoodId()))

        val entries = listOf(JournalEntryItem(10L, "Evening Walk", "Calm fantasy sky tonight", "LOVE ❤️", 1000L))
        storage.saveJournalEntries(entries)
        assertEquals(1, storage.loadJournalEntries().size)
        assertEquals("Evening Walk", storage.loadJournalEntries().first().title)

        val mems = listOf(MemoryItem(20L, "Boss loves neon purple themes", "Style", 2000L))
        storage.saveMemories(mems)
        assertEquals("Boss loves neon purple themes", storage.loadMemories().first().note)

        val chats = listOf(ChatHistoryItem(30L, true, "Hi Aarti", "HAPPY MODE", 3000L))
        storage.saveChatHistory(chats)
        assertEquals("Hi Aarti", storage.loadChatHistory().first().text)
    }

    @Test
    fun `intentController hides owner name publicly and reveals it only when owner authorized`() {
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

        val publicOwnerRes = controller.processIntent("tumhe kisne banaya", onNavigateBack = {}, isOwnerAuthorized = false)
        assertTrue(publicOwnerRes is ControllerIntentResult.SpokenSuccess)
        assertFalse((publicOwnerRes as ControllerIntentResult.SpokenSuccess).response.contains("Debasish Gour"))

        val ownerRes = controller.processIntent("tumhe kisne banaya", onNavigateBack = {}, isOwnerAuthorized = true)
        assertTrue(ownerRes is ControllerIntentResult.SpokenSuccess)
        assertTrue((ownerRes as ControllerIntentResult.SpokenSuccess).response.contains("Debasish Gour"))

        val publicProfileRes = controller.processIntent("tumhara naam kya hai", onNavigateBack = {}, isOwnerAuthorized = false)
        assertTrue(publicProfileRes is ControllerIntentResult.SpokenSuccess)
        val publicIdentityMsg = (publicProfileRes as ControllerIntentResult.SpokenSuccess).response
        assertTrue(publicIdentityMsg.contains("आरती"))
        assertTrue(publicIdentityMsg.contains("DG AI"))
        assertFalse(publicIdentityMsg.contains("Debasish Gour"))

        val ownerProfileRes = controller.processIntent("tumhara naam kya hai", onNavigateBack = {}, isOwnerAuthorized = true)
        assertTrue(ownerProfileRes is ControllerIntentResult.SpokenSuccess)
        val ownerIdentityMsg = (ownerProfileRes as ControllerIntentResult.SpokenSuccess).response
        assertTrue(ownerIdentityMsg.contains("आरती"))
        assertTrue(ownerIdentityMsg.contains("DG AI"))
        assertTrue(ownerIdentityMsg.contains("Debasish Gour"))
    }

    @Test
    fun `geminiService photo clarity validator flags unclear images and accepts detailed images`() {
        val geminiService = GeminiService()

        val tinyBitmap = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
        assertFalse(geminiService.evaluatePhotoClarity(tinyBitmap).isClear)

        val darkBitmap = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.BLACK)
        }
        assertFalse(geminiService.evaluatePhotoClarity(darkBitmap).isClear)

        val crispBitmap = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
        for (y in 0 until 160) {
            for (x in 0 until 160) {
                crispBitmap.setPixel(
                    x,
                    y,
                    if ((x + y) % 24 < 12) Color.rgb(30, 130, 240) else Color.rgb(240, 240, 245)
                )
            }
        }
        val crispReport = geminiService.evaluatePhotoClarity(crispBitmap)
        assertTrue(crispReport.isClear)
        assertEquals(160, crispReport.width)
    }

    @Test
    fun `viewModel manages mood selection, attached photo state and resets speech safely`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = MainViewModel(app)

        assertEquals(AssistantState.IDLE, viewModel.assistantState.value)
        assertEquals(0f, viewModel.speechAmplitude.value, 0.001f)
        assertNull(viewModel.attachedPhotoBitmap.value)

        viewModel.selectMoodMode(AartiMoodMode.HERO, speakGreeting = false)
        assertEquals(AartiMoodMode.HERO, viewModel.activeMood.value)

        val testBitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.CYAN)
        }
        viewModel.onBitmapAttached(testBitmap)
        assertNotNull(viewModel.attachedPhotoBitmap.value)

        viewModel.clearAttachedPhoto()
        assertNull(viewModel.attachedPhotoBitmap.value)

        viewModel.stopSpeaking()
        assertEquals(AssistantState.IDLE, viewModel.assistantState.value)
        assertEquals(0f, viewModel.speechAmplitude.value, 0.001f)
    }

    @Test
    fun `homeScreen renders fantasy backdrop layout, 4 mood modes, menu button, and full-body Aarti without old circular badge`() {
        var avatarClicked = false
        var clearedPhoto = false
        val selectedMoods = mutableListOf<AartiMoodMode>()
        var navigatedScreen: Screen? = null

        val sampleBitmap = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.BLUE)
        }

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
                    speechAmplitude = 0f,
                    activeMood = AartiMoodMode.HAPPY,
                    onSelectMood = { selectedMoods.add(it) },
                    attachedPhotoBitmap = sampleBitmap,
                    onClearAttachedPhoto = { clearedPhoto = true },
                    onToggleAssistant = {},
                    onToggleLockScreen = {},
                    onToggleListening = {},
                    onStopListening = {},
                    onSpeakCurrentResponse = {},
                    onStopSpeaking = {},
                    onCommandSelect = {},
                    onTextInputChange = {},
                    onSubmitTextCommand = {},
                    onActivateAarti = { avatarClicked = true },
                    onNavigate = { navigatedScreen = it },
                    onRetryNetwork = {},
                    onOpenKeyConfig = {}
                )
            }
        }

        composeRule.waitForIdle()

        // Old circular logo must be absent
        composeRule.onNodeWithTag("dg_ai_logo_badge").assertDoesNotExist()

        // Core updated Home layout assertions
        composeRule.onNodeWithTag("dg_ai_title_header").assertIsDisplayed()
        composeRule.onNodeWithText("DG AI").assertIsDisplayed()
        composeRule.onNodeWithTag("top_menu_button").assertIsDisplayed()
        composeRule.onNodeWithTag("assistant_status_pill").assertTextContains("Online", substring = true)
        composeRule.onNodeWithTag("aarti_character_center_view").assertIsDisplayed()
        composeRule.onNodeWithTag("attached_photo_preview_card").assertIsDisplayed()
        composeRule.onNodeWithTag("aarti_speech_bubble").assertIsDisplayed()
        composeRule.onNodeWithTag("upload_photo_button").assertIsDisplayed()
        composeRule.onNodeWithTag("hero_center_mic_button").assertIsDisplayed()

        // Four Neon Mode Buttons below Aarti
        composeRule.onNodeWithTag("mode_btn_happy").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("mode_btn_sad").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("mode_btn_love").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("mode_btn_hero").assertIsDisplayed().performClick()
        assertEquals(
            listOf(AartiMoodMode.HAPPY, AartiMoodMode.SAD, AartiMoodMode.LOVE, AartiMoodMode.HERO),
            selectedMoods
        )

        // Photo clear + avatar tap + top Menu navigation
        composeRule.onNodeWithTag("clear_attached_photo_button").performClick()
        assertTrue(clearedPhoto)

        composeRule.onNodeWithTag("aarti_character_center_view").performClick()
        assertTrue(avatarClicked)

        composeRule.onNodeWithTag("top_menu_button").performClick()
        assertEquals(Screen.Menu, navigatedScreen)
    }

    @Test
    fun `homeScreen displays distinct visual state for Listening`() {
        composeRule.setContent {
            MyApplicationTheme {
                HomeScreen(
                    isOnline = true,
                    isApiKeyConfigured = true,
                    isAssistantEnabled = true,
                    isLockScreenEnabled = false,
                    assistantState = AssistantState.LISTENING,
                    userSpokenText = "",
                    assistantResponseText = "जी, सुन रही हूँ",
                    isListening = true,
                    rmsVolume = 0.65f,
                    livePartialText = "",
                    assistantError = null,
                    textCommandInput = "",
                    isPlayingAudio = false,
                    speechAmplitude = 0f,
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

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("assistant_status_pill").assertTextContains("Listening...", substring = true)
        composeRule.onNodeWithTag("aarti_state_aura_indicator", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("Listening", substring = true)
    }

    @Test
    fun `homeScreen renders Thinking state and status`() {
        composeRule.setContent {
            MyApplicationTheme {
                HomeScreen(
                    isOnline = true,
                    isApiKeyConfigured = true,
                    isAssistantEnabled = true,
                    isLockScreenEnabled = false,
                    assistantState = AssistantState.THINKING,
                    userSpokenText = "फोटो में क्या है?",
                    assistantResponseText = "समझ रही हूँ...",
                    isListening = false,
                    rmsVolume = 0f,
                    livePartialText = "",
                    assistantError = null,
                    textCommandInput = "",
                    isPlayingAudio = false,
                    speechAmplitude = 0f,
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

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("assistant_status_pill").assertTextContains("Thinking...", substring = true)
        composeRule.onNodeWithTag("aarti_state_aura_indicator", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("Thinking", substring = true)
    }

    @Test
    fun `homeScreen renders Speaking state with active speechAmplitude`() {
        composeRule.setContent {
            MyApplicationTheme {
                HomeScreen(
                    isOnline = true,
                    isApiKeyConfigured = true,
                    isAssistantEnabled = true,
                    isLockScreenEnabled = false,
                    assistantState = AssistantState.SPEAKING,
                    userSpokenText = "Hello Aarti",
                    assistantResponseText = "नमस्ते! मैं बिल्कुल ठीक हूँ।",
                    isListening = false,
                    rmsVolume = 0f,
                    livePartialText = "",
                    assistantError = null,
                    textCommandInput = "",
                    isPlayingAudio = true,
                    speechAmplitude = 0.82f,
                    activeMood = AartiMoodMode.LOVE,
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

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("assistant_status_pill").assertTextContains("Speaking...", substring = true)
        composeRule.onNodeWithTag("aarti_state_aura_indicator", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextContains("Speaking", substring = true)
    }

    @Test
    fun `menuScreen exposes all social, daily companion, personal space, settings and permissions actions`() {
        var navigatedTarget: Screen? = null
        var backCalled = false

        composeRule.setContent {
            MyApplicationTheme {
                MenuScreen(
                    activeMood = AartiMoodMode.HAPPY,
                    assistantResponseText = "Ready",
                    attachedPhotoBitmap = null,
                    journalEntries = emptyList(),
                    memories = emptyList(),
                    chatHistory = emptyList(),
                    isNeonLightsEnabled = true,
                    onSelectMood = {},
                    onCommandExecute = {},
                    onDialPhone = {},
                    onPhotoSelected = {},
                    onClearAttachedPhoto = {},
                    onAddJournal = { _, _ -> },
                    onDeleteJournal = {},
                    onAddMemory = { _, _ -> },
                    onDeleteMemory = {},
                    onClearChat = {},
                    onToggleNeonLights = {},
                    onNavigate = { navigatedTarget = it },
                    onBack = { backCalled = true }
                )
            }
        }

        composeRule.waitForIdle()

        val expectedTags = listOf(
            "menu_item_youtube",
            "menu_item_instagram",
            "menu_item_facebook",
            "menu_item_whatsapp",
            "menu_item_calling",
            "menu_item_chat",
            "menu_item_music",
            "menu_item_study",
            "menu_item_weather",
            "menu_item_journal",
            "menu_item_memories",
            "menu_item_settings",
            "menu_item_permissions"
        )
        expectedTags.forEach { tag ->
            composeRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        }

        composeRule.onNodeWithTag("menu_item_youtube").performScrollTo().performClick()
        assertEquals(Screen.YouTubeAutomation, navigatedTarget)

        composeRule.onNodeWithTag("menu_item_settings").performScrollTo().performClick()
        assertEquals(Screen.Settings, navigatedTarget)

        composeRule.onNodeWithTag("menu_back_button").performScrollTo().performClick()
        assertTrue(backCalled)
    }

    @Test
    fun `fantasyBackdropOverlay displays restored purple-pink neon night fantasy background`() {
        composeRule.setContent {
            MyApplicationTheme {
                FantasyBackdropOverlay(
                    moodGlowColor = androidx.compose.ui.graphics.Color(0xFFFFD600),
                    isNeonLightsEnabled = true
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fantasy_backdrop_night").assertIsDisplayed()
    }
}
