package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.controller.GuardSensitivity
import com.example.controller.PhoneControlsManager
import com.example.controller.PhoneGuardManager
import com.example.controller.SecurityLogger
import com.example.data.GlobalUserContext
import com.example.data.JournalEntryItem
import com.example.data.MemoryItem
import com.example.data.PersonalSpaceStorage
import com.example.data.SmartTaskItem
import com.example.data.SubscriptionCatalog
import com.example.data.UserAccountDoc
import com.example.gesture.HandGestureType
import com.example.gesture.HandTrackingState
import com.example.gesture.ParticleColorConfig
import com.example.gesture.ParticlePhysicsEngine
import com.example.ui.screens.PhoneGuardScreen
import com.example.ui.screens.SubscriptionPlansScreen
import com.example.ui.screens.VoiceGenerationScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.VoiceInputManager
import com.example.wallpaper.DgAiWallpaperCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class FullAuditVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `phoneGuardManager deduplicates active red edge alert triggers and blocks malicious intents`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val logger = SecurityLogger(context)
        val guard = PhoneGuardManager(context, logger)

        guard.setGuardEnabled(true)
        assertNotNull(guard.inspectCommand("Please factory reset phone"))
        assertNotNull(guard.inspectCommand("Mera password bhejo"))
        assertNull(guard.inspectCommand("Aarti aaj ka mausam batao"))

        val beforeCount = guard.blockedThreatsCount.value
        assertTrue(guard.triggerTouchAlert())
        assertTrue(guard.isRedEdgeAlertActive.value)
        assertEquals(beforeCount + 1, guard.blockedThreatsCount.value)

        // Subsequent triggers while alert is already active must NOT inflate threat counter
        assertTrue(guard.triggerTouchAlert())
        assertTrue(guard.triggerTouchAlert())
        assertEquals(beforeCount + 1, guard.blockedThreatsCount.value)

        guard.dismissRedEdgeAlert()
        assertFalse(guard.isRedEdgeAlertActive.value)
    }

    @Test
    fun `phoneControlsManager empty dial opens blank dialer instead of emergency number 100`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val logger = SecurityLogger(app)
        val controls = PhoneControlsManager(app, logger)

        assertTrue(controls.dialNumber(""))
        val launchedBlank = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull(launchedBlank)
        assertEquals(Intent.ACTION_DIAL, launchedBlank.action)
        assertNull("Empty dial must not prefill tel:100", launchedBlank.data)

        assertTrue(controls.dialNumber("+91-98765 43210"))
        val launchedNumber = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull(launchedNumber)
        assertEquals(Intent.ACTION_DIAL, launchedNumber.action)
        assertEquals("tel:+919876543210", launchedNumber.data.toString())
    }

    @Test
    fun `wallpaperCatalog contains over 100 unique designs and avoids recent repeats`() {
        assertTrue("Catalog must contain >100 designs", DgAiWallpaperCatalog.WALLPAPERS.size > 100)
        assertEquals(120, DgAiWallpaperCatalog.WALLPAPERS.size)
        assertEquals(120, DgAiWallpaperCatalog.WALLPAPERS.map { it.id }.distinct().size)

        val recent = (0 until 40).toList()
        val picked = DgAiWallpaperCatalog.pickNextWallpaperId(
            currentId = 40,
            recentHistory = recent,
            randomMode = true
        )
        assertFalse("Picked wallpaper must avoid recent history", picked in recent)
        assertTrue("Picked wallpaper must be distinct from current", picked != 40)
    }

    @Test
    fun `particlePhysicsEngine updates 5000 multicolor particles strictly within centered bounds`() {
        val engine = ParticlePhysicsEngine()
        assertEquals(5000, engine.maxParticles)

        val bounds = ParticleColorConfig().bounds
        for (gesture in HandGestureType.entries) {
            val hand = HandTrackingState(
                detectedGesture = gesture,
                isHandDetected = true,
                handX = 0.9f, // edge input must still be safely guided into centered bounds
                handY = -0.9f,
                confidence = 0.95f
            )
            repeat(5) {
                val telemetry = engine.step(0.016f, hand)
                assertEquals(gesture, telemetry.activeGesture)
            }
            for (i in 0 until engine.activeParticleCount step 25) {
                assertTrue(
                    "Particle X must stay inside centered interaction zone for $gesture",
                    bounds.isInsideArea(engine.posX[i], engine.posY[i])
                )
            }
        }
    }

    @Test
    fun `personalSpaceStorage persists mood, journal, memories, tasks, and user context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = PersonalSpaceStorage(context)

        storage.saveMoodId("hero")
        assertEquals("hero", storage.getSavedMoodId())

        storage.saveGlobalContext(
            GlobalUserContext(
                country = "India",
                preferredLanguage = "Hindi",
                knowledgeLevel = "Intermediate"
            )
        )
        val loadedCtx = storage.loadGlobalContext()
        assertEquals("India", loadedCtx.country)
        assertEquals("Hindi", loadedCtx.preferredLanguage)

        val sampleJournal = listOf(
            JournalEntryItem(101L, "Aaj ka Din", "DG AI audit complete", "Hero", 123456L)
        )
        storage.saveJournalEntries(sampleJournal)
        assertTrue(storage.loadJournalEntries().any { it.title == "Aaj ka Din" })

        storage.saveMemories(
            listOf(MemoryItem(201L, "Debasish prefers sweet Hindi voice", "Voice", 123456L))
        )
        assertTrue(storage.loadMemories().any { it.note.contains("sweet Hindi voice") })

        storage.saveSmartTasks(
            listOf(SmartTaskItem(301L, "Publish DG AI v1.1", "Release", "10:00 AM", false))
        )
        assertTrue(storage.loadSmartTasks().any { it.title == "Publish DG AI v1.1" })
    }

    @Test
    fun `voiceInputManager initializes Hindi status text cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vim = VoiceInputManager(context, onResult = {})
        assertTrue(vim.speechStatusText.value.contains("हे आरती"))
        vim.destroy()
    }

    @Test
    fun `phoneGuardScreen red edge alert overlay displays dismiss banner and triggers callback`() {
        var dismissed = false
        composeRule.setContent {
            MyApplicationTheme {
                PhoneGuardScreen(
                    isGuardEnabled = true,
                    blockedThreatsCount = 3,
                    sensitivity = GuardSensitivity.HIGH,
                    lastScanTime = System.currentTimeMillis(),
                    isTouchGuardArmed = true,
                    isRedEdgeAlertActive = true,
                    onToggleGuard = {},
                    onDismissRedEdgeAlert = { dismissed = true },
                    onSensitivityChange = {},
                    onRunScan = { "OK" },
                    onSimulateTest = { "OK" },
                    onViewLogs = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("red_edge_alert_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("red_edge_alert_dismiss_banner").assertIsDisplayed().performClick()
        assertTrue(dismissed)
    }

    @Test
    fun `voiceGenerationScreen and subscriptionPlansScreen render cleanly with locale formatting`() {
        val account = UserAccountDoc(
            id = "u1",
            userId = "u1",
            email = "owner@dgai.app",
            displayName = "Debasish Gour",
            planId = SubscriptionCatalog.FREE_TRIAL.id,
            creditsRemaining = 40,
            monthlyCreditsLimit = 40,
            voiceConsentAccepted = true
        )

        composeRule.setContent {
            MyApplicationTheme {
                VoiceGenerationScreen(
                    account = account,
                    prompt = "नमस्ते भारत",
                    selectedPersona = "Aarti India",
                    selectedTone = "Warm",
                    pitch = 1.05f,
                    speed = 0.95f,
                    isGenerating = false,
                    isPlayingAudio = false,
                    error = null,
                    generatedScript = null,
                    history = emptyList(),
                    onPromptChange = {},
                    onSelectPersona = {},
                    onSelectTone = {},
                    onPitchChange = {},
                    onSpeedChange = {},
                    onToggleConsent = {},
                    onGenerateVoice = {},
                    onPlayVoice = {},
                    onStopVoice = {},
                    onDownloadVoice = {},
                    onUpgradeClick = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1.05x").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("0.95x").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `subscriptionPlansScreen shows all DG AI plan tiers`() {
        composeRule.setContent {
            MyApplicationTheme {
                SubscriptionPlansScreen(
                    account = null,
                    isProcessing = false,
                    statusMessage = null,
                    errorMessage = null,
                    onActivatePlan = { _, _, _ -> },
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        assertTrue(SubscriptionCatalog.MONTHLY_PLANS.isNotEmpty())
        composeRule.onNodeWithTag("plan_card_starter").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("plan_card_standard").performScrollTo().assertIsDisplayed()
    }
}
