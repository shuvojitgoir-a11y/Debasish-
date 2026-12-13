package com.example.gesture

import android.graphics.ImageFormat
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real-time CameraX hand gesture analyzer supporting:
 * 1) Offline-capable CameraX YUV_420_888 YCbCr hand-contour & radial finger-peak tracking.
 * 2) Full 21-point MediaPipe-compatible landmark classification ([classifyFromLandmarks21]).
 *
 * Emits normalized 3D coordinates where handX in [-1, 1] (+ right) and handY in [-1, 1] (+ up).
 */
class CameraHandGestureAnalyzer(
    @Volatile var isFrontCamera: Boolean = true,
    private val onTrackingUpdate: (HandTrackingState) -> Unit
) : ImageAnalysis.Analyzer {

    companion object {
        private const val GRID_SIZE = 72

        /**
         * Classifies any 21-point MediaPipe hand landmark array into DG AI's dynamic gestures.
         * Input landmark coordinates follow MediaPipe convention: x,y in [0f..1f] (y=0 top, y=1 bottom).
         */
        fun classifyFromLandmarks21(
            landmarks: List<NormalizedLandmarkPoint>,
            velocityX: Float = 0f,
            velocityY: Float = 0f,
            motionThreshold: Float = 0.72f
        ): HandGestureType {
            if (landmarks.size < 21) return HandGestureType.IDLE_ORBIT

            val wrist = landmarks[0]
            val thumbMcp = landmarks[2]
            val thumbIp = landmarks[3]
            val thumbTip = landmarks[4]
            val indexMcp = landmarks[5]
            val indexPip = landmarks[6]
            val indexTip = landmarks[8]
            val middlePip = landmarks[10]
            val middleTip = landmarks[12]
            val ringPip = landmarks[14]
            val ringTip = landmarks[16]
            val pinkyMcp = landmarks[17]
            val pinkyPip = landmarks[18]
            val pinkyTip = landmarks[20]

            val indexExtended = dist2D(wrist, indexTip) > dist2D(wrist, indexPip) * 1.12f
            val middleExtended = dist2D(wrist, middleTip) > dist2D(wrist, middlePip) * 1.12f
            val ringExtended = dist2D(wrist, ringTip) > dist2D(wrist, ringPip) * 1.12f
            val pinkyExtended = dist2D(wrist, pinkyTip) > dist2D(wrist, pinkyPip) * 1.12f
            val thumbExtended = dist2D(pinkyMcp, thumbTip) > dist2D(pinkyMcp, thumbIp) * 1.08f &&
                dist2D(indexMcp, thumbTip) > dist2D(thumbMcp, indexMcp) * 0.68f

            val extendedCount = listOf(
                thumbExtended,
                indexExtended,
                middleExtended,
                ringExtended,
                pinkyExtended
            ).count { it }

            val speed = sqrt(velocityX * velocityX + velocityY * velocityY)

            // 1. Rock Sign: Index + Pinky up, Middle + Ring curled
            if (indexExtended && pinkyExtended && !middleExtended && !ringExtended) {
                return HandGestureType.ROCK_SIGN_SWORD
            }

            // 2. Closed Fist: All four main fingers curled
            if (!indexExtended && !middleExtended && !ringExtended && !pinkyExtended) {
                return HandGestureType.CLOSED_FIST
            }

            // 3. Two-Finger / Peace Sign: Index + Middle extended, Ring + Pinky curled
            if (indexExtended && middleExtended && !ringExtended && !pinkyExtended) {
                return HandGestureType.TWO_FINGER_PEACE
            }

            // 4. Fast Hand Movement: Flowing Energy Trails
            if (speed >= motionThreshold) {
                return HandGestureType.HAND_FOLLOW_TRAILS
            }

            // 5. Open Hand: 4 or 5 fingers extended (or at least 3 of the 4 main fingers)
            if (extendedCount >= 4 || (indexExtended && middleExtended && ringExtended)) {
                return HandGestureType.OPEN_HAND
            }

            return if (extendedCount == 2) HandGestureType.TWO_FINGER_PEACE else HandGestureType.HAND_FOLLOW_TRAILS
        }

        /**
         * Generates a visually accurate 21-point hand skeleton centered at [centerX], [centerY]
         * (OpenGL NDC [-1..1] where +Y is up) matching the given [gesture].
         */
        fun buildEstimatedLandmarks21(
            centerX: Float,
            centerY: Float,
            gesture: HandGestureType,
            scale: Float = 0.24f
        ): List<NormalizedLandmarkPoint> {
            // Convert NDC [-1..1] (+Y up) to normalized top-left [0..1] (+Y down)
            val cx = ((centerX + 1f) * 0.5f).coerceIn(0.15f, 0.85f)
            val cy = ((1f - centerY) * 0.5f).coerceIn(0.2f, 0.85f)
            val s = scale

            val wrist = NormalizedLandmarkPoint(cx, cy + s * 0.45f)

            val thumbExt = when (gesture) {
                HandGestureType.OPEN_HAND, HandGestureType.HAND_FOLLOW_TRAILS, HandGestureType.ROCK_SIGN_SWORD -> 1.0f
                else -> 0.32f
            }
            val indexExt = if (gesture == HandGestureType.CLOSED_FIST) 0.22f else 1.0f
            val middleExt = when (gesture) {
                HandGestureType.CLOSED_FIST, HandGestureType.ROCK_SIGN_SWORD -> 0.22f
                else -> 1.0f
            }
            val ringExt = when (gesture) {
                HandGestureType.CLOSED_FIST, HandGestureType.TWO_FINGER_PEACE, HandGestureType.ROCK_SIGN_SWORD -> 0.22f
                else -> 1.0f
            }
            val pinkyExt = when (gesture) {
                HandGestureType.CLOSED_FIST, HandGestureType.TWO_FINGER_PEACE -> 0.22f
                else -> 1.0f
            }

            val pts = ArrayList<NormalizedLandmarkPoint>(21)
            pts.add(wrist) // 0

            // 1..4 Thumb
            pts.add(NormalizedLandmarkPoint(cx - s * 0.16f, cy + s * 0.30f))
            pts.add(NormalizedLandmarkPoint(cx - s * 0.26f, cy + s * 0.16f))
            pts.add(NormalizedLandmarkPoint(cx - s * (0.28f + 0.10f * thumbExt), cy + s * (0.14f - 0.16f * thumbExt)))
            pts.add(NormalizedLandmarkPoint(cx - s * (0.24f + 0.22f * thumbExt), cy + s * (0.16f - 0.28f * thumbExt)))

            fun addFinger(baseOffsetX: Float, spreadX: Float, ext: Float, maxLen: Float) {
                val mcpX = cx + s * baseOffsetX
                val mcpY = cy + s * 0.05f
                pts.add(NormalizedLandmarkPoint(mcpX, mcpY))
                if (ext >= 0.55f) {
                    pts.add(NormalizedLandmarkPoint(mcpX + s * spreadX * 0.35f, mcpY - s * maxLen * 0.36f * ext))
                    pts.add(NormalizedLandmarkPoint(mcpX + s * spreadX * 0.68f, mcpY - s * maxLen * 0.68f * ext))
                    pts.add(NormalizedLandmarkPoint(mcpX + s * spreadX * 1.0f, mcpY - s * maxLen * 1.0f * ext))
                } else {
                    // Curled finger: PIP rises above MCP, DIP & TIP curl back down toward the palm
                    pts.add(NormalizedLandmarkPoint(mcpX + s * spreadX * 0.2f, mcpY - s * maxLen * 0.26f))
                    pts.add(NormalizedLandmarkPoint(mcpX + s * spreadX * 0.1f, mcpY - s * maxLen * 0.10f))
                    pts.add(NormalizedLandmarkPoint(mcpX, mcpY + s * maxLen * 0.08f))
                }
            }

            // 5..8 Index
            addFinger(-0.14f, -0.05f, indexExt, 0.56f)
            // 9..12 Middle
            addFinger(-0.03f, 0.0f, middleExt, 0.62f)
            // 13..16 Ring
            addFinger(0.08f, 0.04f, ringExt, 0.56f)
            // 17..20 Pinky
            addFinger(0.18f, 0.10f, pinkyExt, 0.46f)

            return pts
        }

        private fun dist2D(a: NormalizedLandmarkPoint, b: NormalizedLandmarkPoint): Float {
            val dx = a.x - b.x
            val dy = a.y - b.y
            return sqrt(dx * dx + dy * dy)
        }
    }

    private val skinMask = BooleanArray(GRID_SIZE * GRID_SIZE)
    private var smoothedX = 0f
    private var smoothedY = 0f
    private var lastFrameTimeMs = 0L
    private var lastValidHandMs = 0L
    private var stableGesture = HandGestureType.OPEN_HAND
    private var candidateGesture = HandGestureType.OPEN_HAND
    private var candidateHits = 0
    private var hasEmittedIdleSinceLastHand = false
    @Volatile
    private var isReleased = false

    fun reset() {
        smoothedX = 0f
        smoothedY = 0f
        lastFrameTimeMs = 0L
        lastValidHandMs = 0L
        candidateHits = 0
        hasEmittedIdleSinceLastHand = false
        stableGesture = HandGestureType.OPEN_HAND
    }

    fun release() {
        isReleased = true
        reset()
    }

    override fun analyze(imageProxy: ImageProxy) {
        if (isReleased) {
            imageProxy.close()
            return
        }

        try {
            if (imageProxy.format != ImageFormat.YUV_420_888 || imageProxy.planes.size < 3) {
                return
            }

            val nowMs = SystemClock.elapsedRealtime()
            val dtSec = if (lastFrameTimeMs > 0L) {
                ((nowMs - lastFrameTimeMs) / 1000f).coerceIn(0.015f, 0.25f)
            } else {
                0.033f
            }
            lastFrameTimeMs = nowMs

            val width = imageProxy.width
            val height = imageProxy.height
            val rotation = imageProxy.imageInfo.rotationDegrees

            val yPlane = imageProxy.planes[0]
            val uPlane = imageProxy.planes[1]
            val vPlane = imageProxy.planes[2]

            val yBuffer = yPlane.buffer
            val uBuffer = uPlane.buffer
            val vBuffer = vPlane.buffer

            val yRowStride = yPlane.rowStride
            val yPixelStride = yPlane.pixelStride
            val uvRowStride = uPlane.rowStride
            val uvPixelStride = uPlane.pixelStride

            var sumX = 0f
            var sumY = 0f
            var skinPixels = 0
            var minGx = GRID_SIZE
            var maxGx = -1
            var minGy = GRID_SIZE
            var maxGy = -1

            // Sample rotated & mirrored 72x72 skin probability grid
            for (gy in 0 until GRID_SIZE) {
                val ny = (gy + 0.5f) / GRID_SIZE
                for (gx in 0 until GRID_SIZE) {
                    val nx = if (isFrontCamera) 1f - (gx + 0.5f) / GRID_SIZE else (gx + 0.5f) / GRID_SIZE

                    // Unrotate screen coordinates into camera sensor coordinates
                    val srcNx: Float
                    val srcNy: Float
                    when (rotation) {
                        90 -> {
                            srcNx = ny
                            srcNy = 1f - nx
                        }
                        180 -> {
                            srcNx = 1f - nx
                            srcNy = 1f - ny
                        }
                        270 -> {
                            srcNx = 1f - ny
                            srcNy = nx
                        }
                        else -> {
                            srcNx = nx
                            srcNy = ny
                        }
                    }

                    val px = (srcNx * (width - 1)).toInt().coerceIn(0, width - 1)
                    val py = (srcNy * (height - 1)).toInt().coerceIn(0, height - 1)

                    val yIdx = py * yRowStride + px * yPixelStride
                    val uvIdx = (py / 2) * uvRowStride + (px / 2) * uvPixelStride

                    val yVal = (yBuffer.get(yIdx).toInt() and 0xFF)
                    val cb = (uBuffer.get(uvIdx).toInt() and 0xFF)
                    val cr = (vBuffer.get(uvIdx).toInt() and 0xFF)

                    val isSkin = yVal in 45..245 && cb in 76..132 && cr in 132..179
                    val cellIdx = gy * GRID_SIZE + gx
                    skinMask[cellIdx] = isSkin
                    if (isSkin) {
                        skinPixels++
                        sumX += gx
                        sumY += gy
                        if (gx < minGx) minGx = gx
                        if (gx > maxGx) maxGx = gx
                        if (gy < minGy) minGy = gy
                        if (gy > maxGy) maxGy = gy
                    }
                }
            }

            val totalCells = GRID_SIZE * GRID_SIZE
            // Require a plausible hand region (not tiny noise and not entire wall)
            if (skinPixels < totalCells * 0.025f || skinPixels > totalCells * 0.72f) {
                if (nowMs - lastValidHandMs > 1200L && !hasEmittedIdleSinceLastHand) {
                    hasEmittedIdleSinceLastHand = true
                    onTrackingUpdate(
                        HandTrackingState(
                            detectedGesture = HandGestureType.IDLE_ORBIT,
                            isHandDetected = false,
                            handX = 0f,
                            handY = 0f,
                            velocityX = 0f,
                            velocityY = 0f,
                            confidence = 0f,
                            estimatedFingerCount = 0,
                            landmarks = emptyList(),
                            trackingSource = "CameraX Vision (Searching Hand)",
                            timestampMs = System.currentTimeMillis()
                        )
                    )
                }
                return
            }

            hasEmittedIdleSinceLastHand = false
            lastValidHandMs = nowMs
            val cxGrid = sumX / skinPixels
            val cyGrid = sumY / skinPixels

            // Map grid coordinates to OpenGL NDC [-1..1] (+Y up)
            val rawX = ((cxGrid / GRID_SIZE) * 2f - 1f).coerceIn(-0.95f, 0.95f)
            val rawY = (1f - (cyGrid / GRID_SIZE) * 2f).coerceIn(-0.95f, 0.95f)

            val prevX = smoothedX
            val prevY = smoothedY
            smoothedX = smoothedX * 0.60f + rawX * 0.40f
            smoothedY = smoothedY * 0.60f + rawY * 0.40f

            val vx = ((smoothedX - prevX) / dtSec).coerceIn(-4f, 4f)
            val vy = ((smoothedY - prevY) / dtSec).coerceIn(-4f, 4f)
            val speed = sqrt(vx * vx + vy * vy)

            val boxW = (maxGx - minGx + 1).coerceAtLeast(4)
            val boxH = (maxGy - minGy + 1).coerceAtLeast(4)
            val fillRatio = skinPixels.toFloat() / (boxW * boxH).toFloat()

            val (fingerPeaks, outerSpreadRatio) = estimateFingerPeaks(
                cxGrid = cxGrid,
                cyGrid = cyGrid,
                boxW = boxW.toFloat(),
                boxH = boxH.toFloat()
            )

            val rawGesture = when {
                fingerPeaks <= 1 && fillRatio > 0.56f -> HandGestureType.CLOSED_FIST
                fingerPeaks == 2 && outerSpreadRatio > 0.48f -> HandGestureType.ROCK_SIGN_SWORD
                fingerPeaks == 2 -> HandGestureType.TWO_FINGER_PEACE
                speed > 0.85f -> HandGestureType.HAND_FOLLOW_TRAILS
                fingerPeaks >= 4 -> HandGestureType.OPEN_HAND
                fillRatio > 0.64f -> HandGestureType.CLOSED_FIST
                else -> HandGestureType.HAND_FOLLOW_TRAILS
            }

            // 2-frame debounce for rock-solid gesture transitions while keeping motion instant
            if (rawGesture == candidateGesture) {
                candidateHits++
            } else {
                candidateGesture = rawGesture
                candidateHits = 1
            }
            if (candidateHits >= 2 || rawGesture == HandGestureType.HAND_FOLLOW_TRAILS) {
                stableGesture = rawGesture
            }

            val estFingers = when (stableGesture) {
                HandGestureType.CLOSED_FIST -> 0
                HandGestureType.TWO_FINGER_PEACE -> 2
                HandGestureType.ROCK_SIGN_SWORD -> 2
                HandGestureType.OPEN_HAND -> 5
                HandGestureType.HAND_FOLLOW_TRAILS -> fingerPeaks.coerceIn(1, 5)
                HandGestureType.IDLE_ORBIT -> 0
            }

            val confidence = (0.72f + min(0.26f, skinPixels.toFloat() / (totalCells * 0.35f))).coerceIn(0.65f, 0.98f)
            val landmarks = buildEstimatedLandmarks21(
                centerX = smoothedX,
                centerY = smoothedY,
                gesture = stableGesture,
                scale = (max(boxW, boxH).toFloat() / GRID_SIZE).coerceIn(0.18f, 0.42f)
            )

            onTrackingUpdate(
                HandTrackingState(
                    detectedGesture = stableGesture,
                    isHandDetected = true,
                    handX = smoothedX,
                    handY = smoothedY,
                    velocityX = vx,
                    velocityY = vy,
                    confidence = confidence,
                    estimatedFingerCount = estFingers,
                    landmarks = landmarks,
                    trackingSource = "CameraX Vision",
                    timestampMs = System.currentTimeMillis()
                )
            )
        } finally {
            imageProxy.close()
        }
    }

    /**
     * Scans radial contour distances above the hand centroid to estimate extended finger peaks
     * and angular separation (used to distinguish Two-Finger Peace vs wide-horn Rock Sign).
     */
    private fun estimateFingerPeaks(
        cxGrid: Float,
        cyGrid: Float,
        boxW: Float,
        boxH: Float
    ): Pair<Int, Float> {
        val rayCount = 24
        val rayDistances = FloatArray(rayCount)
        val maxScan = max(boxW, boxH) * 0.72f
        val baseRadius = min(boxW, boxH) * 0.30f

        for (rIdx in 0 until rayCount) {
            // Sweep upper hemisphere from left (-160 deg) through up (-90 deg) to right (-20 deg)
            val angle = (-165f + (rIdx.toFloat() / (rayCount - 1)) * 150f) * (PI.toFloat() / 180f)
            val dx = cos(angle)
            val dy = sin(angle)
            var furthest = 0f
            var step = 2f
            while (step <= maxScan) {
                val gx = (cxGrid + dx * step).toInt()
                val gy = (cyGrid + dy * step).toInt()
                if (gx !in 0 until GRID_SIZE || gy !in 0 until GRID_SIZE) break
                if (skinMask[gy * GRID_SIZE + gx]) {
                    furthest = step
                }
                step += 1.5f
            }
            rayDistances[rIdx] = furthest
        }

        val threshold = max(baseRadius * 1.32f, maxScan * 0.46f)
        var peaks = 0
        var firstPeakIdx = -1
        var lastPeakIdx = -1
        for (i in 1 until rayCount - 1) {
            val cur = rayDistances[i]
            if (cur >= threshold && cur >= rayDistances[i - 1] && cur >= rayDistances[i + 1]) {
                if (lastPeakIdx == -1 || i - lastPeakIdx >= 3) {
                    peaks++
                    if (firstPeakIdx == -1) firstPeakIdx = i
                    lastPeakIdx = i
                }
            }
        }

        val spreadRatio = if (peaks >= 2 && firstPeakIdx >= 0 && lastPeakIdx > firstPeakIdx) {
            (lastPeakIdx - firstPeakIdx).toFloat() / (rayCount - 1).toFloat()
        } else {
            0f
        }
        return peaks.coerceIn(0, 5) to spreadRatio
    }
}
