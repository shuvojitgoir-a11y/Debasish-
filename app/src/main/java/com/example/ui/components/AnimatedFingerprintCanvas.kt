package com.example.ui.components

import androidx.compose.animation.core.Animatable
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.wallpaper.DgAiWallpaperCatalog
import com.example.wallpaper.DgAiWallpaperRenderer
import com.example.wallpaper.FingerprintPatternCatalog
import com.example.wallpaper.FingerprintRenderer
import com.example.wallpaper.FingerprintWallpaperConfig

/**
 * Battery-conscious Compose preview wrapper rendering two strictly separate layers:
 * 1) The animated futuristic DG AI wallpaper & emblem (DgAiWallpaperRenderer)
 * 2) The optional separate floating fingerprint overlay (FingerprintRenderer)
 * Pauses animation clocks automatically when the lifecycle is not active.
 */
@Composable
fun AnimatedFingerprintCanvas(
    config: FingerprintWallpaperConfig,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val wallpaperRenderer = remember { DgAiWallpaperRenderer() }
    val fingerprintRenderer = remember { FingerprintRenderer() }

    var isLifecycleActive by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isLifecycleActive = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    var fromPatternId by remember { mutableIntStateOf(config.currentPatternId) }
    var toPatternId by remember { mutableIntStateOf(config.currentPatternId) }
    val morphAnim = remember { Animatable(1f) }
    val wallpaperTransitionAnim = remember { Animatable(1f) }
    var lastEpoch by remember { mutableLongStateOf(config.wallpaperEpoch) }

    LaunchedEffect(config.currentPatternId) {
        if (config.currentPatternId != toPatternId) {
            fromPatternId = toPatternId
            toPatternId = config.currentPatternId
            morphAnim.snapTo(0f)
            morphAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 850, easing = LinearEasing)
            )
        }
    }

    LaunchedEffect(config.wallpaperEpoch) {
        if (config.wallpaperEpoch != lastEpoch) {
            lastEpoch = config.wallpaperEpoch
            wallpaperTransitionAnim.snapTo(0f)
            wallpaperTransitionAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1000, easing = LinearEasing)
            )
        }
    }

    val effectiveSpeed = (config.animationSpeed * if (config.batteryOptimizationEnabled) 0.8f else 1f)
        .coerceIn(0.32f, 2.2f)

    // Independent wallpaper motion clock
    val wallpaperTimeSec = if (isLifecycleActive) {
        val wpTransition = rememberInfiniteTransition(label = "dg_wallpaper_live_anim")
        val durationMs = (1_200_000f / effectiveSpeed).toInt()
        val animatedWpTime by wpTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1200f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "dg_wp_time_sec"
        )
        animatedWpTime
    } else {
        0f
    }

    // Independent fingerprint overlay animation clock
    val fpTimeSec = if (config.showFingerprintOverlay && config.fingerprintAnimationEnabled && isLifecycleActive) {
        val fpTransition = rememberInfiniteTransition(label = "dg_fp_live_anim")
        val durationMs = (1_200_000f / effectiveSpeed).toInt()
        val animatedFpTime by fpTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1200f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "dg_fp_time_sec"
        )
        animatedFpTime
    } else {
        0f
    }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val wallpaperSpec = DgAiWallpaperCatalog.getWallpaper(config.currentWallpaperId)
            val fromSpec = FingerprintPatternCatalog.getPattern(fromPatternId)
            val toSpec = FingerprintPatternCatalog.getPattern(toPatternId)

            drawIntoCanvas { canvas ->
                val nativeCanvas = canvas.nativeCanvas

                // Layer 1: Complete futuristic animated DG AI wallpaper + emblem
                wallpaperRenderer.render(
                    canvas = nativeCanvas,
                    width = size.width,
                    height = size.height,
                    density = density,
                    wallpaper = wallpaperSpec,
                    config = config,
                    timeSec = wallpaperTimeSec,
                    transitionProgress = wallpaperTransitionAnim.value,
                    batterySaver = config.batteryOptimizationEnabled,
                    context = context
                )

                // Layer 2: Separate independent fingerprint animation overlay
                if (config.showFingerprintOverlay) {
                    fingerprintRenderer.render(
                        canvas = nativeCanvas,
                        width = size.width,
                        height = size.height,
                        density = density,
                        config = config,
                        timeSec = fpTimeSec,
                        fromPattern = fromSpec,
                        toPattern = toSpec,
                        morphProgress = morphAnim.value,
                        batterySaver = config.batteryOptimizationEnabled
                    )
                }
            }
        }
    }
}
