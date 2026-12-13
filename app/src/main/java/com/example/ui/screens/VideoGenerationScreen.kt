package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SubscriptionCatalog
import com.example.data.UserAccountDoc
import com.example.data.VideoGenerationDoc
import com.example.data.VideoGenerationResult
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StatusError
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextSecondary
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun VideoGenerationScreen(
    account: UserAccountDoc?,
    prompt: String,
    selectedStyle: String,
    selectedRatio: String,
    durationSeconds: Int,
    isGenerating: Boolean,
    generationProgress: Float,
    generationStageText: String?,
    error: String?,
    generatedVideo: VideoGenerationResult?,
    isPlaying: Boolean,
    videoProgress: Float,
    history: List<VideoGenerationDoc>,
    onPromptChange: (String) -> Unit,
    onSelectStyle: (String) -> Unit,
    onSelectRatio: (String) -> Unit,
    onSelectDuration: (Int) -> Unit,
    onGenerateVideo: () -> Unit,
    onTogglePlayback: () -> Unit,
    onSeek: (Float) -> Unit,
    onNarrateScene: (String) -> Unit,
    onDownloadVideo: () -> Unit,
    onUpgradeClick: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val plan = SubscriptionCatalog.findPlan(account?.planId)
    val credits = account?.creditsRemaining ?: plan.monthlyCredits.toLong()
    val videoUsed = account?.videoUsedThisMonth ?: 0L

    val styles = listOf("Cinematic 8K", "Anime Fantasy", "Cyberpunk Neon", "Documentary", "Product Promo")
    val ratios = listOf("16:9 Landscape", "9:16 Reels/Shorts", "1:1 Square")
    val durations = listOf(10, 15, 20, 30, 45, 60)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpace),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("video_gen_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "AI Video Generator",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Storyboard, Camera Motion & Narration • Max ${plan.maxVideoDurationSec}s",
                            color = NeonCyan,
                            fontSize = 11.sp
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NeonCyan.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, NeonCyan)
                ) {
                    Text(
                        text = "${SubscriptionCatalog.COST_AI_VIDEO} cr / vid",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Plan & Credit Quota Banner
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceCard,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("${plan.name} • $credits credits left", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Monthly Video Quota: $videoUsed / ${plan.videoLimitPerMonth}", color = TextSecondary, fontSize = 11.5.sp)
                    }
                    OutlinedButton(onClick = onUpgradeClick, shape = RoundedCornerShape(10.dp)) {
                        Text("Upgrade", color = NeonCyan, fontSize = 12.sp)
                    }
                }
            }

            OutlinedTextField(
                value = prompt,
                onValueChange = onPromptChange,
                label = { Text("Describe the video scene, story, and mood") },
                minLines = 3,
                maxLines = 5,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = CardBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = NeonCyan,
                    unfocusedLabelColor = TextSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("video_prompt_input")
            )

            Text("Visual Style", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                styles.forEach { style ->
                    val active = selectedStyle == style
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) NeonPurple.copy(alpha = 0.28f) else SurfaceCard,
                        border = BorderStroke(1.dp, if (active) NeonCyan else CardBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectStyle(style) }
                    ) {
                        Text(style, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp))
                    }
                }
            }

            Text("Aspect Ratio & Duration (Plan Limit: ${plan.maxVideoDurationSec}s)", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ratios.forEach { ratio ->
                    val active = selectedRatio == ratio
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) NeonBlue.copy(alpha = 0.28f) else SurfaceCard,
                        border = BorderStroke(1.dp, if (active) NeonCyan else CardBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectRatio(ratio) }
                    ) {
                        Text(ratio, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp))
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                durations.forEach { sec ->
                    val allowed = sec <= plan.maxVideoDurationSec
                    val active = durationSeconds == sec
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            active -> NeonCyan.copy(alpha = 0.25f)
                            allowed -> SurfaceCard
                            else -> Color(0xFF121224)
                        },
                        border = BorderStroke(1.dp, if (active) NeonCyan else CardBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                if (allowed) onSelectDuration(sec) else onUpgradeClick()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (!allowed) {
                                Icon(Icons.Rounded.Lock, contentDescription = "Upgrade for longer duration", tint = TextSecondary, modifier = Modifier.width(14.dp))
                            }
                            Text(
                                text = "${sec}s",
                                color = if (allowed) Color.White else TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }

            if (!error.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusError.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, StatusError),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(error, color = Color(0xFFFFB4AB), fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                }
            }

            Button(
                onClick = onGenerateVideo,
                enabled = !isGenerating,
                colors = ButtonDefaults.buttonColors(containerColor = NeonBlue),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("btn_generate_video")
            ) {
                Icon(Icons.Rounded.VideoLibrary, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isGenerating) "Synthesizing Video (${(generationProgress * 100).toInt()}%)..." else "Generate AI Video (${SubscriptionCatalog.COST_AI_VIDEO} Credits)",
                    fontWeight = FontWeight.Bold
                )
            }

            if (isGenerating) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceCard,
                    border = BorderStroke(1.dp, NeonCyan),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_progress_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(generationStageText ?: "Generating scenes...", color = Color.White, fontSize = 12.5.sp)
                            Text("${(generationProgress * 100).toInt()}%", color = NeonCyan, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(
                            progress = { generationProgress.coerceIn(0.05f, 1f) },
                            color = NeonCyan,
                            trackColor = Color.White.copy(alpha = 0.1f),
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                        )
                    }
                }
            }

            if (generatedVideo != null) {
                val sceneCount = generatedVideo.scenes.size.coerceAtLeast(1)
                val currentSceneIdx = ((videoProgress * sceneCount).toInt()).coerceIn(0, sceneCount - 1)
                val currentScene = generatedVideo.scenes[currentSceneIdx]

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceCard,
                    border = BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(NeonCyan, NeonPink))),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("video_generated_result_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(generatedVideo.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(generatedVideo.summary, color = TextSecondary, fontSize = 12.sp)

                        // Interactive Animated Video Preview Stage
                        VideoPreviewCanvas(
                            progress = videoProgress,
                            sceneIndex = currentSceneIdx,
                            isPlaying = isPlaying,
                            styleLabel = generatedVideo.style,
                            aspectLabel = generatedVideo.aspectRatio
                        )

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF101833),
                            border = BorderStroke(1.dp, CardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Scene ${currentSceneIdx + 1}/$sceneCount • ${currentScene.timecode}", color = NeonCyan, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                Text(currentScene.visual, color = Color.White, fontSize = 12.5.sp)
                                Text("Audio: ${currentScene.audioCue}", color = Color(0xFFE0AAFF), fontSize = 11.sp)
                            }
                        }

                        Slider(
                            value = videoProgress,
                            onValueChange = onSeek,
                            colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonPink)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onTogglePlayback,
                                colors = ButtonDefaults.buttonColors(containerColor = if (isPlaying) NeonPink else NeonBlue),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isPlaying) "Pause" else "Play")
                            }
                            OutlinedButton(
                                onClick = { onNarrateScene("${currentScene.visual}. ${currentScene.audioCue}") },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = NeonCyan)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Narrate", color = NeonCyan, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onDownloadVideo,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, tint = Color(0xFF00E676))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Export", color = Color(0xFF00E676), maxLines = 1)
                            }
                        }
                    }
                }
            }

            if (history.isNotEmpty()) {
                Text("Recent AI Video Creations", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                history.take(6).forEach { vid ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceCard,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("${vid.title} • ${vid.durationSeconds}s (${vid.style})", color = NeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(vid.summary, color = Color.White, fontSize = 12.sp, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoPreviewCanvas(
    progress: Float,
    sceneIndex: Int,
    isPlaying: Boolean,
    styleLabel: String,
    aspectLabel: String
) {
    val infinite = rememberInfiniteTransition(label = "vid_preview")
    val shimmer by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmer"
    )
    val phase = if (isPlaying) progress * 6.283f + shimmer else progress * 6.283f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(175.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF080818))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val topColor = when (sceneIndex % 3) {
                0 -> Color(0xFF1A0840)
                1 -> Color(0xFF08244A)
                else -> Color(0xFF2B0938)
            }
            val bottomColor = Color(0xFF050610)
            drawRect(brush = Brush.verticalGradient(listOf(topColor, bottomColor)))

            val orbX = size.width * (0.5f + 0.25f * cos(phase))
            val orbY = size.height * (0.45f + 0.12f * sin(phase * 1.4f))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(NeonPink.copy(alpha = 0.6f), NeonCyan.copy(alpha = 0.15f), Color.Transparent),
                    center = Offset(orbX, orbY),
                    radius = size.minDimension * 0.55f
                ),
                radius = size.minDimension * 0.55f,
                center = Offset(orbX, orbY)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(shape = RoundedCornerShape(8.dp), color = Color.Black.copy(alpha = 0.55f)) {
                Text(styleLabel, color = NeonCyan, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            }
            Surface(shape = RoundedCornerShape(8.dp), color = Color.Black.copy(alpha = 0.55f)) {
                Text(aspectLabel, color = Color.White, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            }
        }
    }
}
