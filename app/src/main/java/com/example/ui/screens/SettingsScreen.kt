package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.controller.AartiVoiceManager
import com.example.controller.GuardSensitivity
import com.example.controller.VoiceEmotion
import com.example.lockscreen.AartiWakeState
import com.example.lockscreen.AartiWakeStatusInfo
import com.example.lockscreen.DeviceLockCapabilityReport
import com.example.lockscreen.LockScreenCapabilityDetector
import com.example.lockscreen.WakeWordPreset
import com.example.ui.components.SmartLockWallpaperSettingsSection
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.SurfaceDark
import com.example.util.SpeechLanguageMode
import com.example.wallpaper.FingerprintWallpaperConfig
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    isAssistantEnabled: Boolean,
    isProactiveEnabled: Boolean,
    isLockScreenEnabled: Boolean,
    isGuardEnabled: Boolean,
    guardSensitivity: GuardSensitivity,
    isApiKeyConfigured: Boolean,
    voicePitch: Float,
    voiceSpeed: Float,
    onToggleAssistant: (Boolean) -> Unit,
    onToggleProactive: (Boolean) -> Unit,
    onToggleLockScreen: (Boolean) -> Unit,
    onToggleGuard: (Boolean) -> Unit,
    onSensitivityChange: (GuardSensitivity) -> Unit,
    onPitchChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onOpenKeyConfig: () -> Unit,
    onClearLogs: () -> Unit,
    wallpaperConfig: FingerprintWallpaperConfig = FingerprintWallpaperConfig(),
    lockCapabilityReport: DeviceLockCapabilityReport? = null,
    voiceLockStatusMessage: String? = null,
    onUpdateWallpaperConfig: (FingerprintWallpaperConfig) -> Unit = {},
    onRefreshLockCapabilities: () -> Unit = {},
    onOpenAccessibilitySettings: () -> Unit = {},
    onTestWakeUnlockFlow: () -> Unit = {},
    onOpenSystemBiometricPrompt: () -> Unit = {},
    onPreviewWallpaper: () -> Unit = {},
    onChangeWallpaperNow: () -> Unit = {},
    onApplyLiveWallpaper: () -> Unit = {},
    isAlwaysListeningEnabled: Boolean = false,
    onToggleAlwaysListening: (Boolean) -> Unit = {},
    wakeStatusInfo: AartiWakeStatusInfo = AartiWakeStatusInfo(),
    selectedWakeWordId: String = WakeWordPreset.HEY_AARTI.id,
    onSelectWakeWord: (String) -> Unit = {},
    pauseOnBatterySaver: Boolean = true,
    onTogglePauseOnBatterySaver: (Boolean) -> Unit = {},
    onRetryAlwaysListening: () -> Unit = {},
    onOpenOverlaySettings: () -> Unit = {},
    onOpenBatteryOptimizationSettings: () -> Unit = {},
    voiceVolume: Float = 1.0f,
    onVolumeChange: (Float) -> Unit = {},
    currentVoiceId: String = "aarti_ortika",
    onSelectVoice: (String) -> Unit = {},
    onPreviewVoice: () -> Unit = {},
    voiceLanguageMode: SpeechLanguageMode = SpeechLanguageMode.HINDI,
    onVoiceLanguageModeChange: (SpeechLanguageMode) -> Unit = {},
    onAuditionVoice: (String, SpeechLanguageMode) -> Unit = { _, _ -> },
    onTestCustomVoice: (String, SpeechLanguageMode) -> Unit = { _, _ -> },
    onStopVoicePreview: () -> Unit = {},
    selectedEmotion: VoiceEmotion = VoiceEmotion.CARING,
    useOnlineNeuralVoice: Boolean = true,
    onSelectEmotion: (VoiceEmotion) -> Unit = {},
    onToggleOnlineNeuralVoice: (Boolean) -> Unit = {},
    isLabModeEnabled: Boolean = false,
    onToggleLabMode: (Boolean) -> Unit = {},
    onSwitchTwoVoices: () -> Unit = {},
    onOpenVoiceTester: () -> Unit = {},
    isAppLockEnabled: Boolean = false,
    hasAppPin: Boolean = false,
    onToggleAppLock: (Boolean) -> Unit = {},
    onSetAppPin: (String) -> Boolean = { false },
    onClearAppPin: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var pinDialogError by remember { mutableStateOf<String?>(null) }
    var customVoiceTestText by remember {
        mutableStateOf("नमस्ते! मैं आरती हूँ — आज आप कैसे हैं? बताइए मैं आपकी क्या मदद करूँ?")
    }

    val alwaysListenPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micOk = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (micOk) {
            onToggleAlwaysListening(true)
        } else {
            Toast.makeText(context, "Always-Listening के लिए माइक्रोफ़ोन परमिशन ज़रूरी है।", Toast.LENGTH_LONG).show()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpace)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("settings_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Settings",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Assistant, Phone Guard & Voice Controls",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 12.sp
                )
            }
        }

        // Section 1: Master Controls
        Text(
            text = "Assistant Engine Controls",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )

        SettingToggleCard(
            title = "DG Assistant Master Switch",
            subtitle = "Enable or disable voice recognition, speech synthesis, and universal app triggers.",
            icon = Icons.Rounded.PowerSettingsNew,
            checked = isAssistantEnabled,
            onCheckedChange = onToggleAssistant,
            testTag = "settings_assistant_toggle"
        )

        SettingToggleCard(
            title = "Always-Listening (\"Hey Aarti\")",
            subtitle = "One-tap wake-word activation with ongoing microphone privacy notification & battery optimization.",
            icon = Icons.Rounded.Mic,
            checked = isAlwaysListeningEnabled,
            onCheckedChange = { enable ->
                if (!enable) {
                    onToggleAlwaysListening(false)
                } else {
                    val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    val hasNotif = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                    if (hasMic && hasNotif) {
                        onToggleAlwaysListening(true)
                    } else {
                        val reqs = buildList {
                            if (!hasMic) add(Manifest.permission.RECORD_AUDIO)
                            if (!hasNotif && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
                        }.toTypedArray()
                        alwaysListenPermLauncher.launch(reqs)
                    }
                }
            },
            testTag = "settings_always_listening_toggle"
        )

        // Wake Word Selection, Live Status, Battery & Overlay Readiness Card
        val isErrorOrPaused = wakeStatusInfo.state == AartiWakeState.ERROR_MIC_PERMISSION ||
            wakeStatusInfo.state == AartiWakeState.ERROR_AUDIO_HARDWARE ||
            wakeStatusInfo.state == AartiWakeState.ERROR_SPEECH_UNAVAILABLE ||
            wakeStatusInfo.state == AartiWakeState.ERROR_SERVICE_START_BLOCKED ||
            wakeStatusInfo.state == AartiWakeState.PAUSED_MIC_IN_USE ||
            wakeStatusInfo.state == AartiWakeState.PAUSED_BATTERY_SAVER
        val overlayGranted = lockCapabilityReport?.isOverlayPermissionGranted
            ?: LockScreenCapabilityDetector.canDrawOverlays(context)
        val batteryUnrestricted = lockCapabilityReport?.isIgnoringBatteryOptimizations
            ?: LockScreenCapabilityDetector.isIgnoringBatteryOptimizations(context)

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_wake_status_banner"),
            shape = RoundedCornerShape(14.dp),
            color = SurfaceDark,
            border = BorderStroke(
                1.dp,
                when {
                    !isAlwaysListeningEnabled -> CardBorder
                    isErrorOrPaused -> Color(0xFFFF9100).copy(alpha = 0.7f)
                    else -> Color(0xFF00E676).copy(alpha = 0.55f)
                }
            )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Always-Listening Wake & Background Status",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isAlwaysListeningEnabled) "हिंदी ON" else "OFF",
                        color = if (isAlwaysListeningEnabled) Color(0xFF00E676) else Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = if (isAlwaysListeningEnabled) wakeStatusInfo.hindiMessage else "बाहर की ऐप्स (Home Screen, WhatsApp, YouTube, Chrome) से \"Hey Aarti\" बोलने के लिए ऊपर स्विच चालू करें।",
                    color = if (isErrorOrPaused && isAlwaysListeningEnabled) Color(0xFFFFB74D) else Color.White.copy(alpha = 0.8f),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )

                Text(
                    text = "Select Wake Word (जगाने का शब्द चुनें)",
                    color = NeonCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WakeWordPreset.entries.forEach { preset ->
                        val active = preset.id == selectedWakeWordId
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) NeonCyan.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (active) NeonCyan else Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectWakeWord(preset.id) }
                                .testTag("settings_wake_word_chip_${preset.id}")
                        ) {
                            Text(
                                text = preset.displayLabel,
                                color = if (active) NeonCyan else Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pause on Battery Saver / Low Battery",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "बैटरी सेवर या बहुत कम बैटरी होने पर बैकग्राउंड सुनना स्वतः रोके",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 10.5.sp
                        )
                    }
                    Switch(
                        checked = pauseOnBatterySaver,
                        onCheckedChange = onTogglePauseOnBatterySaver,
                        modifier = Modifier.testTag("settings_battery_saver_pause_toggle"),
                        colors = SwitchDefaults.colors(checkedThumbColor = NeonCyan, checkedTrackColor = NeonBlue)
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenOverlaySettings,
                        border = BorderStroke(
                            1.dp,
                            if (overlayGranted) Color(0xFF00E676).copy(alpha = 0.6f) else NeonCyan.copy(alpha = 0.7f)
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_overlay_permission_button")
                    ) {
                        Text(
                            text = if (overlayGranted) "Overlay Allowed ✓" else "Allow Overlay (Other Apps)",
                            color = if (overlayGranted) Color(0xFF00E676) else NeonCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenBatteryOptimizationSettings,
                        border = BorderStroke(
                            1.dp,
                            if (batteryUnrestricted) Color(0xFF00E676).copy(alpha = 0.6f) else Color(0xFFFFB74D)
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_battery_optimization_button")
                    ) {
                        Text(
                            text = if (batteryUnrestricted) "Battery Unrestricted ✓" else "Unrestricted Battery",
                            color = if (batteryUnrestricted) Color(0xFF00E676) else Color(0xFFFFB74D),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = onRetryAlwaysListening,
                        border = BorderStroke(1.dp, NeonPink.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_retry_wake_service_button")
                    ) {
                        Text("Retry Listener", color = NeonPink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Text(
                    text = "Privacy: केवल चयनित वेक वर्ड सुनता है; कोई बातचीत गुप्त रूप से रिकॉर्ड या अपलोड नहीं होती। बाहर की ऐप्स से उत्तर कोमल हिंदी महिला आवाज़ में मिलते हैं।",
                    color = Color.White.copy(alpha = 0.58f),
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp
                )
            }
        }

        SettingToggleCard(
            title = "Proactive Mode",
            subtitle = "Periodic background evaluation of battery, security shields, and contextual guidance.",
            icon = Icons.Rounded.Shield,
            checked = isProactiveEnabled,
            onCheckedChange = onToggleProactive,
            testTag = "settings_proactive_toggle"
        )

        SettingToggleCard(
            title = "Show Over Lock Screen",
            subtitle = "Allows assistant interface and security alerts to display when device is locked.",
            icon = Icons.Rounded.Lock,
            checked = isLockScreenEnabled,
            onCheckedChange = onToggleLockScreen,
            testTag = "settings_lockscreen_toggle"
        )

        if (lockCapabilityReport != null) {
            SmartLockWallpaperSettingsSection(
                config = wallpaperConfig,
                capabilityReport = lockCapabilityReport,
                statusMessage = voiceLockStatusMessage,
                onUpdateConfig = onUpdateWallpaperConfig,
                onRefreshCapabilities = onRefreshLockCapabilities,
                onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                onTestWakeUnlockFlow = onTestWakeUnlockFlow,
                onOpenSystemBiometricPrompt = onOpenSystemBiometricPrompt,
                onPreviewWallpaper = onPreviewWallpaper,
                onChangeWallpaperNow = onChangeWallpaperNow,
                onApplyLiveWallpaper = onApplyLiveWallpaper
            )
        }

        // Section 2: Phone Guard & Security
        Text(
            text = "Phone Guard & Privacy",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )

        SettingToggleCard(
            title = "Phone Guard Shield",
            subtitle = "Malicious intent interception, suspicious activity blocker, and sandbox integrity.",
            icon = Icons.Rounded.Security,
            checked = isGuardEnabled,
            onCheckedChange = onToggleGuard,
            testTag = "settings_guard_toggle"
        )

        SettingToggleCard(
            title = "DG AI App Lock (Fingerprint, Face & PIN)",
            subtitle = "Protect DG AI on launch using Android BiometricPrompt with salted PIN fallback.",
            icon = Icons.Rounded.Fingerprint,
            checked = isAppLockEnabled,
            onCheckedChange = onToggleAppLock,
            testTag = "settings_app_lock_toggle"
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = SurfaceDark,
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.Pin, contentDescription = null, tint = NeonCyan)
                    Column {
                        Text("Security Fallback PIN", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (hasAppPin) "PIN Configured (SHA-256 Protected)" else "Not set yet — set a 4–6 digit PIN",
                            color = if (hasAppPin) Color(0xFF00E676) else Color.White.copy(alpha = 0.6f),
                            fontSize = 11.sp
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (hasAppPin) {
                        OutlinedButton(
                            onClick = onClearAppPin,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("settings_clear_pin_button"),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF7597)),
                            border = BorderStroke(1.dp, Color(0xFFFF7597).copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Clear", fontSize = 11.sp)
                        }
                    }
                    Button(
                        onClick = {
                            pinInput = ""
                            confirmPinInput = ""
                            pinDialogError = null
                            showPinSetupDialog = true
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_set_pin_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonBlue),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(if (hasAppPin) "Change PIN" else "Set PIN", fontSize = 11.sp)
                    }
                }
            }
        }

        // Sensitivity Selector
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = SurfaceDark,
            border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Guard Sensitivity Level",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GuardSensitivity.entries.forEach { sens ->
                        val isSelected = guardSensitivity == sens
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSensitivityChange(sens) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) NeonCyan.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelected) NeonCyan else Color.White.copy(alpha = 0.1f)
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = sens.name,
                                    color = if (isSelected) NeonCyan else Color.White.copy(alpha = 0.7f),
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 3: Ultra Natural Human-Like Voice Tuning (2 Voices Only)
        Text(
            text = "Ultra Natural AI Voice (Hindi Default)",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = SurfaceDark,
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onOpenVoiceTester,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonBlue),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_open_voice_tester_button")
                ) {
                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open Voice Testing Lab (Female / Male & Hindi Test)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                        Column {
                            Text(
                                text = "Online Neural Voice (Gemini 3.1)",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Uses realistic neural speech online, natural Hindi fallback offline",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 10.5.sp
                            )
                        }
                    }
                    Switch(
                        checked = useOnlineNeuralVoice,
                        onCheckedChange = onToggleOnlineNeuralVoice,
                        modifier = Modifier.testTag("settings_neural_voice_toggle"),
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = NeonCyan)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = NeonPink, modifier = Modifier.size(18.dp))
                        Column {
                            Text(
                                text = "Lab Mode: Strict Natural Voice Lock",
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Never silently switch to robotic Android TTS when Gemini voice fails",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 10.5.sp
                            )
                        }
                    }
                    Switch(
                        checked = isLabModeEnabled,
                        onCheckedChange = onToggleLabMode,
                        modifier = Modifier.testTag("settings_lab_mode_switch"),
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = NeonPink)
                    )
                }

                Text(
                    text = "Voice Language & Accent Mode (Default: Hindi)",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SpeechLanguageMode.entries.forEach { mode ->
                        val active = voiceLanguageMode == mode
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) NeonCyan.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (active) NeonCyan else Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onVoiceLanguageModeChange(mode) }
                                .testTag("settings_lang_mode_${mode.name}")
                        ) {
                            Text(
                                text = mode.label,
                                color = if (active) NeonCyan else Color.White.copy(alpha = 0.85f),
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Two Natural Voices (Tap ▶ Sample)",
                        color = NeonPink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedButton(
                        onClick = onSwitchTwoVoices,
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_switch_two_voices_button")
                    ) {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = "Switch voice", tint = NeonCyan, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Switch", color = NeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                val normalizedVoiceId = AartiVoiceManager.normalizeVoiceId(currentVoiceId)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AartiVoiceManager.ALL_VOICES.forEach { persona ->
                        val selected = persona.id == normalizedVoiceId
                        val accent = if (persona.gender == "Female") NeonPink else NeonBlue
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) accent.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.04f),
                            border = BorderStroke(1.dp, if (selected) accent else Color.White.copy(alpha = 0.12f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectVoice(persona.id) }
                                .testTag("settings_voice_chip_${persona.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.GraphicEq,
                                        contentDescription = null,
                                        tint = if (selected) NeonCyan else accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "${persona.name} • ${persona.characterTitle}",
                                            color = if (selected) NeonCyan else Color.White,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                                        )
                                        Text(
                                            text = persona.description,
                                            color = Color.White.copy(alpha = 0.65f),
                                            fontSize = 10.5.sp
                                        )
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onAuditionVoice(persona.id, voiceLanguageMode) },
                                    border = BorderStroke(1.dp, accent.copy(alpha = 0.7f)),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("settings_audition_voice_${persona.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Listen sample for ${persona.name}",
                                        tint = accent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("Sample", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "Voice Emotion (5 Natural Expressions)",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VoiceEmotion.entries.forEach { emotion ->
                        val active = emotion == selectedEmotion
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) NeonCyan.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (active) NeonCyan else Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectEmotion(emotion) }
                                .testTag("settings_emotion_${emotion.id}")
                        ) {
                            Text(
                                text = "${emotion.label} (${emotion.hindiLabel})",
                                color = if (active) NeonCyan else Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Voice Pitch", color = Color.White, fontSize = 13.sp)
                        Text(String.format(Locale.US, "%.2fx", voicePitch), color = NeonCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = voicePitch,
                        onValueChange = onPitchChange,
                        valueRange = 0.85f..1.20f,
                        modifier = Modifier.testTag("settings_voice_pitch_slider"),
                        colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonBlue)
                    )
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Speech Rate (Speed)", color = Color.White, fontSize = 13.sp)
                        Text(String.format(Locale.US, "%.2fx", voiceSpeed), color = NeonCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = voiceSpeed,
                        onValueChange = onSpeedChange,
                        valueRange = 0.78f..1.25f,
                        modifier = Modifier.testTag("settings_voice_speed_slider"),
                        colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonBlue)
                    )
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Voice Volume", color = Color.White, fontSize = 13.sp)
                        Text("${(voiceVolume * 100).toInt()}%", color = NeonCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = voiceVolume,
                        onValueChange = onVolumeChange,
                        valueRange = 0.2f..1.0f,
                        modifier = Modifier.testTag("settings_voice_volume_slider"),
                        colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonBlue)
                    )
                }

                // Voice Preview & Multi-Language Tester
                OutlinedTextField(
                    value = customVoiceTestText,
                    onValueChange = { customVoiceTestText = it },
                    label = { Text("Voice Test Line (Hindi / English / Hinglish)") },
                    maxLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = CardBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = NeonCyan,
                        unfocusedLabelColor = Color.White.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_voice_test_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val activePersona = AartiVoiceManager.ALL_VOICES.firstOrNull { it.id == currentVoiceId }
                        ?: AartiVoiceManager.ALL_VOICES.first()
                    OutlinedButton(
                        onClick = { onTestCustomVoice(activePersona.sampleGreeting, SpeechLanguageMode.HINDI) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("settings_test_hindi_button")
                    ) {
                        Text("Hindi", fontSize = 11.sp, color = NeonCyan)
                    }
                    OutlinedButton(
                        onClick = { onTestCustomVoice(activePersona.sampleEnglish, SpeechLanguageMode.ENGLISH) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("settings_test_english_button")
                    ) {
                        Text("English", fontSize = 11.sp, color = NeonCyan)
                    }
                    OutlinedButton(
                        onClick = { onTestCustomVoice(activePersona.sampleHinglish, SpeechLanguageMode.HINGLISH) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("settings_test_hinglish_button")
                    ) {
                        Text("Hinglish", fontSize = 11.sp, color = NeonCyan)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPreviewVoice,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("settings_preview_voice_button"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Preview Voice", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = { onTestCustomVoice(customVoiceTestText, voiceLanguageMode) },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("settings_speak_custom_voice_button"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonPink),
                        border = BorderStroke(1.dp, NeonPink.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Test Custom", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = onStopVoicePreview,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_stop_voice_button"),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF7597)),
                        border = BorderStroke(1.dp, Color(0xFFFF7597).copy(alpha = 0.5f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = "Stop voice preview", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // Section 4: AI & Backend Configuration
        Text(
            text = "AI Neural Engine",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = SurfaceDark,
            border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(imageVector = Icons.Rounded.Key, contentDescription = null, tint = NeonCyan)
                    Column {
                        Text("Gemini API Key", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (isApiKeyConfigured) "Custom key configured" else "Default build key active",
                            color = if (isApiKeyConfigured) Color(0xFF00E676) else Color.White.copy(alpha = 0.5f),
                            fontSize = 11.sp
                        )
                    }
                }
                Button(
                    onClick = onOpenKeyConfig,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonBlue),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Configure", fontSize = 12.sp)
                }
            }
        }

        // Clear Audit Logs Action
        OutlinedButton(
            onClick = onClearLogs,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_clear_logs_button"),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFF5252)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF5252).copy(alpha = 0.5f)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Clear Security & Action Audit Logs", fontSize = 13.sp)
        }

        Spacer(modifier = Modifier.height(16.dp))
    }

    if (showPinSetupDialog) {
        AlertDialog(
            onDismissRequest = { showPinSetupDialog = false },
            containerColor = SurfaceDark,
            title = {
                Text(
                    text = if (hasAppPin) "Change Security PIN" else "Set Security PIN",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter a 4 to 6 digit numeric PIN for biometric fallback unlock.",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { if (it.length <= 6 && it.all { ch -> ch.isDigit() }) pinInput = it },
                        label = { Text("Enter PIN (4–6 digits)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pin_setup_input")
                    )
                    OutlinedTextField(
                        value = confirmPinInput,
                        onValueChange = { if (it.length <= 6 && it.all { ch -> ch.isDigit() }) confirmPinInput = it },
                        label = { Text("Confirm PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pin_setup_confirm_input")
                    )
                    if (!pinDialogError.isNullOrBlank()) {
                        Text(text = pinDialogError!!, color = Color(0xFFFF5252), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            pinInput.length < 4 -> pinDialogError = "PIN कम से कम 4 अंकों का होना चाहिए।"
                            pinInput != confirmPinInput -> pinDialogError = "दोनों PIN मेल नहीं खा रहे हैं।"
                            onSetAppPin(pinInput) -> showPinSetupDialog = false
                            else -> pinDialogError = "अमान्य PIN।"
                        }
                    },
                    modifier = Modifier.testTag("pin_setup_save_button")
                ) {
                    Text("Save PIN")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinSetupDialog = false }) {
                    Text("Cancel", color = Color.White.copy(alpha = 0.7f))
                }
            }
        )
    }
}

@Composable
private fun SettingToggleCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = SurfaceDark,
        border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (checked) NeonCyan.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.05f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (checked) NeonCyan else Color.White.copy(alpha = 0.4f),
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Color(0xFF00E676),
                    uncheckedThumbColor = Color.White.copy(alpha = 0.6f),
                    uncheckedTrackColor = Color.White.copy(alpha = 0.1f)
                )
            )
        }
    }
}
