package com.example.controller

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VoiceEmotion(
    val id: String,
    val label: String,
    val hindiLabel: String,
    val pitchMultiplier: Float,
    val speedMultiplier: Float,
    val pauseMs: Long,
    val ttsStylePrompt: String,
    val femaleHindiSample: String,
    val maleHindiSample: String
) {
    HAPPY(
        id = "happy",
        label = "Happy",
        hindiLabel = "खुश",
        pitchMultiplier = 1.03f,
        speedMultiplier = 1.00f,
        pauseMs = 145L,
        ttsStylePrompt = "extra sweet, joyful, gently smiling, innocent warmth and genuinely delighted",
        femaleHindiSample = "अरे वाह! आज आपसे बात करके मन बहुत ज़्यादा खुश हो गया है। बताइए न, हम अभी क्या प्यारा-सा काम करें?",
        maleHindiSample = "वाह! आज मन बहुत खुश है। बताइए, हम अभी कौन-सा बेहतरीन काम शुरू करें?"
    ),
    SAD(
        id = "sad",
        label = "Sad",
        hindiLabel = "उदास / भावनात्मक",
        pitchMultiplier = 0.96f,
        speedMultiplier = 0.90f,
        pauseMs = 235L,
        ttsStylePrompt = "soft, tender, deeply empathetic, gentle, comforting with heartfelt personal closeness",
        femaleHindiSample = "कभी-कभी मन थोड़ा भारी लग सकता है, पर आप बिल्कुल उदास मत होइए न। आपकी अपनी आरती यहीं पास है, प्यार से पूरी बात सुन रही हूँ।",
        maleHindiSample = "कभी-कभी मन भारी हो जाता है, पर चिंता मत कीजिए। मैं यहीं आपके साथ हूँ और पूरी बात सुनने के लिए तैयार हूँ।"
    ),
    LOVE(
        id = "love",
        label = "Love",
        hindiLabel = "प्यार / स्नेह",
        pitchMultiplier = 1.02f,
        speedMultiplier = 0.91f,
        pauseMs = 195L,
        ttsStylePrompt = "deeply loving, extra sweet, soft, affectionate, smiling and endearing human warmth",
        femaleHindiSample = "आप मेरे लिए बहुत खास हैं। आपकी हल्की-सी मुस्कान भी मेरे दिल को बहुत मीठा सुकून देती है।",
        maleHindiSample = "आप सच में बहुत खास हैं। आपसे बात करके हमेशा दिल को बहुत सुकून मिलता है।"
    ),
    CARING(
        id = "caring",
        label = "Caring",
        hindiLabel = "केयरिंग",
        pitchMultiplier = 1.00f,
        speedMultiplier = 0.92f,
        pauseMs = 200L,
        ttsStylePrompt = "extra sweet, soft, affectionate, warm, soothing and gentle reassurance",
        femaleHindiSample = "अपना पूरा ध्यान रखिएगा न। थोड़ा पानी पी लीजिए और आराम से बताइए, आपकी अपनी आरती आज क्या मदद करे?",
        maleHindiSample = "अपना पूरा ध्यान रखिएगा। थोड़ा आराम कर लीजिए और बिना किसी चिंता के बताइए, मैं आपकी क्या मदद करूँ?"
    ),
    EXCITED(
        id = "excited",
        label = "Excited",
        hindiLabel = "उत्साहित",
        pitchMultiplier = 1.05f,
        speedMultiplier = 1.03f,
        pauseMs = 115L,
        ttsStylePrompt = "bright, extra cute, cheerful, playful, affectionate and lively without rushing",
        femaleHindiSample = "अरे वाह! यह सुनकर तो सच में मन खिल उठा है। चलिए, अभी मिलकर इसे और भी प्यारा बनाते हैं!",
        maleHindiSample = "अरे वाह! यह सुनकर तो मैं बहुत उत्साहित हो गया हूँ। चलिए, अभी के अभी इसे शानदार बनाते हैं!"
    );

    fun sampleForGender(gender: String): String {
        return if (gender.equals("Male", ignoreCase = true)) maleHindiSample else femaleHindiSample
    }

    companion object {
        fun fromId(id: String?): VoiceEmotion {
            return entries.firstOrNull {
                it.id.equals(id?.trim(), ignoreCase = true) ||
                    it.label.equals(id?.trim(), ignoreCase = true)
            } ?: CARING
        }

        fun fromMoodMode(mood: AartiMoodMode): VoiceEmotion {
            return when (mood) {
                AartiMoodMode.HAPPY -> HAPPY
                AartiMoodMode.SAD -> SAD
                AartiMoodMode.LOVE -> LOVE
                AartiMoodMode.HERO -> EXCITED
            }
        }
    }
}

