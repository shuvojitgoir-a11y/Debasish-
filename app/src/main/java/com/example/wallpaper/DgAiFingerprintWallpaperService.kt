package com.example.wallpaper

import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import com.example.data.SmartLockWallpaperStorage

/**
 * Genuine battery-efficient Android Live Wallpaper Service.
 *
 * Strictly decouples four independent systems:
 * 1. Continuous futuristic DG AI wallpaper animation clock (pauses immediately when hidden)
 * 2. Automatic wallpaper switching across 120 non-repeating designs every 1-2 minutes (60-120s)
 * 3. Independent separate fingerprint animation clock (when showFingerprintOverlay & animation enabled)
 * 4. Independent fingerprint design variation timer (every 3-5 seconds)
 */
class DgAiFingerprintWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = FingerprintWallpaperEngine()

    inner class FingerprintWallpaperEngine : Engine() {

        private val storage by lazy { SmartLockWallpaperStorage(this@DgAiFingerprintWallpaperService) }
        private val wallpaperRenderer = DgAiWallpaperRenderer()
        private val fingerprintRenderer = FingerprintRenderer()
        private val mainHandler = Handler(Looper.getMainLooper())
        private val powerManager by lazy {
            getSystemService(Context.POWER_SERVICE) as? PowerManager
        }

        private var config: FingerprintWallpaperConfig = storage.loadConfig()
        private var currentWallpaper: DgAiWallpaperSpec = DgAiWallpaperCatalog.getWallpaper(config.currentWallpaperId)
        private var fromPattern: FingerprintPatternSpec = FingerprintPatternCatalog.getPattern(config.currentPatternId)
        private var toPattern: FingerprintPatternSpec = fromPattern

        private var isVisible = false
        private var wallpaperAnimTimeSec = 0f
        private var fpAnimTimeSec = 0f
        private var morphProgress = 1f
        private var wallpaperTransitionProgress = 1f
        private var parallaxXOffset = 0.5f
        private var lastFrameMs = SystemClock.uptimeMillis()

        private var lastPatternChangeMs = SystemClock.uptimeMillis()
        private var lastWallpaperChangeMs = SystemClock.uptimeMillis()

        private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            val updated = storage.loadConfig()
            val prevPattern = config.currentPatternId
            val prevWallpaper = config.currentWallpaperId
            val prevEpoch = config.wallpaperEpoch
            config = updated

            if (updated.currentPatternId != prevPattern) {
                fromPattern = toPattern
                toPattern = FingerprintPatternCatalog.getPattern(updated.currentPatternId)
                morphProgress = 0f
                lastPatternChangeMs = SystemClock.uptimeMillis()
            }
            if (updated.currentWallpaperId != prevWallpaper || updated.wallpaperEpoch != prevEpoch) {
                currentWallpaper = DgAiWallpaperCatalog.getWallpaper(updated.currentWallpaperId)
                wallpaperTransitionProgress = 0f
                lastWallpaperChangeMs = SystemClock.uptimeMillis()
            }
            if (isVisible) {
                drawFrame()
            }
        }

        private val frameRunnable = object : Runnable {
            override fun run() {
                if (!isVisible) return

                val now = SystemClock.uptimeMillis()
                val dt = ((now - lastFrameMs).coerceIn(1L, 120L)) / 1000f
                lastFrameMs = now

                val batterySaver = config.batteryOptimizationEnabled || (powerManager?.isPowerSaveMode == true)
                val speedMultiplier = if (batterySaver) 0.8f * config.animationSpeed else config.animationSpeed

                // 1. Continuous futuristic DG AI wallpaper motion clock (independent from fingerprint)
                wallpaperAnimTimeSec += dt * speedMultiplier
                if (wallpaperTransitionProgress < 1f) {
                    wallpaperTransitionProgress = (wallpaperTransitionProgress + dt * 0.85f).coerceAtMost(1f)
                }

                // 2. Continuous separate fingerprint animation clock
                if (config.showFingerprintOverlay && config.fingerprintAnimationEnabled) {
                    fpAnimTimeSec += dt * speedMultiplier
                }
                if (morphProgress < 1f) {
                    morphProgress = (morphProgress + dt * 1.15f).coerceAtMost(1f)
                }

                // 3. Independent fingerprint pattern & color variation (every 3-5 seconds)
                val patternIntervalMs = config.patternVariationSeconds.coerceIn(3, 5) * 1000L
                if (config.showFingerprintOverlay && config.fingerprintDesignChangeEnabled &&
                    now - lastPatternChangeMs >= patternIntervalMs
                ) {
                    lastPatternChangeMs = now
                    config = storage.advancePatternVariation()
                    fromPattern = toPattern
                    toPattern = FingerprintPatternCatalog.getPattern(config.currentPatternId)
                    morphProgress = 0f
                }

                // 4. Independent automatic wallpaper change (every 1-2 minutes / 60-120s)
                val wallpaperIntervalMs = config.wallpaperIntervalSeconds.coerceIn(60, 120) * 1000L
                if (config.autoWallpaperChangeEnabled && now - lastWallpaperChangeMs >= wallpaperIntervalMs) {
                    lastWallpaperChangeMs = now
                    config = storage.triggerWallpaperChangeNow()
                    currentWallpaper = DgAiWallpaperCatalog.getWallpaper(config.currentWallpaperId)
                    wallpaperTransitionProgress = 0f
                }

                drawFrame(batterySaver)

                // Battery-conscious frame pacing: ~24fps in Battery Saver, smooth ~60fps otherwise
                val delayMs = if (batterySaver) 42L else 16L
                mainHandler.postDelayed(this, delayMs)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            config = storage.loadConfig()
            currentWallpaper = DgAiWallpaperCatalog.getWallpaper(config.currentWallpaperId)
            fromPattern = FingerprintPatternCatalog.getPattern(config.currentPatternId)
            toPattern = fromPattern
            storage.registerListener(prefsListener)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            isVisible = visible
            mainHandler.removeCallbacks(frameRunnable)
            if (visible) {
                lastFrameMs = SystemClock.uptimeMillis()
                mainHandler.post(frameRunnable)
            }
        }

        override fun onOffsetsChanged(
            xOffset: Float,
            yOffset: Float,
            xOffsetStep: Float,
            yOffsetStep: Float,
            xPixelOffset: Int,
            yPixelOffset: Int
        ) {
            super.onOffsetsChanged(xOffset, yOffset, xOffsetStep, yOffsetStep, xPixelOffset, yPixelOffset)
            parallaxXOffset = xOffset.coerceIn(0f, 1f)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            drawFrame()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            isVisible = false
            mainHandler.removeCallbacks(frameRunnable)
            super.onSurfaceDestroyed(holder)
        }

        override fun onDestroy() {
            isVisible = false
            mainHandler.removeCallbacks(frameRunnable)
            storage.unregisterListener(prefsListener)
            super.onDestroy()
        }

        private fun drawFrame(
            batterySaver: Boolean = config.batteryOptimizationEnabled || (powerManager?.isPowerSaveMode == true)
        ) {
            val holder = surfaceHolder
            var canvas: android.graphics.Canvas? = null
            try {
                canvas = holder.lockCanvas()
                if (canvas != null) {
                    val density = resources.displayMetrics.density.coerceAtLeast(1f)
                    val w = canvas.width.toFloat()
                    val h = canvas.height.toFloat()

                    // Layer 1: Complete futuristic animated DG AI 3D wallpaper
                    wallpaperRenderer.render(
                        canvas = canvas,
                        width = w,
                        height = h,
                        density = density,
                        wallpaper = currentWallpaper,
                        config = config,
                        timeSec = wallpaperAnimTimeSec,
                        transitionProgress = wallpaperTransitionProgress,
                        batterySaver = batterySaver,
                        context = this@DgAiFingerprintWallpaperService,
                        parallaxXOffset = parallaxXOffset
                    )

                    // Layer 2: Strictly separate optional floating fingerprint overlay
                    if (config.showFingerprintOverlay) {
                        fingerprintRenderer.render(
                            canvas = canvas,
                            width = w,
                            height = h,
                            density = density,
                            config = config,
                            timeSec = fpAnimTimeSec,
                            fromPattern = fromPattern,
                            toPattern = toPattern,
                            morphProgress = morphProgress,
                            batterySaver = batterySaver
                        )
                    }
                }
            } catch (_: Exception) {
            } finally {
                if (canvas != null) {
                    try {
                        holder.unlockCanvasAndPost(canvas)
                    } catch (_: Exception) {}
                }
            }
        }
    }
}
