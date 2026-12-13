package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.util.Log
import com.example.controller.AartiVoicePersona
import com.example.controller.VoiceEmotion
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.sqrt

enum class NeuralQuotaState {
    AVAILABLE,
    QUOTA_COOLDOWN,
    PROBING_RECOVERY
}

enum class NeuralVoiceFailureKind {
    OFFLINE,
    QUOTA_EXCEEDED,
    TIMEOUT,
    TRANSIENT_SERVER,
    EMPTY_AUDIO,
    AUTH_OR_APP_CHECK,
    INVALID_REQUEST,
    PLAYBACK_ERROR,
    UNKNOWN
}

open class NeuralVoiceException(
    message: String,
    val failureKind: NeuralVoiceFailureKind,
    val attemptsMade: Int = 1,
    cause: Throwable? = null
) : IllegalStateException(message, cause)

class NeuralQuotaExceededException(
    message: String,
    val cooldownMs: Long,
    attemptsMade: Int = 1,
    cause: Throwable? = null
) : NeuralVoiceException(message, NeuralVoiceFailureKind.QUOTA_EXCEEDED, attemptsMade, cause)

internal data class RawNeuralAudioPayload(
    val data: ByteArray,
    val mimeType: String
)

data class SynthesizedNeuralAudio(
    val audioBytes: ByteArray,
    val wavBytes: ByteArray,
    val mimeType: String,
    val sampleRateHz: Int,
    val isRawPcm: Boolean,
    val modelUsed: String,
    val voiceNameUsed: String,
    val attemptsUsed: Int = 1
)

/**
 * Neural cloud speech synthesis using Firebase AI Logic (`gemini-3.1-flash-tts-preview`),
 * secured via Firebase App Check (no client API keys required) with safe retries on transient
 * failures, bounded LRU audio caching for long conversations, validated PCM/WAV playback,
 * quota cooldown backoff, and automatic non-disruptive recovery when quota returns.
 */
class NeuralVoiceEngine(private val context: Context) {

    companion object {
        private const val TAG = "DG_NeuralVoiceEngine"
        const val TTS_MODEL = "gemini-3.1-flash-tts-preview"
        private const val DEFAULT_PCM_SAMPLE_RATE = 24_000
        const val REQUEST_TIMEOUT_MS = 10_000L
        const val RECOVERY_PROBE_TIMEOUT_MS = 4_500L
        const val MAX_TRANSIENT_RETRIES = 2
        private val RETRY_BACKOFF_MS = longArrayOf(350L, 800L)
        const val MAX_AUDIO_CACHE_ENTRIES = 48
        private const val MAX_AUDIO_CACHE_BYTES = 12 * 1024 * 1024
        private val RATE_REGEX = Regex("rate=(\\d+)", RegexOption.IGNORE_CASE)
        private val RETRY_SECONDS_REGEX = Regex("retry(?:\\s+in|\\s+after)?\\s+(\\d+)\\s*s", RegexOption.IGNORE_CASE)

        // Process-wide quota tracking shared across ViewModel + Background Wake Service
        private val quotaCooldownUntilMs = AtomicLong(0L)
        private val consecutiveQuotaHits = AtomicInteger(0)
        private val sharedModelCache = ConcurrentHashMap<String, GenerativeModel>()
        private val cacheLock = Any()
        private var sharedAudioCacheBytes: Int = 0
        private val sharedAudioCache = object : LinkedHashMap<String, SynthesizedNeuralAudio>(64, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SynthesizedNeuralAudio>?): Boolean {
                if (eldest == null) return false
                val shouldRemove = size > MAX_AUDIO_CACHE_ENTRIES || sharedAudioCacheBytes > MAX_AUDIO_CACHE_BYTES
                if (shouldRemove) {
                    sharedAudioCacheBytes = (sharedAudioCacheBytes - entrySizeBytes(eldest.value)).coerceAtLeast(0)
                }
                return shouldRemove
            }
        }

        private fun entrySizeBytes(audio: SynthesizedNeuralAudio): Int {
            return audio.audioBytes.size + if (audio.wavBytes === audio.audioBytes) 0 else audio.wavBytes.size
        }

        private fun getCachedAudio(key: String): SynthesizedNeuralAudio? = synchronized(cacheLock) {
            sharedAudioCache[key]
        }

