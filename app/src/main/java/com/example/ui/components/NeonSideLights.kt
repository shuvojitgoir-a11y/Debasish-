package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.ui.AssistantState

/**
 * Premium RGB Neon Border running along all 4 screen edges on the black background.
 * Smoothly shifts through Electric Blue, Neon Cyan, Royal Purple, and Neon Pink.
 * Reacts dynamically to voice activity (Listening, Thinking, Speaking) and maintains
 * a gentle ambient soft glow when idle.
 */
@Composable
fun NeonSideLights(
    isListening: Boolean,
    isPlayingAudio: Boolean,
    assistantState: AssistantState = AssistantState.IDLE,
    rmsVolume: Float = 0f,
    speechAmplitude: Float = 0f,
    isEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    if (!isEnabled) return

    val isThinking = assistantState == AssistantState.THINKING && !isListening && !isPlayingAudio
    val isSpeaking = isPlayingAudio || assistantState == AssistantState.SPEAKING

    val infiniteTransition = rememberInfiniteTransition(label = "rgb_neon_screen_edge")

    // 1. Continuous smooth RGB color flow around the entire screen perimeter
    val colorFlowProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rgb_color_flow"
    )

    // 2. Soft ambient breathing pulse for idle state
    val softBreathingGlow by infiniteTransition.animateFloat(
        initialValue = 0.50f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "soft_breathing_glow"
    )

    // 3. Thinking neural pulse (smooth meditative purple-cyan glow)
    val thinkingPulse by infiniteTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "thinking_edge_pulse"
    )

    // 4. Speaking active pulse (synchronized with TTS voice amplitude)
    val speakingPulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "speaking_edge_pulse"
    )

    // 5. Traveling photon spark along perimeter
    val sparkProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "photon_spark_travel"
    )

    // Dynamic voice-reactive brightness intensity
    val activeVoiceLevel = if (isSpeaking) speechAmplitude.coerceIn(0f, 1f) else rmsVolume.coerceIn(0f, 1f)
    val dynamicIntensity = when {
        isSpeaking -> (speakingPulse + (activeVoiceLevel * 0.42f)).coerceIn(0.92f, 1.50f)
        isListening -> (0.85f + (rmsVolume * 0.50f)).coerceIn(0.85f, 1.38f)
        isThinking -> thinkingPulse
        else -> softBreathingGlow
    }

    // Requested Blue, Cyan, Purple, and Pink RGB neon palette
    val basePalette = remember {
        listOf(
            Color(0xFF0066FF), // Electric Blue
            Color(0xFF00F0FF), // Neon Cyan
            Color(0xFF7B2CBF), // Royal Purple
            Color(0xFFFF2A85), // Neon Pink
            Color(0xFF9D4EDD), // Violet Purple
            Color(0xFF00C2FF), // Sky Cyan
            Color(0xFF0066FF)  // Electric Blue (seamless wrap)
        )
    }

    // Compute shifted colors for smooth seamless rotation along the perimeter
    val shiftedColors = remember(colorFlowProgress) {
        interpolateColorShift(basePalette, colorFlowProgress)
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val centerOffset = Offset(w / 2f, h / 2f)

            // Extract dominant colors at top, right, bottom, left
            val rightColor = shiftedColors[0]
            val bottomColor = shiftedColors[(shiftedColors.size * 1) / 4]
            val leftColor = shiftedColors[(shiftedColors.size * 2) / 4]
            val topColor = shiftedColors[(shiftedColors.size * 3) / 4]

            val bleedDepth = when {
                isSpeaking -> (24.dp + (activeVoiceLevel * 10f).dp).toPx()
                isListening -> (22.dp + (rmsVolume * 8f).dp).toPx()
                isThinking -> 22.dp.toPx()
                else -> 16.dp.toPx()
            }

            // A. AMBIENT SOFT INWARD EDGE GLOWS (Top, Bottom, Left, Right)
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        topColor.copy(alpha = (0.30f * dynamicIntensity).coerceAtMost(0.68f)),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = bleedDepth
                ),
                topLeft = Offset.Zero,
                size = Size(w, bleedDepth)
            )

            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        bottomColor.copy(alpha = (0.30f * dynamicIntensity).coerceAtMost(0.68f))
                    ),
                    startY = h - bleedDepth,
                    endY = h
                ),
                topLeft = Offset(0f, h - bleedDepth),
                size = Size(w, bleedDepth)
            )

            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        leftColor.copy(alpha = (0.30f * dynamicIntensity).coerceAtMost(0.68f)),
                        Color.Transparent
                    ),
                    startX = 0f,
                    endX = bleedDepth
                ),
                topLeft = Offset.Zero,
                size = Size(bleedDepth, h)
            )

            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        rightColor.copy(alpha = (0.30f * dynamicIntensity).coerceAtMost(0.68f))
                    ),
                    startX = w - bleedDepth,
                    endX = w
                ),
                topLeft = Offset(w - bleedDepth, 0f),
                size = Size(bleedDepth, h)
            )

            // B. CORE RGB NEON BORDER ALONG ALL 4 EDGES
            val sweepBrush = Brush.sweepGradient(
                colors = shiftedColors,
                center = centerOffset
            )

            val cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx())

            // 1. Soft Outer Neon Halo
            drawRoundRect(
                brush = sweepBrush,
                topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                size = Size(w - 4.dp.toPx(), h - 4.dp.toPx()),
                cornerRadius = cornerRadius,
                style = Stroke(
                    width = when {
                        isSpeaking -> (6.5f + activeVoiceLevel * 3.5f).dp.toPx()
                        isListening -> (6.0f + rmsVolume * 2.5f).dp.toPx()
                        isThinking -> 6.0.dp.toPx()
                        else -> 4.8.dp.toPx()
                    }
                ),
                alpha = (0.38f * dynamicIntensity).coerceIn(0.18f, 0.80f)
            )

            // 2. Crisp, Bright Core Neon Line
            drawRoundRect(
                brush = sweepBrush,
                topLeft = Offset(1.5.dp.toPx(), 1.5.dp.toPx()),
                size = Size(w - 3.dp.toPx(), h - 3.dp.toPx()),
                cornerRadius = cornerRadius,
                style = Stroke(
                    width = when {
                        isSpeaking -> (3.0f + activeVoiceLevel * 1.4f).dp.toPx()
                        isListening -> (2.8f + rmsVolume * 1.0f).dp.toPx()
                        else -> 2.3.dp.toPx()
                    }
                ),
                alpha = (0.78f * dynamicIntensity).coerceIn(0.42f, 1f)
            )

            // C. TRAVELING PHOTON LIGHT SPARK AROUND PERIMETER
            val perimeter = 2f * (w + h)
            val distance = sparkProgress * perimeter
            val sparkPos = calculatePerimeterPoint(distance, w, h)

            drawCircle(
                color = Color.White.copy(alpha = (0.85f * dynamicIntensity).coerceIn(0.5f, 1f)),
                radius = if (isSpeaking || isListening) 4.4.dp.toPx() else 3.0.dp.toPx(),
                center = sparkPos
            )
            drawCircle(
                color = topColor.copy(alpha = (0.55f * dynamicIntensity).coerceIn(0.2f, 0.85f)),
                radius = if (isSpeaking || isListening) 8.5.dp.toPx() else 5.8.dp.toPx(),
                center = sparkPos
            )
        }
    }
}

