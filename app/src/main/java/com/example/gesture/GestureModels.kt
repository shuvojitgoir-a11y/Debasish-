package com.example.gesture

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Supported hand gestures driving DG AI & Aarti's dynamic 3D multicolor particle system.
 */
enum class HandGestureType(
    val title: String,
    val effectName: String,
    val description: String,
    val aartiReaction: String
) {
    OPEN_HAND(
        title = "Open Hand",
        effectName = "5,000-Particle Multicolor Ring",
        description = "Creates a luminous circular multicolor holographic ring inside the centered zone.",
        aartiReaction = "Open Hand detected — 5,000-particle multicolor ring activated!"
    ),
    TWO_FINGER_PEACE(
        title = "Two Fingers",
        effectName = "Multicolor Shattered Burst",
        description = "Breaks the ring into thousands of vibrant glowing multicolor particles.",
        aartiReaction = "Two-Finger Sign — shattering the ring into glowing multicolor stardust!"
    ),
    HAND_FOLLOW_TRAILS(
        title = "Hand Movement",
        effectName = "Multicolor Energy Trails",
        description = "Particles track your hand inside the interaction area and weave rainbow energy trails.",
        aartiReaction = "Tracking hand motion — weaving live multicolor energy trails!"
    ),
    CLOSED_FIST(
        title = "Closed Fist",
        effectName = "Multicolor Energy Sphere",
        description = "Gathers particles into a compact, pulsing multicolor holographic sphere.",
        aartiReaction = "Closed Fist — compressing energy into a glowing multicolor sphere!"
    ),
    ROCK_SIGN_SWORD(
        title = "Rock Sign",
        effectName = "Rainbow Energy Sword",
        description = "Transforms the sphere into a bright multicolor energy sword with a rainbow trail.",
        aartiReaction = "Rock Sign — summoning the multicolor energy sword with rainbow trail!"
    ),
    IDLE_ORBIT(
        title = "Ambient Orbit",
        effectName = "Aarti Rainbow Aura",
        description = "Compact floating multicolor aura centered cleanly on screen awaiting your gesture.",
        aartiReaction = "Show your hand inside the centered zone or pick a gesture below in Test Mode."
    )
}

enum class ParticlePerformanceMode(
    val label: String,
    val targetParticles: Int,
    val adaptive: Boolean
) {
    ULTRA_5000("5,000 Ultra", 5000, false),
    AUTO_ADAPTIVE("Auto Adaptive", 5000, true),
    BALANCED_3500("Balanced 3.5K", 3500, false),
    ECO_2000("Eco 2K", 2000, false)
}

enum class GestureStudioMode {
    LIVE_CAMERA,
    TEST_MODE
}

enum class ParticleColorMode(val label: String) {
    RAINBOW("Rainbow"),
    MULTICOLOR("Multicolor"),
    PALETTE("Palette"),
    SINGLE("Single Color")
}

enum class ParticleSingleColor(
    val label: String,
    val r: Float,
    val g: Float,
    val b: Float,
    val argb: Long
) {
    NEON_BLUE("Neon Blue", 0.16f, 0.56f, 1.00f, 0xFF298FFF),
    CYAN("Cyan", 0.00f, 0.92f, 1.00f, 0xFF00EBFF),
    PURPLE("Purple", 0.72f, 0.26f, 1.00f, 0xFFB842FF),
    PINK("Pink", 1.00f, 0.22f, 0.74f, 0xFFFF38BD),
    RED("Red", 1.00f, 0.20f, 0.26f, 0xFFFF3342),
    ORANGE("Orange", 1.00f, 0.55f, 0.12f, 0xFFFF8C1F),
    GREEN("Green", 0.22f, 1.00f, 0.44f, 0xFF38FF70),
    YELLOW("Yellow", 1.00f, 0.92f, 0.18f, 0xFFFFEB2E)
}

