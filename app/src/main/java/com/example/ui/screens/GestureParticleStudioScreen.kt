package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.gesture.CameraHandGestureAnalyzer
import com.example.gesture.GestureParticleViewport
import com.example.gesture.GestureStudioMode
import com.example.gesture.HandGestureType
import com.example.gesture.HandTrackingState
import com.example.gesture.ParticleColorConfig
import com.example.gesture.ParticleColorMode
import com.example.gesture.ParticleColorPalette
import com.example.gesture.ParticleInteractionBounds
import com.example.gesture.ParticlePerformanceMode
import com.example.gesture.ParticleSingleColor
import com.example.gesture.ParticleTelemetry
import com.example.gesture.isRobolectricEnvironment
import kotlinx.coroutines.delay
import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

private val NeonCyan = Color(0xFF00EBFF)
private val NeonPurple = Color(0xFFB842FF)
private val NeonPink = Color(0xFFFF38BD)
private val NeonLimeGreen = Color(0xFF9EFF00)
private val NeonSolarYellow = Color(0xFFFFEE22)
private val HologramDark = Color(0xFF05080F)

private val CORE_TEST_GESTURES = listOf(
    HandGestureType.OPEN_HAND,
    HandGestureType.TWO_FINGER_PEACE,
    HandGestureType.HAND_FOLLOW_TRAILS,
    HandGestureType.CLOSED_FIST,
    HandGestureType.ROCK_SIGN_SWORD
)

