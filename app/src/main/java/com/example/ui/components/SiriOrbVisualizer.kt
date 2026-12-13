package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple

@Composable
fun SiriOrbVisualizer(
    isListening: Boolean,
    isPlayingAudio: Boolean,
    rmsVolume: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "siri_orb_transition")

    // Continuous rotation for fluid organic multi-color gradient
    val rotationAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    // Breathing float animation
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_y"
    )

    // Pulse glow animation
    val pulseGlow by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_glow"
    )

    val siriColors = listOf(
        Color(0xFF00E5FF), // Electric Cyan
        Color(0xFFFF007F), // Vivid Magenta
        Color(0xFF7928CA), // Deep Purple
        Color(0xFF0070F3), // Electric Blue
        Color(0xFF38EF7D), // Emerald Neon
        Color(0xFF00E5FF)  // Loop wrap
    )

    val currentScale = when {
        isListening -> 1f + (rmsVolume * 0.35f)
        isPlayingAudio -> 1f + (pulseGlow * 0.15f)
        else -> 1f
    }

    Box(
        modifier = modifier
            .size(170.dp)
            .offset(y = floatOffset.dp)
            .testTag("siri_active_orb"),
        contentAlignment = Alignment.Center
    ) {
        // 1. Outermost Ambient Glow Aura (Auto on when Aarti is listening or speaking, off when idle)
        val activeGlowFactor = if (isListening || isPlayingAudio) pulseGlow else 0f
        if (activeGlowFactor > 0f) {
            Box(
                modifier = Modifier
                    .size((165 * currentScale).dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                NeonCyan.copy(alpha = activeGlowFactor * 0.45f),
                                NeonPurple.copy(alpha = activeGlowFactor * 0.35f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        // 2. Rotating Siri Multi-Color Gradient Ring
        Box(
            modifier = Modifier
                .size((135 * currentScale).dp)
                .rotate(rotationAngle)
                .clip(CircleShape)
                .background(
                    Brush.sweepGradient(siriColors)
                )
        )

        // 3. Inner Translucent Layer for depth
        Box(
            modifier = Modifier
                .size((122 * currentScale).dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0x330A0E1A),
                            Color(0xCC050811),
                            Color(0xFF0A0E1A)
                        )
                    )
                )
                .border(
                    width = 2.dp,
                    brush = Brush.sweepGradient(siriColors.reversed()),
                    shape = CircleShape
                )
        )

        // 4. Center Glowing Interactive Orb Core
        Box(
            modifier = Modifier
                .size(105.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = if (isListening) listOf(Color(0xFF00E5FF), Color(0xFF7928CA))
                        else if (isPlayingAudio) listOf(Color(0xFFFF007F), Color(0xFF0070F3))
                        else listOf(Color(0xFF1E293B), Color(0xFF0F172A))
                    )
                )
                .border(1.5.dp, Color.White.copy(alpha = 0.5f), CircleShape)
                .shadow(16.dp, CircleShape)
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = when {
                        isListening -> Icons.Rounded.GraphicEq
                        isPlayingAudio -> Icons.Rounded.RecordVoiceOver
                        else -> Icons.Rounded.Mic
                    },
                    contentDescription = "Aarti Voice Assistant",
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (isListening) "LISTENING" else if (isPlayingAudio) "AARTI" else "TAP AARTI",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}
