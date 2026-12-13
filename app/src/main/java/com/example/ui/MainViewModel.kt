package com.example.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.controller.AartiAssistantCareService
import com.example.controller.AartiMoodMode
import com.example.controller.AartiVoiceManager
import com.example.controller.AssistantMode
import com.example.controller.AssistantModeManager
import com.example.controller.CallManager
import com.example.controller.ConfirmationManager
import com.example.controller.ControllerIntentResult
import com.example.controller.GuardSensitivity
import com.example.controller.IntentController
import com.example.controller.LogCategory
import com.example.controller.LogSeverity
import com.example.controller.PendingConfirmation
import com.example.controller.PhoneControlsManager
import com.example.controller.PhoneGuardManager
import com.example.controller.ProactiveEngine
import com.example.controller.SecurityLogEntry
import com.example.controller.SecurityLogger
import com.example.controller.VerificationManager
import com.example.data.AcademyDomain
import com.example.data.ApiKeyStorage
import com.example.data.ChatHistoryItem
import com.example.data.CountryDocumentCategory
import com.example.data.CreditTransactionDoc
import com.example.data.DgAiCloudRepository
import com.example.data.FirebaseAiStudioService
import com.example.data.GeminiService
import com.example.data.GenerationFeature
import com.example.data.GlobalUserContext
import com.example.data.ImageGenerationDoc
import com.example.data.JournalEntryItem
import com.example.data.MemoryItem
import com.example.data.PersonalSpaceStorage
import com.example.data.SkillDepartment
import com.example.data.SmartLockWallpaperStorage
import com.example.data.SmartTaskItem
import com.example.data.SubscriptionCatalog
import com.example.data.SubscriptionPlan
import com.example.data.SubscriptionRecordDoc
import com.example.data.UserAccountDoc
import com.example.data.VideoGenerationDoc
import com.example.data.VideoGenerationResult
import com.example.data.VoiceGenerationDoc
import com.example.lockscreen.AartiVoiceWakeService
import com.example.lockscreen.AartiWakeStatusInfo
import com.example.lockscreen.DeviceLockCapabilityReport
import com.example.lockscreen.LockScreenCapabilityDetector
import com.example.lockscreen.UnlockFlowOutcome
import com.example.lockscreen.VoiceLockAutomationManager
import com.example.lockscreen.WakeWordPreset
import com.example.util.ActionExecutor
import com.example.util.DgAction
import com.example.util.DownloadHelper
import com.example.util.InstallHelper
import com.example.util.NetworkHelper
import com.example.util.SpeechLanguageMode
import com.example.util.TtsManager
import com.example.util.VoiceErrorCategory
import com.example.util.VoiceInputManager
import com.example.wallpaper.FingerprintWallpaperConfig
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class AssistantObservationPhase {
    IDLE,
    OBSERVING,
    PROCESSING,
    RESPONDING,
    WAITING
}

sealed class Screen {
    data object Home : Screen()
    data object Dashboard : Screen()
    data object AiChat : Screen()
    data object VoiceGeneration : Screen()
    data object VoiceTester : Screen()
    data object ImageGeneration : Screen()
    data object VideoGeneration : Screen()
    data object SubscriptionPlans : Screen()
    data object UsageCredits : Screen()
    data object Menu : Screen()
    data object Profile : Screen()
    data object PhoneGuard : Screen()
    data object SecurityLogs : Screen()
    data object PermissionsViewer : Screen()
    data object ActionsDirectory : Screen()
    data object Settings : Screen()
    data object WallpaperPreview : Screen()
    data object TestRunner : Screen()
    data object YouTubeAutomation : Screen()
    data object AcademiesHub : Screen()
    data object CountryDocsAcademy : Screen()
    data object AppWebBuilder : Screen()
    data object DocumentAssistant : Screen()
    data object SmartLifePlanner : Screen()
    data object GestureParticles : Screen()
}

sealed interface ImageGenUiState {
    data object Idle : ImageGenUiState
    data object Loading : ImageGenUiState
    data class Success(val bitmap: Bitmap) : ImageGenUiState
    data class Error(val message: String) : ImageGenUiState
}

enum class VoiceSynthesisMode {
    NATURAL_AI,
    MY_VOICE_PROFILE
}

