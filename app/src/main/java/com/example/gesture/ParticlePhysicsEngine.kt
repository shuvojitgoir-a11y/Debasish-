package com.example.gesture

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High-performance zero-allocation 3D physics & multicolor formation engine managing up to 5,000
 * ultra-fine glowing particles inside a bounded, centered interaction zone.
 */
class ParticlePhysicsEngine(
    val maxParticles: Int = MAX_PARTICLES
) {
    companion object {
        const val MAX_PARTICLES = 5000
        const val VERTEX_STRIDE = 8 // [x, y, z, size, r, g, b, alpha]
        private const val TRAIL_CAPACITY = 28
    }

    val posX = FloatArray(maxParticles)
    val posY = FloatArray(maxParticles)
    val posZ = FloatArray(maxParticles)
    private val velX = FloatArray(maxParticles)
    private val velY = FloatArray(maxParticles)
    private val velZ = FloatArray(maxParticles)

    // Smoothly interpolated per-particle RGB channels (prevents sudden/harsh color shifts)
    val curR = FloatArray(maxParticles)
    val curG = FloatArray(maxParticles)
    val curB = FloatArray(maxParticles)

    // Pre-allocated flat vertex buffer for OpenGL ES 2.0: [x, y, z, size, r, g, b, alpha] * maxParticles
    val glVertexData = FloatArray(maxParticles * VERTEX_STRIDE)
    val sizeScale = FloatArray(maxParticles)

    private val trailX = FloatArray(TRAIL_CAPACITY)
    private val trailY = FloatArray(TRAIL_CAPACITY)
    private var trailCount = 0
    private var lastTrailPushTimeSec = 0f

    private val targetScratch = FloatArray(3)
    private val rgbScratch = FloatArray(3)
    private var lastGesture: HandGestureType = HandGestureType.OPEN_HAND
    private var totalTimeSec = 0f
    private var effectElapsedSec = 0f

    @Volatile
    var colorConfig: ParticleColorConfig = ParticleColorConfig()

    // Adaptive FPS & thermal protection state
    @Volatile
    var performanceMode: ParticlePerformanceMode = ParticlePerformanceMode.ULTRA_5000
    var activeParticleCount: Int = maxParticles
        private set

    private var smoothedFps: Float = 60f
    private var smoothedFrameMs: Float = 16.6f
    private var lowFpsStreak: Int = 0
    private var highFpsStreak: Int = 0

    init {
        resetParticles()
    }

    fun resetParticles() {
        val bounds = colorConfig.bounds
        val s = bounds.safeSize
        val defaultHand = HandTrackingState(detectedGesture = HandGestureType.OPEN_HAND)
        for (i in 0 until maxParticles) {
            val angle = (i.toFloat() / maxParticles) * (2f * PI.toFloat())
            val r = (0.48f + ((i % 13) - 6) * 0.01f) * s
            posX[i] = bounds.clampPointX(bounds.safeCenterX + cos(angle) * r)
            posY[i] = bounds.clampPointY(bounds.safeCenterY + sin(angle) * r)
            posZ[i] = (((i * 31) % 100) / 100f - 0.5f) * 0.20f * s
            velX[i] = 0f
            velY[i] = 0f
            velZ[i] = 0f
            sizeScale[i] = 0.72f + ((i * 19) % 100) / 100f * 0.95f

            ParticleColorResolver.evaluateRgb(
                index = i,
                totalCount = maxParticles,
                timeSec = 0f,
                effectElapsedSec = 0f,
                hand = defaultHand,
                config = colorConfig,
                outRgb = rgbScratch
            )
            curR[i] = rgbScratch[0]
            curG[i] = rgbScratch[1]
            curB[i] = rgbScratch[2]
        }
        trailCount = 0
    }

    /**
     * Advances bounded 3D particle simulation and smooth multicolor transitions without heap allocations.
     */
    fun step(dtSec: Float, handState: HandTrackingState): ParticleTelemetry {
        val dt = dtSec.coerceIn(0.004f, 0.05f)
        totalTimeSec += dt

        val instFps = (1f / dt).coerceIn(1f, 120f)
        smoothedFps = smoothedFps * 0.90f + instFps * 0.10f
        smoothedFrameMs = smoothedFrameMs * 0.90f + (dt * 1000f) * 0.10f
        updateAdaptiveBudget()

        val activeBounds = colorConfig.bounds
        val activeConfig = colorConfig
        val activeGesture = handState.detectedGesture
        if (activeGesture != lastGesture) {
            val prevGesture = lastGesture
            lastGesture = activeGesture
            effectElapsedSec = 0f

            if (activeGesture == HandGestureType.TWO_FINGER_PEACE ||
                (prevGesture == HandGestureType.OPEN_HAND && activeGesture == HandGestureType.TWO_FINGER_PEACE)
            ) {
                applyShatterImpulse(
                    activeBounds.guideHandX(handState.handX),
                    activeBounds.guideHandY(handState.handY),
                    activeBounds.safeSize
                )
            }
        } else {
            effectElapsedSec += dt
        }

        // Record smoothed hand path clamped inside bounded interaction area
        if (totalTimeSec - lastTrailPushTimeSec >= 0.025f) {
            lastTrailPushTimeSec = totalTimeSec
            val shiftLimit = min(trailCount, TRAIL_CAPACITY - 1)
            for (k in shiftLimit downTo 1) {
                trailX[k] = trailX[k - 1]
                trailY[k] = trailY[k - 1]
            }
            trailX[0] = activeBounds.guideHandX(handState.handX)
            trailY[0] = activeBounds.guideHandY(handState.handY)
            if (trailCount < TRAIL_CAPACITY) trailCount++
        }

        val formation = GestureFormationRegistry.resolveFormation(activeGesture)
        val count = activeParticleCount.coerceIn(500, maxParticles)

        val stiffness = when (activeGesture) {
            HandGestureType.CLOSED_FIST -> 11.8f
            HandGestureType.ROCK_SIGN_SWORD -> 13.0f
            HandGestureType.HAND_FOLLOW_TRAILS -> 8.8f
            HandGestureType.TWO_FINGER_PEACE -> 5.2f
            HandGestureType.OPEN_HAND -> 7.8f
            HandGestureType.IDLE_ORBIT -> 5.8f
        }
        val damping = when (activeGesture) {
            HandGestureType.TWO_FINGER_PEACE -> 0.87f
            HandGestureType.ROCK_SIGN_SWORD -> 0.80f
            else -> 0.84f
        }

        val colorSmoothAlpha = (dt * 6.5f).coerceIn(0.06f, 1.0f)
        val speedMag = sqrt(handState.velocityX * handState.velocityX + handState.velocityY * handState.velocityY)

        val minX = activeBounds.safeCenterX - activeBounds.halfWidth
        val maxX = activeBounds.safeCenterX + activeBounds.halfWidth
        val minY = activeBounds.safeCenterY - activeBounds.halfHeight
        val maxY = activeBounds.safeCenterY + activeBounds.halfHeight

        for (i in 0 until count) {
            formation.computeTargetPoint(
                index = i,
                totalCount = count,
                timeSec = totalTimeSec,
                effectElapsedSec = effectElapsedSec,
                hand = handState,
                bounds = activeBounds,
                trailX = trailX,
                trailY = trailY,
                trailCount = trailCount,
                outXyz = targetScratch
            )

            val tx = targetScratch[0]
            val ty = targetScratch[1]
            val tz = targetScratch[2]

            var vx = (velX[i] + (tx - posX[i]) * stiffness * dt) * damping
            var vy = (velY[i] + (ty - posY[i]) * stiffness * dt) * damping
            var vz = (velZ[i] + (tz - posZ[i]) * stiffness * dt) * damping

            if (speedMag > 0.25f && activeGesture == HandGestureType.HAND_FOLLOW_TRAILS) {
                val lagFactor = (i.toFloat() / count) * 0.12f * activeBounds.safeSize
                vx += handState.velocityX * lagFactor * dt
                vy += handState.velocityY * lagFactor * dt
            }

            var px = posX[i] + vx
            var py = posY[i] + vy
            val pz = posZ[i] + vz

            // Gently bounce/guide particles back if they ever touch the boundary edge
            if (px < minX) {
                px = minX
                vx = kotlin.math.abs(vx) * 0.35f
            } else if (px > maxX) {
                px = maxX
                vx = -kotlin.math.abs(vx) * 0.35f
            }
            if (py < minY) {
                py = minY
                vy = kotlin.math.abs(vy) * 0.35f
            } else if (py > maxY) {
                py = maxY
                vy = -kotlin.math.abs(vy) * 0.35f
            }

            velX[i] = vx
            velY[i] = vy
            velZ[i] = vz
            posX[i] = px
            posY[i] = py
            posZ[i] = pz

            // Evaluate smooth dynamic multicolor RGB
            ParticleColorResolver.evaluateRgb(
                index = i,
                totalCount = count,
                timeSec = totalTimeSec,
                effectElapsedSec = effectElapsedSec,
                hand = handState,
                config = activeConfig,
                outRgb = rgbScratch
            )
            val r = curR[i] + (rgbScratch[0] - curR[i]) * colorSmoothAlpha
            val g = curG[i] + (rgbScratch[1] - curG[i]) * colorSmoothAlpha
            val b = curB[i] + (rgbScratch[2] - curB[i]) * colorSmoothAlpha
            curR[i] = r
            curG[i] = g
            curB[i] = b

            // Write OpenGL vertex record: [x, y, z, size, r, g, b, alpha]
            val base = i * VERTEX_STRIDE
            glVertexData[base] = px
            glVertexData[base + 1] = py
            glVertexData[base + 2] = pz
            glVertexData[base + 3] = sizeScale[i]
            glVertexData[base + 4] = r
            glVertexData[base + 5] = g
            glVertexData[base + 6] = b
            glVertexData[base + 7] = 0.68f + 0.32f * sin(totalTimeSec * 4.5f + i * 0.19f)
        }

        val swordProgress = if (activeGesture == HandGestureType.ROCK_SIGN_SWORD) {
            (effectElapsedSec * 0.36f) % 1f
        } else {
            0f
        }

        return ParticleTelemetry(
            activeParticleCount = count,
            maxParticleCount = maxParticles,
            currentFps = smoothedFps,
            frameTimeMs = smoothedFrameMs,
            activeGesture = activeGesture,
            activeFormationName = formation.displayName,
            swordFallProgress = swordProgress,
            handSpeed = speedMag,
            activeColorHueShift = if (activeConfig.autoColorCycling) (totalTimeSec * 0.24f) % 1f else 0f
        )
    }

    private fun applyShatterImpulse(originX: Float, originY: Float, sizeScale: Float) {
        val scale = sizeScale.coerceIn(0.35f, 0.85f)
        for (i in 0 until maxParticles) {
            val dx = posX[i] - originX
            val dy = posY[i] - originY
            val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(0.06f)
            val kick = (0.024f + ((i * 23) % 100) / 100f * 0.036f) * scale
            velX[i] += (dx / dist) * kick
            velY[i] += (dy / dist) * kick
            velZ[i] += (((i * 47) % 100) / 100f - 0.5f) * 0.045f * scale
        }
    }

    private fun updateAdaptiveBudget() {
        if (!performanceMode.adaptive) {
            activeParticleCount = performanceMode.targetParticles.coerceIn(500, maxParticles)
            return
        }
        if (smoothedFps < 36f) {
            lowFpsStreak++
            highFpsStreak = 0
            if (lowFpsStreak >= 20) {
                activeParticleCount = (activeParticleCount - 600).coerceAtLeast(2200)
                lowFpsStreak = 0
            }
        } else if (smoothedFps >= 52f && activeParticleCount < maxParticles) {
            highFpsStreak++
            lowFpsStreak = 0
            if (highFpsStreak >= 45) {
                activeParticleCount = (activeParticleCount + 500).coerceAtMost(maxParticles)
                highFpsStreak = 0
            }
        } else {
            lowFpsStreak = 0
            highFpsStreak = 0
        }
    }

    fun getParticleDistanceFromOriginMean(): Float {
        val cx = colorConfig.bounds.safeCenterX
        val cy = colorConfig.bounds.safeCenterY
        var sum = 0f
        val count = activeParticleCount.coerceAtLeast(1)
        val step = 10
        var samples = 0
        var i = 0
        while (i < count) {
            val dx = posX[i] - cx
            val dy = posY[i] - cy
            val dz = posZ[i]
            sum += sqrt(dx * dx + dy * dy + dz * dz)
            samples++
            i += step
        }
        return if (samples > 0) sum / samples else 0f
    }
}
