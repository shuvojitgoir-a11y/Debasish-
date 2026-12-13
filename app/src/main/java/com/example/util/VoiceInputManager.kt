package com.example.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class VoiceErrorCategory {
    NONE,
    NO_SPEECH,          // ERROR_NO_MATCH, ERROR_SPEECH_TIMEOUT -> Soft prompt: "फिर से बोलिए"
    NETWORK,            // ERROR_NETWORK, ERROR_NETWORK_TIMEOUT, ERROR_SERVER
    AUDIO_HARDWARE,     // ERROR_AUDIO
    PERMISSION,         // RECORD_AUDIO not granted
    SERVICE_UNAVAILABLE,// SpeechRecognizer.isRecognitionAvailable() == false
    RECOGNIZER_BUSY,    // ERROR_RECOGNIZER_BUSY, ERROR_CLIENT
    GENERIC
}

class VoiceInputManager(
    private val context: Context,
    private val onResult: (String) -> Unit
) {
    companion object {
        private const val TAG = "DG_VoiceInputManager"
        const val COMPLETE_SILENCE_LENGTH_MS = 850L
        const val POSSIBLY_COMPLETE_SILENCE_LENGTH_MS = 550L
        const val MINIMUM_SPEECH_LENGTH_MS = 250L
        internal const val SESSION_WATCHDOG_MS = 16_000L
        internal const val ACTIVE_SPEECH_WATCHDOG_MS = 12_000L
        internal const val END_OF_SPEECH_GRACE_MS = 6_000L
        internal const val STOP_GRACE_MS = 1_500L
        internal const val DUPLICATE_RESULT_WINDOW_MS = 1_200L
        private val WAKE_WORDS = listOf(
            "hey aarti", "he aarti", "hi aarti", "hello aarti", "hey arti", "hay aarti",
            "suno aarti", "ok aarti", "okay aarti", "aarti", "आरती", "arti",
            "हे आरती", "सुनो आरती", "ओके आरती",
            "dg ai", "hey dg", "suno dg", "ok dg", "hello dg", "dg", "डीजी एआई", "डीजी"
        )
    }

    private var speechRecognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    private val sessionToken = AtomicLong(0L)
    private var pendingWatchdog: Runnable? = null
    private var lastDeliveredNormalized: String = ""
    private var lastDeliveredElapsedMs: Long = 0L

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeechDetected = MutableStateFlow(false)
    val isSpeechDetected: StateFlow<Boolean> = _isSpeechDetected.asStateFlow()

    private val _wakeWordDetected = MutableStateFlow(false)
    val wakeWordDetected: StateFlow<Boolean> = _wakeWordDetected.asStateFlow()

    private val _rmsDb = MutableStateFlow(0f)
    val rmsDb: StateFlow<Float> = _rmsDb.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _speechStatusText = MutableStateFlow("तैयार • माइक दबाएं या 'हे आरती' बोलें")
    val speechStatusText: StateFlow<String> = _speechStatusText.asStateFlow()

    private val _errorCategory = MutableStateFlow(VoiceErrorCategory.NONE)
    val errorCategory: StateFlow<VoiceErrorCategory> = _errorCategory.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _isSoftPrompt = MutableStateFlow(false)
    val isSoftPrompt: StateFlow<Boolean> = _isSoftPrompt.asStateFlow()

    val isRecognitionAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Request audio ducking so any background music or media is lowered
     * while the user is speaking to the assistant.
     */
    private fun requestMusicDucking(): Boolean {
        try {
            if (audioManager == null) return true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val playbackAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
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
            Log.w(TAG, "Audio focus ducking failed: ${e.message}")
            return true
        }
    }

    private fun abandonMusicDucking() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                audioManager?.abandonAudioFocus(null)
            }
        } catch (_: Exception) {}
    }

    private fun cancelWatchdog() {
        pendingWatchdog?.let { mainHandler.removeCallbacks(it) }
        pendingWatchdog = null
    }

    private fun armWatchdog(token: Long, timeoutMs: Long) {
        cancelWatchdog()
        val task = Runnable {
            if (token != sessionToken.get()) return@Runnable
            Log.w(TAG, "SpeechRecognizer session #$token timed out without terminal callback; resetting.")
            safeDestroyRecognizer()
            _isListening.value = false
            _isSpeechDetected.value = false
            _rmsDb.value = 0f
            _errorCategory.value = VoiceErrorCategory.NO_SPEECH
            _isSoftPrompt.value = true
            _errorMessage.value = null
            _speechStatusText.value = "माइक्रोफ़ोन सत्र रीसेट हुआ • फिर से बोलिए"
        }
        pendingWatchdog = task
        mainHandler.postDelayed(task, timeoutMs)
    }

    /**
     * Safely destroy previous recognizer instance to prevent leak, duplicate callbacks, or corrupted state.
     */
    private fun safeDestroyRecognizer() {
        sessionToken.incrementAndGet()
        cancelWatchdog()
        try {
            speechRecognizer?.setRecognitionListener(null)
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (e: Exception) {
            Log.w(TAG, "Exception during recognizer cleanup: ${e.message}")
        } finally {
            speechRecognizer = null
            abandonMusicDucking()
        }
    }

    private fun cleanWakeWord(input: String): Pair<Boolean, String> {
        val trimmed = input.trim()
        val normalized = trimmed.lowercase()
            .replace(Regex("[,.:;!?\\-।]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        for (w in WAKE_WORDS) {
            if (normalized == w) {
                return Pair(true, "AARTI_WAKE")
            }
            val lower = trimmed.lowercase()
            if (lower.startsWith("$w ") || lower.startsWith("$w,")) {
                val cleaned = trimmed.substring(w.length).trimStart(' ', ':', ',', '!', '?', '.', '-', '।').trim()
                return Pair(true, cleaned.ifBlank { "AARTI_WAKE" })
            }
            val parts = w.split(' ')
            if (parts.size > 1 && normalized.startsWith("$w ")) {
                val regex = Regex("^" + parts.joinToString("[\\s,.:;!?\\-।]+") { Regex.escape(it) }, RegexOption.IGNORE_CASE)
                val match = regex.find(trimmed)
                if (match != null) {
                    val cleaned = trimmed.substring(match.range.last + 1).trimStart(' ', ':', ',', '!', '?', '.', '-', '।').trim()
                    return Pair(true, cleaned.ifBlank { "AARTI_WAKE" })
                }
            }
        }
        return Pair(false, trimmed)
    }

    private fun shouldDeliverTranscript(cleaned: String): Boolean {
        val normalized = cleaned.trim().lowercase()
        if (normalized.isBlank()) return false
        val now = SystemClock.elapsedRealtime()
        if (normalized == lastDeliveredNormalized && (now - lastDeliveredElapsedMs) in 0L until DUPLICATE_RESULT_WINDOW_MS) {
            Log.d(TAG, "Suppressed duplicate immediate speech transcript: '$normalized'")
            return false
        }
        lastDeliveredNormalized = normalized
        lastDeliveredElapsedMs = now
        return true
    }

    internal fun beginSyntheticSessionForTest(timeoutMs: Long = SESSION_WATCHDOG_MS): Long {
        val token = sessionToken.incrementAndGet()
        _isListening.value = true
        _isSpeechDetected.value = false
        _errorCategory.value = VoiceErrorCategory.NONE
        _errorMessage.value = null
        armWatchdog(token, timeoutMs)
        return token
    }

    internal fun createListenerForTest(token: Long): RecognitionListener = createListener(token)

    internal fun currentSessionTokenForTest(): Long = sessionToken.get()

    private fun createListener(token: Long): RecognitionListener {
        val sessionHandled = AtomicBoolean(false)
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (token != sessionToken.get() || sessionHandled.get()) return
                _isListening.value = true
                _isSpeechDetected.value = false
                _wakeWordDetected.value = false
                _speechStatusText.value = "सुन रही हूँ... बोलिए"
                _errorMessage.value = null
                _errorCategory.value = VoiceErrorCategory.NONE
                _isSoftPrompt.value = false
                _partialText.value = ""
                armWatchdog(token, SESSION_WATCHDOG_MS)
            }

            override fun onBeginningOfSpeech() {
                if (token != sessionToken.get() || sessionHandled.get()) return
                _isListening.value = true
                _isSpeechDetected.value = true
                _speechStatusText.value = "आवाज़ रिकॉर्ड हो रही है... बोलिए"
                armWatchdog(token, ACTIVE_SPEECH_WATCHDOG_MS)
            }

            override fun onRmsChanged(rmsdB: Float) {
                if (token != sessionToken.get() || sessionHandled.get()) return
                _rmsDb.value = (rmsdB.coerceIn(0f, 10f) / 10f)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                if (token != sessionToken.get() || sessionHandled.get()) return
                _isListening.value = false
                _rmsDb.value = 0f
                _speechStatusText.value = "आदेश प्रोसेस हो रहा है..."
                armWatchdog(token, END_OF_SPEECH_GRACE_MS)
            }

            override fun onError(errorCode: Int) {
                if (token != sessionToken.get() || !sessionHandled.compareAndSet(false, true)) return
                cancelWatchdog()
                _isListening.value = false
                _isSpeechDetected.value = false
                _rmsDb.value = 0f

                when (errorCode) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        _errorCategory.value = VoiceErrorCategory.NO_SPEECH
                        _isSoftPrompt.value = true
                        _errorMessage.value = "कोई आवाज़ सुनाई नहीं दी। कृपया फिर से बोलिए।"
                        _speechStatusText.value = "सुनाई नहीं दिया • माइक दबाकर फिर बोलिए"
                    }
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER,
                    SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> {
                        _errorCategory.value = VoiceErrorCategory.NETWORK
                        _isSoftPrompt.value = false
                        _errorMessage.value = "इंटरनेट नेटवर्क धीमा या अनुपलब्ध है।"
                        _speechStatusText.value = "नेटवर्क समस्या • दोबारा प्रयास करें"
                    }
                    SpeechRecognizer.ERROR_AUDIO -> {
                        _errorCategory.value = VoiceErrorCategory.AUDIO_HARDWARE
                        _isSoftPrompt.value = false
                        _errorMessage.value = "माइक्रोफ़ोन ऑडियो कैप्चर करने में समस्या आई।"
                        _speechStatusText.value = "माइक्रोफ़ोन त्रुटि"
                    }
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        _errorCategory.value = VoiceErrorCategory.PERMISSION
                        _isSoftPrompt.value = false
                        _errorMessage.value = "माइक्रोफ़ोन परमिशन (RECORD_AUDIO) की अनुमति आवश्यक है।"
                        _speechStatusText.value = "माइक्रोफ़ोन अनुमति दें"
                    }
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT -> {
                        _errorCategory.value = VoiceErrorCategory.RECOGNIZER_BUSY
                        _isSoftPrompt.value = true
                        _errorMessage.value = "स्पीच सेवा अभी व्यस्त है, कृपया एक क्षण बाद प्रयास करें।"
                        _speechStatusText.value = "सेवा व्यस्त है • फिर प्रयास करें"
                    }
                    else -> {
                        _errorCategory.value = VoiceErrorCategory.GENERIC
                        _isSoftPrompt.value = true
                        _errorMessage.value = "आवाज़ पहचानने में समस्या आई (कोड $errorCode)।"
                        _speechStatusText.value = "तैयार • बोलने के लिए माइक दबाएं"
                    }
                }

                // Safely clean up instance on errors
                safeDestroyRecognizer()
            }

            override fun onResults(results: Bundle?) {
                if (token != sessionToken.get() || !sessionHandled.compareAndSet(false, true)) return
                cancelWatchdog()
                _isListening.value = false
                _isSpeechDetected.value = false
                _rmsDb.value = 0f
                _speechStatusText.value = "आदेश कैप्चर हो गया!"

                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val rawRecognized = matches?.firstOrNull()?.trim().orEmpty()

                if (rawRecognized.isNotBlank()) {
                    val (hadWakeWord, finalCleaned) = cleanWakeWord(rawRecognized)
                    _wakeWordDetected.value = hadWakeWord
                    _partialText.value = finalCleaned
                    _errorCategory.value = VoiceErrorCategory.NONE
                    _errorMessage.value = null
                    _isSoftPrompt.value = false
                    safeDestroyRecognizer()
                    if (shouldDeliverTranscript(finalCleaned)) {
                        onResult(finalCleaned)
                    }
                } else {
                    _errorCategory.value = VoiceErrorCategory.NO_SPEECH
                    _isSoftPrompt.value = true
                    _errorMessage.value = null
                    _speechStatusText.value = "फिर से बोलिए"
                    safeDestroyRecognizer()
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (token != sessionToken.get() || sessionHandled.get()) return
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull()?.trim().orEmpty()
                if (text.isNotBlank()) {
                    val (hadWakeWord, cleanPart) = cleanWakeWord(text)
                    if (hadWakeWord) {
                        _wakeWordDetected.value = true
                    }
                    _partialText.value = cleanPart
                    _speechStatusText.value = "सुन रही हूँ: $cleanPart"
                    armWatchdog(token, ACTIVE_SPEECH_WATCHDOG_MS)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }
    }

    /**
     * Start listening session with music ducking, clean lifecycle,
     * multi-lingual recognition intent, and availability check.
     */
    fun startListening() {
        mainHandler.post {
            try {
                // 1. Permission Check
                if (!hasAudioPermission()) {
                    sessionToken.incrementAndGet()
                    cancelWatchdog()
                    _errorCategory.value = VoiceErrorCategory.PERMISSION
                    _errorMessage.value = "माइक्रोफ़ोन परमिशन (RECORD_AUDIO) की अनुमति आवश्यक है।"
                    _isSoftPrompt.value = false
                    _isListening.value = false
                    _speechStatusText.value = "माइक्रोफ़ोन अनुमति दें"
                    return@post
                }

                // 2. Service Availability Check
                if (!isRecognitionAvailable) {
                    sessionToken.incrementAndGet()
                    cancelWatchdog()
                    _isListening.value = false
                    _rmsDb.value = 0f
                    _errorCategory.value = VoiceErrorCategory.SERVICE_UNAVAILABLE
                    _errorMessage.value = "इस डिवाइस पर स्पीच रिकॉग्निशन सेवा उपलब्ध नहीं है।"
                    _isSoftPrompt.value = false
                    _speechStatusText.value = "स्पीच सेवा अनुपलब्ध"
                    return@post
                }

                // 3. Clean previous recognizer instance completely and allocate fresh token
                safeDestroyRecognizer()
                val activeToken = sessionToken.incrementAndGet()

                // 4. Duck music/media during speech input so mic picks up user voice clearly
                requestMusicDucking()

                _errorMessage.value = null
                _errorCategory.value = VoiceErrorCategory.NONE
                _isSoftPrompt.value = false
                _partialText.value = ""
                _speechStatusText.value = "सुन रही हूँ... बोलिए"
                _isListening.value = true

                // 5. Initialize fresh SpeechRecognizer for this session
                try {
                    speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                        setRecognitionListener(createListener(activeToken))
                    }

                    // Multi-language Intent prioritized for natural Hindi (hi-IN) with fast end-of-speech capture
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                        )
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
                        putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                        putExtra(
                            "android.speech.extra.EXTRA_ADDITIONAL_LANGUAGES",
                            arrayOf("hi-IN", "en-IN", "en-US")
                        )
                        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, COMPLETE_SILENCE_LENGTH_MS)
                        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, POSSIBLY_COMPLETE_SILENCE_LENGTH_MS)
                        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, MINIMUM_SPEECH_LENGTH_MS)
                        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "आरती सुन रही है... बोलिए")
                    }

                    armWatchdog(activeToken, SESSION_WATCHDOG_MS)
                    speechRecognizer?.startListening(intent)
                } catch (e: Exception) {
                    Log.w(TAG, "SpeechRecognizer start failed: ${e.message}")
                    _isListening.value = false
                    _rmsDb.value = 0f
                    _errorCategory.value = VoiceErrorCategory.SERVICE_UNAVAILABLE
                    _errorMessage.value = "स्पीच रिकॉग्निशन शुरू नहीं हो सकी: ${e.localizedMessage ?: "उपलब्ध नहीं"}"
                    _isSoftPrompt.value = false
                    _speechStatusText.value = "स्पीच सेवा अनुपलब्ध"
                    safeDestroyRecognizer()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start listening: ${e.message}", e)
                _isListening.value = false
                _rmsDb.value = 0f
                _errorCategory.value = VoiceErrorCategory.GENERIC
                _errorMessage.value = "माइक्रोफ़ोन शुरू करने में समस्या: ${e.message}"
                _isSoftPrompt.value = true
                safeDestroyRecognizer()
            }
        }
    }

    /**
     * Complete reset & retry: destroys any existing instance, clears error states,
     * and restarts speech recognition immediately.
     */
    fun resetAndRetry() {
        mainHandler.post {
            safeDestroyRecognizer()
            _errorCategory.value = VoiceErrorCategory.NONE
            _errorMessage.value = null
            _isSoftPrompt.value = false
            _partialText.value = ""
            startListening()
        }
    }

    fun stopListening() {
        mainHandler.post {
            val activeToken = sessionToken.get()
            cancelWatchdog()
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {}
            _isListening.value = false
            _rmsDb.value = 0f
            abandonMusicDucking()
            if (speechRecognizer != null) {
                armWatchdog(activeToken, STOP_GRACE_MS)
            }
        }
    }

    fun cancel() {
        mainHandler.post {
            _isListening.value = false
            _isSpeechDetected.value = false
            _rmsDb.value = 0f
            safeDestroyRecognizer()
        }
    }

    fun destroy() {
        mainHandler.post {
            safeDestroyRecognizer()
            _isListening.value = false
            _isSpeechDetected.value = false
            _rmsDb.value = 0f
        }
    }
}
