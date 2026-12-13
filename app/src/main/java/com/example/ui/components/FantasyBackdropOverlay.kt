package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import com.example.R
import kotlin.math.PI
import kotlin.math.sin

private data class PetalSpec(
    val seedX: Float,
    val seedY: Float,
    val speed: Float,
    val radiusDp: Float,
    val swayAmp: Float,
    val rotSpeed: Float,
    val alpha: Float
)

/**
 * Full-bleed magical purple-pink neon fantasy night backdrop featuring:
 * - Deep dark purple & violet galaxy sky with large glowing purple full moon
 * - Bright pink neon cherry blossom trees, distant lit Japanese pagoda, & dark reflective water
 * - Gently drifting animated pink cherry blossom petals & subtle twinkling galaxy stars
 */
@Composable
fun FantasyBackdropOverlay(
    moodGlowColor: Color,
    isNeonLightsEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "fantasy_petals_stars")
    val driftProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "petal_drift"
    )
    val twinklePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "star_twinkle"
    )

    val petals = remember {
        listOf(
            PetalSpec(0.12f, 0.08f, 1.0f, 5.2f, 18f, 110f, 0.78f),
            PetalSpec(0.28f, 0.25f, 1.0f, 4.4f, 14f, -95f, 0.72f),
            PetalSpec(0.45f, 0.14f, 1.0f, 3.8f, 16f, 130f, 0.68f),
            PetalSpec(0.68f, 0.19f, 1.0f, 5.0f, 20f, -120f, 0.76f),
            PetalSpec(0.84f, 0.34f, 1.0f, 4.2f, 15f, 85f, 0.70f),
            PetalSpec(0.18f, 0.56f, 1.0f, 4.6f, 18f, -105f, 0.66f),
            PetalSpec(0.76f, 0.62f, 1.0f, 4.8f, 14f, 115f, 0.74f),
            PetalSpec(0.55f, 0.44f, 1.0f, 3.6f, 12f, -80f, 0.62f),
            PetalSpec(0.90f, 0.12f, 1.0f, 4.0f, 16f, 95f, 0.65f),
            PetalSpec(0.06f, 0.42f, 1.0f, 4.5f, 15f, -90f, 0.64f)
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. Original purple-pink neon night moon, cherry blossom & lit pagoda galaxy artwork
        Image(
            painter = painterResource(id = R.drawable.img_fantasy_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .testTag("fantasy_backdrop_night")
        )

        // 2. Subtle atmospheric purple-pink vignette so foreground character and neon mode cards pop clearly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x45120428),
                            Color(0x141A0638),
                            Color(0x331A0636),
                            Color(0xC40D0320)
                        )
                    )
                )
        )

        // 3. Soft mood-tinted luminescence + gently drifting pink cherry blossom petals & twinkling stars
        if (isNeonLightsEnabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Soft moonlit mood tint around center stage
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            moodGlowColor.copy(alpha = 0.13f),
                            Color(0xFFFF2A85).copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.50f, h * 0.34f),
                        radius = w * 0.58f
                    ),
                    radius = w * 0.58f,
                    center = Offset(w * 0.50f, h * 0.34f)
                )

                // Soft twinkling galaxy stars
                val starCoords = listOf(
                    Offset(0.14f, 0.11f), Offset(0.32f, 0.07f), Offset(0.67f, 0.09f),
                    Offset(0.86f, 0.16f), Offset(0.22f, 0.23f), Offset(0.79f, 0.28f)
                )
                starCoords.forEachIndexed { idx, pt ->
                    val alpha = (0.35f + 0.50f * (0.5f + 0.5f * sin(twinklePhase + idx * 1.1f)))
                    drawCircle(
                        color = Color(0xFFFFD6FA).copy(alpha = alpha),
                        radius = 2.0f + (idx % 2),
                        center = Offset(pt.x * w, pt.y * h)
                    )
                }

                // Floating pink cherry blossom petals drifting calmly downward
                val petalPath = Path()
                petals.forEachIndexed { idx, p ->
                    val progress = (p.seedY + driftProgress * p.speed) % 1f
                    val px = ((p.seedX * w) + sin(progress * 2f * PI + idx).toFloat() * p.swayAmp)
                    val py = progress * h
                    val r = p.radiusDp * density
                    val rot = driftProgress * 360f * (if (p.rotSpeed > 0) 1f else -1f) + idx * 35f

                    petalPath.reset()
                    petalPath.moveTo(px, py - r)
                    petalPath.quadraticTo(px + r * 0.9f, py, px, py + r)
                    petalPath.quadraticTo(px - r * 0.9f, py, px, py - r)
                    petalPath.close()

                    rotate(degrees = rot, pivot = Offset(px, py)) {
                        drawPath(
                            path = petalPath,
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0xFFFFB7E2).copy(alpha = p.alpha),
                                    Color(0xFFFF4DA6).copy(alpha = p.alpha * 0.72f)
                                ),
                                center = Offset(px, py),
                                radius = r * 1.3f
                            )
                        )
                    }
                }
            }
        }
    }
}