enum class AssistantState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val networkHelper = NetworkHelper(application)
    private val ttsManager = TtsManager(application)
    private val geminiService = GeminiService()
    private val apiKeyStorage = ApiKeyStorage(application)
    private val actionExecutor = ActionExecutor(application)
    private val cloudRepository by lazy { DgAiCloudRepository(application) }
    private val aiStudioService by lazy { FirebaseAiStudioService(geminiService) }

    // Modular Architecture Controller Components
    val securityLogger = SecurityLogger(application)
    val verificationManager = VerificationManager(application, securityLogger)
    val phoneGuardManager = PhoneGuardManager(application, securityLogger)
    val confirmationManager = ConfirmationManager()
    val proactiveEngine = ProactiveEngine(application, securityLogger, phoneGuardManager)
    val callManager = CallManager(application, securityLogger)
    val assistantModeManager = AssistantModeManager(application, securityLogger)
    val phoneControlsManager = PhoneControlsManager(application, securityLogger)

    val intentController = IntentController(
        context = application,
        verificationManager = verificationManager,
        phoneGuardManager = phoneGuardManager,
        confirmationManager = confirmationManager,
        securityLogger = securityLogger,
        proactiveEngine = proactiveEngine,
        callManager = callManager,
        assistantModeManager = assistantModeManager,
        phoneControlsManager = phoneControlsManager
    )

    // Voice, Mood Personality & Care Assistant Managers
    val aartiVoiceManager = AartiVoiceManager()
    val aartiAssistantCareService = AartiAssistantCareService(application)
    val currentVoice = aartiVoiceManager.currentVoice
    private val personalSpaceStorage = PersonalSpaceStorage(application)

    private val _activeMood = MutableStateFlow(AartiMoodMode.fromId(personalSpaceStorage.getSavedMoodId()))
    val activeMood: StateFlow<AartiMoodMode> = _activeMood.asStateFlow()

    private val _journalEntries = MutableStateFlow(personalSpaceStorage.loadJournalEntries())
    val journalEntries: StateFlow<List<JournalEntryItem>> = _journalEntries.asStateFlow()

    private val _memories = MutableStateFlow(personalSpaceStorage.loadMemories())
    val memories: StateFlow<List<MemoryItem>> = _memories.asStateFlow()

    private val _chatHistory = MutableStateFlow(personalSpaceStorage.loadChatHistory())
    val chatHistory: StateFlow<List<ChatHistoryItem>> = _chatHistory.asStateFlow()

    // Global User Context, Academies, Builder, Document Assistant & Smart Life Planner State
    private val _globalUserContext = MutableStateFlow(personalSpaceStorage.loadGlobalContext())
    val globalUserContext: StateFlow<GlobalUserContext> = _globalUserContext.asStateFlow()

    private val _completedLearningKeys = MutableStateFlow(personalSpaceStorage.loadCompletedLearningKeys())
    val completedLearningKeys: StateFlow<Set<String>> = _completedLearningKeys.asStateFlow()

    private val _smartTasks = MutableStateFlow(personalSpaceStorage.loadSmartTasks())
    val smartTasks: StateFlow<List<SmartTaskItem>> = _smartTasks.asStateFlow()

    private val _isAcademyGenerating = MutableStateFlow(false)
    val isAcademyGenerating: StateFlow<Boolean> = _isAcademyGenerating.asStateFlow()
    private val _academyOutput = MutableStateFlow<String?>(null)
    val academyOutput: StateFlow<String?> = _academyOutput.asStateFlow()
    private val _academyError = MutableStateFlow<String?>(null)
    val academyError: StateFlow<String?> = _academyError.asStateFlow()

    private val _isDocsGenerating = MutableStateFlow(false)
    val isDocsGenerating: StateFlow<Boolean> = _isDocsGenerating.asStateFlow()
    private val _docsOutput = MutableStateFlow<String?>(null)
    val docsOutput: StateFlow<String?> = _docsOutput.asStateFlow()
    private val _docsError = MutableStateFlow<String?>(null)
    val docsError: StateFlow<String?> = _docsError.asStateFlow()

    private val _isBuilderGenerating = MutableStateFlow(false)
    val isBuilderGenerating: StateFlow<Boolean> = _isBuilderGenerating.asStateFlow()
    private val _builderOutput = MutableStateFlow<String?>(null)
    val builderOutput: StateFlow<String?> = _builderOutput.asStateFlow()
    private val _builderError = MutableStateFlow<String?>(null)
    val builderError: StateFlow<String?> = _builderError.asStateFlow()

    private val _isDocAssistProcessing = MutableStateFlow(false)
    val isDocAssistProcessing: StateFlow<Boolean> = _isDocAssistProcessing.asStateFlow()
    private val _docAssistOutput = MutableStateFlow<String?>(null)
    val docAssistOutput: StateFlow<String?> = _docAssistOutput.asStateFlow()
    private val _docAssistError = MutableStateFlow<String?>(null)
    val docAssistError: StateFlow<String?> = _docAssistError.asStateFlow()

    private val _isLifePlanGenerating = MutableStateFlow(false)
    val isLifePlanGenerating: StateFlow<Boolean> = _isLifePlanGenerating.asStateFlow()
    private val _lifePlanOutput = MutableStateFlow<String?>(null)
    val lifePlanOutput: StateFlow<String?> = _lifePlanOutput.asStateFlow()
    private val _lifePlanError = MutableStateFlow<String?>(null)
    val lifePlanError: StateFlow<String?> = _lifePlanError.asStateFlow()

    // Smart Voice Lock Screen & Dynamic Fingerprint Live Wallpaper State
    private val lockWallpaperStorage = SmartLockWallpaperStorage(application)
    private val voiceLockAutomationManager = VoiceLockAutomationManager(
        context = application,
        storage = lockWallpaperStorage,
        securityLogger = securityLogger
    )
    private val _fingerprintWallpaperConfig = MutableStateFlow(lockWallpaperStorage.loadConfig())
    val fingerprintWallpaperConfig: StateFlow<FingerprintWallpaperConfig> = _fingerprintWallpaperConfig.asStateFlow()

    private val _lockCapabilityReport = MutableStateFlow(LockScreenCapabilityDetector.inspect(application))
    val lockCapabilityReport: StateFlow<DeviceLockCapabilityReport> = _lockCapabilityReport.asStateFlow()

    private val _voiceLockStatusMessage = MutableStateFlow<String?>(null)
    val voiceLockStatusMessage: StateFlow<String?> = _voiceLockStatusMessage.asStateFlow()

    private val _pendingWakeUnlockTrigger = MutableStateFlow(false)
    val pendingWakeUnlockTrigger: StateFlow<Boolean> = _pendingWakeUnlockTrigger.asStateFlow()

    // Aarti Dynamic Hand Gesture & 5,000-Particle 3D Animation System State
    private val _gestureStudioMode = MutableStateFlow(com.example.gesture.GestureStudioMode.LIVE_CAMERA)
    val gestureStudioMode: StateFlow<com.example.gesture.GestureStudioMode> = _gestureStudioMode.asStateFlow()

    private val _gestureInitialType = MutableStateFlow(com.example.gesture.HandGestureType.OPEN_HAND)
    val gestureInitialType: StateFlow<com.example.gesture.HandGestureType> = _gestureInitialType.asStateFlow()

    private val _gesturePerformanceMode = MutableStateFlow(com.example.gesture.ParticlePerformanceMode.ULTRA_5000)
    val gesturePerformanceMode: StateFlow<com.example.gesture.ParticlePerformanceMode> = _gesturePerformanceMode.asStateFlow()

    private val _isGestureControlVoiceActivated = MutableStateFlow(false)
    val isGestureControlVoiceActivated: StateFlow<Boolean> = _isGestureControlVoiceActivated.asStateFlow()

    private val gestureColorPrefs by lazy {
        application.getSharedPreferences("dg_ai_gesture_prefs", Context.MODE_PRIVATE)
    }

    private fun loadSavedGestureColorConfig(): com.example.gesture.ParticleColorConfig {
        val mode = gestureColorPrefs.getString("color_mode", null)?.let { name ->
            com.example.gesture.ParticleColorMode.entries.firstOrNull { it.name == name }
        } ?: com.example.gesture.ParticleColorMode.RAINBOW
        val palette = gestureColorPrefs.getString("palette", null)?.let { name ->
            com.example.gesture.ParticleColorPalette.entries.firstOrNull { it.name == name }
        } ?: com.example.gesture.ParticleColorPalette.FULL_SPECTRUM
        val single = gestureColorPrefs.getString("single_color", null)?.let { name ->
            com.example.gesture.ParticleSingleColor.entries.firstOrNull { it.name == name }
        } ?: com.example.gesture.ParticleSingleColor.CYAN
        val autoCycle = gestureColorPrefs.getBoolean("auto_cycle", true)
        val glow = gestureColorPrefs.getFloat("glow", 0.90f)
        val brightness = gestureColorPrefs.getFloat("brightness", 0.95f)
        val areaSize = gestureColorPrefs.getFloat("area_size", 0.62f)
        val areaX = gestureColorPrefs.getFloat("area_x", 0.0f)
        val areaY = gestureColorPrefs.getFloat("area_y", 0.02f)
        return com.example.gesture.ParticleColorConfig(
            colorMode = mode,
            selectedPalette = palette,
            singleColor = single,
            autoColorCycling = autoCycle,
            glowIntensity = glow,
            brightness = brightness,
            bounds = com.example.gesture.ParticleInteractionBounds(
                sizeScale = areaSize,
                centerX = areaX,
                centerY = areaY
            )
        )
    }

    private val _gestureColorConfig = MutableStateFlow(loadSavedGestureColorConfig())
    val gestureColorConfig: StateFlow<com.example.gesture.ParticleColorConfig> = _gestureColorConfig.asStateFlow()

    fun updateGestureColorConfig(config: com.example.gesture.ParticleColorConfig) {
        _gestureColorConfig.value = config
        gestureColorPrefs.edit()
            .putString("color_mode", config.colorMode.name)
            .putString("palette", config.selectedPalette.name)
            .putString("single_color", config.singleColor.name)
            .putBoolean("auto_cycle", config.autoColorCycling)
            .putFloat("glow", config.glowIntensity)
            .putFloat("brightness", config.brightness)
            .putFloat("area_size", config.bounds.safeSize)
            .putFloat("area_x", config.bounds.safeCenterX)
            .putFloat("area_y", config.bounds.safeCenterY)
            .apply()
    }

    fun openGestureParticles(
        mode: com.example.gesture.GestureStudioMode = com.example.gesture.GestureStudioMode.LIVE_CAMERA,
        gesture: com.example.gesture.HandGestureType = com.example.gesture.HandGestureType.OPEN_HAND
    ) {
        _isGestureControlVoiceActivated.value = false
        _gestureStudioMode.value = mode
        _gestureInitialType.value = gesture
        navigateTo(Screen.GestureParticles)
    }

    fun activateGestureControlByVoice() {
        _gestureStudioMode.value = com.example.gesture.GestureStudioMode.LIVE_CAMERA
        _gestureInitialType.value = com.example.gesture.HandGestureType.OPEN_HAND
        _isGestureControlVoiceActivated.value = true
        navigateTo(Screen.GestureParticles)
    }

    fun deactivateGestureControlByVoice() {
        _isGestureControlVoiceActivated.value = false
        voiceInputManager.stopListening()
        if (_currentScreen.value == Screen.GestureParticles) {
            _currentScreen.value = navigationBackStack.removeLastOrNull() ?: Screen.Home
        }
    }

    fun setGesturePerformanceMode(mode: com.example.gesture.ParticlePerformanceMode) {
        _gesturePerformanceMode.value = mode
    }

    // AI Task Executor (Autonomous Task Agent & Workflows)
    val aiTaskExecutor = com.example.controller.AITaskExecutor(application, viewModelScope)
    val activeExecutingTask: StateFlow<com.example.data.TaskPlanEntity?> = aiTaskExecutor.activeExecutingTask

    // Neon Side Lights Manual & Voice Control
    private val _isNeonLightsEnabled = MutableStateFlow(true)
    val isNeonLightsEnabled: StateFlow<Boolean> = _isNeonLightsEnabled.asStateFlow()

    fun toggleNeonLights() {
        _isNeonLightsEnabled.value = !_isNeonLightsEnabled.value
    }

    fun setNeonLightsEnabled(enabled: Boolean) {
        _isNeonLightsEnabled.value = enabled
    }

    fun pauseActiveTask() = aiTaskExecutor.pauseActiveTask()
    fun resumeActiveTask() = aiTaskExecutor.resumeActiveTask()
    fun cancelActiveTask() = aiTaskExecutor.cancelActiveTask()
    fun dismissActiveTask() = aiTaskExecutor.dismissActiveTask()

    fun executeAiTask(prompt: String) {
        val clean = prompt.removePrefix("START_AI_TASK:").trim()
        _assistantState.value = AssistantState.THINKING
        aiTaskExecutor.planAndExecuteCommand(
            prompt = clean,
            onProgressUpdate = { progressMsg ->
                _assistantResponseText.value = progressMsg
            },
            onFinished = { _, finalMsg ->
                _assistantResponseText.value = finalMsg
                _assistantState.value = AssistantState.SPEAKING
                speakWithCurrentVoice(finalMsg)
            }
        )
    }

    // Room Database - Automatic persistence for User Profile & Device Telemetry
    private val appDatabase = com.example.data.AppDatabase.getDatabase(application)
    private val userDao = appDatabase.userDao()
    private val youtubeDao = appDatabase.youtubeDao()

    // YouTube Automation Manager (Multi-User Suvojit 3D Auto Creator)
    val youtubeAutomationManager = com.example.controller.YouTubeAutomationManager(
        context = application,
        coroutineScope = viewModelScope,
        onSpeakAnnouncement = { text ->
            speakWithCurrentVoice(text)
        }
    )

    val youtubeUsers = youtubeDao.getAllUsersFlow()
    val youtubeActiveUser = youtubeDao.getActiveUserFlow()
    val isYouTubeAutomationRunning: StateFlow<Boolean> = youtubeAutomationManager.isAutomationRunning
    val isInstagramAutomationRunning: StateFlow<Boolean> = youtubeAutomationManager.isInstagramAutomationRunning
    val isFacebookIntegrationActive: StateFlow<Boolean> = youtubeAutomationManager.isFacebookIntegrationActive
    val youtubeActiveProgress: StateFlow<com.example.controller.VideoCreationProgress?> = youtubeAutomationManager.activeProgress

    @OptIn(ExperimentalCoroutinesApi::class)
    val youtubeChannels = youtubeDao.getActiveUserFlow().flatMapLatest { user ->
        val uid = user?.id ?: "boss_owner"
        youtubeDao.getChannelsForUserFlow(uid)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val youtubeSelectedChannel = youtubeDao.getActiveUserFlow().flatMapLatest { user ->
        val uid = user?.id ?: "boss_owner"
        youtubeDao.getSelectedChannelForUserFlow(uid)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val youtubeSettings = youtubeDao.getActiveUserFlow().flatMapLatest { user ->
        val uid = user?.id ?: "boss_owner"
        youtubeDao.getSettingsForUserFlow(uid)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val youtubeVideos = youtubeDao.getActiveUserFlow().flatMapLatest { user ->
        val uid = user?.id ?: "boss_owner"
        youtubeDao.getVideosForUserFlow(uid)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val youtubeLogs = youtubeDao.getActiveUserFlow().flatMapLatest { user ->
        val uid = user?.id ?: "boss_owner"
        youtubeDao.getLogsForUserFlow(uid)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val automationInteractions = youtubeDao.getActiveUserFlow().flatMapLatest { user ->
        val uid = user?.id ?: "boss_owner"
        youtubeDao.getInteractionsFlow(uid)
    }

    fun activateMasterAutomationVoice() {
        val reply = youtubeAutomationManager.activateMasterAutomationVoice()
        _assistantResponseText.value = reply
        _assistantState.value = AssistantState.SPEAKING
        navigateTo(Screen.YouTubeAutomation)
    }

    fun stopMasterAutomationVoice() {
        val reply = youtubeAutomationManager.stopMasterAutomationVoice()
        _assistantResponseText.value = reply
        _assistantState.value = AssistantState.SPEAKING
    }

    fun activateInstagramAutomationVoice() {
        val reply = youtubeAutomationManager.activateInstagramAutomationVoice()
        _assistantResponseText.value = reply
        _assistantState.value = AssistantState.SPEAKING
        navigateTo(Screen.YouTubeAutomation)
    }

    fun activateYouTubeAutomationVoice() {
        val reply = youtubeAutomationManager.activateYouTubeAutomationVoice()
        _assistantResponseText.value = reply
        _assistantState.value = AssistantState.SPEAKING
        navigateTo(Screen.YouTubeAutomation)
    }

    fun stopYouTubeAutomationVoice() {
        val reply = youtubeAutomationManager.stopMasterAutomationVoice()
        _assistantResponseText.value = reply
        _assistantState.value = AssistantState.SPEAKING
    }

    fun startYouTubeVideoCreation(platform: String = "YOUTUBE_SHORTS") {
        viewModelScope.launch {
            val user = youtubeDao.getActiveUser() ?: return@launch
            val channel = youtubeDao.getSelectedChannelForUser(user.id) ?: return@launch
            youtubeAutomationManager.startCompleteWorkflow(user.id, channel.channelId, platform)
        }
    }

    fun startInstagramReelCreation() {
        viewModelScope.launch {
            val user = youtubeDao.getActiveUser() ?: return@launch
            youtubeAutomationManager.startCompleteWorkflow(user.id, "@dgai.official", "INSTAGRAM_REEL")
        }
    }

    fun start3DayLongVideoCreation() {
        viewModelScope.launch {
            val user = youtubeDao.getActiveUser() ?: return@launch
            val channel = youtubeDao.getSelectedChannelForUser(user.id) ?: return@launch
            youtubeAutomationManager.startCompleteWorkflow(user.id, channel.channelId, "YOUTUBE_LONG")
        }
    }

    fun simulateIncomingInstagramDM(senderHandle: String, messageText: String) {
        viewModelScope.launch {
            val user = youtubeDao.getActiveUser() ?: return@launch
            youtubeAutomationManager.handleIncomingDM(senderHandle, messageText, user.id)
        }
    }

    fun switchYouTubeUser(userId: String) {
        viewModelScope.launch {
            youtubeAutomationManager.switchActiveUser(userId)
        }
    }

    fun selectYouTubeChannel(channelId: String) {
        viewModelScope.launch {
            val user = youtubeDao.getActiveUser() ?: return@launch
            youtubeAutomationManager.selectChannelForUser(user.id, channelId)
        }
    }

    fun authorizeNewYouTubeChannel(title: String, handle: String, email: String) {
        viewModelScope.launch {
            val user = youtubeDao.getActiveUser() ?: return@launch
            youtubeAutomationManager.addAuthorizedChannel(user.id, title, handle, email)
        }
    }

    fun addNewYouTubeUser(name: String, email: String, role: String) {
        viewModelScope.launch {
            youtubeAutomationManager.addNewUserProfile(name, email, role)
        }
    }

    fun saveYouTubeSettings(settings: com.example.data.youtube.YouTubeAutomationSettingsEntity) {
        viewModelScope.launch {
            youtubeAutomationManager.updateSettings(settings)
        }
    }

    fun deleteYouTubeVideo(videoId: Long) {
        viewModelScope.launch {
            val user = youtubeDao.getActiveUser() ?: return@launch
            youtubeAutomationManager.deleteVideo(user.id, videoId)
        }
    }

    fun clearYouTubeLogs() {
        viewModelScope.launch {
            val user = youtubeDao.getActiveUser() ?: return@launch
            youtubeAutomationManager.clearLogs(user.id)
        }
    }

    fun dismissYouTubeProgress() {
        youtubeAutomationManager.dismissProgress()
    }

    private val _userProfile = MutableStateFlow<com.example.data.UserProfileEntity?>(null)
    val userProfile: StateFlow<com.example.data.UserProfileEntity?> = _userProfile.asStateFlow()

    private val _deviceDetail = MutableStateFlow<com.example.data.DeviceDetailEntity?>(null)
    val deviceDetail: StateFlow<com.example.data.DeviceDetailEntity?> = _deviceDetail.asStateFlow()

    // Cloud User Session, Credits, Subscriptions & Studio History (Google Sign-In for users; Direct Access for Owner)
    // Mobile number & OTP auth is intentionally disabled.
    private var activeSessionUid: String? = null
    private var cloudListenersJob: Job? = null

    private val _isOwnerSession = MutableStateFlow(false)
    val isOwnerSession: StateFlow<Boolean> = _isOwnerSession.asStateFlow()

    private val _cloudAccount = MutableStateFlow<UserAccountDoc?>(null)
    val cloudAccount: StateFlow<UserAccountDoc?> = _cloudAccount.asStateFlow()

    private val _googleUserName = MutableStateFlow("")
    val googleUserName: StateFlow<String> = _googleUserName.asStateFlow()

    private val _googleUserEmail = MutableStateFlow("")
    val googleUserEmail: StateFlow<String> = _googleUserEmail.asStateFlow()

    private val _voiceGenerations = MutableStateFlow<List<VoiceGenerationDoc>>(emptyList())
    val voiceGenerations: StateFlow<List<VoiceGenerationDoc>> = _voiceGenerations.asStateFlow()

    private val _videoGenerations = MutableStateFlow<List<VideoGenerationDoc>>(emptyList())
    val videoGenerations: StateFlow<List<VideoGenerationDoc>> = _videoGenerations.asStateFlow()

    private val _imageGenerations = MutableStateFlow<List<ImageGenerationDoc>>(emptyList())
    val imageGenerations: StateFlow<List<ImageGenerationDoc>> = _imageGenerations.asStateFlow()

    private val _creditTransactions = MutableStateFlow<List<CreditTransactionDoc>>(emptyList())
    val creditTransactions: StateFlow<List<CreditTransactionDoc>> = _creditTransactions.asStateFlow()

    private val _subscriptionHistory = MutableStateFlow<List<SubscriptionRecordDoc>>(emptyList())
    val subscriptionHistory: StateFlow<List<SubscriptionRecordDoc>> = _subscriptionHistory.asStateFlow()

    private val _youtubeInitialTab = MutableStateFlow(0)
    val youtubeInitialTab: StateFlow<Int> = _youtubeInitialTab.asStateFlow()

    // AI Chat Streaming State
    private val _streamingChatText = MutableStateFlow("")
    val streamingChatText: StateFlow<String> = _streamingChatText.asStateFlow()

    private val _isChatStreaming = MutableStateFlow(false)
    val isChatStreaming: StateFlow<Boolean> = _isChatStreaming.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()
    private var aiChatJob: Job? = null

    // AI Image Generation State (Gemini Nano Banana 2.1)
    private val _imagePrompt = MutableStateFlow(
        "Aarti standing under a glowing purple cherry blossom moonlit night sky, 3D anime illustration"
    )
    val imagePrompt: StateFlow<String> = _imagePrompt.asStateFlow()

    private val _selectedImageRatio = MutableStateFlow("1:1 Square")
    val selectedImageRatio: StateFlow<String> = _selectedImageRatio.asStateFlow()

    private val _imageGenState = MutableStateFlow<ImageGenUiState>(ImageGenUiState.Idle)
    val imageGenState: StateFlow<ImageGenUiState> = _imageGenState.asStateFlow()

    // Video Generation Progress State
    private val _videoGenerationProgress = MutableStateFlow(0f)
    val videoGenerationProgress: StateFlow<Float> = _videoGenerationProgress.asStateFlow()

    private val _videoGenerationStage = MutableStateFlow<String?>(null)
    val videoGenerationStage: StateFlow<String?> = _videoGenerationStage.asStateFlow()

    // Subscription Activation State
    private val _subscriptionProcessing = MutableStateFlow(false)
    val subscriptionProcessing: StateFlow<Boolean> = _subscriptionProcessing.asStateFlow()

    private val _subscriptionStatusMessage = MutableStateFlow<String?>(null)
    val subscriptionStatusMessage: StateFlow<String?> = _subscriptionStatusMessage.asStateFlow()

    private val _subscriptionError = MutableStateFlow<String?>(null)
    val subscriptionError: StateFlow<String?> = _subscriptionError.asStateFlow()

    val isFlashlightOn: StateFlow<Boolean> = phoneControlsManager.isFlashlightOn
    val isSilentModeOn: StateFlow<Boolean> = phoneControlsManager.isSilentModeOn

    val activeMode: StateFlow<AssistantMode> = assistantModeManager.activeMode
    val availableModes: StateFlow<List<AssistantMode>> = assistantModeManager.availableModes

    val securityLogs: StateFlow<List<SecurityLogEntry>> = securityLogger.logs
    val isGuardEnabled: StateFlow<Boolean> = phoneGuardManager.isGuardEnabled
    val isTouchGuardArmed: StateFlow<Boolean> = phoneGuardManager.isTouchGuardArmed
    val isRedEdgeAlertActive: StateFlow<Boolean> = phoneGuardManager.isRedEdgeAlertActive
    val blockedThreatsCount: StateFlow<Int> = phoneGuardManager.blockedThreatsCount
    val guardSensitivity: StateFlow<GuardSensitivity> = phoneGuardManager.sensitivity
    val lastGuardScanTime: StateFlow<Long> = phoneGuardManager.lastScanTime
    val isProactiveEnabled: StateFlow<Boolean> = proactiveEngine.isProactiveEnabled
    val proactiveInsight: StateFlow<String> = proactiveEngine.latestInsight
    val pendingConfirmation: StateFlow<PendingConfirmation?> = confirmationManager.pendingConfirmation

    private val navigationBackStack = ArrayDeque<Screen>()

    private val _currentScreen = MutableStateFlow<Screen>(Screen.Home)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    private val _isOnline = MutableStateFlow(networkHelper.isOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    // Assistant Master Controls
    private val _isAssistantEnabled = MutableStateFlow(apiKeyStorage.isAssistantEnabled())
    val isAssistantEnabled: StateFlow<Boolean> = _isAssistantEnabled.asStateFlow()

    private val _isLockScreenEnabled = MutableStateFlow(apiKeyStorage.isLockScreenEnabled())
    val isLockScreenEnabled: StateFlow<Boolean> = _isLockScreenEnabled.asStateFlow()

    // Always-Listening ("Hey Aarti") & Persisted Voice Tuning
    private val _isAlwaysListeningEnabled = MutableStateFlow(apiKeyStorage.isAlwaysListeningEnabled())
    val isAlwaysListeningEnabled: StateFlow<Boolean> = _isAlwaysListeningEnabled.asStateFlow()

    val wakeStatusInfo: StateFlow<AartiWakeStatusInfo> = AartiVoiceWakeService.statusInfo

    private val _selectedWakeWordId = MutableStateFlow(apiKeyStorage.getSelectedWakeWordId())
    val selectedWakeWordId: StateFlow<String> = _selectedWakeWordId.asStateFlow()

    private val _pauseOnBatterySaver = MutableStateFlow(apiKeyStorage.isAlwaysListenPauseOnBatterySaver())
    val pauseOnBatterySaver: StateFlow<Boolean> = _pauseOnBatterySaver.asStateFlow()

    private val _assistantVoicePitch = MutableStateFlow(apiKeyStorage.getVoicePitch())
    val assistantVoicePitch: StateFlow<Float> = _assistantVoicePitch.asStateFlow()

    private val _assistantVoiceSpeed = MutableStateFlow(apiKeyStorage.getVoiceSpeed())
    val assistantVoiceSpeed: StateFlow<Float> = _assistantVoiceSpeed.asStateFlow()

    private val _voiceVolume = MutableStateFlow(apiKeyStorage.getVoiceVolume())
    val voiceVolume: StateFlow<Float> = _voiceVolume.asStateFlow()

    private val _voiceLanguageMode = MutableStateFlow(
        com.example.util.SpeechLanguageMode.fromId(apiKeyStorage.getVoiceLanguageMode())
    )
    val voiceLanguageMode: StateFlow<com.example.util.SpeechLanguageMode> = _voiceLanguageMode.asStateFlow()

    private val _selectedEmotion = MutableStateFlow(
        com.example.controller.VoiceEmotion.fromId(apiKeyStorage.getVoiceEmotionId())
    )
    val selectedEmotion: StateFlow<com.example.controller.VoiceEmotion> = _selectedEmotion.asStateFlow()

    private val _useOnlineNeuralVoice = MutableStateFlow(apiKeyStorage.isOnlineNeuralVoicePreferred())
    val useOnlineNeuralVoice: StateFlow<Boolean> = _useOnlineNeuralVoice.asStateFlow()

    private val _isLabModeEnabled = MutableStateFlow(apiKeyStorage.isLabModeEnabled())
    val isLabModeEnabled: StateFlow<Boolean> = _isLabModeEnabled.asStateFlow()

    private val _voiceSynthesisMode = MutableStateFlow(
        VoiceSynthesisMode.entries.firstOrNull {
            it.name.equals(apiKeyStorage.getVoiceSynthesisModeId(), ignoreCase = true)
        } ?: VoiceSynthesisMode.NATURAL_AI
    )
    val voiceSynthesisMode: StateFlow<VoiceSynthesisMode> = _voiceSynthesisMode.asStateFlow()

    val voiceEngineLabel: StateFlow<String> = ttsManager.activeEngineLabel
    val activeVoiceEngineType: StateFlow<com.example.util.ActiveVoiceEngineType> = ttsManager.activeEngineType
    val voiceSessionTurnCount: StateFlow<Int> = ttsManager.sessionTurnCount
    val voiceSessionLogs: StateFlow<List<com.example.util.VoiceSessionEvent>> = ttsManager.voiceSessionLogs
    val isSynthesizingNeuralVoice: StateFlow<Boolean> = ttsManager.isSynthesizingNeural
    val neuralQuotaStatus: StateFlow<String?> = ttsManager.quotaStatusInfo
    val neuralVoiceError: StateFlow<String?> = ttsManager.lastVoiceError

    // DG AI App Lock + Salted PIN Fallback
    private val _isAppLockEnabled = MutableStateFlow(apiKeyStorage.isAppLockEnabled())
    val isAppLockEnabled: StateFlow<Boolean> = _isAppLockEnabled.asStateFlow()

    private val _isAppUnlocked = MutableStateFlow(!apiKeyStorage.isAppLockEnabled())
    val isAppUnlocked: StateFlow<Boolean> = _isAppUnlocked.asStateFlow()

    private val _hasAppPin = MutableStateFlow(apiKeyStorage.hasAppPin())
    val hasAppPin: StateFlow<Boolean> = _hasAppPin.asStateFlow()

    private val _appLockStatusError = MutableStateFlow<String?>(null)
    val appLockStatusError: StateFlow<String?> = _appLockStatusError.asStateFlow()

    private val _assistantState = MutableStateFlow(AssistantState.IDLE)
    val assistantState: StateFlow<AssistantState> = _assistantState.asStateFlow()

    private val _userSpokenText = MutableStateFlow("")
    val userSpokenText: StateFlow<String> = _userSpokenText.asStateFlow()

    private val _assistantResponseText = MutableStateFlow(
        "नमस्ते! मैं आरती इंडिया हूँ। बताइए, आज मैं आपकी क्या मदद कर सकती हूँ?"
    )
    val assistantResponseText: StateFlow<String> = _assistantResponseText.asStateFlow()

    private val _attachedPhotoBitmap = MutableStateFlow<Bitmap?>(null)
    val attachedPhotoBitmap: StateFlow<Bitmap?> = _attachedPhotoBitmap.asStateFlow()

    private val _executedAction = MutableStateFlow<DgAction?>(null)
    val executedAction: StateFlow<DgAction?> = _executedAction.asStateFlow()

    private val _assistantError = MutableStateFlow<String?>(null)
    val assistantError: StateFlow<String?> = _assistantError.asStateFlow()

    private val _textCommandInput = MutableStateFlow("")
    val textCommandInput: StateFlow<String> = _textCommandInput.asStateFlow()

    val isAudioPlaying: StateFlow<Boolean> = ttsManager.isPlaying
    val speechAmplitude: StateFlow<Float> = ttsManager.speechAmplitude

    // Voice Input Recognition Manager
    private val voiceInputManager: VoiceInputManager = VoiceInputManager(
        context = application,
        onResult = { recognizedText ->
            processCommand(recognizedText)
        }
    )

    val isListening: StateFlow<Boolean> = voiceInputManager.isListening
    val rmsVolume: StateFlow<Float> = voiceInputManager.rmsDb
    val livePartialText: StateFlow<String> = voiceInputManager.partialText
    val isRecognitionAvailable: Boolean = voiceInputManager.isRecognitionAvailable
    val voiceErrorCategory: StateFlow<VoiceErrorCategory> = voiceInputManager.errorCategory
    val isSoftVoicePrompt: StateFlow<Boolean> = voiceInputManager.isSoftPrompt
    val speechStatusText: StateFlow<String> = voiceInputManager.speechStatusText
    val voiceErrorMessage: StateFlow<String?> = voiceInputManager.errorMessage

    // API Key State
    private val _isApiKeyConfigured = MutableStateFlow(apiKeyStorage.isConfigured())
    val isApiKeyConfigured: StateFlow<Boolean> = _isApiKeyConfigured.asStateFlow()

    private val _showApiKeyDialog = MutableStateFlow(false)
    val showApiKeyDialog: StateFlow<Boolean> = _showApiKeyDialog.asStateFlow()

    private val _showInstallDialog = MutableStateFlow(false)
    val showInstallDialog: StateFlow<Boolean> = _showInstallDialog.asStateFlow()

    private val _currentApiKeyInput = MutableStateFlow(apiKeyStorage.getApiKey())
    val currentApiKeyInput: StateFlow<String> = _currentApiKeyInput.asStateFlow()

    private val _backendStatusMessage = MutableStateFlow<String?>(null)
    val backendStatusMessage: StateFlow<String?> = _backendStatusMessage.asStateFlow()

    // Voice Studio State
    private val _voicePrompt = MutableStateFlow("नमस्ते! डीजी एआई के प्राकृतिक हिंदी वॉइस स्टूडियो में आपका स्वागत है।")
    val voicePrompt: StateFlow<String> = _voicePrompt.asStateFlow()

    private val _selectedPersona = MutableStateFlow("Cute Female Voice (Aarti)")
    val selectedPersona: StateFlow<String> = _selectedPersona.asStateFlow()

    private val _selectedTone = MutableStateFlow("Caring")
    val selectedTone: StateFlow<String> = _selectedTone.asStateFlow()

    private val _voicePitch = MutableStateFlow(1.0f)
    val voicePitch: StateFlow<Float> = _voicePitch.asStateFlow()

    private val _voiceSpeed = MutableStateFlow(1.0f)
    val voiceSpeed: StateFlow<Float> = _voiceSpeed.asStateFlow()

    private val _isGeneratingVoice = MutableStateFlow(false)
    val isGeneratingVoice: StateFlow<Boolean> = _isGeneratingVoice.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private val _generatedScript = MutableStateFlow<String?>(null)
    val generatedScript: StateFlow<String?> = _generatedScript.asStateFlow()

    // Video Studio State
    private val _videoPrompt = MutableStateFlow("Futuristic neon metropolis with glowing flying vehicles in twilight")
    val videoPrompt: StateFlow<String> = _videoPrompt.asStateFlow()

    private val _selectedStyle = MutableStateFlow("Cinematic 8K")
    val selectedStyle: StateFlow<String> = _selectedStyle.asStateFlow()

    private val _selectedRatio = MutableStateFlow("16:9 Landscape")
    val selectedRatio: StateFlow<String> = _selectedRatio.asStateFlow()

    private val _durationSeconds = MutableStateFlow(10)
    val durationSeconds: StateFlow<Int> = _durationSeconds.asStateFlow()

    private val _isGeneratingVideo = MutableStateFlow(false)
    val isGeneratingVideo: StateFlow<Boolean> = _isGeneratingVideo.asStateFlow()

    private val _videoError = MutableStateFlow<String?>(null)
    val videoError: StateFlow<String?> = _videoError.asStateFlow()

    private val _generatedVideo = MutableStateFlow<VideoGenerationResult?>(null)
    val generatedVideo: StateFlow<VideoGenerationResult?> = _generatedVideo.asStateFlow()

    private val _isVideoPlaying = MutableStateFlow(false)
    val isVideoPlaying: StateFlow<Boolean> = _isVideoPlaying.asStateFlow()

    private val _videoProgress = MutableStateFlow(0f)
    val videoProgress: StateFlow<Float> = _videoProgress.asStateFlow()

    private var videoPlaybackJob: Job? = null

    private val _observationPhase = MutableStateFlow(AssistantObservationPhase.IDLE)
    val observationPhase: StateFlow<AssistantObservationPhase> = _observationPhase.asStateFlow()

    private var activeCommandJob: Job? = null
    private val activeCommandRequestId = AtomicLong(0L)
    private var lastCommandNormalized: String = ""
    private var lastCommandElapsedMs: Long = 0L
    private val activePhotoRequestId = AtomicLong(0L)
    private var lastPhotoInstruction: String? = null
    private val pendingFollowUpListenAfterSpeech = AtomicBoolean(false)
    private var lastWakeBroadcastKey: String = ""
    private var lastWakeBroadcastElapsedMs: Long = 0L
    private var lastNotificationKey: String = ""
    private var lastNotificationElapsedMs: Long = 0L

    private fun restingObservationPhase(): AssistantObservationPhase {
        return if (_isAlwaysListeningEnabled.value) {
            AssistantObservationPhase.WAITING
        } else {
            AssistantObservationPhase.IDLE
        }
    }

    private fun handleSpeechCompleted() {
        AartiVoiceWakeService.setForegroundAudioBusy(voiceInputManager.isListening.value)
        if (pendingFollowUpListenAfterSpeech.compareAndSet(true, false) &&
            _isAssistantEnabled.value &&
            !voiceInputManager.isListening.value
        ) {
            _assistantState.value = AssistantState.LISTENING
            _observationPhase.value = AssistantObservationPhase.OBSERVING
            voiceInputManager.startListening()
            return
        }
        if (_assistantState.value == AssistantState.SPEAKING) {
            _assistantState.value = AssistantState.IDLE
        }
        if (_observationPhase.value == AssistantObservationPhase.RESPONDING) {
            _observationPhase.value = restingObservationPhase()
        }
    }

    internal fun simulateSpeechFinishedForTest() {
        handleSpeechCompleted()
    }

    init {
        aartiVoiceManager.selectVoiceById(apiKeyStorage.getPreferredVoiceId())
        _observationPhase.value = restingObservationPhase()

        viewModelScope.launch {
            networkHelper.networkStatusFlow.collectLatest { online ->
                _isOnline.value = online
                ttsManager.onNetworkStatusChanged(
                    isOnline = online,
                    persona = aartiVoiceManager.currentVoice.value,
                    languageMode = _voiceLanguageMode.value,
                    preferNeuralCloud = _isLabModeEnabled.value ||
                        (_useOnlineNeuralVoice.value && _voiceSynthesisMode.value == VoiceSynthesisMode.NATURAL_AI)
                )
            }
        }

        viewModelScope.launch {
            voiceInputManager.isListening.collectLatest { listening ->
                AartiVoiceWakeService.setForegroundAudioBusy(listening || ttsManager.isPlaying.value)
                if (listening) {
                    _assistantState.value = AssistantState.LISTENING
                    _observationPhase.value = AssistantObservationPhase.OBSERVING
                } else if (_assistantState.value == AssistantState.LISTENING) {
                    _assistantState.value = AssistantState.IDLE
                    _observationPhase.value = restingObservationPhase()
                }
            }
        }

        viewModelScope.launch {
            voiceInputManager.errorMessage.collectLatest { err ->
                if (err != null) {
                    val category = voiceInputManager.errorCategory.value
                    if (category == VoiceErrorCategory.NO_SPEECH || category == VoiceErrorCategory.RECOGNIZER_BUSY) {
                        // Soft recovery: Do NOT throw fatal error screen; keep state as IDLE with retry button
                        _assistantError.value = null
                        if (_assistantState.value == AssistantState.LISTENING) {
                            _assistantState.value = AssistantState.IDLE
                            _observationPhase.value = restingObservationPhase()
                        }
                    } else if (category == VoiceErrorCategory.NONE) {
                        _assistantError.value = null
                    } else {
                        // Distinct handling for Network, Microphone/Hardware, Permission, Service Unavailable
                        _assistantError.value = err
                        _assistantState.value = AssistantState.ERROR
                        _observationPhase.value = restingObservationPhase()
                    }
                } else {
                    _assistantError.value = null
                }
            }
        }

        ttsManager.onSpeechFinishedListener = {
            handleSpeechCompleted()
        }

        viewModelScope.launch {
            ttsManager.isPlaying.collectLatest { playing ->
                AartiVoiceWakeService.setForegroundAudioBusy(playing || voiceInputManager.isListening.value)
                if (playing) {
                    // Self-trigger prevention: automatically mute/stop microphone during TTS speech
                    voiceInputManager.stopListening()
                    _assistantState.value = AssistantState.SPEAKING
                    _observationPhase.value = AssistantObservationPhase.RESPONDING
                } else if (_assistantState.value == AssistantState.SPEAKING) {
                    handleSpeechCompleted()
                }
            }
        }

        viewModelScope.launch {
            userDao.getUserProfile().collectLatest { profile ->
                _userProfile.value = profile
            }
        }

        viewModelScope.launch {
            userDao.getDeviceDetail().collectLatest { detail ->
                if (detail == null) {
                    val defaultDetail = com.example.data.AppDatabase.createDefaultDeviceDetail()
                    userDao.saveDeviceDetail(defaultDetail)
                    _deviceDetail.value = defaultDetail
                } else {
                    _deviceDetail.value = detail
                }
            }
        }
    }

    fun setVoiceSynthesisMode(mode: VoiceSynthesisMode) {
        _voiceSynthesisMode.value = mode
        apiKeyStorage.setVoiceSynthesisModeId(mode.name)
    }

    /**
     * Toggles strict Lab Mode voice lock without mutating the active voice persona, pitch, speed,
     * language mode, or emotional expression. When ON, silent fallback to Android TTS is disabled.
     */
    fun setLabModeEnabled(enabled: Boolean) {
        _isLabModeEnabled.value = enabled
        apiKeyStorage.setLabModeEnabled(enabled)
        ttsManager.clearVoiceError()
        if (enabled && _isOnline.value) {
            ttsManager.ensureQuotaRecoveryIfDue(
                persona = aartiVoiceManager.currentVoice.value,
                languageMode = _voiceLanguageMode.value,
                isOnline = true,
                preferNeuralCloud = true
            )
        }
    }

    fun retryLastNaturalSpeech() {
        ttsManager.clearVoiceError()
        if (ttsManager.retryLastSpeech(_isOnline.value)) {
            _assistantState.value = AssistantState.SPEAKING
        }
    }

    fun playLastSpeechWithDeviceVoiceOnce() {
        ttsManager.clearVoiceError()
        if (ttsManager.speakLastWithDeviceVoiceOnce()) {
            _assistantState.value = AssistantState.SPEAKING
        }
    }

    fun dismissNeuralVoiceError() {
        ttsManager.clearVoiceError()
    }

    internal fun setOnlineStatusForTest(online: Boolean) {
        _isOnline.value = online
        ttsManager.onNetworkStatusChanged(
            isOnline = online,
            persona = aartiVoiceManager.currentVoice.value,
            languageMode = _voiceLanguageMode.value,
            preferNeuralCloud = _isLabModeEnabled.value ||
                (_useOnlineNeuralVoice.value && _voiceSynthesisMode.value == VoiceSynthesisMode.NATURAL_AI)
        )
    }

    internal fun getTtsManagerForTest(): TtsManager = ttsManager

    // Navigation Backstack
    fun navigateTo(screen: Screen) {
        val current = _currentScreen.value
        if (screen == current) return
        if (screen == Screen.Home) {
            navigationBackStack.clear()
        } else {
            if (navigationBackStack.lastOrNull() != current) {
                navigationBackStack.addLast(current)
            }
        }
        _currentScreen.value = screen
    }

    fun navigateBack() {
        ttsManager.stop()
        stopVideoPlayback()
        voiceInputManager.stopListening()
        _isGestureControlVoiceActivated.value = false
        _currentScreen.value = navigationBackStack.removeLastOrNull() ?: Screen.Home
    }

    fun checkNetwork() {
        _isOnline.value = networkHelper.isOnline()
    }

    // Assistant Master Controls
    fun setAssistantEnabled(enabled: Boolean) {
        _isAssistantEnabled.value = enabled
        apiKeyStorage.setAssistantEnabled(enabled)
        if (!enabled) {
            pendingFollowUpListenAfterSpeech.set(false)
            activeCommandRequestId.incrementAndGet()
            activeCommandJob?.cancel()
            voiceInputManager.stopListening()
            ttsManager.stop()
            _assistantState.value = AssistantState.IDLE
            _observationPhase.value = AssistantObservationPhase.IDLE
        } else {
            _observationPhase.value = restingObservationPhase()
        }
    }

    fun setLockScreenEnabled(enabled: Boolean) {
        _isLockScreenEnabled.value = enabled
        apiKeyStorage.setLockScreenEnabled(enabled)
    }

    // Voice Command Listening
    fun toggleListening() {
        if (!_isAssistantEnabled.value) {
            _assistantError.value = "DG AI Assistant is currently turned OFF. Turn it ON to speak."
            return
        }

        if (voiceInputManager.isListening.value) {
            voiceInputManager.stopListening()
            _assistantState.value = AssistantState.IDLE
        } else {
            ttsManager.stop()
            ttsManager.warmUpNeuralEngine(aartiVoiceManager.currentVoice.value.geminiVoiceName)
            aiStudioService.warmUpModels()
            _assistantError.value = null
            _assistantState.value = AssistantState.LISTENING
            voiceInputManager.startListening()
        }
    }

    fun stopListening() {
        pendingFollowUpListenAfterSpeech.set(false)
        voiceInputManager.stopListening()
        if (_assistantState.value == AssistantState.LISTENING) {
            _assistantState.value = AssistantState.IDLE
        }
        _observationPhase.value = restingObservationPhase()
    }

    /**
     * Resets speech recognizer lifecycle, clears all transient error states,
     * and restarts speech recognition with Hindi/English listening.
     */
    fun retryListening() {
        if (!_isAssistantEnabled.value) {
            _assistantError.value = "DG AI Assistant बंद है। उपयोग करने के लिए इसे चालू करें।"
            return
        }
        ttsManager.stop()
        _assistantError.value = null
        _assistantState.value = AssistantState.LISTENING
        voiceInputManager.resetAndRetry()
    }

    fun updateTextCommandInput(text: String) {
        _textCommandInput.value = text
    }

    fun submitTextCommand() {
        val query = _textCommandInput.value.trim()
        if (query.isNotBlank()) {
            _textCommandInput.value = ""
            processCommand(query)
        }
    }

    fun onPhotoSelected(uri: Uri, userInstruction: String = "") {
        val context = getApplication<Application>()
        _assistantError.value = null
        _assistantState.value = AssistantState.THINKING
        viewModelScope.launch {
            val decoded = decodeSafeSampledBitmap(context, uri, maxDim = 1280)
            if (decoded == null) {
                val msg = "यह फोटो खुल नहीं पा रही है। कृपया कोई दूसरी साफ फोटो चुनें।"
                _assistantResponseText.value = msg
                _assistantState.value = AssistantState.SPEAKING
                speakWithCurrentVoice(msg)
                return@launch
            }
            onBitmapAttached(decoded, userInstruction)
        }
    }

    private var photoAnalysisJob: Job? = null

    fun onBitmapAttached(bitmap: Bitmap, userInstruction: String = "") {
        _attachedPhotoBitmap.value = bitmap
        _assistantError.value = null
        analyzeAttachedPhoto(userInstruction)
    }

    fun selectMoodMode(mode: AartiMoodMode, speakGreeting: Boolean = true) {
        _activeMood.value = mode
        personalSpaceStorage.saveMoodId(mode.id)
        val mappedEmotion = com.example.controller.VoiceEmotion.fromMoodMode(mode)
        _selectedEmotion.value = mappedEmotion
        apiKeyStorage.setVoiceEmotionId(mappedEmotion.id)
        _selectedTone.value = mappedEmotion.label
        _assistantError.value = null
        if (speakGreeting) {
            ttsManager.stop()
            _assistantResponseText.value = mode.greetingHindi
            _assistantState.value = AssistantState.SPEAKING
            speakWithCurrentVoice(mode.greetingHindi)
        }
    }

    fun addJournalEntry(title: String, content: String) {
        val cleanContent = content.trim()
        if (cleanContent.isBlank()) return
        val entry = JournalEntryItem(
            id = System.currentTimeMillis(),
            title = title.trim().ifBlank { "My Note" },
            content = cleanContent,
            moodTag = "${_activeMood.value.title} ${_activeMood.value.emoji}",
            timestamp = System.currentTimeMillis()
        )
        val updated = listOf(entry) + _journalEntries.value
        _journalEntries.value = updated
        personalSpaceStorage.saveJournalEntries(updated)
    }

    fun deleteJournalEntry(id: Long) {
        val updated = _journalEntries.value.filterNot { it.id == id }
        _journalEntries.value = updated
        personalSpaceStorage.saveJournalEntries(updated)
    }

    fun addMemory(note: String, category: String = "Personal") {
        val clean = note.trim()
        if (clean.isBlank()) return
        val item = MemoryItem(
            id = System.currentTimeMillis(),
            note = clean,
            category = category.trim().ifBlank { "Personal" },
            timestamp = System.currentTimeMillis()
        )
        val updated = listOf(item) + _memories.value
        _memories.value = updated
        personalSpaceStorage.saveMemories(updated)
    }

    fun deleteMemory(id: Long) {
        val updated = _memories.value.filterNot { it.id == id }
        _memories.value = updated
        personalSpaceStorage.saveMemories(updated)
    }

    fun appendChatRecord(isUser: Boolean, text: String) {
        val clean = text.trim()
        if (clean.isBlank()) return
        val item = ChatHistoryItem(
            id = System.currentTimeMillis() + (if (isUser) 0L else 1L),
            isUser = isUser,
            text = clean,
            moodTitle = _activeMood.value.title,
            timestamp = System.currentTimeMillis()
        )
        val updated = (_chatHistory.value + item).takeLast(60)
        _chatHistory.value = updated
        personalSpaceStorage.saveChatHistory(updated)
    }

    fun clearChatHistory() {
        _chatHistory.value = emptyList()
        personalSpaceStorage.saveChatHistory(emptyList())
    }

    fun analyzeAttachedPhoto(userInstruction: String = "") {
        val bitmap = _attachedPhotoBitmap.value ?: return
        val normalizedInstruction = userInstruction.trim()
        if (photoAnalysisJob?.isActive == true && lastPhotoInstruction == normalizedInstruction) {
            return
        }
        lastPhotoInstruction = normalizedInstruction
        photoAnalysisJob?.cancel()
        val requestId = activePhotoRequestId.incrementAndGet()
        pendingFollowUpListenAfterSpeech.set(false)
        _assistantState.value = AssistantState.THINKING
        _observationPhase.value = AssistantObservationPhase.PROCESSING
        ttsManager.stop()
        photoAnalysisJob = viewModelScope.launch {
            val apiKey = apiKeyStorage.getApiKey()
            val result = withTimeoutOrNull(22_000L) {
                aiStudioService.analyzePhotoFastHindi(
                    bitmap = bitmap,
                    userInstruction = normalizedInstruction,
                    activeMood = _activeMood.value,
                    customApiKey = apiKey
                )
            }
            if (requestId != activePhotoRequestId.get() || _attachedPhotoBitmap.value == null) return@launch
            _backendStatusMessage.value = null
            val reply = result?.getOrNull()?.takeIf { it.isNotBlank() }
                ?: "मैंने आपकी फ़ोटो प्यार से देख ली है। बताइए न, आप इस फ़ोटो के बारे में क्या जानना या करवाना चाहते हैं?"
            _assistantResponseText.value = reply
            appendChatRecord(isUser = false, text = reply)
            _assistantState.value = AssistantState.SPEAKING
            _observationPhase.value = AssistantObservationPhase.RESPONDING
            speakWithCurrentVoice(reply)
        }
    }

    fun clearAttachedPhoto() {
        activePhotoRequestId.incrementAndGet()
        lastPhotoInstruction = null
        photoAnalysisJob?.cancel()
        photoAnalysisJob = null
        _attachedPhotoBitmap.value = null
        _backendStatusMessage.value = null
        if (_assistantState.value == AssistantState.THINKING) {
            _assistantState.value = AssistantState.IDLE
            _observationPhase.value = restingObservationPhase()
        }
    }

    private fun decodeSafeSampledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            var inSample = 1
            while ((bounds.outWidth / inSample) > maxDim * 2 || (bounds.outHeight / inSample) > maxDim * 2) {
                inSample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = inSample }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Core Command Interpreter for Hindi, English, and Hinglish.
     * Integrates with IntentController as orchestrator for Voice/Video studios, Universal Apps,
     * Phone Guard, Proactive Engine, uploaded Photo Understanding, and Gemini conversational AI.
     */
    fun processCommand(commandText: String) {
        val cleanCommand = commandText.trim()
        if (cleanCommand.isBlank()) return

        if (!_isAssistantEnabled.value) {
            _assistantError.value = "DG AI Assistant बंद है। उपयोग करने के लिए इसे चालू करें।"
            return
        }

        val normalizedCmd = cleanCommand.lowercase()
        val nowElapsed = SystemClock.elapsedRealtime()
        if (normalizedCmd == lastCommandNormalized &&
            (nowElapsed - lastCommandElapsedMs) in 0L until 1_500L
        ) {
            return
        }
        lastCommandNormalized = normalizedCmd
        lastCommandElapsedMs = nowElapsed
        pendingFollowUpListenAfterSpeech.set(false)
        activeCommandJob?.cancel()
        val requestId = activeCommandRequestId.incrementAndGet()

        _userSpokenText.value = cleanCommand
        appendChatRecord(isUser = true, text = cleanCommand)
        _assistantError.value = null
        _assistantState.value = AssistantState.THINKING
        _observationPhase.value = AssistantObservationPhase.PROCESSING
        ttsManager.stop()

        val matchedMood = AartiMoodMode.findByVoiceQuery(cleanCommand)
        if (matchedMood != null) {
            selectMoodMode(matchedMood, speakGreeting = true)
            _observationPhase.value = AssistantObservationPhase.RESPONDING
            appendChatRecord(isUser = false, text = matchedMood.greetingHindi)
            return
        }

        val lowerCmd = normalizedCmd
        if (lowerCmd.contains("photo hatao") || lowerCmd.contains("remove photo") ||
            lowerCmd.contains("clear photo") || lowerCmd.contains("फोटो हटाओ")
        ) {
            clearAttachedPhoto()
            val msg = "ठीक है, मैंने फोटो संदर्भ हटा दिया है।"
            _assistantResponseText.value = msg
            appendChatRecord(isUser = false, text = msg)
            _assistantState.value = AssistantState.SPEAKING
            _observationPhase.value = AssistantObservationPhase.RESPONDING
            speakWithCurrentVoice(msg)
            return
        }

        activeCommandJob = viewModelScope.launch {
            // Step 0A: Care & Emotion Handling
            val careReply = aartiAssistantCareService.analyzeEmotionAndCare(cleanCommand)
            if (careReply != null) {
                _assistantResponseText.value = careReply
                _assistantState.value = AssistantState.SPEAKING
                speakWithCurrentVoice(careReply)
                return@launch
            }

            // Step 0B: Voice Switch by Voice Command (2 Natural Human-Like Voices)
            val (isVoiceSwitch, voicePersona) = aartiVoiceManager.selectVoiceByCommand(cleanCommand)
            if (isVoiceSwitch) {
                apiKeyStorage.setPreferredVoiceId(voicePersona.id)
                _assistantVoicePitch.value = voicePersona.pitch
                _assistantVoiceSpeed.value = voicePersona.speechRate
                _selectedPersona.value = voicePersona.name
                apiKeyStorage.setVoicePitch(voicePersona.pitch)
                apiKeyStorage.setVoiceSpeed(voicePersona.speechRate)
                val verb = if (voicePersona.gender == "Male") "करूँगा" else "करूँगी"
                val reply = "जी बिल्कुल, अब मैं ${voicePersona.name} की आवाज़ में बात $verb। ${voicePersona.sampleGreeting}"
                _assistantResponseText.value = reply
                _assistantState.value = AssistantState.SPEAKING
                speakWithCurrentVoice(reply)
                return@launch
            }

            // Step 0C: Ongoing Message Reply Assistant
            val (isReplyHandled, replyOutcome) = aartiAssistantCareService.handleReplyInput(cleanCommand)
            if (isReplyHandled) {
                _assistantResponseText.value = replyOutcome
                _assistantState.value = AssistantState.SPEAKING
                speakWithCurrentVoice(replyOutcome)
                return@launch
            }

            // Step 1: Controller Intent Processing (Universal Apps, Phone Guard, Proactive, Time/Date, Wake Lock)
            when (
                val intentRes = intentController.processIntent(
                    rawCommand = cleanCommand,
                    onNavigateBack = { navigateBack() },
                    isOwnerAuthorized = _isOwnerSession.value
                )
            ) {
                is ControllerIntentResult.BlockedByGuard -> {
                    _assistantResponseText.value = intentRes.reason
                    _assistantError.value = intentRes.reason
                    _assistantState.value = AssistantState.SPEAKING
                    speakWithCurrentVoice(intentRes.reason)
                    return@launch
                }
                is ControllerIntentResult.ConfirmationRequired -> {
                    confirmationManager.requestConfirmation(
                        title = intentRes.title,
                        description = intentRes.description,
                        onConfirm = intentRes.onConfirm
                    )
                    val reply = "कृपया स्क्रीन पर पुष्टि करें।"
                    _assistantResponseText.value = reply
                    _assistantState.value = AssistantState.SPEAKING
                    speakWithCurrentVoice(reply)
                    return@launch
                }
                is ControllerIntentResult.SpokenSuccess -> {
                    when (intentRes.toolId) {
                        "VOICE_WAKE_UNLOCK" -> {
                            val cfg = _fingerprintWallpaperConfig.value
                            val spoken = if (cfg.voiceLockAutomationEnabled) {
                                _pendingWakeUnlockTrigger.value = true
                                "जी, स्क्रीन अनलॉक प्रक्रिया शुरू कर रही हूँ। कृपया अपना पिन, पैटर्न या फ़िंगरप्रिंट सत्यापित करें।"
                            } else {
                                "Voice Lock Automation बंद है। कृपया Settings में इसे चालू करें।"
                            }
                            _assistantResponseText.value = spoken
                            _assistantState.value = AssistantState.SPEAKING
                            speakWithCurrentVoice(spoken)
                            return@launch
                        }
                        "WALLPAPER_CHANGE_NOW" -> {
                            val updated = changeWallpaperNow()
                            val pattern = com.example.wallpaper.FingerprintPatternCatalog.getPattern(updated.currentPatternId)
                            val spoken = "लाइव वॉलपेपर बदल दिया गया है: ${pattern.name}."
                            _assistantResponseText.value = spoken
                            _assistantState.value = AssistantState.SPEAKING
                            speakWithCurrentVoice(spoken)
                            return@launch
                        }
                        "OPEN_WALLPAPER_PREVIEW" -> {
                            navigateTo(Screen.WallpaperPreview)
                            val spoken = "फिंगरप्रिंट लाइव वॉलपेपर प्रीव्यू खोल दिया गया है।"
                            _assistantResponseText.value = spoken
                            _assistantState.value = AssistantState.SPEAKING
                            speakWithCurrentVoice(spoken)
                            return@launch
                        }
                        "OPEN_GESTURE_PARTICLES" -> {
                            openGestureParticles(
                                mode = com.example.gesture.GestureStudioMode.LIVE_CAMERA,
                                gesture = com.example.gesture.HandGestureType.OPEN_HAND
                            )
                            val spoken = "आरती 3D जेस्चर और 5,000 पार्टिकल एनीमेशन स्टूडियो खोल दिया गया है।"
                            _assistantResponseText.value = spoken
                            _assistantState.value = AssistantState.SPEAKING
                            speakWithCurrentVoice(spoken)
                            return@launch
                        }
                        "GESTURE_CONTROL_ON" -> {
                            activateGestureControlByVoice()
                            val hasCamera = androidx.core.content.ContextCompat.checkSelfPermission(
                                getApplication(),
                                android.Manifest.permission.CAMERA
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                            val spoken = if (hasCamera) {
                                "जी, जेस्चर कंट्रोल चालू कर दिया गया है और हैंड ट्रैकिंग अपने आप शुरू हो रही है। अब आप हाथों से पार्टिकल्स कंट्रोल कर सकते हैं।"
                            } else {
                                "जी, जेस्चर कंट्रोल खोल दिया गया है। हैंड ट्रैकिंग शुरू करने के लिए कृपया कैमरा अनुमति दें।"
                            }
                            _assistantResponseText.value = spoken
                            _assistantState.value = AssistantState.SPEAKING
                            speakWithCurrentVoice(spoken)
                            return@launch
                        }
                        "GESTURE_CONTROL_OFF" -> {
                            deactivateGestureControlByVoice()
                            val spoken = "ठीक है, जेस्चर कंट्रोल और हैंड ट्रैकिंग बंद कर दी गई है और कैमरा रिलीज़ कर दिया गया है।"
                            _assistantResponseText.value = spoken
                            _assistantState.value = AssistantState.SPEAKING
                            speakWithCurrentVoice(spoken)
                            return@launch
                        }
                        "OPEN_GESTURE_TEST_MODE" -> {
                            openGestureParticles(
                                mode = com.example.gesture.GestureStudioMode.TEST_MODE,
                                gesture = com.example.gesture.HandGestureType.OPEN_HAND
                            )
                            val spoken = "जेस्चर टेस्ट मोड शुरू कर दिया गया है। अब आप सभी 5,000 पार्टिकल इफेक्ट्स टेस्ट कर सकते हैं।"
                            _assistantResponseText.value = spoken
                            _assistantState.value = AssistantState.SPEAKING
                            speakWithCurrentVoice(spoken)
                            return@launch
                        }
                        "NEON_LIGHTS_ON" -> _isNeonLightsEnabled.value = true
                        "NEON_LIGHTS_OFF" -> _isNeonLightsEnabled.value = false
                        "MASTER_AUTOMATION_ON" -> {
                            activateMasterAutomationVoice()
                            return@launch
                        }
                        "MASTER_AUTOMATION_OFF" -> {
                            stopMasterAutomationVoice()
                            return@launch
                        }
                        "INSTAGRAM_AUTOMATION_ON" -> {
                            activateInstagramAutomationVoice()
                            return@launch
                        }
                        "YOUTUBE_AUTOMATION_ON" -> {
                            activateYouTubeAutomationVoice()
                            return@launch
                        }
                        "YOUTUBE_AUTOMATION_OFF" -> {
                            stopMasterAutomationVoice()
                            return@launch
                        }
                        "PAUSE_ACTION" -> aiTaskExecutor.pauseActiveTask()
                        "RESUME_ACTION" -> aiTaskExecutor.resumeActiveTask()
                        "CANCEL_ACTION" -> aiTaskExecutor.cancelActiveTask()
                        "AI_TASK_EXECUTE" -> {
                            executeAiTask(intentRes.response)
                            return@launch
                        }
                    }
                    if (requestId != activeCommandRequestId.get()) return@launch
                    _assistantResponseText.value = intentRes.response
                    _assistantState.value = AssistantState.SPEAKING
                    _observationPhase.value = AssistantObservationPhase.RESPONDING
                    speakWithCurrentVoice(intentRes.response)
                    return@launch
                }
                is ControllerIntentResult.UnhandledIntent -> {
                    val apiKey = apiKeyStorage.getApiKey()
                    val activePhoto = _attachedPhotoBitmap.value
                    val currentMood = _activeMood.value
                    val aiResult = withTimeoutOrNull(20_000L) {
                        if (activePhoto != null) {
                            aiStudioService.analyzePhotoFastHindi(
                                bitmap = activePhoto,
                                userInstruction = cleanCommand,
                                activeMood = currentMood,
                                customApiKey = apiKey
                            )
                        } else {
                            aiStudioService.askAssistantFastHindi(
                                userQuery = cleanCommand,
                                activeMood = currentMood,
                                customApiKey = apiKey,
                                userContext = _globalUserContext.value
                            )
                        }
                    }

                    if (requestId != activeCommandRequestId.get()) return@launch
                    _backendStatusMessage.value = null

                    val response = aiResult?.getOrNull()?.takeIf { it.isNotBlank() }
                        ?: geminiService.getLocalAssistantReply(
                            query = cleanCommand,
                            activeMood = currentMood,
                            hindiOnly = true
                        )
                    _assistantResponseText.value = response
                    appendChatRecord(isUser = false, text = response)
                    _executedAction.value = DgAction.UnknownAction
                    _assistantState.value = AssistantState.SPEAKING
                    _observationPhase.value = AssistantObservationPhase.RESPONDING
                    speakWithCurrentVoice(response)
                }
            }
        }
    }

    // Phone Guard Controls
    fun setPhoneGuardEnabled(enabled: Boolean) {
        phoneGuardManager.setGuardEnabled(enabled)
    }

    fun setGuardSensitivity(sens: GuardSensitivity) {
        phoneGuardManager.setSensitivity(sens)
    }

    fun runPhoneGuardScan(): String {
        return phoneGuardManager.triggerSecurityScan()
    }

    fun simulateSuspiciousActivity(): String {
        return phoneGuardManager.simulateSuspiciousActivityTest()
    }

    // Proactive Engine Controls
    fun setProactiveEnabled(enabled: Boolean) {
        proactiveEngine.setProactiveEnabled(enabled)
    }

    // Audit Logs Controls
    fun clearAuditLogs() {
        securityLogger.clearLogs()
    }

    // Confirmation Controls
    fun confirmPendingAction() {
        confirmationManager.confirm()
    }

    fun cancelPendingAction() {
        confirmationManager.cancel()
    }

    fun speakCurrentResponse() {
        val response = _assistantResponseText.value
        if (response.isNotBlank()) {
            ttsManager.stop()
            _assistantState.value = AssistantState.SPEAKING
            speakWithCurrentVoice(response)
        }
    }

    fun playVoice(text: String) {
        if (text.isNotBlank()) {
            ttsManager.stop()
            _assistantResponseText.value = text
            _assistantState.value = AssistantState.SPEAKING
            speakWithCurrentVoice(text)
        }
    }

    // Assistant Mode Controls (Driving, Eating, Working, Meeting, Sleeping, Gym, Custom)
    fun activateMode(modeId: String) {
        ttsManager.stop()
        val (_, spoken) = assistantModeManager.activateMode(modeId)
        _assistantResponseText.value = spoken
        _assistantState.value = AssistantState.SPEAKING
        speakWithCurrentVoice(spoken)
    }

    fun addCustomMode(
        name: String,
        emoji: String,
        description: String,
        autoReplySms: String,
        autoRejectCalls: Boolean,
        silenceRinger: Boolean
    ) {
        val newMode = assistantModeManager.addCustomMode(
            name, emoji, description, autoReplySms, autoRejectCalls, silenceRinger
        )
        activateMode(newMode.id)
    }

    fun deleteCustomMode(modeId: String) {
        assistantModeManager.deleteCustomMode(modeId)
    }

    // Native Call Handling (Receive / Reject)
    fun answerIncomingCall() {
        ttsManager.stop()
        val res = callManager.answerIncomingCall()
        _assistantResponseText.value = res.devanagariMessage
        _assistantState.value = AssistantState.SPEAKING
        speakWithCurrentVoice(res.devanagariMessage)
    }

    fun rejectIncomingCall() {
        ttsManager.stop()
        val autoReply = assistantModeManager.activeMode.value.autoReplySms.ifBlank { null }
        val res = callManager.rejectIncomingCall(autoReplyMessage = autoReply)
        _assistantResponseText.value = res.devanagariMessage
        _assistantState.value = AssistantState.SPEAKING
        speakWithCurrentVoice(res.devanagariMessage)
    }

    fun speakWithCurrentVoice(text: String) {
        if (text.isNotBlank()) {
            _observationPhase.value = AssistantObservationPhase.RESPONDING
        }
        val voice = aartiVoiceManager.currentVoice.value
        val emotion = _selectedEmotion.value
        val strictLab = _isLabModeEnabled.value
        val preferCloud = strictLab ||
            (_useOnlineNeuralVoice.value && _voiceSynthesisMode.value == VoiceSynthesisMode.NATURAL_AI)
        ttsManager.speakWithNeuralPreference(
            text = text,
            persona = voice,
            emotion = emotion,
            languageMode = _voiceLanguageMode.value,
            preferNeuralCloud = preferCloud,
            isOnline = _isOnline.value,
            pitch = _assistantVoicePitch.value,
            speechRate = _assistantVoiceSpeed.value,
            volume = _voiceVolume.value,
            allowOfflineFallback = !strictLab,
            strictLabMode = strictLab
        )
    }

    fun selectVoiceById(id: String) {
        if (aartiVoiceManager.selectVoiceById(id)) {
            val v = aartiVoiceManager.currentVoice.value
            apiKeyStorage.setPreferredVoiceId(v.id)
            _assistantVoicePitch.value = v.pitch
            _assistantVoiceSpeed.value = v.speechRate
            _selectedPersona.value = v.name
            apiKeyStorage.setVoicePitch(v.pitch)
            apiKeyStorage.setVoiceSpeed(v.speechRate)
            val sample = aartiVoiceManager.sampleTextFor(v, _voiceLanguageMode.value.id, _selectedEmotion.value)
            speakWithCurrentVoice(sample)
        }
    }

    fun switchBetweenTwoVoices(speakPreview: Boolean = true) {
        val next = aartiVoiceManager.toggleBetweenTwoVoices()
        apiKeyStorage.setPreferredVoiceId(next.id)
        _assistantVoicePitch.value = next.pitch
        _assistantVoiceSpeed.value = next.speechRate
        _selectedPersona.value = next.name
        apiKeyStorage.setVoicePitch(next.pitch)
        apiKeyStorage.setVoiceSpeed(next.speechRate)
        if (speakPreview) {
            val sample = aartiVoiceManager.sampleTextFor(next, _voiceLanguageMode.value.id, _selectedEmotion.value)
            _assistantResponseText.value = sample
            _assistantState.value = AssistantState.SPEAKING
            speakWithCurrentVoice(sample)
        }
    }

    fun setVoiceLanguageMode(mode: com.example.util.SpeechLanguageMode) {
        _voiceLanguageMode.value = mode
        apiKeyStorage.setVoiceLanguageMode(mode.id)
    }

    fun setVoiceEmotion(emotion: com.example.controller.VoiceEmotion) {
        _selectedEmotion.value = emotion
        _selectedTone.value = emotion.label
        apiKeyStorage.setVoiceEmotionId(emotion.id)
    }

    fun setUseOnlineNeuralVoice(enabled: Boolean) {
        _useOnlineNeuralVoice.value = enabled
        apiKeyStorage.setOnlineNeuralVoicePreferred(enabled)
        ttsManager.clearVoiceError()
        if (enabled) {
            ttsManager.ensureQuotaRecoveryIfDue(
                persona = aartiVoiceManager.currentVoice.value,
                languageMode = _voiceLanguageMode.value,
                isOnline = _isOnline.value,
                preferNeuralCloud = true
            )
        }
    }

    /**
     * Auditions either Cute Female Voice (Aarti) or Natural Male Voice in the chosen emotion & language
     * without changing the persisted voice selection unless the user explicitly switches.
     */
    fun auditionVoice(
        voiceId: String,
        languageMode: com.example.util.SpeechLanguageMode = _voiceLanguageMode.value,
        emotion: com.example.controller.VoiceEmotion = _selectedEmotion.value,
        allowOfflineFallback: Boolean = !_isLabModeEnabled.value
    ) {
        val persona = aartiVoiceManager.getVoiceById(voiceId) ?: aartiVoiceManager.currentVoice.value
        val sample = aartiVoiceManager.sampleTextFor(persona, languageMode.id, emotion)
        val strictLab = _isLabModeEnabled.value || !allowOfflineFallback
        val preferCloud = strictLab ||
            (_useOnlineNeuralVoice.value && _voiceSynthesisMode.value == VoiceSynthesisMode.NATURAL_AI)
        _assistantResponseText.value = sample
        _assistantState.value = AssistantState.SPEAKING
        ttsManager.speakWithNeuralPreference(
            text = sample,
            persona = persona,
            emotion = emotion,
            languageMode = languageMode,
            preferNeuralCloud = preferCloud,
            isOnline = _isOnline.value,
            pitch = persona.pitch,
            speechRate = persona.speechRate,
            volume = _voiceVolume.value,
            allowOfflineFallback = allowOfflineFallback && !strictLab,
            strictLabMode = strictLab
        )
    }

    fun testVoiceSpeech(
        text: String,
        languageMode: com.example.util.SpeechLanguageMode = _voiceLanguageMode.value,
        emotion: com.example.controller.VoiceEmotion = _selectedEmotion.value,
        allowOfflineFallback: Boolean = !_isLabModeEnabled.value
    ) {
        val clean = text.trim()
        if (clean.isBlank()) {
            previewCurrentVoice()
            return
        }
        val voice = aartiVoiceManager.currentVoice.value
        val strictLab = _isLabModeEnabled.value || !allowOfflineFallback
        val preferCloud = strictLab ||
            (_useOnlineNeuralVoice.value && _voiceSynthesisMode.value == VoiceSynthesisMode.NATURAL_AI)
        _assistantResponseText.value = clean
        _assistantState.value = AssistantState.SPEAKING
        ttsManager.speakWithNeuralPreference(
            text = clean,
            persona = voice,
            emotion = emotion,
            languageMode = languageMode,
            preferNeuralCloud = preferCloud,
            isOnline = _isOnline.value,
            pitch = _assistantVoicePitch.value,
            speechRate = _assistantVoiceSpeed.value,
            volume = _voiceVolume.value,
            allowOfflineFallback = allowOfflineFallback && !strictLab,
            strictLabMode = strictLab
        )
    }

    fun stopVoicePreview() {
        ttsManager.stop()
        if (_assistantState.value == AssistantState.SPEAKING) {
            _assistantState.value = AssistantState.IDLE
        }
    }

    fun setAssistantVoicePitch(pitch: Float) {
        val clamped = pitch.coerceIn(0.75f, 1.25f)
        _assistantVoicePitch.value = clamped
        apiKeyStorage.setVoicePitch(clamped)
    }

    fun setAssistantVoiceSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.75f, 1.25f)
        _assistantVoiceSpeed.value = clamped
        apiKeyStorage.setVoiceSpeed(clamped)
    }

    fun setVoiceVolume(volume: Float) {
        val clamped = volume.coerceIn(0.2f, 1.0f)
        _voiceVolume.value = clamped
        apiKeyStorage.setVoiceVolume(clamped)
    }

    fun previewCurrentVoice() {
        val v = aartiVoiceManager.currentVoice.value
        val sample = aartiVoiceManager.sampleTextFor(v, _voiceLanguageMode.value.id, _selectedEmotion.value)
        _assistantResponseText.value = sample
        _assistantState.value = AssistantState.SPEAKING
        speakWithCurrentVoice(sample)
    }

    // Always-Listening ("Hey Aarti") Controls
    fun toggleAlwaysListening(enabled: Boolean) {
        apiKeyStorage.setAlwaysListeningEnabled(enabled)
        _isAlwaysListeningEnabled.value = enabled
        if (_assistantState.value == AssistantState.IDLE) {
            _observationPhase.value = restingObservationPhase()
        }
        AartiVoiceWakeService.syncServiceState(getApplication())
        securityLogger.log(
            severity = LogSeverity.INFO,
            category = LogCategory.SYSTEM,
            title = if (enabled) "Always-Listening (Hey Aarti) ON" else "Always-Listening (Hey Aarti) OFF",
            message = if (enabled) "Microphone privacy indicator notification active." else "Background wake listener stopped cleanly.",
            isVerified = true
        )
    }

    fun setSelectedWakeWordId(wakeWordId: String) {
        val preset = WakeWordPreset.fromId(wakeWordId)
        apiKeyStorage.setSelectedWakeWordId(preset.id)
        _selectedWakeWordId.value = preset.id
        if (_isAlwaysListeningEnabled.value) {
            AartiVoiceWakeService.syncServiceState(getApplication())
        }
    }

    fun setPauseOnBatterySaver(pause: Boolean) {
        apiKeyStorage.setAlwaysListenPauseOnBatterySaver(pause)
        _pauseOnBatterySaver.value = pause
        if (_isAlwaysListeningEnabled.value) {
            AartiVoiceWakeService.syncServiceState(getApplication())
        }
    }

    fun retryAlwaysListeningService() {
        val app = getApplication<Application>()
        if (_isAlwaysListeningEnabled.value) {
            val intent = android.content.Intent(app, AartiVoiceWakeService::class.java).apply {
                action = AartiVoiceWakeService.ACTION_RETRY_LISTENING
            }
            try {
                androidx.core.content.ContextCompat.startForegroundService(app, intent)
            } catch (_: Exception) {
                AartiVoiceWakeService.syncServiceState(app)
            }
        } else {
            toggleAlwaysListening(true)
        }
    }

    fun openOverlayPermissionSettings() {
        val opened = voiceLockAutomationManager.openOverlayPermissionSettings()
        if (!opened) {
            _voiceLockStatusMessage.value = "Open Android Settings > Apps > DG AI > Display over other apps."
        }
    }

    fun openBatteryOptimizationSettings() {
        val opened = voiceLockAutomationManager.requestIgnoreBatteryOptimizations()
        if (!opened) {
            _voiceLockStatusMessage.value = "Open Android Settings > Battery > Allow Unrestricted background activity for DG AI."
        }
    }

    fun syncAlwaysListeningStoppedFromService() {
        _isAlwaysListeningEnabled.value = apiKeyStorage.isAlwaysListeningEnabled()
    }

    fun onWakeTranscriptSynced(heardText: String, replyText: String) {
        if (heardText.isNotBlank()) {
            _userSpokenText.value = heardText
        }
        if (replyText.isNotBlank()) {
            _assistantResponseText.value = replyText
        }
    }

    fun onHeyAartiWakeBroadcast(postWakeCommand: String) {
        if (!_isAssistantEnabled.value) return
        val cmd = postWakeCommand.trim()
        val dedupeKey = cmd.lowercase().ifBlank { "__wake_only__" }
        val nowElapsed = SystemClock.elapsedRealtime()
        if (dedupeKey == lastWakeBroadcastKey && (nowElapsed - lastWakeBroadcastElapsedMs) in 0L until 2_000L) {
            return
        }
        lastWakeBroadcastKey = dedupeKey
        lastWakeBroadcastElapsedMs = nowElapsed

        if (cmd.isNotBlank()) {
            pendingFollowUpListenAfterSpeech.set(false)
            processCommand(cmd)
        } else {
            val reply = "जी, बोलिए! मैं आपकी बात सुन रही हूँ।"
            _assistantResponseText.value = reply
            _assistantState.value = AssistantState.SPEAKING
            _observationPhase.value = AssistantObservationPhase.RESPONDING
            pendingFollowUpListenAfterSpeech.set(true)
            speakWithCurrentVoice(reply)
            viewModelScope.launch {
                delay(8_000L)
                if (pendingFollowUpListenAfterSpeech.get() &&
                    !ttsManager.isPlaying.value &&
                    !ttsManager.isSynthesizingNeural.value
                ) {
                    handleSpeechCompleted()
                }
            }
        }
    }

    // App Lock & Salted PIN Fallback Controls
    fun setAppLockEnabled(enabled: Boolean) {
        apiKeyStorage.setAppLockEnabled(enabled)
        _isAppLockEnabled.value = enabled
        if (!enabled) {
            _isAppUnlocked.value = true
            _appLockStatusError.value = null
        }
    }

    fun saveAppPin(pin: String): Boolean {
        val ok = apiKeyStorage.setAppPin(pin)
        _hasAppPin.value = apiKeyStorage.hasAppPin()
        return ok
    }

    fun clearAppPin() {
        apiKeyStorage.clearAppPin()
        _hasAppPin.value = false
    }

    fun unlockAppWithPin(pin: String): Boolean {
        val valid = apiKeyStorage.verifyAppPin(pin)
        if (valid) {
            _isAppUnlocked.value = true
            _appLockStatusError.value = null
            securityLogger.logActionVerification(
                actionName = "APP_LOCK_PIN_UNLOCK",
                verified = true,
                evidence = "Unlocked DG AI using verified security PIN"
            )
        } else {
            _appLockStatusError.value = "गलत PIN! कृपया सही 4–6 अंकों का PIN दर्ज करें।"
        }
        return valid
    }

    fun unlockAppWithBiometric(activity: android.app.Activity?) {
        if (activity == null) {
            _appLockStatusError.value = "Biometric prompt unavailable; use your PIN."
            return
        }
        _appLockStatusError.value = null
        voiceLockAutomationManager.showPlatformBiometricPrompt(
            activity = activity,
            config = _fingerprintWallpaperConfig.value
        ) { outcome ->
            when (outcome) {
                is UnlockFlowOutcome.AuthenticatedAndOpened -> {
                    _isAppUnlocked.value = true
                    _appLockStatusError.value = null
                }
                is UnlockFlowOutcome.SystemLockPresented -> {
                    _appLockStatusError.value = outcome.message
                }
                is UnlockFlowOutcome.FallbackNotice -> {
                    _appLockStatusError.value = outcome.message
                }
                is UnlockFlowOutcome.FailedOrCancelled -> {
                    _appLockStatusError.value = outcome.reason
                }
            }
        }
    }

    fun lockAppNow() {
        if (_isAppLockEnabled.value) {
            _isAppUnlocked.value = false
        }
    }

    fun attachOwnerDirectSession() {
        if (_isOwnerSession.value && activeSessionUid == null && _cloudAccount.value?.id == ApiKeyStorage.OWNER_UID) {
            return
        }
        detachCloudSession()
        activeSessionUid = null
        _isOwnerSession.value = true
        apiKeyStorage.setOwnerDirectAccess(true)
        _googleUserName.value = "Debasish Gour (Owner)"
        _googleUserEmail.value = ApiKeyStorage.OWNER_EMAIL
        _cloudAccount.value = UserAccountDoc(
            id = ApiKeyStorage.OWNER_UID,
            userId = ApiKeyStorage.OWNER_UID,
            email = ApiKeyStorage.OWNER_EMAIL,
            displayName = "Debasish Gour (Owner)",
            planId = "ultimate",
            creditsRemaining = 99999L,
            monthlyCreditsLimit = 99999L,
            voiceConsentAccepted = apiKeyStorage.isOwnerVoiceConsentAccepted(),
            autoRenewEnabled = false,
            preferredVoiceId = aartiVoiceManager.currentVoice.value.id
        )
    }

    fun attachCloudSession(firebaseUser: FirebaseUser) {
        val uid = firebaseUser.uid
        if (activeSessionUid == uid && cloudListenersJob?.isActive == true) {
            return
        }
        detachCloudSession()
        activeSessionUid = uid
        _isOwnerSession.value = ApiKeyStorage.isOwnerEmail(firebaseUser.email)
        _googleUserName.value = firebaseUser.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: firebaseUser.email?.substringBefore("@")
            ?: "DG AI Creator"
        _googleUserEmail.value = firebaseUser.email.orEmpty()

        cloudListenersJob = viewModelScope.launch {
            cloudRepository.ensureUserAccountInitialized(firebaseUser)
                .onSuccess { account ->
                    _cloudAccount.value = account
                }

            launch {
                cloudRepository.observeUserAccount(uid)
                    .catch { e ->
                        if (generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().none() &&
                            e is CancellationException
                        ) throw e
                    }
                    .collectLatest { doc ->
                        _cloudAccount.value = doc
                    }
            }
            launch {
                cloudRepository.observeVoiceGenerations(uid)
                    .catch { e ->
                        if (generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().none() &&
                            e is CancellationException
                        ) throw e
                    }
                    .collectLatest { _voiceGenerations.value = it }
            }
            launch {
                cloudRepository.observeVideoGenerations(uid)
                    .catch { e ->
                        if (generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().none() &&
                            e is CancellationException
                        ) throw e
                    }
                    .collectLatest { _videoGenerations.value = it }
            }
            launch {
                cloudRepository.observeImageGenerations(uid)
                    .catch { e ->
                        if (generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().none() &&
                            e is CancellationException
                        ) throw e
                    }
                    .collectLatest { _imageGenerations.value = it }
            }
            launch {
                cloudRepository.observeCreditTransactions(uid)
                    .catch { e ->
                        if (generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().none() &&
                            e is CancellationException
                        ) throw e
                    }
                    .collectLatest { _creditTransactions.value = it }
            }
            launch {
                cloudRepository.observeSubscriptions(uid)
                    .catch { e ->
                        if (generateSequence(e) { it.cause }.filterIsInstance<FirebaseFirestoreException>().none() &&
                            e is CancellationException
                        ) throw e
                    }
                    .collectLatest { _subscriptionHistory.value = it }
            }
        }
    }

    fun detachCloudSession() {
        cloudListenersJob?.cancel()
        cloudListenersJob = null
        aiChatJob?.cancel()
        aiChatJob = null
        activeSessionUid = null
        _isOwnerSession.value = false
        _cloudAccount.value = null
        _voiceGenerations.value = emptyList()
        _videoGenerations.value = emptyList()
        _imageGenerations.value = emptyList()
        _creditTransactions.value = emptyList()
        _subscriptionHistory.value = emptyList()
        _googleUserName.value = ""
        _googleUserEmail.value = ""
    }

    fun toggleVoiceConsent(accepted: Boolean) {
        val uid = activeSessionUid
        if (uid == null) {
            if (_isOwnerSession.value) {
                apiKeyStorage.setOwnerVoiceConsentAccepted(accepted)
                _cloudAccount.value = _cloudAccount.value?.copy(voiceConsentAccepted = accepted)
                _voiceError.value = null
            }
            return
        }
        val currentPreferred = aartiVoiceManager.currentVoice.value.id
        viewModelScope.launch {
            cloudRepository.setVoiceConsent(uid, accepted, currentPreferred)
                .onFailure { err ->
                    _voiceError.value = err.localizedMessage ?: "Failed to update voice consent."
                }
        }
    }

    fun openYouTubeTools() {
        _youtubeInitialTab.value = 0
        navigateTo(Screen.YouTubeAutomation)
    }

    fun openInstagramTools() {
        _youtubeInitialTab.value = 2
        navigateTo(Screen.YouTubeAutomation)
    }

    fun activateSubscriptionPlan(
        plan: SubscriptionPlan,
        explicitConsent: Boolean,
        autoRenew: Boolean
    ) {
        val uid = activeSessionUid
        val isOwnerDirect = uid == null && _isOwnerSession.value
        if (uid == null && !isOwnerDirect) {
            _subscriptionError.value = "Please sign in with Google before activating a plan."
            return
        }
        if (!explicitConsent) {
            _subscriptionError.value = "Explicit confirmation is required before enabling any plan."
            return
        }
        if (isOwnerDirect) {
            _subscriptionError.value = null
            _cloudAccount.value = _cloudAccount.value?.copy(
                planId = plan.id,
                autoRenewEnabled = autoRenew
            )
            _subscriptionStatusMessage.value =
                "${plan.name} enabled in Owner Direct Mode (Full Owner permissions active). Auto-renew: ${if (autoRenew) "ON" else "OFF"}."
            return
        }
        val signedInUid = uid ?: return
        _subscriptionProcessing.value = true
        _subscriptionError.value = null
        _subscriptionStatusMessage.value = null

        viewModelScope.launch {
            cloudRepository.activateSubscriptionPlan(
                userId = signedInUid,
                plan = plan,
                explicitConsentAccepted = true,
                autoRenewEnabled = autoRenew
            ).onSuccess {
                _subscriptionProcessing.value = false
                _subscriptionStatusMessage.value =
                    "${plan.name} (₹${plan.priceInr}/mo) active! +${plan.monthlyCredits} credits added. Auto-renew: ${if (autoRenew) "ON" else "OFF"}."
            }.onFailure { err ->
                _subscriptionProcessing.value = false
                _subscriptionError.value = err.localizedMessage ?: "Could not activate subscription plan."
            }
        }
    }

    fun sendAiChatMessage(message: String) {
        val clean = message.trim()
        val photo = _attachedPhotoBitmap.value
        if (clean.isBlank() && photo == null) {
            _chatError.value = "Please enter a message or attach a photo."
            return
        }

        aiChatJob?.cancel()
        _chatError.value = null
        _streamingChatText.value = ""
        _isChatStreaming.value = true
        if (clean.isNotBlank()) {
            appendChatRecord(isUser = true, text = clean)
        }

        val uid = activeSessionUid
        aiChatJob = viewModelScope.launch {
            var creditReserved = false
            try {
                if (uid != null) {
                    val reserveRes = cloudRepository.reserveCreditsForFeature(uid, GenerationFeature.AI_CHAT)
                    if (reserveRes.isFailure) {
                        _isChatStreaming.value = false
                        _chatError.value = reserveRes.exceptionOrNull()?.message
                            ?: "Not enough credits for AI Chat."
                        return@launch
                    }
                    creditReserved = true
                }

                var finalReply = ""
                aiStudioService.streamChat(
                    userQuery = clean,
                    activeMood = _activeMood.value,
                    attachedPhoto = photo,
                    customApiKey = apiKeyStorage.getApiKey(),
                    userContext = _globalUserContext.value
                ).collect { partial ->
                    finalReply = partial
                    _streamingChatText.value = partial
                }

                _isChatStreaming.value = false
                _streamingChatText.value = ""
                if (finalReply.isNotBlank()) {
                    appendChatRecord(isUser = false, text = finalReply)
                    _assistantResponseText.value = finalReply
                }
                if (uid == null && _isOwnerSession.value) {
                    _cloudAccount.value = _cloudAccount.value?.let {
                        it.copy(chatUsedThisMonth = it.chatUsedThisMonth + 1L)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _isChatStreaming.value = false
                _streamingChatText.value = ""
                if (creditReserved && uid != null) {
                    cloudRepository.refundCreditsOnFailure(uid, GenerationFeature.AI_CHAT, e.message ?: "Chat error")
                }
                _chatError.value = e.localizedMessage ?: "AI Chat could not complete. Credits refunded."
            }
        }
    }

    fun updateImagePrompt(text: String) {
        _imagePrompt.value = text
    }

    fun selectImageRatio(ratio: String) {
        _selectedImageRatio.value = ratio
    }

    fun generateAiImage() {
        val prompt = _imagePrompt.value.trim()
        if (prompt.isBlank()) {
            _imageGenState.value = ImageGenUiState.Error("Please enter an image prompt.")
            return
        }
        val uid = activeSessionUid
        val isOwnerDirect = uid == null && _isOwnerSession.value
        if (uid == null && !isOwnerDirect) {
            _imageGenState.value = ImageGenUiState.Error("Please sign in with Google to generate images.")
            return
        }

        _imageGenState.value = ImageGenUiState.Loading
        viewModelScope.launch {
            var creditReserved = false
            try {
                if (uid != null) {
                    val reserveRes = cloudRepository.reserveCreditsForFeature(uid, GenerationFeature.AI_IMAGE)
                    if (reserveRes.isFailure) {
                        _imageGenState.value = ImageGenUiState.Error(
                            reserveRes.exceptionOrNull()?.message ?: "Insufficient credits for image generation."
                        )
                        return@launch
                    }
                    creditReserved = true
                }

                val result = aiStudioService.generateImage(prompt, _selectedImageRatio.value)
                result.onSuccess { bitmap ->
                    _imageGenState.value = ImageGenUiState.Success(bitmap)
                    if (uid != null) {
                        cloudRepository.saveImageGenerationRecord(
                            userId = uid,
                            prompt = prompt,
                            aspectRatio = _selectedImageRatio.value,
                            creditsUsed = SubscriptionCatalog.COST_AI_IMAGE,
                            engine = "gemini-nano-banana-2.1"
                        )
                    } else if (isOwnerDirect) {
                        val localRecord = ImageGenerationDoc(
                            id = "owner_img_${System.currentTimeMillis()}",
                            userId = ApiKeyStorage.OWNER_UID,
                            prompt = prompt,
                            aspectRatio = _selectedImageRatio.value,
                            creditsUsed = 0L,
                            engine = "gemini-nano-banana-2.1"
                        )
                        _imageGenerations.value = listOf(localRecord) + _imageGenerations.value
                        _cloudAccount.value = _cloudAccount.value?.let {
                            it.copy(imageUsedThisMonth = it.imageUsedThisMonth + 1L)
                        }
                    }
                }.onFailure { err ->
                    if (creditReserved && uid != null) {
                        cloudRepository.refundCreditsOnFailure(
                            uid,
                            GenerationFeature.AI_IMAGE,
                            err.message ?: "Image generation error"
                        )
                    }
                    _imageGenState.value = ImageGenUiState.Error(
                        err.localizedMessage ?: "Image generation failed. Credits refunded."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (creditReserved && uid != null) {
                    cloudRepository.refundCreditsOnFailure(uid, GenerationFeature.AI_IMAGE, e.message ?: "Image failure")
                }
                _imageGenState.value = ImageGenUiState.Error(
                    e.localizedMessage ?: "Image generation failed. Credits refunded."
                )
            }
        }
    }

    fun saveGeneratedImageToGallery(context: Context) {
        val state = _imageGenState.value
        if (state is ImageGenUiState.Success) {
            DownloadHelper.saveGeneratedImage(context, state.bitmap, "DG_AI_Image")
        }
    }

    // Logout exits Owner Direct Mode or signs out Firebase Google session while preserving local user data.
    fun logout() {
        apiKeyStorage.setOwnerDirectAccess(false)
        _isOwnerSession.value = false
        detachCloudSession()
    }

    /**
     * Enables assistant, halts TTS, clears errors, and warms up voice/AI engines
     * without launching a duplicate SpeechRecognizer session when the caller
     * subsequently invokes permission-gated listening.
     */
    fun prepareAartiForListening() {
        if (!_isAssistantEnabled.value) {
            _isAssistantEnabled.value = true
        }
        pendingFollowUpListenAfterSpeech.set(false)
        ttsManager.stop()
        ttsManager.warmUpNeuralEngine(aartiVoiceManager.currentVoice.value.geminiVoiceName)
        aiStudioService.warmUpModels()
        _assistantError.value = null
    }

    fun activateAartiVoice() {
        prepareAartiForListening()
        if (!voiceInputManager.isListening.value) {
            _assistantState.value = AssistantState.LISTENING
            _observationPhase.value = AssistantObservationPhase.OBSERVING
            voiceInputManager.startListening()
        }
    }

    fun onNotificationMessageReceived(appName: String, sender: String, message: String) {
        val key = "${appName.trim().lowercase()}|${sender.trim().lowercase()}|${message.trim().lowercase()}"
        val nowElapsed = SystemClock.elapsedRealtime()
        if (key == lastNotificationKey && (nowElapsed - lastNotificationElapsedMs) in 0L until 10_000L) {
            return
        }
        lastNotificationKey = key
        lastNotificationElapsedMs = nowElapsed
        val announcement = aartiAssistantCareService.onNewNotificationReceived(appName, sender, message)
        _assistantResponseText.value = announcement
        _assistantState.value = AssistantState.SPEAKING
        _observationPhase.value = AssistantObservationPhase.RESPONDING
        speakWithCurrentVoice(announcement)
    }

    // Phone Controls Actions
    fun toggleFlashlight() {
        phoneControlsManager.toggleFlashlight()
    }

    fun toggleSilentMode() {
        phoneControlsManager.toggleSilentMode()
    }

    fun openWifiSettings() = phoneControlsManager.openWifiSettings()
    fun openHotspotSettings() = phoneControlsManager.openHotspotSettings()
    fun openAirplaneSettings() = phoneControlsManager.openAirplaneSettings()
    fun openDataSettings() = phoneControlsManager.openDataSettings()
    fun openBluetoothSettings() = phoneControlsManager.openBluetoothSettings()
    fun shareLiveLocation() = phoneControlsManager.shareLiveLocation()
    fun searchGoogle(query: String) = phoneControlsManager.searchGoogle(query)
    fun saveContact(name: String, phone: String) = phoneControlsManager.saveContact(name, phone)
    fun searchContact(name: String? = null) = phoneControlsManager.searchContact(name)
    fun dialNumber(number: String = "100") = phoneControlsManager.dialNumber(number)
    fun setTouchGuardArmed(armed: Boolean) = phoneGuardManager.setTouchGuardArmed(armed)
    fun triggerPhoneGuardTouchAlert() = phoneGuardManager.triggerTouchAlert()
    fun dismissPhoneGuardAlert() = phoneGuardManager.dismissRedEdgeAlert()

    fun stopSpeaking() {
        pendingFollowUpListenAfterSpeech.set(false)
        ttsManager.stop()
        AartiVoiceWakeService.setForegroundAudioBusy(voiceInputManager.isListening.value)
        if (_assistantState.value == AssistantState.SPEAKING) {
            _assistantState.value = AssistantState.IDLE
        }
        _observationPhase.value = restingObservationPhase()
    }

    // Download Actions (Save to Phone)
    fun downloadVoiceResult(context: android.content.Context) {
        val script = _generatedScript.value ?: _voicePrompt.value
        if (script.isNotBlank()) {
            val targetPersona = aartiVoiceManager.getVoiceById(_selectedPersona.value)
                ?: aartiVoiceManager.currentVoice.value
            val personaPitch = targetPersona.pitch * _voicePitch.value
            com.example.util.DownloadHelper.saveAudioResult(
                context = context,
                ttsManager = ttsManager,
                text = script,
                prefix = "Voice_Speech",
                pitch = personaPitch,
                speechRate = _voiceSpeed.value
            )
        }
    }

    fun downloadVideoResult(context: android.content.Context) {
        val video = _generatedVideo.value
        if (video != null) {
            com.example.util.DownloadHelper.saveVideoResult(context, video)
        }
    }

    fun downloadAssistantResponse(context: android.content.Context) {
        val response = _assistantResponseText.value
        val query = _userSpokenText.value
        if (response.isNotBlank()) {
            com.example.util.DownloadHelper.saveAssistantResponse(context, ttsManager, query, response)
        }
    }

    // API Key Management
    fun setShowApiKeyDialog(show: Boolean) {
        _showApiKeyDialog.value = show
        if (show) {
            _currentApiKeyInput.value = apiKeyStorage.getApiKey()
        }
    }

    fun updateApiKeyInput(key: String) {
        _currentApiKeyInput.value = key
    }

    fun saveApiKey(key: String) {
        apiKeyStorage.saveCustomApiKey(key)
        _isApiKeyConfigured.value = apiKeyStorage.isConfigured()
        _showApiKeyDialog.value = false
        _voiceError.value = null
        _videoError.value = null
    }

    fun clearApiKey() {
        apiKeyStorage.clearCustomApiKey()
        _isApiKeyConfigured.value = apiKeyStorage.isConfigured()
        _currentApiKeyInput.value = ""
    }

    // Voice Studio Actions
    fun updateVoicePrompt(text: String) {
        _voicePrompt.value = text
    }

    fun selectPersona(persona: String) {
        _selectedPersona.value = persona
    }

    fun selectTone(tone: String) {
        _selectedTone.value = tone
    }

    fun updatePitch(pitch: Float) {
        _voicePitch.value = pitch
    }

    fun updateSpeed(speed: Float) {
        _voiceSpeed.value = speed
    }

    fun generateVoice(forceFallback: Boolean = false) {
        val prompt = _voicePrompt.value.trim()
        if (prompt.isBlank()) {
            _voiceError.value = "Please enter text to generate voice."
            return
        }

        val uid = activeSessionUid
        val isOwnerDirect = uid == null && _isOwnerSession.value
        if ((uid != null || isOwnerDirect) && _cloudAccount.value?.voiceConsentAccepted == false) {
            _voiceError.value = "Please confirm the Voice Generation Consent toggle before generating."
            return
        }

        _voiceError.value = null
        _isGeneratingVoice.value = true
        _backendStatusMessage.value = "Initializing neural voice engine..."
        ttsManager.stop()

        viewModelScope.launch {
            var creditReserved = false
            try {
                if (uid != null) {
                    val reserveRes = cloudRepository.reserveCreditsForFeature(uid, GenerationFeature.AI_VOICE)
                    if (reserveRes.isFailure) {
                        _isGeneratingVoice.value = false
                        _backendStatusMessage.value = null
                        _voiceError.value = reserveRes.exceptionOrNull()?.message
                            ?: "Not enough credits or monthly voice quota reached."
                        return@launch
                    }
                    creditReserved = true
                }

                val apiKey = if (forceFallback) "" else apiKeyStorage.getApiKey()
                val result = if ((uid != null || isOwnerDirect) && !forceFallback) {
                    aiStudioService.generateVoiceScript(
                        prompt = prompt,
                        persona = _selectedPersona.value,
                        tone = _selectedTone.value,
                        customApiKey = apiKey
                    )
                } else {
                    geminiService.generateVoiceScript(
                        prompt = prompt,
                        persona = _selectedPersona.value,
                        tone = _selectedTone.value,
                        apiKey = apiKey,
                        onStatusUpdate = { status -> _backendStatusMessage.value = status }
                    )
                }

                _isGeneratingVoice.value = false
                _backendStatusMessage.value = null

                if (result.isSuccess) {
                    val script = result.getOrNull().orEmpty()
                    _generatedScript.value = script
                    _voiceError.value = null
                    if (uid != null) {
                        cloudRepository.saveVoiceGenerationRecord(
                            userId = uid,
                            prompt = prompt,
                            generatedScript = script,
                            persona = _selectedPersona.value,
                            tone = _selectedTone.value,
                            pitch = _voicePitch.value,
                            speed = _voiceSpeed.value,
                            creditsUsed = SubscriptionCatalog.COST_AI_VOICE,
                            engine = if (apiKey.isBlank()) "gemini-3.8-flash" else "custom-gemini-key"
                        )
                    } else if (isOwnerDirect) {
                        val localRecord = VoiceGenerationDoc(
                            id = "owner_voice_${System.currentTimeMillis()}",
                            userId = ApiKeyStorage.OWNER_UID,
                            prompt = prompt,
                            generatedScript = script,
                            persona = _selectedPersona.value,
                            tone = _selectedTone.value,
                            pitch = _voicePitch.value.toDouble(),
                            speed = _voiceSpeed.value.toDouble(),
                            creditsUsed = 0L,
                            consentVerified = true,
                            engine = if (apiKey.isBlank()) "gemini-3.8-flash" else "custom-gemini-key"
                        )
                        _voiceGenerations.value = listOf(localRecord) + _voiceGenerations.value
                        _cloudAccount.value = _cloudAccount.value?.let {
                            it.copy(voiceUsedThisMonth = it.voiceUsedThisMonth + 1L)
                        }
                    }
                    playGeneratedVoice(script)
                } else {
                    if (creditReserved && uid != null) {
                        cloudRepository.refundCreditsOnFailure(
                            uid,
                            GenerationFeature.AI_VOICE,
                            result.exceptionOrNull()?.message ?: "Voice generation error"
                        )
                    }
                    val errorException = result.exceptionOrNull()
                    _voiceError.value = errorException?.message
                        ?: "Voice synthesis failed. Credits refunded."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _isGeneratingVoice.value = false
                _backendStatusMessage.value = null
                if (creditReserved && uid != null) {
                    cloudRepository.refundCreditsOnFailure(uid, GenerationFeature.AI_VOICE, e.message ?: "Voice error")
                }
                _voiceError.value = "Unexpected error: ${e.localizedMessage ?: "Please try again."}"
            }
        }
    }

    fun playGeneratedVoice(scriptOverride: String? = null) {
        val text = scriptOverride ?: _generatedScript.value ?: _voicePrompt.value
        if (text.isNotBlank()) {
            val persona = aartiVoiceManager.getVoiceById(_selectedPersona.value)
                ?: aartiVoiceManager.currentVoice.value
            val emotion = com.example.controller.VoiceEmotion.fromId(_selectedTone.value)
            val mode = _voiceLanguageMode.value
            val strictLab = _isLabModeEnabled.value
            val preferCloud = strictLab ||
                (_useOnlineNeuralVoice.value && _voiceSynthesisMode.value == VoiceSynthesisMode.NATURAL_AI)
            ttsManager.speakWithNeuralPreference(
                text = text,
                persona = persona,
                emotion = emotion,
                languageMode = mode,
                preferNeuralCloud = preferCloud,
                isOnline = _isOnline.value,
                pitch = (persona.pitch * _voicePitch.value).coerceIn(0.75f, 1.25f),
                speechRate = (persona.speechRate * _voiceSpeed.value).coerceIn(0.75f, 1.25f),
                volume = _voiceVolume.value,
                allowOfflineFallback = !strictLab,
                strictLabMode = strictLab
            )
        }
    }

    fun stopVoice() {
        ttsManager.stop()
    }

    // Video Studio Actions
    fun updateVideoPrompt(text: String) {
        _videoPrompt.value = text
    }

    fun selectStyle(style: String) {
        _selectedStyle.value = style
    }

    fun selectRatio(ratio: String) {
        _selectedRatio.value = ratio
    }

    fun selectDuration(seconds: Int) {
        val maxCap = SubscriptionCatalog.findPlan(_cloudAccount.value?.planId).maxVideoDurationSec
        _durationSeconds.value = seconds.coerceIn(5, maxCap)
    }

    fun generateVideo(forceFallback: Boolean = false) {
        val prompt = _videoPrompt.value.trim()
        if (prompt.isBlank()) {
            _videoError.value = "Please describe the video scene to generate."
            return
        }

        val uid = activeSessionUid
        val isOwnerDirect = uid == null && _isOwnerSession.value
        val plan = SubscriptionCatalog.findPlan(_cloudAccount.value?.planId)
        val clampedDuration = _durationSeconds.value.coerceIn(5, plan.maxVideoDurationSec)
        _durationSeconds.value = clampedDuration

        _videoError.value = null
        _isGeneratingVideo.value = true
        _videoGenerationProgress.value = 0.15f
        _videoGenerationStage.value = if (isOwnerDirect) {
            "Preparing Owner Ultimate video pipeline (${clampedDuration}s)..."
        } else {
            "Reserving usage credits & checking ${plan.name} plan limits..."
        }
        _backendStatusMessage.value = "Initializing video rendering pipeline..."
        stopVideoPlayback()

        viewModelScope.launch {
            var creditReserved = false
            try {
                if (uid != null) {
                    val reserveRes = cloudRepository.reserveCreditsForFeature(uid, GenerationFeature.AI_VIDEO)
                    if (reserveRes.isFailure) {
                        _isGeneratingVideo.value = false
                        _videoGenerationProgress.value = 0f
                        _videoGenerationStage.value = null
                        _backendStatusMessage.value = null
                        _videoError.value = reserveRes.exceptionOrNull()?.message
                            ?: "Insufficient credits or monthly video quota reached."
                        return@launch
                    }
                    creditReserved = true
                }

                _videoGenerationProgress.value = 0.45f
                _videoGenerationStage.value = "Directing multi-scene storyboard with Gemini AI..."

                val apiKey = if (forceFallback) "" else apiKeyStorage.getApiKey()
                val result = if ((uid != null || isOwnerDirect) && !forceFallback) {
                    aiStudioService.generateVideoScenes(
                        prompt = prompt,
                        style = _selectedStyle.value,
                        durationSeconds = clampedDuration,
                        aspectRatio = _selectedRatio.value,
                        customApiKey = apiKey
                    )
                } else {
                    geminiService.generateVideoScenes(
                        prompt = prompt,
                        style = _selectedStyle.value,
                        durationSeconds = clampedDuration,
                        aspectRatio = _selectedRatio.value,
                        apiKey = apiKey,
                        onStatusUpdate = { status -> _backendStatusMessage.value = status }
                    )
                }

                if (result.isSuccess) {
                    _videoGenerationProgress.value = 0.85f
                    _videoGenerationStage.value = "Finalizing preview canvas & saving to history..."
                    val video = result.getOrNull()!!
                    if (uid != null) {
                        cloudRepository.saveVideoGenerationRecord(
                            userId = uid,
                            prompt = prompt,
                            result = video,
                            durationSeconds = clampedDuration,
                            creditsUsed = SubscriptionCatalog.COST_AI_VIDEO,
                            engine = if (apiKey.isBlank()) "gemini-3.8-flash" else "custom-gemini-key"
                        )
                    } else if (isOwnerDirect) {
                        val localRecord = VideoGenerationDoc(
                            id = "owner_video_${System.currentTimeMillis()}",
                            userId = ApiKeyStorage.OWNER_UID,
                            prompt = prompt,
                            title = video.title,
                            summary = video.summary,
                            style = video.style,
                            aspectRatio = video.aspectRatio,
                            durationSeconds = clampedDuration.toLong(),
                            cameraMotion = video.cameraMotion,
                            lighting = video.lighting,
                            creditsUsed = 0L,
                            sceneCount = video.scenes.size.toLong(),
                            scenesText = video.scenes.joinToString("\n") { "${it.timecode}: ${it.visual}" },
                            engine = if (apiKey.isBlank()) "gemini-3.8-flash" else "custom-gemini-key"
                        )
                        _videoGenerations.value = listOf(localRecord) + _videoGenerations.value
                        _cloudAccount.value = _cloudAccount.value?.let {
                            it.copy(videoUsedThisMonth = it.videoUsedThisMonth + 1L)
                        }
                    }
                    _videoGenerationProgress.value = 1f
                    _videoGenerationStage.value = "Video storyboard ready!"
                    _isGeneratingVideo.value = false
                    _backendStatusMessage.value = null
                    _generatedVideo.value = video
                    _videoError.value = null
                    startVideoPlayback()
                } else {
                    if (creditReserved && uid != null) {
                        cloudRepository.refundCreditsOnFailure(
                            uid,
                            GenerationFeature.AI_VIDEO,
                            result.exceptionOrNull()?.message ?: "Video generation error"
                        )
                    }
                    _isGeneratingVideo.value = false
                    _videoGenerationProgress.value = 0f
                    _videoGenerationStage.value = null
                    _backendStatusMessage.value = null
                    val errorException = result.exceptionOrNull()
                    _videoError.value = errorException?.message
                        ?: "Video synthesis failed. Credits refunded."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (creditReserved && uid != null) {
                    cloudRepository.refundCreditsOnFailure(uid, GenerationFeature.AI_VIDEO, e.message ?: "Video error")
                }
                _isGeneratingVideo.value = false
                _videoGenerationProgress.value = 0f
                _videoGenerationStage.value = null
                _backendStatusMessage.value = null
                _videoError.value = "Unexpected error: ${e.localizedMessage ?: "Please try again."}"
            }
        }
    }

    fun toggleVideoPlayback() {
        if (_isVideoPlaying.value) {
            stopVideoPlayback()
        } else {
            startVideoPlayback()
        }
    }

    private fun startVideoPlayback() {
        stopVideoPlayback()
        _isVideoPlaying.value = true
        val totalMs = (_durationSeconds.value * 1000).toLong()
        val intervalMs = 50L
        val step = intervalMs.toFloat() / totalMs

        videoPlaybackJob = viewModelScope.launch {
            while (_isVideoPlaying.value) {
                var current = _videoProgress.value
                current += step
                if (current >= 1f) {
                    current = 0f
                }
                _videoProgress.value = current
                delay(intervalMs)
            }
        }
    }

    private fun stopVideoPlayback() {
        _isVideoPlaying.value = false
        videoPlaybackJob?.cancel()
        videoPlaybackJob = null
    }

    fun seekVideo(progress: Float) {
        _videoProgress.value = progress.coerceIn(0f, 1f)
    }

    // Install Dialog & App Installation
    fun setShowInstallDialog(show: Boolean) {
        _showInstallDialog.value = show
    }

    fun pinToHomeScreen(context: Context) {
        InstallHelper.pinToHomeScreen(context)
    }

    fun exportAndInstallApk(context: Context) {
        InstallHelper.exportAndInstallApk(context)
    }

    fun shareAppApk(context: Context) {
        InstallHelper.shareApk(context)
    }

    // Global Context, Academies, Country Docs, Builder, Document Assistant & Smart Life Planner
    fun updateGlobalUserContext(updated: GlobalUserContext) {
        _globalUserContext.value = updated
        personalSpaceStorage.saveGlobalContext(updated)
    }

    fun toggleLearningKeyComplete(key: String) {
        val next = _completedLearningKeys.value.toMutableSet()
        if (!next.add(key)) {
            next.remove(key)
        }
        _completedLearningKeys.value = next
        if (_globalUserContext.value.memoryEnabled) {
            personalSpaceStorage.saveCompletedLearningKeys(next)
        }
    }

    fun runAcademySession(
        academy: AcademyDomain,
        topic: String,
        mode: String,
        question: String
    ) {
        _academyError.value = null
        _isAcademyGenerating.value = true
        viewModelScope.launch {
            val res = aiStudioService.generateAcademySession(
                academy = academy,
                topic = topic,
                mode = mode,
                userQuestion = question,
                userContext = _globalUserContext.value,
                customApiKey = apiKeyStorage.getApiKey()
            )
            _isAcademyGenerating.value = false
            res.onSuccess { text ->
                _academyOutput.value = text
            }.onFailure { err ->
                _academyError.value = err.localizedMessage ?: "Could not load academy guidance."
            }
        }
    }

    fun runSkillDepartmentGuide(
        department: SkillDepartment,
        focusTopic: String
    ) {
        _academyError.value = null
        _isAcademyGenerating.value = true
        viewModelScope.launch {
            val res = aiStudioService.generateSkillDepartmentGuide(
                department = department,
                focusTopic = focusTopic,
                userContext = _globalUserContext.value,
                customApiKey = apiKeyStorage.getApiKey()
            )
            _isAcademyGenerating.value = false
            res.onSuccess { text ->
                _academyOutput.value = text
            }.onFailure { err ->
                _academyError.value = err.localizedMessage ?: "Could not load department tutorial."
            }
        }
    }

    fun generateCountryDocumentGuide(
        country: String,
        category: CountryDocumentCategory,
        question: String
    ) {
        _docsError.value = null
        _isDocsGenerating.value = true
        viewModelScope.launch {
            val res = aiStudioService.generateCountryDocumentGuide(
                country = country,
                category = category,
                specificQuestion = question,
                userContext = _globalUserContext.value,
                customApiKey = apiKeyStorage.getApiKey()
            )
            _isDocsGenerating.value = false
            res.onSuccess { text ->
                _docsOutput.value = text
            }.onFailure { err ->
                _docsError.value = err.localizedMessage ?: "Could not load document guide."
            }
        }
    }

    fun generateAppOrWebProject(platform: String, idea: String) {
        _builderError.value = null
        _isBuilderGenerating.value = true
        viewModelScope.launch {
            val res = aiStudioService.generateAppOrWebProject(
                targetPlatform = platform,
                projectIdea = idea,
                userContext = _globalUserContext.value,
                customApiKey = apiKeyStorage.getApiKey()
            )
            _isBuilderGenerating.value = false
            res.onSuccess { text ->
                _builderOutput.value = text
            }.onFailure { err ->
                _builderError.value = err.localizedMessage ?: "Could not generate builder blueprint."
            }
        }
    }

    fun runDocumentAssistant(
        fileName: String,
        contentText: String,
        taskType: String,
        question: String
    ) {
        _docAssistError.value = null
        _isDocAssistProcessing.value = true
        viewModelScope.launch {
            val res = aiStudioService.assistDocumentOrFile(
                fileName = fileName,
                extractedText = contentText,
                taskType = taskType,
                userQuestion = question,
                userContext = _globalUserContext.value,
                attachedPhoto = _attachedPhotoBitmap.value,
                customApiKey = apiKeyStorage.getApiKey()
            )
            _isDocAssistProcessing.value = false
            res.onSuccess { text ->
                _docAssistOutput.value = text
            }.onFailure { err ->
                _docAssistError.value = err.localizedMessage ?: "Document processing failed."
            }
        }
    }

    fun addSmartTask(title: String, category: String, timeLabel: String) {
        val clean = title.trim()
        if (clean.isBlank()) return
        val item = SmartTaskItem(
            id = System.currentTimeMillis(),
            title = clean,
            category = category,
            timeLabel = timeLabel.ifBlank { "Today" }
        )
        val updated = listOf(item) + _smartTasks.value
        _smartTasks.value = updated
        personalSpaceStorage.saveSmartTasks(updated)
    }

    fun toggleSmartTask(id: Long) {
        val updated = _smartTasks.value.map {
            if (it.id == id) it.copy(isCompleted = !it.isCompleted) else it
        }
        _smartTasks.value = updated
        personalSpaceStorage.saveSmartTasks(updated)
    }

    fun deleteSmartTask(id: Long) {
        val updated = _smartTasks.value.filterNot { it.id == id }
        _smartTasks.value = updated
        personalSpaceStorage.saveSmartTasks(updated)
    }

    fun generateSmartDailyPlan(availableHours: String) {
        _lifePlanError.value = null
        _isLifePlanGenerating.value = true
        val summary = _smartTasks.value.joinToString("; ") {
            "${it.title} (${it.category}, ${it.timeLabel}, ${if (it.isCompleted) "done" else "pending"})"
        }
        viewModelScope.launch {
            val res = aiStudioService.generateDailyLifePlan(
                tasksSummary = summary,
                availableHours = availableHours,
                userContext = _globalUserContext.value,
                customApiKey = apiKeyStorage.getApiKey()
            )
            _isLifePlanGenerating.value = false
            res.onSuccess { text ->
                _lifePlanOutput.value = text
            }.onFailure { err ->
                _lifePlanError.value = err.localizedMessage ?: "Could not build daily routine."
            }
        }
    }

    // Smart Voice Lock Screen & Dynamic Fingerprint Live Wallpaper Actions
    fun updateFingerprintWallpaperConfig(updated: FingerprintWallpaperConfig) {
        val sanitized = updated.copy(
            wallpaperIntervalSeconds = updated.wallpaperIntervalSeconds.coerceIn(60, 120),
            patternVariationSeconds = updated.patternVariationSeconds.coerceIn(3, 5),
            animationSpeed = updated.animationSpeed.coerceIn(0.4f, 2.2f),
            fingerprintSizeScale = updated.fingerprintSizeScale.coerceIn(0.6f, 1.4f),
            fingerprintVerticalPosition = updated.fingerprintVerticalPosition.coerceIn(0.25f, 0.85f)
        )
        lockWallpaperStorage.saveConfig(sanitized)
        _fingerprintWallpaperConfig.value = sanitized
        AartiVoiceWakeService.syncServiceState(getApplication())
        refreshLockCapabilities()
    }

    fun changeWallpaperNow(): FingerprintWallpaperConfig {
        val updated = lockWallpaperStorage.triggerWallpaperChangeNow()
        _fingerprintWallpaperConfig.value = updated
        val wallpaper = com.example.wallpaper.DgAiWallpaperCatalog.getWallpaper(updated.currentWallpaperId)
        _voiceLockStatusMessage.value = "Switched wallpaper to ${wallpaper.name} (${wallpaper.family.label})."
        return updated
    }

    fun refreshLockCapabilities() {
        _lockCapabilityReport.value = LockScreenCapabilityDetector.inspect(getApplication())
    }

    fun openAccessibilitySettings() {
        val opened = voiceLockAutomationManager.openAccessibilitySettings()
        if (!opened) {
            _voiceLockStatusMessage.value = "Open Android Settings > Accessibility > DG AI Lock Screen Gesture Helper manually."
        }
    }

    fun applyLiveWallpaper() {
        val (_, msg) = voiceLockAutomationManager.launchLiveWallpaperChooser()
        _voiceLockStatusMessage.value = msg
    }

    fun consumePendingWakeUnlock(activity: android.app.Activity?) {
        _pendingWakeUnlockTrigger.value = false
        runVoiceWakeUnlockFlow(activity)
    }

    fun runVoiceWakeUnlockFlow(activity: android.app.Activity?) {
        voiceLockAutomationManager.executeWakeAndUnlockFlow(
            activity = activity,
            config = _fingerprintWallpaperConfig.value
        ) { outcome ->
            val msg = when (outcome) {
                is UnlockFlowOutcome.AuthenticatedAndOpened -> {
                    if (_fingerprintWallpaperConfig.value.openDgAiAfterUnlockEnabled) {
                        navigateTo(Screen.Home)
                    }
                    outcome.message
                }
                is UnlockFlowOutcome.SystemLockPresented -> outcome.message
                is UnlockFlowOutcome.FallbackNotice -> outcome.message
                is UnlockFlowOutcome.FailedOrCancelled -> outcome.reason
            }
            _voiceLockStatusMessage.value = msg
            refreshLockCapabilities()
        }
    }

    fun showSystemBiometricPrompt(activity: android.app.Activity?) {
        if (activity == null) {
            _voiceLockStatusMessage.value = "Open on an Android device screen to launch system PIN/Pattern/Fingerprint verification."
            return
        }
        voiceLockAutomationManager.showPlatformBiometricPrompt(
            activity = activity,
            config = _fingerprintWallpaperConfig.value
        ) { outcome ->
            val msg = when (outcome) {
                is UnlockFlowOutcome.AuthenticatedAndOpened -> {
                    if (_fingerprintWallpaperConfig.value.openDgAiAfterUnlockEnabled) {
                        navigateTo(Screen.Home)
                    }
                    outcome.message
                }
                is UnlockFlowOutcome.SystemLockPresented -> outcome.message
                is UnlockFlowOutcome.FallbackNotice -> outcome.message
                is UnlockFlowOutcome.FailedOrCancelled -> outcome.reason
            }
            _voiceLockStatusMessage.value = msg
        }
    }

    override fun onCleared() {
        super.onCleared()
        pendingFollowUpListenAfterSpeech.set(false)
        activeCommandRequestId.incrementAndGet()
        activeCommandJob?.cancel()
        activePhotoRequestId.incrementAndGet()
        photoAnalysisJob?.cancel()
        aiTaskExecutor.shutdown()
        proactiveEngine.shutdown()
        AartiVoiceWakeService.setForegroundAudioBusy(false)
        voiceInputManager.destroy()
        ttsManager.shutdown()
        stopVideoPlayback()
    }
}
