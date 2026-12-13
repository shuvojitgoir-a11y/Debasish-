package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.controller.AartiMoodMode
import com.example.controller.AssistantMode
import com.example.controller.AssistantModeManager
import com.example.data.TaskPlanEntity
import com.example.lockscreen.AartiWakeState
import com.example.lockscreen.AartiWakeStatusInfo
import com.example.lockscreen.WakeWordPreset
import com.example.ui.AssistantState
import com.example.ui.Screen
import com.example.ui.VoiceSynthesisMode
import com.example.ui.components.AITaskExecutionCard
import com.example.ui.components.AnimatedAartiAvatar
import com.example.ui.components.FantasyBackdropOverlay
import com.example.ui.components.LiveCameraScannerView
import com.example.ui.components.NeonSideLights
import com.example.ui.components.RedEdgeAlertOverlay
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.util.VoiceErrorCategory

@Suppress("UNUSED_PARAMETER")
@Composable
fun HomeScreen(
    isOnline: Boolean,
    isApiKeyConfigured: Boolean,
    isAssistantEnabled: Boolean,
    isLockScreenEnabled: Boolean,
    isGuardEnabled: Boolean = true,
    isProactiveEnabled: Boolean = true,
    proactiveInsight: String = "",
    voiceSynthesisMode: VoiceSynthesisMode = VoiceSynthesisMode.NATURAL_AI,
    onToggleVoiceSynthesisMode: (VoiceSynthesisMode) -> Unit = {},
    assistantState: AssistantState,
    userSpokenText: String,
    assistantResponseText: String,
    isListening: Boolean,
    rmsVolume: Float,
    livePartialText: String,
    assistantError: String?,
    textCommandInput: String,
    isPlayingAudio: Boolean,
    speechAmplitude: Float = 0f,
    voiceErrorCategory: VoiceErrorCategory = VoiceErrorCategory.NONE,
    isSoftVoicePrompt: Boolean = false,
    speechStatusText: String = "",
    voiceErrorMessage: String? = null,
    isRecognitionAvailable: Boolean = true,
    activeMode: AssistantMode = AssistantModeManager.MODE_NORMAL,
    availableModes: List<AssistantMode> = emptyList(),
    activeMood: AartiMoodMode = AartiMoodMode.HAPPY,
    onSelectMood: (AartiMoodMode) -> Unit = {},
    onSelectMode: (String) -> Unit = {},
    onCreateCustomMode: (String, String, String, String, Boolean, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteCustomMode: (String) -> Unit = {},
    onAnswerCall: () -> Unit = {},
    onRejectCall: () -> Unit = {},
    onToggleAssistant: (Boolean) -> Unit,
    onToggleLockScreen: (Boolean) -> Unit,
    onToggleListening: () -> Unit,
    onRetryListening: () -> Unit = onToggleListening,
    onStopListening: () -> Unit,
    onSpeakCurrentResponse: () -> Unit,
    onStopSpeaking: () -> Unit,
    onDownloadAssistantResponse: () -> Unit = {},
    onCommandSelect: (String) -> Unit,
    onTextInputChange: (String) -> Unit,
    onSubmitTextCommand: () -> Unit,
    isFlashlightOn: Boolean = false,
    isSilentModeOn: Boolean = false,
    onToggleFlashlight: () -> Unit = {},
    onToggleSilentMode: () -> Unit = {},
    onOpenWifi: () -> Unit = {},
    onOpenHotspot: () -> Unit = {},
    onOpenAirplane: () -> Unit = {},
    onOpenData: () -> Unit = {},
    onOpenBluetooth: () -> Unit = {},
    onShareLocation: () -> Unit = {},
    onGoogleSearch: (String) -> Unit = {},
    onSaveContact: (String, String) -> Unit = { _, _ -> },
    onActivateAarti: () -> Unit = {},
    isNeonLightsEnabled: Boolean = true,
    onToggleNeonLights: () -> Unit = {},
    activeExecutingTask: TaskPlanEntity? = null,
    onPauseTask: () -> Unit = {},
    onResumeTask: () -> Unit = {},
    onCancelTask: () -> Unit = {},
    onDismissTask: () -> Unit = {},
    onDialNumber: (String) -> Unit = {},
    onYouTubeSongSearch: () -> Unit = {},
    onInstagramReels: () -> Unit = {},
    onFacebookReels: () -> Unit = {},
    onWhatsAppMessage: () -> Unit = {},
    isRedEdgeAlertActive: Boolean = false,
    onDismissRedEdgeAlert: () -> Unit = {},
    attachedPhotoBitmap: Bitmap? = null,
    onPhotoSelected: (Uri) -> Unit = {},
    onAnalyzeAttachedPhoto: (String) -> Unit = {},
    onClearAttachedPhoto: () -> Unit = {},
    isAlwaysListeningEnabled: Boolean = false,
    onToggleAlwaysListening: (Boolean) -> Unit = {},
    wakeStatusInfo: AartiWakeStatusInfo = AartiWakeStatusInfo(),
    selectedWakeWordId: String = WakeWordPreset.HEY_AARTI.id,
    neuralVoiceError: String? = null,
    onRetryVoice: () -> Unit = {},
    onDismissVoiceError: () -> Unit = {},
    onNavigate: (Screen) -> Unit,
    onRetryNetwork: () -> Unit,
    onOpenKeyConfig: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isLiveCameraActive by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onPhotoSelected(uri)
        }
    }

    // Runtime Permission Launcher for RECORD_AUDIO
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onToggleListening()
        } else {
            Toast.makeText(
                context,
                "माइक्रोफ़ोन परमिशन की आवश्यकता है। कृपया अनुमति दें।",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // Runtime Permission Launcher for Always-Listening ("Hey Aarti") + Notification privacy indicator
    val alwaysListeningPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micGranted) {
            onToggleAlwaysListening(true)
        } else {
            Toast.makeText(
                context,
                "Hey Aarti मोड के लिए माइक्रोफ़ोन परमिशन ज़रूरी है।",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun requestVoiceListening() {
        if (!isAssistantEnabled) {
            onToggleAssistant(true)
        }
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            onToggleListening()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun toggleAlwaysListeningSafe() {
        if (isAlwaysListeningEnabled) {
            onToggleAlwaysListening(false)
            return
        }
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val hasNotif = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        if (hasMic && hasNotif) {
            onToggleAlwaysListening(true)
        } else {
            val toRequest = buildList {
                if (!hasMic) add(Manifest.permission.RECORD_AUDIO)
                if (!hasNotif && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()
            alwaysListeningPermissionLauncher.launch(toRequest)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "dg_ai_fantasy_home")
    val micRingPulse by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.22f,
        animationSpec = infiniteRepeatable(
            animation = tween(950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "mic_pulse"
    )

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Magical Purple-Pink Moonlit Cherry Blossom Fantasy Backdrop
        FantasyBackdropOverlay(
            moodGlowColor = activeMood.primaryColor,
            isNeonLightsEnabled = isNeonLightsEnabled
        )

        // 2. Subtle Reactive Edge Glow Border
        NeonSideLights(
            isListening = isListening,
            isPlayingAudio = isPlayingAudio,
            assistantState = assistantState,
            rmsVolume = rmsVolume,
            speechAmplitude = speechAmplitude,
            isEnabled = isNeonLightsEnabled
        )

        // 3. Main Foreground Composition
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // TOP HEADER (Stylized DG AI + Aarti title on left, Status & Menu Button on right — NO circular logo)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.testTag("dg_ai_title_header")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "DG AI",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "✦",
                            color = Color(0xFFFFD54F),
                            fontSize = 15.sp
                        )
                    }
                    Text(
                        text = "Aarti • Always With You...",
                        color = Color(0xFFF3B8FF),
                        fontSize = 12.sp,
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Compact Live Status Pill
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color(0xCC180833),
                        border = BorderStroke(1.dp, activeMood.primaryColor.copy(alpha = 0.85f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { requestVoiceListening() }
                            .testTag("assistant_status_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isListening || assistantState == AssistantState.LISTENING -> NeonCyan
                                            isPlayingAudio || assistantState == AssistantState.SPEAKING -> NeonPink
                                            assistantState == AssistantState.THINKING -> Color(0xFFFFD700)
                                            else -> Color(0xFF00E676)
                                        }
                                    )
                            )
                            Text(
                                text = when {
                                    isListening || assistantState == AssistantState.LISTENING -> "Listening..."
                                    isPlayingAudio || assistantState == AssistantState.SPEAKING -> "Speaking..."
                                    assistantState == AssistantState.THINKING -> "Thinking..."
                                    else -> "Online"
                                },
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // User Dashboard Quick Entry
                    Surface(
                        shape = CircleShape,
                        color = Color(0xDD14183E),
                        border = BorderStroke(
                            1.5.dp,
                            Brush.linearGradient(listOf(NeonCyan, NeonPurple))
                        ),
                        modifier = Modifier
                            .size(50.dp)
                            .shadow(8.dp, CircleShape, spotColor = NeonCyan)
                            .clip(CircleShape)
                            .clickable { onNavigate(Screen.Dashboard) }
                            .testTag("top_dashboard_button")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "User Dashboard",
                                tint = NeonCyan,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "Studio",
                                color = Color(0xFFE0F7FF),
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 9.sp
                            )
                        }
                    }

                    // Circular Purple-Pink Neon Menu Button (Opens All Other Features)
                    Surface(
                        shape = CircleShape,
                        color = Color(0xDD1E093D),
                        border = BorderStroke(
                            1.5.dp,
                            Brush.linearGradient(listOf(NeonPink, NeonPurple))
                        ),
                        modifier = Modifier
                            .size(50.dp)
                            .shadow(10.dp, CircleShape, spotColor = NeonPink)
                            .clip(CircleShape)
                            .clickable { onNavigate(Screen.Menu) }
                            .testTag("top_menu_button")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = "Menu",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Menu",
                                color = Color(0xFFF7D6FF),
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 9.sp
                            )
                        }
                    }
                }
            }

            // CENTER STAGE: FULL-BODY HEAD-TO-TOE AARTI CHARACTER DIRECTLY ON FANTASY BACKDROP
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                AnimatedAartiAvatar(
                    assistantState = assistantState,
                    isListening = isListening,
                    isPlayingAudio = isPlayingAudio,
                    rmsVolume = rmsVolume,
                    speechAmplitude = speechAmplitude,
                    activeMood = activeMood,
                    isNeonLightsEnabled = isNeonLightsEnabled,
                    onClick = {
                        if (isPlayingAudio) onStopSpeaking()
                        if (isListening) {
                            onStopListening()
                        } else {
                            onActivateAarti()
                            requestVoiceListening()
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                    spokenText = assistantResponseText
                )

                // Single Always-Listening ON/OFF Privacy Pill
                val activeWakePreset = WakeWordPreset.fromId(selectedWakeWordId)
                val wakeLabelShort = activeWakePreset.displayLabel.substringBefore(" (")
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isAlwaysListeningEnabled) Color(0xCC06281A) else Color(0xCC1B0D34),
                    border = BorderStroke(
                        1.2.dp,
                        if (isAlwaysListeningEnabled) Color(0xFF00E676) else Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(top = 6.dp, start = 2.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { toggleAlwaysListeningSafe() }
                        .testTag("always_listening_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isAlwaysListeningEnabled) Color(0xFF00E676)
                                    else Color.White.copy(alpha = 0.4f)
                                )
                        )
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = if (isAlwaysListeningEnabled) "$wakeLabelShort Listening On" else "$wakeLabelShort Listening Off",
                            tint = if (isAlwaysListeningEnabled) Color(0xFF00E676) else Color.White.copy(alpha = 0.78f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isAlwaysListeningEnabled) "$wakeLabelShort ON" else "$wakeLabelShort OFF",
                            color = if (isAlwaysListeningEnabled) Color(0xFF00E676) else Color.White.copy(alpha = 0.86f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                val isWakeWarningState = isAlwaysListeningEnabled && (
                    wakeStatusInfo.state == AartiWakeState.PAUSED_MIC_IN_USE ||
                        wakeStatusInfo.state == AartiWakeState.PAUSED_BATTERY_SAVER ||
                        wakeStatusInfo.state == AartiWakeState.ERROR_MIC_PERMISSION ||
                        wakeStatusInfo.state == AartiWakeState.ERROR_AUDIO_HARDWARE ||
                        wakeStatusInfo.state == AartiWakeState.ERROR_SPEECH_UNAVAILABLE ||
                        wakeStatusInfo.state == AartiWakeState.ERROR_SERVICE_START_BLOCKED
                    )
                if (isWakeWarningState) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xDD2A1600),
                        border = BorderStroke(1.dp, Color(0xFFFFB74D).copy(alpha = 0.85f)),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = 56.dp, start = 2.dp, end = 120.dp)
                            .clickable { onNavigate(Screen.Settings) }
                            .testTag("home_always_listening_status_badge")
                    ) {
                        Text(
                            text = wakeStatusInfo.hindiMessage,
                            color = Color(0xFFFFE082),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xCC0D1812),
                    border = BorderStroke(1.2.dp, Color(0xFF9EFF00).copy(alpha = 0.85f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 6.dp, end = 2.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onNavigate(Screen.GestureParticles) }
                        .testTag("home_gesture_particles_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "3D Hand Gesture Particles",
                            tint = Color(0xFFFFEE22),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "3D Gestures",
                            color = Color(0xFF9EFF00),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // ATTACHED PHOTO REFERENCE CARD (Visible when user picks a photo)
            if (attachedPhotoBitmap != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xDD1A0A35),
                    border = BorderStroke(1.2.dp, NeonCyan.copy(alpha = 0.85f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .testTag("attached_photo_preview_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            bitmap = attachedPhotoBitmap.asImageBitmap(),
                            contentDescription = "Uploaded Photo Preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .border(1.dp, NeonCyan, RoundedCornerShape(8.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Visual Reference Active",
                                color = NeonCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "बोलें या Analyze दबाएं",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = { onAnalyzeAttachedPhoto("") },
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("analyze_attached_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Analyze Photo",
                                tint = NeonCyan
                            )
                        }
                        IconButton(
                            onClick = onClearAttachedPhoto,
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("clear_attached_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove Photo",
                                tint = Color(0xFFFF7597)
                            )
                        }
                    }
                }
            }

            // AI TASK PROGRESS CARD (Only shown when background automation task is active)
            if (activeExecutingTask != null) {
                AITaskExecutionCard(
                    task = activeExecutingTask,
                    onPause = onPauseTask,
                    onResume = onResumeTask,
                    onCancel = onCancelTask,
                    onDismiss = onDismissTask
                )
                Spacer(modifier = Modifier.height(6.dp))
            }

            // COMPACT LAB MODE VOICE ERROR + RETRY BANNER (Shown only when strict natural voice lock blocks robotic fallback)
            if (!neuralVoiceError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xDD2E0B18),
                    border = BorderStroke(1.dp, Color(0xFFFF6E8D).copy(alpha = 0.88f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp)
                        .testTag("home_voice_error_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Natural Voice Error",
                            tint = Color(0xFFFF8FA3),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = neuralVoiceError,
                            color = Color(0xFFFFD6DF),
                            fontSize = 10.5.sp,
                            lineHeight = 13.5.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onRetryVoice,
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("home_voice_retry_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Retry Natural Voice",
                                tint = NeonCyan
                            )
                        }
                        IconButton(
                            onClick = onDismissVoiceError,
                            modifier = Modifier
                                .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("home_voice_error_dismiss_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss Voice Error",
                                tint = Color(0xFFFF8FA3)
                            )
                        }
                    }
                }
            }

            // SLIM TRANSLUCENT DIALOGUE BAR + SEPARATE PHOTO UPLOAD BUTTON
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xC2170930),
                border = BorderStroke(1.dp, activeMood.primaryColor.copy(alpha = 0.72f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        if (isPlayingAudio) onStopSpeaking()
                        if (isListening) {
                            onStopListening()
                        } else {
                            onActivateAarti()
                            requestVoiceListening()
                        }
                    }
                    .testTag("aarti_speech_bubble")
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = activeMood.primaryColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hello Boss! • ${activeMood.emoji} ${activeMood.title}",
                            color = Color.White,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                livePartialText.isNotBlank() -> livePartialText
                                assistantResponseText.isNotBlank() -> assistantResponseText
                                else -> "नमस्ते! बताइए, आज मैं आपकी क्या मदद कर सकती हूँ?"
                            },
                            color = Color(0xFFF3D5FF),
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF28104B),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("upload_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Upload Photo",
                            tint = NeonCyan,
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // FOUR MAIN INTERACTIVE NEON MODES BELOW AARTI (HAPPY, SAD, LOVE, HERO)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AartiMoodMode.entries.forEach { mood ->
                    val isSelected = mood == activeMood
                    NeonMoodModeButton(
                        mood = mood,
                        isSelected = isSelected,
                        onClick = { onSelectMood(mood) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // BOTTOM PURPLE-PINK NEON VOICE MICROPHONE + WAVES + "Tap to Talk"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val activeWaveEnergy = if (isPlayingAudio) speechAmplitude.coerceAtLeast(0.25f) else rmsVolume
                SoundwaveBars(
                    isActive = isListening || isPlayingAudio,
                    rmsVolume = activeWaveEnergy,
                    waveColor = NeonPink
                )

                Spacer(modifier = Modifier.width(14.dp))

                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clickable {
                            if (isPlayingAudio) onStopSpeaking()
                            if (isListening) {
                                onStopListening()
                            } else {
                                onActivateAarti()
                                requestVoiceListening()
                            }
                        }
                        .testTag("hero_center_mic_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isListening) (70 * micRingPulse).dp else 70.dp)
                            .clip(CircleShape)
                            .border(
                                1.5.dp,
                                Brush.linearGradient(listOf(NeonPink, NeonPurple)),
                                CircleShape
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        if (isListening) NeonPink else Color(0xFF9D4EDD),
                                        Color(0xFF28084B)
                                    )
                                )
                            )
                            .shadow(
                                elevation = if (isListening || isPlayingAudio) 18.dp else 10.dp,
                                shape = CircleShape,
                                spotColor = NeonPink
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mic,
                            contentDescription = "Tap to Talk",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(14.dp))

                SoundwaveBars(
                    isActive = isListening || isPlayingAudio,
                    rmsVolume = activeWaveEnergy,
                    waveColor = NeonPurple
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = NeonPink,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (isListening) "Listening..." else "Tap to Talk",
                    color = Color(0xFFFCE7FF),
                    fontSize = 13.sp,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.SemiBold
                )
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = NeonPink,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        // Live Camera Scanner AR Overlay
        AnimatedVisibility(
            visible = isLiveCameraActive,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            LiveCameraScannerView(
                isCameraActive = isLiveCameraActive,
                onCloseCamera = { isLiveCameraActive = false }
            )
        }

        // Phone Guard Red Light Alert Overlay
        RedEdgeAlertOverlay(
            isAlertActive = isRedEdgeAlertActive,
            onDismiss = onDismissRedEdgeAlert
        )
    }
}

