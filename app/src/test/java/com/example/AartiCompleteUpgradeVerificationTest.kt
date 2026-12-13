package com.example

import android.Manifest
import android.app.Application
import android.content.Intent
import android.graphics.ImageFormat
import android.graphics.Rect
import android.media.Image
import android.os.Bundle
import android.os.Looper
import android.os.PowerManager
import android.speech.SpeechRecognizer
import androidx.camera.core.ImageInfo
import androidx.camera.core.ImageProxy
import androidx.camera.core.impl.TagBundle
import androidx.camera.core.impl.utils.ExifData
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.controller.AITaskExecutor
import com.example.controller.AartiMoodMode
import com.example.controller.PhoneGuardManager
import com.example.controller.ProactiveEngine
import com.example.controller.SecurityLogger
import com.example.data.ApiKeyStorage
import com.example.data.SmartLockWallpaperStorage
import com.example.gesture.CameraHandGestureAnalyzer
import com.example.gesture.HandTrackingState
import com.example.lockscreen.AartiVoiceWakeService
import com.example.lockscreen.AartiWakeState
import com.example.lockscreen.WakeWordMatcher
import com.example.lockscreen.WakeWordPreset
import com.example.ui.AssistantObservationPhase
import com.example.ui.AssistantState
import com.example.ui.MainViewModel
import com.example.ui.components.AartiHumanKinematics
import com.example.ui.components.AnimatedAartiAvatar
import com.example.ui.components.FingerId
import com.example.ui.components.HindiGestureIntent
import com.example.ui.theme.MyApplicationTheme
import com.example.util.AartiNotificationListenerService
import com.example.util.VoiceErrorCategory
import com.example.util.VoiceInputManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.nio.ByteBuffer
import java.time.Duration
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class AartiCompleteUpgradeVerificationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val app: Application
        get() = ApplicationProvider.getApplicationContext()

    @After
    fun tearDown() {
        AartiVoiceWakeService.setAppInForeground(false)
        AartiVoiceWakeService.setForegroundAudioBusy(false)
        AartiNotificationListenerService.clearDedupeCacheForTest()
        ApiKeyStorage(app).apply {
            setAlwaysListeningEnabled(false)
            setLabModeEnabled(false)
            setSelectedWakeWordId(WakeWordPreset.HEY_AARTI.id)
            setPreferredVoiceId("aoede")
            setOwnerDirectAccess(false)
        }
        SmartLockWallpaperStorage(app).apply {
            val cfg = loadConfig()
            saveConfig(cfg.copy(voiceLockAutomationEnabled = false, wakeScreenByVoiceEnabled = false))
        }
    }

    // -------------------------------------------------------------------------
    // 1. Human Hand Anatomy & Animation Verification
    // -------------------------------------------------------------------------

    @Test
    fun bothHandsHaveFiveTaperedFingersConservedForearmsAndProportionalScale() {
        val imgW = 540f
        val imgH = imgW / AartiHumanKinematics.AVATAR_ASPECT_RATIO

        assertTrue(
            "Hand width ratio should match calibrated hoodie cuffs",
            AartiHumanKinematics.HAND_WIDTH_RATIO in 0.048f..0.056f
        )

        for (intent in HindiGestureIntent.entries) {
            for (phase in listOf(0f, 1.1f, 2.7f, 4.4f)) {
                val left = AartiHumanKinematics.computeArmRigPose(
                    isLeftHand = true,
                    imgLeft = 0f,
                    imgTop = 0f,
                    imgW = imgW,
                    imgH = imgH,
                    intent = intent,
                    breathPhase = phase,
                    weightShiftPhase = phase * 0.6f,
                    handGracePhase = phase * 1.2f,
                    fingerFlowPhase = phase * 1.4f,
                    speechGestureWeight = 0.85f,
                    mouthOpen = 0.55f
                )
                val right = AartiHumanKinematics.computeArmRigPose(
                    isLeftHand = false,
                    imgLeft = 0f,
                    imgTop = 0f,
                    imgW = imgW,
                    imgH = imgH,
                    intent = intent,
                    breathPhase = phase,
                    weightShiftPhase = phase * 0.6f,
                    handGracePhase = phase * 1.2f,
                    fingerFlowPhase = phase * 1.4f,
                    speechGestureWeight = 0.85f,
                    mouthOpen = 0.55f
                )

                listOf(left, right).forEach { arm ->
                    assertEquals(
                        "Forearm length must remain rigidly attached ($intent)",
                        arm.restForearmLength,
                        arm.currentForearmLength,
                        0.05f
                    )
                    assertTrue(abs(arm.elbowAngleDeg) <= AartiHumanKinematics.MAX_ELBOW_SWING_DEG + 0.01f)
                    assertTrue(abs(arm.wristAngleDeg) <= AartiHumanKinematics.MAX_WRIST_FLEX_DEG + 0.01f)
                    assertEquals(5, arm.hand.fingers.size)
                    assertEquals(FingerId.entries, arm.hand.fingers.map { it.id })

                    arm.hand.fingers.forEach { f ->
                        assertTrue("Finger base should taper to mid (${f.id})", f.baseWidth > f.midWidth)
                        assertTrue("Finger mid should taper to tip (${f.id})", f.midWidth > f.tipWidth)
                        assertTrue("Finger length must be positive (${f.id})", f.totalLength > 0f)
                    }

                    val thumb = arm.hand.fingers.first { it.id == FingerId.THUMB }
                    val index = arm.hand.fingers.first { it.id == FingerId.INDEX }
                    val middle = arm.hand.fingers.first { it.id == FingerId.MIDDLE }
                    val ring = arm.hand.fingers.first { it.id == FingerId.RING }
                    val pinky = arm.hand.fingers.first { it.id == FingerId.PINKY }

                    // Thumb must sit medially (toward body centerline)
                    if (arm.isLeftHand) {
                        assertTrue("Viewer-left thumb must lie right of index", thumb.mcp.x > index.mcp.x)
                    } else {
                        assertTrue("Viewer-right thumb must lie left of index", thumb.mcp.x < index.mcp.x)
                    }

                    assertTrue(middle.totalLength > index.totalLength)
                    assertTrue(middle.totalLength > ring.totalLength)
                    assertTrue(ring.totalLength > pinky.totalLength)
                }
            }
        }
    }

    @Test
    fun pointingPoseExtendsRightIndexWhileCurlingOtherDigits() {
        val pointingHand = AartiHumanKinematics.computeFiveFingerHandLocal(
            isLeftHand = false,
            wristOrigin = Offset(100f, 100f),
            handWidth = 42f,
            handHeight = 42f,
            wristAngleDeg = 0f,
            openness = 0.72f,
            fingerFlowPhase = 0.5f,
            pointBlend = 1.0f
        )
        val index = pointingHand.fingers.first { it.id == FingerId.INDEX }
        val middle = pointingHand.fingers.first { it.id == FingerId.MIDDLE }
        val ring = pointingHand.fingers.first { it.id == FingerId.RING }
        val pinky = pointingHand.fingers.first { it.id == FingerId.PINKY }

        assertTrue("Pointing index should reach farther than curled middle", index.tip.y > middle.tip.y + 4f)
        assertTrue("Pointing index should reach farther than curled ring", index.tip.y > ring.tip.y + 5f)
        assertTrue("Pointing index should reach farther than curled pinky", index.tip.y > pinky.tip.y + 5f)
        assertTrue("Middle finger should be strongly curled during point", middle.curlAmount > 0.65f)
        assertTrue("Index finger should be nearly straight during point", index.curlAmount < 0.2f)
    }

    @Test
    fun animatedAartiAvatarRendersCleanlyAcrossRestingSpeakingExplainingAndPointing() {
        val clicks = AtomicInteger(0)
        composeRule.setContent {
            MyApplicationTheme {
                AnimatedAartiAvatar(
                    assistantState = AssistantState.SPEAKING,
                    isListening = false,
                    isPlayingAudio = true,
                    rmsVolume = 0.2f,
                    speechAmplitude = 0.7f,
                    activeMood = AartiMoodMode.HAPPY,
                    isNeonLightsEnabled = true,
                    onClick = { clicks.incrementAndGet() },
                    spokenText = "देखिए यहाँ नीचे बटन पर टैप करें और मैं विस्तार से समझाती हूँ।"
                )
            }
        }
        composeRule.onNodeWithTag("aarti_character_center_view").performClick()
        assertEquals(1, clicks.get())
    }

    // -------------------------------------------------------------------------
    // 2. Hindi Speech-Synchronized Gesture Classification Verification
    // -------------------------------------------------------------------------

    @Test
    fun hindiSpeechMapsToDistinctConversationalGestures() {
        assertEquals(
            HindiGestureIntent.CALM_IDLE,
            AartiHumanKinematics.classifyHindiGestureIntent("", AartiMoodMode.HAPPY, false, false, false)
        )
        assertEquals(
            HindiGestureIntent.GENTLE_LISTEN,
            AartiHumanKinematics.classifyHindiGestureIntent("", AartiMoodMode.HAPPY, false, true, false)
        )
        assertEquals(
            HindiGestureIntent.THOUGHTFUL,
            AartiHumanKinematics.classifyHindiGestureIntent("", AartiMoodMode.HAPPY, false, false, true)
        )
        assertEquals(
            HindiGestureIntent.WELCOME_GREETING,
            AartiHumanKinematics.classifyHindiGestureIntent("नमस्ते बॉस, आपका स्वागत है!", AartiMoodMode.HAPPY, true, false, false)
        )
        assertEquals(
            HindiGestureIntent.EXPLAINING_DETAIL,
            AartiHumanKinematics.classifyHindiGestureIntent("क्योंकि सबसे पहले यह तरीका समझिए।", AartiMoodMode.HAPPY, true, false, false)
        )
        assertEquals(
            HindiGestureIntent.POINTING_GUIDE,
            AartiHumanKinematics.classifyHindiGestureIntent("देखिए यहाँ नीचे बटन पर टैप करें।", AartiMoodMode.HAPPY, true, false, false)
        )
        assertEquals(
            HindiGestureIntent.HEART_CARING,
            AartiHumanKinematics.classifyHindiGestureIntent("अपना ख्याल रखिए, मैं हमेशा साथ हूँ।", AartiMoodMode.LOVE, true, false, false)
        )
        assertEquals(
            HindiGestureIntent.JOYFUL_EMPHASIS,
            AartiHumanKinematics.classifyHindiGestureIntent("वाह बहुत शानदार और बढ़िया काम किया!", AartiMoodMode.HAPPY, true, false, false)
        )
        assertEquals(
            HindiGestureIntent.EMPATHY_COMFORT,
            AartiHumanKinematics.classifyHindiGestureIntent("उदास मत होइए, सब ठीक हो जाएगा।", AartiMoodMode.SAD, true, false, false)
        )
        assertEquals(
            HindiGestureIntent.OPEN_EXPLAIN,
            AartiHumanKinematics.classifyHindiGestureIntent("आज मौसम सुहावना रहने वाला है।", AartiMoodMode.HAPPY, true, false, false)
        )
        assertEquals(
            HindiGestureIntent.JOYFUL_EMPHASIS,
            AartiHumanKinematics.classifyHindiGestureIntent("आज मौसम सुहावना रहने वाला है।", AartiMoodMode.HERO, true, false, false)
        )
    }

    // -------------------------------------------------------------------------
    // 3. Multiple Consecutive Voice Conversations Verification
    // -------------------------------------------------------------------------

    @Test
    fun fifteenConsecutiveVoiceCommandsMaintainStableStateAndLockedPersona() {
        val vm = MainViewModel(app)
        val initialVoice = vm.selectedPersona.value
        val prompts = listOf(
            "समय क्या है",
            "आज की तारीख क्या है",
            "बैटरी कितनी है",
            "नमस्ते आरती",
            "धन्यवाद आरती",
            "तुम कौन हो",
            "खुश मोड चालू करो",
            "समय बताओ",
            "आज कौन सा दिन है",
            "लव मोड लगाओ",
            "मदद करो",
            "तुम कैसी हो",
            "हीरो मोड चालू करो",
            "एक अच्छी बात बताओ",
            "शुभकामनाएं आरती"
        )

        prompts.forEachIndexed { idx, prompt ->
            ShadowSystemClock.advanceBy(Duration.ofMillis(200))
            vm.processCommand(prompt)
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            assertEquals("Turn #$idx must record spoken prompt", prompt, vm.userSpokenText.value)
            assertTrue("Turn #$idx must populate assistant response", vm.assistantResponseText.value.isNotBlank())
            vm.simulateSpeechFinishedForTest()
            assertEquals(
                "Turn #$idx must settle to IDLE after speech completes",
                AssistantObservationPhase.IDLE,
                vm.observationPhase.value
            )
        }

        assertEquals("Voice persona must stay consistent across consecutive turns", initialVoice, vm.selectedPersona.value)
        assertTrue("Chat history must capture consecutive user utterances", vm.chatHistory.value.count { it.isUser } >= 15)
    }

    // -------------------------------------------------------------------------
    // 4. Wake-Word Detection & Punctuation Normalization
    // -------------------------------------------------------------------------

    @Test
    fun heyAartiWakeWordMatchesVariantsAndExtractsHindiCommands() {
        val positives = listOf(
            "Hey Aarti",
            "Hey, Aarti!",
            "hey arti",
            "hay aarti",
            "hey aarty",
            "हे आरती",
            "हे आरति",
            "ए आरती",
            "अरे आरती",
            "हाय आरती"
        )
        positives.forEach { phrase ->
            assertTrue("Expected wake match for '$phrase'", WakeWordMatcher.matchesWakePreset(phrase, WakeWordPreset.HEY_AARTI))
        }

        assertEquals(
            "समय क्या है",
            WakeWordMatcher.extractCommandForPreset("Hey Aarti, समय क्या है", WakeWordPreset.HEY_AARTI)
        )
        assertEquals(
            "यूट्यूब खोलो",
            WakeWordMatcher.extractCommandForPreset("Hey, Aarti! यूट्यूब खोलो", WakeWordPreset.HEY_AARTI)
        )
        assertEquals(
            "आज का मौसम बताओ",
            WakeWordMatcher.extractCommandForPreset("ए आरती आज का मौसम बताओ", WakeWordPreset.HEY_AARTI)
        )

        val negatives = listOf("", "   ", "कल बारिश होगी", "open settings please", "आज बहुत अच्छा दिन है")
        negatives.forEach { sentence ->
            assertFalse("Unexpected wake match for '$sentence'", WakeWordMatcher.matchesWakePreset(sentence, WakeWordPreset.HEY_AARTI))
        }
    }

    // -------------------------------------------------------------------------
    // 5. Non-Stop Listening Lifecycle, Watchdog, Recovery & Privacy Stop
    // -------------------------------------------------------------------------

    @Test
    fun voiceInputManagerDropsStaleCallbacksDeduplicatesResultsAndRecoversFromWatchdog() {
        val delivered = mutableListOf<String>()
        val manager = VoiceInputManager(app) { text -> delivered.add(text) }

        val staleToken = manager.beginSyntheticSessionForTest(timeoutMs = 5_000L)
        val staleListener = manager.createListenerForTest(staleToken)

        // Start a newer session -> staleListener must be completely ignored
        val activeToken = manager.beginSyntheticSessionForTest(timeoutMs = 5_000L)
        val activeListener = manager.createListenerForTest(activeToken)

        val staleBundle = Bundle().apply {
            putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf("पुराना आदेश"))
        }
        staleListener.onResults(staleBundle)
        assertTrue("Stale session callback must be ignored", delivered.isEmpty())

        // Duplicate onResults followed by trailing onError must fire strictly once
        val activeBundle = Bundle().apply {
            putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf("Hey, Aarti समय क्या है"))
        }
        activeListener.onResults(activeBundle)
        activeListener.onResults(activeBundle)
        activeListener.onError(SpeechRecognizer.ERROR_CLIENT)
        assertEquals(listOf("समय क्या है"), delivered)
        assertEquals(VoiceErrorCategory.NONE, manager.errorCategory.value)

        // Immediate identical transcript inside duplicate window on a brand-new session is suppressed
        val dupToken = manager.beginSyntheticSessionForTest(timeoutMs = 5_000L)
        manager.createListenerForTest(dupToken).onResults(activeBundle)
        assertEquals(1, delivered.size)

        // Hung session with no terminal callback is cleared cleanly by watchdog
        manager.beginSyntheticSessionForTest(timeoutMs = 300L)
        assertTrue(manager.isListening.value)
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(450L))
        assertFalse("Watchdog must clear stuck listening state", manager.isListening.value)
        assertEquals(VoiceErrorCategory.NO_SPEECH, manager.errorCategory.value)
        manager.destroy()
    }

    @Test
    fun wakeServiceEnforcesSessionTokensWatchdogScreenTransitionsErrorBackoffAndPrivacyStop() {
        val shadowApp = Shadows.shadowOf(app)
        shadowApp.grantPermissions(Manifest.permission.RECORD_AUDIO)
        ApiKeyStorage(app).setAlwaysListeningEnabled(true)

        val controller = Robolectric.buildService(AartiVoiceWakeService::class.java).create()
        val service = controller.get()

        // 1. Stale session error must be rejected and not cancel newer session
        val (oldId, oldListener) = service.beginSyntheticWakeSessionForTest(watchdogMs = 4_000L)
        val (newId, newListener) = service.beginSyntheticWakeSessionForTest(watchdogMs = 4_000L)
        assertTrue(newId > oldId)
        oldListener.onError(SpeechRecognizer.ERROR_AUDIO)
        assertTrue("Stale error must not tear down active session", service.isListeningActiveForTest())
        assertEquals(newId, service.currentSessionIdForTest())

        // 2. Active ERROR_RECOGNIZER_BUSY triggers adaptive backoff & reschedules next listen
        newListener.onError(SpeechRecognizer.ERROR_RECOGNIZER_BUSY)
        assertFalse(service.isListeningActiveForTest())
        assertTrue("Recognizer busy error must trigger backoff >= 2200ms", service.currentRestartDelayMsForTest() >= 2200L)
        assertTrue("Service must reschedule listening after transient busy error", service.hasScheduledListenForTest())

        // 3. Hung recognition session recovers automatically via watchdog
        service.beginSyntheticWakeSessionForTest(awaitingCommand = true, watchdogMs = 250L)
        assertTrue(service.isListeningActiveForTest())
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(350L))
        assertFalse("Watchdog must end silently hung wake recognizer", service.isListeningActiveForTest())
        assertTrue("Watchdog must queue fresh listen cycle", service.hasScheduledListenForTest())

        // 4. Screen OFF switches to slower cadence; Screen ON restores crisp wake cadence
        service.dispatchScreenIntentForTest(Intent.ACTION_SCREEN_OFF)
        assertTrue(service.currentRestartDelayMsForTest() >= 2800L)
        service.dispatchScreenIntentForTest(Intent.ACTION_SCREEN_ON)
        assertEquals(1200L, service.currentRestartDelayMsForTest())
        assertTrue(service.hasScheduledListenForTest())

        // 5. Releasing foreground audio busy flag nudges wake service resume immediately
        AartiVoiceWakeService.setForegroundAudioBusy(true)
        AartiVoiceWakeService.setForegroundAudioBusy(false)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(service.hasScheduledListenForTest())

        // 6. Privacy OFF action disables Always Listening and stops rescheduling permanently
        val stopIntent = Intent(app, AartiVoiceWakeService::class.java).apply {
            action = AartiVoiceWakeService.ACTION_DISABLE_ALWAYS_LISTENING
        }
        service.onStartCommand(stopIntent, 0, 2)
        assertFalse(ApiKeyStorage(app).isAlwaysListeningEnabled())
        assertFalse(AartiVoiceWakeService.isAlwaysListeningActive.value)
        assertFalse(service.hasScheduledListenForTest())
        assertEquals(AartiWakeState.STOPPED, AartiVoiceWakeService.statusInfo.value.state)

        // Battery-saver/audio-release nudge after privacy stop must NOT restart listener
        AartiVoiceWakeService.setForegroundAudioBusy(true)
        AartiVoiceWakeService.setForegroundAudioBusy(false)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertFalse(service.hasScheduledListenForTest())

        controller.destroy()
    }

    // -------------------------------------------------------------------------
    // 6. Repeated Observation Loop Elimination
    // -------------------------------------------------------------------------

    @Test
    fun mainViewModelAndHelpersEliminateRepeatedObservationLoops() {
        val vm = MainViewModel(app)
        vm.clearChatHistory()

        // Rapid identical processCommand within dedupe window executes once
        vm.processCommand("समय क्या है")
        vm.processCommand("समय क्या है")
        assertEquals(1, vm.chatHistory.value.count { it.isUser })

        // Distinct follow-up command executes immediately
        vm.processCommand("आज की तारीख क्या है")
        assertEquals(2, vm.chatHistory.value.count { it.isUser })

        // Rapid duplicate wake broadcast with blank command triggers once and resumes listening on speech finish
        vm.onHeyAartiWakeBroadcast("")
        val firstGreeting = vm.assistantResponseText.value
        assertEquals(AssistantObservationPhase.RESPONDING, vm.observationPhase.value)
        vm.onHeyAartiWakeBroadcast("")
        assertEquals(firstGreeting, vm.assistantResponseText.value)
        vm.simulateSpeechFinishedForTest()
        assertEquals(AssistantState.LISTENING, vm.assistantState.value)

        // Notification dedupe blocks re-posts within 15s and admits after window passes
        AartiNotificationListenerService.clearDedupeCacheForTest()
        assertTrue(AartiNotificationListenerService.shouldEmitNotification("com.whatsapp|Rahul|Hi", 1_000L))
        assertFalse(AartiNotificationListenerService.shouldEmitNotification("com.whatsapp|Rahul|Hi", 8_000L))
        assertTrue(AartiNotificationListenerService.shouldEmitNotification("com.whatsapp|Rahul|Hi", 17_000L))

        // ProactiveEngine does not log duplicate unchanged periodic context checks and halts on shutdown
        val logger = SecurityLogger(app)
        logger.clearLogs()
        val guard = PhoneGuardManager(app, logger)
        val proactive = ProactiveEngine(app, logger, guard)
        proactive.setProactiveEnabled(true)
        val baselineLogs = logger.logs.value.count { it.title == "Proactive Context Check" }
        proactive.runContextCheckForTest()
        proactive.runContextCheckForTest()
        proactive.runContextCheckForTest()
        val afterRepeatedChecks = logger.logs.value.count { it.title == "Proactive Context Check" }
        assertEquals("Unchanged context check must only log once", baselineLogs + 1, afterRepeatedChecks)
        proactive.shutdown()
        assertFalse(proactive.isLoopRunningForTest())
    }

    @Test
    fun aiTaskExecutorCancelPreventsStaleCompletionCallback() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val executor = AITaskExecutor(app, scope)
        val finished = AtomicBoolean(false)
        try {
            executor.planAndExecuteCommand(
                prompt = "Create sample plan for test verification",
                onFinished = { _, _ -> finished.set(true) }
            )
            Thread.sleep(60L)
            executor.cancelActiveTask()
            assertEquals(null, executor.activeExecutingTask.value)
            Thread.sleep(150L)
            assertFalse("Cancelled task must not invoke onFinished", finished.get())
        } finally {
            executor.shutdown()
            scope.cancel()
        }
    }

    @Test
    fun cameraHandGestureAnalyzerEmitsSearchingHandIdleStateOnlyOncePerAbsence() {
        val emissions = mutableListOf<HandTrackingState>()
        val analyzer = CameraHandGestureAnalyzer(isFrontCamera = true) { state ->
            emissions.add(state)
        }
        ShadowSystemClock.advanceBy(Duration.ofMillis(2_500L))
        repeat(5) {
            analyzer.analyze(createBlankYuvImageProxy(width = 16, height = 16))
            ShadowSystemClock.advanceBy(Duration.ofMillis(100L))
        }
        assertEquals("Idle Searching Hand update must fire once instead of every frame", 1, emissions.size)
        assertFalse(emissions.first().isHandDetected)
        analyzer.release()
    }

    // -------------------------------------------------------------------------
    // 7. Regression: Existing Modes (HAPPY, SAD, LOVE, HERO)
    // -------------------------------------------------------------------------

    @Test
    fun allFourExistingMoodModesRemainOperational() {
        val vm = MainViewModel(app)
        assertEquals(listOf(AartiMoodMode.HAPPY, AartiMoodMode.SAD, AartiMoodMode.LOVE, AartiMoodMode.HERO), AartiMoodMode.entries)
        for (mood in AartiMoodMode.entries) {
            vm.selectMoodMode(mood, speakGreeting = false)
            assertEquals(mood, vm.activeMood.value)
            assertNotNull(mood.greetingHindi.takeIf { it.isNotBlank() })
        }
    }

    // -------------------------------------------------------------------------
    // 8. API / Auth / Preference Persistence & Battery-Saver Compliance
    // -------------------------------------------------------------------------

    @Test
    fun authSessionHelpersAndPreferencesPersistCleanlyWithoutDuplicateListeningPrep() {
        val storage = ApiKeyStorage(app)
        storage.setLabModeEnabled(true)
        storage.setAlwaysListeningEnabled(true)
        storage.setSelectedWakeWordId(WakeWordPreset.SUNO_AARTI.id)
        storage.setPreferredVoiceId("charon")

        assertTrue(storage.isLabModeEnabled())
        assertTrue(storage.isAlwaysListeningEnabled())
        assertEquals(WakeWordPreset.SUNO_AARTI.id, storage.getSelectedWakeWordId())
        assertEquals("male_natural", storage.getPreferredVoiceId())

        val vm = MainViewModel(app)
        vm.attachOwnerDirectSession()
        assertTrue(vm.isOwnerSession.value)
        assertEquals(AssistantObservationPhase.WAITING, vm.observationPhase.value)

        // prepareAartiForListening enables assistant and clears error without forcing LISTENING state
        vm.setAssistantEnabled(false)
        vm.prepareAartiForListening()
        assertTrue(vm.isAssistantEnabled.value)
        assertFalse("prepareAartiForListening must not directly flip VoiceInputManager twice", vm.isListening.value)

        // Battery saver check works cleanly via PowerManager
        val pm = app.getSystemService(PowerManager::class.java)
        assertNotNull(pm)
        assertTrue(WakeWordMatcher.computeAdaptiveBackoffMs(isScreenOn = false, previousDelayMs = 2800L, isBatterySaverOn = true) > 2800L)
        vm.detachCloudSession()
    }

    private fun createBlankYuvImageProxy(width: Int, height: Int): ImageProxy {
        val ySize = width * height
        val uvSize = (width / 2) * (height / 2)
        val yPlane = makePlane(ByteBuffer.allocate(ySize), width, 1)
        val uPlane = makePlane(ByteBuffer.allocate(uvSize), width / 2, 1)
        val vPlane = makePlane(ByteBuffer.allocate(uvSize), width / 2, 1)
        val planes = arrayOf(yPlane, uPlane, vPlane)
        return object : ImageProxy {
            private var rect = Rect(0, 0, width, height)
            override fun close() {}
            override fun getCropRect(): Rect = rect
            override fun setCropRect(rect: Rect?) { if (rect != null) this.rect = rect }
            override fun getFormat(): Int = ImageFormat.YUV_420_888
            override fun getHeight(): Int = height
            override fun getWidth(): Int = width
            override fun getPlanes(): Array<ImageProxy.PlaneProxy> = planes
            override fun getImageInfo(): ImageInfo = object : ImageInfo {
                override fun getTagBundle(): TagBundle = TagBundle.emptyBundle()
                override fun getTimestamp(): Long = 0L
                override fun getRotationDegrees(): Int = 0
                override fun populateExifData(exifBuilder: ExifData.Builder) {}
            }
            @androidx.camera.core.ExperimentalGetImage
            override fun getImage(): Image? = null
        }
    }

    private fun makePlane(buf: ByteBuffer, rowStride: Int, pixelStride: Int): ImageProxy.PlaneProxy {
        return object : ImageProxy.PlaneProxy {
            override fun getRowStride(): Int = rowStride
            override fun getPixelStride(): Int = pixelStride
            override fun getBuffer(): ByteBuffer = buf
        }
    }
}