        private fun putCachedAudio(key: String, audio: SynthesizedNeuralAudio) = synchronized(cacheLock) {
            val previous = sharedAudioCache.remove(key)
            if (previous != null) {
                sharedAudioCacheBytes = (sharedAudioCacheBytes - entrySizeBytes(previous)).coerceAtLeast(0)
            }
            sharedAudioCacheBytes += entrySizeBytes(audio)
            sharedAudioCache[key] = audio
            val iterator = sharedAudioCache.entries.iterator()
            while ((sharedAudioCache.size > MAX_AUDIO_CACHE_ENTRIES || sharedAudioCacheBytes > MAX_AUDIO_CACHE_BYTES) && iterator.hasNext()) {
                val eldest = iterator.next()
                sharedAudioCacheBytes = (sharedAudioCacheBytes - entrySizeBytes(eldest.value)).coerceAtLeast(0)
                iterator.remove()
            }
        }

        private fun removeCachedAudio(key: String) = synchronized(cacheLock) {
            val removed = sharedAudioCache.remove(key)
            if (removed != null) {
                sharedAudioCacheBytes = (sharedAudioCacheBytes - entrySizeBytes(removed)).coerceAtLeast(0)
            }
        }

        internal fun clearAudioCacheForTest() = synchronized(cacheLock) {
            sharedAudioCache.clear()
            sharedAudioCacheBytes = 0
        }

        internal fun cachedAudioCountForTest(): Int = synchronized(cacheLock) {
            sharedAudioCache.size
        }

        @Volatile
        internal var synthesisBackendOverride: (
            suspend (
                text: String,
                geminiVoiceName: String,
                bcp47Tag: String,
                emotion: VoiceEmotion,
                languageMode: SpeechLanguageMode,
                isRecoveryProbe: Boolean
            ) -> Result<RawNeuralAudioPayload>
        )? = null

        @Volatile
        internal var playbackOverride: (
            suspend (
                audio: SynthesizedNeuralAudio,
                onStarted: () -> Unit
            ) -> Unit
        )? = null

        @Volatile
        internal var retryDelayOverrideMs: Long? = null

        internal fun resetTestHooks() {
            synthesisBackendOverride = null
            playbackOverride = null
            retryDelayOverrideMs = null
        }

        private val _quotaState = MutableStateFlow(NeuralQuotaState.AVAILABLE)
        val quotaState: StateFlow<NeuralQuotaState> = _quotaState.asStateFlow()

        internal fun parseRetryAfterMs(errorMessage: String?): Long? {
            if (errorMessage.isNullOrBlank()) return null
            val secs = RETRY_SECONDS_REGEX.find(errorMessage)?.groupValues?.getOrNull(1)?.toLongOrNull()
                ?: return null
            return (secs * 1000L).coerceIn(15_000L, 120_000L)
        }

        internal fun computeBackoffMs(hitCount: Int, serverHintMs: Long? = null): Long {
            val defaultBackoff = when {
                hitCount <= 1 -> 20_000L
                hitCount == 2 -> 40_000L
                hitCount == 3 -> 65_000L
                else -> 90_000L
            }
            return serverHintMs?.coerceIn(15_000L, 120_000L) ?: defaultBackoff
        }

        fun isInQuotaCooldown(nowMs: Long = System.currentTimeMillis()): Boolean {
            val until = quotaCooldownUntilMs.get()
            return until > nowMs
        }

        fun remainingCooldownSeconds(nowMs: Long = System.currentTimeMillis()): Int {
            val remMs = (quotaCooldownUntilMs.get() - nowMs).coerceAtLeast(0L)
            return ((remMs + 999L) / 1000L).toInt()
        }

        fun isQuotaRecoveryDue(nowMs: Long = System.currentTimeMillis()): Boolean {
            return consecutiveQuotaHits.get() > 0 && nowMs >= quotaCooldownUntilMs.get()
        }

        internal fun recordQuotaExceeded(
            nowMs: Long = System.currentTimeMillis(),
            errorMessage: String? = null
        ): Long {
            val hits = consecutiveQuotaHits.incrementAndGet()
            val backoffMs = computeBackoffMs(hits, parseRetryAfterMs(errorMessage))
            quotaCooldownUntilMs.set(nowMs + backoffMs)
            _quotaState.value = NeuralQuotaState.QUOTA_COOLDOWN
            return backoffMs
        }

        internal fun recordQuotaSuccess() {
            consecutiveQuotaHits.set(0)
            quotaCooldownUntilMs.set(0L)
            _quotaState.value = NeuralQuotaState.AVAILABLE
        }