@Composable
private fun NeonMoodModeButton(
    mood: AartiMoodMode,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val glowAlpha = if (isSelected) 0.34f else 0.14f
    val borderWidth = if (isSelected) 2.2.dp else 1.2.dp

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xCC16082E),
        border = BorderStroke(
            width = borderWidth,
            brush = Brush.verticalGradient(
                listOf(
                    mood.primaryColor.copy(alpha = if (isSelected) 1f else 0.72f),
                    mood.secondaryColor.copy(alpha = if (isSelected) 0.95f else 0.55f)
                )
            )
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(82.dp)
            .shadow(
                elevation = if (isSelected) 14.dp else 4.dp,
                shape = RoundedCornerShape(16.dp),
                spotColor = mood.primaryColor
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("mode_btn_${mood.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        listOf(
                            mood.primaryColor.copy(alpha = glowAlpha),
                            Color.Transparent
                        )
                    )
                )
                .padding(horizontal = 4.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = mood.emoji,
                    fontSize = 23.sp
                )
                Text(
                    text = mood.shortLabel,
                    color = if (isSelected) Color.White else mood.primaryColor.copy(alpha = 0.92f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = 11.5.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun SoundwaveBars(
    isActive: Boolean,
    rmsVolume: Float,
    waveColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        val barHeights = listOf(8.dp, 16.dp, 24.dp, 14.dp, 8.dp)
        barHeights.forEachIndexed { index, height ->
            val dynamicMultiplier = if (isActive) 1f + (rmsVolume * ((index % 3) + 1) * 0.22f) else 1f
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(height * dynamicMultiplier)
                    .clip(RoundedCornerShape(2.dp))
                    .background(waveColor.copy(alpha = if (isActive) 0.95f else 0.58f))
            )
        }
    }
}
