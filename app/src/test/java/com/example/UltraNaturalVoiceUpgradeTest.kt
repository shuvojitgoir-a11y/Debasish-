package com.example

import android.app.Application
import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.speech.tts.Voice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.example.controller.AartiVoiceManager
import com.example.controller.VoiceEmotion
import com.example.data.ApiKeyStorage
import com.example.ui.MainViewModel
import com.example.ui.Screen
import com.example.ui.screens.VoiceTestingScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.NeuralVoiceEngine
import com.example.util.SpeechLanguageMode
import com.example.util.TtsManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class UltraNaturalVoiceUpgradeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun resetQuotaBefore() {
        NeuralVoiceEngine.resetQuotaState()
    }

    @After
    fun resetQuotaAfter() {
        NeuralVoiceEngine.resetQuotaState()
    }

    @Test
    fun `voice catalog enforces strictly two human-like voices with Hindi defaults`() {
        val manager = AartiVoiceManager()
        assertEquals(2, AartiVoiceManager.ALL_VOICES.size)

        val female = AartiVoiceManager.ALL_VOICES[0]
        val male = AartiVoiceManager.ALL_VOICES[1]

        assertEquals(AartiVoiceManager.ID_FEMALE_AARTI, female.id)
        assertEquals("Cute Female Voice (Aarti)", female.name)
        assertEquals("Aoede", female.geminiVoiceName)
        assertEquals("Female", female.gender)

        assertEquals(AartiVoiceManager.ID_MALE_NATURAL, male.id)
        assertEquals("Natural Male Voice", male.name)
        assertEquals("Charon", male.geminiVoiceName)
        assertEquals("Male", male.gender)

        // Switching cycles strictly between Female Aarti and Natural Male
        val toggledToMale = manager.toggleBetweenTwoVoices()
        assertEquals(male.id, toggledToMale.id)
        val toggledBackToFemale = manager.toggleBetweenTwoVoices()
        assertEquals(female.id, toggledBackToFemale.id)

        // Voice command detection switches cleanly
        val (maleMatched, maleChosen) = manager.selectVoiceByCommand("Male voice lagao")
        assertTrue(maleMatched)
        assertEquals(male.id, maleChosen.id)
        val (femaleMatched, femaleChosen) = manager.selectVoiceByCommand("Aarti female voice lagao")
        assertTrue(femaleMatched)
        assertEquals(female.id, femaleChosen.id)
    }

    @Test
    fun `five emotions have expressive Hindi samples without artificial breathing cues`() {
        val expectedIds = listOf("happy", "sad", "love", "caring", "excited")
        assertEquals(expectedIds, VoiceEmotion.entries.map { it.id })

        VoiceEmotion.entries.forEach { emotion ->
            assertTrue(emotion.femaleHindiSample.isNotBlank())
            assertTrue(emotion.maleHindiSample.isNotBlank())
            assertTrue(emotion.ttsStylePrompt.isNotBlank())
            assertFalse("No breath cues allowed", emotion.ttsStylePrompt.contains("inhale", ignoreCase = true))
            assertFalse("No exhale cues allowed", emotion.ttsStylePrompt.contains("exhale", ignoreCase = true))
            assertFalse("No sigh cues allowed", emotion.ttsStylePrompt.contains("sigh", ignoreCase = true))
        }

        val manager = AartiVoiceManager()
        val femaleLoveSample = manager.sampleTextFor(AartiVoiceManager.ALL_VOICES[0], "HINDI", VoiceEmotion.LOVE)
        val maleLoveSample = manager.sampleTextFor(AartiVoiceManager.ALL_VOICES[1], "HINDI", VoiceEmotion.LOVE)
        assertTrue(femaleLoveSample.contains("खास"))
        assertTrue(maleLoveSample.contains("दिल"))
        assertFalse(femaleLoveSample == maleLoveSample)
    }

    @Test
    fun `fresh apiKeyStorage defaults voice language to Hindi and emotion to Caring`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = ApiKeyStorage(context)

        assertEquals("HINDI", storage.getVoiceLanguageMode())
        assertEquals("caring", storage.getVoiceEmotionId())
        assertTrue(storage.isOnlineNeuralVoicePreferred())
        assertEquals(AartiVoiceManager.ID_FEMALE_AARTI, storage.getPreferredVoiceId())
        assertEquals(SpeechLanguageMode.HINDI, SpeechLanguageMode.fromId(null))
    }

    @Test
    fun `neuralVoiceEngine parses PCM rates builds valid WAV headers and computes RMS amplitude`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = NeuralVoiceEngine(context)

        assertEquals(24000, NeuralVoiceEngine.parseSampleRate("audio/L16;codec=pcm;rate=24000"))
        assertEquals(16000, NeuralVoiceEngine.parseSampleRate("audio/pcm;rate=16000"))
        assertEquals(24000, NeuralVoiceEngine.parseSampleRate("audio/pcm"))

        val pcmBytes = byteArrayOf(0x00, 0x20, 0x00, -0x20, 0x00, 0x40, 0x00, -0x40)
        val wav = NeuralVoiceEngine.wrapPcmAsWav(pcmBytes, sampleRate = 24000)
        assertEquals(44 + pcmBytes.size, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))

        val amp = NeuralVoiceEngine.computePcmRmsAmplitude(pcmBytes, 0, pcmBytes.size)
        assertTrue("Amplitude should be positive in [0..1]", amp > 0f && amp <= 1f)

        val prompt = NeuralVoiceEngine.buildTtsDirectorPrompt(
            spokenText = "नमस्ते! आज मैं बहुत खुश हूँ।",
            persona = AartiVoiceManager.ALL_VOICES[0],
            emotion = VoiceEmotion.HAPPY,
            languageMode = SpeechLanguageMode.HINDI
        )
        assertTrue(prompt.contains("नमस्ते! आज मैं बहुत खुश हूँ।"))
        assertTrue(prompt.contains("Hindi"))

        engine.stopPlayback()
    }

    @Test
    fun `ttsManager scores female vs male Hindi voices accurately`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val ttsManager = TtsManager(context)

        val femaleHindi = Voice("hi-in-x-hia-local", Locale("hi", "IN"), Voice.QUALITY_VERY_HIGH, Voice.LATENCY_NORMAL, false, emptySet())
        val maleHindi = Voice("hi-in-x-hid-local", Locale("hi", "IN"), Voice.QUALITY_VERY_HIGH, Voice.LATENCY_NORMAL, false, emptySet())

        val femaleForFemalePersona = TtsManager.scoreDeviceVoice(femaleHindi, Locale("hi", "IN"), true, isDeviceOnline = false)
        val maleForFemalePersona = TtsManager.scoreDeviceVoice(maleHindi, Locale("hi", "IN"), true, isDeviceOnline = false)
        assertTrue(femaleForFemalePersona > maleForFemalePersona)

        val offlineFemaleNeural = Voice("hi-in-x-hia-neural-local", Locale("hi", "IN"), Voice.QUALITY_VERY_HIGH, Voice.LATENCY_NORMAL, false, emptySet())
        val networkOnlyFemale = Voice("hi-in-x-hia-network", Locale("hi", "IN"), Voice.QUALITY_VERY_HIGH, Voice.LATENCY_NORMAL, true, emptySet())
        assertTrue(
            "Local offline neural female voice should outrank network-required voice when offline",
            TtsManager.scoreDeviceVoice(offlineFemaleNeural, Locale("hi", "IN"), true, isDeviceOnline = false) >
                TtsManager.scoreDeviceVoice(networkOnlyFemale, Locale("hi", "IN"), true, isDeviceOnline = false)
        )

        val maleForMalePersona = TtsManager.scoreDeviceVoice(maleHindi, Locale("hi", "IN"), false)
        val femaleForMalePersona = TtsManager.scoreDeviceVoice(femaleHindi, Locale("hi", "IN"), false)
        assertTrue(maleForMalePersona > femaleForMalePersona)

        ttsManager.shutdown()
    }

    @Test
    fun `mainViewModel manages VoiceTester navigation emotion switch and two-voice toggle`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = MainViewModel(app)

        assertEquals(SpeechLanguageMode.HINDI, vm.voiceLanguageMode.value)
        assertEquals(VoiceEmotion.CARING, vm.selectedEmotion.value)
        assertEquals(AartiVoiceManager.ID_FEMALE_AARTI, vm.currentVoice.value.id)

        vm.navigateTo(Screen.VoiceTester)
        assertEquals(Screen.VoiceTester, vm.currentScreen.value)

        vm.setVoiceEmotion(VoiceEmotion.LOVE)
        assertEquals(VoiceEmotion.LOVE, vm.selectedEmotion.value)

        vm.switchBetweenTwoVoices(speakPreview = false)
        assertEquals(AartiVoiceManager.ID_MALE_NATURAL, vm.currentVoice.value.id)

        vm.switchBetweenTwoVoices(speakPreview = false)
        assertEquals(AartiVoiceManager.ID_FEMALE_AARTI, vm.currentVoice.value.id)

        vm.navigateBack()
        assertEquals(Screen.Home, vm.currentScreen.value)
    }

    @Test
    fun `voiceTestingScreen exposes female male previews switch 5 emotions and custom Hindi test`() {
        var currentVoiceId by mutableStateOf(AartiVoiceManager.ID_FEMALE_AARTI)
        var selectedEmotion by mutableStateOf(VoiceEmotion.CARING)
        var onlineNeural by mutableStateOf(true)
        var previewedFemaleEmotion: VoiceEmotion? = null
        var previewedMaleEmotion: VoiceEmotion? = null
        var switchCalls = 0
        var spokenText: String? = null
        var spokenEmotion: VoiceEmotion? = null
        var stopped = false

        composeRule.setContent {
            MyApplicationTheme {
                VoiceTestingScreen(
                    currentVoiceId = currentVoiceId,
                    selectedEmotion = selectedEmotion,
                    useOnlineNeuralVoice = onlineNeural,
                    isOnline = true,
                    isPlaying = false,
                    isSynthesizing = false,
                    engineStatusLabel = "Gemini 3.1 Neural Cloud Voice (Aoede)",
                    voiceError = "Sample network warning",
                    onSelectVoice = { currentVoiceId = it },
                    onSwitchVoice = {
                        switchCalls++
                        currentVoiceId = if (currentVoiceId == AartiVoiceManager.ID_FEMALE_AARTI) {
                            AartiVoiceManager.ID_MALE_NATURAL
                        } else {
                            AartiVoiceManager.ID_FEMALE_AARTI
                        }
                    },
                    onPreviewFemale = { previewedFemaleEmotion = it },
                    onPreviewMale = { previewedMaleEmotion = it },
                    onSelectEmotion = { selectedEmotion = it },
                    onToggleOnlineNeuralVoice = { onlineNeural = it },
                    onSpeakHindiText = { txt, emo ->
                        spokenText = txt
                        spokenEmotion = emo
                    },
                    onStopVoice = { stopped = true },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("voice_tester_error_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("voice_tester_preview_female").performScrollTo().performClick()
        assertEquals(VoiceEmotion.CARING, previewedFemaleEmotion)

        composeRule.onNodeWithTag("voice_tester_preview_male").performScrollTo().performClick()
        assertEquals(VoiceEmotion.CARING, previewedMaleEmotion)

        composeRule.onNodeWithTag("voice_tester_switch_button").performScrollTo().performClick()
        assertEquals(1, switchCalls)
        assertEquals(AartiVoiceManager.ID_MALE_NATURAL, currentVoiceId)

        VoiceEmotion.entries.forEach { emotion ->
            composeRule.onNodeWithTag("voice_tester_emotion_${emotion.id}").performScrollTo().performClick()
            assertEquals(emotion, selectedEmotion)
        }

        composeRule.onNodeWithTag("voice_tester_hindi_input").performScrollTo().performTextReplacement("आज मौसम बहुत सुहावना है।")
        composeRule.onNodeWithTag("voice_tester_speak_hindi_button").performScrollTo().performClick()
        assertEquals("आज मौसम बहुत सुहावना है।", spokenText)
        assertEquals(VoiceEmotion.EXCITED, spokenEmotion)

        composeRule.onNodeWithTag("voice_tester_stop_button").performScrollTo().performClick()
        assertTrue(stopped)
    }

    @Test
    fun `voiceTestingScreen displays amber quota fallback banner instead of error banner when auto-switched offline`() {
        composeRule.setContent {
            MyApplicationTheme {
                VoiceTestingScreen(
                    currentVoiceId = AartiVoiceManager.ID_FEMALE_AARTI,
                    selectedEmotion = VoiceEmotion.CARING,
                    useOnlineNeuralVoice = true,
                    isOnline = true,
                    isPlaying = true,
                    isSynthesizing = false,
                    engineStatusLabel = "Natural Human Offline Voice (Cute Female Voice (Aarti) • Auto-retry in 20s)",
                    voiceError = null,
                    quotaStatusText = "Gemini TTS quota reached — switched seamlessly to Natural Offline Voice (auto-retry in 20s)",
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
        }

        composeRule.onNodeWithTag("voice_tester_quota_banner").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("voice_tester_error_banner").assertDoesNotExist()
    }
}
