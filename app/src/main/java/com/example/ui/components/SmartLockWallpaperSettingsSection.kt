package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SwipeUp
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.lockscreen.DeviceLockCapabilityReport
import com.example.ui.theme.CardBorder
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.SurfaceDark
import com.example.wallpaper.BackgroundLightingTheme
import com.example.wallpaper.ColorEffectMode
import com.example.wallpaper.DgAiWallpaperCatalog
import com.example.wallpaper.FingerprintPatternCatalog
import com.example.wallpaper.FingerprintWallpaperConfig

@Composable
fun SmartLockWallpaperSettingsSection(
    config: FingerprintWallpaperConfig,
    capabilityReport: DeviceLockCapabilityReport,
    statusMessage: String?,
    onUpdateConfig: (FingerprintWallpaperConfig) -> Unit,
    onRefreshCapabilities: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onTestWakeUnlockFlow: () -> Unit,
    onOpenSystemBiometricPrompt: () -> Unit,
    onPreviewWallpaper: () -> Unit,
    onChangeWallpaperNow: () -> Unit,
    onApplyLiveWallpaper: () -> Unit
) {
    val context = LocalContext.current
    var micGranted by remember(capabilityReport.isMicPermissionGranted) {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        micGranted = granted
        onRefreshCapabilities()
    }

    val currentPattern = FingerprintPatternCatalog.getPattern(config.currentPatternId)
    val currentWallpaper = DgAiWallpaperCatalog.getWallpaper(config.currentWallpaperId)
    val intervalLabel = when (config.wallpaperIntervalSeconds) {
        60 -> "1 min"
        90 -> "1.5 min"
        120 -> "2 min"
        else -> "${config.wallpaperIntervalSeconds}s"
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // ============================================================
        // SECTION A: VOICE COMMAND LOCK SCREEN AUTOMATION
        // ============================================================
        Text(
            text = "Voice Command Lock Screen Automation",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )

        LockFeatureToggleCard(
            title = "Voice Lock Automation",
            subtitle = "Master switch for voice wake, swipe automation, and post-unlock DG AI launch.",
            icon = Icons.Rounded.LockOpen,
            checked = config.voiceLockAutomationEnabled,
            onCheckedChange = {
                onUpdateConfig(config.copy(voiceLockAutomationEnabled = it))
            },
            testTag = "settings_voice_lock_auto_toggle"
        )

        LockFeatureToggleCard(
            title = "Wake Screen by Voice",
            subtitle = "Listen for 'Aarti, mobile ON karo.' when powered on and screen is asleep.",
            icon = Icons.Rounded.Mic,
            checked = config.wakeScreenByVoiceEnabled,
            onCheckedChange = { enabled ->
                if (enabled && !micGranted) {
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
                onUpdateConfig(config.copy(wakeScreenByVoiceEnabled = enabled))
            },
            testTag = "settings_wake_screen_toggle"
        )

        LockFeatureToggleCard(
            title = "Swipe Automation",
            subtitle = "Uses optional Android Accessibility gesture to swipe up lock screen if supported.",
            icon = Icons.Rounded.SwipeUp,
            checked = config.swipeAutomationEnabled,
            onCheckedChange = {
                onUpdateConfig(config.copy(swipeAutomationEnabled = it))
            },
            testTag = "settings_swipe_auto_toggle"
        )

        LockFeatureToggleCard(
            title = "Open DG AI After Unlock",
            subtitle = "Automatically opens DG AI once you finish PIN, pattern, or fingerprint unlock.",
            icon = Icons.Rounded.TouchApp,
            checked = config.openDgAiAfterUnlockEnabled,
            onCheckedChange = {
                onUpdateConfig(config.copy(openDgAiAfterUnlockEnabled = it))
            },
            testTag = "settings_open_after_unlock_toggle"
        )

        // Device Compatibility, Fallback & Security Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_device_capability_card"),
            shape = RoundedCornerShape(14.dp),
            color = SurfaceDark,
            border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Device Capabilities & Android Security",
                    color = NeonCyan,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${capabilityReport.manufacturerLabel} • ${capabilityReport.androidVersionLabel}",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "• Biometric/Lock: ${capabilityReport.biometricStatusLabel}\n" +
                        "• Accessibility Swipe: ${if (capabilityReport.isAccessibilitySwipeEnabled) "Enabled" else "Off (Fallback to Keyguard)"}\n" +
                        "• Wake Service: ${if (capabilityReport.isWakeServiceActive) "Listening (Foreground)" else "Idle"}",
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
                Text(
                    text = capabilityReport.compatibilitySummary,
                    color = Color(0xFFE0AAFF),
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
                Text(
                    text = capabilityReport.fallbackGuidance,
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )

                if (!statusMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = NeonPurple.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = statusMessage,
                            color = Color.White,
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!micGranted) {
                        OutlinedButton(
                            onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Grant Mic", fontSize = 11.5.sp)
                        }
                    }
                    if (!capabilityReport.isAccessibilitySwipeEnabled) {
                        OutlinedButton(
                            onClick = onOpenAccessibilitySettings,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_enable_accessibility_button")
                        ) {
                            Text("Enable Swipe", fontSize = 11.5.sp)
                        }
                    }
                    Button(
                        onClick = onTestWakeUnlockFlow,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonBlue),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_test_wake_unlock_button")
                    ) {
                        Text("Run Unlock Flow", fontSize = 11.5.sp)
                    }
                }

                OutlinedButton(
                    onClick = onOpenSystemBiometricPrompt,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_system_biometric_prompt_button")
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Verify with System PIN / Pattern / Fingerprint", fontSize = 12.sp)
                }
            }
        }

        // ============================================================
        // SECTION B: DYNAMIC FINGERPRINT & LIVE WALLPAPER STUDIO
        // ============================================================
        Text(
            text = "Dynamic Fingerprint & Live Wallpaper",
            color = Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )

        // Clean Live Visual Preview Card (Visual art only — no arrows/buttons over fingerprint)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_fingerprint_live_preview"),
            shape = RoundedCornerShape(16.dp),
            color = Color.Black,
            border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.6f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                ) {
                    AnimatedFingerprintCanvas(
                        config = config.copy(fingerprintVerticalPosition = 0.52f),
                        modifier = Modifier.matchParentSize()
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceDark)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${currentWallpaper.name} (${currentWallpaper.id + 1}/120)",
                            color = Color.White,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (config.showFingerprintOverlay) {
                                "Separate FP: ${currentPattern.name} (${currentPattern.id + 1}/120)"
                            } else {
                                "Pure DG AI animated wallpaper • Fingerprint overlay off"
                            },
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 10.5.sp
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = StatusSuccess.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = "120 WALLPAPERS",
                            color = StatusSuccess,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        LockFeatureToggleCard(
            title = "3D Bedroom Scene Backdrop",
            subtitle = "Preserves the cozy neon bedroom girl with real 3D camera parallax & clutter removed.",
            icon = Icons.Rounded.Wallpaper,
            checked = config.wallpaper3DSceneEnabled,
            onCheckedChange = {
                onUpdateConfig(config.copy(wallpaper3DSceneEnabled = it))
            },
            testTag = "settings_3d_scene_toggle"
        )

        LockFeatureToggleCard(
            title = "360° Orbital Depth Rotation",
            subtitle = "Smooth continuous 360-degree 3D orbital halo motion & depth-sorted particles.",
            icon = Icons.Rounded.AutoAwesome,
            checked = config.wallpaper3DRotationEnabled,
            onCheckedChange = {
                onUpdateConfig(config.copy(wallpaper3DRotationEnabled = it))
            },
            testTag = "settings_3d_rotation_toggle"
        )

        LockFeatureToggleCard(
            title = "Show Separate Fingerprint",
            subtitle = "Floating animated fingerprint layer kept strictly separate from wallpaper art & system biometrics.",
            icon = Icons.Rounded.Fingerprint,
            checked = config.showFingerprintOverlay,
            onCheckedChange = {
                onUpdateConfig(config.copy(showFingerprintOverlay = it))
            },
            testTag = "settings_show_fp_overlay_toggle"
        )

        LockFeatureToggleCard(
            title = "Fingerprint Animation",
            subtitle = "Continuous real-time particle assembly, glowing ridges, and holographic breath.",
            icon = Icons.Rounded.Fingerprint,
            checked = config.fingerprintAnimationEnabled,
            onCheckedChange = {
                onUpdateConfig(config.copy(fingerprintAnimationEnabled = it))
            },
            testTag = "settings_fp_animation_toggle"
        )

        LockFeatureToggleCard(
            title = "Fingerprint Design Change",
            subtitle = "Smoothly morphs fingerprint pattern & color variation every ${config.patternVariationSeconds}s.",
            icon = Icons.Rounded.AutoAwesome,
            checked = config.fingerprintDesignChangeEnabled,
            onCheckedChange = {
                onUpdateConfig(config.copy(fingerprintDesignChangeEnabled = it))
            },
            testTag = "settings_fp_design_change_toggle"
        )

        LockFeatureToggleCard(
            title = "Random Design Mode",
            subtitle = "Randomly picks from 120 futuristic wallpapers & patterns without frequent repeats.",
            icon = Icons.Rounded.Palette,
            checked = config.randomDesignMode,
            onCheckedChange = {
                onUpdateConfig(config.copy(randomDesignMode = it))
            },
            testTag = "settings_random_design_toggle"
        )

        LockFeatureToggleCard(
            title = "Auto Wallpaper Change",
            subtitle = "Automatically rotates animated DG AI wallpapers every $intervalLabel continuously.",
            icon = Icons.Rounded.Wallpaper,
            checked = config.autoWallpaperChangeEnabled,
            onCheckedChange = {
                onUpdateConfig(config.copy(autoWallpaperChangeEnabled = it))
            },
            testTag = "settings_auto_wallpaper_toggle"
        )

        LockFeatureToggleCard(
            title = "DG AI Logo & Branding",
            subtitle = "Displays the animated futuristic DG AI crest and wordmark on each wallpaper.",
            icon = Icons.Rounded.Verified,
            checked = config.showDgAiBranding,
            onCheckedChange = {
                onUpdateConfig(config.copy(showDgAiBranding = it))
            },
            testTag = "settings_dg_branding_toggle"
        )

        LockFeatureToggleCard(
            title = "Battery Saver Mode",
            subtitle = "Lightweight ~24fps frame pacing & fewer particles to reduce battery consumption.",
            icon = Icons.Rounded.BatterySaver,
            checked = config.batteryOptimizationEnabled,
            onCheckedChange = {
                onUpdateConfig(config.copy(batteryOptimizationEnabled = it))
            },
            testTag = "settings_battery_saver_toggle"
        )

        // Wallpaper Interval 1-2 min (60s, 90s, 120s) + Sliders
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
                Text(
                    text = "Wallpaper Auto-Change Interval (1–2 Min)",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val intervalOptions = listOf(
                        60 to "1m (60s)",
                        90 to "1.5m (90s)",
                        120 to "2m (120s)"
                    )
                    intervalOptions.forEach { (secs, label) ->
                        val selected = config.wallpaperIntervalSeconds == secs
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onUpdateConfig(config.copy(wallpaperIntervalSeconds = secs))
                                }
                                .testTag("settings_interval_chip_$secs"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) NeonCyan.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (selected) NeonCyan else Color.White.copy(alpha = 0.12f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    color = if (selected) NeonCyan else Color.White.copy(alpha = 0.75f),
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Animation Speed
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Animation Speed", color = Color.White, fontSize = 13.sp)
                        Text(java.lang.String.format(java.util.Locale.US, "%.2fx", config.animationSpeed), color = NeonCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = config.animationSpeed,
                        onValueChange = { onUpdateConfig(config.copy(animationSpeed = it)) },
                        valueRange = 0.4f..2.2f,
                        modifier = Modifier.testTag("settings_anim_speed_slider"),
                        colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonBlue)
                    )
                }

                // Fingerprint Size
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Fingerprint Size", color = Color.White, fontSize = 13.sp)
                        Text("${(config.fingerprintSizeScale * 100).toInt()}%", color = NeonCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = config.fingerprintSizeScale,
                        onValueChange = { onUpdateConfig(config.copy(fingerprintSizeScale = it)) },
                        valueRange = 0.6f..1.4f,
                        modifier = Modifier.testTag("settings_fp_size_slider"),
                        colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonBlue)
                    )
                }

                // Fingerprint Vertical Position
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Fingerprint Vertical Position", color = Color.White, fontSize = 13.sp)
                        Text("${(config.fingerprintVerticalPosition * 100).toInt()}%", color = NeonCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = config.fingerprintVerticalPosition,
                        onValueChange = { onUpdateConfig(config.copy(fingerprintVerticalPosition = it)) },
                        valueRange = 0.25f..0.85f,
                        modifier = Modifier.testTag("settings_fp_pos_slider"),
                        colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonBlue)
                    )
                }
            }
        }

        // Color Effects & Independent Lighting
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = SurfaceDark,
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Color Effects & Independent Lighting",
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ColorEffectMode.entries.forEach { mode ->
                        val selected = config.colorEffectMode == mode
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onUpdateConfig(config.copy(colorEffectMode = mode))
                                }
                                .testTag("settings_color_mode_${mode.name}"),
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) NeonPink.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (selected) NeonPink else Color.White.copy(alpha = 0.12f))
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    color = if (selected) NeonPink else Color.White.copy(alpha = 0.8f),
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // Fingerprint Primary & Secondary Hue (thousands of combinations)
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Fingerprint Primary Hue", color = Color.White, fontSize = 12.5.sp)
                        Text("${config.fingerprintHue.toInt()}°", color = NeonCyan, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = config.fingerprintHue,
                        onValueChange = { onUpdateConfig(config.copy(fingerprintHue = it)) },
                        valueRange = 0f..360f,
                        colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonBlue)
                    )
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Fingerprint Accent Hue", color = Color.White, fontSize = 12.5.sp)
                        Text("${config.fingerprintSecondaryHue.toInt()}°", color = NeonPink, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = config.fingerprintSecondaryHue,
                        onValueChange = { onUpdateConfig(config.copy(fingerprintSecondaryHue = it)) },
                        valueRange = 0f..360f,
                        colors = SliderDefaults.colors(thumbColor = NeonPink, activeTrackColor = NeonPurple)
                    )
                }

                // Independent Background Lighting Themes & Hue
                Text(
                    text = "Background Lighting",
                    color = Color.White,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BackgroundLightingTheme.entries.forEach { theme ->
                        val selected = config.backgroundLightingTheme == theme
                        Surface(
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onUpdateConfig(
                                        config.copy(
                                            backgroundLightingTheme = theme,
                                            backgroundHue = theme.baseHue
                                        )
                                    )
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) NeonPurple.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f),
                            border = BorderStroke(1.dp, if (selected) NeonPurple else Color.White.copy(alpha = 0.12f))
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = theme.label,
                                    color = if (selected) Color(0xFFE0AAFF) else Color.White.copy(alpha = 0.8f),
                                    fontSize = 11.5.sp
                                )
                            }
                        }
                    }
                }

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Background Lighting Hue", color = Color.White, fontSize = 12.5.sp)
                        Text("${config.backgroundHue.toInt()}°", color = Color(0xFFE0AAFF), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = config.backgroundHue,
                        onValueChange = {
                            onUpdateConfig(
                                config.copy(
                                    backgroundHue = it,
                                    backgroundLightingTheme = BackgroundLightingTheme.CUSTOM_HUE
                                )
                            )
                        },
                        valueRange = 0f..360f,
                        colors = SliderDefaults.colors(thumbColor = NeonPurple, activeTrackColor = NeonPurple)
                    )
                }
            }
        }

        // Wallpaper Action Buttons: Preview Wallpaper, Change Wallpaper Now, Apply Live Wallpaper
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onPreviewWallpaper,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, NeonCyan),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("settings_preview_wallpaper_button")
            ) {
                Icon(Icons.Rounded.Visibility, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Preview Wallpaper", color = NeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = onChangeWallpaperNow,
                colors = ButtonDefaults.buttonColors(containerColor = NeonBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("settings_change_wallpaper_now_button")
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Change Wallpaper Now", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        Button(
            onClick = onApplyLiveWallpaper,
            colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("settings_apply_live_wallpaper_button")
        ) {
            Icon(Icons.Rounded.Wallpaper, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Apply 3D Live Wallpaper (Home & Lock Screen)", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            text = "Tip: In Android Wallpaper preview, choose 'Home screen and lock screen' for full 3D motion on both.",
            color = Color.White.copy(alpha = 0.62f),
            fontSize = 11.sp
        )
    }
}

@Composable
private fun LockFeatureToggleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, CardBorder)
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
                    tint = if (checked) NeonCyan else Color.White.copy(alpha = 0.45f),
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
                    color = Color.White.copy(alpha = 0.65f),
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
