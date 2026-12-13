package com.example.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeviceUnknown
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.controller.AssistantMode
import com.example.data.DeviceDetailEntity
import com.example.data.UserProfileEntity
import com.example.ui.Screen
import com.example.ui.components.PhoneControlsGrid
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.GlowBlueLight
import com.example.ui.theme.GlowPurpleLight
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileScreen(
    userProfile: UserProfileEntity?,
    deviceDetail: DeviceDetailEntity?,
    cloudAccount: com.example.data.UserAccountDoc? = null,
    googleDisplayName: String = "",
    googleEmail: String = "",
    isOwnerDirectMode: Boolean = false,
    voiceConsentAccepted: Boolean = false,
    onToggleVoiceConsent: (Boolean) -> Unit = {},
    onLogout: () -> Unit,
    activeMode: AssistantMode,
    isFlashlightOn: Boolean,
    isSilentModeOn: Boolean,
    onToggleFlashlight: () -> Unit,
    onToggleSilentMode: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenHotspot: () -> Unit,
    onOpenAirplane: () -> Unit,
    onOpenData: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onShareLocation: () -> Unit,
    onGoogleSearch: (String) -> Unit,
    onSaveContact: (String, String) -> Unit,
    onDialNumber: (String) -> Unit,
    onYouTubeSongSearch: () -> Unit,
    onInstagramReels: () -> Unit,
    onFacebookReels: () -> Unit,
    onWhatsAppMessage: () -> Unit,
    currentVoice: com.example.controller.AartiVoicePersona? = null,
    onSelectVoice: (String) -> Unit = {},
    onPreviewVoice: () -> Unit = {},
    onNavigate: (Screen) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val plan = com.example.data.SubscriptionCatalog.findPlan(cloudAccount?.planId)
    val effectiveEmail = cloudAccount?.email?.ifBlank { googleEmail } ?: googleEmail
    val effectiveName = cloudAccount?.displayName?.ifBlank { googleDisplayName }
        ?: googleDisplayName.ifBlank { userProfile?.displayName ?: "DG AI Creator" }
    val isGoogleAuthenticated = effectiveEmail.isNotBlank() || cloudAccount != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpace)
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("profile_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Account & Settings",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Google Account, Voice Consent & Telemetry",
                        color = Color.White.copy(alpha = 0.6f),
                        fontSize = 11.sp
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isGoogleAuthenticated) StatusSuccess.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.08f),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (isGoogleAuthenticated) StatusSuccess.copy(alpha = 0.5f) else CardBorder
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isGoogleAuthenticated) Icons.Rounded.VerifiedUser else Icons.Rounded.Person,
                        contentDescription = null,
                        tint = if (isGoogleAuthenticated) StatusSuccess else TextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = when {
                            isOwnerDirectMode -> "Owner Direct"
                            isGoogleAuthenticated -> "Google Auth"
                            else -> "Guest"
                        },
                        color = if (isGoogleAuthenticated) StatusSuccess else TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 1. GOOGLE ACCOUNT CARD (Mobile Number Auth Disabled)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("user_profile_card"),
            shape = RoundedCornerShape(18.dp),
            color = SurfaceCard,
            border = androidx.compose.foundation.BorderStroke(1.dp, Brush.horizontalGradient(listOf(StatusSuccess, NeonCyan)))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(StatusSuccess.copy(alpha = 0.2f))
                                .border(1.5.dp, StatusSuccess, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = "Google Account Verified",
                                tint = StatusSuccess,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = effectiveName,
                                color = TextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = effectiveEmail.ifBlank { "Google Sign-In Active" },
                                color = NeonCyan,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onLogout,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("btn_logout")
                    ) {
                        Text(
                            text = if (isOwnerDirectMode) "Exit Owner" else "Sign Out",
                            color = Color(0xFFFF5252),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Authentication:", color = TextSecondary, fontSize = 11.5.sp)
                    Text(
                        text = if (isOwnerDirectMode) "Owner Direct Access (No Sign-In)" else "Google Sign-In Only (OTP Disabled)",
                        color = StatusSuccess,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Active Plan & Credits:", color = TextSecondary, fontSize = 11.5.sp)
                    Text(
                        text = "${plan.name} • ${cloudAccount?.creditsRemaining ?: plan.monthlyCredits} cr",
                        color = NeonCyan,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Voice Generation Consent", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(text = "Private per-user storage only", color = TextSecondary, fontSize = 11.sp)
                    }
                    androidx.compose.material3.Switch(
                        checked = voiceConsentAccepted,
                        onCheckedChange = onToggleVoiceConsent,
                        modifier = Modifier.testTag("profile_voice_consent_switch")
                    )
                }
            }
        }

        // 1B. 10 HUMAN-LIKE VOICES & CARING SYSTEM (5 Female, 5 Male - Voice & Button Switch)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("voices_personality_card"),
            shape = RoundedCornerShape(18.dp),
            color = SurfaceCard,
            border = androidx.compose.foundation.BorderStroke(1.dp, Brush.horizontalGradient(listOf(NeonCyan, NeonPurple)))
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_aarti_avatar),
                            contentDescription = "Aarti 3D Anime AI Assistant",
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black)
                                .border(1.2.dp, NeonCyan, RoundedCornerShape(12.dp)),
                            alignment = Alignment.TopCenter,
                            contentScale = ContentScale.Crop
                        )
                        Column {
                            Text(
                                text = "Aarti Ultra Natural Voices",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "2 Human-Like Voices (Cute Female & Natural Male)",
                                color = GlowBlueLight,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NeonCyan.copy(alpha = 0.15f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Active: ${currentVoice?.name ?: "Cute Female Voice (Aarti)"}",
                            color = NeonCyan,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = "Tip: आप 'Male voice lagao', 'Aarti voice lagao' या 'Voice change karo' भी बोल सकते हैं।",
                    color = TextSecondary,
                    fontSize = 11.sp
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPreviewVoice,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_preview_voice_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.55f))
                    ) {
                        Text("हिंदी टेस्ट (Preview)", color = NeonCyan, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = { onNavigate(Screen.VoiceTester) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_open_voice_tester_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NeonPurple.copy(alpha = 0.7f))
                    ) {
                        Text("Voice Testing Lab", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Voice Cards
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.example.controller.AartiVoiceManager.ALL_VOICES.forEach { voice ->
                        val isSelected = voice.id == (currentVoice?.id ?: "aarti_ortika")
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) NeonBlue.copy(alpha = 0.2f) else SurfaceDark,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelected) NeonCyan else CardBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectVoice(voice.id) }
                                .testTag("voice_item_${voice.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (voice.gender == "Female") NeonPurple.copy(alpha = 0.25f)
                                                else NeonBlue.copy(alpha = 0.25f)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (voice.gender == "Female") "👩" else "👨",
                                            fontSize = 16.sp
                                        )
                                    }
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = voice.name,
                                                color = Color.White,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "(${voice.gender})",
                                                color = if (voice.gender == "Female") NeonPurple else NeonBlue,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Text(
                                            text = voice.characterTitle,
                                            color = TextSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }

                                if (isSelected) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = StatusSuccess.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = "Selected",
                                            color = StatusSuccess,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. DEVICE DETAILS SECTION (Live Telemetry from Android OS)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("device_details_card"),
            shape = RoundedCornerShape(18.dp),
            color = SurfaceCard,
            border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(NeonPurple.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                tint = GlowPurpleLight,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Device Details",
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Real-time Android OS & Hardware Telemetry",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .background(NeonCyan.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(text = "LIVE", color = NeonCyan, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }

                val devModel = deviceDetail?.model ?: "${Build.MANUFACTURER} ${Build.MODEL}"
                val devOs = deviceDetail?.androidVersion ?: Build.VERSION.RELEASE
                val devApi = deviceDetail?.apiLevel ?: Build.VERSION.SDK_INT
                val devPatch = deviceDetail?.securityPatch ?: if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Build.VERSION.SECURITY_PATCH else "Recent"
                val devHardware = deviceDetail?.hardware ?: Build.HARDWARE

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DeviceDetailRow(title = "Device Model", value = devModel)
                    DeviceDetailRow(title = "Manufacturer", value = Build.MANUFACTURER.replaceFirstChar { it.uppercase() })
                    DeviceDetailRow(title = "Android Version", value = "Android $devOs (API $devApi)")
                    DeviceDetailRow(title = "Security Patch", value = devPatch)
                    DeviceDetailRow(title = "Hardware / Chipset", value = devHardware)
                    DeviceDetailRow(title = "Database Storage", value = "Automatic Room DB (Offline & Encrypted)")
                    DeviceDetailRow(title = "Security Engine", value = "Phone Guard Sandbox Shield (Automatic)")
                }
            }
        }

        // 3. PHONE CONTROLS (VOICE + BUTTONS)
        PhoneControlsGrid(
            isFlashlightOn = isFlashlightOn,
            isSilentModeOn = isSilentModeOn,
            onToggleFlashlight = onToggleFlashlight,
            onToggleSilentMode = onToggleSilentMode,
            onOpenWifi = onOpenWifi,
            onOpenHotspot = onOpenHotspot,
            onOpenAirplane = onOpenAirplane,
            onOpenData = onOpenData,
            onOpenBluetooth = onOpenBluetooth,
            onOpenScreenshotGuide = { onGoogleSearch("Screenshot shortcuts") },
            onShareLocation = onShareLocation,
            onGoogleSearch = { onGoogleSearch("Google AI") },
            onDialNumber = { onDialNumber("100") },
            onSaveContact = { onSaveContact("New Contact", "") },
            onYouTubeSongSearch = onYouTubeSongSearch,
            onInstagramReels = onInstagramReels,
            onFacebookReels = onFacebookReels,
            onWhatsAppMessage = onWhatsAppMessage
        )

        // 4. NAVIGATION SHORTCUTS (Phone Guard, Security Logs, Permissions)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { onNavigate(Screen.PhoneGuard) },
                colors = ButtonDefaults.buttonColors(containerColor = SurfaceDark),
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                    .testTag("btn_goto_phone_guard"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Security, contentDescription = null, tint = Color(0xFF00E676), modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Phone Guard", fontSize = 11.5.sp, color = Color.White)
            }

            Button(
                onClick = { onNavigate(Screen.SecurityLogs) },
                colors = ButtonDefaults.buttonColors(containerColor = SurfaceDark),
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                    .testTag("btn_goto_logs"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Storage, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Security Logs", fontSize = 11.5.sp, color = Color.White)
            }

            Button(
                onClick = { onNavigate(Screen.Settings) },
                colors = ButtonDefaults.buttonColors(containerColor = SurfaceDark),
                modifier = Modifier
                    .weight(1f)
                    .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                    .testTag("btn_goto_settings"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, tint = GlowPurpleLight, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Settings", fontSize = 11.5.sp, color = Color.White)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun DeviceDetailRow(title: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, color = TextMuted, fontSize = 12.sp)
        Text(
            text = value,
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
