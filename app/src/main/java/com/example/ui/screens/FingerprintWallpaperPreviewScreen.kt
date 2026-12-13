package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.AnimatedFingerprintCanvas
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.wallpaper.DgAiWallpaperCatalog
import com.example.wallpaper.FingerprintPatternCatalog
import com.example.wallpaper.FingerprintWallpaperConfig
import kotlinx.coroutines.delay

/**
 * Full-screen live preview of DG AI's futuristic animated wallpaper + separate fingerprint overlay.
 */
@Composable
fun FingerprintWallpaperPreviewScreen(
    config: FingerprintWallpaperConfig,
    statusBanner: String?,
    onChangeWallpaperNow: () -> Unit,
    onApplyLiveWallpaper: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val wallpaper = DgAiWallpaperCatalog.getWallpaper(config.currentWallpaperId)
    val pattern = FingerprintPatternCatalog.getPattern(config.currentPatternId)

    // Continuous auto wallpaper rotation inside live preview every 1-2 minutes while enabled
    LaunchedEffect(config.autoWallpaperChangeEnabled, config.wallpaperIntervalSeconds, config.wallpaperEpoch) {
        if (config.autoWallpaperChangeEnabled) {
            delay(config.wallpaperIntervalSeconds.coerceIn(60, 120) * 1000L)
            onChangeWallpaperNow()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpace)
            .testTag("wallpaper_preview_screen")
    ) {
        // Real-time animated DG AI wallpaper + separate floating fingerprint layer
        AnimatedFingerprintCanvas(
            config = config,
            modifier = Modifier
                .fillMaxSize()
                .testTag("wallpaper_preview_canvas")
        )

        // Minimal top overlay bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
                    .testTag("wallpaper_preview_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = Color.White
                )
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.56f),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = wallpaper.name,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    val fpStatus = if (config.showFingerprintOverlay) {
                        "FP ${pattern.id + 1}/120"
                    } else {
                        "Fingerprint Off"
                    }
                    val ecoTag = if (config.batteryOptimizationEnabled) " • Eco" else ""
                    Text(
                        text = "Wallpaper ${wallpaper.id + 1}/120 • $fpStatus$ecoTag",
                        color = NeonCyan,
                        fontSize = 10.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(48.dp))
        }

        // Bottom controls pinned away from fingerprint center
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!statusBanner.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = statusBanner,
                        color = Color.White,
                        fontSize = 11.5.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onChangeWallpaperNow,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, NeonCyan),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("preview_change_wallpaper_now_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Change Now", color = NeonCyan, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onApplyLiveWallpaper,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("preview_apply_live_wallpaper_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wallpaper,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Apply Wallpaper", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
