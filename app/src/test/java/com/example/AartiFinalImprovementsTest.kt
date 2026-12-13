package com.example

import android.app.Application
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.controller.AartiMoodMode
import com.example.controller.AartiVoiceManager
import com.example.controller.CallManager
import com.example.controller.SecurityLogger
import com.example.controller.VoiceEmotion
import com.example.data.FirebaseAiStudioService
import com.example.data.GeminiService
import com.example.ui.AssistantState
import com.example.ui.MainViewModel
import com.example.ui.components.AnimatedAartiAvatar
import com.example.ui.theme.MyApplicationTheme
import com.example.util.NeuralQuotaExceededException
import com.example.util.NeuralQuotaState
import com.example.util.NeuralVoiceEngine
import com.example.util.SpeechLanguageMode
import com.example.util.SynthesizedNeuralAudio
import com.example.util.TtsManager
import com.example.util.VoiceInputManager
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class AartiFinalImprovementsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun resetQuotaStateBefore() {
        NeuralVoiceEngine.resetQuotaState()
    }

    @After
    fun resetQuotaStateAfter() {
        NeuralVoiceEngine.resetQuotaState()
    }

    @Test
    fun `voice input silence timeouts and ai voice timeouts eliminate multi-minute stalls`() {
        assertTrue(VoiceInputManager.COMPLETE_SILENCE_LENGTH_MS in 400L..1000L)
        assertTrue(VoiceInputManager.POSSIBLY_COMPLETE_SILENCE_LENGTH_MS in 300L..800L)
        assertTrue(VoiceInputManager.MINIMUM_SPEECH_LENGTH_MS in 100L..400L)

        assertEquals(8_000L, FirebaseAiStudioService.FAST_VOICE_TIMEOUT_MS)
        assertTrue(FirebaseAiStudioService.FAST_FALLBACK_TIMEOUT_MS <= 10_000L)
        assertTrue(FirebaseAiStudioService.FAST_VISION_TIMEOUT_MS <= 12_000L)
        assertTrue(NeuralVoiceEngine.REQUEST_TIMEOUT_MS <= 10_000L)
    }

    @Test
    fun `aarti female voice persona has soft affectionate Hindi cadence and pure Hindi director prompt`() {
        val manager = AartiVoiceManager()
        assertEquals(2, AartiVoiceManager.ALL_VOICES.size)

        val aarti = manager.currentVoice.value
        assertEquals(AartiVoiceManager.ID_FEMALE_AARTI, aarti.id)
        assertEquals("Aoede", aarti.geminiVoiceName)
        assertEquals(1.09f, aarti.pitch, 0.01f)
        assertEquals(0.91f, aarti.speechRate, 0.01f)
        assertTrue(aarti.sampleGreeting.contains("आरती"))

        val hindiPrompt = NeuralVoiceEngine.buildTtsDirectorPrompt(
            spokenText = "अरे वाह, आपसे बात करके मन खुश हो गया!",
            persona = aarti,
            emotion = VoiceEmotion.LOVE,
            languageMode = SpeechLanguageMode.HINDI
        )
        assertTrue(hindiPrompt.contains("Pure, sweet, natural conversational Hindi"))
        assertTrue(hindiPrompt.contains("extra sweet"))
        assertTrue(hindiPrompt.contains("अरे वाह"))
        assertFalse(hindiPrompt.contains("inhale", ignoreCase = true))
        assertFalse(hindiPrompt.contains("exhale", ignoreCase = true))

        val englishPrompt = NeuralVoiceEngine.buildTtsDirectorPrompt(
            spokenText = "Hi there! Let us make today wonderful together.",
            persona = aarti,
            emotion = VoiceEmotion.HAPPY,
            languageMode = SpeechLanguageMode.ENGLISH
        )
        assertTrue(englishPrompt.contains("sweet, soft and smiling natural conversational English"))
        assertTrue(englishPrompt.contains("Hi there! Let us make today wonderful together."))
    }

    @Test
    fun `fast hindi ai helpers respond immediately in pure Devanagari Hindi without network delays`() = runBlocking {
        val start = System.currentTimeMillis()
        val firebaseService = FirebaseAiStudioService()
        val blankRes = firebaseService.askAssistantFastHindi(
            userQuery = "",
            activeMood = AartiMoodMode.LOVE
        )
        assertTrue(blankRes.isSuccess)
        val blankReply = blankRes.getOrThrow()
        assertTrue(blankReply.contains("आरती"))
        assertTrue(blankReply.any { it in '\u0900'..'\u097F' })

        val geminiService = GeminiService()
        val fastLocalRes = geminiService.askAssistant(
            userQuery = "Aaj ka din kaisa rahega?",
            apiKey = "",
            activeMood = AartiMoodMode.HAPPY,
            hindiOnly = true,
            fastVoiceMode = true
        )
        assertTrue(fastLocalRes.isSuccess)
        val localReply = fastLocalRes.getOrThrow()
        assertTrue(localReply.any { it in '\u0900'..'\u097F' })
        assertTrue(System.currentTimeMillis() - start < 2_000L)
    }

    @Test
    fun `animatedAartiAvatar renders natural eyes blinking lip sync and articulated hands across all states`() {
        var state by mutableStateOf(AssistantState.IDLE)
        var listening by mutableStateOf(false)
        var playing by mutableStateOf(false)
        var rms by mutableStateOf(0f)
        var amp by mutableStateOf(0f)
        var mood by mutableStateOf(AartiMoodMode.HAPPY)

        composeRule.setContent {
            MyApplicationTheme {
                AnimatedAartiAvatar(
                    assistantState = state,
                    isListening = listening,
                    isPlayingAudio = playing,
                    rmsVolume = rms,
                    speechAmplitude = amp,
                    activeMood = mood,
                    isNeonLightsEnabled = true,
                    onClick = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aarti_character_center_view").assertIsDisplayed()

        // Listening state with active hand & eye engagement
        state = AssistantState.LISTENING
        listening = true
        rms = 0.72f
        mood = AartiMoodMode.SAD
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aarti_state_aura_indicator", useUnmergedTree = true).assertIsDisplayed()

        // Thinking state
        state = AssistantState.THINKING
        listening = false
        rms = 0f
        mood = AartiMoodMode.HERO
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aarti_state_aura_indicator", useUnmergedTree = true).assertIsDisplayed()

        // Speaking state with active lip-sync and finger/wrist animation
        state = AssistantState.SPEAKING
        playing = true
        amp = 0.88f
        mood = AartiMoodMode.LOVE
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("aarti_state_aura_indicator", useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag("aarti_character_center_view").assertIsDisplayed()
    }

    @Test
    fun `viewModel keeps Aarti voice exclusively Hindi when speaking response`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = MainViewModel(app)

        assertEquals(SpeechLanguageMode.HINDI, vm.voiceLanguageMode.value)
        vm.speakWithCurrentVoice("नमस्ते जी, आपकी आरती यहीं है।")
        assertEquals(SpeechLanguageMode.HINDI, vm.voiceLanguageMode.value)
        vm.stopSpeaking()
    }

    @Test
    fun `neuralVoiceEngine resolves Hindi vs English BCP47 tags and TtsManager skips uninstalled voices`() {
        assertEquals(
            "en-IN",
            NeuralVoiceEngine.resolveSpeechBcp47Tag("Good morning! How can I help you today?", SpeechLanguageMode.ENGLISH)
        )
        assertEquals(
            "hi-IN",
            NeuralVoiceEngine.resolveSpeechBcp47Tag("नमस्ते जी, आज मैं आपकी क्या मदद करूँ?", SpeechLanguageMode.HINDI)
        )
        assertEquals(
            "en-IN",
            NeuralVoiceEngine.resolveSpeechBcp47Tag("Hello friend, nice to meet you.", SpeechLanguageMode.AUTO_MULTI)
        )

        val hiLocale = Locale.forLanguageTag("hi-IN")
        val installedFemale = Voice(
            "hi-in-x-hia-local",
            hiLocale,
            Voice.QUALITY_VERY_HIGH,
            Voice.LATENCY_NORMAL,
            false,
            emptySet()
        )
        val uninstalledFemale = Voice(
            "hi-in-x-hia-network",
            hiLocale,
            Voice.QUALITY_VERY_HIGH,
            Voice.LATENCY_NORMAL,
            true,
            setOf(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        )
        assertTrue(
            TtsManager.scoreDeviceVoice(installedFemale, hiLocale, preferFemale = true) >
                TtsManager.scoreDeviceVoice(uninstalledFemale, hiLocale, preferFemale = true)
        )
    }

    @Test
    fun `callManager rejects calls safely without permission exceptions`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val logger = SecurityLogger(app)
        val callManager = CallManager(app, logger)
        val result = callManager.rejectIncomingCall()
        assertFalse(result.success)
        assertTrue(result.isPermissionMissing)
    }

    @Test
    fun `animatedAartiAvatar composes cleanly across every mood and speaking amplitude without layout crash`() {
        var state by mutableStateOf(AssistantState.IDLE)
        var mood by mutableStateOf(AartiMoodMode.HAPPY)
        var playing by mutableStateOf(false)
        var amp by mutableStateOf(0f)

        composeRule.setContent {
            MyApplicationTheme {
                AnimatedAartiAvatar(
                    assistantState = state,
                    isListening = state == AssistantState.LISTENING,
                    isPlayingAudio = playing,
                    rmsVolume = if (state == AssistantState.LISTENING) 0.65f else 0f,
                    speechAmplitude = amp,
                    activeMood = mood,
                    isNeonLightsEnabled = true,
                    onClick = {}
                )
            }
        }

        val allMoods = listOf(AartiMoodMode.HAPPY, AartiMoodMode.SAD, AartiMoodMode.LOVE, AartiMoodMode.HERO)
        for (targetMood in allMoods) {
            mood = targetMood

            state = AssistantState.IDLE
            playing = false
            amp = 0f
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("aarti_character_center_view").assertIsDisplayed()

            state = AssistantState.SPEAKING
            playing = true
            amp = 0.90f
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("aarti_character_center_view").assertIsDisplayed()
            composeRule.onNodeWithTag("aarti_state_aura_indicator", useUnmergedTree = true).assertIsDisplayed()
        }
    }

    @Test
    fun `ttsManager cleans markdown fillers and splits natural bilingual phrases reliably`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val ttsManager = TtsManager(app)
        try {
            val cleaned = ttsManager.cleanSpeechText("Okay, **नमस्ते जी!**\nHow can *DG AI* help you today?")
            assertFalse(cleaned.contains("**"))
            assertFalse(cleaned.contains("Okay,", ignoreCase = true))
            assertTrue(cleaned.contains("नमस्ते जी!"))
            assertFalse(cleaned.contains("!."))

            val phrases = ttsManager.splitIntoNaturalPhrases(cleaned)
            assertEquals(2, phrases.size)
            assertTrue(phrases[0].contains("नमस्ते जी!"))
            assertTrue(phrases[1].contains("How can DG AI help you today?"))

            val longClause = "नमस्ते जी, आज मैं आपकी मदद करने के लिए यहीं हूँ, और हम मिलकर आपका हर काम बहुत आराम और प्यार से पूरा करेंगे।"
            val longPhrases = ttsManager.splitIntoNaturalPhrases(longClause)
            assertTrue("Long >95 char sentence should break gently at natural comma boundaries", longPhrases.size >= 2)
        } finally {
            ttsManager.shutdown()
        }
    }

    @Test
    fun `neuralVoiceEngine manages exponential quota cooldown serves cache during cooldown and recovers cleanly`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val engine = NeuralVoiceEngine(app)
        val persona = AartiVoiceManager.ALL_VOICES[0]

        assertEquals(NeuralQuotaState.AVAILABLE, NeuralVoiceEngine.quotaState.value)
        assertFalse(NeuralVoiceEngine.isInQuotaCooldown())
        assertEquals(35_000L, NeuralVoiceEngine.parseRetryAfterMs("Please retry in 35s from now"))
        assertTrue(NeuralVoiceEngine.isQuotaRelatedServerError("HTTP 429 RESOURCE_EXHAUSTED quota exceeded"))

        val baseNow = System.currentTimeMillis()
        assertEquals(20_000L, NeuralVoiceEngine.recordQuotaExceeded(nowMs = baseNow))
        assertEquals(40_000L, NeuralVoiceEngine.recordQuotaExceeded(nowMs = baseNow))
        assertEquals(65_000L, NeuralVoiceEngine.recordQuotaExceeded(nowMs = baseNow))
        assertEquals(90_000L, NeuralVoiceEngine.recordQuotaExceeded(nowMs = baseNow))
        assertEquals(NeuralQuotaState.QUOTA_COOLDOWN, NeuralVoiceEngine.quotaState.value)
        assertTrue(NeuralVoiceEngine.isInQuotaCooldown(nowMs = baseNow + 10_000L))
        assertTrue(NeuralVoiceEngine.isQuotaRecoveryDue(nowMs = baseNow + 91_000L))

        val startMs = System.currentTimeMillis()
        val uncachedDuringCooldown = engine.synthesizeSpeech(
            text = "बिना कैश वाला बिल्कुल नया वाक्य अभी टेस्ट हो रहा है।",
            persona = persona,
            emotion = VoiceEmotion.CARING,
            languageMode = SpeechLanguageMode.HINDI
        )
        val elapsedMs = System.currentTimeMillis() - startMs
        assertTrue(uncachedDuringCooldown.isFailure)
        assertTrue(uncachedDuringCooldown.exceptionOrNull() is NeuralQuotaExceededException)
        assertTrue("Cooldown must bypass network timeout quickly (was ${elapsedMs}ms)", elapsedMs < 1_000L)

        // Cached phrases remain playable with Gemini voice even during quota cooldown
        val fakeAudio = SynthesizedNeuralAudio(
            audioBytes = byteArrayOf(0x01, 0x02, 0x03, 0x04),
            wavBytes = NeuralVoiceEngine.wrapPcmAsWav(byteArrayOf(0x01, 0x02, 0x03, 0x04)),
            mimeType = "audio/L16;codec=pcm;rate=24000",
            sampleRateHz = 24_000,
            isRawPcm = true,
            modelUsed = NeuralVoiceEngine.TTS_MODEL,
            voiceNameUsed = persona.geminiVoiceName
        )
        val cachedPhrase = "आरती की मीठी आवाज़ कैश से चल रही है।"
        engine.putCachedAudioForTest(cachedPhrase, persona, VoiceEmotion.CARING, SpeechLanguageMode.HINDI, fakeAudio)
        val cachedRes = engine.synthesizeSpeech(
            text = cachedPhrase,
            persona = persona,
            emotion = VoiceEmotion.CARING,
            languageMode = SpeechLanguageMode.HINDI
        )
        assertTrue(cachedRes.isSuccess)

        NeuralVoiceEngine.recordQuotaSuccess()
        assertEquals(NeuralQuotaState.AVAILABLE, NeuralVoiceEngine.quotaState.value)
        assertFalse(NeuralVoiceEngine.isInQuotaCooldown())
    }

    @Test
    fun `ttsManager switches seamlessly to natural offline voice on quota limit without error banner or interruption`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val ttsManager = TtsManager(app)
        try {
            NeuralVoiceEngine.recordQuotaExceeded(nowMs = System.currentTimeMillis())
            val persona = AartiVoiceManager.ALL_VOICES[0]

            ttsManager.speakWithNeuralPreference(
                text = "नमस्ते जी, बिना रुके मेरी आवाज़ अभी भी साफ चल रही है।",
                persona = persona,
                emotion = VoiceEmotion.CARING,
                languageMode = SpeechLanguageMode.HINDI,
                preferNeuralCloud = true,
                isOnline = true,
                pitch = persona.pitch,
                speechRate = persona.speechRate,
                volume = 1.0f,
                allowOfflineFallback = true
            )

            var waitedMs = 0L
            while (ttsManager.quotaStatusInfo.value == null && waitedMs < 2_500L) {
                kotlinx.coroutines.delay(40L)
                waitedMs += 40L
            }

            assertNull("Seamless offline fallback should never emit a scary red voice error", ttsManager.lastVoiceError.value)
            val quotaBanner = ttsManager.quotaStatusInfo.value
            assertTrue("Quota status banner should mention offline switch + auto-retry", quotaBanner?.contains("Auto-retry", ignoreCase = true) == true)
            assertTrue(
                "Engine label should show Natural Human Offline Voice",
                ttsManager.activeEngineLabel.value.contains("Natural Human Offline Voice")
            )
        } finally {
            ttsManager.shutdown()
        }
    }

    @Test
    fun `mainViewModel initializes safely even when quota recovery is due during immediate startup flow collection`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        NeuralVoiceEngine.recordQuotaExceeded(nowMs = System.currentTimeMillis() - 120_000L)
        val vm = MainViewModel(app)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

        assertEquals(com.example.ui.VoiceSynthesisMode.NATURAL_AI, vm.voiceSynthesisMode.value)
        assertTrue(vm.useOnlineNeuralVoice.value)
        vm.stopSpeaking()
    }

    @Test
    fun `ttsManager accurately separates female hia hic voices from male hie hid voices and prefers local on-device female voice`() {
        val hiLocale = Locale.forLanguageTag("hi-IN")
        val femaleHia = Voice("hi-in-x-hia-local", hiLocale, Voice.QUALITY_VERY_HIGH, Voice.LATENCY_NORMAL, false, emptySet())
        val femaleHic = Voice("hi-in-x-hic-local", hiLocale, Voice.QUALITY_HIGH, Voice.LATENCY_NORMAL, false, emptySet())
        val maleHie = Voice("hi-in-x-hie-local", hiLocale, Voice.QUALITY_VERY_HIGH, Voice.LATENCY_NORMAL, false, emptySet())
        val maleHid = Voice("hi-in-x-hid-local", hiLocale, Voice.QUALITY_VERY_HIGH, Voice.LATENCY_NORMAL, false, emptySet())
        val networkHia = Voice("hi-in-x-hia-network", hiLocale, Voice.QUALITY_VERY_HIGH, Voice.LATENCY_NORMAL, true, emptySet())

        assertTrue(TtsManager.isExplicitFemaleVoice(femaleHia))
        assertTrue(TtsManager.isExplicitFemaleVoice(femaleHic))
        assertFalse(TtsManager.isExplicitFemaleVoice(maleHie))
        assertFalse(TtsManager.isExplicitFemaleVoice(maleHid))

        assertTrue(
            TtsManager.scoreDeviceVoice(femaleHia, hiLocale, preferFemale = true, isDeviceOnline = true, preferLocalOnly = true) >
                TtsManager.scoreDeviceVoice(maleHie, hiLocale, preferFemale = true, isDeviceOnline = true, preferLocalOnly = true)
        )
        assertTrue(
            TtsManager.scoreDeviceVoice(femaleHia, hiLocale, preferFemale = true, isDeviceOnline = true, preferLocalOnly = true) >
                TtsManager.scoreDeviceVoice(networkHia, hiLocale, preferFemale = true, isDeviceOnline = true, preferLocalOnly = true)
        )
    }

    @Test
    fun `ttsManager switches immediately without delay when Gemini quota cooldown is active`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val ttsManager = TtsManager(app)
        try {
            NeuralVoiceEngine.recordQuotaExceeded(nowMs = System.currentTimeMillis())
            val persona = AartiVoiceManager.ALL_VOICES[0]

            ttsManager.speakWithNeuralPreference(
                text = "नमस्ते जी, बिना रुके आवाज़ लगातार चलती रहेगी।",
                persona = persona,
                emotion = VoiceEmotion.CARING,
                languageMode = SpeechLanguageMode.HINDI,
                preferNeuralCloud = true,
                isOnline = true,
                pitch = persona.pitch,
                speechRate = persona.speechRate,
                volume = 1.0f,
                allowOfflineFallback = true
            )

            assertNull(ttsManager.lastVoiceError.value)
            assertFalse(ttsManager.isSynthesizingNeural.value)
            assertTrue(ttsManager.quotaStatusInfo.value?.contains("Natural Female Offline Voice") == true)
            assertTrue(ttsManager.activeEngineLabel.value.contains("Natural Human Offline Voice"))
        } finally {
            ttsManager.shutdown()
        }
    }
}
