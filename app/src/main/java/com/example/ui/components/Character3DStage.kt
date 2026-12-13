package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.CardBorder
import com.example.ui.theme.GlowBlueLight
import com.example.ui.theme.GlowPurpleLight
import com.example.ui.theme.HologramPurple
import com.example.ui.theme.LavenderPurple
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SoftPinkPurple
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextSecondary

@Composable
fun Character3DStage(
    isListening: Boolean,
    isPlayingAudio: Boolean,
    rmsVolume: Float,
    onActivateVoice: () -> Unit,
    onOpenLiveCamera: () -> Unit,
    onOpenVoiceMenu: () -> Unit,
    onTriggerHoloScan: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "3d_anime_character_stage")

    // 1. Gentle breathing / floating posture animation (smooth vertical hover)
    val hoverOffset by infiniteTransition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hover_y"
    )

    // 2. Smooth hand-body weight shift and posture sway (natural human posture)
    val bodySway by infiniteTransition.animateFloat(
        initialValue = -1.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "body_sway"
    )

    // Subtle gentle breathing scale
    val breathingScale by infiniteTransition.animateFloat(
        initialValue = 0.992f,
        targetValue = 1.008f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathing_scale"
    )

    // Conversational hand and arm gesture sway while speaking
    val gestureSway by infiniteTransition.animateFloat(
        initialValue = -3.5f,
        targetValue = 3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gesture_sway"
    )

    // Natural expressive eye gaze micro-shifts
    val eyeGazeX by infiniteTransition.animateFloat(
        initialValue = -2.2f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "eye_gaze_x"
    )

    // 3. Gentle head movement / tilt animation (expressive head movement)
    val idleHeadTilt by infiniteTransition.animateFloat(
        initialValue = -1.8f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "head_tilt"
    )

    // Conversational head nod rhythm when speaking
    val speechNod by infiniteTransition.animateFloat(
        initialValue = -1.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "speech_nod"
    )

    // 4. Natural anime eye blink cycle (blinks for ~150ms every 3.8s)
    val eyeBlinkProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 3800
                0.0f at 0
                0.0f at 3400
                1.0f at 3520 // Eyelids smoothly close
                0.0f at 3640 // Eyelids smoothly reopen
                0.0f at 3800
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "eye_blink"
    )

    // 5. Natural mouth movement / lip-sync for speaking
    val mouthLipSyncScale by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "mouth_lip_sync"
    )

    // 6. Holographic cyberspace pedestal rotation (Clockwise & Counter-Clockwise dual rings)
    val discRotationCW by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "disc_cw"
    )

    val discRotationCCW by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "disc_ccw"
    )

    // 7. Aura pulse glow
    val auraGlow by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0.98f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_pulse"
    )

    var showMenuDropdown by remember { mutableStateOf(false) }
    var currentEmotion by remember { mutableStateOf("Friendly & Welcoming") }
    var isHoloScanActive by remember { mutableStateOf(false) }

    val combinedHeadTilt = when {
        isPlayingAudio -> idleHeadTilt + speechNod
        isListening -> 3.2f // Inquiring attentive tilt when listening to boss
        else -> idleHeadTilt
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("character_3d_stage_container"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // TOP 3D STAGE TELEMETRY & MENU BAR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Neural Sync / Character Identity Badge: "AARTI — Your AI Assistant"
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SurfaceDark,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    Brush.horizontalGradient(listOf(LavenderPurple, NeonCyan))
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    isPlayingAudio -> NeonCyan
                                    isListening -> Color(0xFF00E676)
                                    else -> LavenderPurple
                                }
                            )
                    )
                    Text(
                        text = "AARTI — Your AI Assistant",
                        color = Color.White,
                        fontSize = 10.8.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "• $currentEmotion",
                        color = LavenderPurple,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Stage Action Menu Anchor (3-Dots Futuristic Menu)
            Box {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SurfaceDark,
                    border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showMenuDropdown = true }
                        .testTag("character_menu_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Character Menu",
                            tint = GlowBlueLight,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Menu",
                            color = GlowBlueLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                DropdownMenu(
                    expanded = showMenuDropdown,
                    onDismissRequest = { showMenuDropdown = false },
                    modifier = Modifier
                        .background(SurfaceCard)
                        .border(1.dp, NeonCyan.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                ) {
                    DropdownMenuItem(
                        text = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                                Text("Live Camera Vision & Gesture", color = Color.White, fontSize = 12.5.sp)
                            }
                        },
                        onClick = {
                            showMenuDropdown = false
                            onOpenLiveCamera()
                        },
                        modifier = Modifier.testTag("menu_item_live_camera")
                    )

                    DropdownMenuItem(
                        text = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Waves, contentDescription = null, tint = GlowPurpleLight, modifier = Modifier.size(16.dp))
                                Text("Hologram Diagnostic Scan", color = Color.White, fontSize = 12.5.sp)
                            }
                        },
                        onClick = {
                            showMenuDropdown = false
                            isHoloScanActive = !isHoloScanActive
                            onTriggerHoloScan()
                        },
                        modifier = Modifier.testTag("menu_item_holo_scan")
                    )

                    DropdownMenuItem(
                        text = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.SentimentSatisfiedAlt, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                                Text("Mood: Friendly & Welcoming", color = Color.White, fontSize = 12.5.sp)
                            }
                        },
                        onClick = {
                            showMenuDropdown = false
                            currentEmotion = "Friendly & Welcoming"
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color(0xFFFF4081), modifier = Modifier.size(16.dp))
                                Text("Mood: Empathetic & Caring", color = Color.White, fontSize = 12.5.sp)
                            }
                        },
                        onClick = {
                            showMenuDropdown = false
                            currentEmotion = "Empathetic & Caring"
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Psychology, contentDescription = null, tint = Color(0xFFFFB300), modifier = Modifier.size(16.dp))
                                Text("Mood: Sharp Analytical AI", color = Color.White, fontSize = 12.5.sp)
                            }
                        },
                        onClick = {
                            showMenuDropdown = false
                            currentEmotion = "Sharp Analytical AI"
                        }
                    )

                    DropdownMenuItem(
                        text = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = NeonBlue, modifier = Modifier.size(16.dp))
                                Text("Switch Voice (Female / Male)", color = Color.White, fontSize = 12.5.sp)
                            }
                        },
                        onClick = {
                            showMenuDropdown = false
                            onOpenVoiceMenu()
                        },
                        modifier = Modifier.testTag("menu_item_voice_persona")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // CENTRAL FULL-BODY 3D ANIME CHARACTER VIEWPORT & CYBERSPACE PEDESTAL
        Box(
            modifier = Modifier
                .size(width = 285.dp, height = 380.dp)
                .offset(y = hoverOffset.dp)
                .rotate(bodySway)
                .scale(breathingScale)
                .clickable { onActivateVoice() }
                .testTag("character_3d_viewport"),
            contentAlignment = Alignment.Center
        ) {
            // 1. Holographic Atmospheric Halo / Soft Purple-Blue Ambient Backlight
            val dynamicScale = if (isListening) 1f + (rmsVolume * 0.3f) else 1f
            Box(
                modifier = Modifier
                    .size((295 * dynamicScale).dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                LavenderPurple.copy(alpha = 0.38f * auraGlow),
                                NeonBlue.copy(alpha = 0.24f * auraGlow),
                                NeonCyan.copy(alpha = 0.14f * auraGlow),
                                Color.Transparent
                            )
                        )
                    )
            )

            // 2. Holographic Cyberspace Pedestal Rings (Dual Rotating Rings at Feet)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
                    .size(width = 250.dp, height = 50.dp)
                    .rotate(discRotationCW)
                    .border(
                        1.5.dp,
                        Brush.sweepGradient(listOf(LavenderPurple, NeonCyan, NeonPurple, LavenderPurple)),
                        CircleShape
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
                    .size(width = 200.dp, height = 36.dp)
                    .rotate(discRotationCCW)
                    .border(
                        1.2.dp,
                        Brush.sweepGradient(listOf(NeonCyan, SoftPinkPurple, NeonBlue, NeonCyan)),
                        CircleShape
                    )
            )

            // 3. Full-Body 3D Anime Character Render (Aarti - Head to Feet, Open Eyes)
            Image(
                painter = painterResource(id = R.drawable.img_aarti_avatar),
                contentDescription = "Full-Body 3D Anime AI Assistant Character Aarti",
                modifier = Modifier
                    .size(width = 275.dp, height = 370.dp)
                    .rotate(combinedHeadTilt * 0.35f)
                    .offset(x = if (isPlayingAudio) (gestureSway * 0.3f).dp else 0.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(
                        1.2.dp,
                        Brush.verticalGradient(
                            listOf(
                                LavenderPurple.copy(alpha = 0.75f),
                                NeonCyan.copy(alpha = 0.45f),
                                Color.Transparent
                            )
                        ),
                        RoundedCornerShape(24.dp)
                    )
                    .shadow(
                        elevation = if (isListening || isPlayingAudio) 20.dp else 10.dp,
                        shape = RoundedCornerShape(24.dp),
                        spotColor = LavenderPurple
                    ),
                contentScale = ContentScale.Fit
            )

            // 3B. Subtle Elegant Futuristic AI Interface Overlays Around Aarti
            // Left Telemetry Tag
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 6.dp)
                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                    .border(0.8.dp, LavenderPurple.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "NEURAL LINK • 100%",
                    color = LavenderPurple,
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            // Right Telemetry Tag
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp)
                    .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                    .border(0.8.dp, NeonCyan.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "AI CORE • ONLINE",
                    color = NeonCyan,
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            // Futuristic Corner HUD Brackets
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .size(12.dp)
                    .border(
                        1.2.dp,
                        Brush.linearGradient(listOf(LavenderPurple, Color.Transparent)),
                        RoundedCornerShape(topStart = 4.dp)
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(12.dp)
                    .border(
                        1.2.dp,
                        Brush.linearGradient(listOf(NeonCyan, Color.Transparent)),
                        RoundedCornerShape(topEnd = 4.dp)
                    )
            )

            // 4. Delicate Pinpoint Eye Catchlight Aligned to Eyes (275x370 stage)
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 34.dp)
                    .width(24.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(2.5.dp)
                        .alpha((0.55f + (eyeGazeX * 0.06f)) * (1f - eyeBlinkProgress).coerceIn(0f, 1f))
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.80f))
                )
                Box(
                    modifier = Modifier
                        .size(2.5.dp)
                        .alpha((0.55f - (eyeGazeX * 0.06f)) * (1f - eyeBlinkProgress).coerceIn(0f, 1f))
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.80f))
                )
            }

            // 5. Compact Natural Mouth Lip-Sync Accent for Speaking
            if (isPlayingAudio) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 47.dp)
                        .scale(
                            scaleX = 1f + (rmsVolume * 0.14f),
                            scaleY = mouthLipSyncScale
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(width = 10.dp, height = 5.dp)) {
                        drawOval(
                            color = Color(0xFF5A0A18).copy(alpha = 0.72f),
                            size = size
                        )
                    }
                }
            }

            // 6. Friendly Blush & Expression Warmth when Speaking
            if (isPlayingAudio) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 70.dp)
                        .width(96.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        SoftPinkPurple.copy(alpha = 0.42f * auraGlow),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        SoftPinkPurple.copy(alpha = 0.42f * auraGlow),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                }
            }

            // 7. Diagnostic Holographic Scanning Laser (if triggered from menu)
            if (isHoloScanActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    LavenderPurple.copy(alpha = 0.25f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }

            // 8. Live Speech & Audio Wave HUD Indicator (Top Right)
            if (isListening || isPlayingAudio) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.75f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isListening) "LISTENING" else "SPEAKING",
                            color = NeonCyan,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // GREETING BANNER SPECIFIED BY USER: "Jai Shri Ram Boss, bataiye aaj kya kaam karna hai"
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = SurfaceCard,
            border = androidx.compose.foundation.BorderStroke(
                1.2.dp,
                Brush.horizontalGradient(listOf(LavenderPurple, NeonCyan))
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable { onActivateVoice() }
                .testTag("aarti_greeting_banner")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(listOf(LavenderPurple, NeonCyan))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Jai Shri Ram Boss, bataiye aaj kya kaam karna hai",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 18.sp
                    )
                    Text(
                        text = "Aarti AI is ready • Tap to speak",
                        color = LavenderPurple,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // QUICK INTERACTION CHIPS BELOW 3D CHARACTER
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceDark,
                border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenLiveCamera() }
                    .testTag("chip_camera_vision")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(13.dp))
                    Text("Live Camera Vision", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceDark,
                border = androidx.compose.foundation.BorderStroke(1.dp, GlowBlueLight.copy(alpha = 0.4f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onOpenVoiceMenu() }
                    .testTag("chip_switch_voice")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, tint = GlowBlueLight, modifier = Modifier.size(13.dp))
                    Text("2 Natural Voices (Hi)", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceDark,
                border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onTriggerHoloScan() }
                    .testTag("chip_holo_scan")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.Waves, contentDescription = null, tint = GlowPurpleLight, modifier = Modifier.size(13.dp))
                    Text("Hologram Scan", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
