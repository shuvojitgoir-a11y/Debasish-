package com.example

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ApiKeyStorage
import com.example.lockscreen.AartiVoiceWakeService
import com.example.ui.MainViewModel
import com.example.ui.Screen
import com.example.ui.components.ApiKeyDialog
import com.example.ui.screens.AcademiesHubScreen
import com.example.ui.screens.ActionsDirectoryScreen
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.AppWebBuilderScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CountryDocsAcademyScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DocumentAssistantScreen
import com.example.ui.screens.FingerprintWallpaperPreviewScreen
import com.example.ui.screens.GestureParticleStudioScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ImageGenerationScreen
import com.example.ui.screens.MenuScreen
import com.example.ui.screens.PermissionsViewerScreen
import com.example.ui.screens.PhoneGuardScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SecurityLogsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SmartLifePlannerScreen
import com.example.ui.screens.SubscriptionPlansScreen
import com.example.ui.screens.TestingSuiteScreen
import com.example.ui.screens.UsageCreditsScreen
import com.example.ui.screens.VideoGenerationScreen
import com.example.ui.screens.VoiceGenerationScreen
import com.example.ui.screens.VoiceTestingScreen
import com.example.ui.screens.YouTubeAutomationScreen
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SurfaceDark
import com.example.util.GoogleAuthManager
import com.example.util.GoogleAuthManager.authStateFlow
import com.example.util.configureAppCheck
import com.google.firebase.auth.FirebaseAuth

class MainActivity : FragmentActivity() {

    internal var externalWakeEventSequence by mutableStateOf(0)
        private set
    internal var latestWakeTriggered by mutableStateOf(false)
        private set
    internal var latestPostUnlockOpen by mutableStateOf(false)
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        captureWakeIntent(intent)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MainAppRoot(activity = this)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureWakeIntent(intent)
    }

    private fun captureWakeIntent(intent: Intent?) {
        if (intent == null) return
        val wakeTriggered = intent.getBooleanExtra(AartiVoiceWakeService.EXTRA_VOICE_WAKE_TRIGGERED, false)
        val postUnlockOpen = intent.getBooleanExtra(AartiVoiceWakeService.EXTRA_POST_UNLOCK_OPEN_DGAI, false)
        if (wakeTriggered || postUnlockOpen) {
            latestWakeTriggered = wakeTriggered
            latestPostUnlockOpen = postUnlockOpen
            externalWakeEventSequence++
            intent.removeExtra(AartiVoiceWakeService.EXTRA_VOICE_WAKE_TRIGGERED)
            intent.removeExtra(AartiVoiceWakeService.EXTRA_POST_UNLOCK_OPEN_DGAI)
        }
    }

    fun consumeExternalWakeFlags() {
        latestWakeTriggered = false
        latestPostUnlockOpen = false
    }

    fun applyLockScreenMode(enabled: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(enabled)
            setTurnScreenOn(enabled)
        } else {
            @Suppress("DEPRECATION")
            if (enabled) {
                window.addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                )
            } else {
                window.clearFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                )
            }
        }
    }
}

