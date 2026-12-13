package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CardBorder
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextMuted

data class ControlItem(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val tintColor: Color,
    val badge: String? = null,
    val onClick: () -> Unit
)

@Composable
fun PhoneControlsGrid(
    isFlashlightOn: Boolean,
    isSilentModeOn: Boolean,
    onToggleFlashlight: () -> Unit,
    onToggleSilentMode: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenHotspot: () -> Unit,
    onOpenAirplane: () -> Unit,
    onOpenData: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenScreenshotGuide: () -> Unit,
    onShareLocation: () -> Unit,
    onGoogleSearch: () -> Unit,
    onDialNumber: () -> Unit,
    onSaveContact: () -> Unit,
    onYouTubeSongSearch: () -> Unit,
    onInstagramReels: () -> Unit,
    onFacebookReels: () -> Unit,
    onWhatsAppMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val controls = listOf(
        ControlItem(
            id = "ctrl_flashlight",
            title = "Flashlight",
            icon = Icons.Rounded.FlashlightOn,
            tintColor = if (isFlashlightOn) Color(0xFFFFD600) else Color(0xFFB0BEC5),
            badge = if (isFlashlightOn) "ON" else "OFF",
            onClick = onToggleFlashlight
        ),
        ControlItem(
            id = "ctrl_wifi",
            title = "Wi-Fi",
            icon = Icons.Rounded.Wifi,
            tintColor = NeonCyan,
            onClick = onOpenWifi
        ),
        ControlItem(
            id = "ctrl_hotspot",
            title = "Hotspot",
            icon = Icons.Rounded.WifiTethering,
            tintColor = Color(0xFFFF9100),
            onClick = onOpenHotspot
        ),
        ControlItem(
            id = "ctrl_silent",
            title = "Silent / Sound",
            icon = if (isSilentModeOn) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
            tintColor = if (isSilentModeOn) Color(0xFFFF5252) else StatusSuccess,
            badge = if (isSilentModeOn) "MUTE" else "NORMAL",
            onClick = onToggleSilentMode
        ),
        ControlItem(
            id = "ctrl_airplane",
            title = "Airplane",
            icon = Icons.Rounded.AirplanemodeActive,
            tintColor = Color(0xFF81D4FA),
            onClick = onOpenAirplane
        ),
        ControlItem(
            id = "ctrl_data",
            title = "Mobile Data",
            icon = Icons.Rounded.SignalCellularAlt,
            tintColor = Color(0xFF69F0AE),
            onClick = onOpenData
        ),
        ControlItem(
            id = "ctrl_bluetooth",
            title = "Bluetooth",
            icon = Icons.Rounded.Bluetooth,
            tintColor = NeonBlue,
            onClick = onOpenBluetooth
        ),
        ControlItem(
            id = "ctrl_screenshot",
            title = "Screenshot",
            icon = Icons.Rounded.Crop,
            tintColor = Color(0xFFCE93D8),
            onClick = onOpenScreenshotGuide
        ),
        ControlItem(
            id = "ctrl_location",
            title = "Location",
            icon = Icons.Rounded.LocationOn,
            tintColor = Color(0xFFFF5252),
            onClick = onShareLocation
        ),
        ControlItem(
            id = "ctrl_google",
            title = "Google Search",
            icon = Icons.Rounded.Search,
            tintColor = Color(0xFF4285F4),
            onClick = onGoogleSearch
        ),
        ControlItem(
            id = "ctrl_dial",
            title = "Dial Number",
            icon = Icons.Rounded.Call,
            tintColor = StatusSuccess,
            onClick = onDialNumber
        ),
        ControlItem(
            id = "ctrl_contact",
            title = "Save Contact",
            icon = Icons.Rounded.PersonAdd,
            tintColor = Color(0xFFBA68C8),
            onClick = onSaveContact
        ),
        ControlItem(
            id = "ctrl_youtube",
            title = "YouTube Play",
            icon = Icons.Rounded.PlayCircle,
            tintColor = Color(0xFFFF0000),
            onClick = onYouTubeSongSearch
        ),
        ControlItem(
            id = "ctrl_instagram",
            title = "Instagram",
            icon = Icons.Rounded.PhotoCamera,
            tintColor = Color(0xFFE1306C),
            onClick = onInstagramReels
        ),
        ControlItem(
            id = "ctrl_facebook",
            title = "Facebook Reels",
            icon = Icons.Rounded.VideoLibrary,
            tintColor = Color(0xFF1877F2),
            onClick = onFacebookReels
        ),
        ControlItem(
            id = "ctrl_whatsapp",
            title = "WhatsApp",
            icon = Icons.AutoMirrored.Rounded.Chat,
            tintColor = Color(0xFF25D366),
            badge = "Confirm",
            onClick = onWhatsAppMessage
        )
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("phone_controls_card"),
        shape = RoundedCornerShape(16.dp),
        color = SurfaceCard,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "PHONE CONTROLS (VOICE + BUTTONS)",
                    color = TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "16 Quick Actions",
                    color = NeonCyan,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 4 Items per row
            val rows = controls.chunked(4)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (row in rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (item in row) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SurfaceDark)
                                    .clickable { item.onClick() }
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                                    .testTag(item.id),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.title,
                                        tint = item.tintColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = item.title,
                                        color = Color.White.copy(alpha = 0.9f),
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1
                                    )
                                    if (item.badge != null) {
                                        Text(
                                            text = item.badge,
                                            color = item.tintColor,
                                            fontSize = 7.5.sp,
                                            fontWeight = FontWeight.Bold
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
}
