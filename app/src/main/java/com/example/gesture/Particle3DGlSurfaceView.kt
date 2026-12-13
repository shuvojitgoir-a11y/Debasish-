package com.example.gesture

import android.content.Context
import android.graphics.PixelFormat
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.SystemClock
import android.view.ViewGroup
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.min

/**
 * Hardware-accelerated OpenGL ES 2.0 3D Multicolor Particle Surface supporting 5,000 ultra-fine
 * additive-glow rainbow/multicolor particles bounded inside the user's interaction area.
 */
class Particle3DGlSurfaceView(context: Context) : GLSurfaceView(context) {

    private val renderer = ParticleGlRenderer()

    init {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        holder.setFormat(PixelFormat.TRANSLUCENT)
        setZOrderMediaOverlay(true)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun updateHandState(state: HandTrackingState) {
        renderer.latestHandState.set(state)
    }

    fun updatePerformanceMode(mode: ParticlePerformanceMode) {
        renderer.latestPerformanceMode.set(mode)
    }

    fun updateColorConfig(config: ParticleColorConfig) {
        renderer.latestColorConfig.set(config)
    }

    fun setOnTelemetryListener(listener: ((ParticleTelemetry) -> Unit)?) {
        renderer.onTelemetry = listener
    }

    fun requestReset() {
        renderer.pendingReset = true
    }

    override fun onDetachedFromWindow() {
        renderer.onTelemetry = null
        super.onDetachedFromWindow()
    }
}

private class ParticleGlRenderer : GLSurfaceView.Renderer {

    val latestHandState = AtomicReference(HandTrackingState())
    val latestPerformanceMode = AtomicReference(ParticlePerformanceMode.ULTRA_5000)
    val latestColorConfig = AtomicReference(ParticleColorConfig())
    @Volatile
    var onTelemetry: ((ParticleTelemetry) -> Unit)? = null
    @Volatile
    var pendingReset: Boolean = false

    private val engine = ParticlePhysicsEngine(ParticlePhysicsEngine.MAX_PARTICLES)
    private val vertexFloatBuffer: FloatBuffer = ByteBuffer
        .allocateDirect(ParticlePhysicsEngine.MAX_PARTICLES * ParticlePhysicsEngine.VERTEX_STRIDE * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()

    private var programId = 0
    private var uAspectLoc = -1
    private var uGlowLoc = -1
    private var aPositionLoc = -1
    private var aSizeLoc = -1
    private var aColorLoc = -1
    private var aAlphaLoc = -1
    private var aspectRatio = 1f
    private var lastFrameNs = 0L
    private var lastTelemetryReportMs = 0L

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE)

