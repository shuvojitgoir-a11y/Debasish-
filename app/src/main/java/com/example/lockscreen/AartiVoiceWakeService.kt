package com.example.lockscreen

import android.Manifest
import android.app.ForegroundServiceStartNotAllowedException
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.controller.AartiVoiceManager
import com.example.controller.AssistantModeManager
import com.example.controller.CallManager
import com.example.controller.ConfirmationManager
import com.example.controller.ControllerIntentResult
import com.example.controller.IntentController
import com.example.controller.PhoneControlsManager
import com.example.controller.PhoneGuardManager
import com.example.controller.ProactiveEngine
import com.example.controller.SecurityLogger
import com.example.controller.VerificationManager
import com.example.controller.VoiceEmotion
import com.example.data.ApiKeyStorage
import com.example.data.GeminiService
import com.example.data.SmartLockWallpaperStorage
import com.example.util.NetworkHelper
import com.example.util.SpeechLanguageMode
import com.example.util.TtsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.lang.ref.WeakReference
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Battery-optimized foreground microphone service enabling:
 * 1. Hands-free Always-Listening ("Hey Aarti" / selectable wake word) across DG AI,
 *    the Android Home Screen, inside other apps (WhatsApp, YouTube, Chrome, Instagram),
 *    and when the screen is asleep/locked where Android permits.
 * 2. Strict Hindi-only understanding & soft natural female Hindi TTS responses.
 * 3. Honest background activity launch handling via Display Over Other Apps (Overlay)
 *    or actionable heads-up Notification tap when BAL restricts background launches.
 * 4. "Aarti, mobile ON karo." voice screen-wake automation when enabled.
 */
