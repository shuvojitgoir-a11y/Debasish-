package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.atan2

internal fun DrawScope.drawNaturalEye(
    center: Offset,
    eyeWidth: Float,
    eyeHeight: Float,
    tiltDeg: Float,
    gazeX: Float,
    gazeY: Float,
    blink: Float,
    isWarmSmile: Boolean
) {
    rotate(degrees = tiltDeg, pivot = center) {
        val halfW = eyeWidth * 0.50f
        val halfH = eyeHeight * 0.50f
        val leftX = center.x - halfW
        val rightX = center.x + halfW

        if (blink < 0.65f) {
            val openFactor = (1f - blink / 0.65f).coerceIn(0f, 1f)
            val irisCenter = Offset(
                x = center.x + gazeX * eyeWidth * 0.10f,
                y = center.y + gazeY * eyeHeight * 0.14f
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.78f * openFactor),
                radius = (eyeHeight * 0.10f).coerceAtLeast(1.0f),
                center = Offset(
                    x = irisCenter.x + eyeWidth * 0.08f,
                    y = irisCenter.y - eyeHeight * 0.14f
                )
            )
        }

        val clampedBlink = blink.coerceIn(0f, 1f)
        val smileSquint = if (isWarmSmile) 0.08f else 0.02f
        val effectiveClose = (clampedBlink + smileSquint * (1f - clampedBlink)).coerceIn(0f, 1f)

        if (clampedBlink > 0.02f) {
            val meetY = center.y + eyeHeight * 0.16f
            val upperLidBottomY = (center.y - halfH * 0.95f) + (meetY - (center.y - halfH * 0.95f)) * clampedBlink
            val archControlY = upperLidBottomY - eyeHeight * (0.28f * (1f - clampedBlink) - 0.18f * clampedBlink)

            val upperLidPath = Path().apply {
                moveTo(leftX - eyeWidth * 0.04f, center.y - eyeHeight * 0.05f)
                quadraticTo(center.x, center.y - eyeHeight * 0.92f, rightX + eyeWidth * 0.04f, center.y - eyeHeight * 0.02f)
                quadraticTo(center.x, archControlY, leftX - eyeWidth * 0.04f, center.y - eyeHeight * 0.05f)
                close()
            }
            drawPath(
                path = upperLidPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFF3BEB4), Color(0xFFE7A496), Color(0xFFD58C7E)),
                    startY = center.y - eyeHeight * 0.90f,
                    endY = upperLidBottomY
                ),
                alpha = (0.35f + clampedBlink * 0.65f).coerceIn(0f, 1f)
            )

            val lowerEdgeY = (center.y + halfH * 0.62f) - (eyeHeight * 0.42f * clampedBlink)
            val lowerLidPath = Path().apply {
                moveTo(leftX, center.y + eyeHeight * 0.10f)
                quadraticTo(center.x, lowerEdgeY, rightX, center.y + eyeHeight * 0.10f)
                quadraticTo(center.x, center.y + eyeHeight * 0.72f, leftX, center.y + eyeHeight * 0.10f)
                close()
            }
            drawPath(
                path = lowerLidPath,
                color = Color(0xFFF2BCB2).copy(alpha = clampedBlink * 0.85f)
            )

            val lashPath = Path().apply {
                moveTo(leftX - eyeWidth * 0.02f, center.y - eyeHeight * 0.04f)
                quadraticTo(center.x, archControlY, rightX + eyeWidth * 0.04f, center.y - eyeHeight * 0.02f)
            }
            drawPath(
                path = lashPath,
                color = Color(0xFF281210).copy(alpha = 0.65f + clampedBlink * 0.30f),
                style = Stroke(
                    width = (eyeHeight * (0.14f + clampedBlink * 0.08f)).coerceAtLeast(1.1f),
                    cap = StrokeCap.Round
                )
            )
        } else if (effectiveClose > 0.03f) {
            val smileCrease = Path().apply {
                moveTo(leftX + eyeWidth * 0.08f, center.y + halfH * 0.72f)
                quadraticTo(
                    center.x,
                    center.y + halfH * (0.88f - effectiveClose * 0.45f),
                    rightX - eyeWidth * 0.08f,
                    center.y + halfH * 0.70f
                )
            }
            drawPath(
                path = smileCrease,
                color = Color(0xFFD68D80).copy(alpha = 0.24f),
                style = Stroke(width = (eyeHeight * 0.10f).coerceAtLeast(0.8f), cap = StrokeCap.Round)
            )
        }
    }
}

