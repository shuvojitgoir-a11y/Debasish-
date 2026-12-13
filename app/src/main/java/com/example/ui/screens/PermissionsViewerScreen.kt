package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import com.example.lockscreen.LockScreenCapabilityDetector
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.SurfaceDark

data class AppPermissionItem(
    val id: String,
    val permission: String,
    val displayName: String,
    val description: String,
    val isRuntime: Boolean,
    val icon: ImageVector
)

@Composable
fun PermissionsViewerScreen(
    onBack: () -> Unit,
    onPermissionStatusChanged: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current

    // Permission tracking trigger to refresh state on grant
    var refreshKey by remember { mutableStateOf(0) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshKey++
        onPermissionStatusChanged()
    }

    val permissionsList = remember {
        buildList {
            add(
                AppPermissionItem(
                    id = "AUDIO",
                    permission = Manifest.permission.RECORD_AUDIO,
                    displayName = "Microphone (Voice Input)",
                    description = "Required to capture spoken voice commands in Hindi and English. Audio is never stored or recorded in background.",
                    isRuntime = true,
                    icon = Icons.Rounded.Mic
                )
            )
            add(
                AppPermissionItem(
                    id = "CAMERA",
                    permission = Manifest.permission.CAMERA,
                    displayName = "Camera Access",
                    description = "Required when commanding the assistant to take photos or open the hardware camera viewfinder.",
                    isRuntime = true,
                    icon = Icons.Rounded.CameraAlt
                )
            )
            add(
                AppPermissionItem(
                    id = "CALL",
                    permission = Manifest.permission.CALL_PHONE,
                    displayName = "Phone Calling (Direct Call)",
                    description = "Used only after explicit user confirmation dialog before placing direct phone calls.",
                    isRuntime = true,
                    icon = Icons.Rounded.Call
                )
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                add(
                    AppPermissionItem(
                        id = "ANSWER_CALLS",
                        permission = Manifest.permission.ANSWER_PHONE_CALLS,
                        displayName = "Answer & Reject Calls",
                        description = "Enables hands-free voice commands like 'call uthao' (receive) and 'call kato' (reject).",
                        isRuntime = true,
                        icon = Icons.Rounded.Call
                    )
                )
            }
            add(
                AppPermissionItem(
                    id = "PHONE_STATE",
                    permission = Manifest.permission.READ_PHONE_STATE,
                    displayName = "Phone Call State Monitor",
                    description = "Detects ringing incoming calls so DG Assistant can announce callers and execute auto-replies.",
                    isRuntime = true,
                    icon = Icons.Rounded.Shield
                )
            )
            add(
                AppPermissionItem(
                    id = "SMS",
                    permission = Manifest.permission.SEND_SMS,
                    displayName = "Send Auto-Reply SMS",
                    description = "Used in Driving, Eating, or Work modes to automatically send Roman Hindi SMS replies to incoming callers.",
                    isRuntime = true,
                    icon = Icons.Rounded.Notifications
                )
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(
                    AppPermissionItem(
                        id = "NOTIFICATIONS",
                        permission = Manifest.permission.POST_NOTIFICATIONS,
                        displayName = "System Notifications",
                        description = "Permits Phone Guard threat alerts and Proactive Mode background health notifications.",
                        isRuntime = true,
                        icon = Icons.Rounded.Notifications
                    )
                )
            }
            add(
                AppPermissionItem(
                    id = "INTERNET",
                    permission = Manifest.permission.INTERNET,
                    displayName = "Internet & Network State",
                    description = "Connects to Gemini AI neural models and checks live connectivity.",
                    isRuntime = false,
                    icon = Icons.Rounded.Public
                )
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpace)
            .padding(16.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("permissions_back_button")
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
                    text = "Permissions Viewer",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Android Least-Privilege Security Posture",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 12.sp
                )
            }
            IconButton(
                onClick = {
                    openAppSettings(context)
                },
                modifier = Modifier.testTag("open_system_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "App Settings",
                    tint = NeonCyan
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Security Principle Card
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
                        .clip(CircleShape)
                        .background(NeonCyan.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Android Sandbox & Privacy Compliant",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "DG operates strictly inside Android's process sandbox. No permissions are queried or used without verified user intent.",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Permissions List
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(permissionsList, key = { it.id }) { item ->
                val isGranted = if (item.isRuntime) {
                    ContextCompat.checkSelfPermission(context, item.permission) == PackageManager.PERMISSION_GRANTED
                } else {
                    true
                }

                PermissionRowCard(
                    item = item,
                    isGranted = isGranted,
                    onRequest = {
                        if (item.isRuntime) {
                            permissionLauncher.launch(arrayOf(item.permission))
                        }
                    }
                )
            }

            item(key = "SPECIAL_OVERLAY") {
                val overlayOk = LockScreenCapabilityDetector.canDrawOverlays(context)
                PermissionRowCard(
                    item = AppPermissionItem(
                        id = "SPECIAL_OVERLAY",
                        permission = Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        displayName = "Display Over Other Apps (Floating Aarti)",
                        description = "Allows 'Hey Aarti' responses and launching requested apps while you are on the Home Screen, WhatsApp, YouTube, or Chrome.",
                        isRuntime = true,
                        icon = Icons.Rounded.Public
                    ),
                    isGranted = overlayOk,
                    onRequest = {
                        try {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        } catch (_: Exception) {
                            openAppSettings(context)
                        }
                    },
                    actionTestTag = "grant_overlay_permission_button"
                )
            }

            item(key = "SPECIAL_BATTERY") {
                val batteryOk = LockScreenCapabilityDetector.isIgnoringBatteryOptimizations(context)
                PermissionRowCard(
                    item = AppPermissionItem(
                        id = "SPECIAL_BATTERY",
                        permission = Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
                        displayName = "Unrestricted Background Battery",
                        description = "Prevents Android from putting the Always-Listening wake service to sleep when other apps run.",
                        isRuntime = true,
                        icon = Icons.Rounded.Shield
                    ),
                    isGranted = batteryOk,
                    onRequest = {
                        try {
                            context.startActivity(
                                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        } catch (_: Exception) {
                            openAppSettings(context)
                        }
                    },
                    actionTestTag = "open_battery_optimization_button"
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Grant All Button
        Button(
            onClick = {
                val required = buildList {
                    add(Manifest.permission.RECORD_AUDIO)
                    add(Manifest.permission.CAMERA)
                    add(Manifest.permission.CALL_PHONE)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }.toTypedArray()
                permissionLauncher.launch(required)
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("request_all_permissions_button"),
            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Rounded.Policy, contentDescription = null, tint = DeepSpace, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Request Required Permissions", color = DeepSpace, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PermissionRowCard(
    item: AppPermissionItem,
    isGranted: Boolean,
    onRequest: () -> Unit,
    actionTestTag: String? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = SurfaceDark,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isGranted) Color(0xFF00E676).copy(alpha = 0.4f) else Color(0xFFFF9100).copy(alpha = 0.4f)
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.06f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = item.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(
                            text = item.displayName,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (item.isRuntime) "Runtime / Special Permission" else "Install-time Permission",
                            color = Color.White.copy(alpha = 0.5f),
                            fontSize = 10.sp
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isGranted) Color(0xFF00E676).copy(alpha = 0.15f) else Color(0xFFFF9100).copy(alpha = 0.15f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isGranted) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                            contentDescription = null,
                            tint = if (isGranted) Color(0xFF00E676) else Color(0xFFFF9100),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isGranted) "GRANTED" else "DENIED",
                            color = if (isGranted) Color(0xFF00E676) else Color(0xFFFF9100),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text(
                text = item.description,
                color = Color.White.copy(alpha = 0.7f),
                fontSize = 12.sp,
                lineHeight = 16.sp
            )

            if (!isGranted && item.isRuntime) {
                OutlinedButton(
                    onClick = onRequest,
                    modifier = if (actionTestTag != null) Modifier.align(Alignment.End).testTag(actionTestTag) else Modifier.align(Alignment.End),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f))
                ) {
                    Text("Grant Permission", fontSize = 11.sp)
                }
            }
        }
    }
}

private fun openAppSettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {}
}