        fun resetQuotaState() {
            recordQuotaSuccess()
        }

        internal fun isQuotaRelatedServerError(message: String?): Boolean {
            if (message.isNullOrBlank()) return false
            val lower = message.lowercase()
            return lower.contains("429") ||
                lower.contains("quota") ||
                lower.contains("resource_exhausted") ||
                lower.contains("rate limit") ||
                lower.contains("too many requests")
        }

        internal fun isAuthOrAppCheckError(message: String?): Boolean {
            if (message.isNullOrBlank()) return false
            val lower = message.lowercase()
            return lower.contains("401") ||
                lower.contains("403") ||
                lower.contains("app check") ||
                lower.contains("permission_denied") ||
                lower.contains("unauthenticated") ||
                lower.contains("unauthorized")
        }

        internal fun isNonRetryableClientError(message: String?): Boolean {
            if (message.isNullOrBlank()) return false
            val lower = message.lowercase()
            return lower.contains("400") ||
                lower.contains("404") ||
                lower.contains("invalid_argument") ||
                lower.contains("not found")
        }

        internal fun isTransientServerError(message: String?): Boolean {
            if (message.isNullOrBlank()) return false
            val lower = message.lowercase()
            return lower.contains("500") ||
                lower.contains("502") ||
                lower.contains("503") ||
                lower.contains("504") ||
                lower.contains("unavailable") ||
                lower.contains("internal") ||
                lower.contains("temporarily") ||
                lower.contains("timeout") ||
                lower.contains("timed out") ||
                lower.contains("connection reset") ||
                lower.contains("socket") ||
                lower.contains("eof")
        }

        internal fun parseSampleRate(mimeType: String): Int {
            val match = RATE_REGEX.find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull()
            return if (match != null && match in 8_000..96_000) match else DEFAULT_PCM_SAMPLE_RATE
        }

        internal fun isRawPcmMime(mimeType: String, data: ByteArray): Boolean {
            val lower = mimeType.lowercase()
            if (lower.contains("l16") || lower.contains("pcm")) return true
            if (data.size >= 4) {
                val head = String(data, 0, 4, Charsets.US_ASCII)
                if (head == "RIFF" || head == "OggS" || head == "fLaC" || head.startsWith("ID3")) {
                    return false
                }
            }
            return lower.isBlank() || (!lower.contains("wav") && !lower.contains("mp3") && !lower.contains("mpeg") && !lower.contains("ogg") && !lower.contains("aac"))
        }

