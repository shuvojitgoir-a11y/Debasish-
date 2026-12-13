package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.controller.AartiVoicePersona
import com.example.controller.VoiceEmotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.sin

enum class SpeechLanguageMode(val id: String, val label: String) {
    HINDI("HINDI", "Hindi (Default)"),
    AUTO_MULTI("AUTO_MULTI", "Auto (Hi/En/Hinglish)"),
    ENGLISH("ENGLISH", "English"),
    HINGLISH("HINGLISH", "Hinglish");

    companion object {
        fun fromId(id: String?): SpeechLanguageMode {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: HINDI
        }
    }
}

enum class ActiveVoiceEngineType {
    IDLE,
    GEMINI_NEURAL_CLOUD,
    DEVICE_NATURAL_OFFLINE,
    STRICT_LOCK_ERROR
}

data class VoiceSessionEvent(
    val turn: Int,
    val requestId: Long,
    val labMode: Boolean,
    val voiceId: String,
    val geminiVoiceName: String,
    val emotion: String,
    val engineUsed: ActiveVoiceEngineType,
    val attempts: Int,
    val status: String
)

class TtsManager(private val context: Context) {
    companion object {
        private const val TAG = "DG_TtsManager"
        private const val MAX_SESSION_LOG_ENTRIES = 60
        private val ROMAN_HINDI_KEYWORDS = setOf(
            "hai", "hain", "khol", "kholo", "karo", "kara", "gaya", "gayi", "hoon", "hu", "nahi", "aap", "tum",
            "mode", "ji", "kar", "diya", "diye", "bhai", "namaste", "suno", "theek", "kaise", "kya",
            "shuru", "band", "uthao", "kato", "kaat", "khana", "kaam", "raha", "rahi", "chalu",
            "chahiye", "baad", "abhi", "denge", "bolo", "bolie", "shukriya", "dhanyawad", "aaya",
            "main", "mera", "meri", "aapki", "aapka", "batao", "bataiye", "karna", "sakti", "sakta",
            "bilkul", "accha", "achha", "aur", "liye", "kuch", "sab", "hamesha", "chaliye", "dijiye", "lagao"
        )
        private val OPEN_VOWELS = setOf(
            'a', 'e', 'i', 'o', 'u', 'A', 'E', 'I', 'O', 'U',
            'अ', 'आ', 'इ', 'ई', 'उ', 'ऊ', 'ए', 'ऐ', 'ओ', 'औ',
            'ा', 'ि', 'ी', 'ु', 'ू', 'े', 'ै', 'ो', 'ौ'
        )
        private val EMOJI_AND_SYMBOLS_REGEX = Regex("[\\p{So}\\p{Cs}\\uFE0E\\uFE0F\\u200D\\u2600-\\u27BF]+")
        private val MARKDOWN_LINK_REGEX = Regex("\\[([^\\]]+)]\\([^)]+\\)")
        private val URL_REGEX = Regex("https?://\\S+")
        private val SENTENCE_SPLIT_REGEX = Regex("(?<=[.!?।])\\s+|\\n+")

        fun isExplicitFemaleVoice(voice: Voice): Boolean {
            val name = voice.name.lowercase()
            return name.contains("female") || name.contains("fem") ||
                name.contains("woman") || name.contains("girl") ||
                name.contains("-a-") || name.contains("-c-") || name.contains("-f-") ||
                name.contains("hia") || name.contains("hic") || name.contains("hif") || name.contains("cfn") ||
                name.contains("ena") || name.contains("enc") || name.contains("ene") || name.contains("enf") ||
                name.contains("ahp") || name.contains("sfb") || name.contains("sfc") ||
                name.contains("iob") || name.contains("iog") ||
                name.contains("hin-ind-f") || name.contains("eng-ind-f")
        }

        fun scoreDeviceVoice(
            voice: Voice,
            targetLocale: Locale,
            preferFemale: Boolean,
            isDeviceOnline: Boolean = false,
            preferLocalOnly: Boolean = false
        ): Int {
            val name = voice.name.lowercase()
            val targetLang = targetLocale.language
            var score = 0
            if (voice.locale?.language.equals(targetLang, ignoreCase = true)) score += 38
            if (voice.locale?.country.equals("IN", ignoreCase = true)) score += 24

            if (voice.quality >= Voice.QUALITY_VERY_HIGH) score += 44
            else if (voice.quality >= Voice.QUALITY_HIGH) score += 28
            else if (voice.quality <= Voice.QUALITY_LOW) score -= 80

            if (voice.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) == true) {
                score -= 280
            }
            if (!voice.isNetworkConnectionRequired) {
                score += 60
            } else if (preferLocalOnly) {
                score -= 400
            } else if (!isDeviceOnline) {
                score -= 200
            }
            if (name.contains("neural") || name.contains("natural") ||
                name.contains("wavenet") || name.contains("studio") ||
                name.contains("journey") || name.contains("chirp") ||
                name.contains("hifi") || name.contains("-v2") || name.contains("hd")
            ) {
                score += 42
            }
            if (name.contains("espeak") || name.contains("pico") || name.contains("legacy") || name.contains("-classic")) {
                score -= 120
            }

            val looksMale = (name.contains("male") && !name.contains("female")) ||
                name.contains("-b-") || name.contains("-d-") || name.contains("-e-") ||
                name.contains("hib") || name.contains("hid") || name.contains("hie") ||
                name.contains("enb") || name.contains("end") || name.contains("ind-m")
            val looksFemale = isExplicitFemaleVoice(voice)

            if (preferFemale) {
                if (looksFemale) score += 58
                if (looksMale) score -= 95
            } else {
                if (looksMale) score += 52
                if (looksFemale) score -= 55
            }
            return score
        }
    }

    private data class SpeechRequestSnapshot(
        val text: String,
        val persona: AartiVoicePersona,
        val emotion: VoiceEmotion,
        val languageMode: SpeechLanguageMode,
        val preferNeuralCloud: Boolean,
        val pitch: Float,
        val speechRate: Float,
        val volume: Float,
        val allowOfflineFallback: Boolean,
        val strictLabMode: Boolean
    )

    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private var ttsInitFailed = false
    private val ttsScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var lipSyncJob: Job? = null
    private var fallbackJob: Job? = null
    private var neuralJob: Job? = null
    private var quotaRecoveryJob: Job? = null

    private val requestSequence = AtomicLong(0L)
    private val turnSequence = AtomicInteger(0)
    private val sessionLogLock = Any()
    private val sessionLogBuffer = ArrayDeque<VoiceSessionEvent>(MAX_SESSION_LOG_ENTRIES)

    @Volatile
    private var lastSpeechRequest: SpeechRequestSnapshot? = null

    private val neuralVoiceEngine by lazy { NeuralVoiceEngine(context.applicationContext) }
    private var lastNeuralAudio: SynthesizedNeuralAudio? = null
    @Volatile
    private var lastKnownDeviceOnline: Boolean = true
    @Volatile
    private var lastAppliedLocaleKey: String? = null
    @Volatile
    private var lastAppliedPreferFemale: Boolean? = null
    @Volatile
    private var lockedDeviceVoiceName: String? = null

    @Volatile
    internal var deviceTtsSpeakObserverForTest: ((text: String, gender: String, voiceName: String?) -> Unit)? = null

    fun warmUpNeuralEngine(voiceName: String = "Aoede") {
        ttsScope.launch(Dispatchers.IO) {
            neuralVoiceEngine.warmUp(voiceName)
        }
    }

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _isSynthesizingNeural = MutableStateFlow(false)
    val isSynthesizingNeural: StateFlow<Boolean> = _isSynthesizingNeural.asStateFlow()

    private val _activeEngineLabel = MutableStateFlow("Natural Hindi Voice Ready")
    val activeEngineLabel: StateFlow<String> = _activeEngineLabel.asStateFlow()

    private val _activeEngineType = MutableStateFlow(ActiveVoiceEngineType.IDLE)
    val activeEngineType: StateFlow<ActiveVoiceEngineType> = _activeEngineType.asStateFlow()

    private val _sessionTurnCount = MutableStateFlow(0)
    val sessionTurnCount: StateFlow<Int> = _sessionTurnCount.asStateFlow()

    private val _voiceSessionLogs = MutableStateFlow<List<VoiceSessionEvent>>(emptyList())
    val voiceSessionLogs: StateFlow<List<VoiceSessionEvent>> = _voiceSessionLogs.asStateFlow()

    private val _lockedVoiceSnapshotLabel = MutableStateFlow("Cute Female Voice (Aarti) • Aoede")
    val lockedVoiceSnapshotLabel: StateFlow<String> = _lockedVoiceSnapshotLabel.asStateFlow()

    private val _quotaStatusInfo = MutableStateFlow<String?>(null)
    val quotaStatusInfo: StateFlow<String?> = _quotaStatusInfo.asStateFlow()

    private val _lastVoiceError = MutableStateFlow<String?>(null)
    val lastVoiceError: StateFlow<String?> = _lastVoiceError.asStateFlow()

    /**
     * Real-time lip-sync mouth aperture [0f..1f] synchronized to active speech frames/syllables.
     * Strictly resets to 0f when speech stops or finishes.
     */
    private val _speechAmplitude = MutableStateFlow(0f)
    val speechAmplitude: StateFlow<Float> = _speechAmplitude.asStateFlow()

    private val hindiLocale = Locale.forLanguageTag("hi-IN")
    private val indianEnglishLocale = Locale.forLanguageTag("en-IN")
    private var fileSynthListener: ((String, Boolean) -> Unit)? = null
    private var pendingSpeakText: String? = null
    private var pendingRequestId: Long = 0L
    private var pendingPitch: Float = 1.03f
    private var pendingSpeechRate: Float = 0.94f
    private var pendingVolume: Float = 1.0f
    private var pendingGender: String = "Female"
    private var pendingHindiOnly: Boolean = true
    private var pendingLanguageMode: SpeechLanguageMode = SpeechLanguageMode.HINDI
    private var pendingEmotion: VoiceEmotion = VoiceEmotion.CARING
    @Volatile
    private var activeUtteranceId: String? = null
    @Volatile
    private var activeChunkTextMap: Map<String, String> = emptyMap()
    @Volatile
    private var currentUtteranceText: String = ""

    private data class QueuedSpeechPhrase(
        val requestId: Long,
        val utteranceId: String,
        val text: String,
        val locale: Locale,
        val preferFemale: Boolean,
        val pitch: Float,
        val speechRate: Float,
        val volume: Float,
        val pauseAfterMs: Long
    )

    @Volatile
    private var pendingPhraseQueue: MutableList<QueuedSpeechPhrase> = mutableListOf()
    @Volatile
    private var currentUtteranceItem: QueuedSpeechPhrase? = null
    @Volatile
    private var currentItemRetriedLocally: Boolean = false
    private val failedVoiceNames = java.util.Collections.synchronizedSet(HashSet<String>())
    private var phraseChainJob: Job? = null
    @Volatile
    private var lastRangePulseMs: Long = 0L
    @Volatile
    private var targetPhonemeOpenness: Float = 0f
    var onSpeechFinishedListener: (() -> Unit)? = null

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    ttsInitFailed = false
                    isInitialized = true
                    _isReady.value = true
                    fallbackJob?.cancel()
                    applySpeechAudioAttributes()
                    setupListener()
                    Log.d(TAG, "TTS Initialized successfully.")

                    val pending = pendingSpeakText
                    val pRequestId = pendingRequestId
                    val pPitch = pendingPitch
                    val pRate = pendingSpeechRate
                    val pVol = pendingVolume
                    val pGender = pendingGender
                    val pHindiOnly = pendingHindiOnly
                    val pMode = pendingLanguageMode
                    val pEmotion = pendingEmotion
                    if (!pending.isNullOrBlank() && pRequestId == requestSequence.get()) {
                        pendingSpeakText = null
                        speakInternal(
                            sanitized = pending,
                            pitch = pPitch,
                            speechRate = pRate,
                            volume = pVol,
                            gender = pGender,
                            hindiOnly = pHindiOnly,
                            languageMode = pMode,
                            emotion = pEmotion,
                            requestId = pRequestId,
                            cancelNeuralJob = false,
                            notifyObserver = false
                        )
                    }
                } else {
                    ttsInitFailed = true
                    isInitialized = false
                    _isReady.value = false
                    val pending = pendingSpeakText
                    val pRequestId = pendingRequestId
                    pendingSpeakText = null
                    Log.e(TAG, "TTS Initialization failed with status: $status")
                    if (!pending.isNullOrBlank() && pRequestId == requestSequence.get()) {
                        runFallbackSpeakingSimulation(pending, requestId = pRequestId)
                    } else if (pRequestId == requestSequence.get()) {
                        _isPlaying.value = false
                        _speechAmplitude.value = 0f
                        onSpeechFinishedListener?.invoke()
                    }
                }
            }
        } catch (e: Exception) {
            ttsInitFailed = true
            isInitialized = false
            _isReady.value = false
            Log.e(TAG, "TTS construction error: ${e.message}")
        }
    }

    private fun isCurrentRequest(requestId: Long): Boolean {
        return requestId == requestSequence.get()
    }

    private fun recordSessionEvent(
        requestId: Long,
        labMode: Boolean,
        persona: AartiVoicePersona,
        emotion: VoiceEmotion,
        engineUsed: ActiveVoiceEngineType,
        attempts: Int,
        status: String
    ) {
        val turn = turnSequence.incrementAndGet()
        val event = VoiceSessionEvent(
            turn = turn,
            requestId = requestId,
            labMode = labMode,
            voiceId = persona.id,
            geminiVoiceName = persona.geminiVoiceName,
            emotion = emotion.id,
            engineUsed = engineUsed,
            attempts = attempts,
            status = status
        )
        synchronized(sessionLogLock) {
            if (sessionLogBuffer.size >= MAX_SESSION_LOG_ENTRIES) {
                sessionLogBuffer.removeFirst()
            }
            sessionLogBuffer.addLast(event)
            _voiceSessionLogs.value = sessionLogBuffer.toList()
        }
        _sessionTurnCount.value = turn
    }

    internal fun resetSessionDiagnosticsForTest() {
        synchronized(sessionLogLock) {
            sessionLogBuffer.clear()
            _voiceSessionLogs.value = emptyList()
        }
        turnSequence.set(0)
        _sessionTurnCount.value = 0
        _activeEngineType.value = ActiveVoiceEngineType.IDLE
        _lastVoiceError.value = null
        _quotaStatusInfo.value = null
        deviceTtsSpeakObserverForTest = null
        lastSpeechRequest = null
    }

    private fun applySpeechAudioAttributes() {
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
            tts?.setAudioAttributes(attrs)
        } catch (_: Exception) {}
    }

    private fun setupListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val item = currentUtteranceItem
                if (item != null && !isCurrentRequest(item.requestId)) return
                if (utteranceId != null && utteranceId.startsWith("dg_ai_speech_") &&
                    (utteranceId == activeUtteranceId || activeChunkTextMap.containsKey(utteranceId))
                ) {
                    currentUtteranceText = activeChunkTextMap[utteranceId] ?: currentUtteranceText
                    _isPlaying.value = true
                    startLipSyncEnvelope(item?.requestId ?: requestSequence.get())
                }
            }

            override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                val item = currentUtteranceItem
                if (item != null && !isCurrentRequest(item.requestId)) return
                if (utteranceId != null &&
                    (utteranceId == activeUtteranceId || activeChunkTextMap.containsKey(utteranceId)) &&
                    _isPlaying.value
                ) {
                    val text = activeChunkTextMap[utteranceId] ?: currentUtteranceText
                    val token = if (start in 0 until text.length && end > start) {
                        text.substring(start, end.coerceAtMost(text.length))
                    } else ""
                    targetPhonemeOpenness = estimatePhonemeOpenness(token)
                    _speechAmplitude.value = targetPhonemeOpenness
                    lastRangePulseMs = System.currentTimeMillis()
                }
            }

            override fun onDone(utteranceId: String?) {
                val item = currentUtteranceItem
                if (utteranceId == activeUtteranceId && utteranceId?.startsWith("dg_ai_speech_") == true) {
                    val reqId = item?.requestId ?: return
                    if (!isCurrentRequest(reqId)) return
                    currentItemRetriedLocally = false
                    val nextItem = synchronized(pendingPhraseQueue) {
                        if (pendingPhraseQueue.isNotEmpty()) pendingPhraseQueue.removeAt(0) else null
                    }
                    if (nextItem != null && isCurrentRequest(nextItem.requestId)) {
                        phraseChainJob?.cancel()
                        phraseChainJob = ttsScope.launch {
                            if (nextItem.pauseAfterMs > 0L) delay(nextItem.pauseAfterMs)
                            if (isActive && isCurrentRequest(nextItem.requestId) && _isPlaying.value) {
                                speakNextOrFinish(nextItem, forceLocalOnly = false)
                            }
                        }
                    } else if (isCurrentRequest(reqId)) {
                        finishActiveSpeech()
                        onSpeechFinishedListener?.invoke()
                    }
                }
                if (utteranceId != null && utteranceId.startsWith("dg_synth_")) {
                    fileSynthListener?.invoke(utteranceId, true)
                }
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                val item = currentUtteranceItem
                if (!interrupted && item != null && isCurrentRequest(item.requestId) &&
                    utteranceId == activeUtteranceId && utteranceId?.startsWith("dg_ai_speech_") == true
                ) {
                    finishActiveSpeech()
                }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                handleUtteranceFailure(utteranceId, errorCode)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                handleUtteranceFailure(utteranceId, -1)
            }
        })
    }

    private fun handleUtteranceFailure(utteranceId: String?, errorCode: Int) {
        if (utteranceId == activeUtteranceId && utteranceId?.startsWith("dg_ai_speech_") == true) {
            val currentItem = currentUtteranceItem ?: return
            if (!isCurrentRequest(currentItem.requestId)) return
            try {
                tts?.voice?.name?.let { failedVoiceNames.add(it) }
            } catch (_: Exception) {}
            lastAppliedLocaleKey = null
            lastAppliedPreferFemale = null
            lockedDeviceVoiceName = null

            if (!currentItemRetriedLocally) {
                currentItemRetriedLocally = true
                val retryItem = currentItem.copy(utteranceId = "${currentItem.utteranceId}_r")
                Log.w(TAG, "TTS error ($errorCode); re-locking clear on-device voice and retrying current phrase.")
                if (speakSinglePhrase(retryItem, forceLocalOnly = true)) {
                    return
                }
            }

            currentItemRetriedLocally = false
            val nextItem = synchronized(pendingPhraseQueue) {
                if (pendingPhraseQueue.isNotEmpty()) pendingPhraseQueue.removeAt(0) else null
            }
            if (nextItem != null && isCurrentRequest(nextItem.requestId)) {
                speakNextOrFinish(nextItem, forceLocalOnly = true)
            } else if (isCurrentRequest(currentItem.requestId)) {
                finishActiveSpeech()
                onSpeechFinishedListener?.invoke()
            }
        }
        if (utteranceId != null && utteranceId.startsWith("dg_synth_")) {
            fileSynthListener?.invoke(utteranceId, false)
        }
    }

    private fun speakNextOrFinish(firstCandidate: QueuedSpeechPhrase, forceLocalOnly: Boolean) {
        var candidate: QueuedSpeechPhrase? = firstCandidate
        while (candidate != null) {
            if (!isCurrentRequest(candidate.requestId)) return
            if (speakSinglePhrase(candidate, forceLocalOnly = forceLocalOnly)) {
                return
            }
            candidate = synchronized(pendingPhraseQueue) {
                if (pendingPhraseQueue.isNotEmpty()) pendingPhraseQueue.removeAt(0) else null
            }
        }
        if (isCurrentRequest(firstCandidate.requestId)) {
            finishActiveSpeech()
            onSpeechFinishedListener?.invoke()
        }
    }

    private fun estimatePhonemeOpenness(token: String): Float {
        if (token.isBlank()) return 0.12f
        val trimmed = token.trim()
        if (trimmed.all { !it.isLetterOrDigit() }) return 0.1f
        val vowelCount = trimmed.count { it in OPEN_VOWELS }
        val ratio = vowelCount.toFloat() / trimmed.length.coerceAtLeast(1)
        val lengthBoost = (trimmed.length.coerceAtMost(6) / 6f) * 0.18f
        return (0.42f + ratio * 0.45f + lengthBoost).coerceIn(0.32f, 1.0f)
    }

    private fun startLipSyncEnvelope(requestId: Long = requestSequence.get()) {
        lipSyncJob?.cancel()
        lipSyncJob = ttsScope.launch {
            var phase = 0.0
            while (isActive && isCurrentRequest(requestId) && _isPlaying.value) {
                val now = System.currentTimeMillis()
                val sinceRange = now - lastRangePulseMs
                val amplitude = if (sinceRange < 380L) {
                    val decay = (1f - (sinceRange / 420f)).coerceIn(0.25f, 1f)
                    val syllableRipple = 0.85f + 0.15f * abs(sin(phase)).toFloat()
                    (targetPhonemeOpenness * decay * syllableRipple).coerceIn(0.15f, 1.0f)
                } else {
                    val primary = abs(sin(phase * 1.15))
                    val secondary = abs(sin(phase * 2.4 + 0.7))
                    (0.20f + (primary * 0.55 + secondary * 0.25).toFloat()).coerceIn(0.18f, 0.92f)
                }
                if (isCurrentRequest(requestId)) {
                    _speechAmplitude.value = amplitude
                }
                phase += 0.42
                delay(45L)
            }
            if (isCurrentRequest(requestId)) {
                _speechAmplitude.value = 0f
            }
        }
    }

    internal fun runFallbackSpeakingSimulation(
        sanitized: String,
        customDurationMs: Long? = null,
        requestId: Long = requestSequence.get()
    ) {
        if (!isCurrentRequest(requestId)) return
        fallbackJob?.cancel()
        val wordCount = sanitized.split(Regex("\\s+")).count { it.isNotBlank() }.coerceAtLeast(2)
        val durationMs = customDurationMs ?: (1100L + wordCount * 210L).coerceIn(1200L, 2600L)
        activeUtteranceId = "dg_ai_fallback_${requestId}_${System.currentTimeMillis()}"
        activeChunkTextMap = emptyMap()
        currentUtteranceText = sanitized
        _isPlaying.value = true
        startLipSyncEnvelope(requestId)
        fallbackJob = ttsScope.launch {
            delay(durationMs)
            if (isActive && isCurrentRequest(requestId) && _isPlaying.value) {
                finishActiveSpeech()
                onSpeechFinishedListener?.invoke()
            }
        }
    }

    private fun finishActiveSpeech() {
        fallbackJob?.cancel()
        fallbackJob = null
        phraseChainJob?.cancel()
        phraseChainJob = null
        synchronized(pendingPhraseQueue) {
            pendingPhraseQueue.clear()
        }
        activeUtteranceId = null
        currentUtteranceItem = null
        activeChunkTextMap = emptyMap()
        currentUtteranceText = ""
        lipSyncJob?.cancel()
        lipSyncJob = null
        _speechAmplitude.value = 0f
        _isPlaying.value = false
        abandonAudioFocus()
    }

    private fun requestAudioFocus(): Boolean {
        try {
            if (audioManager == null) return true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val playbackAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(playbackAttributes)
                    .setAcceptsDelayedFocusGain(false)
                    .build()
                audioFocusRequest = req
                return audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                @Suppress("DEPRECATION")
                return audioManager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        } catch (e: Exception) {
            Log.w(TAG, "Audio focus request failed: ${e.message}")
            return true
        }
    }

    private fun abandonAudioFocus() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                audioManager?.abandonAudioFocus(null)
            }
        } catch (_: Exception) {}
    }

    fun cleanSpeechText(input: String): String {
        var clean = input
            .replace(MARKDOWN_LINK_REGEX, "$1")
            .replace(URL_REGEX, "link")
            .replace(EMOJI_AND_SYMBOLS_REGEX, " ")
            .replace(Regex("```[\\s\\S]*?```"), " ")
            .replace(Regex("[*_~`#]+"), " ")
            .replace(Regex("(?m)^\\s*(?:[•\\-*]|\\d+[.)])\\s+"), "")
            .replace("...", ", ")
            .replace("..", ", ")
            .replace(Regex("!{2,}"), "!")
            .replace(Regex("\\?{2,}"), "?")
            .replace(Regex("(?<=[.!?।])\\s*\\n+"), " ")
            .replace(Regex("\\n+"), ". ")
            .replace(Regex("\\s{2,}"), " ")
            .replace(Regex("\\s+([,.!?।])"), "$1")
            .trim()

        val roboticFillers = listOf("okay, ", "sure, ", "alright, ", "okay sure, ", "sure okay, ", "yes, okay, ")
        for (filler in roboticFillers) {
            if (clean.startsWith(filler, ignoreCase = true)) {
                clean = clean.substring(filler.length).trim()
            }
        }
        return clean.ifBlank { input.trim() }
    }

    fun splitIntoNaturalPhrases(text: String): List<String> {
        val rawSentences = text.split(SENTENCE_SPLIT_REGEX)
            .map { it.trim() }
            .filter { it.any { ch -> ch.isLetterOrDigit() } }
        if (rawSentences.isEmpty()) {
            return if (text.isNotBlank()) listOf(text.trim()) else emptyList()
        }
        val phrases = ArrayList<String>(rawSentences.size)
        for (sentence in rawSentences) {
            if (sentence.length <= 95) {
                phrases.add(sentence)
            } else {
                val subClauses = sentence.split(Regex("(?<=[,;:—])\\s+")).filter { it.isNotBlank() }
                var buf = StringBuilder()
                for (clause in subClauses) {
                    if (buf.length + clause.length + 1 > 95 && buf.isNotEmpty()) {
                        phrases.add(buf.toString().trim())
                        buf = StringBuilder()
                    }
                    if (buf.isNotEmpty()) buf.append(' ')
                    buf.append(clause)
                }
                if (buf.isNotEmpty()) phrases.add(buf.toString().trim())
            }
        }
        return phrases
    }

    fun detectChunkLocale(
        chunk: String,
        mode: SpeechLanguageMode = SpeechLanguageMode.HINDI
    ): Locale {
        val hasDevanagari = chunk.any { it in '\u0900'..'\u097F' }
        val words = chunk.lowercase().split(Regex("[\\s,;.!?।]+")).filter { it.isNotBlank() }
        val romanHindiHits = words.count { it in ROMAN_HINDI_KEYWORDS }

        return when (mode) {
            SpeechLanguageMode.ENGLISH -> indianEnglishLocale
            SpeechLanguageMode.HINDI -> hindiLocale
            SpeechLanguageMode.HINGLISH -> if (hasDevanagari || romanHindiHits >= 1) hindiLocale else indianEnglishLocale
            SpeechLanguageMode.AUTO_MULTI -> {
                when {
                    hasDevanagari -> hindiLocale
                    romanHindiHits >= 2 || (romanHindiHits == 1 && words.size <= 5) -> hindiLocale
                    else -> indianEnglishLocale
                }
            }
        }
    }

    private fun shapeForNaturalPronunciation(chunk: String, locale: Locale): String {
        val cleaned = chunk.replace("—", ", ").trim()
        return if (locale.language.equals("en", ignoreCase = true)) {
            cleaned
                .replace(Regex("\\bDG AI\\b", RegexOption.IGNORE_CASE), "D G A I")
                .replace(" & ", " and ")
                .replace("%", " percent")
        } else {
            cleaned
                .replace(Regex("\\bDG AI\\b", RegexOption.IGNORE_CASE), "डी जी ए आई")
                .replace(" & ", " और ")
                .replace("%", " प्रतिशत")
                .replace(Regex("(?<![,।!?])\\s+(जी|न)(?=[.!?,।\\s]|$)"), ", $1")
        }
    }

    fun onNetworkStatusChanged(
        isOnline: Boolean,
        persona: AartiVoicePersona,
        languageMode: SpeechLanguageMode,
        preferNeuralCloud: Boolean
    ) {
        val previouslyOnline = lastKnownDeviceOnline
        lastKnownDeviceOnline = isOnline
        if (isOnline) {
            if (_lastVoiceError.value?.contains("offline", ignoreCase = true) == true) {
                _lastVoiceError.value = null
            }
            if (_quotaStatusInfo.value?.contains("offline mode", ignoreCase = true) == true) {
                _quotaStatusInfo.value = null
            }
            if (!previouslyOnline && preferNeuralCloud && !_isPlaying.value && !_isSynthesizingNeural.value) {
                _activeEngineLabel.value = "Gemini Neural Cloud Ready (${persona.name})"
            }
            ensureQuotaRecoveryIfDue(persona, languageMode, isOnline = true, preferNeuralCloud = preferNeuralCloud)
        } else {
            quotaRecoveryJob?.cancel()
            quotaRecoveryJob = null
        }
    }

    fun ensureQuotaRecoveryIfDue(
        persona: AartiVoicePersona,
        languageMode: SpeechLanguageMode,
        isOnline: Boolean,
        preferNeuralCloud: Boolean
    ) {
        if (!preferNeuralCloud || !isOnline) return
        if (NeuralVoiceEngine.isQuotaRecoveryDue()) {
            scheduleQuotaRecoveryProbe(persona, languageMode, delayMs = 200L)
        }
    }

    private fun scheduleQuotaRecoveryProbe(
        persona: AartiVoicePersona,
        languageMode: SpeechLanguageMode,
        delayMs: Long
    ) {
        quotaRecoveryJob?.cancel()
        quotaRecoveryJob = ttsScope.launch(Dispatchers.IO) {
            delay(delayMs.coerceAtLeast(1_000L) + 350L)
            var waitCount = 0
            while ((_isPlaying.value || _isSynthesizingNeural.value) && waitCount < 80) {
                delay(350L)
                waitCount++
            }
            if (!lastKnownDeviceOnline) return@launch
            val recovered = neuralVoiceEngine.probeQuotaAvailability(persona, languageMode)
            if (recovered) {
                _quotaStatusInfo.value = null
                _lastVoiceError.value = null
                if (!_isPlaying.value && !_isSynthesizingNeural.value) {
                    _activeEngineLabel.value = "Gemini Neural Cloud Restored (${persona.name})"
                }
            } else if (NeuralVoiceEngine.isInQuotaCooldown()) {
                val remSec = NeuralVoiceEngine.remainingCooldownSeconds()
                val nextMs = (remSec * 1000L).coerceAtLeast(15_000L)
                _quotaStatusInfo.value = "Gemini TTS quota resting • Auto-retrying in ${remSec}s"
                scheduleQuotaRecoveryProbe(persona, languageMode, nextMs)
            }
        }
    }

    private fun formatStrictLabError(
        persona: AartiVoicePersona,
        ex: Throwable?
    ): String {
        val neuralEx = ex as? NeuralVoiceException
        val attempts = neuralEx?.attemptsMade ?: 1
        return when (neuralEx?.failureKind) {
            NeuralVoiceFailureKind.QUOTA_EXCEEDED -> {
                val sec = NeuralVoiceEngine.remainingCooldownSeconds().coerceAtLeast(1)
                "Lab Mode Locked: ${persona.name} की Gemini Natural Voice quota limit पहुँच गई है (${sec}s में auto-retry)। Robotic device TTS को ब्लॉक रखा गया है।"
            }
            NeuralVoiceFailureKind.TIMEOUT ->
                "Lab Mode Locked: Natural Voice (${persona.name}) $attempts प्रयासों के बाद समय पर जवाब नहीं दे सकी (timeout)। Robotic TTS इस्तेमाल नहीं किया गया—कृपया Retry दबाएँ।"
            NeuralVoiceFailureKind.TRANSIENT_SERVER ->
                "Lab Mode Locked: Natural Voice सेवा अस्थायी रूप से व्यस्त है ($attempts प्रयास किए गए)। Robotic TTS को रोका गया है—कृपया Retry दबाएँ।"
            NeuralVoiceFailureKind.EMPTY_AUDIO ->
                "Lab Mode Locked: Natural Voice सेवा से खाली ऑडियो प्राप्त हुआ ($attempts प्रयास)। Robotic TTS को रोका गया है—कृपया Retry दबाएँ।"
            NeuralVoiceFailureKind.AUTH_OR_APP_CHECK ->
                "Lab Mode Locked: Firebase App Check सत्यापन आवश्यक है (HTTP 403)। Robotic TTS fallback ब्लॉक है।"
            NeuralVoiceFailureKind.PLAYBACK_ERROR ->
                "Lab Mode Locked: Natural Voice ऑडियो प्लेबैक में समस्या आई। Robotic TTS fallback ब्लॉक है—Retry दबाएँ।"
            else -> {
                val detail = ex?.message?.takeIf { it.isNotBlank() } ?: "Neural cloud voice unavailable."
                "Lab Mode Locked: $detail Robotic TTS fallback ब्लॉक है—Retry दबाएँ।"
            }
        }
    }

    /**
     * Retries the most recently attempted speech request using its exact preserved persona, emotion,
     * pitch, speed, volume, and strict Lab Mode configuration.
     */
    fun retryLastSpeech(isOnline: Boolean): Boolean {
        val snapshot = lastSpeechRequest ?: return false
        speakWithNeuralPreference(
            text = snapshot.text,
            persona = snapshot.persona,
            emotion = snapshot.emotion,
            languageMode = snapshot.languageMode,
            preferNeuralCloud = snapshot.preferNeuralCloud,
            isOnline = isOnline,
            pitch = snapshot.pitch,
            speechRate = snapshot.speechRate,
            volume = snapshot.volume,
            allowOfflineFallback = snapshot.allowOfflineFallback,
            strictLabMode = snapshot.strictLabMode
        )
        return true
    }

    /**
     * Explicit user-approved one-time playback using the device's highest-ranked natural offline voice
     * (never triggered automatically when Lab Mode strict lock is ON).
     */
    fun speakLastWithDeviceVoiceOnce(): Boolean {
        val snapshot = lastSpeechRequest ?: return false
        stop()
        val requestId = requestSequence.incrementAndGet()
        _lastVoiceError.value = null
        _activeEngineType.value = ActiveVoiceEngineType.DEVICE_NATURAL_OFFLINE
        _activeEngineLabel.value = "Manual Device Voice (${snapshot.persona.name} • One-Time)"
        recordSessionEvent(
            requestId = requestId,
            labMode = snapshot.strictLabMode,
            persona = snapshot.persona,
            emotion = snapshot.emotion,
            engineUsed = ActiveVoiceEngineType.DEVICE_NATURAL_OFFLINE,
            attempts = 0,
            status = "manual_device_once"
        )
        speakInternal(
            sanitized = snapshot.text,
            pitch = snapshot.pitch,
            speechRate = snapshot.speechRate,
            volume = snapshot.volume,
            gender = snapshot.persona.gender,
            hindiOnly = (snapshot.languageMode == SpeechLanguageMode.HINDI),
            languageMode = snapshot.languageMode,
            emotion = snapshot.emotion,
            requestId = requestId,
            cancelNeuralJob = false
        )
        return true
    }

    /**
     * Speaks using Gemini 3.1 Flash Neural TTS (`Firebase.ai`) with monotonic request tokens so
     * interrupted turns cannot hijack or drop an active session.
     *
     * When [strictLabMode] is `true`, silent fallback to Android default Text-to-Speech is
     * strictly disabled: transient errors are safely retried inside [NeuralVoiceEngine], and if
     * synthesis or playback still fails, an actionable error is surfaced without switching voices.
     */
    fun speakWithNeuralPreference(
        text: String,
        persona: AartiVoicePersona,
        emotion: VoiceEmotion,
        languageMode: SpeechLanguageMode,
        preferNeuralCloud: Boolean,
        isOnline: Boolean,
        pitch: Float,
        speechRate: Float,
        volume: Float,
        allowOfflineFallback: Boolean = true,
        strictLabMode: Boolean = !allowOfflineFallback
    ) {
        val sanitized = cleanSpeechText(text)
        if (sanitized.isBlank()) return

        val effectiveAllowFallback = allowOfflineFallback && !strictLabMode
        val effectivePreferCloud = preferNeuralCloud || strictLabMode
        lastKnownDeviceOnline = isOnline
        lastSpeechRequest = SpeechRequestSnapshot(
            text = sanitized,
            persona = persona,
            emotion = emotion,
            languageMode = languageMode,
            preferNeuralCloud = effectivePreferCloud,
            pitch = pitch,
            speechRate = speechRate,
            volume = volume,
            allowOfflineFallback = allowOfflineFallback,
            strictLabMode = strictLabMode
        )

        stop()
        val requestId = requestSequence.incrementAndGet()
        _lastVoiceError.value = null
        _lockedVoiceSnapshotLabel.value = "${persona.name} (${persona.geminiVoiceName}) • ${emotion.label}"

        if (!effectivePreferCloud) {
            _quotaStatusInfo.value = null
            _activeEngineType.value = ActiveVoiceEngineType.DEVICE_NATURAL_OFFLINE
            _activeEngineLabel.value = "On-Device Natural Voice (${persona.name} • ${emotion.label})"
            recordSessionEvent(
                requestId = requestId,
                labMode = false,
                persona = persona,
                emotion = emotion,
                engineUsed = ActiveVoiceEngineType.DEVICE_NATURAL_OFFLINE,
                attempts = 0,
                status = "device_selected"
            )
            speakInternal(
                sanitized = sanitized,
                pitch = pitch,
                speechRate = speechRate,
                volume = volume,
                gender = persona.gender,
                hindiOnly = (languageMode == SpeechLanguageMode.HINDI),
                languageMode = languageMode,
                emotion = emotion,
                requestId = requestId,
                cancelNeuralJob = false
            )
            return
        }

        if (!isOnline) {
            if (effectiveAllowFallback) {
                _lastVoiceError.value = null
                _quotaStatusInfo.value = "Offline mode: Using natural human-like device voice (will resume Gemini online)"
                _activeEngineType.value = ActiveVoiceEngineType.DEVICE_NATURAL_OFFLINE
                _activeEngineLabel.value = "Natural Human Offline Voice (${persona.name} • ${emotion.label})"
                recordSessionEvent(
                    requestId = requestId,
                    labMode = false,
                    persona = persona,
                    emotion = emotion,
                    engineUsed = ActiveVoiceEngineType.DEVICE_NATURAL_OFFLINE,
                    attempts = 0,
                    status = "offline_fallback"
                )
                speakInternal(
                    sanitized = sanitized,
                    pitch = pitch,
                    speechRate = speechRate,
                    volume = volume,
                    gender = persona.gender,
                    hindiOnly = (languageMode == SpeechLanguageMode.HINDI),
                    languageMode = languageMode,
                    emotion = emotion,
                    requestId = requestId,
                    cancelNeuralJob = false
                )
            } else {
                _activeEngineType.value = ActiveVoiceEngineType.STRICT_LOCK_ERROR
                _activeEngineLabel.value = "Lab Mode Locked • Offline (${persona.name})"
                _lastVoiceError.value =
                    "Lab Mode Locked: Internet offline है, इसलिए Natural Voice (${persona.name}) उपलब्ध नहीं है। Robotic TTS fallback ब्लॉक है—ऑनलाइन होकर Retry दबाएँ।"
                _isPlaying.value = false
                _speechAmplitude.value = 0f
                recordSessionEvent(
                    requestId = requestId,
                    labMode = true,
                    persona = persona,
                    emotion = emotion,
                    engineUsed = ActiveVoiceEngineType.STRICT_LOCK_ERROR,
                    attempts = 0,
                    status = "offline_blocked"
                )
                onSpeechFinishedListener?.invoke()
            }
            return
        }

        val cachedHit = neuralVoiceEngine.getCachedAudioIfAvailable(sanitized, persona, emotion, languageMode)
        if (NeuralVoiceEngine.isInQuotaCooldown() && cachedHit == null) {
            val remSec = NeuralVoiceEngine.remainingCooldownSeconds().coerceAtLeast(1)
            scheduleQuotaRecoveryProbe(persona, languageMode, remSec * 1000L)
            if (effectiveAllowFallback) {
                _lastVoiceError.value = null
                _quotaStatusInfo.value =
                    "Gemini TTS quota reached — switched seamlessly to Natural Female Offline Voice (auto-retry in ${remSec}s)"
                _activeEngineType.value = ActiveVoiceEngineType.DEVICE_NATURAL_OFFLINE
                _activeEngineLabel.value =
                    "Natural Human Offline Voice (${persona.name} • Auto-retry in ${remSec}s)"
                recordSessionEvent(
                    requestId = requestId,
                    labMode = false,
                    persona = persona,
                    emotion = emotion,
                    engineUsed = ActiveVoiceEngineType.DEVICE_NATURAL_OFFLINE,
                    attempts = 0,
                    status = "quota_cooldown_fallback"
                )
                speakInternal(
                    sanitized = sanitized,
                    pitch = pitch,
                    speechRate = speechRate,
                    volume = volume,
                    gender = persona.gender,
                    hindiOnly = (languageMode == SpeechLanguageMode.HINDI),
                    languageMode = languageMode,
                    emotion = emotion,
                    requestId = requestId,
                    cancelNeuralJob = false
                )
            } else {
                _activeEngineType.value = ActiveVoiceEngineType.STRICT_LOCK_ERROR
                _quotaStatusInfo.value = "Gemini TTS quota resting • Auto-retry in ${remSec}s"
                _activeEngineLabel.value = "Lab Mode Locked • Quota Resting (${remSec}s)"
                _lastVoiceError.value =
                    "Lab Mode Locked: ${persona.name} की Gemini Natural Voice quota limit पहुँच गई है (${remSec}s में auto-retry)। Robotic device TTS को ब्लॉक रखा गया है।"
                _isPlaying.value = false
                _speechAmplitude.value = 0f
                recordSessionEvent(
                    requestId = requestId,
                    labMode = true,
                    persona = persona,
                    emotion = emotion,
                    engineUsed = ActiveVoiceEngineType.STRICT_LOCK_ERROR,
                    attempts = 0,
                    status = "quota_cooldown_blocked"
                )
                onSpeechFinishedListener?.invoke()
            }
            return
        }

        if (cachedHit == null) {
            _isSynthesizingNeural.value = true
            val lockPrefix = if (strictLabMode) "[Lab Lock] " else ""
            _activeEngineLabel.value = "${lockPrefix}Synthesizing ${persona.name} (${emotion.label}) via Gemini Neural TTS..."
        }

        neuralJob = ttsScope.launch {
            val synthRes = try {
                if (cachedHit != null) {
                    Result.success(cachedHit)
                } else {
                    neuralVoiceEngine.synthesizeSpeech(
                        text = sanitized,
                        persona = persona,
                        emotion = emotion,
                        languageMode = languageMode
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(
                    NeuralVoiceException(
                        message = e.message ?: "Neural TTS failed",
                        failureKind = NeuralVoiceFailureKind.UNKNOWN,
                        cause = e
                    )
                )
            } finally {
                if (isCurrentRequest(requestId)) {
                    _isSynthesizingNeural.value = false
                }
            }

            if (!isCurrentRequest(requestId)) return@launch

            if (synthRes.isSuccess) {
                val audio = synthRes.getOrThrow()
                if (!audio.voiceNameUsed.equals(persona.geminiVoiceName, ignoreCase = true)) {
                    Log.w(TAG, "Discarding mismatched voice audio: expected=${persona.geminiVoiceName}, got=${audio.voiceNameUsed}")
                    _activeEngineType.value = ActiveVoiceEngineType.STRICT_LOCK_ERROR
                    _lastVoiceError.value =
                        "Voice mismatch blocked (expected ${persona.geminiVoiceName}, got ${audio.voiceNameUsed}). Please tap Retry."
                    recordSessionEvent(
                        requestId = requestId,
                        labMode = strictLabMode,
                        persona = persona,
                        emotion = emotion,
                        engineUsed = ActiveVoiceEngineType.STRICT_LOCK_ERROR,
                        attempts = audio.attemptsUsed,
                        status = "voice_mismatch_blocked"
                    )
                    onSpeechFinishedListener?.invoke()
                    return@launch
                }

                lastNeuralAudio = audio
                _lastVoiceError.value = null
                _quotaStatusInfo.value = null
                _activeEngineType.value = ActiveVoiceEngineType.GEMINI_NEURAL_CLOUD
                val modeBadge = if (strictLabMode) "Lab Locked • " else ""
                _activeEngineLabel.value =
                    "${modeBadge}Gemini Neural Cloud (${persona.name} • ${emotion.label} • ${audio.voiceNameUsed})"
                requestAudioFocus()
                var playbackFailed = false
                try {
                    neuralVoiceEngine.playSynthesizedAudio(
                        audio = audio,
                        volume = volume,
                        onAmplitude = { amp ->
                            if (isCurrentRequest(requestId)) {
                                _speechAmplitude.value = amp
                            }
                        },
                        onStarted = {
                            if (isCurrentRequest(requestId)) {
                                _isPlaying.value = true
                            }
                        },
                        onFinished = {
                            if (!playbackFailed && isCurrentRequest(requestId)) {
                                _speechAmplitude.value = 0f
                                _isPlaying.value = false
                                abandonAudioFocus()
                                onSpeechFinishedListener?.invoke()
                            }
                        }
                    )
                    if (isCurrentRequest(requestId) && !playbackFailed) {
                        recordSessionEvent(
                            requestId = requestId,
                            labMode = strictLabMode,
                            persona = persona,
                            emotion = emotion,
                            engineUsed = ActiveVoiceEngineType.GEMINI_NEURAL_CLOUD,
                            attempts = if (cachedHit != null) 0 else audio.attemptsUsed,
                            status = if (cachedHit != null) "cache_hit" else "ok"
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    playbackFailed = true
                    if (!isCurrentRequest(requestId)) return@launch
                    Log.w(TAG, "Neural audio playback failed (strictLabMode=$strictLabMode)", e)
                    if (effectiveAllowFallback) {
                        _activeEngineType.value = ActiveVoiceEngineType.DEVICE_NATURAL_OFFLINE
                        _activeEngineLabel.value = "Natural Human Offline Voice (${persona.name} • Seamless Fallback)"
                        recordSessionEvent(
                            requestId = requestId,
                            labMode = false,
                            persona = persona,
                            emotion = emotion,
                            engineUsed = ActiveVoiceEngineType.DEVICE_NATURAL_OFFLINE,
                            attempts = audio.attemptsUsed,
                            status = "playback_fallback"
                        )
                        speakInternal(
                            sanitized = sanitized,
                            pitch = pitch,
                            speechRate = speechRate,
                            volume = volume,
                            gender = persona.gender,
                            hindiOnly = (languageMode == SpeechLanguageMode.HINDI),
                            languageMode = languageMode,
                            emotion = emotion,
                            requestId = requestId,
                            cancelNeuralJob = false
                        )
                    } else {
                        _speechAmplitude.value = 0f
                        _isPlaying.value = false
                        abandonAudioFocus()
                        _activeEngineType.value = ActiveVoiceEngineType.STRICT_LOCK_ERROR
                        _activeEngineLabel.value = "Lab Mode Locked • Playback Error"
                        _lastVoiceError.value = formatStrictLabError(
                            persona,
                            NeuralVoiceException(
                                message = e.message ?: "Neural playback failed.",
                                failureKind = NeuralVoiceFailureKind.PLAYBACK_ERROR,
                                attemptsMade = audio.attemptsUsed,
                                cause = e
                            )
                        )
                        recordSessionEvent(
                            requestId = requestId,
                            labMode = true,
                            persona = persona,
                            emotion = emotion,
                            engineUsed = ActiveVoiceEngineType.STRICT_LOCK_ERROR,
                            attempts = audio.attemptsUsed,
                            status = "playback_error_blocked"
                        )
                        onSpeechFinishedListener?.invoke()
                    }
                }
            } else {
                val ex = synthRes.exceptionOrNull()
                val attempts = (ex as? NeuralVoiceException)?.attemptsMade ?: 1
                val kind = (ex as? NeuralVoiceException)?.failureKind ?: NeuralVoiceFailureKind.UNKNOWN
                if (ex is NeuralQuotaExceededException) {
                    scheduleQuotaRecoveryProbe(persona, languageMode, ex.cooldownMs)
                }
                if (effectiveAllowFallback) {
                    _lastVoiceError.value = null
                    _activeEngineType.value = ActiveVoiceEngineType.DEVICE_NATURAL_OFFLINE
                    if (ex is NeuralQuotaExceededException) {
                        val sec = ((ex.cooldownMs + 999L) / 1000L).toInt().coerceAtLeast(1)
                        _quotaStatusInfo.value =
                            "Gemini TTS quota reached — switched seamlessly to Natural Female Offline Voice (auto-retry in ${sec}s)"
                        _activeEngineLabel.value =
                            "Natural Human Offline Voice (${persona.name} • Auto-retry in ${sec}s)"
                    } else {
                        _quotaStatusInfo.value =
                            "Switched smoothly to Natural Offline Voice (Gemini temporarily unavailable)"
                        _activeEngineLabel.value = "Natural Human Offline Voice (${persona.name})"
                    }
                    recordSessionEvent(
                        requestId = requestId,
                        labMode = false,
                        persona = persona,
                        emotion = emotion,
                        engineUsed = ActiveVoiceEngineType.DEVICE_NATURAL_OFFLINE,
                        attempts = attempts,
                        status = "fallback_${kind.name.lowercase()}"
                    )
                    speakInternal(
                        sanitized = sanitized,
                        pitch = pitch,
                        speechRate = speechRate,
                        volume = volume,
                        gender = persona.gender,
                        hindiOnly = (languageMode == SpeechLanguageMode.HINDI),
                        languageMode = languageMode,
                        emotion = emotion,
                        requestId = requestId,
                        cancelNeuralJob = false
                    )
                } else {
                    _activeEngineType.value = ActiveVoiceEngineType.STRICT_LOCK_ERROR
                    _lastVoiceError.value = formatStrictLabError(persona, ex)
                    _activeEngineLabel.value = "Lab Mode Locked • ${kind.name.replace('_', ' ')}"
                    _isPlaying.value = false
                    _speechAmplitude.value = 0f
                    recordSessionEvent(
                        requestId = requestId,
                        labMode = true,
                        persona = persona,
                        emotion = emotion,
                        engineUsed = ActiveVoiceEngineType.STRICT_LOCK_ERROR,
                        attempts = attempts,
                        status = "blocked_${kind.name.lowercase()}"
                    )
                    onSpeechFinishedListener?.invoke()
                }
            }
        }
    }

    fun speak(
        text: String,
        pitch: Float = 1.03f,
        speechRate: Float = 0.94f,
        volume: Float = 1.0f,
        gender: String = "Female",
        hindiOnly: Boolean = true,
        languageMode: SpeechLanguageMode = if (hindiOnly) SpeechLanguageMode.HINDI else SpeechLanguageMode.AUTO_MULTI,
        emotion: VoiceEmotion = VoiceEmotion.CARING
    ) {
        val sanitized = cleanSpeechText(text)
        if (sanitized.isBlank()) return
        stop()
        val requestId = requestSequence.incrementAndGet()
        _activeEngineType.value = ActiveVoiceEngineType.DEVICE_NATURAL_OFFLINE
        speakInternal(
            sanitized = sanitized,
            pitch = pitch,
            speechRate = speechRate,
            volume = volume,
            gender = gender,
            hindiOnly = hindiOnly,
            languageMode = languageMode,
            emotion = emotion,
            requestId = requestId,
            cancelNeuralJob = false
        )
    }

    private fun speakInternal(
        sanitized: String,
        pitch: Float,
        speechRate: Float,
        volume: Float,
        gender: String,
        hindiOnly: Boolean,
        languageMode: SpeechLanguageMode,
        emotion: VoiceEmotion,
        requestId: Long = requestSequence.get(),
        cancelNeuralJob: Boolean = false,
        notifyObserver: Boolean = true
    ) {
        if (!isCurrentRequest(requestId)) return
        if (notifyObserver) {
            deviceTtsSpeakObserverForTest?.invoke(sanitized, gender, lockedDeviceVoiceName)
        }
        val preferFemale = !gender.equals("Male", ignoreCase = true)
        val effectivePitch = (pitch * emotion.pitchMultiplier)
        val effectiveRate = (speechRate * emotion.speedMultiplier)
        val clampedVolume = volume.coerceIn(0.15f, 1f)

        if (ttsInitFailed) {
            runFallbackSpeakingSimulation(sanitized, requestId = requestId)
            return
        }

        if (!isInitialized || tts == null) {
            Log.d(TAG, "TTS not ready yet; queuing speech: $sanitized")
            pendingSpeakText = sanitized
            pendingRequestId = requestId
            pendingPitch = pitch
            pendingSpeechRate = speechRate
            pendingVolume = clampedVolume
            pendingGender = gender
            pendingHindiOnly = hindiOnly
            pendingLanguageMode = languageMode
            pendingEmotion = emotion
            fallbackJob?.cancel()
            fallbackJob = ttsScope.launch {
                delay(2400L)
                if (!isInitialized && isCurrentRequest(requestId) && pendingSpeakText == sanitized) {
                    pendingSpeakText = null
                    runFallbackSpeakingSimulation(sanitized, requestId = requestId)
                }
            }
            return
        }

        if (cancelNeuralJob) {
            neuralJob?.cancel()
            neuralJob = null
            _isSynthesizingNeural.value = false
        }
        stopActiveOutputOnly()
        requestAudioFocus()
        applySpeechAudioAttributes()
        currentItemRetriedLocally = false

        val initialLocale = detectChunkLocale(sanitized, languageMode)
        val activeLocale = configureLocaleForTarget(initialLocale)
        val chosen = preferNaturalVoice(activeLocale, preferFemale = preferFemale, preferLocalOnly = true)
        lastAppliedLocaleKey = "${initialLocale.language}|${initialLocale.country}"
        lastAppliedPreferFemale = preferFemale
        lockedDeviceVoiceName = chosen?.name
        val matchedExplicitFemale = preferFemale && chosen != null && isExplicitFemaleVoice(chosen)

        // Calibrate Android device TTS pitch/speed to avoid metallic pitch-shift & slow vocoder buzz
        val naturalPitch = if (preferFemale) {
            if (matchedExplicitFemale) {
                (1.01f + ((pitch - 1.0f) * 0.25f) + ((emotion.pitchMultiplier - 1.0f) * 0.45f))
                    .coerceIn(0.98f, 1.05f)
            } else {
                (1.06f + ((emotion.pitchMultiplier - 1.0f) * 0.4f)).coerceIn(1.02f, 1.10f)
            }
        } else {
            effectivePitch.coerceIn(0.84f, 1.01f)
        }
        val naturalRate = if (preferFemale) {
            (0.97f + ((speechRate - 0.91f) * 0.45f) + ((emotion.speedMultiplier - 0.92f) * 0.45f))
                .coerceIn(0.94f, 1.06f)
        } else {
            effectiveRate.coerceIn(0.90f, 1.06f)
        }

        val phrases = splitIntoNaturalPhrases(sanitized).ifEmpty { listOf(sanitized) }
        val baseId = "${requestId}_${System.currentTimeMillis()}"
        val chunkMap = LinkedHashMap<String, String>(phrases.size)
        val builtQueue = ArrayList<QueuedSpeechPhrase>(phrases.size)

        phrases.forEachIndexed { index, rawPhrase ->
            val chunkLocale = detectChunkLocale(rawPhrase, languageMode)
            val shapedPhrase = shapeForNaturalPronunciation(rawPhrase, chunkLocale)
            val phraseOffset = when {
                index == 0 -> 0.008f
                index % 2 == 1 -> 0.014f
                else -> -0.005f
            }
            val phrasePitch = (naturalPitch + phraseOffset).coerceIn(0.84f, 1.11f)
            val utteranceId = "dg_ai_speech_${baseId}_$index"
            chunkMap[utteranceId] = shapedPhrase
            builtQueue.add(
                QueuedSpeechPhrase(
                    requestId = requestId,
                    utteranceId = utteranceId,
                    text = shapedPhrase,
                    locale = chunkLocale,
                    preferFemale = preferFemale,
                    pitch = phrasePitch,
                    speechRate = naturalRate,
                    volume = clampedVolume,
                    pauseAfterMs = if (index < phrases.lastIndex) emotion.pauseMs else 0L
                )
            )
        }

        val firstPhrase = builtQueue.removeAt(0)
        synchronized(pendingPhraseQueue) {
            pendingPhraseQueue.clear()
            pendingPhraseQueue.addAll(builtQueue)
        }
        activeChunkTextMap = chunkMap
        currentUtteranceText = firstPhrase.text
        targetPhonemeOpenness = 0.52f
        lastRangePulseMs = 0L

        val spokeFirst = speakSinglePhrase(firstPhrase, forceLocalOnly = true)
        if (spokeFirst) {
            _isPlaying.value = true
            startLipSyncEnvelope(requestId)
            val watchdogMs = ((sanitized.length * 130L) + (phrases.size * emotion.pauseMs) + 6500L)
                .coerceIn(5500L, 60000L)
            fallbackJob?.cancel()
            fallbackJob = ttsScope.launch {
                delay(watchdogMs)
                if (isCurrentRequest(requestId) && _isPlaying.value &&
                    activeUtteranceId?.startsWith("dg_ai_speech_${baseId}") == true
                ) {
                    finishActiveSpeech()
                    onSpeechFinishedListener?.invoke()
                }
            }
        } else {
            runFallbackSpeakingSimulation(sanitized, requestId = requestId)
        }
    }

    private fun speakSinglePhrase(item: QueuedSpeechPhrase, forceLocalOnly: Boolean = false): Boolean {
        if (!isCurrentRequest(item.requestId)) return false
        val engine = tts ?: return false
        return try {
            val localeKey = "${item.locale.language}|${item.locale.country}"
            val activeVoiceName = try {
                engine.voice?.name
            } catch (_: Exception) {
                null
            }
            val voiceDrifted = activeVoiceName == null ||
                (lockedDeviceVoiceName != null && activeVoiceName != lockedDeviceVoiceName)
            if (lastAppliedLocaleKey != localeKey || lastAppliedPreferFemale != item.preferFemale || voiceDrifted) {
                val activeLocale = configureLocaleForTarget(item.locale)
                val reselected = preferNaturalVoice(activeLocale, preferFemale = item.preferFemale, preferLocalOnly = forceLocalOnly)
                lastAppliedLocaleKey = localeKey
                lastAppliedPreferFemale = item.preferFemale
                lockedDeviceVoiceName = reselected?.name
            }
            engine.setPitch(item.pitch)
            engine.setSpeechRate(item.speechRate)
            currentUtteranceItem = item
            activeUtteranceId = item.utteranceId
            currentUtteranceText = item.text
            val params = Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, item.volume)
            }
            engine.speak(item.text, TextToSpeech.QUEUE_FLUSH, params, item.utteranceId) == TextToSpeech.SUCCESS
        } catch (e: Exception) {
            Log.w(TAG, "speakSinglePhrase error: ${e.message}")
            false
        }
    }

    fun synthesizeToFile(
        text: String,
        destFile: File,
        pitch: Float = 1.0f,
        speechRate: Float = 1.0f,
        gender: String = "Female",
        onComplete: (Boolean) -> Unit
    ) {
        val cachedNeural = lastNeuralAudio
        if (cachedNeural != null && cachedNeural.wavBytes.isNotEmpty() && text.trim().isNotBlank()) {
            try {
                destFile.writeBytes(cachedNeural.wavBytes)
                onComplete(true)
                return
            } catch (e: Exception) {
                Log.w(TAG, "Failed writing cached neural WAV: ${e.message}")
            }
        }

        if (!isInitialized || tts == null || text.isBlank()) {
            onComplete(false)
            return
        }

        val cleaned = cleanSpeechText(text)
        val locale = detectChunkLocale(cleaned, SpeechLanguageMode.AUTO_MULTI)
        val activeLocale = configureLocaleForTarget(locale)
        preferNaturalVoice(activeLocale, preferFemale = !gender.equals("Male", ignoreCase = true))
        tts?.setPitch(pitch.coerceIn(0.80f, 1.18f))
        tts?.setSpeechRate(speechRate.coerceIn(0.80f, 1.15f))

        val utteranceId = "dg_synth_${System.currentTimeMillis()}"
        fileSynthListener = { id, success ->
            if (id == utteranceId) {
                fileSynthListener = null
                onComplete(success)
            }
        }

        val params = Bundle()
        val result = tts?.synthesizeToFile(cleaned, params, destFile, utteranceId)
        if (result != TextToSpeech.SUCCESS) {
            fileSynthListener = null
            onComplete(false)
        }
    }

    private fun configureLocaleForTarget(preferredLocale: Locale): Locale {
        val engine = tts ?: return preferredLocale
        val candidates = if (preferredLocale.language.equals("hi", ignoreCase = true)) {
            listOf(hindiLocale, Locale.forLanguageTag("hi"), indianEnglishLocale, Locale.US)
        } else {
            listOf(indianEnglishLocale, Locale.UK, Locale.US, hindiLocale)
        }
        for (loc in candidates) {
            val avail = engine.isLanguageAvailable(loc)
            if (avail >= TextToSpeech.LANG_AVAILABLE) {
                engine.setLanguage(loc)
                return loc
            }
        }
        engine.setLanguage(Locale.US)
        return Locale.US
    }

    private fun preferNaturalVoice(
        targetLocale: Locale,
        preferFemale: Boolean = true,
        preferLocalOnly: Boolean = false
    ): Voice? {
        return try {
            val availableVoices = tts?.voices ?: return null
            val targetLang = targetLocale.language
            val languageMatches = availableVoices.filter { v ->
                v.locale?.language.equals(targetLang, ignoreCase = true)
            }.ifEmpty {
                availableVoices.filter { v ->
                    v.locale?.language.equals("hi", ignoreCase = true) ||
                        v.locale?.language.equals("en", ignoreCase = true)
                }
            }
            if (languageMatches.isEmpty()) return null

            val nonFailedCandidates = languageMatches.filterNot { it.name in failedVoiceNames }
                .ifEmpty {
                    failedVoiceNames.clear()
                    languageMatches
                }

            val scored = nonFailedCandidates.maxByOrNull { v ->
                scoreDeviceVoice(
                    voice = v,
                    targetLocale = targetLocale,
                    preferFemale = preferFemale,
                    isDeviceOnline = lastKnownDeviceOnline,
                    preferLocalOnly = preferLocalOnly
                )
            }
            if (scored != null) {
                tts?.voice = scored
            }
            scored
        } catch (_: Exception) {
            null
        }
    }

    fun clearVoiceError() {
        _lastVoiceError.value = null
    }

    private fun stopActiveOutputOnly() {
        neuralVoiceEngine.stopPlayback()
        try {
            tts?.stop()
        } catch (_: Exception) {}
        finishActiveSpeech()
    }

    fun stop() {
        requestSequence.incrementAndGet()
        pendingSpeakText = null
        neuralJob?.cancel()
        neuralJob = null
        _isSynthesizingNeural.value = false
        stopActiveOutputOnly()
    }

    fun shutdown() {
        quotaRecoveryJob?.cancel()
        quotaRecoveryJob = null
        stop()
        lastAppliedLocaleKey = null
        lastAppliedPreferFemale = null
        lockedDeviceVoiceName = null
        try {
            tts?.shutdown()
        } catch (_: Exception) {}
        ttsScope.cancel()
        tts = null
        isInitialized = false
    }
}