internal fun DrawScope.drawExpressiveEyebrow(
    center: Offset,
    browWidth: Float,
    browHeight: Float,
    tiltDeg: Float,
    isLeft: Boolean,
    liftAmount: Float,
    isSadMood: Boolean
) {
    rotate(degrees = tiltDeg, pivot = center) {
        val halfW = browWidth * 0.48f
        val innerDir = if (isLeft) 1f else -1f
        val verticalLift = -browHeight * liftAmount
        val innerY = center.y + verticalLift + (if (isSadMood) -browHeight * 0.35f else 0f)
        val midY = center.y + verticalLift - browHeight * (if (isSadMood) 0.22f else 0.46f)
        val outerY = center.y + verticalLift + browHeight * (if (isSadMood) 0.28f else 0.08f)

        val browPath = Path().apply {
            moveTo(center.x - innerDir * halfW, outerY)
            quadraticTo(center.x, midY, center.x + innerDir * halfW, innerY)
        }
        drawPath(
            path = browPath,
            color = Color(0xFF3E1F1A).copy(alpha = 0.44f),
            style = Stroke(width = browHeight.coerceAtLeast(1.1f), cap = StrokeCap.Round)
        )
    }
}

internal fun DrawScope.drawGentleSmileGloss(
    center: Offset,
    mouthWidth: Float,
    mouthHeight: Float,
    tiltDeg: Float,
    smileIntensity: Float
) {
    rotate(degrees = tiltDeg, pivot = center) {
        val halfW = mouthWidth * 0.46f
        val smilePath = Path().apply {
            moveTo(center.x - halfW, center.y - mouthHeight * 0.08f)
            quadraticTo(center.x, center.y + mouthHeight * 0.42f, center.x + halfW, center.y - mouthHeight * 0.08f)
        }
        drawPath(
            path = smilePath,
            color = Color(0xFFFFB6C1).copy(alpha = smileIntensity.coerceIn(0.10f, 0.32f)),
            style = Stroke(width = (mouthHeight * 0.22f).coerceAtLeast(0.9f), cap = StrokeCap.Round)
        )
    }
}

internal fun DrawScope.drawAnimatedMouth(
    center: Offset,
    mouthWidth: Float,
    mouthHeight: Float,
    tiltDeg: Float,
    openAmount: Float
) {
    rotate(degrees = tiltDeg, pivot = center) {
        val open = openAmount.coerceIn(0f, 1f)
        val halfW = mouthWidth * (0.43f + open * 0.07f)
        val cavityH = mouthHeight * (0.34f + open * 0.98f)
        val topY = center.y - cavityH * 0.30f
        val botY = center.y + cavityH * 0.68f

        val cavityPath = Path().apply {
            moveTo(center.x - halfW, center.y)
            quadraticTo(center.x, topY, center.x + halfW, center.y)
            quadraticTo(center.x, botY, center.x - halfW, center.y)
            close()
        }
        drawPath(
            path = cavityPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF470812), Color(0xFF741022), Color(0xFF530916)),
                startY = topY,
                endY = botY
            ),
            alpha = (0.76f + open * 0.18f).coerceIn(0f, 0.92f)
        )

        if (open > 0.26f) {
            drawOval(
                color = Color(0xFFFFF4F6).copy(alpha = (open - 0.20f).coerceIn(0f, 0.60f)),
                topLeft = Offset(center.x - halfW * 0.52f, topY + cavityH * 0.12f),
                size = Size(halfW * 1.04f, cavityH * 0.24f)
            )
        }

        val lipPath = Path().apply {
            moveTo(center.x - halfW * 0.88f, center.y + cavityH * 0.08f)
            quadraticTo(center.x, botY + mouthHeight * (0.24f + open * 0.16f), center.x + halfW * 0.88f, center.y + cavityH * 0.08f)
            quadraticTo(center.x, botY, center.x - halfW * 0.88f, center.y + cavityH * 0.08f)
            close()
        }
        drawPath(
            path = lipPath,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFE52D46), Color(0xFFFF6B7F)),
                startY = center.y,
                endY = botY + mouthHeight * 0.32f
            ),
            alpha = 0.88f
        )
    }
}