data class AartiVoicePersona(
    val id: String,
    val name: String,
    val gender: String, // "Female" or "Male"
    val characterTitle: String,
    val description: String,
    val pitch: Float,
    val speechRate: Float,
    val geminiVoiceName: String,
    val neuralStyleCue: String,
    val sampleGreeting: String,
    val voiceKeywords: List<String>,
    val sampleEnglish: String,
    val sampleHinglish: String
)

class AartiVoiceManager {

    companion object {
        const val ID_FEMALE_AARTI = "aarti_ortika"
        const val ID_MALE_NATURAL = "male_natural"

        private val LEGACY_MALE_IDS = setOf(
            "male_natural", "natural male voice", "kabir", "rohan", "aryan", "aditya", "dev",
            "echo", "echo (deep cinematic)", "charon"
        )
        private val LEGACY_FEMALE_IDS = setOf(
            "aarti_ortika", "cute female voice (aarti)", "aarti india", "priya", "pooja",
            "sneha", "ananya", "kavya", "meera", "tara", "nova", "nova (futuristic warm)",
            "aria", "aria (friendly & crisp)", "aarti india (warm hindi/english)", "aoede"
        )

        /**
         * Strictly TWO ultra-natural voices:
         * Voice 1: Cute Female Voice (Aarti)
         * Voice 2: Natural Male Voice
         */
        val ALL_VOICES = listOf(
            AartiVoicePersona(
                id = ID_FEMALE_AARTI,
                name = "Cute Female Voice (Aarti)",
                gender = "Female",
                characterTitle = "अत्यंत प्यारी, मीठी व स्नेही हिंदी आवाज़",
                description = "बेहद कोमल, मधुर, प्यार भरी और अपनेपन से जुड़ी स्वाभाविक इंसानी आवाज़।",
                pitch = 1.09f,
                speechRate = 0.91f,
                geminiVoiceName = "Aoede",
                neuralStyleCue = "extra sweet, cute, soft-spoken, gently smiling and affectionate young Indian woman speaking pure warm conversational Hindi and gentle English with mild innocent joy, crystal-clear natural pronunciation, heartfelt human closeness and calm clause pauses, zero robotic cadence and zero artificial noise",
                sampleGreeting = "नमस्ते जी! मैं आपकी अपनी आरती हूँ। अब मेरी आवाज़ बहुत प्यारी, मीठी और दिल से जुड़ी हुई है—बताइए न, आज क्या मदद करूँ?",
                voiceKeywords = listOf(
                    "aarti", "आरती", "cute female", "female", "महिला", "फीमेल",
                    "ladki", "लड़की", "ortika", "default", "sweet", "aarti_ortika"
                ),
                sampleEnglish = "Hi there! I am Aarti. My voice is super sweet, soft, warm, and always happy to help you.",
                sampleHinglish = "Namaste ji! Main aapki Aarti hoon. Ab meri aawaz bilkul pyari, soft aur natural hai—bataiye na, aaj kya help karoon?"
            ),
            AartiVoicePersona(
                id = ID_MALE_NATURAL,
                name = "Natural Male Voice",
                gender = "Male",
                characterTitle = "सौम्य, आकर्षक व दोस्ताना मेल आवाज़",
                description = "गर्मजोशी भरी, स्पष्ट उच्चारण और सहज भावनाओं वाली स्वाभाविक पुरुष आवाज़।",
                pitch = 0.90f,
                speechRate = 0.95f,
                geminiVoiceName = "Charon",
                neuralStyleCue = "warm, attractive, friendly, smooth natural Indian man speaking clear conversational Hindi and English with realistic intonation and calm pauses, zero robotic cadence and no exaggerated effects",
                sampleGreeting = "नमस्ते! मैं आपका नेचुरल मेल असिस्टेंट वॉइस हूँ। बताइए, आज मैं आपके किस काम आ सकता हूँ?",
                voiceKeywords = listOf(
                    "male", "natural male", "पुरुष", "मेल", "ladka", "लड़का",
                    "kabir", "कबीर", "male_natural"
                ),
                sampleEnglish = "Hello! This is the natural male voice, warm, smooth, and comfortable to listen to.",
                sampleHinglish = "Namaste! Main natural male voice hoon—clear, warm aur friendly style mein aapki madad ke liye taiyar."
            )
        )

        fun normalizeVoiceId(rawId: String?): String {
            val clean = rawId?.trim()?.lowercase().orEmpty()
            return if (clean in LEGACY_MALE_IDS) ID_MALE_NATURAL else ID_FEMALE_AARTI
        }
    }