        internal fun wrapPcmAsWav(
            pcmData: ByteArray,
            sampleRate: Int = DEFAULT_PCM_SAMPLE_RATE,
            channels: Int = 1,
            bitsPerSample: Int = 16
        ): ByteArray {
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val blockAlign = channels * bitsPerSample / 8
            val dataSize = pcmData.size
            val chunkSize = 36 + dataSize
            val out = ByteArrayOutputStream(44 + dataSize)
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(chunkSize)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16) // Subchunk1Size for PCM
                putShort(1.toShort()) // AudioFormat = 1 (PCM)
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(byteRate)
                putShort(blockAlign.toShort())
                putShort(bitsPerSample.toShort())
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataSize)
            }
            out.write(header.array())
            out.write(pcmData)
            return out.toByteArray()
        }

        internal fun computePcmRmsAmplitude(pcmBytes: ByteArray, offset: Int, length: Int): Float {
            if (length < 2) return 0f
            var sumSq = 0.0
            var samples = 0
            var i = offset
            val limit = (offset + length - 1).coerceAtMost(pcmBytes.size - 1)
            while (i < limit) {
                val lo = pcmBytes[i].toInt() and 0xFF
                val hi = pcmBytes[i + 1].toInt()
                val sample = ((hi shl 8) or lo).toShort().toDouble() / 32768.0
                sumSq += sample * sample
                samples++
                i += 2
            }
            if (samples == 0) return 0f
            val rms = sqrt(sumSq / samples).toFloat()
            return (rms * 3.8f).coerceIn(0.05f, 1.0f)
        }

        internal fun resolveSpeechBcp47Tag(
            spokenText: String,
            languageMode: SpeechLanguageMode
        ): String {
            return when (languageMode) {
                SpeechLanguageMode.ENGLISH -> "en-IN"
                SpeechLanguageMode.HINDI -> "hi-IN"
                SpeechLanguageMode.HINGLISH, SpeechLanguageMode.AUTO_MULTI -> {
                    val hasDevanagari = spokenText.any { it in '\u0900'..'\u097F' }
                    if (hasDevanagari) "hi-IN" else "en-IN"
                }
            }
        }

        internal fun buildTtsDirectorPrompt(
            spokenText: String,
            persona: AartiVoicePersona,
            emotion: VoiceEmotion,
            languageMode: SpeechLanguageMode
        ): String {
            val isFemale = persona.gender.equals("Female", ignoreCase = true)
            val langInstruction = when (languageMode) {
                SpeechLanguageMode.ENGLISH -> if (isFemale) {
                    "Clear, sweet, soft and smiling natural conversational English with gentle Indian warmth, mild joyful sparkle, and smooth pauses"
                } else {
                    "Clear, warm, natural conversational English with authentic human intonation and smooth pauses"
                }
                SpeechLanguageMode.HINGLISH ->
                    "Natural Indian conversational Hinglish blending Hindi and English smoothly without stiffness"
                SpeechLanguageMode.AUTO_MULTI ->
                    "Natural, sweet conversational Indian Hindi and English matching the script effortlessly with human warmth and gentle pauses"
                SpeechLanguageMode.HINDI ->
                    "Pure, sweet, natural conversational Hindi (clear Devanagari pronunciation, affectionate warm phrasing, gentle smiling cadence, and calm pauses between clauses)"
            }
            return "Voice: ${persona.neuralStyleCue}. Emotion: ${emotion.ttsStylePrompt}. Language: $langInstruction. Speak ONLY the exact lines below naturally with mild warmth and human rhythm without reading these directions:\n$spokenText"
        }
    }

    @Volatile
    private var activeAudioTrack: AudioTrack? = null
    @Volatile
    private var activeMediaPlayer: MediaPlayer? = null
    @Volatile
    private var stopRequested = false

    fun warmUp(defaultVoiceName: String = "Aoede") {
        try {
            getOrCreateTtsModel(defaultVoiceName, "hi-IN")
            getOrCreateTtsModel(defaultVoiceName, "en-IN")
        } catch (_: Exception) {}
    }

    @OptIn(PublicPreviewAPI::class)
    private fun getOrCreateTtsModel(geminiVoiceName: String, bcp47Tag: String = "hi-IN"): GenerativeModel {
        val modelKey = "$geminiVoiceName|$bcp47Tag"
        return sharedModelCache.getOrPut(modelKey) {
            Firebase.ai.generativeModel(
                modelName = TTS_MODEL,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(Voice(geminiVoiceName), bcp47Tag)
                }
            )
        }
    }

    internal fun putCachedAudioForTest(
        text: String,
        persona: AartiVoicePersona,
        emotion: VoiceEmotion,
        languageMode: SpeechLanguageMode,
        audio: SynthesizedNeuralAudio
    ) {
        val cleanText = text.trim()
        val bcp47Tag = resolveSpeechBcp47Tag(cleanText, languageMode)
        val cacheKey = "${persona.geminiVoiceName}|$bcp47Tag|${emotion.id}|${languageMode.id}|$cleanText"
        putCachedAudio(cacheKey, audio)
    }

    fun getCachedAudioIfAvailable(
        text: String,
        persona: AartiVoicePersona,
        emotion: VoiceEmotion,
        languageMode: SpeechLanguageMode
    ): SynthesizedNeuralAudio? {
        val cleanText = text.trim()
        if (cleanText.isBlank()) return null
        val bcp47Tag = resolveSpeechBcp47Tag(cleanText, languageMode)
        val cacheKey = "${persona.geminiVoiceName}|$bcp47Tag|${emotion.id}|${languageMode.id}|$cleanText"
        return getCachedAudio(cacheKey)
    }

    suspend fun synthesizeSpeech(
        text: String,
        persona: AartiVoicePersona,
        emotion: VoiceEmotion,
        languageMode: SpeechLanguageMode = SpeechLanguageMode.HINDI,
        isRecoveryProbe: Boolean = false
    ): Result<SynthesizedNeuralAudio> = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        if (cleanText.isBlank()) {
            return@withContext Result.failure(
                NeuralVoiceException("Voice text is empty.", NeuralVoiceFailureKind.INVALID_REQUEST, attemptsMade = 0)
            )
        }
        val bcp47Tag = resolveSpeechBcp47Tag(cleanText, languageMode)
        val cacheKey = "${persona.geminiVoiceName}|$bcp47Tag|${emotion.id}|${languageMode.id}|$cleanText"

        // Always serve already-synthesized neural audio instantaneously even during quota cooldown
        getCachedAudio(cacheKey)?.let { cached ->
            return@withContext Result.success(cached.copy(attemptsUsed = 0))
        }

        // During quota cooldown, skip network call immediately (0ms wait)
        if (!isRecoveryProbe && isInQuotaCooldown()) {
            val remSec = remainingCooldownSeconds()
            val remMs = (quotaCooldownUntilMs.get() - System.currentTimeMillis()).coerceAtLeast(1_000L)
            return@withContext Result.failure(
                NeuralQuotaExceededException(
                    message = "Gemini TTS quota resting (auto-retry in ${remSec}s).",
                    cooldownMs = remMs,
                    attemptsMade = 0
                )
            )
        }

        val recoveringFromQuota = consecutiveQuotaHits.get() > 0
        if (recoveringFromQuota) {
            _quotaState.value = NeuralQuotaState.PROBING_RECOVERY
        }

        val prompt = buildTtsDirectorPrompt(cleanText, persona, emotion, languageMode)
        val timeoutMs = if (recoveringFromQuota || isRecoveryProbe) RECOVERY_PROBE_TIMEOUT_MS else REQUEST_TIMEOUT_MS
        val maxAttempts = if (isRecoveryProbe) 1 else (1 + MAX_TRANSIENT_RETRIES)
        var lastFailure: NeuralVoiceException? = null

        for (attempt in 1..maxAttempts) {
            currentCoroutineContext().ensureActive()
            try {
                val payload = fetchRawAudioPayload(
                    cleanText = cleanText,
                    prompt = prompt,
                    geminiVoiceName = persona.geminiVoiceName,
                    bcp47Tag = bcp47Tag,
                    emotion = emotion,
                    languageMode = languageMode,
                    isRecoveryProbe = isRecoveryProbe,
                    timeoutMs = timeoutMs
                )
                currentCoroutineContext().ensureActive()

                if (payload == null || payload.data.isEmpty()) {
                    val emptyEx = NeuralVoiceException(
                        message = "Gemini Neural TTS returned an empty audio payload.",
                        failureKind = NeuralVoiceFailureKind.EMPTY_AUDIO,
                        attemptsMade = attempt
                    )
                    lastFailure = emptyEx
                    if (attempt < maxAttempts) {
                        delayBeforeRetry(attempt)
                        continue
                    }
                    if (recoveringFromQuota) _quotaState.value = NeuralQuotaState.QUOTA_COOLDOWN
                    return@withContext Result.failure(emptyEx)
                }

                val rawBytes = payload.data
                val mimeType = payload.mimeType
                val rawPcm = isRawPcmMime(mimeType, rawBytes)
                val sampleRate = parseSampleRate(mimeType)
                val wavBytes = if (rawPcm) wrapPcmAsWav(rawBytes, sampleRate) else rawBytes

                val resultAudio = SynthesizedNeuralAudio(
                    audioBytes = rawBytes,
                    wavBytes = wavBytes,
                    mimeType = mimeType,
                    sampleRateHz = sampleRate,
                    isRawPcm = rawPcm,
                    modelUsed = TTS_MODEL,
                    voiceNameUsed = persona.geminiVoiceName,
                    attemptsUsed = attempt
                )
                if (rawBytes.size <= 420_000) {
                    putCachedAudio(cacheKey, resultAudio)
                }
                recordQuotaSuccess()
                return@withContext Result.success(resultAudio)
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.w(TAG, "Neural TTS timed out on attempt $attempt/$maxAttempts", e)
                    lastFailure = NeuralVoiceException(
                        message = "Neural TTS request timed out after $attempt attempt(s).",
                        failureKind = NeuralVoiceFailureKind.TIMEOUT,
                        attemptsMade = attempt,
                        cause = e
                    )
                    if (attempt < maxAttempts) {
                        delayBeforeRetry(attempt)
                        continue
                    }
                    // Keep prior quota state unchanged on transient timeout rather than creating a false quota penalty
                    if (recoveringFromQuota) _quotaState.value = NeuralQuotaState.QUOTA_COOLDOWN
                    return@withContext Result.failure(lastFailure)
                }
                throw e
            } catch (e: RequestTimeoutException) {
                Log.w(TAG, "Neural TTS server timeout on attempt $attempt/$maxAttempts", e)
                lastFailure = NeuralVoiceException(
                    message = "Neural TTS server timed out after $attempt attempt(s).",
                    failureKind = NeuralVoiceFailureKind.TIMEOUT,
                    attemptsMade = attempt,
                    cause = e
                )
                if (attempt < maxAttempts) {
                    delayBeforeRetry(attempt)
                    continue
                }
                if (recoveringFromQuota) _quotaState.value = NeuralQuotaState.QUOTA_COOLDOWN
                return@withContext Result.failure(lastFailure)
            } catch (e: QuotaExceededException) {
                val backoffMs = recordQuotaExceeded(errorMessage = e.message)
                val sec = ((backoffMs + 999L) / 1000L).toInt()
                Log.w(TAG, "Neural TTS quota exceeded; cooldown ${sec}s", e)
                return@withContext Result.failure(
                    NeuralQuotaExceededException(
                        message = "Gemini TTS quota reached (auto-retry in ${sec}s).",
                        cooldownMs = backoffMs,
                        attemptsMade = attempt,
                        cause = e
                    )
                )
            } catch (e: ServerException) {
                val msg = e.message.orEmpty()
                if (isQuotaRelatedServerError(msg)) {
                    val backoffMs = recordQuotaExceeded(errorMessage = msg)
                    val sec = ((backoffMs + 999L) / 1000L).toInt()
                    return@withContext Result.failure(
                        NeuralQuotaExceededException(
                            message = "Gemini TTS quota reached (429; auto-retry in ${sec}s).",
                            cooldownMs = backoffMs,
                            attemptsMade = attempt,
                            cause = e
                        )
                    )
                }
                if (isAuthOrAppCheckError(msg)) {
                    if (recoveringFromQuota) _quotaState.value = NeuralQuotaState.QUOTA_COOLDOWN
                    return@withContext Result.failure(
                        NeuralVoiceException(
                            message = "Firebase App Check verification required for Neural TTS (HTTP 403).",
                            failureKind = NeuralVoiceFailureKind.AUTH_OR_APP_CHECK,
                            attemptsMade = attempt,
                            cause = e
                        )
                    )
                }
                if (isNonRetryableClientError(msg)) {
                    if (recoveringFromQuota) _quotaState.value = NeuralQuotaState.QUOTA_COOLDOWN
                    val friendly = if (msg.contains("404")) {
                        "Neural TTS model ($TTS_MODEL) not enabled on this Firebase project."
                    } else {
                        e.localizedMessage ?: "Invalid Neural TTS request."
                    }
                    return@withContext Result.failure(
                        NeuralVoiceException(
                            message = friendly,
                            failureKind = NeuralVoiceFailureKind.INVALID_REQUEST,
                            attemptsMade = attempt,
                            cause = e
                        )
                    )
                }
                Log.w(TAG, "Neural TTS server error on attempt $attempt/$maxAttempts: $msg", e)
                lastFailure = NeuralVoiceException(
                    message = e.localizedMessage ?: "Neural TTS server temporarily unavailable.",
                    failureKind = NeuralVoiceFailureKind.TRANSIENT_SERVER,
                    attemptsMade = attempt,
                    cause = e
                )
                if (isTransientServerError(msg) && attempt < maxAttempts) {
                    delayBeforeRetry(attempt)
                    continue
                }
                if (recoveringFromQuota) _quotaState.value = NeuralQuotaState.QUOTA_COOLDOWN
                return@withContext Result.failure(lastFailure)
            } catch (e: Exception) {
                val msg = e.message.orEmpty()
                if (isQuotaRelatedServerError(msg)) {
                    val backoffMs = recordQuotaExceeded(errorMessage = msg)
                    val sec = ((backoffMs + 999L) / 1000L).toInt()
                    return@withContext Result.failure(
                        NeuralQuotaExceededException(
                            message = "Gemini TTS quota reached (auto-retry in ${sec}s).",
                            cooldownMs = backoffMs,
                            attemptsMade = attempt,
                            cause = e
                        )
                    )
                }
                if (isAuthOrAppCheckError(msg)) {
                    if (recoveringFromQuota) _quotaState.value = NeuralQuotaState.QUOTA_COOLDOWN
                    return@withContext Result.failure(
                        NeuralVoiceException(
                            message = "Firebase App Check verification required for Neural TTS.",
                            failureKind = NeuralVoiceFailureKind.AUTH_OR_APP_CHECK,
                            attemptsMade = attempt,
                            cause = e
                        )
                    )
                }
                if (isNonRetryableClientError(msg)) {
                    if (recoveringFromQuota) _quotaState.value = NeuralQuotaState.QUOTA_COOLDOWN
                    return@withContext Result.failure(
                        NeuralVoiceException(
                            message = e.localizedMessage ?: "Invalid Neural TTS request.",
                            failureKind = NeuralVoiceFailureKind.INVALID_REQUEST,
                            attemptsMade = attempt,
                            cause = e
                        )
                    )
                }
                val transient = isTransientServerError(msg)
                Log.w(TAG, "Neural TTS synthesis failed on attempt $attempt/$maxAttempts (transient=$transient): $msg")
                lastFailure = NeuralVoiceException(
                    message = e.localizedMessage ?: "Unable to synthesize neural speech.",
                    failureKind = if (transient) NeuralVoiceFailureKind.TRANSIENT_SERVER else NeuralVoiceFailureKind.UNKNOWN,
                    attemptsMade = attempt,
                    cause = e
                )
                if (transient && attempt < maxAttempts) {
                    delayBeforeRetry(attempt)
                    continue
                }
                if (recoveringFromQuota) _quotaState.value = NeuralQuotaState.QUOTA_COOLDOWN
                return@withContext Result.failure(lastFailure)
            }
        }

        if (recoveringFromQuota) _quotaState.value = NeuralQuotaState.QUOTA_COOLDOWN
        Result.failure(
            lastFailure ?: NeuralVoiceException(
                message = "Unable to synthesize neural speech.",
                failureKind = NeuralVoiceFailureKind.UNKNOWN,
                attemptsMade = maxAttempts
            )
        )
    }

    private suspend fun delayBeforeRetry(attemptJustFailed: Int) {
        val waitMs = retryDelayOverrideMs ?: RETRY_BACKOFF_MS.getOrElse(attemptJustFailed - 1) { 800L }
        if (waitMs > 0L) {
            delay(waitMs)
        }
    }

    private suspend fun fetchRawAudioPayload(
        cleanText: String,
        prompt: String,
        geminiVoiceName: String,
        bcp47Tag: String,
        emotion: VoiceEmotion,
        languageMode: SpeechLanguageMode,
        isRecoveryProbe: Boolean,
        timeoutMs: Long
    ): RawNeuralAudioPayload? {
        val override = synthesisBackendOverride
        if (override != null) {
            return withTimeout(timeoutMs) {
                override(cleanText, geminiVoiceName, bcp47Tag, emotion, languageMode, isRecoveryProbe).getOrThrow()
            }
        }
        val model = getOrCreateTtsModel(geminiVoiceName, bcp47Tag)
        val response = withTimeout(timeoutMs) {
            model.generateContent(prompt)
        }
        val audioPart = response.inlineDataParts.firstOrNull { it.inlineData.isNotEmpty() }
            ?: return null
        return RawNeuralAudioPayload(data = audioPart.inlineData, mimeType = audioPart.mimeType)
    }

    /**
     * Silently probes Gemini TTS once cooldown expires without playing audio or interrupting speech.
     */
    suspend fun probeQuotaAvailability(
        persona: AartiVoicePersona,
        languageMode: SpeechLanguageMode = SpeechLanguageMode.HINDI
    ): Boolean {
        if (isInQuotaCooldown()) return false
        val probePhrase = if (languageMode == SpeechLanguageMode.ENGLISH) {
            "Hi! Ready to help you."
        } else {
            "नमस्ते जी, मैं तैयार हूँ।"
        }
        val bcp47 = resolveSpeechBcp47Tag(probePhrase, languageMode)
        val cacheKey = "${persona.geminiVoiceName}|$bcp47|${VoiceEmotion.CARING.id}|${languageMode.id}|$probePhrase"
        removeCachedAudio(cacheKey)
        val res = synthesizeSpeech(
            text = probePhrase,
            persona = persona,
            emotion = VoiceEmotion.CARING,
            languageMode = languageMode,
            isRecoveryProbe = true
        )
        return res.isSuccess
    }

    suspend fun playSynthesizedAudio(
        audio: SynthesizedNeuralAudio,
        volume: Float = 1.0f,
        onAmplitude: (Float) -> Unit,
        onStarted: () -> Unit,
        onFinished: () -> Unit
    ) = withContext(Dispatchers.IO) {
        stopPlayback()
        stopRequested = false
        val safeVol = volume.coerceIn(0.15f, 1.0f)

        try {
            val testPlayback = playbackOverride
            if (testPlayback != null) {
                testPlayback(audio, onStarted)
            } else if (audio.isRawPcm) {
                playPcmAudioTrack(
                    pcmBytes = audio.audioBytes,
                    sampleRate = audio.sampleRateHz,
                    volume = safeVol,
                    onAmplitude = onAmplitude,
                    onStarted = onStarted
                )
            } else {
                playEncodedViaMediaPlayer(
                    audioBytes = audio.audioBytes,
                    mimeType = audio.mimeType,
                    volume = safeVol,
                    onAmplitude = onAmplitude,
                    onStarted = onStarted
                )
            }
        } finally {
            onAmplitude(0f)
            onFinished()
        }
    }

    private suspend fun playPcmAudioTrack(
        pcmBytes: ByteArray,
        sampleRate: Int,
        volume: Float,
        onAmplitude: (Float) -> Unit,
        onStarted: () -> Unit
    ) {
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val format = AudioFormat.Builder()
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            try {
                track.release()
            } catch (_: Exception) {}
            throw NeuralVoiceException(
                message = "AudioTrack failed to initialize for neural speech output.",
                failureKind = NeuralVoiceFailureKind.PLAYBACK_ERROR
            )
        }

        activeAudioTrack = track
        try {
            track.setVolume(volume)
            track.play()
            onStarted()

            val chunkSize = 2400
            var offset = 0
            while (offset < pcmBytes.size && !stopRequested) {
                currentCoroutineContext().ensureActive()
                val toWrite = minOf(chunkSize, pcmBytes.size - offset)
                val written = track.write(pcmBytes, offset, toWrite)
                if (written < 0) {
                    throw NeuralVoiceException(
                        message = "AudioTrack streaming write failed (code $written).",
                        failureKind = NeuralVoiceFailureKind.PLAYBACK_ERROR
                    )
                }
                if (written == 0) {
                    delay(10L)
                    continue
                }
                onAmplitude(computePcmRmsAmplitude(pcmBytes, offset, written))
                offset += written
            }
            if (!stopRequested) {
                val durationMs = ((pcmBytes.size / 2L) * 1000L / sampleRate).coerceIn(200L, 60_000L)
                val tailWait = minOf(350L, durationMs / 6)
                if (tailWait > 0) delay(tailWait)
            }
        } finally {
            try {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.stop()
                }
                track.release()
            } catch (_: Exception) {}
            if (activeAudioTrack === track) {
                activeAudioTrack = null
            }
        }
    }

    private suspend fun playEncodedViaMediaPlayer(
        audioBytes: ByteArray,
        mimeType: String,
        volume: Float,
        onAmplitude: (Float) -> Unit,
        onStarted: () -> Unit
    ) {
        val ext = when {
            mimeType.contains("mp3") || mimeType.contains("mpeg") -> "mp3"
            mimeType.contains("ogg") -> "ogg"
            mimeType.contains("aac") -> "aac"
            else -> "wav"
        }
        val tempFile = File.createTempFile("dg_neural_", ".$ext", context.cacheDir)
        tempFile.writeBytes(audioBytes)
        val player = MediaPlayer()
        activeMediaPlayer = player
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            player.setDataSource(tempFile.absolutePath)
            player.prepare()
            player.setVolume(volume, volume)
            player.start()
            onStarted()

            var phase = 0.0
            while (player.isPlaying && !stopRequested) {
                currentCoroutineContext().ensureActive()
                val pulse = 0.35f + 0.45f * abs(kotlin.math.sin(phase)).toFloat()
                onAmplitude(pulse)
                phase += 0.45
                delay(50L)
            }
        } finally {
            try {
                if (player.isPlaying) player.stop()
                player.release()
            } catch (_: Exception) {}
            if (activeMediaPlayer === player) {
                activeMediaPlayer = null
            }
            try {
                tempFile.delete()
            } catch (_: Exception) {}
        }
    }

    fun stopPlayback() {
        stopRequested = true
        try {
            activeAudioTrack?.let { track ->
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    track.pause()
                    track.flush()
                    track.stop()
                }
                track.release()
            }
        } catch (_: Exception) {}
        activeAudioTrack = null

        try {
            activeMediaPlayer?.let { player ->
                if (player.isPlaying) player.stop()
                player.release()
            }
        } catch (_: Exception) {}
        activeMediaPlayer = null
    }
}