enum class ParticleColorPalette(
    val label: String,
    val stops: List<ParticleSingleColor>
) {
    FULL_SPECTRUM(
        "Full Spectrum",
        listOf(
            ParticleSingleColor.CYAN,
            ParticleSingleColor.NEON_BLUE,
            ParticleSingleColor.PURPLE,
            ParticleSingleColor.PINK,
            ParticleSingleColor.RED,
            ParticleSingleColor.ORANGE,
            ParticleSingleColor.YELLOW,
            ParticleSingleColor.GREEN
        )
    ),
    AURORA_COSMIC(
        "Aurora Cosmic",
        listOf(
            ParticleSingleColor.CYAN,
            ParticleSingleColor.NEON_BLUE,
            ParticleSingleColor.PURPLE,
            ParticleSingleColor.PINK
        )
    ),
    SOLAR_FLARE(
        "Solar Flare",
        listOf(
            ParticleSingleColor.RED,
            ParticleSingleColor.ORANGE,
            ParticleSingleColor.YELLOW,
            ParticleSingleColor.PINK
        )
    ),
    CYBER_PRISM(
        "Cyber Prism",
        listOf(
            ParticleSingleColor.GREEN,
            ParticleSingleColor.CYAN,
            ParticleSingleColor.NEON_BLUE,
            ParticleSingleColor.YELLOW
        )
    ),
    ROYAL_NEON(
        "Royal Neon",
        listOf(
            ParticleSingleColor.PURPLE,
            ParticleSingleColor.PINK,
            ParticleSingleColor.CYAN,
            ParticleSingleColor.ORANGE
        )
    )
}

/**
 * Defines a bounded, centered interaction zone inside normalized device space [-1..1]
 * so particle formations never overwhelm the full display or cover HUD controls.
 */
data class ParticleInteractionBounds(
    val sizeScale: Float = 0.62f,
    val centerX: Float = 0.0f,
    val centerY: Float = 0.02f
) {
    val safeSize: Float get() = sizeScale.coerceIn(0.38f, 0.78f)
    val safeCenterX: Float get() = centerX.coerceIn(-0.28f, 0.28f)
    val safeCenterY: Float get() = centerY.coerceIn(-0.22f, 0.22f)

    // Half-extents of the centered visual box in NDC [-1..1]
    val halfWidth: Float get() = (safeSize * 0.76f).coerceIn(0.28f, 0.64f)
    val halfHeight: Float get() = (safeSize * 0.72f).coerceIn(0.26f, 0.60f)

    fun clampPointX(x: Float): Float = x.coerceIn(safeCenterX - halfWidth, safeCenterX + halfWidth)
    fun clampPointY(y: Float): Float = y.coerceIn(safeCenterY - halfHeight, safeCenterY + halfHeight)

    fun isInsideArea(x: Float, y: Float): Boolean {
        return abs(x - safeCenterX) <= halfWidth && abs(y - safeCenterY) <= halfHeight
    }

    /**
     * Maps raw hand coordinates smoothly into the allowed bounded interaction region.
     * If hand leaves bounds, guides anchor cleanly along/inside the border rather than escaping screen.
     */
    fun guideHandX(rawHandX: Float): Float {
        return (safeCenterX + rawHandX * halfWidth * 0.78f).coerceIn(
            safeCenterX - halfWidth * 0.78f,
            safeCenterX + halfWidth * 0.78f
        )
    }

    fun guideHandY(rawHandY: Float): Float {
        return (safeCenterY + rawHandY * halfHeight * 0.78f).coerceIn(
            safeCenterY - halfHeight * 0.78f,
            safeCenterY + halfHeight * 0.78f
        )
    }
}

data class ParticleColorConfig(
    val colorMode: ParticleColorMode = ParticleColorMode.RAINBOW,
    val selectedPalette: ParticleColorPalette = ParticleColorPalette.FULL_SPECTRUM,
    val singleColor: ParticleSingleColor = ParticleSingleColor.CYAN,
    val autoColorCycling: Boolean = true,
    val glowIntensity: Float = 0.90f,
    val brightness: Float = 0.95f,
    val bounds: ParticleInteractionBounds = ParticleInteractionBounds()
)

data class NormalizedLandmarkPoint(
    val x: Float,
    val y: Float,
    val z: Float = 0f
)

/**
 * Real-time hand tracking telemetry emitted by CameraX/MediaPipe analyzer or manual Test Mode.
 * handX / handY are normalized in [-1f..1f] where (0, 0) is center.
 */
