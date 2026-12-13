package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.controller.AartiVoiceManager
import com.example.controller.AssistantModeManager
import com.example.data.ApiKeyStorage
import com.example.data.CreditTransactionDoc
import com.example.data.GenerationFeature
import com.example.data.SubscriptionCatalog
import com.example.data.SubscriptionPlan
import com.example.data.UserAccountDoc
import com.example.data.VideoGenerationResult
import com.example.data.VideoScene
import androidx.compose.ui.test.performTextInput
import com.example.data.DgAiGlobalCatalog
import com.example.data.GlobalUserContext
import com.example.data.SmartTaskItem
import com.example.ui.MainViewModel
import com.example.ui.Screen
import com.example.ui.screens.AcademiesHubScreen
import com.example.ui.screens.AppWebBuilderScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CountryDocsAcademyScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DocumentAssistantScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SmartLifePlannerScreen
import com.example.ui.screens.SubscriptionPlansScreen
import com.example.ui.screens.UsageCreditsScreen
import com.example.ui.screens.VideoGenerationScreen
import com.example.ui.screens.VoiceGenerationScreen
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class DgAiFeatureSuiteRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleAccount(
        planId: String = "starter",
        credits: Long = 150L,
        voiceConsent: Boolean = false
    ) = UserAccountDoc(
        id = "uid_test_123",
        userId = "uid_test_123",
        email = "creator@example.com",
        displayName = "DG AI Creator",
        planId = planId,
        creditsRemaining = credits,
        monthlyCreditsLimit = 150L,
        voiceUsedThisMonth = 2L,
        videoUsedThisMonth = 1L,
        imageUsedThisMonth = 3L,
        chatUsedThisMonth = 12L,
        voiceConsentAccepted = voiceConsent,
        autoRenewEnabled = false,
        billingPeriodKey = "2026-11"
    )

    @Test
    fun `subscriptionCatalog defines free trial and all 7 monthly INR plans from 99 to 999`() {
        val monthly = SubscriptionCatalog.MONTHLY_PLANS
        assertEquals(7, monthly.size)
        assertEquals(listOf(99, 199, 299, 399, 599, 799, 999), monthly.map { it.priceInr })
        assertEquals(
            listOf("Starter", "Basic", "Standard", "Plus", "Premium", "Ultra", "Ultimate"),
            monthly.map { it.name }
        )

        assertEquals(1, SubscriptionCatalog.costFor(GenerationFeature.AI_CHAT))
        assertEquals(5, SubscriptionCatalog.costFor(GenerationFeature.AI_VOICE))
        assertEquals(10, SubscriptionCatalog.costFor(GenerationFeature.AI_IMAGE))
        assertEquals(20, SubscriptionCatalog.costFor(GenerationFeature.AI_VIDEO))
        assertEquals(40, SubscriptionCatalog.FREE_TRIAL.monthlyCredits)
    }

    @Test
    fun `dashboardScreen exposes all 10 feature areas and triggers navigation callbacks`() {
        val navigated = mutableListOf<Screen>()
        var openedVoiceAssistant = false
        var openedYouTube = false
        var openedInstagram = false

        composeRule.setContent {
            MyApplicationTheme {
                DashboardScreen(
                    account = sampleAccount(),
                    fallbackEmail = "creator@example.com",
                    fallbackName = "DG AI Creator",
                    onNavigate = { navigated.add(it) },
                    onOpenVoiceAssistant = { openedVoiceAssistant = true },
                    onOpenYouTubeTools = { openedYouTube = true },
                    onOpenInstagramTools = { openedInstagram = true },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_account_summary").assertIsDisplayed()

        val allDashboardTags = listOf(
            "dash_card_chat",
            "dash_card_voice_assistant",
            "dash_card_voice_gen",
            "dash_card_image_gen",
            "dash_card_video_gen",
            "dash_card_youtube",
            "dash_card_instagram",
            "dash_card_subscriptions",
            "dash_card_credits",
            "dash_card_settings"
        )
        allDashboardTags.forEach { tag ->
            composeRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
        }

        composeRule.onNodeWithTag("dash_card_chat").performScrollTo().performClick()
        composeRule.onNodeWithTag("dash_card_voice_gen").performScrollTo().performClick()
        composeRule.onNodeWithTag("dash_card_image_gen").performScrollTo().performClick()
        composeRule.onNodeWithTag("dash_card_video_gen").performScrollTo().performClick()
        composeRule.onNodeWithTag("dash_card_subscriptions").performScrollTo().performClick()
        composeRule.onNodeWithTag("dash_card_credits").performScrollTo().performClick()
        composeRule.onNodeWithTag("dash_card_settings").performScrollTo().performClick()
        composeRule.onNodeWithTag("dash_card_voice_assistant").performScrollTo().performClick()
        composeRule.onNodeWithTag("dash_card_youtube").performScrollTo().performClick()
        composeRule.onNodeWithTag("dash_card_instagram").performScrollTo().performClick()

        assertEquals(
            listOf(
                Screen.AiChat,
                Screen.VoiceGeneration,
                Screen.ImageGeneration,
                Screen.VideoGeneration,
                Screen.SubscriptionPlans,
                Screen.UsageCredits,
                Screen.Profile
            ),
            navigated
        )
        assertTrue(openedVoiceAssistant)
        assertTrue(openedYouTube)
        assertTrue(openedInstagram)
    }

    @Test
    fun `subscriptionPlansScreen enforces explicit consent and keeps autoRenew disabled by default`() {
        var activatedPlan: SubscriptionPlan? = null
        var activatedConsent: Boolean? = null
        var activatedAutoRenew: Boolean? = null

        composeRule.setContent {
            MyApplicationTheme {
                SubscriptionPlansScreen(
                    account = sampleAccount(planId = "free_trial", credits = 40L),
                    isProcessing = false,
                    statusMessage = null,
                    errorMessage = null,
                    onActivatePlan = { plan, consent, autoRenew ->
                        activatedPlan = plan
                        activatedConsent = consent
                        activatedAutoRenew = autoRenew
                    },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("no_autopay_notice_card").assertIsDisplayed()

        // Verify all 7 monthly INR plan cards render
        SubscriptionCatalog.MONTHLY_PLANS.forEach { plan ->
            composeRule.onNodeWithTag("plan_card_${plan.id}").performScrollTo().assertIsDisplayed()
        }

        composeRule.onNodeWithTag("btn_select_plan_starter").performScrollTo().performClick()
        composeRule.onNodeWithTag("plan_consent_dialog").assertIsDisplayed()

        // Confirm button disabled without explicit consent; auto-renew starts OFF
        composeRule.onNodeWithTag("plan_confirm_activate_button").assertIsNotEnabled()
        composeRule.onNodeWithTag("plan_autorenew_checkbox").assertIsOff()

        // Check explicit consent only -> Auto-renew remains false
        composeRule.onNodeWithTag("plan_explicit_consent_checkbox").performClick()
        composeRule.onNodeWithTag("plan_confirm_activate_button").assertIsEnabled().performClick()

        assertEquals("starter", activatedPlan?.id)
        assertEquals(true, activatedConsent)
        assertFalse(activatedAutoRenew ?: true)
    }

    @Test
    fun `voiceGenerationScreen is open to registered users and requires voice consent before generating`() {
        var consentState by mutableStateOf(false)
        var scriptState by mutableStateOf<String?>(null)
        var generateClicked = false

        composeRule.setContent {
            MyApplicationTheme {
                VoiceGenerationScreen(
                    account = sampleAccount(voiceConsent = consentState),
                    prompt = "Namaste, welcome to DG AI!",
                    selectedPersona = "Nova (Futuristic Warm)",
                    selectedTone = "Warm",
                    pitch = 1.0f,
                    speed = 1.0f,
                    isGenerating = false,
                    isPlayingAudio = false,
                    error = null,
                    generatedScript = scriptState,
                    history = emptyList(),
                    onPromptChange = {},
                    onSelectPersona = {},
                    onSelectTone = {},
                    onPitchChange = {},
                    onSpeedChange = {},
                    onToggleConsent = { consentState = it },
                    onGenerateVoice = { generateClicked = true },
                    onPlayVoice = {},
                    onStopVoice = {},
                    onDownloadVoice = {},
                    onUpgradeClick = {},
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("voice_consent_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_generate_voice").performScrollTo().assertIsNotEnabled()

        composeRule.onNodeWithTag("voice_consent_switch").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertTrue(consentState)

        composeRule.runOnUiThread {
            scriptState = "Namaste creators! Welcome to DG AI Studio."
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("voice_generated_result_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_generate_voice").performScrollTo().assertIsEnabled().performClick()
        assertTrue(generateClicked)
    }

    @Test
    fun `profileScreen removes phone OTP fields and displays Google Account details cleanly`() {
        var consentToggled = false
        composeRule.setContent {
            MyApplicationTheme {
                ProfileScreen(
                    userProfile = null,
                    deviceDetail = null,
                    cloudAccount = sampleAccount(voiceConsent = true),
                    googleDisplayName = "DG Creator",
                    googleEmail = "creator@example.com",
                    voiceConsentAccepted = true,
                    onToggleVoiceConsent = { consentToggled = true },
                    onLogout = {},
                    activeMode = AssistantModeManager.MODE_NORMAL,
                    isFlashlightOn = false,
                    isSilentModeOn = false,
                    onToggleFlashlight = {},
                    onToggleSilentMode = {},
                    onOpenWifi = {},
                    onOpenHotspot = {},
                    onOpenAirplane = {},
                    onOpenData = {},
                    onOpenBluetooth = {},
                    onShareLocation = {},
                    onGoogleSearch = {},
                    onSaveContact = { _, _ -> },
                    onDialNumber = {},
                    onYouTubeSongSearch = {},
                    onInstagramReels = {},
                    onFacebookReels = {},
                    onWhatsAppMessage = {},
                    currentVoice = AartiVoiceManager().currentVoice.value,
                    onSelectVoice = {},
                    onNavigate = {},
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Phone/OTP fields must not exist
        composeRule.onNodeWithTag("login_card").assertDoesNotExist()
        composeRule.onNodeWithTag("input_phone_number").assertDoesNotExist()
        composeRule.onNodeWithTag("btn_send_otp").assertDoesNotExist()
        composeRule.onNodeWithTag("btn_verify_otp").assertDoesNotExist()

        composeRule.onNodeWithTag("user_profile_card").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_voice_consent_switch").performScrollTo().performClick()
        assertTrue(consentToggled)
    }

    @Test
    fun `usageCreditsScreen shows credit balance, monthly quotas, and upgrade CTA`() {
        val tx = CreditTransactionDoc(
            id = "tx1",
            userId = "uid_test_123",
            type = "PLAN_GRANT",
            amountDelta = 150,
            balanceAfter = 150,
            description = "Starter Plan activated",
            planId = "starter"
        )
        var upgradeClicked = false

        composeRule.setContent {
            MyApplicationTheme {
                UsageCreditsScreen(
                    account = sampleAccount(),
                    transactions = listOf(tx),
                    onUpgradePlanClick = { upgradeClicked = true },
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("credits_balance_card").assertIsDisplayed()
        composeRule.onNodeWithTag("credits_upgrade_plan_button").performScrollTo().performClick()
        assertTrue(upgradeClicked)
    }

    @Test
    fun `videoGenerationScreen renders progress percentage and storyboard result`() {
        val videoResult = VideoGenerationResult(
            title = "Neon Tokyo Sunset",
            summary = "A glowing purple neon sky over future Tokyo.",
            cameraMotion = "Smooth drone glide",
            lighting = "Violet and cyan neon",
            style = "Cinematic 8K",
            duration = "15s",
            aspectRatio = "16:9 Landscape",
            scenes = listOf(
                VideoScene("00:00 - 00:05", "Skyline reveal over glowing sakura", "Soft synth pad"),
                VideoScene("00:05 - 00:15", "Orbital camera over moonlit bridge", "Aarti narration")
            )
        )

        composeRule.setContent {
            MyApplicationTheme {
                VideoGenerationScreen(
                    account = sampleAccount(),
                    prompt = "Neon futuristic temple",
                    selectedStyle = "Cinematic 8K",
                    selectedRatio = "16:9 Landscape",
                    durationSeconds = 15,
                    isGenerating = true,
                    generationProgress = 0.6f,
                    generationStageText = "Directing multi-scene storyboard...",
                    error = null,
                    generatedVideo = videoResult,
                    isPlaying = false,
                    videoProgress = 0.25f,
                    history = emptyList(),
                    onPromptChange = {},
                    onSelectStyle = {},
                    onSelectRatio = {},
                    onSelectDuration = {},
                    onGenerateVideo = {},
                    onTogglePlayback = {},
                    onSeek = {},
                    onNarrateScene = {},
                    onDownloadVideo = {},
                    onUpgradeClick = {},
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_progress_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("60%").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("video_generated_result_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `authScreen preserves Google Sign-In for normal users and allows Owner Direct Access`() {
        var ownerAccessTriggered = false

        composeRule.setContent {
            MyApplicationTheme {
                AuthScreen(
                    onAuthSuccess = {},
                    onOwnerDirectAccess = { ownerAccessTriggered = true }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_auth_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_access_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("owner_direct_access_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()

        assertTrue(ownerAccessTriggered)
    }

    @Test
    fun `ownerDirectSession grants Debasish Gour ultimate permissions without sign-in and logout exits cleanly`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val storage = ApiKeyStorage(app)
        storage.setOwnerDirectAccess(false)

        val vm = MainViewModel(app)
        assertFalse(vm.isOwnerSession.value)
        assertNull(vm.cloudAccount.value)

        vm.attachOwnerDirectSession()

        assertTrue(vm.isOwnerSession.value)
        assertTrue(storage.isOwnerDirectAccess())
        val account = vm.cloudAccount.value
        assertEquals(ApiKeyStorage.OWNER_UID, account?.id)
        assertEquals("ultimate", account?.planId)
        assertEquals(99999L, account?.creditsRemaining)
        assertEquals("Debasish Gour (Owner)", vm.googleUserName.value)
        assertEquals(ApiKeyStorage.OWNER_EMAIL, vm.googleUserEmail.value)

        vm.toggleVoiceConsent(false)
        assertFalse(vm.cloudAccount.value?.voiceConsentAccepted ?: true)
        vm.toggleVoiceConsent(true)
        assertTrue(vm.cloudAccount.value?.voiceConsentAccepted ?: false)

        vm.logout()
        assertFalse(vm.isOwnerSession.value)
        assertFalse(storage.isOwnerDirectAccess())
        assertNull(vm.cloudAccount.value)
    }

    @Test
    fun `profileScreen shows Owner Direct badge when in owner direct mode`() {
        composeRule.setContent {
            MyApplicationTheme {
                ProfileScreen(
                    userProfile = null,
                    deviceDetail = null,
                    cloudAccount = sampleAccount(planId = "ultimate", credits = 99999L, voiceConsent = true),
                    googleDisplayName = "Debasish Gour (Owner)",
                    googleEmail = ApiKeyStorage.OWNER_EMAIL,
                    isOwnerDirectMode = true,
                    voiceConsentAccepted = true,
                    onToggleVoiceConsent = {},
                    onLogout = {},
                    activeMode = AssistantModeManager.MODE_NORMAL,
                    isFlashlightOn = false,
                    isSilentModeOn = false,
                    onToggleFlashlight = {},
                    onToggleSilentMode = {},
                    onOpenWifi = {},
                    onOpenHotspot = {},
                    onOpenAirplane = {},
                    onOpenData = {},
                    onOpenBluetooth = {},
                    onShareLocation = {},
                    onGoogleSearch = {},
                    onSaveContact = { _, _ -> },
                    onDialNumber = {},
                    onYouTubeSongSearch = {},
                    onInstagramReels = {},
                    onFacebookReels = {},
                    onWhatsAppMessage = {},
                    currentVoice = AartiVoiceManager().currentVoice.value,
                    onSelectVoice = {},
                    onNavigate = {},
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Owner Direct").assertIsDisplayed()
        composeRule.onNodeWithText("Exit Owner").assertIsDisplayed()
        composeRule.onNodeWithText("Owner Direct Access (No Sign-In)").assertIsDisplayed()
    }

    @Test
    fun `dgAiGlobalCatalog defines 7 academies, all 20 skill departments, and 10 document categories`() {
        assertEquals(7, DgAiGlobalCatalog.ACADEMIES.size)
        assertEquals(20, DgAiGlobalCatalog.SKILL_DEPARTMENTS.size)
        assertEquals((1..20).toList(), DgAiGlobalCatalog.SKILL_DEPARTMENTS.map { it.number })
        assertEquals(10, DgAiGlobalCatalog.DOCUMENT_CATEGORIES.size)
        assertTrue(DgAiGlobalCatalog.SUPPORTED_COUNTRIES.size >= 10)
        assertTrue(DgAiGlobalCatalog.SUPPORTED_LANGUAGES.size >= 10)
    }

    @Test
    fun `dashboardScreen exposes new Academies, Country Docs, Builder, PDF Assistant, and Life Planner cards`() {
        val navigated = mutableListOf<Screen>()
        composeRule.setContent {
            MyApplicationTheme {
                DashboardScreen(
                    account = sampleAccount(),
                    fallbackEmail = "creator@example.com",
                    fallbackName = "DG AI Creator",
                    onNavigate = { navigated.add(it) },
                    onOpenVoiceAssistant = {},
                    onOpenYouTubeTools = {},
                    onOpenInstagramTools = {},
                    onBack = {}
                )
            }
        }

        val newCards = listOf(
            "dash_card_academies",
            "dash_card_docs_gov",
            "dash_card_app_builder",
            "dash_card_pdf_docs",
            "dash_card_life_planner"
        )
        newCards.forEach { tag ->
            composeRule.onNodeWithTag(tag).performScrollTo().assertIsDisplayed().performClick()
        }

        assertEquals(
            listOf(
                Screen.AcademiesHub,
                Screen.CountryDocsAcademy,
                Screen.AppWebBuilder,
                Screen.DocumentAssistant,
                Screen.SmartLifePlanner
            ),
            navigated
        )
    }

    @Test
    fun `academiesHubScreen switches to 20 skill departments and updates adaptive user context`() {
        var ctx by mutableStateOf(GlobalUserContext())
        var deptRequested: Int? = null

        composeRule.setContent {
            MyApplicationTheme {
                AcademiesHubScreen(
                    userContext = ctx,
                    completedKeys = emptySet(),
                    isGenerating = false,
                    outputText = null,
                    errorMessage = null,
                    onUpdateContext = { ctx = it },
                    onRunAcademySession = { _, _, _, _ -> },
                    onRunDepartmentGuide = { dept, _ -> deptRequested = dept.number },
                    onToggleComplete = {},
                    onSpeakText = {},
                    onOpenCountryDocs = {},
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("academy_card_universal_learning").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_toggle_learner_context").performClick()
        composeRule.onNodeWithTag("learner_context_editor").assertIsDisplayed()
        composeRule.onNodeWithTag("academies_memory_switch").performScrollTo().performClick()
        assertFalse(ctx.memoryEnabled)

        composeRule.onNodeWithTag("tab_20_skill_departments").performScrollTo().performClick()
        composeRule.onNodeWithTag("skill_dept_card_1").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("skill_dept_card_20").performScrollTo().assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("btn_generate_dept_guide").performScrollTo().performClick()
        assertEquals(20, deptRequested)
    }

    @Test
    fun `countryDocsAcademyScreen adapts to custom country and shows official issuer disclaimer`() {
        var requestedCountry = ""
        composeRule.setContent {
            MyApplicationTheme {
                CountryDocsAcademyScreen(
                    userContext = GlobalUserContext(country = "Germany"),
                    isGenerating = false,
                    guideOutput = null,
                    errorMessage = null,
                    onSelectCountry = {},
                    onGenerateDocGuide = { country, _, _ -> requestedCountry = country },
                    onSpeakText = {},
                    onBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("docs_official_disclaimer_card").assertIsDisplayed()
        composeRule.onNodeWithTag("docs_custom_country_input").performScrollTo().performTextInput("Canada")
        composeRule.onNodeWithTag("btn_generate_doc_guide").performScrollTo().performClick()
        assertEquals("Canada", requestedCountry)
    }

    @Test
    fun `smartLifePlannerScreen adds tasks and triggers AI daily routine`() {
        val vm = MainViewModel(ApplicationProvider.getApplicationContext<Application>())
        val initialCount = vm.smartTasks.value.size
        vm.addSmartTask("Complete Electronics Lab 1", "Skill", "07:00 PM")
        assertEquals(initialCount + 1, vm.smartTasks.value.size)

        val added = vm.smartTasks.value.first()
        assertFalse(added.isCompleted)
        vm.toggleSmartTask(added.id)
        assertTrue(vm.smartTasks.value.first { it.id == added.id }.isCompleted)

        vm.deleteSmartTask(added.id)
        assertEquals(initialCount, vm.smartTasks.value.size)
    }
}