class AartiVoiceWakeService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val storage by lazy { SmartLockWallpaperStorage(this) }
    private val apiKeyStorage by lazy { ApiKeyStorage(this) }
    private val geminiService by lazy { GeminiService() }
    private val aiStudioService by lazy { com.example.data.FirebaseAiStudioService(geminiService) }
    private val networkHelper by lazy { NetworkHelper(applicationContext) }
    private val voiceManager by lazy { AartiVoiceManager() }

    private val securityLogger by lazy { SecurityLogger(applicationContext) }
    private val verificationManager by lazy { VerificationManager(applicationContext, securityLogger) }
    private val phoneGuardManager by lazy { PhoneGuardManager(applicationContext, securityLogger) }
    private val confirmationManager by lazy { ConfirmationManager() }
    private var proactiveEngineInitialized = false
    private val proactiveEngine by lazy {
        proactiveEngineInitialized = true
        ProactiveEngine(applicationContext, securityLogger, phoneGuardManager)
    }
    private val callManager by lazy { CallManager(applicationContext, securityLogger) }
    private val assistantModeManager by lazy { AssistantModeManager(applicationContext, securityLogger) }
    private val phoneControlsManager by lazy { PhoneControlsManager(applicationContext, securityLogger) }
    private val intentController by lazy {
        IntentController(
            context = applicationContext,
            verificationManager = verificationManager,
            phoneGuardManager = phoneGuardManager,
            confirmationManager = confirmationManager,
            securityLogger = securityLogger,
            proactiveEngine = proactiveEngine,
            callManager = callManager,
            assistantModeManager = assistantModeManager,
            phoneControlsManager = phoneControlsManager
        )
    }

    private var ttsManager: TtsManager? = null
    private var overlayManager: FloatingAartiOverlayManager? = null
    private var speechRecognizer: SpeechRecognizer? = null

    private var restartDelayMs = 1500L
    private var isListeningActive = false
    private var awaitingCommandMode = false
    private var consecutiveAudioErrors = 0
    private var activeCommandJob: Job? = null
    private val activeCommandRequestId = AtomicLong(0L)
    private val recognitionSessionId = AtomicLong(0L)
    private var pendingWatchdogRunnable: Runnable? = null
    private var lastWakeFingerprint: String = ""
    private var lastWakeTimestampMs: Long = 0L
    private var lastCommandNormalized: String = ""
    private var lastCommandTimestampMs: Long = 0L
    @Volatile
    private var isServiceDestroyed = false
    @Volatile
    private var hasPendingListenCallback = false
    private var commandSessionTimeoutJob: Job? = null
    private var overlayHideJob: Job? = null
    private var speechWaitFallbackJob: Job? = null

    private val screenAndPowerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (isServiceDestroyed) return
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON -> {
                    if (shouldKeepListeningNow()) {
                        restartDelayMs = 1200L
                        consecutiveAudioErrors = 0
                        refreshEnvironmentStatus(AartiWakeState.LISTENING_FOR_WAKE)
                        if (!isListeningActive && !isForegroundAudioBusy && !_isServiceSpeaking) {
                            scheduleNextListen(450L)
                        }
                    }
                }
                Intent.ACTION_USER_PRESENT -> {
                    val config = storage.loadConfig()
                    if (config.openDgAiAfterUnlockEnabled && storage.consumePendingOpenDgAiAfterUnlock()) {
                        launchDgAiAfterUnlock()
                    }
                    restartDelayMs = 1200L
                    refreshEnvironmentStatus(AartiWakeState.LISTENING_FOR_WAKE)
                    if (shouldKeepListeningNow() && !isListeningActive) {
                        scheduleNextListen(600L)
                    }
                }
                Intent.ACTION_SCREEN_OFF -> {
                    if (shouldKeepListeningNow()) {
                        restartDelayMs = 2800L
                        refreshEnvironmentStatus()
                        if (!isListeningActive) {
                            scheduleNextListen(1200L)
                        }
                    } else {
                        stopRecognizer()
                    }
                }
                PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                    if (shouldKeepListeningNow()) {
                        scheduleNextListen(600L)
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isServiceDestroyed = false
        activeInstanceRef = WeakReference(this)
        createNotificationChannels()
        overlayManager = FloatingAartiOverlayManager(this) {
            awaitingCommandMode = false
            commandSessionTimeoutJob?.cancel()
            scheduleNextListen(900L)
        }
        ttsManager = TtsManager(applicationContext)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        ContextCompat.registerReceiver(
            this,
            screenAndPowerReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private fun shouldKeepListeningNow(): Boolean {
        val config = storage.loadConfig()
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) return false
        val wakeEnabled = config.voiceLockAutomationEnabled && config.wakeScreenByVoiceEnabled
        val alwaysListening = apiKeyStorage.isAlwaysListeningEnabled()
        return wakeEnabled || alwaysListening
    }

    private fun currentWakePreset(): WakeWordPreset {
        return WakeWordPreset.fromId(apiKeyStorage.getSelectedWakeWordId())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        isServiceDestroyed = false
        activeInstanceRef = WeakReference(this)
        when (intent?.action) {
            ACTION_STOP, ACTION_DISABLE_ALWAYS_LISTENING -> {
                if (intent.action == ACTION_DISABLE_ALWAYS_LISTENING) {
                    apiKeyStorage.setAlwaysListeningEnabled(false)
                    _isAlwaysListeningActive.value = false
                    sendBroadcast(Intent(ACTION_ALWAYS_LISTENING_STOPPED).setPackage(packageName))
                }
                if (!shouldKeepListeningNow()) {
                    isServiceDestroyed = true
                    hasPendingListenCallback = false
                    mainHandler.removeCallbacks(listenRunnable)
                    stopRecognizer()
                    publishStatus(
                        state = AartiWakeState.STOPPED,
                        hindiMessage = "Always Listening बंद है।"
                    )
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
            ACTION_RETRY_LISTENING -> {
                consecutiveAudioErrors = 0
                restartDelayMs = 1200L
            }
            ACTION_RESUME_LISTENING -> {
                if (shouldKeepListeningNow() && !isListeningActive && !isForegroundAudioBusy && !_isServiceSpeaking) {
                    restartDelayMs = 1200L
                }
            }
        }

        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            publishStatus(
                state = AartiWakeState.ERROR_MIC_PERMISSION,
                hindiMessage = "माइक्रोफ़ोन परमिशन नहीं मिली है। Settings से Mic अनुमति दें।"
            )
            stopSelf()
            return START_NOT_STICKY
        }

        if (!shouldKeepListeningNow()) {
            publishStatus(
                state = AartiWakeState.STOPPED,
                hindiMessage = "Always Listening बंद है।"
            )
            stopSelf()
            return START_NOT_STICKY
        }

        val alwaysOn = apiKeyStorage.isAlwaysListeningEnabled()
        val preset = currentWakePreset()
        _isAlwaysListeningActive.value = alwaysOn

        val privacyNotice = if (alwaysOn) {
            "माइक्रोफ़ोन सक्रिय है • \"${preset.displayLabel}\" सुन रही हूँ (हिंदी मोड)"
        } else {
            "स्क्रीन लॉक पर \"Aarti, mobile ON karo\" सुन रही हूँ"
        }

        val notification = buildOngoingNotification(privacyNotice, showRetry = false)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException) {
                publishStatus(
                    state = AartiWakeState.ERROR_SERVICE_START_BLOCKED,
                    hindiMessage = "Android ने बैकग्राउंड माइक्रोफ़ोन सेवा रोकी है। DG AI ऐप खोलकर फिर से शुरू करें।"
                )
            } else {
                publishStatus(
                    state = AartiWakeState.ERROR_SERVICE_START_BLOCKED,
                    hindiMessage = "माइक्रोफ़ोन सेवा शुरू नहीं हो सकी: ${e.localizedMessage ?: "System restriction"}"
                )
            }
            stopSelf()
            return START_NOT_STICKY
        }

        _isRunning.value = true
        publishStatus(
            state = AartiWakeState.LISTENING_FOR_WAKE,
            hindiMessage = privacyNotice
        )
        scheduleNextListen(450L)
        return START_STICKY
    }

    private fun nudgeResumeFromAudioRelease() {
        mainHandler.post {
            if (!isServiceDestroyed && shouldKeepListeningNow() &&
                !isListeningActive && !isForegroundAudioBusy && !_isServiceSpeaking
            ) {
                restartDelayMs = 1200L
                scheduleNextListen(380L)
            }
        }
    }

    private fun cancelSessionWatchdog() {
        pendingWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingWatchdogRunnable = null
    }

    private fun armSessionWatchdog(sessionId: Long, timeoutMs: Long) {
        cancelSessionWatchdog()
        val task = Runnable {
            if (isServiceDestroyed || sessionId != recognitionSessionId.get()) return@Runnable
            if (awaitingCommandMode) {
                awaitingCommandMode = false
                commandSessionTimeoutJob?.cancel()
                hideOverlaySoon(400L)
            }
            stopRecognizer()
            if (shouldKeepListeningNow()) {
                refreshEnvironmentStatus(AartiWakeState.LISTENING_FOR_WAKE)
                scheduleNextListen(1200L)
            }
        }
        pendingWatchdogRunnable = task
        mainHandler.postDelayed(task, timeoutMs)
    }

    private fun scheduleNextListen(delayMs: Long) {
        mainHandler.removeCallbacks(listenRunnable)
        if (isServiceDestroyed || !shouldKeepListeningNow()) {
            hasPendingListenCallback = false
            return
        }
        hasPendingListenCallback = true
        mainHandler.postDelayed(listenRunnable, delayMs.coerceAtLeast(200L))
    }

    private val listenRunnable = Runnable {
        hasPendingListenCallback = false
        if (isServiceDestroyed || !shouldKeepListeningNow()) {
            stopRecognizer()
            stopSelf()
            return@Runnable
        }

        // 1. Battery-saver & critical low-battery pause check
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val isPowerSave = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && pm?.isPowerSaveMode == true
        val bm = getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val batteryPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 100
        val isCharging = bm?.isCharging == true
        if (apiKeyStorage.isAlwaysListenPauseOnBatterySaver() &&
            (isPowerSave || (batteryPct in 1..12 && !isCharging))
        ) {
            stopRecognizer()
            val msg = if (isPowerSave) {
                "Battery Saver चालू है — बैटरी बचाने के लिए Always Listening अस्थायी रूप से रुका है।"
            } else {
                "बैटरी बहुत कम ($batteryPct%) है — बैटरी बचाने के लिए Always Listening रुका है।"
            }
            publishStatus(AartiWakeState.PAUSED_BATTERY_SAVER, msg)
            updateOngoingNotification(msg, showRetry = true)
            scheduleNextListen(10000L)
            return@Runnable
        }

        // 2. Yield cleanly if DG AI foreground mic/TTS is active or another app/call holds mic
        if (isForegroundAudioBusy || _isServiceSpeaking || isMicrophoneOccupiedElsewhere()) {
            stopRecognizer()
            if (isMicrophoneOccupiedElsewhere() && !isForegroundAudioBusy && !_isServiceSpeaking) {
                publishStatus(
                    AartiWakeState.PAUSED_MIC_IN_USE,
                    "माइक्रोफ़ोन अभी किसी कॉल या अन्य ऐप में उपयोग हो रहा है।"
                )
            }
            scheduleNextListen(2000L)
            return@Runnable
        }

        // 3. SpeechRecognizer availability check
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            publishStatus(
                AartiWakeState.ERROR_SPEECH_UNAVAILABLE,
                "इस फ़ोन पर Android Speech Recognition उपलब्ध नहीं है।"
            )
            updateOngoingNotification("Speech सेवा अनुपलब्ध है — Retry टैप करें।", showRetry = true)
            scheduleNextListen(12000L)
            return@Runnable
        }

        if (isListeningActive) return@Runnable
        startWakeListeningCycle()
    }

    private fun isMicrophoneOccupiedElsewhere(): Boolean {
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return try {
            val inCall = am.mode == AudioManager.MODE_IN_CALL ||
                am.mode == AudioManager.MODE_IN_COMMUNICATION ||
                am.mode == AudioManager.MODE_RINGTONE
            if (inCall) return true
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && !isListeningActive) {
                val activeConfigs = am.activeRecordingConfigurations
                activeConfigs.isNotEmpty()
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    internal fun beginSyntheticWakeSessionForTest(
        awaitingCommand: Boolean = false,
        watchdogMs: Long = if (awaitingCommand) COMMAND_SESSION_WATCHDOG_MS else WAKE_SESSION_WATCHDOG_MS
    ): Pair<Long, RecognitionListener> {
        isServiceDestroyed = false
        activeInstanceRef = WeakReference(this)
        stopRecognizer()
        awaitingCommandMode = awaitingCommand
        val sessionId = recognitionSessionId.incrementAndGet()
        isListeningActive = true
        armSessionWatchdog(sessionId, watchdogMs)
        return sessionId to createRecognitionListener(sessionId)
    }

    internal fun hasScheduledListenForTest(): Boolean = hasPendingListenCallback

    internal fun currentRestartDelayMsForTest(): Long = restartDelayMs

    internal fun currentSessionIdForTest(): Long = recognitionSessionId.get()

    internal fun isListeningActiveForTest(): Boolean = isListeningActive

    internal fun dispatchScreenIntentForTest(action: String) {
        screenAndPowerReceiver.onReceive(this, Intent(action))
    }

    private fun createRecognitionListener(sessionId: Long): RecognitionListener {
        val sessionHandled = AtomicBoolean(false)
        return object : RecognitionListener {
            override fun onReadyForSpeech(params: android.os.Bundle?) {
                if (isServiceDestroyed || sessionId != recognitionSessionId.get() || sessionHandled.get()) return
                val budget = if (awaitingCommandMode) COMMAND_SESSION_WATCHDOG_MS else WAKE_SESSION_WATCHDOG_MS
                armSessionWatchdog(sessionId, budget)
            }

            override fun onBeginningOfSpeech() {
                if (isServiceDestroyed || sessionId != recognitionSessionId.get() || sessionHandled.get()) return
                armSessionWatchdog(sessionId, COMMAND_SESSION_WATCHDOG_MS)
            }

            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                if (isServiceDestroyed || sessionId != recognitionSessionId.get() || sessionHandled.get()) return
                armSessionWatchdog(sessionId, END_OF_SPEECH_GRACE_MS)
            }

            override fun onError(error: Int) {
                if (isServiceDestroyed || sessionId != recognitionSessionId.get()) return
                if (!sessionHandled.compareAndSet(false, true)) return
                cancelSessionWatchdog()
                isListeningActive = false
                stopRecognizer()

                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    publishStatus(
                        AartiWakeState.ERROR_MIC_PERMISSION,
                        "माइक्रोफ़ोन अनुमति रद्द कर दी गई है।"
                    )
                    updateOngoingNotification("माइक्रोफ़ोन अनुमति आवश्यक है।", showRetry = false)
                    stopSelf()
                    return
                }

                if (error == SpeechRecognizer.ERROR_AUDIO) {
                    consecutiveAudioErrors++
                    if (consecutiveAudioErrors >= 3) {
                        val errMsg = "माइक्रोफ़ोन अभी उपलब्ध नहीं है। पुनः प्रयास (Retry) दबाएँ।"
                        publishStatus(AartiWakeState.ERROR_AUDIO_HARDWARE, errMsg)
                        updateOngoingNotification(errMsg, showRetry = true)
                        scheduleNextListen(9500L)
                        return
                    }
                } else if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    consecutiveAudioErrors = 0
                }

                if (awaitingCommandMode) {
                    awaitingCommandMode = false
                    commandSessionTimeoutJob?.cancel()
                    hideOverlaySoon(600L)
                }

                if (!shouldKeepListeningNow()) {
                    publishStatus(AartiWakeState.STOPPED, "Always Listening बंद है।")
                    return
                }

                if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                    error == SpeechRecognizer.ERROR_CLIENT ||
                    error == SpeechRecognizer.ERROR_SERVER_DISCONNECTED
                ) {
                    restartDelayMs = restartDelayMs.coerceAtLeast(2200L)
                } else if (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                    error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
                ) {
                    restartDelayMs = restartDelayMs.coerceAtLeast(4500L)
                }

                val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
                val isScreenOn = pm?.isInteractive ?: true
                val isPowerSave = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && pm?.isPowerSaveMode == true
                restartDelayMs = WakeWordMatcher.computeAdaptiveBackoffMs(
                    isScreenOn = isScreenOn,
                    previousDelayMs = restartDelayMs,
                    isBatterySaverOn = isPowerSave
                )
                scheduleNextListen(restartDelayMs)
            }

            override fun onResults(results: android.os.Bundle?) {
                if (isServiceDestroyed || sessionId != recognitionSessionId.get()) return
                if (!sessionHandled.compareAndSet(false, true)) return
                cancelSessionWatchdog()
                isListeningActive = false
                consecutiveAudioErrors = 0
                restartDelayMs = 1500L

                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val best = matches.firstOrNull().orEmpty()
                val combined = matches.joinToString(" ")
                val activePreset = currentWakePreset()

                stopRecognizer()

                if (!shouldKeepListeningNow()) {
                    publishStatus(AartiWakeState.STOPPED, "Always Listening बंद है।")
                    return
                }

                when {
                    isWakeUnlockCommand(combined) -> {
                        awaitingCommandMode = false
                        commandSessionTimeoutJob?.cancel()
                        handleWakePhraseDetected()
                        scheduleNextListen(1800L)
                    }
                    awaitingCommandMode -> {
                        awaitingCommandMode = false
                        commandSessionTimeoutJob?.cancel()
                        val cleanCmd = WakeWordMatcher.extractCommandForPreset(best, activePreset)
                            .ifBlank { best.trim() }
                        if (cleanCmd.isNotBlank()) {
                            executeWakeCommand(cleanCmd)
                        } else {
                            hideOverlaySoon(800L)
                            publishStatus(
                                AartiWakeState.LISTENING_FOR_WAKE,
                                "आदेश सुनाई नहीं दिया। \"${activePreset.displayLabel}\" सुन रही हूँ।"
                            )
                            scheduleNextListen(1000L)
                        }
                    }
                    apiKeyStorage.isAlwaysListeningEnabled() -> {
                        val matchedLine = matches.firstOrNull { WakeWordMatcher.matchesWakePreset(it, activePreset) }
                        if (matchedLine != null) {
                            val postCmd = WakeWordMatcher.extractCommandForPreset(matchedLine, activePreset)
                            handleWakeActivated(matchedLine, postCmd, activePreset)
                        } else {
                            scheduleNextListen(1200L)
                        }
                    }
                    else -> scheduleNextListen(1600L)
                }
            }

            override fun onPartialResults(partialResults: android.os.Bundle?) {
                if (isServiceDestroyed || sessionId != recognitionSessionId.get() || sessionHandled.get()) return
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    armSessionWatchdog(sessionId, COMMAND_SESSION_WATCHDOG_MS)
                }
                if (isWakeUnlockCommand(partial) && sessionHandled.compareAndSet(false, true)) {
                    cancelSessionWatchdog()
                    isListeningActive = false
                    awaitingCommandMode = false
                    commandSessionTimeoutJob?.cancel()
                    stopRecognizer()
                    handleWakePhraseDetected()
                    scheduleNextListen(1800L)
                }
            }

            override fun onEvent(eventType: Int, params: android.os.Bundle?) {}
        }
    }

    private fun startWakeListeningCycle() {
        try {
            stopRecognizer()
            if (isServiceDestroyed || !shouldKeepListeningNow()) return
            if (!SpeechRecognizer.isRecognitionAvailable(this) || isForegroundAudioBusy || _isServiceSpeaking) {
                val retryMs = if (isForegroundAudioBusy || _isServiceSpeaking) 1200L else 4000L
                scheduleNextListen(retryMs)
                return
            }

            val sessionId = recognitionSessionId.incrementAndGet()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
            speechRecognizer = recognizer
            isListeningActive = true

            val preset = currentWakePreset()
            if (awaitingCommandMode) {
                publishStatus(
                    AartiWakeState.LISTENING_FOR_COMMAND,
                    "आदेश सुन रही हूँ — कृपया हिंदी में बोलें..."
                )
            } else {
                publishStatus(
                    AartiWakeState.LISTENING_FOR_WAKE,
                    "माइक्रोफ़ोन सक्रिय है • \"${preset.displayLabel}\" सुन रही हूँ"
                )
            }

            recognizer.setRecognitionListener(createRecognitionListener(sessionId))

            val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                putExtra("android.speech.extra.EXTRA_ADDITIONAL_LANGUAGES", arrayOf("hi-IN", "en-IN"))
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 850L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 550L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 250L)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            }
            val watchdogMs = if (awaitingCommandMode) COMMAND_SESSION_WATCHDOG_MS else WAKE_SESSION_WATCHDOG_MS
            armSessionWatchdog(sessionId, watchdogMs)
            recognizer.startListening(recognizerIntent)
        } catch (_: Exception) {
            stopRecognizer()
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            val isScreenOn = pm?.isInteractive ?: true
            restartDelayMs = WakeWordMatcher.computeAdaptiveBackoffMs(
                isScreenOn = isScreenOn,
                previousDelayMs = restartDelayMs.coerceAtLeast(2500L)
            )
            scheduleNextListen(restartDelayMs)
        }
    }

    private fun handleWakeActivated(
        matchedPhrase: String,
        postWakeCommand: String,
        preset: WakeWordPreset
    ) {
        if (isServiceDestroyed) return
        val nowMs = SystemClock.elapsedRealtime()
        val fingerprint = "${matchedPhrase.trim().lowercase()}|${postWakeCommand.trim().lowercase()}"
        if (fingerprint == lastWakeFingerprint && (nowMs - lastWakeTimestampMs) in 0L until DUPLICATE_WINDOW_MS) {
            scheduleNextListen(1500L)
            return
        }
        lastWakeFingerprint = fingerprint
        lastWakeTimestampMs = nowMs

        // 1. Legacy & in-app broadcast notification
        val wakeBroadcast = Intent(ACTION_HEY_AARTI_TRIGGERED).apply {
            setPackage(packageName)
            putExtra(EXTRA_CAPTURED_COMMAND, postWakeCommand)
        }
        sendBroadcast(wakeBroadcast)

        // 2. Wake screen gently if asleep while powered on
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        try {
            @Suppress("DEPRECATION")
            val wakeLock = pm?.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "$packageName:HeyAartiWake"
            )
            wakeLock?.acquire(3000L)
        } catch (_: Exception) {}

        // 3. If app is currently open & foreground UI handler handles broadcast directly when in-app,
        // wait: ONLY execute inside Service if DG AI is backgrounded or locked so we never double-speak!
        if (isAppInForeground) {
            if (postWakeCommand.isBlank()) {
                publishStatus(
                    AartiWakeState.LISTENING_FOR_WAKE,
                    "\"${preset.displayLabel}\" पहचाना गया (DG AI सक्रिय है)",
                    lastHeard = matchedPhrase
                )
            } else {
                publishStatus(
                    AartiWakeState.PROCESSING_COMMAND,
                    "आदेश DG AI ऐप को भेजा गया: $postWakeCommand",
                    lastHeard = postWakeCommand
                )
            }
            scheduleNextListen(2200L)
            return
        }

        if (postWakeCommand.isNotBlank()) {
            executeWakeCommand(postWakeCommand)
        } else {
            // Stage 2 follow-up: greet softly in Hindi, then open command listening window
            awaitingCommandMode = true
            val ack = "जी, बोलिए!"
            showOverlay("आरती सुन रही है...", "अपना आदेश हिंदी में बोलें")
            publishStatus(
                AartiWakeState.SPEAKING_RESPONSE,
                ack,
                lastHeard = matchedPhrase,
                lastReply = ack
            )
            speakHindiAndThen(ack) {
                if (!shouldKeepListeningNow()) return@speakHindiAndThen
                commandSessionTimeoutJob?.cancel()
                commandSessionTimeoutJob = serviceScope.launch {
                    delay(10000L)
                    if (awaitingCommandMode) {
                        awaitingCommandMode = false
                        stopRecognizer()
                        hideOverlaySoon(400L)
                        publishStatus(
                            AartiWakeState.LISTENING_FOR_WAKE,
                            "समय समाप्त • \"${currentWakePreset().displayLabel}\" सुन रही हूँ"
                        )
                        scheduleNextListen(800L)
                    }
                }
                scheduleNextListen(250L)
            }
        }
    }

    internal fun executeWakeCommand(commandText: String) {
        if (isServiceDestroyed) return
        val clean = commandText.trim()
        if (clean.isBlank()) {
            scheduleNextListen(900L)
            return
        }

        val normalized = clean.lowercase()
        val nowMs = SystemClock.elapsedRealtime()
        if (normalized == lastCommandNormalized && (nowMs - lastCommandTimestampMs) in 0L until DUPLICATE_WINDOW_MS) {
            return
        }
        lastCommandNormalized = normalized
        lastCommandTimestampMs = nowMs
        activeCommandJob?.cancel()
        val cmdReqId = activeCommandRequestId.incrementAndGet()

        overlayHideJob?.cancel()
        showOverlay("आरती • आदेश मिल गया", clean)
        publishStatus(
            state = AartiWakeState.PROCESSING_COMMAND,
            hindiMessage = "आदेश समझ रही हूँ...",
            lastHeard = clean
        )

        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isLocked = km?.isKeyguardLocked == true
        val hasOverlay = LockScreenCapabilityDetector.canDrawOverlays(this)
        val hasAccessibility = AartiLockAccessibilityService.isServiceConnected.value
        val canLaunchFromBg = WakeWordMatcher.evaluateCanLaunchActivityFromBackground(
            isAppInForeground = isAppInForeground,
            hasOverlayPermission = hasOverlay,
            isAccessibilityConnected = hasAccessibility
        )

        val externalAppSpec = resolveExternalAppLaunchSpec(clean)
        if (externalAppSpec != null && isLocked) {
            val reply = "फ़ोन लॉक है। अनलॉक करने के बाद ${externalAppSpec.hindiName} खोलने के लिए ऊपर आए नोटिफिकेशन पर टैप करें।"
            postActionableAppNotification(externalAppSpec)
            deliverWakeReply(clean, reply)
            return
        }

        if (externalAppSpec != null && !canLaunchFromBg) {
            val reply = "दूसरी ऐप्स के ऊपर से सीधे ${externalAppSpec.hindiName} खोलने के लिए 'Display over other apps' अनुमति दें, या नोटिफिकेशन पर टैप करें।"
            postActionableAppNotification(externalAppSpec)
            deliverWakeReply(clean, reply)
            return
        }

        // Execute verified local IntentController action first
        val result = intentController.processIntent(
            rawCommand = clean,
            onNavigateBack = { launchDgAiMain() },
            isOwnerAuthorized = apiKeyStorage.isOwnerDirectAccess()
        )

        when (result) {
            is ControllerIntentResult.SpokenSuccess -> {
                val reply = when (result.toolId) {
                    "VOICE_WAKE_UNLOCK" -> {
                        handleWakePhraseDetected()
                        "फ़ोन की स्क्रीन जगाई जा रही है।"
                    }
                    "WALLPAPER_CHANGE_NOW" -> {
                        val updated = storage.triggerWallpaperChangeNow()
                        val wp = com.example.wallpaper.DgAiWallpaperCatalog.getWallpaper(updated.currentWallpaperId)
                        "वॉलपेपर बदलकर ${wp.name} कर दिया गया है।"
                    }
                    "OPEN_WALLPAPER_PREVIEW" -> {
                        if (canLaunchFromBg && !isLocked) launchDgAiMain()
                        "वॉलपेपर प्रीव्यू तैयार है।"
                    }
                    else -> result.response
                }
                deliverWakeReply(clean, reply)
            }
            is ControllerIntentResult.BlockedByGuard -> {
                deliverWakeReply(clean, result.reason)
            }
            is ControllerIntentResult.ConfirmationRequired -> {
                postOpenDgAiNotification(result.title, result.description)
                deliverWakeReply(clean, "पुष्टि के लिए ऊपर आए DG AI नोटिफिकेशन पर टैप करें।")
            }
            is ControllerIntentResult.UnhandledIntent -> {
                activeCommandJob = serviceScope.launch {
                    val customKey = apiKeyStorage.getApiKey()
                    val aiReply = withContext(Dispatchers.IO) {
                        withTimeoutOrNull(15_000L) {
                            aiStudioService.askAssistantFastHindi(
                                userQuery = clean,
                                customApiKey = customKey
                            )
                        }
                    }?.getOrNull()?.takeIf { it.isNotBlank() }
                        ?: geminiService.getLocalAssistantReply(
                            query = clean,
                            hindiOnly = true
                        )
                    if (cmdReqId != activeCommandRequestId.get() || isServiceDestroyed) return@launch
                    deliverWakeReply(clean, aiReply)
                }
            }
        }
    }

    private fun deliverWakeReply(heard: String, reply: String) {
        sendBroadcast(
            Intent(ACTION_WAKE_SYNC_TRANSCRIPT).apply {
                setPackage(packageName)
                putExtra(EXTRA_HEARD_TEXT, heard)
                putExtra(EXTRA_REPLY_TEXT, reply)
            }
        )
        showOverlay("आरती कहती हैं:", reply)
        publishStatus(
            state = AartiWakeState.SPEAKING_RESPONSE,
            hindiMessage = reply,
            lastHeard = heard,
            lastReply = reply
        )
        speakHindiAndThen(reply) {
            hideOverlaySoon(2800L)
            if (shouldKeepListeningNow()) {
                val preset = currentWakePreset()
                publishStatus(
                    state = AartiWakeState.LISTENING_FOR_WAKE,
                    hindiMessage = "माइक्रोफ़ोन सक्रिय है • \"${preset.displayLabel}\" सुन रही हूँ",
                    lastHeard = heard,
                    lastReply = reply
                )
                scheduleNextListen(750L)
            }
        }
    }

    private fun speakHindiAndThen(text: String, onDone: () -> Unit) {
        if (isServiceDestroyed) return
        val manager = ttsManager
        if (manager == null) {
            onDone()
            return
        }
        stopRecognizer()
        _isServiceSpeaking = true
        speechWaitFallbackJob?.cancel()

        val femalePersona = voiceManager.getSoftFemaleHindiPersona(apiKeyStorage.getPreferredVoiceId())
        val pitch = apiKeyStorage.getVoicePitch().coerceIn(0.95f, 1.15f)
        val speed = apiKeyStorage.getVoiceSpeed().coerceIn(0.84f, 1.12f)
        val volume = apiKeyStorage.getVoiceVolume().coerceIn(0.35f, 1.0f)
        val emotion = VoiceEmotion.fromId(apiKeyStorage.getVoiceEmotionId())

        var completed = false
        val completeOnce = {
            if (!completed) {
                completed = true
                _isServiceSpeaking = false
                speechWaitFallbackJob?.cancel()
                if (!isServiceDestroyed) {
                    mainHandler.post(onDone)
                }
            }
        }

        manager.onSpeechFinishedListener = { completeOnce() }
        val strictLabMode = apiKeyStorage.isLabModeEnabled()
        manager.speakWithNeuralPreference(
            text = text,
            persona = femalePersona,
            emotion = emotion,
            languageMode = SpeechLanguageMode.HINDI,
            preferNeuralCloud = apiKeyStorage.isOnlineNeuralVoicePreferred() || strictLabMode,
            isOnline = networkHelper.isOnline(),
            pitch = (pitch * femalePersona.pitch).coerceIn(0.95f, 1.16f),
            speechRate = (speed * femalePersona.speechRate).coerceIn(0.82f, 1.14f),
            volume = volume,
            allowOfflineFallback = !strictLabMode,
            strictLabMode = strictLabMode
        )

        val minWaitMs = ((text.length * 120L) + 10_000L).coerceIn(5_000L, 32_000L)
        speechWaitFallbackJob = serviceScope.launch {
            var elapsedMs = 0L
            delay(minWaitMs)
            elapsedMs += minWaitMs
            while (!completed &&
                (manager.isPlaying.value || manager.isSynthesizingNeural.value) &&
                elapsedMs < 65_000L
            ) {
                delay(300L)
                elapsedMs += 300L
            }
            completeOnce()
        }
    }

    internal data class ExternalAppSpec(
        val toolId: String,
        val hindiName: String,
        val intent: Intent
    )

    private fun resolveExternalAppLaunchSpec(command: String): ExternalAppSpec? {
        val lower = command.lowercase()
        val pm = packageManager
        fun packageOrWebSpec(toolId: String, hindiName: String, pkg: String, url: String): ExternalAppSpec {
            val launch = try {
                pm.getLaunchIntentForPackage(pkg)?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            } catch (_: Exception) {
                null
            } ?: Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            return ExternalAppSpec(toolId, hindiName, launch)
        }

        return when {
            lower.contains("youtube") || lower.contains("यूट्यूब") ->
                packageOrWebSpec("YOUTUBE", "यूट्यूब", "com.google.android.youtube", "https://www.youtube.com")
            lower.contains("whatsapp") || lower.contains("व्हाट्सएप") || lower.contains("व्हाट्सऐप") ||
                Regex("\\bwa\\b").containsMatchIn(lower) ->
                packageOrWebSpec("WHATSAPP", "व्हाट्सएप", "com.whatsapp", "https://web.whatsapp.com")
            lower.contains("instagram") || lower.contains("insta") || lower.contains("इंस्टाग्राम") ->
                packageOrWebSpec("INSTAGRAM", "इंस्टाग्राम", "com.instagram.android", "https://www.instagram.com")
            lower.contains("chrome") || lower.contains("क्रोम") ->
                packageOrWebSpec("CHROME", "गूगल क्रोम", "com.android.chrome", "https://www.google.com")
            lower.contains("facebook") || lower.contains("फेसबुक") || lower.contains("fb ") ->
                packageOrWebSpec("FACEBOOK", "फ़ेसबुक", "com.facebook.katana", "https://www.facebook.com")
            lower.contains("telegram") || lower.contains("टेलीग्राम") ->
                packageOrWebSpec("TELEGRAM", "टेलीग्राम", "org.telegram.messenger", "https://web.telegram.org")
            lower.contains("gmail") || lower.contains("जीमेल") ->
                packageOrWebSpec("GMAIL", "जीमेल", "com.google.android.gm", "https://mail.google.com")
            lower.contains("play store") || lower.contains("प्ले स्टोर") ->
                packageOrWebSpec("PLAY_STORE", "प्ले स्टोर", "com.android.vending", "https://play.google.com")
            lower.contains("camera") || lower.contains("कैमरा") ->
                ExternalAppSpec("CAMERA", "कैमरा", Intent(MediaStore.ACTION_IMAGE_CAPTURE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            lower.contains("setting") || lower.contains("सेटिंग") ->
                ExternalAppSpec("SETTINGS", "सेटिंग्स", Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            lower.contains("browser") || lower.contains("ब्राउज़र") || lower.contains("google kholo") || lower.contains("गूगल खोलो") ->
                ExternalAppSpec("WEB_BROWSER", "ब्राउज़र", Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            else -> null
        }
    }

    private fun handleWakePhraseDetected() {
        val config = storage.loadConfig()
        if (!config.voiceLockAutomationEnabled || !config.wakeScreenByVoiceEnabled) return

        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        try {
            @Suppress("DEPRECATION")
            val wakeLock = pm?.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "$packageName:AartiVoiceWake"
            )
            wakeLock?.acquire(4000L)
        } catch (_: Exception) {}

        if (config.openDgAiAfterUnlockEnabled) {
            storage.setPendingOpenDgAiAfterUnlock(true)
        }

        val wakeIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_VOICE_WAKE_TRIGGERED, true)
        }
        try {
            startActivity(wakeIntent)
        } catch (_: Exception) {}

        if (config.swipeAutomationEnabled) {
            mainHandler.postDelayed({
                AartiLockAccessibilityService.dispatchSwipeUpIfAvailable()
            }, 450L)
        }
    }

    private fun launchDgAiAfterUnlock() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_POST_UNLOCK_OPEN_DGAI, true)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {}
    }

    private fun launchDgAiMain() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {}
    }

    private fun showOverlay(title: String, subtitle: String) {
        mainHandler.post {
            overlayManager?.showOrUpdate(title, subtitle)
        }
    }

    private fun hideOverlaySoon(delayMs: Long) {
        overlayHideJob?.cancel()
        overlayHideJob = serviceScope.launch {
            delay(delayMs)
            overlayManager?.hide()
        }
    }

    private fun refreshEnvironmentStatus(preferredState: AartiWakeState? = null) {
        val prev = _statusInfo.value
        publishStatus(
            state = preferredState ?: prev.state,
            hindiMessage = prev.hindiMessage,
            lastHeard = prev.lastHeardText,
            lastReply = prev.lastReplyText
        )
    }

    private fun publishStatus(
        state: AartiWakeState,
        hindiMessage: String,
        lastHeard: String = _statusInfo.value.lastHeardText,
        lastReply: String = _statusInfo.value.lastReplyText
    ) {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val info = AartiWakeStatusInfo(
            state = state,
            hindiMessage = hindiMessage,
            lastHeardText = lastHeard,
            lastReplyText = lastReply,
            isOverlayEnabled = LockScreenCapabilityDetector.canDrawOverlays(this),
            isBatteryUnrestricted = LockScreenCapabilityDetector.isIgnoringBatteryOptimizations(this),
            isSpeechServiceReady = SpeechRecognizer.isRecognitionAvailable(this),
            activeWakeWord = currentWakePreset(),
            isScreenLockedNow = km?.isKeyguardLocked == true
        )
        _statusInfo.value = info
    }

    private fun stopRecognizer() {
        recognitionSessionId.incrementAndGet()
        cancelSessionWatchdog()
        try {
            speechRecognizer?.setRecognitionListener(null)
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
            isListeningActive = false
        }
    }

    private fun postActionableAppNotification(spec: ExternalAppSpec) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val pi = PendingIntent.getActivity(
                this,
                305,
                spec.intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notif = NotificationCompat.Builder(this, ACTION_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("आरती • ${spec.hindiName} खोलने के लिए टैप करें")
                .setContentText("बैकग्राउंड सुरक्षा के कारण सीधे लॉन्च के लिए Overlay अनुमति दें या यहाँ टैप करें।")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            nm.notify(ACTION_NOTIFICATION_ID, notif)
        } catch (_: Exception) {}
    }

    private fun postOpenDgAiNotification(title: String, text: String) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val pi = PendingIntent.getActivity(
                this,
                306,
                Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notif = NotificationCompat.Builder(this, ACTION_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("आरती • $title")
                .setContentText(text)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            nm.notify(ACTION_NOTIFICATION_ID, notif)
        } catch (_: Exception) {}
    }

    private fun updateOngoingNotification(text: String, showRetry: Boolean) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            nm.notify(NOTIFICATION_ID, buildOngoingNotification(text, showRetry))
        } catch (_: Exception) {}
    }

    private fun buildOngoingNotification(text: String, showRetry: Boolean): Notification {
        val stopIntent = PendingIntent.getService(
            this,
            102,
            Intent(this, AartiVoiceWakeService::class.java).setAction(ACTION_DISABLE_ALWAYS_LISTENING),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("DG AI • आरती माइक्रोफ़ोन गोपनीयता सूचना")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setSmallIcon(R.mipmap.ic_launcher)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .addAction(0, "बंद करें (Stop Mic)", stopIntent)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    101,
                    Intent(this, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
        if (showRetry) {
            val retryIntent = PendingIntent.getService(
                this,
                103,
                Intent(this, AartiVoiceWakeService::class.java).setAction(ACTION_RETRY_LISTENING),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            builder.addAction(0, "पुनः प्रयास (Retry)", retryIntent)
        }
        return builder.build()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            val privacyChannel = NotificationChannel(
                CHANNEL_ID,
                "Aarti Voice & Privacy Listener",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Battery-efficient listener with explicit microphone privacy indicator."
            }
            val actionChannel = NotificationChannel(
                ACTION_CHANNEL_ID,
                "Aarti Voice Command Actions",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Quick action prompts when voice commands need confirmation or screen unlock."
            }
            nm?.createNotificationChannel(privacyChannel)
            nm?.createNotificationChannel(actionChannel)
        }
    }

    override fun onDestroy() {
        isServiceDestroyed = true
        hasPendingListenCallback = false
        if (activeInstanceRef?.get() === this) {
            activeInstanceRef = null
        }
        _isRunning.value = false
        _isAlwaysListeningActive.value = false
        _isServiceSpeaking = false
        mainHandler.removeCallbacks(listenRunnable)
        cancelSessionWatchdog()
        activeCommandRequestId.incrementAndGet()
        activeCommandJob?.cancel()
        commandSessionTimeoutJob?.cancel()
        overlayHideJob?.cancel()
        speechWaitFallbackJob?.cancel()
        overlayManager?.hide()
        if (proactiveEngineInitialized) {
            proactiveEngine.shutdown()
        }
        ttsManager?.shutdown()
        serviceScope.cancel()
        stopRecognizer()
        try {
            unregisterReceiver(screenAndPowerReceiver)
        } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "dg_ai_voice_wake_channel"
        private const val ACTION_CHANNEL_ID = "dg_ai_voice_action_channel"
        private const val NOTIFICATION_ID = 4041
        private const val ACTION_NOTIFICATION_ID = 4042
        internal const val WAKE_SESSION_WATCHDOG_MS = 18_000L
        internal const val COMMAND_SESSION_WATCHDOG_MS = 14_000L
        internal const val END_OF_SPEECH_GRACE_MS = 6_500L
        private const val DUPLICATE_WINDOW_MS = 2_000L
        const val ACTION_STOP = "com.example.lockscreen.STOP_VOICE_WAKE"
        const val ACTION_RETRY_LISTENING = "com.example.lockscreen.RETRY_VOICE_WAKE"
        const val ACTION_RESUME_LISTENING = "com.example.lockscreen.RESUME_VOICE_WAKE"
        const val ACTION_DISABLE_ALWAYS_LISTENING = "com.example.lockscreen.DISABLE_ALWAYS_LISTENING"
        const val ACTION_HEY_AARTI_TRIGGERED = "com.example.lockscreen.HEY_AARTI_TRIGGERED"
        const val ACTION_ALWAYS_LISTENING_STOPPED = "com.example.lockscreen.ALWAYS_LISTENING_STOPPED"
        const val ACTION_WAKE_SYNC_TRANSCRIPT = "com.example.lockscreen.WAKE_SYNC_TRANSCRIPT"
        const val EXTRA_CAPTURED_COMMAND = "extra_captured_command"
        const val EXTRA_HEARD_TEXT = "extra_heard_text"
        const val EXTRA_REPLY_TEXT = "extra_reply_text"
        const val EXTRA_VOICE_WAKE_TRIGGERED = "extra_voice_wake_triggered"
        const val EXTRA_POST_UNLOCK_OPEN_DGAI = "extra_post_unlock_open_dgai"

        @Volatile
        private var activeInstanceRef: WeakReference<AartiVoiceWakeService>? = null

        @Volatile
        private var isForegroundAudioBusy: Boolean = false

        @Volatile
        private var isAppInForeground: Boolean = false

        @Volatile
        private var _isServiceSpeaking: Boolean = false

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _isAlwaysListeningActive = MutableStateFlow(false)
        val isAlwaysListeningActive: StateFlow<Boolean> = _isAlwaysListeningActive.asStateFlow()

        private val _statusInfo = MutableStateFlow(AartiWakeStatusInfo())
        val statusInfo: StateFlow<AartiWakeStatusInfo> = _statusInfo.asStateFlow()

        fun setForegroundAudioBusy(busy: Boolean) {
            val wasBusy = isForegroundAudioBusy
            isForegroundAudioBusy = busy
            if (wasBusy && !busy) {
                activeInstanceRef?.get()?.nudgeResumeFromAudioRelease()
            }
        }

        fun setAppInForeground(inForeground: Boolean) {
            isAppInForeground = inForeground
        }

        fun isHeyAartiWakePhrase(raw: String): Boolean {
            return WakeWordMatcher.matchesWakePreset(raw, WakeWordPreset.AARTI_ONLY)
        }

        fun extractPostWakeCommand(raw: String): String {
            return WakeWordMatcher.extractCommandForPreset(raw, WakeWordPreset.AARTI_ONLY)
        }

        fun isWakeUnlockCommand(raw: String): Boolean {
            val lower = raw.trim().lowercase()
            return lower.contains("mobile on karo") ||
                lower.contains("phone on karo") ||
                lower.contains("screen on karo") ||
                lower.contains("unlock phone") ||
                lower.contains("मोबाइल ऑन करो") ||
                lower.contains("फोन ऑन करो") ||
                (lower.contains("aarti") && lower.contains("mobile on"))
        }

        fun syncServiceState(context: Context): Boolean {
            val config = SmartLockWallpaperStorage(context).loadConfig()
            val apiStorage = ApiKeyStorage(context)
            val alwaysListening = apiStorage.isAlwaysListeningEnabled()
            val preset = WakeWordPreset.fromId(apiStorage.getSelectedWakeWordId())
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            val shouldRun = hasMic && (
                alwaysListening || (config.voiceLockAutomationEnabled && config.wakeScreenByVoiceEnabled)
                )

            _isAlwaysListeningActive.value = alwaysListening && hasMic

            if (!hasMic && alwaysListening) {
                _statusInfo.value = AartiWakeStatusInfo(
                    state = AartiWakeState.ERROR_MIC_PERMISSION,
                    hindiMessage = "माइक्रोफ़ोन अनुमति न मिलने के कारण Always Listening रुका है।",
                    isOverlayEnabled = LockScreenCapabilityDetector.canDrawOverlays(context),
                    isBatteryUnrestricted = LockScreenCapabilityDetector.isIgnoringBatteryOptimizations(context),
                    isSpeechServiceReady = SpeechRecognizer.isRecognitionAvailable(context),
                    activeWakeWord = preset
                )
            }

            if (shouldRun) {
                val intent = Intent(context, AartiVoiceWakeService::class.java)
                return try {
                    ContextCompat.startForegroundService(context, intent)
                    true
                } catch (e: Exception) {
                    _statusInfo.value = AartiWakeStatusInfo(
                        state = AartiWakeState.ERROR_SERVICE_START_BLOCKED,
                        hindiMessage = "Android ने बैकग्राउंड माइक्रोफ़ोन सेवा शुरू करने की अनुमति रोकी। DG AI खोलकर फिर शुरू करें।",
                        isOverlayEnabled = LockScreenCapabilityDetector.canDrawOverlays(context),
                        isBatteryUnrestricted = LockScreenCapabilityDetector.isIgnoringBatteryOptimizations(context),
                        isSpeechServiceReady = SpeechRecognizer.isRecognitionAvailable(context),
                        activeWakeWord = preset
                    )
                    false
                }
            } else {
                if (!(!hasMic && alwaysListening)) {
                    _statusInfo.value = AartiWakeStatusInfo(
                        state = AartiWakeState.STOPPED,
                        hindiMessage = "Always Listening बंद है।",
                        isOverlayEnabled = LockScreenCapabilityDetector.canDrawOverlays(context),
                        isBatteryUnrestricted = LockScreenCapabilityDetector.isIgnoringBatteryOptimizations(context),
                        isSpeechServiceReady = SpeechRecognizer.isRecognitionAvailable(context),
                        activeWakeWord = preset
                    )
                }
                val stopIntent = Intent(context, AartiVoiceWakeService::class.java).apply {
                    action = ACTION_STOP
                }
                try {
                    context.stopService(stopIntent)
                } catch (_: Exception) {}
                return true
            }
        }
    }
}