@Composable
fun GestureParticleStudioScreen(
    initialMode: GestureStudioMode = GestureStudioMode.TEST_MODE,
    initialGesture: HandGestureType = HandGestureType.OPEN_HAND,
    initialPerformanceMode: ParticlePerformanceMode = ParticlePerformanceMode.ULTRA_5000,
    initialColorConfig: ParticleColorConfig = ParticleColorConfig(),
    isVoiceActivated: Boolean = false,
    isVoiceListening: Boolean = false,
    isSpeechRecognitionAvailable: Boolean = true,
    speechStatusText: String = "",
    voiceErrorMessage: String? = null,
    onToggleVoiceListening: () -> Unit = {},
    onDeactivateByVoice: () -> Unit = {},
    onPerformanceModeChange: (ParticlePerformanceMode) -> Unit = {},
    onColorConfigChange: (ParticleColorConfig) -> Unit = {},
    onSpeakReaction: (String) -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val numberFormat = remember { NumberFormat.getNumberInstance(Locale.US) }

    var studioMode by remember { mutableStateOf(initialMode) }
    var performanceMode by remember { mutableStateOf(initialPerformanceMode) }
    var colorConfig by remember(initialColorConfig) { mutableStateOf(initialColorConfig) }
    var showCustomizationPanel by remember { mutableStateOf(false) }
    var isFrontCamera by remember { mutableStateOf(true) }
    var showHandSkeleton by remember { mutableStateOf(true) }
    var autoDemoActive by remember { mutableStateOf(false) }
    var resetToken by remember { mutableIntStateOf(0) }
    var cameraDeniedMessage by remember { mutableStateOf<String?>(null) }
    var micDeniedMessage by remember { mutableStateOf<String?>(null) }
    var lifecycleInterruptedMessage by remember { mutableStateOf<String?>(null) }

    fun updateColorConfig(transform: (ParticleColorConfig) -> ParticleColorConfig) {
        val updated = transform(colorConfig)
        colorConfig = updated
        onColorConfigChange(updated)
    }

    var handState by remember {
        mutableStateOf(
            HandTrackingState(
                detectedGesture = initialGesture,
                isHandDetected = true,
                handX = 0f,
                handY = 0f,
                confidence = 1f,
                estimatedFingerCount = when (initialGesture) {
                    HandGestureType.CLOSED_FIST -> 0
                    HandGestureType.TWO_FINGER_PEACE, HandGestureType.ROCK_SIGN_SWORD -> 2
                    else -> 5
                },
                landmarks = CameraHandGestureAnalyzer.buildEstimatedLandmarks21(0f, 0f, initialGesture),
                trackingSource = when {
                    initialMode == GestureStudioMode.TEST_MODE -> "Test Mode Manual"
                    isVoiceActivated -> "Voice Activated • Tracking Ready"
                    else -> "CameraX Standby"
                }
            )
        )
    }

    var telemetry by remember {
        mutableStateOf(
            ParticleTelemetry(
                activeParticleCount = initialPerformanceMode.targetParticles,
                maxParticleCount = 5000,
                currentFps = 60f,
                frameTimeMs = 16.6f,
                activeGesture = initialGesture,
                activeFormationName = initialGesture.effectName
            )
        )
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    fun openAppPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        cameraDeniedMessage = if (granted) {
            null
        } else {
            "Camera permission denied. Open Android Settings > Apps > DG AI > Permissions > Camera and select Allow to track your hand automatically."
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            micDeniedMessage = null
            onToggleVoiceListening()
        } else {
            micDeniedMessage =
                "Microphone permission denied. Open Android Settings > Apps > DG AI > Permissions > Microphone and select Allow to use voice commands like 'Aarti, Gesture Control Off Karo'."
        }
    }

    fun handleVoiceMicClick() {
        val grantedNow = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        hasMicPermission = grantedNow
        if (grantedNow) {
            micDeniedMessage = null
            onToggleVoiceListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    // Request camera permission automatically when entering Live Camera Gesture Control
    LaunchedEffect(studioMode) {
        if (studioMode == GestureStudioMode.LIVE_CAMERA) {
            val grantedNow = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            hasCameraPermission = grantedNow
            if (!grantedNow) {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            } else {
                cameraDeniedMessage = null
            }
        }
    }

    // Re-sync permissions & handle Android background interruption notice
    DisposableEffect(lifecycleOwner, studioMode) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    hasCameraPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    hasMicPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasCameraPermission) cameraDeniedMessage = null
                    if (hasMicPermission) micDeniedMessage = null
                }
                Lifecycle.Event.ON_STOP -> {
                    if (studioMode == GestureStudioMode.LIVE_CAMERA) {
                        lifecycleInterruptedMessage =
                            "Android paused camera/microphone access while DG AI left the foreground. Reopen DG AI and say 'Aarti, Gesture Control On Karo' to reactivate."
                    }
                }
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Optional Test Mode auto cycle preview
    LaunchedEffect(autoDemoActive, studioMode) {
        if (autoDemoActive && studioMode == GestureStudioMode.TEST_MODE) {
            var idx = CORE_TEST_GESTURES.indexOf(handState.detectedGesture).coerceAtLeast(0)
            while (autoDemoActive && studioMode == GestureStudioMode.TEST_MODE) {
                delay(2600L)
                idx = (idx + 1) % CORE_TEST_GESTURES.size
                val nextGesture = CORE_TEST_GESTURES[idx]
                val nx = if (nextGesture == HandGestureType.HAND_FOLLOW_TRAILS) 0.35f else 0f
                val ny = if (nextGesture == HandGestureType.HAND_FOLLOW_TRAILS) 0.15f else 0f
                handState = HandTrackingState(
                    detectedGesture = nextGesture,
                    isHandDetected = true,
                    handX = nx,
                    handY = ny,
                    velocityX = if (nextGesture == HandGestureType.HAND_FOLLOW_TRAILS) 1.2f else 0f,
                    velocityY = if (nextGesture == HandGestureType.HAND_FOLLOW_TRAILS) 0.4f else 0f,
                    confidence = 1f,
                    estimatedFingerCount = when (nextGesture) {
                        HandGestureType.CLOSED_FIST -> 0
                        HandGestureType.TWO_FINGER_PEACE, HandGestureType.ROCK_SIGN_SWORD -> 2
                        else -> 5
                    },
                    landmarks = CameraHandGestureAnalyzer.buildEstimatedLandmarks21(nx, ny, nextGesture),
                    trackingSource = "Auto Demo Preview"
                )
            }
        }
    }

    fun selectManualGesture(gesture: HandGestureType) {
        autoDemoActive = false
        studioMode = GestureStudioMode.TEST_MODE
        handState = HandTrackingState(
            detectedGesture = gesture,
            isHandDetected = true,
            handX = handState.handX,
            handY = handState.handY,
            velocityX = if (gesture == HandGestureType.HAND_FOLLOW_TRAILS) 1.15f else 0f,
            velocityY = if (gesture == HandGestureType.HAND_FOLLOW_TRAILS) 0.45f else 0f,
            confidence = 1f,
            estimatedFingerCount = when (gesture) {
                HandGestureType.CLOSED_FIST -> 0
                HandGestureType.TWO_FINGER_PEACE, HandGestureType.ROCK_SIGN_SWORD -> 2
                HandGestureType.OPEN_HAND -> 5
                HandGestureType.HAND_FOLLOW_TRAILS -> 4
                HandGestureType.IDLE_ORBIT -> 0
            },
            landmarks = CameraHandGestureAnalyzer.buildEstimatedLandmarks21(
                handState.handX,
                handState.handY,
                gesture
            ),
            trackingSource = "Test Mode Manual"
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(HologramDark, Color(0xFF07110A), Color(0xFF04060A))
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
        ) {
            // Top Navigation & Mode Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("gesture_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Column {
                        Text(
                            text = "Aarti 3D Gestures",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "5,000-Particle Multicolor Engine",
                            color = NeonCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showCustomizationPanel = !showCustomizationPanel },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("gesture_customize_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = "Customize Particle Colors and Interaction Area",
                            tint = if (showCustomizationPanel) NeonPink else NeonCyan
                        )
                    }

                    if (isSpeechRecognitionAvailable) {
                        IconButton(
                            onClick = { handleVoiceMicClick() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("gesture_voice_mic_btn")
                        ) {
                            Icon(
                                imageVector = if (isVoiceListening) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                                contentDescription = if (isVoiceListening) "Stop Voice Command" else "Voice Command (Say Gesture Control Off Karo)",
                                tint = if (isVoiceListening) Color(0xFFFF4081) else NeonLimeGreen
                            )
                        }
                    }

                    if (studioMode == GestureStudioMode.LIVE_CAMERA && hasCameraPermission) {
                        IconButton(
                            onClick = { isFrontCamera = !isFrontCamera },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("gesture_flip_camera_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FlipCameraAndroid,
                                contentDescription = "Flip Camera",
                                tint = NeonSolarYellow
                            )
                        }
                    }

                    IconButton(
                        onClick = { showHandSkeleton = !showHandSkeleton },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("gesture_skeleton_toggle")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = "Toggle Hand Tracking Skeleton",
                            tint = if (showHandSkeleton) NeonCyan else Color.White.copy(alpha = 0.45f)
                        )
                    }
                }
            }

            // Voice Activation / Privacy / Permission Status Strip
            if (isVoiceActivated || isVoiceListening || micDeniedMessage != null || lifecycleInterruptedMessage != null || !voiceErrorMessage.isNullOrBlank()) {
                val stripText = when {
                    micDeniedMessage != null -> micDeniedMessage!!
                    lifecycleInterruptedMessage != null -> lifecycleInterruptedMessage!!
                    !voiceErrorMessage.isNullOrBlank() -> voiceErrorMessage
                    isVoiceListening -> speechStatusText.ifBlank { "Listening... Say 'Aarti, Gesture Control Off Karo'" }
                    else -> "Voice Gesture Control Active • Tap Mic & say 'Aarti, Gesture Control Off Karo' to stop & release camera"
                }
                val isWarning = micDeniedMessage != null || lifecycleInterruptedMessage != null || !voiceErrorMessage.isNullOrBlank()
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isWarning) Color(0xFF2B1218) else Color(0xFF0E1D16),
                    border = BorderStroke(
                        1.dp,
                        if (isWarning) Color(0xFFFF5252).copy(alpha = 0.7f) else NeonLimeGreen.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .testTag(if (micDeniedMessage != null) "gesture_mic_permission_notice" else "gesture_voice_status_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stripText,
                            color = if (isWarning) Color(0xFFFFB4B4) else NeonLimeGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (micDeniedMessage != null) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFFF5252).copy(alpha = 0.22f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { openAppPermissionSettings() }
                                    .testTag("gesture_open_settings_mic_btn")
                            ) {
                                Text(
                                    text = "Settings",
                                    color = Color.White,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                            }
                        } else if (isVoiceActivated) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFFF5252).copy(alpha = 0.20f),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onDeactivateByVoice() }
                                    .testTag("gesture_stop_release_btn")
                            ) {
                                Text(
                                    text = "Stop",
                                    color = Color(0xFFFF8A80),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            // Live Camera vs Gesture Test Mode Switch Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModePillTab(
                    label = "Live Camera",
                    icon = Icons.Rounded.CameraAlt,
                    selected = studioMode == GestureStudioMode.LIVE_CAMERA,
                    tag = "gesture_mode_live_tab",
                    modifier = Modifier.weight(1f)
                ) {
                    autoDemoActive = false
                    lifecycleInterruptedMessage = null
                    studioMode = GestureStudioMode.LIVE_CAMERA
                }

                ModePillTab(
                    label = "Test Mode",
                    icon = Icons.Rounded.Science,
                    selected = studioMode == GestureStudioMode.TEST_MODE,
                    tag = "gesture_mode_test_tab",
                    modifier = Modifier.weight(1f)
                ) {
                    studioMode = GestureStudioMode.TEST_MODE
                    handState = handState.copy(
                        isHandDetected = true,
                        trackingSource = "Test Mode Manual",
                        landmarks = CameraHandGestureAnalyzer.buildEstimatedLandmarks21(
                            handState.handX,
                            handState.handY,
                            handState.detectedGesture
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Central Interactive 3D Particle Viewport (+ CameraX Feed in Live Camera Mode)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF030508))
            ) {
                if (studioMode == GestureStudioMode.LIVE_CAMERA) {
                    if (hasCameraPermission && !isRobolectricEnvironment()) {
                        LiveCameraParticlePreview(
                            isFrontCamera = isFrontCamera,
                            lifecycleOwner = lifecycleOwner,
                            onHandTrackingUpdate = { detected ->
                                val outside = detected.isHandDetected &&
                                    !colorConfig.bounds.isInsideArea(detected.handX, detected.handY)
                                handState = detected.copy(isHandOutsideBounds = outside)
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else if (!hasCameraPermission) {
                        CameraPermissionCard(
                            deniedGuidance = cameraDeniedMessage,
                            onGrantClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                            onOpenAppSettings = { openAppPermissionSettings() },
                            onSwitchToTestMode = { studioMode = GestureStudioMode.TEST_MODE },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                // Render 3D Particles over Camera (when permitted) or Cosmic Background (in Test Mode)
                val showParticleStage = studioMode == GestureStudioMode.TEST_MODE || hasCameraPermission
                if (showParticleStage) {
                    GestureParticleViewport(
                        handState = handState,
                        performanceMode = performanceMode,
                        colorConfig = colorConfig,
                        showHandSkeleton = showHandSkeleton,
                        showInteractionBoundaryFrame = true,
                        enableTouchTracking = studioMode == GestureStudioMode.TEST_MODE,
                        resetToken = resetToken,
                        onTelemetryUpdate = { updated -> telemetry = updated },
                        onSimulatedHandMove = { nx, ny, isDragging ->
                            val dx = (nx - handState.handX) * 6f
                            val dy = (ny - handState.handY) * 6f
                            val nextGesture = if (isDragging) {
                                HandGestureType.HAND_FOLLOW_TRAILS
                            } else {
                                handState.detectedGesture
                            }
                            val outside = !colorConfig.bounds.isInsideArea(nx, ny)
                            handState = handState.copy(
                                detectedGesture = nextGesture,
                                isHandDetected = true,
                                handX = nx,
                                handY = ny,
                                velocityX = dx,
                                velocityY = dy,
                                confidence = 1f,
                                landmarks = CameraHandGestureAnalyzer.buildEstimatedLandmarks21(nx, ny, nextGesture),
                                isHandOutsideBounds = outside,
                                trackingSource = when {
                                    outside -> "Guided Inside Zone"
                                    isDragging -> "Touch Hand Trail"
                                    else -> "Test Mode Touch"
                                }
                            )
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Top HUD Telemetry Strip inside Viewport
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xBB070C10),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.50f)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(10.dp)
                        .testTag("gesture_telemetry_hud")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = handState.detectedGesture.effectName,
                                color = NeonSolarYellow,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("gesture_active_formation_title")
                            )
                            Text(
                                text = "${handState.trackingSource} • X:${String.format(Locale.US, "%.2f", handState.handX)} Y:${String.format(Locale.US, "%.2f", handState.handY)} • ${colorConfig.colorMode.label}",
                                color = Color.White.copy(alpha = 0.80f),
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = NeonPurple.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, NeonCyan)
                        ) {
                            Text(
                                text = "${numberFormat.format(telemetry.activeParticleCount)} pts • ${telemetry.currentFps.toInt()} FPS",
                                color = NeonCyan,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("gesture_particle_count_badge")
                            )
                        }
                    }
                }

                // Bottom Aarti Reaction & Bounded Zone Hint
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xCC0A1114),
                    border = BorderStroke(
                        1.dp,
                        if (handState.isHandOutsideBounds) Color(0xFFFF8C1F).copy(alpha = 0.70f)
                        else NeonPurple.copy(alpha = 0.50f)
                    ),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(10.dp)
                        .testTag("gesture_aarti_reaction_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Aarti Reaction",
                            tint = NeonSolarYellow,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = handState.detectedGesture.aartiReaction,
                                color = Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("gesture_active_aarti_reaction")
                            )
                            val helperText = when {
                                handState.isHandOutsideBounds ->
                                    "Bounded Zone • Guiding particles smoothly inside center area"
                                studioMode == GestureStudioMode.TEST_MODE ->
                                    "Drag inside the centered frame to weave multicolor trails"
                                else -> null
                            }
                            if (helperText != null) {
                                Text(
                                    text = helperText,
                                    color = if (handState.isHandOutsideBounds) Color(0xFFFFB25E) else NeonCyan.copy(alpha = 0.88f),
                                    fontSize = 10.sp
                                )
                            }
                        }
                        IconButton(
                            onClick = { onSpeakReaction(handState.detectedGesture.aartiReaction) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("gesture_speak_reaction_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Speak Aarti Reaction",
                                tint = NeonCyan
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Dedicated Gesture Test Mode, Multicolor Customization & Performance Control Dock
            Surface(
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                color = Color(0xFF0C1418),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showCustomizationPanel) {
                        ParticleColorAndAreaCustomizationPanel(
                            colorConfig = colorConfig,
                            onUpdate = { updateColorConfig { _ -> it } },
                            onClose = { showCustomizationPanel = false }
                        )
                    }

                    // Row 1: Particle Quality / Performance Presets + Colors & Area + Auto Demo + Reset
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (showCustomizationPanel) NeonPink.copy(alpha = 0.22f) else NeonPurple.copy(alpha = 0.16f),
                            border = BorderStroke(
                                1.dp,
                                if (showCustomizationPanel) NeonPink else NeonCyan.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showCustomizationPanel = !showCustomizationPanel }
                                .testTag("gesture_colors_area_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = "Colors and Area Settings",
                                    tint = if (showCustomizationPanel) NeonPink else NeonCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (showCustomizationPanel) "Hide Colors" else "Colors & Area",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        ParticlePerformanceMode.entries.forEach { mode ->
                            val selected = mode == performanceMode
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) NeonCyan.copy(alpha = 0.20f) else Color(0xFF131F25),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) NeonCyan else Color.White.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        performanceMode = mode
                                        onPerformanceModeChange(mode)
                                    }
                                    .testTag("gesture_perf_${mode.name}")
                            ) {
                                Text(
                                    text = mode.label,
                                    color = if (selected) NeonCyan else Color.White.copy(alpha = 0.85f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (autoDemoActive) NeonSolarYellow.copy(alpha = 0.22f) else Color(0xFF131F25),
                            border = BorderStroke(1.dp, if (autoDemoActive) NeonSolarYellow else Color.White.copy(alpha = 0.2f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    studioMode = GestureStudioMode.TEST_MODE
                                    autoDemoActive = !autoDemoActive
                                }
                                .testTag("gesture_auto_demo_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (autoDemoActive) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    contentDescription = "Auto Demo",
                                    tint = NeonSolarYellow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (autoDemoActive) "Stop Demo" else "Auto Demo",
                                    color = NeonSolarYellow,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF131F25),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    resetToken++
                                    selectManualGesture(HandGestureType.OPEN_HAND)
                                }
                                .testTag("gesture_reset_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Reset Particles",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Reset",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Row 2: Manual Triggers for All 5 Core Gestures (Always visible & accessible)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CORE_TEST_GESTURES.forEach { gesture ->
                            val isSelected = handState.detectedGesture == gesture
                            val badge = when (gesture) {
                                HandGestureType.OPEN_HAND -> "🖐️"
                                HandGestureType.TWO_FINGER_PEACE -> "✌️"
                                HandGestureType.HAND_FOLLOW_TRAILS -> "👋"
                                HandGestureType.CLOSED_FIST -> "✊"
                                HandGestureType.ROCK_SIGN_SWORD -> "🤘"
                                HandGestureType.IDLE_ORBIT -> "✨"
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) NeonPurple.copy(alpha = 0.22f) else Color(0xFF131E24),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) NeonCyan else NeonPurple.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { selectManualGesture(gesture) }
                                    .testTag("gesture_btn_${gesture.name}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "$badge ${gesture.title}",
                                        color = if (isSelected) NeonSolarYellow else Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = gesture.effectName,
                                        color = if (isSelected) NeonCyan else Color.White.copy(alpha = 0.65f),
                                        fontSize = 9.5.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParticleColorAndAreaCustomizationPanel(
    colorConfig: ParticleColorConfig,
    onUpdate: (ParticleColorConfig) -> Unit,
    onClose: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF101A21),
        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 320.dp)
            .testTag("gesture_customization_panel")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Multicolor & Bounded Area Studio",
                    color = NeonCyan,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF1A2832),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onClose)
                        .testTag("gesture_customization_close_btn")
                ) {
                    Text(
                        text = "Done",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Color Modes: Rainbow / Multicolor / Palette / Single Color
            Text(
                text = "Color Mode",
                color = Color.White.copy(alpha = 0.80f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ParticleColorMode.entries.forEach { mode ->
                    val selected = colorConfig.colorMode == mode
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) NeonPurple.copy(alpha = 0.28f) else Color(0xFF16222B),
                        border = BorderStroke(
                            1.dp,
                            if (selected) NeonCyan else Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onUpdate(colorConfig.copy(colorMode = mode)) }
                            .testTag("gesture_colormode_${mode.name}")
                    ) {
                        Text(
                            text = mode.label,
                            color = if (selected) NeonCyan else Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // 8 Single Colors
            Text(
                text = "Single Colors",
                color = Color.White.copy(alpha = 0.80f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ParticleSingleColor.entries.forEach { swatch ->
                    val selected = colorConfig.colorMode == ParticleColorMode.SINGLE &&
                        colorConfig.singleColor == swatch
                    val swatchColor = Color(swatch.argb)
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) swatchColor.copy(alpha = 0.24f) else Color(0xFF16222B),
                        border = BorderStroke(
                            if (selected) 1.5.dp else 1.dp,
                            if (selected) swatchColor else Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onUpdate(
                                    colorConfig.copy(
                                        colorMode = ParticleColorMode.SINGLE,
                                        singleColor = swatch
                                    )
                                )
                            }
                            .testTag("gesture_single_color_${swatch.name}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                            )
                            Text(
                                text = swatch.label,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.84f),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Palette Presets
            Text(
                text = "Palette Presets",
                color = Color.White.copy(alpha = 0.80f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ParticleColorPalette.entries.forEach { palette ->
                    val selected = colorConfig.colorMode == ParticleColorMode.PALETTE &&
                        colorConfig.selectedPalette == palette
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) NeonCyan.copy(alpha = 0.22f) else Color(0xFF16222B),
                        border = BorderStroke(
                            1.dp,
                            if (selected) NeonCyan else Color.White.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onUpdate(
                                    colorConfig.copy(
                                        colorMode = ParticleColorMode.PALETTE,
                                        selectedPalette = palette
                                    )
                                )
                            }
                            .testTag("gesture_palette_${palette.name}")
                    ) {
                        Text(
                            text = palette.label,
                            color = if (selected) NeonCyan else Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            // Auto Color Cycling Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto Color Cycling",
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Continuously transitions particle hues smoothly",
                        color = Color.White.copy(alpha = 0.68f),
                        fontSize = 10.sp
                    )
                }
                Switch(
                    checked = colorConfig.autoColorCycling,
                    onCheckedChange = { checked ->
                        onUpdate(colorConfig.copy(autoColorCycling = checked))
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = NeonCyan
                    ),
                    modifier = Modifier.testTag("gesture_auto_cycle_switch")
                )
            }

            // Glow & Brightness Sliders
            CustomizationSliderRow(
                label = "Glow Intensity",
                valueText = "${(colorConfig.glowIntensity * 100f).roundToInt()}%",
                value = colorConfig.glowIntensity,
                range = 0.35f..1.35f,
                accent = NeonPink,
                tag = "gesture_glow_slider"
            ) { v ->
                onUpdate(colorConfig.copy(glowIntensity = v))
            }

            CustomizationSliderRow(
                label = "Particle Brightness",
                valueText = "${(colorConfig.brightness * 100f).roundToInt()}%",
                value = colorConfig.brightness,
                range = 0.45f..1.25f,
                accent = NeonSolarYellow,
                tag = "gesture_brightness_slider"
            ) { v ->
                onUpdate(colorConfig.copy(brightness = v))
            }

            // Bounded Interaction Area Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bounded Interaction Area",
                    color = NeonCyan,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFF1A2832),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            onUpdate(colorConfig.copy(bounds = ParticleInteractionBounds()))
                        }
                        .testTag("gesture_area_reset_btn")
                ) {
                    Text(
                        text = "Center & Reset",
                        color = NeonSolarYellow,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }

            CustomizationSliderRow(
                label = "Area Size",
                valueText = "${(colorConfig.bounds.safeSize * 100f).roundToInt()}%",
                value = colorConfig.bounds.safeSize,
                range = 0.38f..0.78f,
                accent = NeonCyan,
                tag = "gesture_area_size_slider"
            ) { v ->
                onUpdate(colorConfig.copy(bounds = colorConfig.bounds.copy(sizeScale = v)))
            }

            CustomizationSliderRow(
                label = "Area Center X",
                valueText = String.format(Locale.US, "%.2f", colorConfig.bounds.safeCenterX),
                value = colorConfig.bounds.safeCenterX,
                range = -0.28f..0.28f,
                accent = NeonPurple,
                tag = "gesture_area_x_slider"
            ) { v ->
                onUpdate(colorConfig.copy(bounds = colorConfig.bounds.copy(centerX = v)))
            }

            CustomizationSliderRow(
                label = "Area Center Y",
                valueText = String.format(Locale.US, "%.2f", colorConfig.bounds.safeCenterY),
                value = colorConfig.bounds.safeCenterY,
                range = -0.22f..0.22f,
                accent = NeonLimeGreen,
                tag = "gesture_area_y_slider"
            ) { v ->
                onUpdate(colorConfig.copy(bounds = colorConfig.bounds.copy(centerY = v)))
            }
        }
    }
}

@Composable
private fun CustomizationSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color,
    tag: String,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = valueText,
                color = accent,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(tag)
        )
    }
}

@Composable
private fun ModePillTab(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) NeonLimeGreen.copy(alpha = 0.2f) else Color(0xFF10191E),
        border = BorderStroke(1.2.dp, if (selected) NeonLimeGreen else Color.White.copy(alpha = 0.16f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) NeonLimeGreen else Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun LiveCameraParticlePreview(
    isFrontCamera: Boolean,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    onHandTrackingUpdate: (HandTrackingState) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val analyzer = remember {
        CameraHandGestureAnalyzer(
            isFrontCamera = isFrontCamera,
            onTrackingUpdate = onHandTrackingUpdate
        )
    }

    LaunchedEffect(isFrontCamera) {
        analyzer.isFrontCamera = isFrontCamera
    }

    val previewView = remember(context) {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(isFrontCamera, lifecycleOwner) {
        var boundProvider: ProcessCameraProvider? = null
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                boundProvider = cameraProvider
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(executor, analyzer)
                    }
                val selector = if (isFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, imageAnalysis)
            } catch (e: Exception) {
                Log.e("GestureParticleStudio", "CameraX gesture binding failed", e)
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            try {
                boundProvider?.unbindAll()
            } catch (_: Exception) {
            }
            analyzer.reset()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            analyzer.release()
            executor.shutdownNow()
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier.testTag("gesture_camerax_preview")
    )
}

@Composable
private fun CameraPermissionCard(
    deniedGuidance: String?,
    onGrantClick: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onSwitchToTestMode: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(Color(0xFF081014))
            .padding(24.dp)
            .testTag("gesture_camera_permission_card"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = NeonLimeGreen.copy(alpha = 0.14f),
            border = BorderStroke(1.5.dp, NeonLimeGreen),
            modifier = Modifier.size(68.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.PanTool,
                    contentDescription = "Camera Gesture Tracking",
                    tint = NeonLimeGreen,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Camera Access for Automatic Hand Tracking",
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = deniedGuidance
                ?: "Camera activates only during Gesture Control and releases automatically when you say 'Aarti, Gesture Control Off Karo' or leave this screen.",
            color = Color.White.copy(alpha = 0.80f),
            fontSize = 12.5.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "If DG AI closes or Android stops camera/mic access, reopen DG AI and reactivate Gesture Control.",
            color = NeonSolarYellow.copy(alpha = 0.85f),
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(18.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onGrantClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonLimeGreen,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("gesture_grant_camera_btn")
            ) {
                Text("Allow Camera", fontWeight = FontWeight.ExtraBold)
            }
            if (deniedGuidance != null) {
                Button(
                    onClick = onOpenAppSettings,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1F2D35),
                        contentColor = NeonSolarYellow
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("gesture_open_settings_camera_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Open App Settings",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Settings", fontWeight = FontWeight.Bold)
                }
            }
            Button(
                onClick = onSwitchToTestMode,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF18262E),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("gesture_switch_to_test_btn")
            ) {
                Text("Test Mode", fontWeight = FontWeight.Bold)
            }
        }
    }
}
