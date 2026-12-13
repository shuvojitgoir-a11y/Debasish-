package com.example.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import com.example.R
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Pure futuristic DG AI animated wallpaper renderer inspired by cosmic neon cyber fantasy:
 * - Deep starry night cosmos with family-specific dynamic atmosphere across 120 unique designs
 * - Sweeping dual-side blue, magenta & golden silk light ribbons
 * - Animated fluttering neon butterflies
 * - Holographic multi-ring projection pedestal above a shimmering reflective water lake
 * - Royal Golden Crown + Orbital Halo "DG AI" branding + "One App. One Aarti. / Endless Possibilities."
 *
 * Strictly decoupled from the fingerprint layer: NEVER renders fingerprint ridges here.
 */
class DgAiWallpaperRenderer {

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val badgeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dgWordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val aiWordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val taglineWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
    }
    private val taglineGoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val bottomBadgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    private val tempPath = Path()
    private val ribbonPath = Path()
    private val wingPath = Path()
    private val crownPath = Path()
    private val badgePath = Path()

    private val camera3d = Camera()
    private val matrix3d = Matrix()
    private val sceneBitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private var cachedRawSceneBitmap: Bitmap? = null
    private var cachedSceneDecodeAttempted = false
    private var cachedScaledSceneBitmap: Bitmap? = null
    private var cachedSceneW = -1
    private var cachedSceneH = -1

    private var cachedWidth = -1
    private var cachedHeight = -1
    private var cachedPrimaryHue = -1f
    private var cachedSecondaryHue = -1f
    private var cachedBgOverrideHue = -1f
    private var cachedBgShader: LinearGradient? = null

    private data class Orbit3DMote(
        val radiusFrac: Float,
        val angleOffset: Float,
        val speedFactor: Float,
        val verticalAmplitude: Float,
        val sizeDp: Float,
        val colorSlot: Int
    )

    private val orbit3DMotes = List(28) { i ->
        Orbit3DMote(
            radiusFrac = 0.28f + (i % 7) * 0.085f,
            angleOffset = (i.toFloat() / 28f) * (2f * PI.toFloat()),
            speedFactor = 0.72f + (i % 5) * 0.14f,
            verticalAmplitude = 0.08f + (i % 6) * 0.055f,
            sizeDp = 2.0f + (i % 4) * 1.15f,
            colorSlot = i % 4
        )
    }

    private val sortedOrbitIndices = IntArray(orbit3DMotes.size) { it }
    private val orbitProjX = FloatArray(orbit3DMotes.size)
    private val orbitProjY = FloatArray(orbit3DMotes.size)
    private val orbitProjZ = FloatArray(orbit3DMotes.size)
    private val orbitProjScale = FloatArray(orbit3DMotes.size)

    private data class StarMote(
        val normX: Float,
        val normY: Float,
        val scale: Float,
        val speed: Float,
        val phase: Float,
        val isSparkleStar: Boolean
    )

    private val starMotes = List(54) { i ->
        StarMote(
            normX = ((i * 67 + 19) % 100) / 100f,
            normY = ((i * 43 + 11) % 72) / 100f,
            scale = 0.65f + (i % 4) * 0.38f,
            speed = 0.35f + (i % 6) * 0.15f,
            phase = i * 0.61f,
            isSparkleStar = i % 7 == 0
        )
    }

    private data class ButterflySpec(
        val baseXFrac: Float,
        val baseYFrac: Float,
        val scale: Float,
        val flapSpeed: Float,
        val tiltDeg: Float,
        val phase: Float,
        val hueShift: Float
    )

    private val butterflies = listOf(
        ButterflySpec(baseXFrac = 0.84f, baseYFrac = 0.30f, scale = 1.05f, flapSpeed = 5.4f, tiltDeg = -22f, phase = 0.2f, hueShift = 0f),
        ButterflySpec(baseXFrac = 0.14f, baseYFrac = 0.39f, scale = 0.78f, flapSpeed = 6.2f, tiltDeg = 24f, phase = 1.7f, hueShift = 45f),
        ButterflySpec(baseXFrac = 0.12f, baseYFrac = 0.62f, scale = 1.02f, flapSpeed = 4.9f, tiltDeg = 18f, phase = 3.1f, hueShift = -35f),
        ButterflySpec(baseXFrac = 0.84f, baseYFrac = 0.46f, scale = 0.62f, flapSpeed = 6.8f, tiltDeg = -28f, phase = 4.4f, hueShift = 20f)
    )

    fun render(
        canvas: Canvas,
        width: Float,
        height: Float,
        density: Float,
        wallpaper: DgAiWallpaperSpec,
        config: FingerprintWallpaperConfig,
        timeSec: Float,
        transitionProgress: Float,
        batterySaver: Boolean,
        context: Context? = null,
        parallaxXOffset: Float = 0.5f
    ) {
        if (width <= 2f || height <= 2f) return

        val t = timeSec * wallpaper.motionSpeed
        val isCompact = height < width * 1.15f
        val effectivePrimaryHue = ((wallpaper.primaryHue + (config.backgroundHue - 272f) * 0.28f) % 360f + 360f) % 360f
        val effectiveSecondaryHue = ((wallpaper.secondaryHue + (config.backgroundHue - 272f) * 0.22f) % 360f + 360f) % 360f
        val effectiveAccentHue = wallpaper.accentHue

        val neonCyan = Color.HSVToColor(255, floatArrayOf(196f, 0.92f, 1.0f))
        val neonViolet = Color.HSVToColor(255, floatArrayOf(effectivePrimaryHue, 0.90f, 1.0f))
        val neonMagenta = Color.HSVToColor(255, floatArrayOf(effectiveSecondaryHue, 0.92f, 1.0f))
        val neonGold = Color.HSVToColor(255, floatArrayOf(38f, 0.92f, 1.0f))
        val accentGlow = Color.HSVToColor(255, floatArrayOf(effectiveAccentHue, 0.88f, 1.0f))

        if (config.wallpaper3DSceneEnabled) {
            render3DBedroomWallpaper(
                canvas = canvas,
                width = width,
                height = height,
                density = density,
                wallpaper = wallpaper,
                config = config,
                t = t,
                cyanColor = neonCyan,
                violetColor = neonViolet,
                magentaColor = neonMagenta,
                goldColor = neonGold,
                batterySaver = batterySaver,
                context = context,
                parallaxXOffset = parallaxXOffset
            )
        } else {
            // 1. Deep starry night cosmos backdrop
            drawDeepCosmosGradient(canvas, width, height, effectivePrimaryHue, effectiveSecondaryHue, config.backgroundHue)

            // 2. Shimmering starfield & cosmic sparkles
            drawCosmicStars(
                canvas = canvas,
                width = width,
                height = height,
                density = density,
                wallpaper = wallpaper,
                t = t,
                cyanColor = neonCyan,
                violetColor = neonViolet,
                magentaColor = neonMagenta,
                batterySaver = batterySaver
            )

            // 3. Family-specific atmospheric layer (keeps all 120 wallpapers visibly unique!)
            val waterHorizonY = height * (if (isCompact) 0.77f else 0.725f)
            when (wallpaper.family) {
                WallpaperStyleFamily.COSMIC_NEON_BLOSSOM -> {
                    drawAtmosphereMoonGlow(canvas, width * 0.5f, height * 0.34f, min(width, height) * 0.22f * wallpaper.moonScale, neonMagenta, neonViolet, t)
                }
                WallpaperStyleFamily.CYBER_HORIZON_GRID -> {
                    drawCyberHorizonLines(canvas, width, height, waterHorizonY, t, neonCyan, neonViolet, density, batterySaver)
                }
                WallpaperStyleFamily.QUANTUM_AURORA_WAVES -> {
                    drawUpperAuroraVeil(canvas, width, height, t, wallpaper.waveFreq, neonCyan, neonMagenta, density, batterySaver)
                }
                WallpaperStyleFamily.HOLOGRAPHIC_NEURAL_CORE -> {
                    drawCentralHoloRingBackplate(canvas, width * 0.5f, height * 0.50f, min(width, height) * 0.28f, t, neonCyan, neonGold, density, batterySaver)
                }
                WallpaperStyleFamily.PRISM_BEAM_MATRIX -> {
                    drawPrismLightShafts(canvas, width, height, wallpaper.beamCount, t, neonCyan, neonMagenta, density, batterySaver)
                }
                WallpaperStyleFamily.GALAXY_HYPER_ORBIT -> {
                    drawCentralHoloRingBackplate(canvas, width * 0.5f, height * 0.48f, min(width, height) * 0.33f, t * 1.15f, neonViolet, accentGlow, density, batterySaver)
                }
            }

            // 4. Calm reflective water horizon & glowing holographic projection pedestal + upward beams
            drawReflectiveWaterAndPedestal(
                canvas = canvas,
                width = width,
                height = height,
                horizonY = waterHorizonY,
                density = density,
                t = t,
                cyanColor = neonCyan,
                magentaColor = neonMagenta,
                goldColor = neonGold,
                batterySaver = batterySaver
            )

            // 5. Sweeping luminous side silk ribbons (cobalt-cyan, violet-magenta & warm gold)
            drawSideSilkRibbons(
                canvas = canvas,
                width = width,
                height = height,
                density = density,
                t = t,
                cyanColor = neonCyan,
                violetColor = neonViolet,
                magentaColor = neonMagenta,
                goldColor = neonGold,
                batterySaver = batterySaver
            )

            // 6. Animated glowing neon butterflies gently flapping across the sky
            drawNeonButterflies(
                canvas = canvas,
                width = width,
                height = height,
                density = density,
                t = t,
                primaryHue = effectivePrimaryHue,
                cyanColor = neonCyan,
                magentaColor = neonMagenta,
                batterySaver = batterySaver
            )

            // 7. Continuous 360-degree 3D orbital depth halo when enabled
            if (config.wallpaper3DRotationEnabled) {
                draw3DOrbitalLayer(
                    canvas = canvas,
                    width = width,
                    height = height,
                    density = density,
                    t = t,
                    cyanColor = neonCyan,
                    violetColor = neonViolet,
                    magentaColor = neonMagenta,
                    goldColor = neonGold,
                    batterySaver = batterySaver,
                    frontPass = true
                )
            }

            // 8. Royal Golden Crown + Orbital "DG AI" Branding + Bottom Badge
            if (config.showDgAiBranding) {
                drawRoyalDgAiBranding(
                    canvas = canvas,
                    width = width,
                    height = height,
                    density = density,
                    isCompact = isCompact,
                    t = t,
                    cyanColor = neonCyan,
                    goldColor = neonGold,
                    magentaColor = neonMagenta,
                    batterySaver = batterySaver
                )
            }
        }

        // Smooth holographic sweep when rotating wallpapers automatically (every 1-2 min)
        val p = transitionProgress.coerceIn(0f, 1f)
        if (p in 0.01f..0.98f) {
            val sweepY = height * p
            linePaint.strokeWidth = 3.0f * density
            linePaint.color = withAlpha(neonCyan, (1f - p) * 0.78f)
            canvas.drawLine(0f, sweepY, width, sweepY, linePaint)
            glowPaint.shader = LinearGradient(
                0f, sweepY - 42f * density, 0f, sweepY + 42f * density,
                intArrayOf(Color.TRANSPARENT, withAlpha(neonMagenta, (1f - p) * 0.28f), Color.TRANSPARENT),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, sweepY - 42f * density, width, sweepY + 42f * density, glowPaint)
            glowPaint.shader = null
        }
    }

    /**
     * Renders the clean neon bedroom 3D Live Wallpaper preserving the cozy smiling background girl,
     * with real android.graphics.Camera 3D parallax tilt, launcher swipe depth shift, neon aura
     * breathing, and continuous 360-degree 3D orbiting light rings & holographic particles.
     */
    private fun render3DBedroomWallpaper(
        canvas: Canvas,
        width: Float,
        height: Float,
        density: Float,
        wallpaper: DgAiWallpaperSpec,
        config: FingerprintWallpaperConfig,
        t: Float,
        cyanColor: Int,
        violetColor: Int,
        magentaColor: Int,
        goldColor: Int,
        batterySaver: Boolean,
        context: Context?,
        parallaxXOffset: Float
    ) {
        drawDeepCosmosGradient(canvas, width, height, wallpaper.primaryHue, wallpaper.secondaryHue, config.backgroundHue)

        val sceneBmp = getScaledSceneBitmap(context, width.toInt(), height.toInt())
        val rotActive = config.wallpaper3DRotationEnabled
        val orbitAngle = if (rotActive) t * 0.72f else 0f
        val swipeShift = (parallaxXOffset.coerceIn(0f, 1f) - 0.5f)

        if (sceneBmp != null) {
            val bmpW = sceneBmp.width.toFloat()
            val bmpH = sceneBmp.height.toFloat()
            val cx = width * 0.5f
            val cy = height * 0.5f

            // Continuous 360-degree orbital camera motion keeping subject crisp and edge-covered
            val orbitX = if (rotActive) cos(orbitAngle) * width * 0.022f else 0f
            val orbitY = if (rotActive) sin(orbitAngle) * height * 0.016f else 0f
            val swipePanX = -swipeShift * width * 0.045f
            val yawDeg = if (rotActive) cos(orbitAngle) * 7.5f + swipeShift * 5.0f else swipeShift * 4.0f
            val pitchDeg = if (rotActive) sin(orbitAngle) * 4.8f else 0f
            val rollDeg = if (rotActive) sin(orbitAngle * 0.5f) * 1.4f else 0f
            val depthZ = if (rotActive) -12f * cos(orbitAngle * 0.8f) else 0f

            matrix3d.reset()
            camera3d.save()
            try {
                camera3d.setLocation(0f, 0f, -14f)
                camera3d.translate(orbitX + swipePanX, orbitY, depthZ)
                camera3d.rotateY(yawDeg)
                camera3d.rotateX(pitchDeg)
                camera3d.rotateZ(rollDeg)
                camera3d.getMatrix(matrix3d)
            } finally {
                camera3d.restore()
            }

            // Center transform around canvas center and align overscanned bitmap cleanly
            val scaleAdjust = 1.02f + (if (rotActive) 0.018f * (0.5f + 0.5f * sin(orbitAngle)) else 0f)
            matrix3d.preScale(scaleAdjust, scaleAdjust)
            matrix3d.preTranslate(-bmpW * 0.5f, -bmpH * 0.5f)
            matrix3d.postTranslate(cx, cy)

            canvas.drawBitmap(sceneBmp, matrix3d, sceneBitmapPaint)
        } else {
            // Headless unit test or missing context fallback: rich cosmic stars
            drawCosmicStars(
                canvas = canvas,
                width = width,
                height = height,
                density = density,
                wallpaper = wallpaper,
                t = t,
                cyanColor = cyanColor,
                violetColor = violetColor,
                magentaColor = magentaColor,
                batterySaver = batterySaver
            )
        }

        // Subtle atmospheric neon rim & ceiling fairy-light shimmer framing the scene
        val pulseAlpha = 0.08f + 0.05f * sin(t * 1.6f)
        glowPaint.shader = RadialGradient(
            width * 0.5f,
            height * 0.22f,
            min(width, height) * 0.65f,
            intArrayOf(
                withAlpha(magentaColor, pulseAlpha * 1.15f),
                withAlpha(cyanColor, pulseAlpha * 0.6f),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(width * 0.5f, height * 0.22f, min(width, height) * 0.65f, glowPaint)
        glowPaint.shader = null

        // Continuous 360-degree 3D rotating orbital light rings & depth-sorted particles
        if (rotActive) {
            draw3DOrbitalLayer(
                canvas = canvas,
                width = width,
                height = height,
                density = density,
                t = t,
                cyanColor = cyanColor,
                violetColor = violetColor,
                magentaColor = magentaColor,
                goldColor = goldColor,
                batterySaver = batterySaver,
                frontPass = true
            )
        }
    }

    /**
     * Draws true 360-degree continuously rotating 3D orbital holographic rings and depth-sorted
     * luminous particles around the perimeter/depth plane using full trigonometric 3D rotation.
     */
    private fun draw3DOrbitalLayer(
        canvas: Canvas,
        width: Float,
        height: Float,
        density: Float,
        t: Float,
        cyanColor: Int,
        violetColor: Int,
        magentaColor: Int,
        goldColor: Int,
        batterySaver: Boolean,
        frontPass: Boolean
    ) {
        val cx = width * 0.5f
        val cy = height * 0.48f
        val minDim = min(width, height)
        val rotAngleDeg = (t * 28f) % 360f
        val rotRad = Math.toRadians(rotAngleDeg.toDouble()).toFloat()

        // 1. Two counter-rotating 360-degree 3D perspective orbital halo rings framing the portrait
        val ringCount = if (batterySaver) 1 else 2
        for (ringIdx in 0 until ringCount) {
            val rx = minDim * (0.43f + ringIdx * 0.08f)
            val ry = minDim * (0.16f + ringIdx * 0.04f)
            val tiltDeg = if (ringIdx == 0) 24f else -28f
            val sweepStart = (rotAngleDeg * (if (ringIdx == 0) 1f else -1.2f)) % 360f

            canvas.save()
            canvas.translate(cx, cy + (if (ringIdx == 0) -height * 0.14f else height * 0.18f))
            canvas.rotate(tiltDeg + sin(rotRad) * 8f)

            linePaint.strokeWidth = (1.6f - ringIdx * 0.3f) * density
            linePaint.color = withAlpha(if (ringIdx == 0) cyanColor else magentaColor, 0.38f)
            canvas.drawArc(-rx, -ry, rx, ry, sweepStart, 145f, false, linePaint)

            linePaint.color = withAlpha(if (ringIdx == 0) magentaColor else goldColor, 0.34f)
            canvas.drawArc(-rx, -ry, rx, ry, sweepStart + 180f, 125f, false, linePaint)
            canvas.restore()
        }

        if (!frontPass) return

        // 2. Depth-sorted 360-degree 3D orbiting light bokeh & stardust motes
        val moteCount = if (batterySaver) 14 else orbit3DMotes.size
        val focal = minDim * 1.45f
        val cosTilt = cos(0.32f)
        val sinTilt = sin(0.32f)

        for (i in 0 until moteCount) {
            val m = orbit3DMotes[i]
            val theta = rotRad * m.speedFactor + m.angleOffset
            val orbR = minDim * m.radiusFrac
            val x3d = cos(theta) * orbR
            val rawY = sin(theta * 1.5f) * height * m.verticalAmplitude
            val zRaw = sin(theta) * orbR
            val y3d = rawY * cosTilt - zRaw * sinTilt
            val z3d = rawY * sinTilt + zRaw * cosTilt

            val denom = (focal + z3d).coerceAtLeast(minDim * 0.35f)
            val persp = focal / denom
            orbitProjX[i] = cx + x3d * persp
            orbitProjY[i] = cy + y3d * persp
            orbitProjZ[i] = z3d
            orbitProjScale[i] = persp
            sortedOrbitIndices[i] = i
        }

        // Insertion sort small array back-to-front by Z with zero allocations
        for (i in 1 until moteCount) {
            val keyIdx = sortedOrbitIndices[i]
            val keyZ = orbitProjZ[keyIdx]
            var j = i - 1
            while (j >= 0 && orbitProjZ[sortedOrbitIndices[j]] < keyZ) {
                sortedOrbitIndices[j + 1] = sortedOrbitIndices[j]
                j--
            }
            sortedOrbitIndices[j + 1] = keyIdx
        }

        for (k in 0 until moteCount) {
            val idx = sortedOrbitIndices[k]
            val m = orbit3DMotes[idx]
            val px = orbitProjX[idx]
            val py = orbitProjY[idx]
            val depthScale = orbitProjScale[idx].coerceIn(0.65f, 1.55f)
            val baseColor = when (m.colorSlot) {
                0 -> cyanColor
                1 -> magentaColor
                2 -> violetColor
                else -> goldColor
            }
            val depthAlpha = (0.35f + (depthScale - 0.65f) * 0.60f).coerceIn(0.25f, 0.92f)
            val r = m.sizeDp * density * depthScale

            if (!batterySaver) {
                particlePaint.color = withAlpha(baseColor, depthAlpha * 0.28f)
                canvas.drawCircle(px, py, r * 2.4f, particlePaint)
            }
            particlePaint.color = withAlpha(Color.WHITE, depthAlpha * 0.85f)
            canvas.drawCircle(px, py, r * 0.72f, particlePaint)
            particlePaint.color = withAlpha(baseColor, depthAlpha)
            canvas.drawCircle(px, py, r, particlePaint)
        }
    }

    private fun getScaledSceneBitmap(context: Context?, targetW: Int, targetH: Int): Bitmap? {
        if (context == null || targetW <= 0 || targetH <= 0) return null
        val cachedScaled = cachedScaledSceneBitmap
        if (cachedScaled != null && !cachedScaled.isRecycled &&
            cachedSceneW == targetW && cachedSceneH == targetH
        ) {
            return cachedScaled
        }

        val raw = ensureRawSceneBitmap(context) ?: return null
        val overscan = 1.18f
        val reqW = (targetW * overscan).toInt().coerceIn(2, 1680)
        val reqH = (targetH * overscan).toInt().coerceIn(2, 2600)

        return try {
            val srcW = raw.width.toFloat().coerceAtLeast(1f)
            val srcH = raw.height.toFloat().coerceAtLeast(1f)
            val coverScale = maxOf(reqW / srcW, reqH / srcH)
            val drawW = (srcW * coverScale).toInt().coerceAtLeast(1)
            val drawH = (srcH * coverScale).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(raw, drawW, drawH, true)

            // Center-crop slightly higher bias (0.44f vertically) so head/hearts/lights remain nicely framed
            val cropX = ((scaled.width - reqW) / 2).coerceIn(0, (scaled.width - 1).coerceAtLeast(0))
            val cropY = (((scaled.height - reqH) * 0.44f).toInt()).coerceIn(0, (scaled.height - 1).coerceAtLeast(0))
            val cropW = reqW.coerceAtMost(scaled.width - cropX).coerceAtLeast(1)
            val cropH = reqH.coerceAtMost(scaled.height - cropY).coerceAtLeast(1)
            val cropped = if (cropW == scaled.width && cropH == scaled.height && cropX == 0 && cropY == 0) {
                scaled
            } else {
                val out = Bitmap.createBitmap(scaled, cropX, cropY, cropW, cropH)
                if (out != scaled && scaled != raw) scaled.recycle()
                out
            }

            if (cachedScaled != null && cachedScaled != raw && cachedScaled != cropped && !cachedScaled.isRecycled) {
                cachedScaled.recycle()
            }
            cachedScaledSceneBitmap = cropped
            cachedSceneW = targetW
            cachedSceneH = targetH
            cropped
        } catch (_: OutOfMemoryError) {
            raw
        } catch (_: Exception) {
            raw
        }
    }

    private fun ensureRawSceneBitmap(context: Context): Bitmap? {
        cachedRawSceneBitmap?.takeIf { !it.isRecycled }?.let { return it }
        if (cachedSceneDecodeAttempted) return null
        cachedSceneDecodeAttempted = true
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeResource(context.resources, R.drawable.img_aarti_bedroom_3d, bounds)
            val maxDim = 1440
            var sampleSize = 1
            while (bounds.outHeight / sampleSize > maxDim || bounds.outWidth / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = BitmapFactory.decodeResource(context.resources, R.drawable.img_aarti_bedroom_3d, opts)
            cachedRawSceneBitmap = decoded
            decoded
        } catch (_: Exception) {
            null
        }
    }

    private fun drawDeepCosmosGradient(
        canvas: Canvas,
        width: Float,
        height: Float,
        primaryHue: Float,
        secondaryHue: Float,
        bgHue: Float
    ) {
        if (cachedWidth != width.toInt() || cachedHeight != height.toInt() ||
            cachedPrimaryHue != primaryHue || cachedSecondaryHue != secondaryHue ||
            cachedBgOverrideHue != bgHue || cachedBgShader == null
        ) {
            cachedWidth = width.toInt()
            cachedHeight = height.toInt()
            cachedPrimaryHue = primaryHue
            cachedSecondaryHue = secondaryHue
            cachedBgOverrideHue = bgHue

            val deepTop = Color.HSVToColor(255, floatArrayOf(228f, 0.85f, 0.07f))
            val cosmicMid = Color.HSVToColor(255, floatArrayOf(primaryHue, 0.78f, 0.14f))
            val horizonTint = Color.HSVToColor(255, floatArrayOf(secondaryHue, 0.75f, 0.12f))
            val abyssLow = Color.HSVToColor(255, floatArrayOf(232f, 0.88f, 0.06f))
            cachedBgShader = LinearGradient(
                0f, 0f, 0f, height,
                intArrayOf(deepTop, cosmicMid, horizonTint, abyssLow),
                floatArrayOf(0f, 0.36f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        bgPaint.shader = cachedBgShader
        canvas.drawRect(0f, 0f, width, height, bgPaint)
    }

    private fun drawCosmicStars(
        canvas: Canvas,
        width: Float,
        height: Float,
        density: Float,
        wallpaper: DgAiWallpaperSpec,
        t: Float,
        cyanColor: Int,
        violetColor: Int,
        magentaColor: Int,
        batterySaver: Boolean
    ) {
        val count = if (batterySaver) 22 else min(wallpaper.particleCount + 12, starMotes.size)
        for (i in 0 until count) {
            val s = starMotes[i]
            val x = s.normX * width
            val y = s.normY * height
            val twinkle = 0.28f + 0.72f * (0.5f + 0.5f * sin(t * 2.1f * s.speed + s.phase))
            val color = when (i % 4) {
                0 -> Color.WHITE
                1 -> cyanColor
                2 -> violetColor
                else -> magentaColor
            }
            val r = s.scale * 1.15f * density
            particlePaint.color = withAlpha(color, twinkle * 0.88f)
            canvas.drawCircle(x, y, r, particlePaint)

            if (s.isSparkleStar && !batterySaver) {
                val rayLen = r * 4.2f * (0.7f + 0.3f * twinkle)
                linePaint.strokeWidth = 1.0f * density
                linePaint.color = withAlpha(color, twinkle * 0.65f)
                canvas.drawLine(x - rayLen, y, x + rayLen, y, linePaint)
                canvas.drawLine(x, y - rayLen, x, y + rayLen, linePaint)
            }
        }
    }

    private fun drawAtmosphereMoonGlow(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        magentaColor: Int,
        violetColor: Int,
        t: Float
    ) {
        val pulse = radius * (1f + 0.04f * sin(t * 0.9f))
        glowPaint.shader = RadialGradient(
            cx, cy, pulse * 1.9f,
            intArrayOf(withAlpha(magentaColor, 0.20f), withAlpha(violetColor, 0.10f), Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, pulse * 1.9f, glowPaint)
        glowPaint.shader = null
    }

    private fun drawCyberHorizonLines(
        canvas: Canvas,
        width: Float,
        height: Float,
        horizonY: Float,
        t: Float,
        cyanColor: Int,
        violetColor: Int,
        density: Float,
        batterySaver: Boolean
    ) {
        val rays = if (batterySaver) 6 else 10
        linePaint.strokeWidth = 1.0f * density
        for (i in -rays / 2..rays / 2) {
            val spread = i.toFloat() / (rays / 2f)
            linePaint.color = withAlpha(if (i % 2 == 0) cyanColor else violetColor, 0.16f)
            canvas.drawLine(width * 0.5f, horizonY, width * 0.5f + spread * width * 1.25f, height, linePaint)
        }
    }

    private fun drawUpperAuroraVeil(
        canvas: Canvas,
        width: Float,
        height: Float,
        t: Float,
        waveFreq: Float,
        cyanColor: Int,
        magentaColor: Int,
        density: Float,
        batterySaver: Boolean
    ) {
        val steps = if (batterySaver) 16 else 26
        for (layer in 0 until 2) {
            ribbonPath.reset()
            val yBase = height * (0.28f + layer * 0.12f)
            for (s in 0..steps) {
                val f = s.toFloat() / steps.toFloat()
                val x = f * width
                val y = yBase + sin(f * PI.toFloat() * waveFreq + t * 0.7f + layer * 1.3f) * height * 0.03f
                if (s == 0) ribbonPath.moveTo(x, y) else ribbonPath.lineTo(x, y)
            }
            linePaint.strokeWidth = 10f * density
            linePaint.color = withAlpha(if (layer == 0) cyanColor else magentaColor, 0.10f)
            canvas.drawPath(ribbonPath, linePaint)
        }
    }

    private fun drawCentralHoloRingBackplate(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        t: Float,
        colorA: Int,
        colorB: Int,
        density: Float,
        batterySaver: Boolean
    ) {
        val rings = if (batterySaver) 2 else 3
        for (i in 0 until rings) {
            val r = radius * (0.72f + i * 0.18f)
            val rot = (t * (14f + i * 6f) * (if (i % 2 == 0) 1f else -1f)) % 360f
            linePaint.strokeWidth = 1.4f * density
            linePaint.color = withAlpha(if (i % 2 == 0) colorA else colorB, 0.22f)
            canvas.drawArc(cx - r, cy - r * 0.42f, cx + r, cy + r * 0.42f, rot, 125f, false, linePaint)
            canvas.drawArc(cx - r, cy - r * 0.42f, cx + r, cy + r * 0.42f, rot + 180f, 110f, false, linePaint)
        }
    }

    private fun drawPrismLightShafts(
        canvas: Canvas,
        width: Float,
        height: Float,
        beamCount: Int,
        t: Float,
        cyanColor: Int,
        magentaColor: Int,
        density: Float,
        batterySaver: Boolean
    ) {
        val count = if (batterySaver) 2 else min(beamCount, 4)
        for (i in 0 until count) {
            val xTop = width * (0.20f + 0.60f * (0.5f + 0.5f * sin(t * 0.28f + i * 1.5f)))
            val xBot = width * (0.15f + 0.70f * (0.5f + 0.5f * cos(t * 0.22f + i * 1.1f)))
            linePaint.strokeWidth = 14f * density
            linePaint.color = withAlpha(if (i % 2 == 0) cyanColor else magentaColor, 0.08f)
            canvas.drawLine(xTop, 0f, xBot, height, linePaint)
        }
    }

    /**
     * Renders the futuristic glowing holographic disc pedestal hovering above calm dark water
     * with shimmering neon cyan/purple/gold reflections and upward vertical projection beams.
     */
    private fun drawReflectiveWaterAndPedestal(
        canvas: Canvas,
        width: Float,
        height: Float,
        horizonY: Float,
        density: Float,
        t: Float,
        cyanColor: Int,
        magentaColor: Int,
        goldColor: Int,
        batterySaver: Boolean
    ) {
        val cx = width * 0.5f
        val waterH = (height - horizonY).coerceAtLeast(30f)

        // Calm dark water base gradient
        fillPaint.shader = LinearGradient(
            0f, horizonY, 0f, height,
            intArrayOf(Color.argb(230, 6, 12, 34), Color.argb(245, 4, 6, 20), Color.argb(255, 2, 3, 12)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, horizonY, width, height, fillPaint)
        fillPaint.shader = null

        // Subtle shimmering water surface reflection ripples (cyan center, magenta wings, gold column on right)
        val rippleRows = if (batterySaver) 10 else 18
        for (i in 0 until rippleRows) {
            val frac = i.toFloat() / rippleRows.toFloat()
            val y = horizonY + frac * waterH * 0.92f
            val waveShift = sin(t * 1.9f + i * 0.85f) * 6f * density
            val span = width * (0.12f + frac * 0.34f)
            val alpha = (0.34f - frac * 0.20f).coerceAtLeast(0.06f)

            linePaint.strokeWidth = (1.5f + frac * 1.2f) * density
            linePaint.color = withAlpha(if (i % 2 == 0) cyanColor else magentaColor, alpha)
            canvas.drawLine(cx - span + waveShift, y, cx + span + waveShift, y, linePaint)

            // Warm golden reflection column on the right water surface
            val goldX = width * 0.86f + sin(t * 1.6f + i) * 3f * density
            linePaint.color = withAlpha(goldColor, alpha * 0.72f)
            canvas.drawLine(goldX - 10f * density, y, goldX + 10f * density, y, linePaint)
        }

        // Distant shoreline glow
        linePaint.strokeWidth = 1.6f * density
        linePaint.color = withAlpha(cyanColor, 0.45f)
        canvas.drawLine(0f, horizonY, width, horizonY, linePaint)

        // Upward vertical holographic projection beams rising from the pedestal core
        val pedestalR = min(width, height) * 0.31f
        val beamTopY = horizonY - min(width, height) * 0.42f
        glowPaint.shader = LinearGradient(
            cx, horizonY, cx, beamTopY,
            intArrayOf(
                withAlpha(cyanColor, 0.40f),
                withAlpha(cyanColor, 0.14f),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(cx - pedestalR * 0.56f, beamTopY, cx + pedestalR * 0.56f, horizonY, glowPaint)
        glowPaint.shader = null

        val shaftCount = if (batterySaver) 5 else 9
        for (i in 0 until shaftCount) {
            val offsetFrac = (i.toFloat() / (shaftCount - 1).coerceAtLeast(1)) * 2f - 1f
            val x = cx + offsetFrac * pedestalR * 0.48f
            val shimmer = 0.35f + 0.65f * (0.5f + 0.5f * sin(t * 2.4f + i * 0.9f))
            val shaftH = min(width, height) * (0.20f + 0.14f * (1f - abs(offsetFrac)))
            linePaint.strokeWidth = (1.3f + (1f - abs(offsetFrac)) * 1.4f) * density
            linePaint.color = withAlpha(if (i % 3 == 0) magentaColor else cyanColor, shimmer * 0.42f)
            canvas.drawLine(x, horizonY - 4f * density, x, horizonY - shaftH, linePaint)
        }

        // Multi-ring stacked holographic platform / pedestal
        val tierCount = 3
        for (tier in 0 until tierCount) {
            val tierRx = pedestalR * (1.02f - tier * 0.18f)
            val tierRy = tierRx * 0.22f
            val tierY = horizonY + (1 - tier) * 7f * density

            fillPaint.color = withAlpha(Color.rgb(10, 18, 48), 0.72f)
            canvas.drawOval(cx - tierRx, tierY - tierRy, cx + tierRx, tierY + tierRy, fillPaint)

            linePaint.strokeWidth = (3.4f - tier * 0.6f) * density
            linePaint.color = withAlpha(if (tier == 0) magentaColor else cyanColor, 0.36f)
            canvas.drawOval(cx - tierRx, tierY - tierRy, cx + tierRx, tierY + tierRy, linePaint)

            linePaint.strokeWidth = (1.5f - tier * 0.2f) * density
            linePaint.color = withAlpha(if (tier == 2) Color.WHITE else cyanColor, 0.88f)
            canvas.drawOval(cx - tierRx, tierY - tierRy, cx + tierRx, tierY + tierRy, linePaint)
        }

        // Core pedestal plasma flare
        val flareR = pedestalR * (0.40f + 0.05f * sin(t * 2.5f))
        glowPaint.shader = RadialGradient(
            cx, horizonY - 6f * density, flareR,
            intArrayOf(Color.WHITE, withAlpha(cyanColor, 0.75f), withAlpha(magentaColor, 0.22f), Color.TRANSPARENT),
            floatArrayOf(0f, 0.25f, 0.62f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, horizonY - 6f * density, flareR, glowPaint)
        glowPaint.shader = null
    }

    /**
     * Sweeping luminous silk/energy ribbons curving down both sides in electric blue, magenta, and gold.
     */
    private fun drawSideSilkRibbons(
        canvas: Canvas,
        width: Float,
        height: Float,
        density: Float,
        t: Float,
        cyanColor: Int,
        violetColor: Int,
        magentaColor: Int,
        goldColor: Int,
        batterySaver: Boolean
    ) {
        val waveL = sin(t * 0.85f) * width * 0.03f
        val waveR = cos(t * 0.78f) * width * 0.03f

        // Left upper-to-mid sweeping ribbon (Electric Blue -> Violet -> Gold edge)
        drawSingleRibbon(
            canvas = canvas,
            x0 = -width * 0.04f, y0 = height * 0.02f,
            cx1 = width * 0.24f + waveL, cy1 = height * 0.14f,
            cx2 = width * 0.30f - waveL, cy2 = height * 0.28f,
            x1 = -width * 0.02f, y1 = height * 0.38f,
            glowColor = violetColor,
            coreColor = cyanColor,
            edgeGoldColor = goldColor,
            density = density,
            batterySaver = batterySaver
        )

        // Right sweeping ribbon (Cobalt Blue -> Magenta -> Warm Gold highlight)
        drawSingleRibbon(
            canvas = canvas,
            x0 = width * 1.04f, y0 = height * 0.30f,
            cx1 = width * 0.74f + waveR, cy1 = height * 0.44f,
            cx2 = width * 0.72f - waveR, cy2 = height * 0.60f,
            x1 = width * 1.04f, y1 = height * 0.70f,
            glowColor = magentaColor,
            coreColor = cyanColor,
            edgeGoldColor = goldColor,
            density = density,
            batterySaver = batterySaver
        )

        // Bottom foreground sweeping accent waves
        drawSingleRibbon(
            canvas = canvas,
            x0 = -width * 0.02f, y0 = height * 0.90f,
            cx1 = width * 0.26f, cy1 = height * 0.98f + waveL * 0.4f,
            cx2 = width * 0.74f, cy2 = height * 0.96f - waveR * 0.4f,
            x1 = width * 1.02f, y1 = height * 0.89f,
            glowColor = magentaColor,
            coreColor = goldColor,
            edgeGoldColor = goldColor,
            density = density,
            batterySaver = batterySaver
        )
    }

    private fun drawSingleRibbon(
        canvas: Canvas,
        x0: Float, y0: Float,
        cx1: Float, cy1: Float,
        cx2: Float, cy2: Float,
        x1: Float, y1: Float,
        glowColor: Int,
        coreColor: Int,
        edgeGoldColor: Int,
        density: Float,
        batterySaver: Boolean
    ) {
        ribbonPath.reset()
        ribbonPath.moveTo(x0, y0)
        ribbonPath.cubicTo(cx1, cy1, cx2, cy2, x1, y1)

        if (!batterySaver) {
            linePaint.strokeWidth = 24f * density
            linePaint.color = withAlpha(glowColor, 0.14f)
            canvas.drawPath(ribbonPath, linePaint)
        }
        linePaint.strokeWidth = 9f * density
        linePaint.color = withAlpha(coreColor, 0.26f)
        canvas.drawPath(ribbonPath, linePaint)

        linePaint.strokeWidth = 2.0f * density
        linePaint.color = withAlpha(Color.WHITE, 0.68f)
        canvas.drawPath(ribbonPath, linePaint)

        // Secondary parallel golden shimmer filament
        ribbonPath.reset()
        ribbonPath.moveTo(x0, y0 + 10f * density)
        ribbonPath.cubicTo(cx1 + 8f * density, cy1 + 10f * density, cx2 - 8f * density, cy2 + 10f * density, x1, y1 + 10f * density)
        linePaint.strokeWidth = 1.6f * density
        linePaint.color = withAlpha(edgeGoldColor, 0.62f)
        canvas.drawPath(ribbonPath, linePaint)
    }

    /**
     * Renders glowing cosmic neon butterflies with smooth wing-flapping animation.
     */
    private fun drawNeonButterflies(
        canvas: Canvas,
        width: Float,
        height: Float,
        density: Float,
        t: Float,
        primaryHue: Float,
        cyanColor: Int,
        magentaColor: Int,
        batterySaver: Boolean
    ) {
        val count = if (batterySaver) 2 else butterflies.size
        val baseUnit = min(width, height) * 0.048f

        for (i in 0 until count) {
            val b = butterflies[i]
            val bx = width * b.baseXFrac + sin(t * 0.7f + b.phase) * 8f * density
            val by = height * b.baseYFrac + cos(t * 0.9f + b.phase) * 10f * density
            val flapScaleX = 0.28f + 0.72f * abs(cos(t * b.flapSpeed + b.phase))
            val wingSize = baseUnit * b.scale

            val wingGlow = Color.HSVToColor(
                255,
                floatArrayOf(((primaryHue + b.hueShift) % 360f + 360f) % 360f, 0.88f, 1.0f)
            )
            val rimColor = if (i % 2 == 0) cyanColor else magentaColor

            canvas.save()
            canvas.translate(bx, by)
            canvas.rotate(b.tiltDeg + sin(t * 1.1f + b.phase) * 6f)

            // Soft aura around butterfly
            if (!batterySaver) {
                glowPaint.shader = RadialGradient(
                    0f, 0f, wingSize * 1.6f,
                    intArrayOf(withAlpha(wingGlow, 0.26f), Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(0f, 0f, wingSize * 1.6f, glowPaint)
                glowPaint.shader = null
            }

            // Draw symmetric left and right flapping wings
            for (side in listOf(-1f, 1f)) {
                canvas.save()
                canvas.scale(side * flapScaleX, 1f)

                // Upper wing
                wingPath.reset()
                wingPath.moveTo(0f, -wingSize * 0.12f)
                wingPath.cubicTo(
                    wingSize * 0.55f, -wingSize * 0.95f,
                    wingSize * 1.18f, -wingSize * 0.65f,
                    wingSize * 0.76f, wingSize * 0.08f
                )
                wingPath.close()

                fillPaint.color = withAlpha(wingGlow, 0.34f)
                canvas.drawPath(wingPath, fillPaint)
                linePaint.strokeWidth = 1.4f * density
                linePaint.color = withAlpha(rimColor, 0.88f)
                canvas.drawPath(wingPath, linePaint)

                // Lower wing
                wingPath.reset()
                wingPath.moveTo(0f, wingSize * 0.05f)
                wingPath.cubicTo(
                    wingSize * 0.82f, wingSize * 0.02f,
                    wingSize * 0.74f, wingSize * 0.78f,
                    wingSize * 0.14f, wingSize * 0.45f
                )
                wingPath.close()

                fillPaint.color = withAlpha(rimColor, 0.28f)
                canvas.drawPath(wingPath, fillPaint)
                linePaint.color = withAlpha(Color.WHITE, 0.72f)
                canvas.drawPath(wingPath, linePaint)

                canvas.restore()
            }

            // Luminous body core
            linePaint.strokeWidth = 2.0f * density
            linePaint.color = Color.WHITE
            canvas.drawLine(0f, -wingSize * 0.28f, 0f, wingSize * 0.28f, linePaint)
            canvas.restore()
        }
    }

    /**
     * Royal Golden Crown + Orbital Dual-Ring Halo + Metallic "DG AI" Wordmark
     * + "One App. One Aarti. / Endless Possibilities." + Bottom Hexagonal "DG AI" Badge.
     */
    private fun drawRoyalDgAiBranding(
        canvas: Canvas,
        width: Float,
        height: Float,
        density: Float,
        isCompact: Boolean,
        t: Float,
        cyanColor: Int,
        goldColor: Int,
        magentaColor: Int,
        batterySaver: Boolean
    ) {
        val cx = width * 0.5f
        val minDim = min(width, height)
        val brandCenterY = height * (if (isCompact) 0.22f else 0.215f)
        val titleSize = (minDim * (if (isCompact) 0.115f else 0.11f)).coerceAtLeast(16f * density)

        dgWordPaint.textSize = titleSize
        aiWordPaint.textSize = titleSize

        val dgText = "DG "
        val aiText = "AI"
        val dgW = dgWordPaint.measureText(dgText)
        val aiW = aiWordPaint.measureText(aiText)
        val totalW = dgW + aiW
        val startX = cx - totalW * 0.5f

        // 1. Dual glowing orbital ellipse arcs (Electric Cyan-Blue on left, Golden-Amber on right)
        val ringRx = (totalW * 0.78f).coerceAtLeast(minDim * 0.28f)
        val ringRy = titleSize * 0.60f
        val orbitCenterY = brandCenterY - titleSize * 0.30f

        linePaint.strokeWidth = 3.6f * density
        linePaint.color = withAlpha(cyanColor, 0.28f)
        canvas.drawOval(cx - ringRx, orbitCenterY - ringRy, cx + ringRx, orbitCenterY + ringRy, linePaint)

        linePaint.strokeWidth = 1.6f * density
        linePaint.color = withAlpha(cyanColor, 0.85f)
        canvas.drawArc(
            cx - ringRx, orbitCenterY - ringRy, cx + ringRx, orbitCenterY + ringRy,
            85f + sin(t * 0.6f) * 8f, 175f, false, linePaint
        )
        linePaint.color = withAlpha(goldColor, 0.88f)
        canvas.drawArc(
            cx - ringRx, orbitCenterY - ringRy, cx + ringRx, orbitCenterY + ringRy,
            -95f + sin(t * 0.6f) * 8f, 175f, false, linePaint
        )

        // Orbiting light spark along the DG AI halo
        if (!batterySaver) {
            val sparkAngle = t * 1.4f
            val sx = cx + ringRx * cos(sparkAngle)
            val sy = orbitCenterY + ringRy * sin(sparkAngle)
            particlePaint.color = withAlpha(Color.WHITE, 0.95f)
            canvas.drawCircle(sx, sy, 2.2f * density, particlePaint)
        }

        // 2. Royal Golden Crown directly above "DG AI"
        val crownW = titleSize * 1.45f
        val crownH = titleSize * 0.72f
        val crownBottomY = brandCenterY - titleSize * 0.78f
        drawGoldenCrown(
            canvas = canvas,
            cx = cx - totalW * 0.04f,
            bottomY = crownBottomY,
            crownWidth = crownW,
            crownHeight = crownH,
            density = density,
            goldColor = goldColor,
            batterySaver = batterySaver
        )

        // 3. Metallic Two-Tone "DG" (Silver-Ice Blue) & "AI" (Radiant Gold)
        dgWordPaint.shader = LinearGradient(
            startX, brandCenterY - titleSize * 0.85f,
            startX, brandCenterY,
            intArrayOf(Color.WHITE, Color.rgb(185, 224, 255), Color.rgb(104, 172, 245)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        aiWordPaint.shader = LinearGradient(
            startX + dgW, brandCenterY - titleSize * 0.85f,
            startX + dgW, brandCenterY,
            intArrayOf(Color.rgb(255, 244, 178), Color.rgb(255, 198, 56), Color.rgb(225, 120, 8)),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )

        if (!batterySaver) {
            dgWordPaint.setShadowLayer(8f * density, 0f, 0f, withAlpha(cyanColor, 0.55f))
            aiWordPaint.setShadowLayer(8f * density, 0f, 0f, withAlpha(goldColor, 0.60f))
        }
        canvas.drawText(dgText, startX, brandCenterY, dgWordPaint)
        canvas.drawText(aiText, startX + dgW, brandCenterY, aiWordPaint)
        dgWordPaint.shader = null
        aiWordPaint.shader = null
        dgWordPaint.clearShadowLayer()
        aiWordPaint.clearShadowLayer()

        // 4. Taglines: "One App. One Aarti." & "Endless Possibilities."
        val tagSize = (titleSize * 0.30f).coerceAtLeast(8.5f * density)
        val line1Y = brandCenterY + tagSize * 1.45f
        val line2Y = line1Y + tagSize * 1.32f

        taglineWhitePaint.textSize = tagSize
        taglineWhitePaint.color = withAlpha(Color.WHITE, 0.94f)
        canvas.drawText("One App. One Aarti.", cx, line1Y, taglineWhitePaint)

        taglineGoldPaint.textSize = tagSize
        taglineGoldPaint.color = Color.rgb(255, 212, 92)
        canvas.drawText("Endless Possibilities.", cx, line2Y, taglineGoldPaint)

        // 5. Sleek Bottom Neon Cyan Hexagonal "DG AI" Badge (shown in vertical/full view)
        if (!isCompact) {
            val badgeY = height * 0.875f
            val badgeHalfW = minDim * 0.19f
            val badgeHalfH = 15f * density
            val chamfer = 12f * density

            // Horizontal laser wings
            linePaint.strokeWidth = 1.4f * density
            linePaint.color = withAlpha(cyanColor, 0.58f)
            canvas.drawLine(width * 0.14f, badgeY, cx - badgeHalfW - 4f * density, badgeY, linePaint)
            canvas.drawLine(cx + badgeHalfW + 4f * density, badgeY, width * 0.86f, badgeY, linePaint)

            badgePath.reset()
            badgePath.moveTo(cx - badgeHalfW, badgeY)
            badgePath.lineTo(cx - badgeHalfW + chamfer, badgeY - badgeHalfH)
            badgePath.lineTo(cx + badgeHalfW - chamfer, badgeY - badgeHalfH)
            badgePath.lineTo(cx + badgeHalfW, badgeY)
            badgePath.lineTo(cx + badgeHalfW - chamfer, badgeY + badgeHalfH)
            badgePath.lineTo(cx - badgeHalfW + chamfer, badgeY + badgeHalfH)
            badgePath.close()

            fillPaint.color = withAlpha(Color.rgb(6, 20, 44), 0.78f)
            canvas.drawPath(badgePath, fillPaint)

            badgeStrokePaint.strokeWidth = 1.8f * density
            badgeStrokePaint.color = withAlpha(cyanColor, 0.90f)
            canvas.drawPath(badgePath, badgeStrokePaint)

            bottomBadgeTextPaint.textSize = 14f * density
            bottomBadgeTextPaint.letterSpacing = 0.16f
            bottomBadgeTextPaint.color = Color.rgb(175, 244, 255)
            val fm = bottomBadgeTextPaint.fontMetrics
            val textOffset = -(fm.ascent + fm.descent) * 0.5f
            canvas.drawText("DG AI", cx, badgeY + textOffset, bottomBadgeTextPaint)

            // Subtle signature footer below badge
            taglineWhitePaint.textSize = 9.5f * density
            taglineWhitePaint.color = withAlpha(magentaColor, 0.65f)
        }
    }

    private fun drawGoldenCrown(
        canvas: Canvas,
        cx: Float,
        bottomY: Float,
        crownWidth: Float,
        crownHeight: Float,
        density: Float,
        goldColor: Int,
        batterySaver: Boolean
    ) {
        val hw = crownWidth * 0.5f
        crownPath.reset()
        crownPath.moveTo(cx - hw * 0.82f, bottomY)
        crownPath.lineTo(cx - hw, bottomY - crownHeight * 0.76f)
        crownPath.lineTo(cx - hw * 0.44f, bottomY - crownHeight * 0.36f)
        crownPath.lineTo(cx - hw * 0.25f, bottomY - crownHeight * 0.88f)
        crownPath.lineTo(cx, bottomY - crownHeight * 0.40f)
        crownPath.lineTo(cx, bottomY - crownHeight)
        crownPath.lineTo(cx + hw * 0.25f, bottomY - crownHeight * 0.88f)
        crownPath.lineTo(cx + hw * 0.44f, bottomY - crownHeight * 0.36f)
        crownPath.lineTo(cx + hw, bottomY - crownHeight * 0.76f)
        crownPath.lineTo(cx + hw * 0.82f, bottomY)
        crownPath.close()

        fillPaint.shader = LinearGradient(
            cx, bottomY - crownHeight, cx, bottomY,
            intArrayOf(Color.rgb(255, 245, 168), Color.rgb(255, 196, 42), Color.rgb(214, 118, 8)),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(crownPath, fillPaint)
        fillPaint.shader = null

        badgeStrokePaint.strokeWidth = 1.4f * density
        badgeStrokePaint.color = Color.rgb(255, 240, 178)
        canvas.drawPath(crownPath, badgeStrokePaint)

        // Crown tip orbs & center ruby/cyan jewel accent
        val tips = listOf(
            cx - hw to bottomY - crownHeight * 0.76f,
            cx - hw * 0.25f to bottomY - crownHeight * 0.88f,
            cx to bottomY - crownHeight,
            cx + hw * 0.25f to bottomY - crownHeight * 0.88f,
            cx + hw to bottomY - crownHeight * 0.76f
        )
        for ((tx, ty) in tips) {
            particlePaint.color = Color.rgb(255, 244, 185)
            canvas.drawCircle(tx, ty, 1.8f * density, particlePaint)
        }
        if (!batterySaver) {
            glowPaint.shader = RadialGradient(
                cx, bottomY - crownHeight * 0.45f, crownWidth * 0.75f,
                intArrayOf(withAlpha(goldColor, 0.24f), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, bottomY - crownHeight * 0.45f, crownWidth * 0.75f, glowPaint)
            glowPaint.shader = null
        }
    }

    private fun withAlpha(color: Int, alphaFrac: Float): Int {
        val a = (alphaFrac.coerceIn(0f, 1f) * 255f).toInt()
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }
}