@Composable
fun MainAppRoot(activity: MainActivity? = null) {
    val context = LocalContext.current
    val apiKeyStorage = remember(context) { ApiKeyStorage(context) }
    var isOwnerDirectAccess by remember { mutableStateOf(apiKeyStorage.isOwnerDirectAccess()) }

    val auth = remember { FirebaseAuth.getInstance() }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val signedInUser = currentUser
    if (signedInUser != null) {
        key(signedInUser.uid) {
            val userViewModel: MainViewModel = viewModel(key = "vm_${signedInUser.uid}")
            LaunchedEffect(signedInUser.uid) {
                userViewModel.attachCloudSession(signedInUser)
            }
            MainApp(
                activity = activity,
                viewModel = userViewModel,
                onExitOwnerMode = {
                    apiKeyStorage.setOwnerDirectAccess(false)
                    isOwnerDirectAccess = false
                }
            )
        }
    } else if (isOwnerDirectAccess) {
        key(ApiKeyStorage.OWNER_UID) {
            val ownerViewModel: MainViewModel = viewModel(key = "vm_${ApiKeyStorage.OWNER_UID}")
            LaunchedEffect(Unit) {
                ownerViewModel.attachOwnerDirectSession()
            }
            MainApp(
                activity = activity,
                viewModel = ownerViewModel,
                onExitOwnerMode = {
                    apiKeyStorage.setOwnerDirectAccess(false)
                    isOwnerDirectAccess = false
                }
            )
        }
    } else {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = DeepSpace,
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            AuthScreen(
                onAuthSuccess = { /* authStateFlow triggers recomposition to MainApp */ },
                onOwnerDirectAccess = {
                    apiKeyStorage.setOwnerDirectAccess(true)
                    isOwnerDirectAccess = true
                },
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Composable
fun MainApp(
    activity: MainActivity? = null,
    viewModel: MainViewModel = viewModel(),
    onExitOwnerMode: () -> Unit = {}
) {
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val authScope = rememberCoroutineScope()

    // Assistant Master Controls
    val isAssistantEnabled by viewModel.isAssistantEnabled.collectAsStateWithLifecycle()
    val isLockScreenEnabled by viewModel.isLockScreenEnabled.collectAsStateWithLifecycle()
    val assistantState by viewModel.assistantState.collectAsStateWithLifecycle()
    val userSpokenText by viewModel.userSpokenText.collectAsStateWithLifecycle()
    val assistantResponseText by viewModel.assistantResponseText.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val rmsVolume by viewModel.rmsVolume.collectAsStateWithLifecycle()
    val livePartialText by viewModel.livePartialText.collectAsStateWithLifecycle()
    val assistantError by viewModel.assistantError.collectAsStateWithLifecycle()
    val textCommandInput by viewModel.textCommandInput.collectAsStateWithLifecycle()
    val isAudioPlaying by viewModel.isAudioPlaying.collectAsStateWithLifecycle()
    val speechAmplitude by viewModel.speechAmplitude.collectAsStateWithLifecycle()
    val attachedPhotoBitmap by viewModel.attachedPhotoBitmap.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Notification & Always-Listening Wake Receivers
    DisposableEffect(context) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: android.content.Context?, intent: android.content.Intent?) {
                when (intent?.action) {
                    com.example.util.AartiNotificationListenerService.ACTION_NEW_MESSAGE -> {
                        val app = intent.getStringExtra(com.example.util.AartiNotificationListenerService.EXTRA_APP_NAME) ?: ""
                        val sender = intent.getStringExtra(com.example.util.AartiNotificationListenerService.EXTRA_SENDER_NAME) ?: ""
                        val text = intent.getStringExtra(com.example.util.AartiNotificationListenerService.EXTRA_MESSAGE_TEXT) ?: ""
                        viewModel.onNotificationMessageReceived(app, sender, text)
                    }
                    AartiVoiceWakeService.ACTION_HEY_AARTI_TRIGGERED -> {
                        val cmd = intent.getStringExtra(AartiVoiceWakeService.EXTRA_CAPTURED_COMMAND) ?: ""
                        viewModel.onHeyAartiWakeBroadcast(cmd)
                    }
                    AartiVoiceWakeService.ACTION_ALWAYS_LISTENING_STOPPED -> {
                        viewModel.syncAlwaysListeningStoppedFromService()
                    }
                    AartiVoiceWakeService.ACTION_WAKE_SYNC_TRANSCRIPT -> {
                        val heard = intent.getStringExtra(AartiVoiceWakeService.EXTRA_HEARD_TEXT) ?: ""
                        val reply = intent.getStringExtra(AartiVoiceWakeService.EXTRA_REPLY_TEXT) ?: ""
                        viewModel.onWakeTranscriptSynced(heard, reply)
                    }
                }
            }
        }
        val filter = android.content.IntentFilter().apply {
            addAction(com.example.util.AartiNotificationListenerService.ACTION_NEW_MESSAGE)
            addAction(AartiVoiceWakeService.ACTION_HEY_AARTI_TRIGGERED)
            addAction(AartiVoiceWakeService.ACTION_ALWAYS_LISTENING_STOPPED)
            addAction(AartiVoiceWakeService.ACTION_WAKE_SYNC_TRANSCRIPT)
        }
        androidx.core.content.ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose {
            try {
                context.unregisterReceiver(receiver)
            } catch (_: Exception) {}
        }
    }

    // Apply lock screen preference dynamically to Activity
    LaunchedEffect(isLockScreenEnabled) {
        activity?.applyLockScreenMode(isLockScreenEnabled)
    }

    // Smart Voice Lock Screen & Dynamic Fingerprint Live Wallpaper State
    val fingerprintWallpaperConfig by viewModel.fingerprintWallpaperConfig.collectAsStateWithLifecycle()
    val lockCapabilityReport by viewModel.lockCapabilityReport.collectAsStateWithLifecycle()
    val voiceLockStatusMessage by viewModel.voiceLockStatusMessage.collectAsStateWithLifecycle()
    val pendingWakeUnlockTrigger by viewModel.pendingWakeUnlockTrigger.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    AartiVoiceWakeService.setAppInForeground(true)
                    viewModel.refreshLockCapabilities()
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    AartiVoiceWakeService.setAppInForeground(false)
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            AartiVoiceWakeService.setAppInForeground(false)
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(pendingWakeUnlockTrigger) {
        if (pendingWakeUnlockTrigger) {
            viewModel.consumePendingWakeUnlock(activity)
        }
    }

    val wakeSeq = activity?.externalWakeEventSequence ?: 0
    LaunchedEffect(wakeSeq) {
        if (wakeSeq > 0 && activity != null) {
            if (activity.latestWakeTriggered) {
                viewModel.runVoiceWakeUnlockFlow(activity)
            } else if (activity.latestPostUnlockOpen) {
                viewModel.navigateTo(Screen.Home)
            }
            activity.consumeExternalWakeFlags()
        }
    }

    // API Key & Backend Status State
    val isApiKeyConfigured by viewModel.isApiKeyConfigured.collectAsStateWithLifecycle()
    val showApiKeyDialog by viewModel.showApiKeyDialog.collectAsStateWithLifecycle()
    val currentApiKeyInput by viewModel.currentApiKeyInput.collectAsStateWithLifecycle()
    val backendStatusMessage by viewModel.backendStatusMessage.collectAsStateWithLifecycle()

    // Phone Guard & Modular Security State
    val securityLogs by viewModel.securityLogs.collectAsStateWithLifecycle()
    val isGuardEnabled by viewModel.isGuardEnabled.collectAsStateWithLifecycle()
    val isTouchGuardArmed by viewModel.isTouchGuardArmed.collectAsStateWithLifecycle()
    val isRedEdgeAlertActive by viewModel.isRedEdgeAlertActive.collectAsStateWithLifecycle()
    val blockedThreatsCount by viewModel.blockedThreatsCount.collectAsStateWithLifecycle()
    val guardSensitivity by viewModel.guardSensitivity.collectAsStateWithLifecycle()
    val lastGuardScanTime by viewModel.lastGuardScanTime.collectAsStateWithLifecycle()
    val isProactiveEnabled by viewModel.isProactiveEnabled.collectAsStateWithLifecycle()
    val proactiveInsight by viewModel.proactiveInsight.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val voiceSynthesisMode by viewModel.voiceSynthesisMode.collectAsStateWithLifecycle()
    val isFlashlightOn by viewModel.isFlashlightOn.collectAsStateWithLifecycle()
    val isSilentModeOn by viewModel.isSilentModeOn.collectAsStateWithLifecycle()

    // Speech Recognition State
    val voiceErrorCategory by viewModel.voiceErrorCategory.collectAsStateWithLifecycle()
    val isSoftVoicePrompt by viewModel.isSoftVoicePrompt.collectAsStateWithLifecycle()
    val speechStatusText by viewModel.speechStatusText.collectAsStateWithLifecycle()
    val voiceErrorMessage by viewModel.voiceErrorMessage.collectAsStateWithLifecycle()
    val isRecognitionAvailable = viewModel.isRecognitionAvailable

    // Smart Assistant Modes
    val activeMode by viewModel.activeMode.collectAsStateWithLifecycle()
    val availableModes by viewModel.availableModes.collectAsStateWithLifecycle()

    // Cloud Account, Usage Credits, Subscriptions & Studio History
    val isOwnerSession by viewModel.isOwnerSession.collectAsStateWithLifecycle()
    val cloudAccount by viewModel.cloudAccount.collectAsStateWithLifecycle()
    val googleUserName by viewModel.googleUserName.collectAsStateWithLifecycle()
    val googleUserEmail by viewModel.googleUserEmail.collectAsStateWithLifecycle()
    val voiceGenerations by viewModel.voiceGenerations.collectAsStateWithLifecycle()
    val videoGenerations by viewModel.videoGenerations.collectAsStateWithLifecycle()
    val imageGenerations by viewModel.imageGenerations.collectAsStateWithLifecycle()
    val creditTransactions by viewModel.creditTransactions.collectAsStateWithLifecycle()
    val youtubeInitialTab by viewModel.youtubeInitialTab.collectAsStateWithLifecycle()

    // AI Chat, Voice Gen, Image Gen, Video Gen & Subscription States
    val streamingChatText by viewModel.streamingChatText.collectAsStateWithLifecycle()
    val isChatStreaming by viewModel.isChatStreaming.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()

    val voicePrompt by viewModel.voicePrompt.collectAsStateWithLifecycle()
    val selectedPersona by viewModel.selectedPersona.collectAsStateWithLifecycle()
    val selectedTone by viewModel.selectedTone.collectAsStateWithLifecycle()
    val voicePitch by viewModel.voicePitch.collectAsStateWithLifecycle()
    val voiceSpeed by viewModel.voiceSpeed.collectAsStateWithLifecycle()
    val isGeneratingVoice by viewModel.isGeneratingVoice.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()
    val generatedScript by viewModel.generatedScript.collectAsStateWithLifecycle()

    val imagePrompt by viewModel.imagePrompt.collectAsStateWithLifecycle()
    val selectedImageRatio by viewModel.selectedImageRatio.collectAsStateWithLifecycle()
    val imageGenState by viewModel.imageGenState.collectAsStateWithLifecycle()

    val videoPrompt by viewModel.videoPrompt.collectAsStateWithLifecycle()
    val selectedStyle by viewModel.selectedStyle.collectAsStateWithLifecycle()
    val selectedRatio by viewModel.selectedRatio.collectAsStateWithLifecycle()
    val durationSeconds by viewModel.durationSeconds.collectAsStateWithLifecycle()
    val isGeneratingVideo by viewModel.isGeneratingVideo.collectAsStateWithLifecycle()
    val videoGenerationProgress by viewModel.videoGenerationProgress.collectAsStateWithLifecycle()
    val videoGenerationStage by viewModel.videoGenerationStage.collectAsStateWithLifecycle()
    val videoError by viewModel.videoError.collectAsStateWithLifecycle()
    val generatedVideo by viewModel.generatedVideo.collectAsStateWithLifecycle()
    val isVideoPlaying by viewModel.isVideoPlaying.collectAsStateWithLifecycle()
    val videoProgress by viewModel.videoProgress.collectAsStateWithLifecycle()

    val subscriptionProcessing by viewModel.subscriptionProcessing.collectAsStateWithLifecycle()
    val subscriptionStatusMessage by viewModel.subscriptionStatusMessage.collectAsStateWithLifecycle()
    val subscriptionError by viewModel.subscriptionError.collectAsStateWithLifecycle()

    val credentialManager = remember(context) { CredentialManager.create(context) }

    // User Profile & Device Telemetry
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val deviceDetail by viewModel.deviceDetail.collectAsStateWithLifecycle()
    val currentVoice by viewModel.currentVoice.collectAsStateWithLifecycle()

    // AI Task Execution, Mood Modes, Personal Space & Neon Lights States
    val activeExecutingTask by viewModel.activeExecutingTask.collectAsStateWithLifecycle()
    val isNeonLightsEnabled by viewModel.isNeonLightsEnabled.collectAsStateWithLifecycle()
    val activeMood by viewModel.activeMood.collectAsStateWithLifecycle()
    val journalEntries by viewModel.journalEntries.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val chatHistory by viewModel.chatHistory.collectAsStateWithLifecycle()

    // Global Academies, Country Docs, Builder, Document Assistant & Smart Life Planner
    val globalUserContext by viewModel.globalUserContext.collectAsStateWithLifecycle()
    val completedLearningKeys by viewModel.completedLearningKeys.collectAsStateWithLifecycle()
    val smartTasks by viewModel.smartTasks.collectAsStateWithLifecycle()
    val isAcademyGenerating by viewModel.isAcademyGenerating.collectAsStateWithLifecycle()
    val academyOutput by viewModel.academyOutput.collectAsStateWithLifecycle()
    val academyError by viewModel.academyError.collectAsStateWithLifecycle()
    val isDocsGenerating by viewModel.isDocsGenerating.collectAsStateWithLifecycle()
    val docsOutput by viewModel.docsOutput.collectAsStateWithLifecycle()
    val docsError by viewModel.docsError.collectAsStateWithLifecycle()
    val isBuilderGenerating by viewModel.isBuilderGenerating.collectAsStateWithLifecycle()
    val builderOutput by viewModel.builderOutput.collectAsStateWithLifecycle()
    val builderError by viewModel.builderError.collectAsStateWithLifecycle()
    val isDocAssistProcessing by viewModel.isDocAssistProcessing.collectAsStateWithLifecycle()
    val docAssistOutput by viewModel.docAssistOutput.collectAsStateWithLifecycle()
    val docAssistError by viewModel.docAssistError.collectAsStateWithLifecycle()
    val isLifePlanGenerating by viewModel.isLifePlanGenerating.collectAsStateWithLifecycle()
    val lifePlanOutput by viewModel.lifePlanOutput.collectAsStateWithLifecycle()
    val lifePlanError by viewModel.lifePlanError.collectAsStateWithLifecycle()

    // Aarti 3D Hand Gesture & Particle Animation Studio
    val gestureStudioMode by viewModel.gestureStudioMode.collectAsStateWithLifecycle()
    val gestureInitialType by viewModel.gestureInitialType.collectAsStateWithLifecycle()
    val gesturePerformanceMode by viewModel.gesturePerformanceMode.collectAsStateWithLifecycle()
    val isGestureControlVoiceActivated by viewModel.isGestureControlVoiceActivated.collectAsStateWithLifecycle()
    val gestureColorConfig by viewModel.gestureColorConfig.collectAsStateWithLifecycle()

    // Always-Listening, Persisted Hindi Voice Tuning & App Lock
    val isAlwaysListeningEnabled by viewModel.isAlwaysListeningEnabled.collectAsStateWithLifecycle()
    val wakeStatusInfo by viewModel.wakeStatusInfo.collectAsStateWithLifecycle()
    val selectedWakeWordId by viewModel.selectedWakeWordId.collectAsStateWithLifecycle()
    val pauseOnBatterySaver by viewModel.pauseOnBatterySaver.collectAsStateWithLifecycle()
    val assistantVoicePitch by viewModel.assistantVoicePitch.collectAsStateWithLifecycle()
    val assistantVoiceSpeed by viewModel.assistantVoiceSpeed.collectAsStateWithLifecycle()
    val voiceVolume by viewModel.voiceVolume.collectAsStateWithLifecycle()
    val voiceLanguageMode by viewModel.voiceLanguageMode.collectAsStateWithLifecycle()
    val selectedEmotion by viewModel.selectedEmotion.collectAsStateWithLifecycle()
    val useOnlineNeuralVoice by viewModel.useOnlineNeuralVoice.collectAsStateWithLifecycle()
    val isLabModeEnabled by viewModel.isLabModeEnabled.collectAsStateWithLifecycle()
    val voiceSessionTurnCount by viewModel.voiceSessionTurnCount.collectAsStateWithLifecycle()
    val voiceEngineLabel by viewModel.voiceEngineLabel.collectAsStateWithLifecycle()
    val isSynthesizingNeuralVoice by viewModel.isSynthesizingNeuralVoice.collectAsStateWithLifecycle()
    val neuralQuotaStatus by viewModel.neuralQuotaStatus.collectAsStateWithLifecycle()
    val neuralVoiceError by viewModel.neuralVoiceError.collectAsStateWithLifecycle()
    val isAppLockEnabled by viewModel.isAppLockEnabled.collectAsStateWithLifecycle()
    val isAppUnlocked by viewModel.isAppUnlocked.collectAsStateWithLifecycle()
    val hasAppPin by viewModel.hasAppPin.collectAsStateWithLifecycle()
    val appLockStatusError by viewModel.appLockStatusError.collectAsStateWithLifecycle()

    LaunchedEffect(isAlwaysListeningEnabled) {
        if (isAlwaysListeningEnabled) {
            AartiVoiceWakeService.syncServiceState(context)
        }
    }

    LaunchedEffect(isAppLockEnabled, isAppUnlocked) {
        if (isAppLockEnabled && !isAppUnlocked && activity != null) {
            viewModel.unlockAppWithBiometric(activity)
        }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(isTouchGuardArmed, isRedEdgeAlertActive) {
                if (isTouchGuardArmed && !isRedEdgeAlertActive) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.any { it.changedToDown() }) {
                                viewModel.triggerPhoneGuardTouchAlert()
                            }
                        }
                    }
                }
            },
        containerColor = DeepSpace,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                modifier = Modifier.fillMaxSize(),
                label = "screen_transition"
            ) { screen ->
            when (screen) {
                is Screen.Home -> {
                    HomeScreen(
                        isOnline = isOnline,
                        isApiKeyConfigured = isApiKeyConfigured,
                        isAssistantEnabled = isAssistantEnabled,
                        isLockScreenEnabled = isLockScreenEnabled,
                        isGuardEnabled = isGuardEnabled,
                        isProactiveEnabled = isProactiveEnabled,
                        proactiveInsight = proactiveInsight,
                        voiceSynthesisMode = voiceSynthesisMode,
                        onToggleVoiceSynthesisMode = { viewModel.setVoiceSynthesisMode(it) },
                        assistantState = assistantState,
                        userSpokenText = userSpokenText,
                        assistantResponseText = assistantResponseText,
                        isListening = isListening,
                        rmsVolume = rmsVolume,
                        livePartialText = livePartialText,
                        assistantError = assistantError,
                        textCommandInput = textCommandInput,
                        isPlayingAudio = isAudioPlaying,
                        speechAmplitude = speechAmplitude,
                        voiceErrorCategory = voiceErrorCategory,
                        isSoftVoicePrompt = isSoftVoicePrompt,
                        speechStatusText = speechStatusText,
                        voiceErrorMessage = voiceErrorMessage,
                        isRecognitionAvailable = isRecognitionAvailable,
                        activeMode = activeMode,
                        availableModes = availableModes,
                        activeMood = activeMood,
                        onSelectMood = { viewModel.selectMoodMode(it) },
                        onSelectMode = { viewModel.activateMode(it) },
                        onCreateCustomMode = { name, emoji, desc, sms, autoReject, silence ->
                            viewModel.addCustomMode(name, emoji, desc, sms, autoReject, silence)
                        },
                        onDeleteCustomMode = { viewModel.deleteCustomMode(it) },
                        onAnswerCall = { viewModel.answerIncomingCall() },
                        onRejectCall = { viewModel.rejectIncomingCall() },
                        onToggleAssistant = { viewModel.setAssistantEnabled(it) },
                        onToggleLockScreen = { viewModel.setLockScreenEnabled(it) },
                        onToggleListening = { viewModel.toggleListening() },
                        onRetryListening = { viewModel.retryListening() },
                        onStopListening = { viewModel.stopListening() },
                        onSpeakCurrentResponse = { viewModel.speakCurrentResponse() },
                        onStopSpeaking = { viewModel.stopSpeaking() },
                        onCommandSelect = { viewModel.processCommand(it) },
                        onTextInputChange = { viewModel.updateTextCommandInput(it) },
                        onSubmitTextCommand = { viewModel.submitTextCommand() },
                        onActivateAarti = { viewModel.prepareAartiForListening() },
                        isFlashlightOn = isFlashlightOn,
                        isSilentModeOn = isSilentModeOn,
                        onToggleFlashlight = { viewModel.toggleFlashlight() },
                        onToggleSilentMode = { viewModel.toggleSilentMode() },
                        onOpenWifi = { viewModel.openWifiSettings() },
                        onOpenHotspot = { viewModel.openHotspotSettings() },
                        onOpenAirplane = { viewModel.openAirplaneSettings() },
                        onOpenData = { viewModel.openDataSettings() },
                        onOpenBluetooth = { viewModel.openBluetoothSettings() },
                        onShareLocation = { viewModel.shareLiveLocation() },
                        onGoogleSearch = { viewModel.searchGoogle(it) },
                        onSaveContact = { name, phone -> viewModel.saveContact(name, phone) },
                        onDialNumber = { number -> viewModel.dialNumber(number) },
                        onYouTubeSongSearch = { viewModel.navigateTo(Screen.YouTubeAutomation) },
                        onInstagramReels = { viewModel.processCommand("Instagram reels chalao") },
                        onFacebookReels = { viewModel.processCommand("Facebook reels chalao") },
                        onWhatsAppMessage = { viewModel.processCommand("WhatsApp message bhejo") },
                        isRedEdgeAlertActive = isRedEdgeAlertActive,
                        onDismissRedEdgeAlert = { viewModel.dismissPhoneGuardAlert() },
                        attachedPhotoBitmap = attachedPhotoBitmap,
                        onPhotoSelected = { uri -> viewModel.onPhotoSelected(uri) },
                        onAnalyzeAttachedPhoto = { instruction -> viewModel.analyzeAttachedPhoto(instruction) },
                        onClearAttachedPhoto = { viewModel.clearAttachedPhoto() },
                        isNeonLightsEnabled = isNeonLightsEnabled,
                        onToggleNeonLights = { viewModel.toggleNeonLights() },
                        activeExecutingTask = activeExecutingTask,
                        onPauseTask = { viewModel.pauseActiveTask() },
                        onResumeTask = { viewModel.resumeActiveTask() },
                        onCancelTask = { viewModel.cancelActiveTask() },
                        onDismissTask = { viewModel.dismissActiveTask() },
                        isAlwaysListeningEnabled = isAlwaysListeningEnabled,
                        onToggleAlwaysListening = { viewModel.toggleAlwaysListening(it) },
                        wakeStatusInfo = wakeStatusInfo,
                        selectedWakeWordId = selectedWakeWordId,
                        neuralVoiceError = neuralVoiceError,
                        onRetryVoice = { viewModel.retryLastNaturalSpeech() },
                        onDismissVoiceError = { viewModel.dismissNeuralVoiceError() },
                        onNavigate = { target -> viewModel.navigateTo(target) },
                        onRetryNetwork = { viewModel.checkNetwork() },
                        onOpenKeyConfig = { viewModel.setShowApiKeyDialog(true) },
                        onDownloadAssistantResponse = { viewModel.downloadAssistantResponse(context) }
                    )
                }

                is Screen.Dashboard -> {
                    DashboardScreen(
                        account = cloudAccount,
                        fallbackEmail = googleUserEmail,
                        fallbackName = googleUserName,
                        onNavigate = { target -> viewModel.navigateTo(target) },
                        onOpenVoiceAssistant = { viewModel.navigateTo(Screen.Home) },
                        onOpenYouTubeTools = { viewModel.openYouTubeTools() },
                        onOpenInstagramTools = { viewModel.openInstagramTools() },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.AiChat -> {
                    AiChatScreen(
                        account = cloudAccount,
                        activeMood = activeMood,
                        chatHistory = chatHistory,
                        streamingText = streamingChatText,
                        isStreaming = isChatStreaming,
                        chatError = chatError,
                        attachedPhotoBitmap = attachedPhotoBitmap,
                        onPhotoSelected = { uri -> viewModel.onPhotoSelected(uri) },
                        onClearPhoto = { viewModel.clearAttachedPhoto() },
                        onSendMessage = { msg -> viewModel.sendAiChatMessage(msg) },
                        onSpeakText = { text -> viewModel.speakWithCurrentVoice(text) },
                        onClearChat = { viewModel.clearChatHistory() },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.VoiceGeneration -> {
                    VoiceGenerationScreen(
                        account = cloudAccount,
                        prompt = voicePrompt,
                        selectedPersona = selectedPersona,
                        selectedTone = selectedTone,
                        pitch = voicePitch,
                        speed = voiceSpeed,
                        isGenerating = isGeneratingVoice,
                        isPlayingAudio = isAudioPlaying,
                        error = voiceError,
                        generatedScript = generatedScript,
                        history = voiceGenerations,
                        onPromptChange = { viewModel.updateVoicePrompt(it) },
                        onSelectPersona = { viewModel.selectPersona(it) },
                        onSelectTone = { viewModel.selectTone(it) },
                        onPitchChange = { viewModel.updatePitch(it) },
                        onSpeedChange = { viewModel.updateSpeed(it) },
                        onToggleConsent = { viewModel.toggleVoiceConsent(it) },
                        onGenerateVoice = { viewModel.generateVoice() },
                        onPlayVoice = { script -> viewModel.playGeneratedVoice(script) },
                        onStopVoice = { viewModel.stopVoice() },
                        onDownloadVoice = { viewModel.downloadVoiceResult(context) },
                        onUpgradeClick = { viewModel.navigateTo(Screen.SubscriptionPlans) },
                        onOpenVoiceTester = { viewModel.navigateTo(Screen.VoiceTester) },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.VoiceTester -> {
                    VoiceTestingScreen(
                        currentVoiceId = currentVoice.id,
                        selectedEmotion = selectedEmotion,
                        useOnlineNeuralVoice = useOnlineNeuralVoice,
                        isOnline = isOnline,
                        isPlaying = isAudioPlaying,
                        isSynthesizing = isSynthesizingNeuralVoice,
                        engineStatusLabel = voiceEngineLabel,
                        voiceError = neuralVoiceError,
                        quotaStatusText = neuralQuotaStatus,
                        onSelectVoice = { viewModel.selectVoiceById(it) },
                        onSwitchVoice = { viewModel.switchBetweenTwoVoices(speakPreview = true) },
                        onPreviewFemale = { emotion ->
                            viewModel.auditionVoice(
                                voiceId = com.example.controller.AartiVoiceManager.ID_FEMALE_AARTI,
                                languageMode = com.example.util.SpeechLanguageMode.HINDI,
                                emotion = emotion
                            )
                        },
                        onPreviewMale = { emotion ->
                            viewModel.auditionVoice(
                                voiceId = com.example.controller.AartiVoiceManager.ID_MALE_NATURAL,
                                languageMode = com.example.util.SpeechLanguageMode.HINDI,
                                emotion = emotion
                            )
                        },
                        onSelectEmotion = { viewModel.setVoiceEmotion(it) },
                        onToggleOnlineNeuralVoice = { viewModel.setUseOnlineNeuralVoice(it) },
                        onSpeakHindiText = { text, emotion ->
                            viewModel.testVoiceSpeech(
                                text = text,
                                languageMode = com.example.util.SpeechLanguageMode.HINDI,
                                emotion = emotion
                            )
                        },
                        onStopVoice = { viewModel.stopVoicePreview() },
                        isLabModeEnabled = isLabModeEnabled,
                        onToggleLabMode = { viewModel.setLabModeEnabled(it) },
                        sessionTurnCount = voiceSessionTurnCount,
                        onRetryNaturalVoice = { viewModel.retryLastNaturalSpeech() },
                        onPlayDeviceVoiceOnce = { viewModel.playLastSpeechWithDeviceVoiceOnce() },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.ImageGeneration -> {
                    ImageGenerationScreen(
                        account = cloudAccount,
                        prompt = imagePrompt,
                        aspectRatio = selectedImageRatio,
                        uiState = imageGenState,
                        history = imageGenerations,
                        onPromptChange = { viewModel.updateImagePrompt(it) },
                        onSelectAspectRatio = { viewModel.selectImageRatio(it) },
                        onGenerateImage = { viewModel.generateAiImage() },
                        onSaveImage = { viewModel.saveGeneratedImageToGallery(context) },
                        onUpgradeClick = { viewModel.navigateTo(Screen.SubscriptionPlans) },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.VideoGeneration -> {
                    VideoGenerationScreen(
                        account = cloudAccount,
                        prompt = videoPrompt,
                        selectedStyle = selectedStyle,
                        selectedRatio = selectedRatio,
                        durationSeconds = durationSeconds,
                        isGenerating = isGeneratingVideo,
                        generationProgress = videoGenerationProgress,
                        generationStageText = videoGenerationStage,
                        error = videoError,
                        generatedVideo = generatedVideo,
                        isPlaying = isVideoPlaying,
                        videoProgress = videoProgress,
                        history = videoGenerations,
                        onPromptChange = { viewModel.updateVideoPrompt(it) },
                        onSelectStyle = { viewModel.selectStyle(it) },
                        onSelectRatio = { viewModel.selectRatio(it) },
                        onSelectDuration = { viewModel.selectDuration(it) },
                        onGenerateVideo = { viewModel.generateVideo() },
                        onTogglePlayback = { viewModel.toggleVideoPlayback() },
                        onSeek = { viewModel.seekVideo(it) },
                        onNarrateScene = { text -> viewModel.speakWithCurrentVoice(text) },
                        onDownloadVideo = { viewModel.downloadVideoResult(context) },
                        onUpgradeClick = { viewModel.navigateTo(Screen.SubscriptionPlans) },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.SubscriptionPlans -> {
                    SubscriptionPlansScreen(
                        account = cloudAccount,
                        isProcessing = subscriptionProcessing,
                        statusMessage = subscriptionStatusMessage,
                        errorMessage = subscriptionError,
                        onActivatePlan = { plan, consent, autoRenew ->
                            viewModel.activateSubscriptionPlan(plan, consent, autoRenew)
                        },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.UsageCredits -> {
                    UsageCreditsScreen(
                        account = cloudAccount,
                        transactions = creditTransactions,
                        onUpgradePlanClick = { viewModel.navigateTo(Screen.SubscriptionPlans) },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.Menu -> {
                    MenuScreen(
                        activeMood = activeMood,
                        assistantResponseText = assistantResponseText,
                        attachedPhotoBitmap = attachedPhotoBitmap,
                        journalEntries = journalEntries,
                        memories = memories,
                        chatHistory = chatHistory,
                        isNeonLightsEnabled = isNeonLightsEnabled,
                        onSelectMood = { viewModel.selectMoodMode(it) },
                        onCommandExecute = { command -> viewModel.processCommand(command) },
                        onDialPhone = { number -> viewModel.dialNumber(number) },
                        onPhotoSelected = { uri -> viewModel.onPhotoSelected(uri) },
                        onClearAttachedPhoto = { viewModel.clearAttachedPhoto() },
                        onAddJournal = { title, content -> viewModel.addJournalEntry(title, content) },
                        onDeleteJournal = { id -> viewModel.deleteJournalEntry(id) },
                        onAddMemory = { note, tag -> viewModel.addMemory(note, tag) },
                        onDeleteMemory = { id -> viewModel.deleteMemory(id) },
                        onClearChat = { viewModel.clearChatHistory() },
                        onToggleNeonLights = { viewModel.toggleNeonLights() },
                        onNavigate = { target -> viewModel.navigateTo(target) },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.Profile -> {
                    val isOwnerDirectMode = isOwnerSession && FirebaseAuth.getInstance().currentUser == null
                    ProfileScreen(
                        userProfile = userProfile,
                        deviceDetail = deviceDetail,
                        cloudAccount = cloudAccount,
                        googleDisplayName = googleUserName,
                        googleEmail = googleUserEmail,
                        isOwnerDirectMode = isOwnerDirectMode,
                        voiceConsentAccepted = cloudAccount?.voiceConsentAccepted == true,
                        onToggleVoiceConsent = { accepted -> viewModel.toggleVoiceConsent(accepted) },
                        onLogout = {
                            onExitOwnerMode()
                            GoogleAuthManager.signOutSafely(
                                credentialManager = credentialManager,
                                scope = authScope,
                                onBeforeFirebaseSignOut = { viewModel.logout() }
                            )
                        },
                        activeMode = activeMode,
                        isFlashlightOn = isFlashlightOn,
                        isSilentModeOn = isSilentModeOn,
                        onToggleFlashlight = { viewModel.toggleFlashlight() },
                        onToggleSilentMode = { viewModel.toggleSilentMode() },
                        onOpenWifi = { viewModel.openWifiSettings() },
                        onOpenHotspot = { viewModel.openHotspotSettings() },
                        onOpenAirplane = { viewModel.openAirplaneSettings() },
                        onOpenData = { viewModel.openDataSettings() },
                        onOpenBluetooth = { viewModel.openBluetoothSettings() },
                        onShareLocation = { viewModel.shareLiveLocation() },
                        onGoogleSearch = { viewModel.searchGoogle(it) },
                        onSaveContact = { name, phone -> viewModel.saveContact(name, phone) },
                        onDialNumber = { number -> viewModel.dialNumber(number) },
                        onYouTubeSongSearch = { viewModel.processCommand("YouTube par Bollywood songs chalao") },
                        onInstagramReels = { viewModel.processCommand("Instagram reels chalao") },
                        onFacebookReels = { viewModel.processCommand("Facebook reels chalao") },
                        onWhatsAppMessage = { viewModel.processCommand("WhatsApp message bhejo") },
                        currentVoice = currentVoice,
                        onSelectVoice = { viewModel.selectVoiceById(it) },
                        onPreviewVoice = { viewModel.previewCurrentVoice() },
                        onNavigate = { target -> viewModel.navigateTo(target) },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.PhoneGuard -> {
                    PhoneGuardScreen(
                        isGuardEnabled = isGuardEnabled,
                        blockedThreatsCount = blockedThreatsCount,
                        sensitivity = guardSensitivity,
                        lastScanTime = lastGuardScanTime,
                        isTouchGuardArmed = isTouchGuardArmed,
                        isRedEdgeAlertActive = isRedEdgeAlertActive,
                        onToggleGuard = { viewModel.setPhoneGuardEnabled(it) },
                        onToggleTouchGuard = { viewModel.setTouchGuardArmed(it) },
                        onTriggerTouchAlert = { viewModel.triggerPhoneGuardTouchAlert() },
                        onDismissRedEdgeAlert = { viewModel.dismissPhoneGuardAlert() },
                        onSensitivityChange = { viewModel.setGuardSensitivity(it) },
                        onRunScan = { viewModel.runPhoneGuardScan() },
                        onSimulateTest = { viewModel.simulateSuspiciousActivity() },
                        onViewLogs = { viewModel.navigateTo(Screen.SecurityLogs) },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.SecurityLogs -> {
                    SecurityLogsScreen(
                        logs = securityLogs,
                        onClearLogs = { viewModel.clearAuditLogs() },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.PermissionsViewer -> {
                    PermissionsViewerScreen(
                        onBack = { viewModel.navigateBack() },
                        onPermissionStatusChanged = { viewModel.refreshLockCapabilities() }
                    )
                }

                is Screen.ActionsDirectory -> {
                    ActionsDirectoryScreen(
                        onExecuteAction = { command -> viewModel.processCommand(command) },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.Settings -> {
                    SettingsScreen(
                        isAssistantEnabled = isAssistantEnabled,
                        isProactiveEnabled = isProactiveEnabled,
                        isLockScreenEnabled = isLockScreenEnabled,
                        isGuardEnabled = isGuardEnabled,
                        guardSensitivity = guardSensitivity,
                        isApiKeyConfigured = isApiKeyConfigured,
                        voicePitch = assistantVoicePitch,
                        voiceSpeed = assistantVoiceSpeed,
                        onToggleAssistant = { viewModel.setAssistantEnabled(it) },
                        onToggleProactive = { viewModel.setProactiveEnabled(it) },
                        onToggleLockScreen = { viewModel.setLockScreenEnabled(it) },
                        onToggleGuard = { viewModel.setPhoneGuardEnabled(it) },
                        onSensitivityChange = { viewModel.setGuardSensitivity(it) },
                        onPitchChange = { viewModel.setAssistantVoicePitch(it) },
                        onSpeedChange = { viewModel.setAssistantVoiceSpeed(it) },
                        onOpenKeyConfig = { viewModel.setShowApiKeyDialog(true) },
                        onClearLogs = { viewModel.clearAuditLogs() },
                        wallpaperConfig = fingerprintWallpaperConfig,
                        lockCapabilityReport = lockCapabilityReport,
                        voiceLockStatusMessage = voiceLockStatusMessage,
                        onUpdateWallpaperConfig = { viewModel.updateFingerprintWallpaperConfig(it) },
                        onRefreshLockCapabilities = { viewModel.refreshLockCapabilities() },
                        onOpenAccessibilitySettings = { viewModel.openAccessibilitySettings() },
                        onTestWakeUnlockFlow = { viewModel.runVoiceWakeUnlockFlow(activity) },
                        onOpenSystemBiometricPrompt = { viewModel.showSystemBiometricPrompt(activity) },
                        onPreviewWallpaper = { viewModel.navigateTo(Screen.WallpaperPreview) },
                        onChangeWallpaperNow = { viewModel.changeWallpaperNow() },
                        onApplyLiveWallpaper = { viewModel.applyLiveWallpaper() },
                        isAlwaysListeningEnabled = isAlwaysListeningEnabled,
                        onToggleAlwaysListening = { viewModel.toggleAlwaysListening(it) },
                        wakeStatusInfo = wakeStatusInfo,
                        selectedWakeWordId = selectedWakeWordId,
                        onSelectWakeWord = { viewModel.setSelectedWakeWordId(it) },
                        pauseOnBatterySaver = pauseOnBatterySaver,
                        onTogglePauseOnBatterySaver = { viewModel.setPauseOnBatterySaver(it) },
                        onRetryAlwaysListening = { viewModel.retryAlwaysListeningService() },
                        onOpenOverlaySettings = { viewModel.openOverlayPermissionSettings() },
                        onOpenBatteryOptimizationSettings = { viewModel.openBatteryOptimizationSettings() },
                        voiceVolume = voiceVolume,
                        onVolumeChange = { viewModel.setVoiceVolume(it) },
                        currentVoiceId = currentVoice.id,
                        onSelectVoice = { viewModel.selectVoiceById(it) },
                        onPreviewVoice = { viewModel.previewCurrentVoice() },
                        voiceLanguageMode = voiceLanguageMode,
                        onVoiceLanguageModeChange = { viewModel.setVoiceLanguageMode(it) },
                        onAuditionVoice = { id, lang -> viewModel.auditionVoice(id, lang) },
                        onTestCustomVoice = { txt, lang -> viewModel.testVoiceSpeech(txt, lang) },
                        onStopVoicePreview = { viewModel.stopVoicePreview() },
                        selectedEmotion = selectedEmotion,
                        useOnlineNeuralVoice = useOnlineNeuralVoice,
                        onSelectEmotion = { viewModel.setVoiceEmotion(it) },
                        onToggleOnlineNeuralVoice = { viewModel.setUseOnlineNeuralVoice(it) },
                        isLabModeEnabled = isLabModeEnabled,
                        onToggleLabMode = { viewModel.setLabModeEnabled(it) },
                        onSwitchTwoVoices = { viewModel.switchBetweenTwoVoices(speakPreview = true) },
                        onOpenVoiceTester = { viewModel.navigateTo(Screen.VoiceTester) },
                        isAppLockEnabled = isAppLockEnabled,
                        hasAppPin = hasAppPin,
                        onToggleAppLock = { viewModel.setAppLockEnabled(it) },
                        onSetAppPin = { viewModel.saveAppPin(it) },
                        onClearAppPin = { viewModel.clearAppPin() },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.WallpaperPreview -> {
                    FingerprintWallpaperPreviewScreen(
                        config = fingerprintWallpaperConfig,
                        statusBanner = voiceLockStatusMessage,
                        onChangeWallpaperNow = { viewModel.changeWallpaperNow() },
                        onApplyLiveWallpaper = { viewModel.applyLiveWallpaper() },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.TestRunner -> {
                    TestingSuiteScreen(
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.YouTubeAutomation -> {
                    val ytUsers by viewModel.youtubeUsers.collectAsStateWithLifecycle(initialValue = emptyList())
                    val ytActiveUser by viewModel.youtubeActiveUser.collectAsStateWithLifecycle(initialValue = null)
                    val ytChannels by viewModel.youtubeChannels.collectAsStateWithLifecycle(initialValue = emptyList())
                    val ytSelectedChannel by viewModel.youtubeSelectedChannel.collectAsStateWithLifecycle(initialValue = null)
                    val ytSettings by viewModel.youtubeSettings.collectAsStateWithLifecycle(initialValue = null)
                    val ytVideos by viewModel.youtubeVideos.collectAsStateWithLifecycle(initialValue = emptyList())
                    val ytLogs by viewModel.youtubeLogs.collectAsStateWithLifecycle(initialValue = emptyList())
                    val ytInteractions by viewModel.automationInteractions.collectAsStateWithLifecycle(initialValue = emptyList())
                    val isYtRunning by viewModel.isYouTubeAutomationRunning.collectAsStateWithLifecycle()
                    val isInstaRunning by viewModel.isInstagramAutomationRunning.collectAsStateWithLifecycle()
                    val isFbActive by viewModel.isFacebookIntegrationActive.collectAsStateWithLifecycle()
                    val ytProgress by viewModel.youtubeActiveProgress.collectAsStateWithLifecycle()

                    YouTubeAutomationScreen(
                        users = ytUsers,
                        activeUser = ytActiveUser,
                        channels = ytChannels,
                        selectedChannel = ytSelectedChannel,
                        settings = ytSettings,
                        videos = ytVideos,
                        interactions = ytInteractions,
                        logs = ytLogs,
                        isAutomationRunning = isYtRunning,
                        isInstagramRunning = isInstaRunning,
                        isFacebookActive = isFbActive,
                        activeProgress = ytProgress,
                        initialTabIndex = youtubeInitialTab,
                        onSwitchUser = { viewModel.switchYouTubeUser(it) },
                        onSelectChannel = { viewModel.selectYouTubeChannel(it) },
                        onAuthorizeNewChannel = { title, handle, email ->
                            viewModel.authorizeNewYouTubeChannel(title, handle, email)
                        },
                        onAddNewUser = { name, email, role ->
                            viewModel.addNewYouTubeUser(name, email, role)
                        },
                        onVoiceActivateMaster = { viewModel.activateMasterAutomationVoice() },
                        onVoiceActivateInstagram = { viewModel.activateInstagramAutomationVoice() },
                        onVoiceActivateYouTube = { viewModel.activateYouTubeAutomationVoice() },
                        onVoiceStopAutomation = { viewModel.stopMasterAutomationVoice() },
                        onStartShortsCreation = { viewModel.startYouTubeVideoCreation("YOUTUBE_SHORTS") },
                        onStartInstagramReelCreation = { viewModel.startInstagramReelCreation() },
                        onStart3DayLongVideoCreation = { viewModel.start3DayLongVideoCreation() },
                        onSimulateDM = { sender, text -> viewModel.simulateIncomingInstagramDM(sender, text) },
                        onDismissProgress = { viewModel.dismissYouTubeProgress() },
                        onSaveSettings = { viewModel.saveYouTubeSettings(it) },
                        onDeleteVideo = { viewModel.deleteYouTubeVideo(it) },
                        onClearLogs = { viewModel.clearYouTubeLogs() },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.AcademiesHub -> {
                    AcademiesHubScreen(
                        userContext = globalUserContext,
                        completedKeys = completedLearningKeys,
                        isGenerating = isAcademyGenerating,
                        outputText = academyOutput,
                        errorMessage = academyError,
                        onUpdateContext = { viewModel.updateGlobalUserContext(it) },
                        onRunAcademySession = { academy, topic, mode, question ->
                            viewModel.runAcademySession(academy, topic, mode, question)
                        },
                        onRunDepartmentGuide = { dept, focus ->
                            viewModel.runSkillDepartmentGuide(dept, focus)
                        },
                        onToggleComplete = { viewModel.toggleLearningKeyComplete(it) },
                        onSpeakText = { viewModel.speakWithCurrentVoice(it) },
                        onOpenCountryDocs = { viewModel.navigateTo(Screen.CountryDocsAcademy) },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.CountryDocsAcademy -> {
                    CountryDocsAcademyScreen(
                        userContext = globalUserContext,
                        isGenerating = isDocsGenerating,
                        guideOutput = docsOutput,
                        errorMessage = docsError,
                        onSelectCountry = { country ->
                            viewModel.updateGlobalUserContext(globalUserContext.copy(country = country))
                        },
                        onGenerateDocGuide = { country, category, question ->
                            viewModel.generateCountryDocumentGuide(country, category, question)
                        },
                        onSpeakText = { viewModel.speakWithCurrentVoice(it) },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.AppWebBuilder -> {
                    AppWebBuilderScreen(
                        isGenerating = isBuilderGenerating,
                        generatedBlueprint = builderOutput,
                        errorMessage = builderError,
                        onGenerateProject = { platform, idea ->
                            viewModel.generateAppOrWebProject(platform, idea)
                        },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.DocumentAssistant -> {
                    DocumentAssistantScreen(
                        attachedPhotoBitmap = attachedPhotoBitmap,
                        isProcessing = isDocAssistProcessing,
                        outputText = docAssistOutput,
                        errorMessage = docAssistError,
                        onPhotoSelected = { uri -> viewModel.onPhotoSelected(uri) },
                        onAnalyzeDocument = { fileName, text, taskType, question ->
                            viewModel.runDocumentAssistant(fileName, text, taskType, question)
                        },
                        onSpeakText = { viewModel.speakWithCurrentVoice(it) },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.SmartLifePlanner -> {
                    SmartLifePlannerScreen(
                        tasks = smartTasks,
                        isGeneratingPlan = isLifePlanGenerating,
                        aiRoutinePlan = lifePlanOutput,
                        errorMessage = lifePlanError,
                        onAddTask = { title, cat, time -> viewModel.addSmartTask(title, cat, time) },
                        onToggleTask = { viewModel.toggleSmartTask(it) },
                        onDeleteTask = { viewModel.deleteSmartTask(it) },
                        onGenerateDailyPlan = { hours -> viewModel.generateSmartDailyPlan(hours) },
                        onSpeakText = { viewModel.speakWithCurrentVoice(it) },
                        onBack = { viewModel.navigateBack() }
                    )
                }

                is Screen.GestureParticles -> {
                    GestureParticleStudioScreen(
                        initialMode = gestureStudioMode,
                        initialGesture = gestureInitialType,
                        initialPerformanceMode = gesturePerformanceMode,
                        initialColorConfig = gestureColorConfig,
                        isVoiceActivated = isGestureControlVoiceActivated,
                        isVoiceListening = isListening,
                        isSpeechRecognitionAvailable = isRecognitionAvailable,
                        speechStatusText = speechStatusText,
                        voiceErrorMessage = voiceErrorMessage,
                        onToggleVoiceListening = {
                            viewModel.setAssistantEnabled(true)
                            viewModel.toggleListening()
                        },
                        onDeactivateByVoice = { viewModel.deactivateGestureControlByVoice() },
                        onPerformanceModeChange = { viewModel.setGesturePerformanceMode(it) },
                        onColorConfigChange = { viewModel.updateGestureColorConfig(it) },
                        onSpeakReaction = { viewModel.speakWithCurrentVoice(it) },
                        onBack = { viewModel.navigateBack() }
                    )
                }
            }
            }

            if (isAppLockEnabled && !isAppUnlocked) {
                DgAiAppLockOverlay(
                    hasAppPin = hasAppPin,
                    errorMessage = appLockStatusError,
                    onBiometricUnlock = { viewModel.unlockAppWithBiometric(activity) },
                    onPinUnlock = { pin -> viewModel.unlockAppWithPin(pin) }
                )
            }
        }

        // High-Impact Action Confirmation Dialog
        val pendingConf = pendingConfirmation
        if (pendingConf != null) {
            AlertDialog(
                onDismissRequest = { viewModel.cancelPendingAction() },
                title = { Text(pendingConf.title, color = Color.White) },
                text = { Text(pendingConf.description, color = Color.White.copy(alpha = 0.8f)) },
                confirmButton = {
                    Button(
                        onClick = { viewModel.confirmPendingAction() },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonBlue)
                    ) {
                        Text(pendingConf.actionLabel)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.cancelPendingAction() }) {
                        Text("Cancel", color = Color.White.copy(alpha = 0.7f))
                    }
                },
                containerColor = SurfaceDark,
                shape = RoundedCornerShape(16.dp)
            )
        }

        // Gemini API Configuration Dialog
        if (showApiKeyDialog) {
            ApiKeyDialog(
                currentKey = currentApiKeyInput,
                onKeyChange = { viewModel.updateApiKeyInput(it) },
                onSave = { viewModel.saveApiKey(it) },
                onClear = { viewModel.clearApiKey() },
                onDismiss = { viewModel.setShowApiKeyDialog(false) }
            )
        }
    }
}

@Composable
private fun DgAiAppLockOverlay(
    hasAppPin: Boolean,
    errorMessage: String?,
    onBiometricUnlock: () -> Unit,
    onPinUnlock: (String) -> Boolean
) {
    var pinEntry by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpace.copy(alpha = 0.98f))
            .testTag("dg_ai_app_lock_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            shape = RoundedCornerShape(22.dp),
            color = SurfaceDark,
            border = BorderStroke(1.2.dp, NeonCyan.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(NeonCyan.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "DG AI Locked",
                        tint = NeonCyan,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Text(
                    text = "DG AI सुरक्षा लॉक",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "आगे बढ़ने के लिए फ़िंगरप्रिंट, फ़ेस लॉक या सुरक्षा PIN से अनलॉक करें।",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 12.5.sp
                )

                Button(
                    onClick = onBiometricUnlock,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("app_lock_biometric_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonBlue),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Fingerprint / Face से अनलॉक करें", fontWeight = FontWeight.Bold)
                }

                if (hasAppPin) {
                    OutlinedTextField(
                        value = pinEntry,
                        onValueChange = { if (it.length <= 6 && it.all { ch -> ch.isDigit() }) pinEntry = it },
                        label = { Text("Security PIN दर्ज करें") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("app_lock_pin_input")
                    )

                    Button(
                        onClick = {
                            if (!onPinUnlock(pinEntry)) {
                                pinEntry = ""
                            }
                        },
                        enabled = pinEntry.length >= 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("app_lock_pin_unlock_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00BFA5)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("PIN से अनलॉक करें", fontWeight = FontWeight.Bold, color = Color.Black)
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        color = Color(0xFFFF6E6E),
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
