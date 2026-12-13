package com.example

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.controller.AartiMoodMode
import com.example.controller.AartiVoiceManager
import com.example.controller.VoiceEmotion
import com.example.data.ApiKeyStorage
import com.example.ui.AssistantState
import com.example.ui.MainViewModel
import com.example.ui.components.AartiHumanKinematics
import com.example.ui.components.AnimatedAartiAvatar
import com.example.ui.components.FingerId
import com.example.ui.components.HindiGestureIntent
import com.example.ui.screens.VoiceTestingScreen
import com.example.util.ActiveVoiceEngineType
import com.example.util.NeuralVoiceEngine
import com.example.util.RawNeuralAudioPayload
import com.example.util.SpeechLanguageMode
import com.example.util.TtsManager
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class LabModeAndAvatarUpgradeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var app: Application
    private val voiceManager = AartiVoiceManager()
    private val samplePcm = ByteArray(1600) { idx -> (idx % 120).toByte() }

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        NeuralVoiceEngine.resetQuotaState()
        NeuralVoiceEngine.clearAudioCacheForTest()
        NeuralVoiceEngine.resetTestHooks()
        NeuralVoiceEngine.retryDelayOverrideMs = 5L
        ApiKeyStorage(app).apply {
            setLabModeEnabled(false)
            setOnlineNeuralVoicePreferred(true)
            setPreferredVoiceId(AartiVoiceManager.ID_FEMALE_AARTI)
            setVoiceEmotionId(VoiceEmotion.CARING.id)
            setVoiceLanguageMode(SpeechLanguageMode.HINDI.id)
        }
    }

    @After
    fun tearDown() {
        NeuralVoiceEngine.resetTestHooks()
        NeuralVoiceEngine.resetQuotaState()
        NeuralVoiceEngine.clearAudioCacheForTest()
    }

    private fun waitUntil(timeoutMs: Long = 6_000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(10L)
        }
        assertTrue("Condition not met within ${timeoutMs}ms", condition())
    }

    @Test
    fun labModeOn_30ConsecutiveResponses_staysStrictlyLockedToNaturalFemaleVoiceWithZeroRobotSwitch() {
        val requestedVoices = CopyOnWriteArrayList<String>()
        val deviceFallbackCalls = AtomicInteger(0)

        NeuralVoiceEngine.synthesisBackendOverride = { _, geminiVoiceName, _, _, _, _ ->
            requestedVoices.add(geminiVoiceName)
            Result.success(RawNeuralAudioPayload(samplePcm, "audio/pcm;rate=24000"))
        }
        NeuralVoiceEngine.playbackOverride = { _, onStarted ->
            onStarted()
        }

        val tts = TtsManager(app)
        tts.resetSessionDiagnosticsForTest()
        tts.deviceTtsSpeakObserverForTest = { _, _, _ -> deviceFallbackCalls.incrementAndGet() }

        val aarti = voiceManager.getVoiceById(AartiVoiceManager.ID_FEMALE_AARTI)!!
        try {
            for (turn in 1..30) {
                val line = "नमस्ते जी, यह लैब मोड परीक्षण वाक्य संख्या $turn है। मैं आरती बोल रही हूँ।"
                tts.speakWithNeuralPreference(
                    text = line,
                    persona = aarti,
                    emotion = VoiceEmotion.CARING,
                    languageMode = SpeechLanguageMode.HINDI,
                    preferNeuralCloud = true,
                    isOnline = true,
                    pitch = aarti.pitch,
                    speechRate = aarti.speechRate,
                    volume = 1.0f,
                    allowOfflineFallback = false,
                    strictLabMode = true
                )
                waitUntil { tts.sessionTurnCount.value == turn && !tts.isPlaying.value }
            }

            val logs = tts.voiceSessionLogs.value
            assertEquals(30, logs.size)
            assertEquals(30, requestedVoices.size)
            assertTrue(requestedVoices.all { it == "Aoede" })
            assertTrue(logs.all { it.labMode && it.engineUsed == ActiveVoiceEngineType.GEMINI_NEURAL_CLOUD })
            assertTrue(logs.all { it.voiceId == AartiVoiceManager.ID_FEMALE_AARTI && it.geminiVoiceName == "Aoede" })
            assertEquals("Zero silent Android TTS fallbacks allowed when Lab Mode is ON", 0, deviceFallbackCalls.get())
            assertNull(tts.lastVoiceError.value)
        } finally {
            tts.shutdown()
        }
    }

    @Test
    fun labModeOff_30ConsecutiveResponses_maintainsVoiceConsistencyAndQuotaAutoRecovery() {
        val deviceFallbackCalls = AtomicInteger(0)
        val cloudCalls = AtomicInteger(0)
        val simulateQuota = AtomicInteger(0)

        NeuralVoiceEngine.synthesisBackendOverride = { _, geminiVoiceName, _, _, _, _ ->
            assertEquals("Aoede", geminiVoiceName)
            if (simulateQuota.get() == 1) {
                Result.failure(IllegalStateException("HTTP 429 RESOURCE_EXHAUSTED quota exceeded"))
            } else {
                cloudCalls.incrementAndGet()
                Result.success(RawNeuralAudioPayload(samplePcm, "audio/pcm;rate=24000"))
            }
        }
        NeuralVoiceEngine.playbackOverride = { _, onStarted ->
            onStarted()
        }

        val tts = TtsManager(app)
        tts.resetSessionDiagnosticsForTest()
        tts.deviceTtsSpeakObserverForTest = { _, gender, _ ->
            assertEquals("Female", gender)
            deviceFallbackCalls.incrementAndGet()
        }

        val aarti = voiceManager.getVoiceById(AartiVoiceManager.ID_FEMALE_AARTI)!!
        try {
            for (turn in 1..30) {
                if (turn == 11) {
                    simulateQuota.set(1)
                } else if (turn == 16) {
                    simulateQuota.set(0)
                    NeuralVoiceEngine.resetQuotaState()
                }
                val line = "सामान्य मोड उत्तर संख्या $turn, आपकी सहायता के लिए मैं हमेशा तैयार हूँ।"
                tts.speakWithNeuralPreference(
                    text = line,
                    persona = aarti,
                    emotion = VoiceEmotion.HAPPY,
                    languageMode = SpeechLanguageMode.HINDI,
                    preferNeuralCloud = true,
                    isOnline = true,
                    pitch = aarti.pitch,
                    speechRate = aarti.speechRate,
                    volume = 1.0f,
                    allowOfflineFallback = true,
                    strictLabMode = false
                )
                waitUntil { tts.sessionTurnCount.value == turn }
                assertNull("Lab Mode OFF fallback should remain seamless without blocking error at turn $turn", tts.lastVoiceError.value)
            }

            val logs = tts.voiceSessionLogs.value
            assertEquals(30, logs.size)
            assertEquals(25, logs.count { it.engineUsed == ActiveVoiceEngineType.GEMINI_NEURAL_CLOUD })
            assertEquals(5, logs.count { it.engineUsed == ActiveVoiceEngineType.DEVICE_NATURAL_OFFLINE })
            assertEquals(5, deviceFallbackCalls.get())
            assertEquals(25, cloudCalls.get())
            assertTrue(logs.all { it.voiceId == AartiVoiceManager.ID_FEMALE_AARTI && !it.labMode })
            assertEquals(ActiveVoiceEngineType.GEMINI_NEURAL_CLOUD, logs.last().engineUsed)
        } finally {
            tts.shutdown()
        }
    }

    @Test
    fun longConversation_60ConsecutiveTurns_preservesSessionAndBoundsLruCache() {
        NeuralVoiceEngine.synthesisBackendOverride = { _, _, _, _, _, _ ->
            Result.success(RawNeuralAudioPayload(samplePcm, "audio/pcm;rate=24000"))
        }
        NeuralVoiceEngine.playbackOverride = { _, onStarted -> onStarted() }

        val tts = TtsManager(app)
        tts.resetSessionDiagnosticsForTest()
        val aarti = voiceManager.getVoiceById(AartiVoiceManager.ID_FEMALE_AARTI)!!
        try {
            for (turn in 1..60) {
                val emotion = VoiceEmotion.entries[turn % VoiceEmotion.entries.size]
                tts.speakWithNeuralPreference(
                    text = "लंबी बातचीत टेस्ट वाक्य नंबर $turn बिना ऐप रीस्टार्ट किए।",
                    persona = aarti,
                    emotion = emotion,
                    languageMode = SpeechLanguageMode.HINDI,
                    preferNeuralCloud = true,
                    isOnline = true,
                    pitch = aarti.pitch,
                    speechRate = aarti.speechRate,
                    volume = 1.0f,
                    allowOfflineFallback = false,
                    strictLabMode = true
                )
                waitUntil { tts.sessionTurnCount.value == turn }
            }

            assertEquals(60, tts.sessionTurnCount.value)
            assertEquals(60, tts.voiceSessionLogs.value.size)
            assertTrue(tts.voiceSessionLogs.value.all { it.engineUsed == ActiveVoiceEngineType.GEMINI_NEURAL_CLOUD })
            assertTrue(
                "LRU cache must stay bounded at <= ${NeuralVoiceEngine.MAX_AUDIO_CACHE_ENTRIES}",
                NeuralVoiceEngine.cachedAudioCountForTest() <= NeuralVoiceEngine.MAX_AUDIO_CACHE_ENTRIES
            )
            assertEquals(NeuralVoiceEngine.MAX_AUDIO_CACHE_ENTRIES, NeuralVoiceEngine.cachedAudioCountForTest())
        } finally {
            tts.shutdown()
        }
    }

    @Test
    fun labModeOn_neverSilentlyFallsBackToRoboticTtsOnFailure_andReportsClearErrorWithRetry() {
        val deviceFallbackCalls = AtomicInteger(0)
        val backendAttempts = AtomicInteger(0)
        var mode = "QUOTA"

        NeuralVoiceEngine.synthesisBackendOverride = { _, _, _, _, _, _ ->
            backendAttempts.incrementAndGet()
            when (mode) {
                "QUOTA" -> Result.failure(IllegalStateException("HTTP 429 quota exceeded"))
                "TIMEOUT" -> Result.failure(IllegalStateException("Request timed out waiting for server"))
                "APP_CHECK" -> Result.failure(IllegalStateException("HTTP 403 App Check token rejected"))
                else -> Result.success(RawNeuralAudioPayload(samplePcm, "audio/pcm;rate=24000"))
            }
        }
        NeuralVoiceEngine.playbackOverride = { _, onStarted -> onStarted() }

        val tts = TtsManager(app)
        tts.resetSessionDiagnosticsForTest()
        tts.deviceTtsSpeakObserverForTest = { _, _, _ -> deviceFallbackCalls.incrementAndGet() }
        val aarti = voiceManager.getVoiceById(AartiVoiceManager.ID_FEMALE_AARTI)!!

        try {
            // 1. Offline while Lab Mode ON
            tts.speakWithNeuralPreference(
                text = "ऑफलाइन टेस्ट एक।",
                persona = aarti,
                emotion = VoiceEmotion.CARING,
                languageMode = SpeechLanguageMode.HINDI,
                preferNeuralCloud = true,
                isOnline = false,
                pitch = aarti.pitch,
                speechRate = aarti.speechRate,
                volume = 1.0f,
                allowOfflineFallback = false,
                strictLabMode = true
            )
            waitUntil { tts.sessionTurnCount.value == 1 }
            assertEquals(ActiveVoiceEngineType.STRICT_LOCK_ERROR, tts.activeEngineType.value)
            assertTrue(tts.lastVoiceError.value.orEmpty().contains("offline", ignoreCase = true))
            assertEquals(0, deviceFallbackCalls.get())

            // 2. Quota 429 while Lab Mode ON (no wasteful retries on quota)
            backendAttempts.set(0)
            mode = "QUOTA"
            tts.speakWithNeuralPreference(
                text = "कोटा टेस्ट दो।",
                persona = aarti,
                emotion = VoiceEmotion.CARING,
                languageMode = SpeechLanguageMode.HINDI,
                preferNeuralCloud = true,
                isOnline = true,
                pitch = aarti.pitch,
                speechRate = aarti.speechRate,
                volume = 1.0f,
                allowOfflineFallback = false,
                strictLabMode = true
            )
            waitUntil { tts.sessionTurnCount.value == 2 }
            assertEquals(1, backendAttempts.get())
            assertEquals(ActiveVoiceEngineType.STRICT_LOCK_ERROR, tts.activeEngineType.value)
            assertTrue(tts.lastVoiceError.value.orEmpty().contains("quota", ignoreCase = true))
            assertEquals(0, deviceFallbackCalls.get())

            // 3. Sustained timeout while Lab Mode ON (retries 1 + MAX_TRANSIENT_RETRIES = 3)
            NeuralVoiceEngine.resetQuotaState()
            backendAttempts.set(0)
            mode = "TIMEOUT"
            tts.speakWithNeuralPreference(
                text = "टाइमआउट टेस्ट तीन।",
                persona = aarti,
                emotion = VoiceEmotion.CARING,
                languageMode = SpeechLanguageMode.HINDI,
                preferNeuralCloud = true,
                isOnline = true,
                pitch = aarti.pitch,
                speechRate = aarti.speechRate,
                volume = 1.0f,
                allowOfflineFallback = false,
                strictLabMode = true
            )
            waitUntil { tts.sessionTurnCount.value == 3 }
            assertEquals(1 + NeuralVoiceEngine.MAX_TRANSIENT_RETRIES, backendAttempts.get())
            assertEquals(ActiveVoiceEngineType.STRICT_LOCK_ERROR, tts.activeEngineType.value)
            assertNotNull(tts.lastVoiceError.value)
            assertEquals(0, deviceFallbackCalls.get())

            // 4. HTTP 403 App Check (non-retryable -> exactly 1 attempt)
            backendAttempts.set(0)
            mode = "APP_CHECK"
            tts.speakWithNeuralPreference(
                text = "ऐप चेक टेस्ट चार।",
                persona = aarti,
                emotion = VoiceEmotion.CARING,
                languageMode = SpeechLanguageMode.HINDI,
                preferNeuralCloud = true,
                isOnline = true,
                pitch = aarti.pitch,
                speechRate = aarti.speechRate,
                volume = 1.0f,
                allowOfflineFallback = false,
                strictLabMode = true
            )
            waitUntil { tts.sessionTurnCount.value == 4 }
            assertEquals(1, backendAttempts.get())
            assertEquals(ActiveVoiceEngineType.STRICT_LOCK_ERROR, tts.activeEngineType.value)
            assertTrue(tts.lastVoiceError.value.orEmpty().contains("App Check", ignoreCase = true))
            assertEquals(0, deviceFallbackCalls.get())

            // 5. Explicit Retry recovers cleanly to Gemini Neural Cloud with 0 robotic fallback
            mode = "OK"
            assertTrue(tts.retryLastSpeech(isOnline = true))
            waitUntil { tts.sessionTurnCount.value == 5 }
            assertEquals(ActiveVoiceEngineType.GEMINI_NEURAL_CLOUD, tts.activeEngineType.value)
            assertNull(tts.lastVoiceError.value)
            assertEquals(0, deviceFallbackCalls.get())

            // 6. Explicit user-approved manual device playback runs only when tapped
            assertTrue(tts.speakLastWithDeviceVoiceOnce())
            waitUntil { tts.sessionTurnCount.value == 6 }
            assertEquals(1, deviceFallbackCalls.get())
            assertEquals("manual_device_once", tts.voiceSessionLogs.value.last().status)
        } finally {
            tts.shutdown()
        }
    }

    @Test
    fun transientServer503AndEmptyPayload_recoverViaSafeRetriesWithoutRoboticSwitch() {
        val attempts = AtomicInteger(0)
        val deviceFallbackCalls = AtomicInteger(0)

        NeuralVoiceEngine.synthesisBackendOverride = { text, _, _, _, _, _ ->
            val current = attempts.incrementAndGet()
            if (text.contains("503") && current <= 2) {
                Result.failure(IllegalStateException("HTTP 503 Service Unavailable"))
            } else if (text.contains("खाली") && current <= 2) {
                Result.success(RawNeuralAudioPayload(ByteArray(0), "audio/pcm;rate=24000"))
            } else {
                Result.success(RawNeuralAudioPayload(samplePcm, "audio/pcm;rate=24000"))
            }
        }
        NeuralVoiceEngine.playbackOverride = { _, onStarted -> onStarted() }

        val tts = TtsManager(app)
        tts.resetSessionDiagnosticsForTest()
        tts.deviceTtsSpeakObserverForTest = { _, _, _ -> deviceFallbackCalls.incrementAndGet() }
        val aarti = voiceManager.getVoiceById(AartiVoiceManager.ID_FEMALE_AARTI)!!

        try {
            tts.speakWithNeuralPreference(
                text = "अस्थायी 503 त्रुटि रिकवरी टेस्ट।",
                persona = aarti,
                emotion = VoiceEmotion.CARING,
                languageMode = SpeechLanguageMode.HINDI,
                preferNeuralCloud = true,
                isOnline = true,
                pitch = aarti.pitch,
                speechRate = aarti.speechRate,
                volume = 1.0f,
                allowOfflineFallback = false,
                strictLabMode = true
            )
            waitUntil { tts.sessionTurnCount.value == 1 }
            assertEquals(3, attempts.get())
            assertEquals(ActiveVoiceEngineType.GEMINI_NEURAL_CLOUD, tts.activeEngineType.value)
            assertEquals(3, tts.voiceSessionLogs.value.last().attempts)

            attempts.set(0)
            tts.speakWithNeuralPreference(
                text = "खाली ऑडियो रिकवरी टेस्ट।",
                persona = aarti,
                emotion = VoiceEmotion.CARING,
                languageMode = SpeechLanguageMode.HINDI,
                preferNeuralCloud = true,
                isOnline = true,
                pitch = aarti.pitch,
                speechRate = aarti.speechRate,
                volume = 1.0f,
                allowOfflineFallback = false,
                strictLabMode = true
            )
            waitUntil { tts.sessionTurnCount.value == 2 }
            assertEquals(3, attempts.get())
            assertEquals(ActiveVoiceEngineType.GEMINI_NEURAL_CLOUD, tts.activeEngineType.value)
            assertEquals(0, deviceFallbackCalls.get())
        } finally {
            tts.shutdown()
        }
    }

    @Test
    fun midSpeechInterruption_ignoresStaleDelayedResponseAndPreventsHijack() {
        val slowSynthGate = CompletableDeferred<RawNeuralAudioPayload>()
        val secondPlaybackStarted = CompletableDeferred<Unit>()
        val secondPlaybackRelease = CompletableDeferred<Unit>()
        val callIndex = AtomicInteger(0)

        NeuralVoiceEngine.synthesisBackendOverride = { _, _, _, _, _, _ ->
            if (callIndex.incrementAndGet() == 1) {
                Result.success(slowSynthGate.await())
            } else {
                Result.success(RawNeuralAudioPayload(samplePcm, "audio/pcm;rate=24000"))
            }
        }
        NeuralVoiceEngine.playbackOverride = { _, onStarted ->
            onStarted()
            secondPlaybackStarted.complete(Unit)
            secondPlaybackRelease.await()
        }

        val tts = TtsManager(app)
        tts.resetSessionDiagnosticsForTest()
        val aarti = voiceManager.getVoiceById(AartiVoiceManager.ID_FEMALE_AARTI)!!

        try {
            // Turn 1: slow cloud synthesis
            tts.speakWithNeuralPreference(
                text = "पहला धीमा वाक्य जो बीच में रोका जाएगा।",
                persona = aarti,
                emotion = VoiceEmotion.CARING,
                languageMode = SpeechLanguageMode.HINDI,
                preferNeuralCloud = true,
                isOnline = true,
                pitch = aarti.pitch,
                speechRate = aarti.speechRate,
                volume = 1.0f,
                allowOfflineFallback = false,
                strictLabMode = true
            )
            waitUntil { callIndex.get() == 1 }

            // Turn 2: immediately interrupts Turn 1 and starts playing
            tts.speakWithNeuralPreference(
                text = "दूसरा नया वाक्य तुरंत शुरू हुआ।",
                persona = aarti,
                emotion = VoiceEmotion.HAPPY,
                languageMode = SpeechLanguageMode.HINDI,
                preferNeuralCloud = true,
                isOnline = true,
                pitch = aarti.pitch,
                speechRate = aarti.speechRate,
                volume = 1.0f,
                allowOfflineFallback = false,
                strictLabMode = true
            )
            waitUntil { secondPlaybackStarted.isCompleted && tts.isPlaying.value }

            // Complete stale Turn 1 late — must NOT stop or hijack Turn 2
            slowSynthGate.complete(RawNeuralAudioPayload(samplePcm, "audio/pcm;rate=24000"))
            Thread.sleep(80L)
            assertTrue("Active Turn 2 playback must remain playing after stale Turn 1 returns", tts.isPlaying.value)
            assertTrue(tts.activeEngineLabel.value.contains("Happy"))
            assertNull(tts.lastVoiceError.value)

            // Finish Turn 2 cleanly
            secondPlaybackRelease.complete(Unit)
            waitUntil { !tts.isPlaying.value && tts.sessionTurnCount.value == 1 }
            assertEquals(0f, tts.speechAmplitude.value, 0.001f)
            assertEquals(VoiceEmotion.HAPPY.id, tts.voiceSessionLogs.value.single().emotion)
        } finally {
            tts.shutdown()
        }
    }

    @Test
    fun disconnectAndReconnect_andRepeatedLabModeToggle_neverMutatesVoiceConfig() {
        val deviceFallbackCalls = AtomicInteger(0)
        NeuralVoiceEngine.synthesisBackendOverride = { _, geminiVoiceName, _, _, _, _ ->
            Result.success(RawNeuralAudioPayload(samplePcm, "audio/pcm;rate=24000"))
        }
        NeuralVoiceEngine.playbackOverride = { _, onStarted -> onStarted() }

        val vm = MainViewModel(app)
        val tts = vm.getTtsManagerForTest()
        tts.resetSessionDiagnosticsForTest()
        tts.deviceTtsSpeakObserverForTest = { _, _, _ -> deviceFallbackCalls.incrementAndGet() }

        // Select Female Aarti + Love emotion and toggle Lab Mode 20 times
        vm.setVoiceEmotion(VoiceEmotion.LOVE)
        val initialFemaleVoice = vm.currentVoice.value
        val initialFemalePitch = vm.assistantVoicePitch.value
        val initialFemaleSpeed = vm.assistantVoiceSpeed.value
        val initialEmotion = vm.selectedEmotion.value

        repeat(20) { idx ->
            val enabled = idx % 2 == 0
            vm.setLabModeEnabled(enabled)
            assertEquals(enabled, vm.isLabModeEnabled.value)
            assertEquals(enabled, ApiKeyStorage(app).isLabModeEnabled())
            assertEquals(initialFemaleVoice.id, vm.currentVoice.value.id)
            assertEquals(initialFemaleVoice.geminiVoiceName, vm.currentVoice.value.geminiVoiceName)
            assertEquals(initialFemalePitch, vm.assistantVoicePitch.value, 0.0001f)
            assertEquals(initialFemaleSpeed, vm.assistantVoiceSpeed.value, 0.0001f)
            assertEquals(initialEmotion, vm.selectedEmotion.value)
        }

        // Disconnect -> verify blocked offline in Lab Mode ON -> Reconnect -> verify clean recovery
        vm.setLabModeEnabled(true)
        vm.setOnlineStatusForTest(true)
        vm.testVoiceSpeech("ऑनलाइन पहला कनेक्शन वाक्य।")
        waitUntil { vm.voiceSessionTurnCount.value == 1 }
        assertEquals(ActiveVoiceEngineType.GEMINI_NEURAL_CLOUD, vm.activeVoiceEngineType.value)

        vm.setOnlineStatusForTest(false)
        vm.testVoiceSpeech("इंटरनेट बंद होने का वाक्य।")
        waitUntil { vm.voiceSessionTurnCount.value == 2 }
        assertEquals(ActiveVoiceEngineType.STRICT_LOCK_ERROR, vm.activeVoiceEngineType.value)
        assertTrue(vm.neuralVoiceError.value.orEmpty().contains("offline", ignoreCase = true))
        assertEquals(0, deviceFallbackCalls.get())

        vm.setOnlineStatusForTest(true)
        assertNull("Reconnecting online should clear stale offline error", vm.neuralVoiceError.value)
        vm.testVoiceSpeech("इंटरनेट वापस आने के बाद का वाक्य।")
        waitUntil { vm.voiceSessionTurnCount.value == 3 }
        assertEquals(ActiveVoiceEngineType.GEMINI_NEURAL_CLOUD, vm.activeVoiceEngineType.value)
        assertEquals(AartiVoiceManager.ID_FEMALE_AARTI, vm.currentVoice.value.id)
        assertEquals(0, deviceFallbackCalls.get())

        // Also confirm Male voice survives repeated Lab Mode ON/OFF toggling unchanged
        vm.switchBetweenTwoVoices(speakPreview = false)
        val initialMaleVoice = vm.currentVoice.value
        assertEquals(AartiVoiceManager.ID_MALE_NATURAL, initialMaleVoice.id)
        val initialMalePitch = vm.assistantVoicePitch.value
        val initialMaleSpeed = vm.assistantVoiceSpeed.value
        repeat(10) { idx ->
            vm.setLabModeEnabled(idx % 2 == 1)
            assertEquals(initialMaleVoice.id, vm.currentVoice.value.id)
            assertEquals(initialMalePitch, vm.assistantVoicePitch.value, 0.0001f)
            assertEquals(initialMaleSpeed, vm.assistantVoiceSpeed.value, 0.0001f)
        }
    }

    @Test
    fun aartiHumanKinematics_verifiesFiveFingersZeroDetachmentNaturalJointBoundsAndHindiGestures() {
        assertEquals(
            HindiGestureIntent.WELCOME_GREETING,
            AartiHumanKinematics.classifyHindiGestureIntent("नमस्ते जी, आपका स्वागत है!", AartiMoodMode.HAPPY, true, false, false)
        )
        assertEquals(
            HindiGestureIntent.HEART_CARING,
            AartiHumanKinematics.classifyHindiGestureIntent("कृपया अपना ध्यान रखिए, मैं साथ हूँ।", AartiMoodMode.HAPPY, true, false, false)
        )
        assertEquals(
            HindiGestureIntent.JOYFUL_EMPHASIS,
            AartiHumanKinematics.classifyHindiGestureIntent("वाह! आज बहुत अच्छी खबर मिली है, मैं खुश हूँ!", AartiMoodMode.HAPPY, true, false, false)
        )
        assertEquals(
            HindiGestureIntent.EMPATHY_COMFORT,
            AartiHumanKinematics.classifyHindiGestureIntent("माफ़ कीजिए, परेशान मत होइए।", AartiMoodMode.HAPPY, true, false, false)
        )
        assertEquals(
            HindiGestureIntent.OPEN_EXPLAIN,
            AartiHumanKinematics.classifyHindiGestureIntent("बताइए मैं आज आपकी कैसे मदद कर सकती हूँ?", AartiMoodMode.HAPPY, true, false, false)
        )
        assertEquals(
            HindiGestureIntent.GENTLE_LISTEN,
            AartiHumanKinematics.classifyHindiGestureIntent("", AartiMoodMode.HAPPY, false, true, false)
        )
        assertEquals(
            HindiGestureIntent.THOUGHTFUL,
            AartiHumanKinematics.classifyHindiGestureIntent("", AartiMoodMode.HAPPY, false, false, true)
        )

        val imgW = 420f
        val imgH = imgW / AartiHumanKinematics.AVATAR_ASPECT_RATIO

        for (intent in HindiGestureIntent.entries) {
            for (isLeft in listOf(true, false)) {
                for (step in 0 until 12) {
                    val phase = step * 0.55f
                    val arm = AartiHumanKinematics.computeArmRigPose(
                        isLeftHand = isLeft,
                        imgLeft = 20f,
                        imgTop = 10f,
                        imgW = imgW,
                        imgH = imgH,
                        intent = intent,
                        breathPhase = phase,
                        weightShiftPhase = phase * 0.7f,
                        handGracePhase = phase * 1.1f,
                        fingerFlowPhase = phase * 1.4f,
                        speechGestureWeight = if (intent == HindiGestureIntent.CALM_IDLE) 0f else 0.85f,
                        mouthOpen = (step % 5) / 4f
                    )

                    assertTrue(
                        "Forearm must pivot without vertical detachment (intent=$intent, left=$isLeft)",
                        abs(arm.currentForearmLength - arm.restForearmLength) < 0.01f
                    )
                    assertTrue(abs(arm.elbowAngleDeg) <= AartiHumanKinematics.MAX_ELBOW_SWING_DEG + 0.001f)
                    assertTrue(abs(arm.wristAngleDeg) <= AartiHumanKinematics.MAX_WRIST_FLEX_DEG + 0.001f)

                    val fingers = arm.hand.fingers
                    assertEquals("Each hand must render strictly 5 fingers", 5, fingers.size)
                    assertEquals(FingerId.entries.toSet(), fingers.map { it.id }.toSet())

                    val byId = fingers.associateBy { it.id }
                    val thumb = byId.getValue(FingerId.THUMB)
                    val index = byId.getValue(FingerId.INDEX)
                    val middle = byId.getValue(FingerId.MIDDLE)
                    val ring = byId.getValue(FingerId.RING)
                    val pinky = byId.getValue(FingerId.PINKY)

                    // Anatomical thumb sits medially toward body center
                    if (isLeft) {
                        assertTrue(thumb.mcp.x > arm.hand.wrist.x)
                    } else {
                        assertTrue(thumb.mcp.x < arm.hand.wrist.x)
                    }
                    // Natural relative finger lengths & tapering widths
                    assertTrue(middle.totalLength > index.totalLength)
                    assertTrue(middle.totalLength > ring.totalLength)
                    assertTrue(ring.totalLength > pinky.totalLength)
                    assertTrue(middle.baseWidth > pinky.baseWidth)
                    fingers.forEach { f ->
                        assertTrue(f.baseWidth > f.midWidth && f.midWidth > f.tipWidth)
                        assertFalse(f.tip.x.isNaN() || f.tip.y.isNaN())
                    }
                }
            }

            for (mood in AartiMoodMode.entries) {
                val head = AartiHumanKinematics.computeHeadExpressionPose(
                    intent = intent,
                    mood = mood,
                    isSpeaking = true,
                    breathPhase = 1.1f,
                    weightShiftPhase = 0.8f,
                    handGracePhase = 1.4f,
                    fingerFlowPhase = 2.0f,
                    speechGestureWeight = 0.9f,
                    mouthOpen = 0.65f
                )
                assertTrue(abs(head.neckRollDeg) <= AartiHumanKinematics.MAX_HEAD_ROLL_DEG + 0.001f)
                assertTrue(abs(head.neckYawDeg) <= AartiHumanKinematics.MAX_HEAD_YAW_DEG + 0.001f)
                assertTrue(abs(head.neckPitchDeg) <= AartiHumanKinematics.MAX_HEAD_PITCH_DEG + 0.001f)
            }
        }
    }

    @Test
    fun voiceTestingScreen_displaysLabModeLockSwitchRetryAndManualDeviceButtons() {
        var labModeToggledTo: Boolean? = null
        var retryClicks = 0
        var manualDeviceClicks = 0

        composeRule.setContent {
            VoiceTestingScreen(
                currentVoiceId = AartiVoiceManager.ID_FEMALE_AARTI,
                selectedEmotion = VoiceEmotion.CARING,
                useOnlineNeuralVoice = true,
                isOnline = true,
                isPlaying = false,
                isSynthesizing = false,
                engineStatusLabel = "Lab Mode Locked • TIMEOUT",
                voiceError = "Lab Mode Locked: Natural Voice timed out after 3 attempts.",
                isLabModeEnabled = true,
                onToggleLabMode = { labModeToggledTo = it },
                sessionTurnCount = 12,
                onRetryNaturalVoice = { retryClicks++ },
                onPlayDeviceVoiceOnce = { manualDeviceClicks++ },
                onSelectVoice = {},
                onSwitchVoice = {},
                onPreviewFemale = {},
                onPreviewMale = {},
                onSelectEmotion = {},
                onToggleOnlineNeuralVoice = {},
                onSpeakHindiText = { _, _ -> },
                onStopVoice = {},
                onBack = {}
            )
        }

        composeRule.onNodeWithTag("voice_tester_lab_mode_switch").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(false, labModeToggledTo)

        composeRule.onNodeWithTag("voice_tester_session_status").assertIsDisplayed()
        composeRule.onNodeWithTag("voice_tester_error_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("voice_tester_retry_button").performClick()
        composeRule.onNodeWithTag("voice_tester_manual_fallback_button").performClick()
        assertEquals(1, retryClicks)
        assertEquals(1, manualDeviceClicks)
    }

    @Test
    fun animatedAartiAvatar_rendersCleanlyWithHindiConversationalSpokenText() {
        composeRule.setContent {
            AnimatedAartiAvatar(
                assistantState = AssistantState.SPEAKING,
                isListening = false,
                isPlayingAudio = true,
                rmsVolume = 0.2f,
                speechAmplitude = 0.72f,
                activeMood = AartiMoodMode.LOVE,
                isNeonLightsEnabled = true,
                onClick = {},
                modifier = Modifier.fillMaxSize(),
                spokenText = "नमस्ते जी, अपना ध्यान रखिए! मैं हमेशा आपके साथ हूँ।"
            )
        }

        composeRule.onNodeWithTag("aarti_character_center_view").assertIsDisplayed()
        composeRule.onNodeWithTag("aarti_state_aura_indicator", useUnmergedTree = true).assertIsDisplayed()
    }
}