        val vertShader = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fragShader = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        programId = GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vertShader)
            GLES20.glAttachShader(prog, fragShader)
            GLES20.glLinkProgram(prog)
        }
        GLES20.glDeleteShader(vertShader)
        GLES20.glDeleteShader(fragShader)

        uAspectLoc = GLES20.glGetUniformLocation(programId, "uAspect")
        uGlowLoc = GLES20.glGetUniformLocation(programId, "uGlow")
        aPositionLoc = GLES20.glGetAttribLocation(programId, "aPosition")
        aSizeLoc = GLES20.glGetAttribLocation(programId, "aSize")
        aColorLoc = GLES20.glGetAttribLocation(programId, "aColor")
        aAlphaLoc = GLES20.glGetAttribLocation(programId, "aAlpha")
        lastFrameNs = SystemClock.elapsedRealtimeNanos()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        aspectRatio = if (height > 0) width.toFloat() / height.toFloat() else 1f
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (programId == 0) return

        val nowNs = SystemClock.elapsedRealtimeNanos()
        val dtSec = if (lastFrameNs > 0L) {
            ((nowNs - lastFrameNs) / 1_000_000_000f).coerceIn(0.004f, 0.05f)
        } else {
            0.016f
        }
        lastFrameNs = nowNs

        val activeConfig = latestColorConfig.get()
        engine.colorConfig = activeConfig
        engine.performanceMode = latestPerformanceMode.get()

        if (pendingReset) {
            engine.resetParticles()
            pendingReset = false
        }

        val telemetry = engine.step(dtSec, latestHandState.get())

        val count = telemetry.activeParticleCount.coerceIn(1, ParticlePhysicsEngine.MAX_PARTICLES)
        vertexFloatBuffer.clear()
        vertexFloatBuffer.put(engine.glVertexData, 0, count * ParticlePhysicsEngine.VERTEX_STRIDE)
        vertexFloatBuffer.position(0)

        GLES20.glUseProgram(programId)
        GLES20.glUniform1f(uAspectLoc, aspectRatio)
        GLES20.glUniform1f(uGlowLoc, activeConfig.glowIntensity.coerceIn(0.35f, 1.4f))

        val strideBytes = ParticlePhysicsEngine.VERTEX_STRIDE * 4
        vertexFloatBuffer.position(0)
        GLES20.glEnableVertexAttribArray(aPositionLoc)
        GLES20.glVertexAttribPointer(aPositionLoc, 3, GLES20.GL_FLOAT, false, strideBytes, vertexFloatBuffer)

        vertexFloatBuffer.position(3)
        GLES20.glEnableVertexAttribArray(aSizeLoc)
        GLES20.glVertexAttribPointer(aSizeLoc, 1, GLES20.GL_FLOAT, false, strideBytes, vertexFloatBuffer)

        vertexFloatBuffer.position(4)
        GLES20.glEnableVertexAttribArray(aColorLoc)
        GLES20.glVertexAttribPointer(aColorLoc, 3, GLES20.GL_FLOAT, false, strideBytes, vertexFloatBuffer)

        vertexFloatBuffer.position(7)
        GLES20.glEnableVertexAttribArray(aAlphaLoc)
        GLES20.glVertexAttribPointer(aAlphaLoc, 1, GLES20.GL_FLOAT, false, strideBytes, vertexFloatBuffer)

        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, count)

        GLES20.glDisableVertexAttribArray(aPositionLoc)
        GLES20.glDisableVertexAttribArray(aSizeLoc)
        GLES20.glDisableVertexAttribArray(aColorLoc)
        GLES20.glDisableVertexAttribArray(aAlphaLoc)

        val nowMs = SystemClock.uptimeMillis()
        if (nowMs - lastTelemetryReportMs >= 140L) {
            lastTelemetryReportMs = nowMs
            onTelemetry?.invoke(telemetry)
        }
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        return shader
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform float uAspect;
            uniform float uGlow;
            attribute vec3 aPosition;
            attribute float aSize;
            attribute vec3 aColor;
            attribute float aAlpha;
            varying vec3 vColor;
            varying float vAlpha;
            varying float vGlow;
            void main() {
                float zDepth = max(0.85, 2.35 - aPosition.z * 0.72);
                float persp = 1.95 / zDepth;
                float scaleX = (uAspect > 1.0) ? (1.0 / uAspect) : 1.0;
                float scaleY = (uAspect < 1.0) ? uAspect : 1.0;
                gl_Position = vec4(
                    aPosition.x * persp * scaleX,
                    aPosition.y * persp * scaleY,
                    aPosition.z * 0.25,
                    1.0
                );
                gl_PointSize = clamp(aSize * (4.6 + uGlow * 1.4) * (2.1 / zDepth), 2.4, 14.5);
                vColor = aColor;
                vAlpha = aAlpha;
                vGlow = uGlow;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            varying vec3 vColor;
            varying float vAlpha;
            varying float vGlow;
            void main() {
                vec2 d = gl_PointCoord - vec2(0.5);
                float r2 = dot(d, d);
                if (r2 > 0.25) discard;
                float falloff = mix(15.5, 9.5, clamp(vGlow - 0.35, 0.0, 1.0));
                float core = exp(-r2 * falloff);
                vec3 hotCenter = vec3(1.0, 0.99, 0.96);
                vec3 finalCol = mix(vColor, hotCenter, core * 0.38);
                gl_FragColor = vec4(finalCol * core, core * vAlpha * min(1.0, 0.72 + vGlow * 0.28));
            }
        """
    }
}

private val HAND_BONE_CONNECTIONS = listOf(
    0 to 1, 1 to 2, 2 to 3, 3 to 4,
    0 to 5, 5 to 6, 6 to 7, 7 to 8,
    0 to 9, 9 to 10, 10 to 11, 11 to 12,
    0 to 13, 13 to 14, 14 to 15, 15 to 16,
    0 to 17, 17 to 18, 18 to 19, 19 to 20,
    5 to 9, 9 to 13, 13 to 17
)

internal fun isRobolectricEnvironment(): Boolean {
    return Build.FINGERPRINT.contains("robolectric", ignoreCase = true) ||
        Build.HARDWARE.contains("robolectric", ignoreCase = true)
}

/**
 * Unified 3D Multicolor Holographic Particle Viewport:
 * - Renders native OpenGL ES 2.0 5,000-particle GPU surface on Android devices.
 * - Renders Compose Canvas multicolor preview inside Robolectric/previews.
 * - Enforces & visually frames the limited, centered interaction zone so DG AI UI remains clear.
 */
@Composable
fun GestureParticleViewport(
    handState: HandTrackingState,
    performanceMode: ParticlePerformanceMode,
    colorConfig: ParticleColorConfig = ParticleColorConfig(),
    showHandSkeleton: Boolean,
    showInteractionBoundaryFrame: Boolean = true,
    enableTouchTracking: Boolean,
    resetToken: Int,
    onTelemetryUpdate: (ParticleTelemetry) -> Unit,
    onSimulatedHandMove: (xNdc: Float, yNdc: Float, isDragging: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestHand by rememberUpdatedState(handState)
    val latestPerf by rememberUpdatedState(performanceMode)
    val latestColors by rememberUpdatedState(colorConfig)
    val latestMoveCallback by rememberUpdatedState(onSimulatedHandMove)
    val isPreviewOrTest = LocalInspectionMode.current || isRobolectricEnvironment()

    val touchModifier = if (enableTouchTracking) {
        Modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val w = size.width.coerceAtLeast(1)
                    val h = size.height.coerceAtLeast(1)
                    val nx = ((offset.x / w) * 2f - 1f).coerceIn(-0.95f, 0.95f)
                    val ny = (1f - (offset.y / h) * 2f).coerceIn(-0.95f, 0.95f)
                    latestMoveCallback(nx, ny, false)
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    val w = size.width.coerceAtLeast(1)
                    val h = size.height.coerceAtLeast(1)
                    val nx = ((change.position.x / w) * 2f - 1f).coerceIn(-0.95f, 0.95f)
                    val ny = (1f - (change.position.y / h) * 2f).coerceIn(-0.95f, 0.95f)
                    latestMoveCallback(nx, ny, true)
                }
            }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(touchModifier)
            .testTag("gesture_particle_viewport")
    ) {
        if (isPreviewOrTest) {
            GestureParticleSoftwareFallback(
                handState = handState,
                performanceMode = performanceMode,
                colorConfig = colorConfig,
                onTelemetryUpdate = onTelemetryUpdate,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val glViewHolder = remember { mutableListOf<Particle3DGlSurfaceView>() }
            AndroidView(
                factory = { ctx ->
                    Particle3DGlSurfaceView(ctx).also { glView ->
                        glView.setOnTelemetryListener(onTelemetryUpdate)
                        glViewHolder.clear()
                        glViewHolder.add(glView)
                    }
                },
                update = { glView ->
                    glView.updateHandState(latestHand)
                    glView.updatePerformanceMode(latestPerf)
                    glView.updateColorConfig(latestColors)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("gesture_opengl_surface")
            )

            LaunchedEffect(resetToken) {
                if (resetToken > 0) {
                    glViewHolder.firstOrNull()?.requestReset()
                }
            }

            DisposableEffect(Unit) {
                onDispose {
                    glViewHolder.firstOrNull()?.setOnTelemetryListener(null)
                    glViewHolder.firstOrNull()?.onPause()
                    glViewHolder.clear()
                }
            }
        }

        // Subtle Futuristic Corner Brackets framing the Limited Centered Interaction Area
        if (showInteractionBoundaryFrame) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("gesture_interaction_boundary_frame")
            ) {
                val w = size.width
                val h = size.height
                val aspect = if (h > 0f) w / h else 1f
                val scaleX = if (aspect > 1f) 1f / aspect else 1f
                val scaleY = if (aspect < 1f) aspect else 1f
                val persp = 1.95f / 2.35f

                val b = colorConfig.bounds
                val leftNdc = (b.safeCenterX - b.halfWidth) * persp * scaleX
                val rightNdc = (b.safeCenterX + b.halfWidth) * persp * scaleX
                val topNdc = (b.safeCenterY + b.halfHeight) * persp * scaleY
                val bottomNdc = (b.safeCenterY - b.halfHeight) * persp * scaleY

                val leftPx = (leftNdc * 0.5f + 0.5f) * w
                val rightPx = (rightNdc * 0.5f + 0.5f) * w
                val topPx = (0.5f - topNdc * 0.5f) * h
                val bottomPx = (0.5f - bottomNdc * 0.5f) * h

                val bracketLen = 18.dp.toPx()
                val strokeW = 1.6.dp.toPx()
                val frameColor = if (handState.isHandOutsideBounds) {
                    Color(0xFFFF8A1A).copy(alpha = 0.72f)
                } else {
                    Color(0xFF00EBFF).copy(alpha = 0.34f)
                }

                // Top-left bracket
                drawLine(frameColor, Offset(leftPx, topPx), Offset(leftPx + bracketLen, topPx), strokeW)
                drawLine(frameColor, Offset(leftPx, topPx), Offset(leftPx, topPx + bracketLen), strokeW)
                // Top-right bracket
                drawLine(frameColor, Offset(rightPx, topPx), Offset(rightPx - bracketLen, topPx), strokeW)
                drawLine(frameColor, Offset(rightPx, topPx), Offset(rightPx, topPx + bracketLen), strokeW)
                // Bottom-left bracket
                drawLine(frameColor, Offset(leftPx, bottomPx), Offset(leftPx + bracketLen, bottomPx), strokeW)
                drawLine(frameColor, Offset(leftPx, bottomPx), Offset(leftPx, bottomPx - bracketLen), strokeW)
                // Bottom-right bracket
                drawLine(frameColor, Offset(rightPx, bottomPx), Offset(rightPx - bracketLen, bottomPx), strokeW)
                drawLine(frameColor, Offset(rightPx, bottomPx), Offset(rightPx, bottomPx - bracketLen), strokeW)
            }
        }

        // Translucent 21-point Hand Landmark & Bone Tracking HUD
        if (showHandSkeleton && handState.isHandDetected && handState.landmarks.size >= 21) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("hand_skeleton_overlay")
            ) {
                val w = size.width
                val h = size.height
                val pts = handState.landmarks

                HAND_BONE_CONNECTIONS.forEach { (startIdx, endIdx) ->
                    val a = pts[startIdx]
                    val b = pts[endIdx]
                    drawLine(
                        color = Color(0xFF00EBFF).copy(alpha = 0.68f),
                        start = Offset(a.x * w, a.y * h),
                        end = Offset(b.x * w, b.y * h),
                        strokeWidth = 2.dp.toPx()
                    )
                }

                pts.forEachIndexed { idx, p ->
                    val isTip = idx == 4 || idx == 8 || idx == 12 || idx == 16 || idx == 20
                    val dotColor = when {
                        isTip && idx % 8 == 0 -> Color(0xFFFF38BD)
                        isTip -> Color(0xFFFFEB2E)
                        else -> Color(0xFF298FFF)
                    }
                    drawCircle(
                        color = dotColor,
                        radius = if (isTip) 5.5.dp.toPx() else 3.5.dp.toPx(),
                        center = Offset(p.x * w, p.y * h)
                    )
                }
            }
        }
    }
}

/**
 * Software Compose Canvas multicolor renderer used automatically in headless Robolectric tests and
 * Android Studio previews where OpenGL EGL contexts are unavailable.
 */
@Composable
private fun GestureParticleSoftwareFallback(
    handState: HandTrackingState,
    performanceMode: ParticlePerformanceMode,
    colorConfig: ParticleColorConfig,
    onTelemetryUpdate: (ParticleTelemetry) -> Unit,
    modifier: Modifier = Modifier
) {
    val engine = remember { ParticlePhysicsEngine(maxParticles = ParticlePhysicsEngine.MAX_PARTICLES) }
    val infiniteTransition = rememberInfiniteTransition(label = "software_particle_preview")
    val animPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI.toFloat()),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_phase"
    )

    LaunchedEffect(handState.detectedGesture, performanceMode, colorConfig) {
        engine.colorConfig = colorConfig
        engine.performanceMode = performanceMode
        val telemetry = engine.step(0.032f, handState)
        onTelemetryUpdate(telemetry)
    }

    Canvas(
        modifier = modifier.testTag("gesture_software_fallback_canvas")
    ) {
        val w = size.width
        val h = size.height
        val aspect = if (h > 0f) w / h else 1f
        val scaleX = if (aspect > 1f) 1f / aspect else 1f
        val scaleY = if (aspect < 1f) aspect else 1f

        val targetScratch = FloatArray(3)
        val rgbScratch = FloatArray(3)
        val formation = GestureFormationRegistry.resolveFormation(handState.detectedGesture)
        val total = performanceMode.targetParticles.coerceIn(500, 5000)
        val step = 10
        val emptyTrails = FloatArray(1) { colorConfig.bounds.guideHandX(handState.handX) }
        val emptyTrailsY = FloatArray(1) { colorConfig.bounds.guideHandY(handState.handY) }

        var i = 0
        while (i < total) {
            formation.computeTargetPoint(
                index = i,
                totalCount = total,
                timeSec = animPhase,
                effectElapsedSec = animPhase * 0.55f,
                hand = handState,
                bounds = colorConfig.bounds,
                trailX = emptyTrails,
                trailY = emptyTrailsY,
                trailCount = 1,
                outXyz = targetScratch
            )
            ParticleColorResolver.evaluateRgb(
                index = i,
                totalCount = total,
                timeSec = animPhase,
                effectElapsedSec = animPhase * 0.55f,
                hand = handState,
                config = colorConfig,
                outRgb = rgbScratch
            )

            val x = targetScratch[0]
            val y = targetScratch[1]
            val z = targetScratch[2]
            val zDepth = (2.35f - z * 0.72f).coerceAtLeast(0.85f)
            val persp = 1.95f / zDepth

            val px = ((x * persp * scaleX) * 0.5f + 0.5f) * w
            val py = (0.5f - (y * persp * scaleY) * 0.5f) * h
            val color = Color(
                red = rgbScratch[0].coerceIn(0f, 1f),
                green = rgbScratch[1].coerceIn(0f, 1f),
                blue = rgbScratch[2].coerceIn(0f, 1f)
            )
            val radius = (1.4f + (1f - min(1f, zDepth * 0.25f)) * 1.4f * colorConfig.glowIntensity.coerceIn(0.5f, 1.3f)).dp.toPx()

            drawCircle(
                color = color.copy(alpha = (0.62f * colorConfig.glowIntensity).coerceIn(0.35f, 0.92f)),
                radius = radius,
                center = Offset(px, py),
                blendMode = BlendMode.Plus
            )
            i += step
        }
    }
}