data class HandTrackingState(
    val detectedGesture: HandGestureType = HandGestureType.OPEN_HAND,
    val isHandDetected: Boolean = false,
    val handX: Float = 0f,
    val handY: Float = 0f,
    val velocityX: Float = 0f,
    val velocityY: Float = 0f,
    val confidence: Float = 0f,
    val estimatedFingerCount: Int = 5,
    val landmarks: List<NormalizedLandmarkPoint> = emptyList(),
    val trackingSource: String = "Standby",
    val isHandOutsideBounds: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

data class ParticleTelemetry(
    val activeParticleCount: Int = 5000,
    val maxParticleCount: Int = 5000,
    val currentFps: Float = 60f,
    val frameTimeMs: Float = 16.6f,
    val activeGesture: HandGestureType = HandGestureType.OPEN_HAND,
    val activeFormationName: String = HandGestureType.OPEN_HAND.effectName,
    val swordFallProgress: Float = 0f,
    val handSpeed: Float = 0f,
    val activeColorHueShift: Float = 0f
)

/**
 * Zero-allocation dynamic multicolor gradient evaluator supporting rainbow spectra,
 * gesture-reactive multicolor blends, custom palettes, and single-color glowing accents.
 */
object ParticleColorResolver {

    fun evaluateRgb(
        index: Int,
        totalCount: Int,
        timeSec: Float,
        effectElapsedSec: Float,
        hand: HandTrackingState,
        config: ParticleColorConfig,
        outRgb: FloatArray
    ) {
        val frac = index.toFloat() / totalCount.coerceAtLeast(1)
        val cycleOffset = if (config.autoColorCycling) timeSec * 0.24f else 0f
        val gestureHueBias = when (hand.detectedGesture) {
            HandGestureType.OPEN_HAND -> 0.00f
            HandGestureType.TWO_FINGER_PEACE -> 0.18f
            HandGestureType.HAND_FOLLOW_TRAILS -> 0.34f
            HandGestureType.CLOSED_FIST -> 0.56f
            HandGestureType.ROCK_SIGN_SWORD -> 0.72f
            HandGestureType.IDLE_ORBIT -> 0.10f
        }
        val handMotionBias = (hand.handX - hand.handY) * 0.14f +
            (sqrt(hand.velocityX * hand.velocityX + hand.velocityY * hand.velocityY) * 0.08f).coerceAtMost(0.3f)

        val shimmerBoost = 0.88f + 0.12f * sin(timeSec * 3.2f + index * 0.21f)
        val brightness = (config.brightness.coerceIn(0.45f, 1.25f) * shimmerBoost).coerceIn(0.35f, 1.35f)

        when (config.colorMode) {
            ParticleColorMode.SINGLE -> {
                val c = config.singleColor
                // Subtle iridescent micro-tint if auto cycling is enabled so single-color still feels alive
                if (config.autoColorCycling) {
                    val accent = ParticleColorPalette.FULL_SPECTRUM.stops
                    val phase = positiveMod(cycleOffset + frac * 0.25f, 1f)
                    sampleStops(accent, phase, outRgb)
                    val mixAmt = 0.18f
                    outRgb[0] = (c.r * (1f - mixAmt) + outRgb[0] * mixAmt) * brightness
                    outRgb[1] = (c.g * (1f - mixAmt) + outRgb[1] * mixAmt) * brightness
                    outRgb[2] = (c.b * (1f - mixAmt) + outRgb[2] * mixAmt) * brightness
                } else {
                    outRgb[0] = c.r * brightness
                    outRgb[1] = c.g * brightness
                    outRgb[2] = c.b * brightness
                }
            }

            ParticleColorMode.RAINBOW -> {
                // Smooth 360-degree rainbow gradient across formation + gesture + motion + time
                val swordBoost = if (hand.detectedGesture == HandGestureType.ROCK_SIGN_SWORD) {
                    frac * 1.4f + effectElapsedSec * 0.35f
                } else {
                    0f
                }
                val hue = positiveMod(
                    frac * 1.25f + ((index % 17) / 17f) * 0.10f + cycleOffset + gestureHueBias + handMotionBias + swordBoost,
                    1f
                )
                hsvToRgb(hue, saturation = 0.90f, value = 1.0f, outRgb = outRgb)
                outRgb[0] *= brightness
                outRgb[1] *= brightness
                outRgb[2] *= brightness
            }

            ParticleColorMode.MULTICOLOR -> {
                // Distinct vivid neon groups blended smoothly across selected palette + rainbow highlights
                val stops = ParticleColorPalette.FULL_SPECTRUM.stops
                val clusterPhase = positiveMod(
                    ((index * 37) % 100) / 100f * 0.65f + frac * 0.55f + cycleOffset + gestureHueBias + handMotionBias,
                    1f
                )
                sampleStops(stops, clusterPhase, outRgb)
                outRgb[0] *= brightness
                outRgb[1] *= brightness
                outRgb[2] *= brightness
            }

            ParticleColorMode.PALETTE -> {
                val stops = config.selectedPalette.stops
                val phase = positiveMod(
                    frac * 1.1f + ((index % 13) / 13f) * 0.12f + cycleOffset + gestureHueBias * 0.5f + handMotionBias,
                    1f
                )
                sampleStops(stops, phase, outRgb)
                outRgb[0] *= brightness
                outRgb[1] *= brightness
                outRgb[2] *= brightness
            }
        }
    }

    private fun sampleStops(stops: List<ParticleSingleColor>, tNorm: Float, outRgb: FloatArray) {
        if (stops.isEmpty()) {
            outRgb[0] = 0f; outRgb[1] = 0.9f; outRgb[2] = 1f
            return
        }
        val n = stops.size
        val scaled = positiveMod(tNorm, 1f) * n
        val i0 = scaled.toInt() % n
        val i1 = (i0 + 1) % n
        val f = scaled - scaled.toInt()
        // Smoothstep easing for ultra-smooth gradient transitions
        val smoothF = f * f * (3f - 2f * f)
        val c0 = stops[i0]
        val c1 = stops[i1]
        outRgb[0] = c0.r + (c1.r - c0.r) * smoothF
        outRgb[1] = c0.g + (c1.g - c0.g) * smoothF
        outRgb[2] = c0.b + (c1.b - c0.b) * smoothF
    }

    private fun hsvToRgb(h: Float, saturation: Float, value: Float, outRgb: FloatArray) {
        val h6 = positiveMod(h, 1f) * 6f
        val sector = h6.toInt()
        val f = h6 - sector
        val p = value * (1f - saturation)
        val q = value * (1f - saturation * f)
        val t = value * (1f - saturation * (1f - f))
        when (sector % 6) {
            0 -> { outRgb[0] = value; outRgb[1] = t; outRgb[2] = p }
            1 -> { outRgb[0] = q; outRgb[1] = value; outRgb[2] = p }
            2 -> { outRgb[0] = p; outRgb[1] = value; outRgb[2] = t }
            3 -> { outRgb[0] = p; outRgb[1] = q; outRgb[2] = value }
            4 -> { outRgb[0] = t; outRgb[1] = p; outRgb[2] = value }
            else -> { outRgb[0] = value; outRgb[1] = p; outRgb[2] = q }
        }
    }

    private fun positiveMod(value: Float, mod: Float): Float {
        val r = value % mod
        return if (r < 0f) r + mod else r
    }
}

/**
 * Extensible contract for custom 3D particle formations so new gestures and holographic
 * effects can be registered dynamically without modifying the physics loop.
 */
interface GestureFormationBehavior {
    val gestureId: String
    val displayName: String

    fun computeTargetPoint(
        index: Int,
        totalCount: Int,
        timeSec: Float,
        effectElapsedSec: Float,
        hand: HandTrackingState,
        bounds: ParticleInteractionBounds,
        trailX: FloatArray,
        trailY: FloatArray,
        trailCount: Int,
        outXyz: FloatArray
    )
}

/**
 * Dynamic registry mapping gestures (and future custom gestures) to bounded 3D mathematical particle behaviors.
 */
object GestureFormationRegistry {

    private val customFormations = LinkedHashMap<String, GestureFormationBehavior>()

    private val builtInOpenHandRing = object : GestureFormationBehavior {
        override val gestureId = HandGestureType.OPEN_HAND.name
        override val displayName = HandGestureType.OPEN_HAND.effectName

        override fun computeTargetPoint(
            index: Int,
            totalCount: Int,
            timeSec: Float,
            effectElapsedSec: Float,
            hand: HandTrackingState,
            bounds: ParticleInteractionBounds,
            trailX: FloatArray,
            trailY: FloatArray,
            trailCount: Int,
            outXyz: FloatArray
        ) {
            val s = bounds.safeSize
            val frac = index.toFloat() / totalCount.coerceAtLeast(1)
            val baseAngle = frac * (2f * PI.toFloat()) + timeSec * 0.45f
            val ringBand = ((index * 17) % 100) / 100f
            val majorRadius = (0.52f + (ringBand - 0.5f) * 0.085f) * s
            val wave = sin(baseAngle * 6f + timeSec * 2.2f) * 0.022f * s
            val tubePhase = (index * 0.6180339f) * (2f * PI.toFloat())
            val tubeR = 0.032f * s * sin(tubePhase)

            val localX = (majorRadius + wave + tubeR * cos(tubePhase)) * cos(baseAngle)
            val localY = (majorRadius + wave + tubeR * cos(tubePhase)) * sin(baseAngle)
            val localZ = 0.055f * s * sin(tubePhase) + 0.12f * s * sin(baseAngle + timeSec * 0.7f)

            val tilt = 0.28f * sin(timeSec * 0.55f)
            val ry = localY * cos(tilt) - localZ * sin(tilt)
            val rz = localY * sin(tilt) + localZ * cos(tilt)

            val anchorX = bounds.guideHandX(hand.handX)
            val anchorY = bounds.guideHandY(hand.handY)

            outXyz[0] = bounds.clampPointX(anchorX + localX)
            outXyz[1] = bounds.clampPointY(anchorY + ry)
            outXyz[2] = rz
        }
    }

    private val builtInTwoFingerScatter = object : GestureFormationBehavior {
        override val gestureId = HandGestureType.TWO_FINGER_PEACE.name
        override val displayName = HandGestureType.TWO_FINGER_PEACE.effectName

        override fun computeTargetPoint(
            index: Int,
            totalCount: Int,
            timeSec: Float,
            effectElapsedSec: Float,
            hand: HandTrackingState,
            bounds: ParticleInteractionBounds,
            trailX: FloatArray,
            trailY: FloatArray,
            trailCount: Int,
            outXyz: FloatArray
        ) {
            val s = bounds.safeSize
            val fi = index + 0.5f
            val phi = kotlin.math.acos(1f - 2f * fi / totalCount.coerceAtLeast(1))
            val theta = PI.toFloat() * (1f + sqrt(5f)) * fi + timeSec * 0.38f
            val burstCycle = 0.78f + 0.24f * sin(effectElapsedSec * 1.45f + (index % 19) * 0.2f)
            val radius = (0.38f + ((index * 37) % 100) / 100f * 0.42f) * burstCycle * s

            val swirlX = sin(timeSec * 1.8f + index * 0.013f) * 0.06f * s
            val swirlY = cos(timeSec * 1.5f + index * 0.017f) * 0.06f * s

            val anchorX = bounds.guideHandX(hand.handX)
            val anchorY = bounds.guideHandY(hand.handY)

            outXyz[0] = bounds.clampPointX(anchorX + radius * sin(phi) * cos(theta) + swirlX)
            outXyz[1] = bounds.clampPointY(anchorY + radius * sin(phi) * sin(theta) + swirlY)
            outXyz[2] = radius * cos(phi) * 0.80f
        }
    }

    private val builtInHandTrails = object : GestureFormationBehavior {
        override val gestureId = HandGestureType.HAND_FOLLOW_TRAILS.name
        override val displayName = HandGestureType.HAND_FOLLOW_TRAILS.effectName

        override fun computeTargetPoint(
            index: Int,
            totalCount: Int,
            timeSec: Float,
            effectElapsedSec: Float,
            hand: HandTrackingState,
            bounds: ParticleInteractionBounds,
            trailX: FloatArray,
            trailY: FloatArray,
            trailCount: Int,
            outXyz: FloatArray
        ) {
            val s = bounds.safeSize
            val frac = index.toFloat() / totalCount.coerceAtLeast(1)
            val safeTrailLen = trailCount.coerceAtLeast(1)
            val trailPos = frac * (safeTrailLen - 1)
            val idx0 = trailPos.toInt().coerceIn(0, safeTrailLen - 1)
            val idx1 = (idx0 + 1).coerceIn(0, safeTrailLen - 1)
            val tFrac = trailPos - idx0

            val guidedX = bounds.guideHandX(hand.handX)
            val guidedY = bounds.guideHandY(hand.handY)

            val anchorX = if (trailCount > 0) {
                trailX[idx0] * (1f - tFrac) + trailX[idx1] * tFrac
            } else {
                guidedX
            }
            val anchorY = if (trailCount > 0) {
                trailY[idx0] * (1f - tFrac) + trailY[idx1] * tFrac
            } else {
                guidedY
            }

            val spread = (0.032f + frac * 0.16f) * s
            val spiralAngle = index * 0.37f + timeSec * 4.2f - frac * 6f
            outXyz[0] = bounds.clampPointX(anchorX + cos(spiralAngle) * spread)
            outXyz[1] = bounds.clampPointY(anchorY + sin(spiralAngle) * spread)
            outXyz[2] = sin(spiralAngle * 1.3f) * (0.06f + frac * 0.16f) * s
        }
    }

    private val builtInClosedFistSphere = object : GestureFormationBehavior {
        override val gestureId = HandGestureType.CLOSED_FIST.name
        override val displayName = HandGestureType.CLOSED_FIST.effectName

        override fun computeTargetPoint(
            index: Int,
            totalCount: Int,
            timeSec: Float,
            effectElapsedSec: Float,
            hand: HandTrackingState,
            bounds: ParticleInteractionBounds,
            trailX: FloatArray,
            trailY: FloatArray,
            trailCount: Int,
            outXyz: FloatArray
        ) {
            val s = bounds.safeSize
            val fi = index + 0.5f
            val phi = kotlin.math.acos(1f - 2f * fi / totalCount.coerceAtLeast(1))
            val theta = PI.toFloat() * (1f + sqrt(5f)) * fi + timeSec * 2.4f
            val shellLayer = 0.52f + 0.48f * (((index * 29) % 100) / 100f)
            val pulse = 1f + 0.08f * sin(timeSec * 5.2f)
            val r = 0.23f * s * shellLayer * pulse

            val anchorX = bounds.guideHandX(hand.handX)
            val anchorY = bounds.guideHandY(hand.handY)

            outXyz[0] = bounds.clampPointX(anchorX + r * sin(phi) * cos(theta))
            outXyz[1] = bounds.clampPointY(anchorY + r * sin(phi) * sin(theta))
            outXyz[2] = r * cos(phi)
        }
    }

    private val builtInRockSignSword = object : GestureFormationBehavior {
        override val gestureId = HandGestureType.ROCK_SIGN_SWORD.name
        override val displayName = HandGestureType.ROCK_SIGN_SWORD.effectName

        override fun computeTargetPoint(
            index: Int,
            totalCount: Int,
            timeSec: Float,
            effectElapsedSec: Float,
            hand: HandTrackingState,
            bounds: ParticleInteractionBounds,
            trailX: FloatArray,
            trailY: FloatArray,
            trailCount: Int,
            outXyz: FloatArray
        ) {
            val s = bounds.safeSize
            val dropCycle = (effectElapsedSec * 0.36f) % 1f
            // Keep sword travel strictly inside the centered interaction area's top-to-bottom span
            val travelSpan = bounds.halfHeight * 0.92f
            val swordCenterY = bounds.safeCenterY + travelSpan * (0.58f - dropCycle * 1.16f)
            val swordCenterX = bounds.guideHandX(hand.handX * 0.65f)

            val frac = index.toFloat() / totalCount.coerceAtLeast(1)
            val jitter = (((index * 53) % 100) / 100f - 0.5f)

            val localX: Float
            val localY: Float
            val localZ: Float

            when {
                // 0.00..0.64 -> Luminous tapered multicolor blade
                frac < 0.64f -> {
                    val b = frac / 0.64f
                    val bladeLength = 0.62f * s
                    val halfWidth = if (b > 0.78f) {
                        0.062f * s * (1f - (b - 0.78f) / 0.22f).coerceIn(0.04f, 1f)
                    } else {
                        0.062f * s * (1f - b * 0.14f)
                    }
                    val ridgeFocus = if (index % 3 == 0) 0.18f else 1f
                    localX = jitter * 2f * halfWidth * ridgeFocus
                    localY = 0.10f * s - b * bladeLength
                    localZ = (if (index % 2 == 0) 1f else -1f) * 0.025f * s * (1f - abs(jitter))
                }
                // 0.64..0.78 -> Winged crossguard
                frac < 0.78f -> {
                    val g = (frac - 0.64f) / 0.14f
                    val guardX = (g - 0.5f) * 0.36f * s
                    val curveLift = abs(g - 0.5f) * 0.065f * s
                    localX = guardX
                    localY = 0.115f * s + curveLift + jitter * 0.028f * s
                    localZ = jitter * 0.04f * s
                }
                // 0.78..0.89 -> Hilt grip & pommel orb
                frac < 0.89f -> {
                    val h = (frac - 0.78f) / 0.11f
                    localX = jitter * 0.038f * s
                    localY = 0.135f * s + h * 0.18f * s
                    localZ = sin(h * PI.toFloat()) * 0.024f * s
                }
                // 0.89..1.00 -> Glowing rainbow plasma ribbon trail rising cleanly above sword inside zone
                else -> {
                    val r = (frac - 0.89f) / 0.11f
                    val ribbonWave = sin(timeSec * 7f + r * 5f + index * 0.05f) * 0.09f * s
                    localX = ribbonWave + jitter * (0.08f + r * 0.16f) * s
                    localY = 0.18f * s + r * 0.36f * s
                    localZ = cos(timeSec * 5f + r * 4f) * 0.06f * s
                }
            }

            outXyz[0] = bounds.clampPointX(swordCenterX + localX)
            outXyz[1] = bounds.clampPointY(swordCenterY + localY)
            outXyz[2] = localZ
        }
    }

    private val builtInIdleOrbit = object : GestureFormationBehavior {
        override val gestureId = HandGestureType.IDLE_ORBIT.name
        override val displayName = HandGestureType.IDLE_ORBIT.effectName

        override fun computeTargetPoint(
            index: Int,
            totalCount: Int,
            timeSec: Float,
            effectElapsedSec: Float,
            hand: HandTrackingState,
            bounds: ParticleInteractionBounds,
            trailX: FloatArray,
            trailY: FloatArray,
            trailCount: Int,
            outXyz: FloatArray
        ) {
            val s = bounds.safeSize
            val frac = index.toFloat() / totalCount.coerceAtLeast(1)
            val angle = frac * (2f * PI.toFloat()) * 3f + timeSec * 0.35f
            val r = (0.20f + 0.34f * sin(frac * PI.toFloat())) * s
            outXyz[0] = bounds.clampPointX(bounds.safeCenterX + cos(angle) * r)
            outXyz[1] = bounds.clampPointY(bounds.safeCenterY + (frac - 0.5f) * 0.72f * s + sin(angle * 2f + timeSec) * 0.045f * s)
            outXyz[2] = sin(angle) * r
        }
    }

    fun registerFormation(gestureId: String, behavior: GestureFormationBehavior) {
        customFormations[gestureId] = behavior
    }

    fun resolveFormation(gesture: HandGestureType): GestureFormationBehavior {
        customFormations[gesture.name]?.let { return it }
        return when (gesture) {
            HandGestureType.OPEN_HAND -> builtInOpenHandRing
            HandGestureType.TWO_FINGER_PEACE -> builtInTwoFingerScatter
            HandGestureType.HAND_FOLLOW_TRAILS -> builtInHandTrails
            HandGestureType.CLOSED_FIST -> builtInClosedFistSphere
            HandGestureType.ROCK_SIGN_SWORD -> builtInRockSignSword
            HandGestureType.IDLE_ORBIT -> builtInIdleOrbit
        }
    }
}