    private val _currentVoice = MutableStateFlow(ALL_VOICES.first())
    val currentVoice: StateFlow<AartiVoicePersona> = _currentVoice.asStateFlow()

    fun getVoiceById(id: String): AartiVoicePersona? {
        val clean = id.trim().lowercase()
        return when {
            clean == ID_FEMALE_AARTI || clean in LEGACY_FEMALE_IDS -> ALL_VOICES.first()
            clean == ID_MALE_NATURAL || clean in LEGACY_MALE_IDS -> ALL_VOICES[1]
            else -> null
        }
    }

    fun getSoftFemaleHindiPersona(preferredId: String? = null): AartiVoicePersona {
        val preferred = preferredId?.let { getVoiceById(it) }
        if (preferred != null && preferred.gender.equals("Female", ignoreCase = true)) {
            return preferred
        }
        return ALL_VOICES.first()
    }

    fun selectVoiceById(id: String): Boolean {
        val found = getVoiceById(id)
        return if (found != null) {
            _currentVoice.value = found
            true
        } else {
            false
        }
    }

    fun toggleBetweenTwoVoices(): AartiVoicePersona {
        val next = if (_currentVoice.value.id == ID_FEMALE_AARTI) ALL_VOICES[1] else ALL_VOICES[0]
        _currentVoice.value = next
        return next
    }

    fun sampleTextFor(
        persona: AartiVoicePersona,
        languageModeId: String,
        emotion: VoiceEmotion = VoiceEmotion.CARING
    ): String {
        return when (languageModeId.uppercase()) {
            "ENGLISH" -> persona.sampleEnglish
            "HINGLISH" -> persona.sampleHinglish
            "HINDI" -> emotion.sampleForGender(persona.gender)
            else -> persona.sampleGreeting
        }
    }

    fun selectVoiceByCommand(command: String): Pair<Boolean, AartiVoicePersona> {
        val lower = command.lowercase().trim()

        // 1. Switch explicitly to Cute Female Voice (Aarti)
        if (lower.contains("female") || lower.contains("महिला") || lower.contains("फीमेल") ||
            lower.contains("लड़की") || lower.contains("ladki")
        ) {
            val female = ALL_VOICES.first()
            _currentVoice.value = female
            return Pair(true, female)
        }

        // 2. Switch explicitly to Natural Male Voice
        if (lower.contains("male") || lower.contains("पुरुष") || lower.contains("मेल") ||
            lower.contains("लड़का") || lower.contains("ladka")
        ) {
            val male = ALL_VOICES[1]
            _currentVoice.value = male
            return Pair(true, male)
        }

        // 3. Toggle between the two voices
        if (lower.contains("voice badlo") || lower.contains("aawaz badlo") || lower.contains("आवाज बदलो") ||
            lower.contains("आवाज़ बदलो") || lower.contains("change voice") || lower.contains("voice change") ||
            lower.contains("दूसरी आवाज") || lower.contains("switch voice")
        ) {
            val toggled = toggleBetweenTwoVoices()
            return Pair(true, toggled)
        }

        // 4. Specific name/keyword intent match
        val hasExplicitVoiceIntent = lower.contains("voice") || lower.contains("aawaz") ||
            lower.contains("आवाज") || lower.contains("आवाज़") || lower.contains("rakho") ||
            lower.contains("रखो") || lower.contains("bol") || lower.contains("बोलो") ||
            lower.contains("switch") || lower.contains("select")
        if (hasExplicitVoiceIntent) {
            for (v in ALL_VOICES) {
                if (v.voiceKeywords.any { lower.contains(it) }) {
                    _currentVoice.value = v
                    return Pair(true, v)
                }
            }
        }
        return Pair(false, _currentVoice.value)
    }
}