/**
 * Interpolates and shifts a circular color palette based on progress [0..1]
 * for a continuous, smooth flowing RGB neon gradient.
 */
private fun interpolateColorShift(palette: List<Color>, progress: Float): List<Color> {
    val count = palette.size - 1
    val shift = (progress * count) % count
    val baseIndex = shift.toInt()
    val frac = shift - baseIndex

    val shifted = ArrayList<Color>(count + 1)
    for (i in 0 until count) {
        val idx1 = (i + baseIndex) % count
        val idx2 = (idx1 + 1) % count
        val c1 = palette[idx1]
        val c2 = palette[idx2]

        val r = c1.red + (c2.red - c1.red) * frac
        val g = c1.green + (c2.green - c1.green) * frac
        val b = c1.blue + (c2.blue - c1.blue) * frac
        val a = c1.alpha + (c2.alpha - c1.alpha) * frac
        shifted.add(Color(r, g, b, a))
    }
    // Close the loop seamlessly
    shifted.add(shifted[0])
    return shifted
}

/**
 * Calculates point on rectangular perimeter given distance travelled.
 */
private fun calculatePerimeterPoint(distance: Float, w: Float, h: Float): Offset {
    val inset = 2f
    val adjW = (w - 2f * inset).coerceAtLeast(1f)
    val adjH = (h - 2f * inset).coerceAtLeast(1f)
    val top = adjW
    val right = top + adjH
    val bottom = right + adjW
    val perimeter = 2f * (adjW + adjH)
    val normDist = (distance % perimeter + perimeter) % perimeter

    return when {
        // Top edge: moving Left to Right
        normDist <= top -> Offset(inset + normDist, inset)
        // Right edge: moving Top to Bottom
        normDist <= right -> Offset(w - inset, inset + (normDist - top))
        // Bottom edge: moving Right to Left
        normDist <= bottom -> Offset(w - inset - (normDist - right), h - inset)
        // Left edge: moving Bottom to Top
        else -> Offset(inset, h - inset - (normDist - bottom))
    }
}
