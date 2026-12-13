package com.example.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.SweepGradient
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure transparent fingerprint overlay renderer.
 *
 * Strictly separate from DgAiWallpaperRenderer: draws ONLY the animated floating fingerprint
 * emblem (holographic aura, dynamic biometric ridges, orbiting particles & scan shimmer) on top
 * of the active DG AI animated wallpaper canvas, never merging into the wallpaper background.
 */
class FingerprintRenderer {

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val ridgeGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val ridgeCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val holoScanPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }

    private val tempPath = Path()
    private val gradientMatrix = Matrix()

    private data class OrbitParticle(
        val originAngle: Float,
        val ridgeNorm: Float,
        val orbitSpeed: Float,
        val baseSize: Float,
        val phase: Float
    )

    private val orbitParticles = List(52) { i ->
        OrbitParticle(
            originAngle = (i.toFloat() / 52f) * (2f * PI.toFloat()),
            ridgeNorm = 0.16f + (i % 14) / 14f * 0.84f,
            orbitSpeed = 0.35f + (i % 7) * 0.11f,
            baseSize = 1.6f + (i % 4) * 0.65f,
            phase = i * 0.41f
        )
    }

    fun render(
        canvas: Canvas,
        width: Float,
        height: Float,
        density: Float,
        config: FingerprintWallpaperConfig,
        timeSec: Float,
        fromPattern: FingerprintPatternSpec,
        toPattern: FingerprintPatternSpec,
        morphProgress: Float,
        batterySaver: Boolean = false
    ) {
        if (width <= 2f || height <= 2f || !config.showFingerprintOverlay) return

        val effectiveTime = if (config.fingerprintAnimationEnabled) timeSec else 0f
        val centerX = width * 0.5f
        val centerY = height * config.fingerprintVerticalPosition.coerceIn(0.25f, 0.85f)
        val baseRadius = (min(width, height) * 0.155f * config.fingerprintSizeScale.coerceIn(0.6f, 1.4f))

        // 1. Compute interpolated pattern parameters (supports smooth morphing across 120 designs)
        val tMorph = morphProgress.coerceIn(0f, 1f)
        val rawRidgeCount = lerp(fromPattern.ridgeCount.toFloat(), toPattern.ridgeCount.toFloat(), tMorph).toInt().coerceIn(10, 26)
        val ridgeCount = if (batterySaver) (rawRidgeCount * 0.72f).toInt().coerceIn(8, 18) else rawRidgeCount
        val symFold = lerp(fromPattern.symmetryFold.toFloat(), toPattern.symmetryFold.toFloat(), tMorph)
        val twist = lerp(fromPattern.whorlTwist, toPattern.whorlTwist, tMorph)
        val freqA = lerp(fromPattern.harmonicFreqA, toPattern.harmonicFreqA, tMorph)
        val freqB = lerp(fromPattern.harmonicFreqB, toPattern.harmonicFreqB, tMorph)
        val breakDensity = lerp(fromPattern.ridgeBreakDensity, toPattern.ridgeBreakDensity, tMorph)
        val eccentricity = lerp(fromPattern.eccentricity, toPattern.eccentricity, tMorph)

        // 2. Continuous rhythmic cycle: assemble -> flow/breathe -> separate/dissolve -> reform
        val animActive = config.fingerprintAnimationEnabled
        val cyclePhase = if (animActive) (effectiveTime * 0.22f) % 1f else 0.35f
        val breathScale = if (animActive) 1f + 0.055f * sin(effectiveTime * 2.1f) else 1f
        val assembleAmount = if (!animActive) 0f else when {
            tMorph < 0.28f -> (1f - tMorph / 0.28f) * 0.65f
            cyclePhase < 0.14f -> (1f - cyclePhase / 0.14f) * 0.55f
            else -> 0f
        }
        val dissolveOpenAmount = if (!animActive) 0f else when {
            tMorph in 0.72f..0.98f -> sin(((tMorph - 0.72f) / 0.26f) * PI.toFloat()) * 0.7f
            cyclePhase in 0.78f..0.92f -> sin(((cyclePhase - 0.78f) / 0.14f) * PI.toFloat()) * 0.5f
            else -> 0f
        }

        // Primary & Secondary dynamic colors
        val primaryColor = resolveColor(config, effectiveTime, 0f)
        val secondaryColor = resolveColor(config, effectiveTime, 0.5f)
        val accentColor = resolveColor(config, effectiveTime, 0.85f)

        // 3. Outer holographic halo aura strictly around fingerprint overlay (transparent outside)
        drawHolographicAura(
            canvas = canvas,
            cx = centerX,
            cy = centerY,
            radius = baseRadius * breathScale,
            density = density,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            timeSec = effectiveTime,
            haloStyle = toPattern.haloRingStyle
        )

        // 4. Draw dynamic biometric ridges (morphing, flowing, rotating, separating/reforming)
        val rotationOffset = if (animActive) effectiveTime * 0.22f else 0f
        val sweepShader = SweepGradient(
            centerX,
            centerY,
            intArrayOf(primaryColor, secondaryColor, accentColor, primaryColor),
            floatArrayOf(0f, 0.33f, 0.66f, 1f)
        )
        gradientMatrix.setRotate(effectiveTime * 28f, centerX, centerY)
        sweepShader.setLocalMatrix(gradientMatrix)

        val steps = if (batterySaver) 34 else 52
        for (rIdx in 0 until ridgeCount) {
            val norm = (rIdx + 1).toFloat() / ridgeCount.toFloat()
            val radiusFactor = norm * breathScale * (1f + dissolveOpenAmount * 0.34f * norm)
            val rx = baseRadius * radiusFactor
            val ry = rx * eccentricity

            val segCount = 2 + (rIdx % 3)
            val flowShift = if (animActive) effectiveTime * (0.45f + (rIdx % 4) * 0.12f) * (if (rIdx % 2 == 0) 1f else -1f) else 0f
            val alphaFactor = ((1f - dissolveOpenAmount * 0.52f) * (0.55f + 0.45f * sin(norm * PI.toFloat()))).coerceIn(0.18f, 1f)

            val ridgeColor = resolveColor(config, effectiveTime, norm)
            ridgeGlowPaint.color = withAlpha(ridgeColor, (alphaFactor * 0.32f))
            ridgeGlowPaint.strokeWidth = (3.8f - norm * 1.1f) * density

            ridgeCorePaint.shader = if (config.colorEffectMode == ColorEffectMode.SINGLE_COLOR) {
                null
            } else {
                sweepShader
            }
            ridgeCorePaint.color = ridgeColor
            ridgeCorePaint.alpha = (alphaFactor * 245).toInt().coerceIn(30, 255)
            ridgeCorePaint.strokeWidth = (1.55f - norm * 0.35f) * density

            val arcGap = breakDensity * 0.42f
            for (seg in 0 until segCount) {
                val startTheta = (seg.toFloat() / segCount) * (2f * PI.toFloat()) + flowShift + rIdx * 0.37f
                val spanTheta = (2f * PI.toFloat() / segCount) * (1f - arcGap)

                tempPath.reset()
                var started = false
                for (s in 0..steps) {
                    val frac = s.toFloat() / steps.toFloat()
                    val theta = startTheta + frac * spanTheta

                    val mandalaWave = sin(theta * symFold + effectiveTime * 0.9f) * (0.06f * (1f - norm * 0.3f))
                    val harmonicWave = cos(theta * freqA - rIdx * 0.5f + effectiveTime) * 0.035f +
                        sin(theta * freqB + twist) * 0.028f
                    val swirlTheta = theta + rotationOffset * (0.35f + (1f - norm) * 0.65f) + twist * norm * 0.45f

                    val radialDisp = (1f + mandalaWave + harmonicWave)
                    var px = centerX + rx * radialDisp * cos(swirlTheta)
                    var py = centerY + ry * radialDisp * sin(swirlTheta)

                    if (assembleAmount > 0.01f) {
                        val scatterDir = swirlTheta + rIdx * 0.8f
                        px += cos(scatterDir) * baseRadius * assembleAmount * 1.4f
                        py += sin(scatterDir) * baseRadius * assembleAmount * 1.4f
                    }

                    if (!started) {
                        tempPath.moveTo(px, py)
                        started = true
                    } else {
                        tempPath.lineTo(px, py)
                    }
                }
                if (!batterySaver) {
                    canvas.drawPath(tempPath, ridgeGlowPaint)
                }
                canvas.drawPath(tempPath, ridgeCorePaint)
            }
        }
        ridgeCorePaint.shader = null

        // 5. Synchronized glowing particles (reduced count in battery saver)
        drawParticlesAndTrails(
            canvas = canvas,
            cx = centerX,
            cy = centerY,
            baseRadius = baseRadius * breathScale,
            eccentricity = eccentricity,
            density = density,
            config = config,
            timeSec = effectiveTime,
            assembleAmount = assembleAmount,
            dissolveAmount = dissolveOpenAmount,
            orbitStyle = toPattern.particleOrbitStyle,
            batterySaver = batterySaver
        )

        // 6. Holographic scan shimmer wave passing cleanly through fingerprint
        if (animActive) {
            val scanCycle = (effectiveTime * 0.55f) % 1f
            val scanY = centerY + (scanCycle * 2f - 1f) * (baseRadius * eccentricity * 0.95f)
            val widthAtY = sqrt((1f - ((scanCycle * 2f - 1f) * (scanCycle * 2f - 1f))).coerceAtLeast(0.05f)) * baseRadius * 0.9f
            holoScanPaint.strokeWidth = 1.6f * density
            holoScanPaint.color = withAlpha(secondaryColor, 0.55f * (1f - kotlin.math.abs(scanCycle * 2f - 1f)))
            canvas.drawLine(centerX - widthAtY, scanY, centerX + widthAtY, scanY, holoScanPaint)
        }
    }

    private fun drawHolographicAura(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        density: Float,
        primaryColor: Int,
        secondaryColor: Int,
        timeSec: Float,
        haloStyle: Int
    ) {
        val orbR = radius * 1.18f
        glowPaint.shader = RadialGradient(
            cx,
            cy,
            radius * 1.72f,
            intArrayOf(
                withAlpha(primaryColor, 0.24f),
                withAlpha(secondaryColor, 0.11f),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, radius * 1.72f, glowPaint)
        glowPaint.shader = null

        // Crisp spherical holographic containment rim around the separate fingerprint
        holoScanPaint.strokeWidth = 3.2f * density
        holoScanPaint.color = withAlpha(primaryColor, 0.42f)
        canvas.drawCircle(cx, cy, orbR, holoScanPaint)

        holoScanPaint.strokeWidth = 1.6f * density
        holoScanPaint.color = Color.argb(225, 195, 245, 255)
        canvas.drawCircle(cx, cy, orbR, holoScanPaint)

        // Two tilted intersecting luminous orbital energy rings around the orb
        val tiltAngles = listOf(-26f, 28f)
        for (idx in tiltAngles.indices) {
            val tilt = tiltAngles[idx] + if (idx == 0) sin(timeSec * 0.45f) * 4f else -sin(timeSec * 0.45f) * 4f
            val rx = orbR * (1.42f + (haloStyle % 2) * 0.08f)
            val ry = orbR * 0.44f
            val ringColor = if (idx == 0) primaryColor else secondaryColor

            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(tilt)

            holoScanPaint.strokeWidth = 2.8f * density
            holoScanPaint.color = withAlpha(ringColor, 0.30f)
            canvas.drawOval(-rx, -ry, rx, ry, holoScanPaint)

            holoScanPaint.strokeWidth = 1.25f * density
            holoScanPaint.color = withAlpha(ringColor, 0.78f)
            canvas.drawOval(-rx, -ry, rx, ry, holoScanPaint)

            val sparkTheta = timeSec * (1.35f + idx * 0.4f) * (if (idx == 0) 1f else -1f)
            particlePaint.color = Color.WHITE
            canvas.drawCircle(rx * cos(sparkTheta), ry * sin(sparkTheta), 2.1f * density, particlePaint)
            canvas.restore()
        }
    }

    private fun drawParticlesAndTrails(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        baseRadius: Float,
        eccentricity: Float,
        density: Float,
        config: FingerprintWallpaperConfig,
        timeSec: Float,
        assembleAmount: Float,
        dissolveAmount: Float,
        orbitStyle: Int,
        batterySaver: Boolean
    ) {
        val step = if (batterySaver) 2 else 1
        for (i in orbitParticles.indices step step) {
            val p = orbitParticles[i]
            val angle = p.originAngle + timeSec * p.orbitSpeed * (if (orbitStyle % 2 == 0) 1f else -1f)
            val expansion = 1f + assembleAmount * 1.65f + dissolveAmount * 0.72f
            val radial = baseRadius * p.ridgeNorm * expansion
            val px = cx + radial * cos(angle)
            val py = cy + radial * eccentricity * sin(angle)

            val pColor = resolveColor(config, timeSec, p.ridgeNorm + (angle / (2f * PI.toFloat())))
            val shimmer = 0.45f + 0.55f * (0.5f + 0.5f * sin(timeSec * 3.1f + p.phase))

            if (!batterySaver) {
                val trailAngle = angle - 0.16f * (if (orbitStyle % 2 == 0) 1f else -1f)
                val tx = cx + radial * cos(trailAngle)
                val ty = cy + radial * eccentricity * sin(trailAngle)
                trailPaint.strokeWidth = p.baseSize * 0.7f * density
                trailPaint.color = withAlpha(pColor, shimmer * 0.38f)
                canvas.drawLine(tx, ty, px, py, trailPaint)
            }

            particlePaint.color = withAlpha(pColor, shimmer * 0.28f)
            canvas.drawCircle(px, py, p.baseSize * 2.1f * density, particlePaint)
            particlePaint.color = withAlpha(pColor, shimmer)
            canvas.drawCircle(px, py, p.baseSize * density, particlePaint)
        }
    }

    fun resolveColor(config: FingerprintWallpaperConfig, timeSec: Float, offsetFrac: Float): Int {
        val h1 = config.fingerprintHue.coerceIn(0f, 360f)
        val h2 = config.fingerprintSecondaryHue.coerceIn(0f, 360f)
        val f = ((offsetFrac % 1f) + 1f) % 1f

        val hue = when (config.colorEffectMode) {
            ColorEffectMode.SINGLE_COLOR -> h1
            ColorEffectMode.DUAL_COLOR -> if (f < 0.5f) h1 else h2
            ColorEffectMode.GRADIENT -> lerpHue(h1, h2, f)
            ColorEffectMode.RAINBOW_MULTICOLOR -> ((timeSec * 42f + f * 360f) % 360f + 360f) % 360f
            ColorEffectMode.SPECTRUM_COMBINATION -> {
                val fused = lerpHue(h1, config.backgroundHue, 0.32f * sin(f * PI.toFloat()))
                ((fused + timeSec * 16f + f * 90f) % 360f + 360f) % 360f
            }
        }
        return Color.HSVToColor(255, floatArrayOf(hue, 0.90f, 1.0f))
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun lerpHue(a: Float, b: Float, t: Float): Float {
        var diff = b - a
        while (diff > 180f) diff -= 360f
        while (diff < -180f) diff += 360f
        return ((a + diff * t) % 360f + 360f) % 360f
    }

    private fun withAlpha(color: Int, alphaFrac: Float): Int {
        val a = (alphaFrac.coerceIn(0f, 1f) * 255f).toInt()
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }
}
