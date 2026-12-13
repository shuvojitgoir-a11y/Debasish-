package com.example.ui.components

import androidx.compose.ui.geometry.Offset
import com.example.controller.AartiMoodMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class HindiGestureIntent {
    WELCOME_GREETING,
    OPEN_EXPLAIN,
    EXPLAINING_DETAIL,
    POINTING_GUIDE,
    HEART_CARING,
    JOYFUL_EMPHASIS,
    EMPATHY_COMFORT,
    GENTLE_LISTEN,
    THOUGHTFUL,
    CALM_IDLE
}

enum class FingerId {
    THUMB,
    INDEX,
    MIDDLE,
    RING,
    PINKY
}

data class FingerPose(
    val id: FingerId,
    val mcp: Offset,
    val pip: Offset,
    val dip: Offset,
    val tip: Offset,
    val baseWidth: Float,
    val midWidth: Float,
    val tipWidth: Float,
    val curlAmount: Float,
    val totalLength: Float
)

data class HandAnatomyPose(
    val isLeftHand: Boolean,
    val wrist: Offset,
    val wristAngleDeg: Float,
    val openness: Float,
    val palmWidth: Float,
    val palmHeight: Float,
    val fingers: List<FingerPose>,
    val pointBlend: Float = 0f
)

data class ArmRigPose(
    val isLeftHand: Boolean,
    val shoulder: Offset,
    val elbow: Offset,
    val wristRest: Offset,
    val wrist: Offset,
    val restForearmLength: Float,
    val currentForearmLength: Float,
    val elbowAngleDeg: Float,
    val wristAngleDeg: Float,
    val hand: HandAnatomyPose
)

data class HeadExpressionPose(
    val neckRollDeg: Float,
    val neckPitchDeg: Float,
    val neckYawDeg: Float,
    val browLift: Float,
    val smileIntensity: Float,
    val cheekWarmth: Float,
    val isSadBrow: Boolean,
    val isWarmEyeSmile: Boolean
)

/**
 * Pure deterministic kinematics, joint constraints, 5-finger articulated hand proportions, and
 * Hindi conversational gesture classifier calibrated directly against the RGBA pixel silhouette
 * of `img_aarti_avatar.png` (941x1672).
 *
 * Explicitly choreographs natural resting (`CALM_IDLE`), speaking (`OPEN_EXPLAIN`),
 * explaining (`EXPLAINING_DETAIL`), pointing (`POINTING_GUIDE`), greeting, caring, joyful,
 * empathy, listening, and thoughtful poses with zero forearm/wrist detachment.
 */
object AartiHumanKinematics {
    const val AVATAR_ASPECT_RATIO = 941f / 1672f

    // Pixel-measured normalized joint landmarks matched to img_aarti_avatar.png sleeves & cuffs
    // Viewer-left cuff at y=0.475..0.484 spans x=0.276..0.338 (mid=0.305)
    const val LEFT_SHOULDER_X = 0.326f
    const val LEFT_SHOULDER_Y = 0.258f
    const val LEFT_ELBOW_X = 0.305f
    const val LEFT_ELBOW_Y = 0.382f
    const val LEFT_WRIST_X = 0.305f
    const val LEFT_WRIST_Y = 0.480f

    // Viewer-right cuff at y=0.460..0.468 spans x=0.630..0.699 (mid=0.665)
    const val RIGHT_SHOULDER_X = 0.632f
    const val RIGHT_SHOULDER_Y = 0.252f
    const val RIGHT_ELBOW_X = 0.676f
    const val RIGHT_ELBOW_Y = 0.376f
    const val RIGHT_WRIST_X = 0.665f
    const val RIGHT_WRIST_Y = 0.468f

    // Natural human-sized hand scale proportional to hoodie cuff opening & head height
    const val HAND_WIDTH_RATIO = 0.0505f
    const val HAND_HEIGHT_RATIO = 0.0505f

    // Comfortable, non-exaggerated human angular bounds (prevents sleeve tearing or robotic waving)
    const val MAX_ELBOW_SWING_DEG = 10.5f
    const val MAX_WRIST_FLEX_DEG = 12.5f
    const val MAX_HEAD_ROLL_DEG = 2.4f
    const val MAX_HEAD_YAW_DEG = 3.8f
    const val MAX_HEAD_PITCH_DEG = 2.6f

    private val GREETING_KEYWORDS = listOf(
        "नमस्ते", "नमस्कार", "प्रणाम", "स्वागत", "आदाब", "सुप्रभात", "शुभ प्रभात",
        "hello", "hi ", "hey ", "welcome", "good morning", "good evening", "good afternoon"
    )
    private val CARING_KEYWORDS = listOf(
        "प्यार", "ध्यान", "ख्याल", "दिल", "साथ हूँ", "चिंता", "आराम", "शुभ रात्रि",
        "धन्यवाद", "शुक्रिया", "अपना", "love", "care", "thank", "with you", "good night", "sweet"
    )
    private val JOYFUL_KEYWORDS = listOf(
        "वाह", "खुश", "बधाई", "शानदार", "बढ़िया", "मज़ा", "जीत", "अच्छी खबर", "सुंदर", "कमाल",
        "great", "awesome", "wonderful", "happy", "congrat", "amazing", "fantastic", "yay"
    )
    private val EMPATHY_KEYWORDS = listOf(
        "उदास", "दुख", "दुःख", "परेशान", "माफ़", "माफ", "सॉरी", "दर्द", "थक", "मुश्किल", "अकेला",
        "sorry", "sad", "tired", "worried", "hurt", "stress", "difficult"
    )
    private val POINTING_KEYWORDS = listOf(
        "देखो", "देखिए", "यहाँ", "वहाँ", "ऊपर", "नीचे", "बाएँ", "दाएँ",
        "बटन", "स्क्रीन", "टैप", "क्लिक", "इशारा", "इधर", "उधर", "चुनें",
        " look ", " here ", " there ", " above ", " below ", " tap ", " click ", " button", " point ", " show "
    )
    private val EXPLAINING_KEYWORDS = listOf(
        "क्योंकि", "इसलिए", "मतलब", "अर्थ", "तरीका", "उदाहरण", "सबसे पहले", "पहला", "दूसरा",
        "स्टेप", "चरण", "समझा", "समझिए", "जानकारी", "कारण", "प्रक्रिया", "विस्तार", "दरअसल",
        "because", "therefore", "means", "explain", "reason", "example", "process", "step ", "first ", "details"
    )

    fun classifyHindiGestureIntent(
        spokenText: String,
        mood: AartiMoodMode,
        isSpeaking: Boolean,
        isListening: Boolean,
        isThinking: Boolean
    ): HindiGestureIntent {
        if (isListening) return HindiGestureIntent.GENTLE_LISTEN
        if (isThinking) return HindiGestureIntent.THOUGHTFUL
        if (!isSpeaking) {
            return when (mood) {
                AartiMoodMode.SAD -> HindiGestureIntent.EMPATHY_COMFORT
                else -> HindiGestureIntent.CALM_IDLE
            }
        }
        val normalized = " ${spokenText.trim().lowercase().replace(Regex("[,!?.।:;]"), " ")} "
        if (GREETING_KEYWORDS.any { normalized.contains(it) }) return HindiGestureIntent.WELCOME_GREETING
        if (EMPATHY_KEYWORDS.any { normalized.contains(it) }) return HindiGestureIntent.EMPATHY_COMFORT
        if (CARING_KEYWORDS.any { normalized.contains(it) }) return HindiGestureIntent.HEART_CARING
        if (JOYFUL_KEYWORDS.any { normalized.contains(it) }) return HindiGestureIntent.JOYFUL_EMPHASIS
        if (POINTING_KEYWORDS.any { normalized.contains(it) }) return HindiGestureIntent.POINTING_GUIDE
        if (EXPLAINING_KEYWORDS.any { normalized.contains(it) }) return HindiGestureIntent.EXPLAINING_DETAIL

        return when (mood) {
            AartiMoodMode.LOVE -> HindiGestureIntent.HEART_CARING
            AartiMoodMode.SAD -> HindiGestureIntent.EMPATHY_COMFORT
            AartiMoodMode.HERO -> HindiGestureIntent.JOYFUL_EMPHASIS
            AartiMoodMode.HAPPY -> HindiGestureIntent.OPEN_EXPLAIN
        }
    }

    private fun rotatePoint(point: Offset, pivot: Offset, degrees: Float): Offset {
        val rad = degrees * (PI.toFloat() / 180f)
        val c = cos(rad)
        val s = sin(rad)
        val dx = point.x - pivot.x
        val dy = point.y - pivot.y
        return Offset(
            x = pivot.x + dx * c - dy * s,
            y = pivot.y + dx * s + dy * c
        )
    }

    private fun dist(a: Offset, b: Offset): Float = hypot(b.x - a.x, b.y - a.y)

    /**
     * Computes a zero-gap elbow-pivoted forearm & 5-finger articulated hand pose in avatar canvas pixels.
     * The forearm bone length is preserved exactly (no detached floating elbow or wrist offset).
     */
    fun computeArmRigPose(
        isLeftHand: Boolean,
        imgLeft: Float,
        imgTop: Float,
        imgW: Float,
        imgH: Float,
        intent: HindiGestureIntent,
        breathPhase: Float,
        weightShiftPhase: Float,
        handGracePhase: Float,
        fingerFlowPhase: Float,
        speechGestureWeight: Float,
        mouthOpen: Float
    ): ArmRigPose {
        // sideSign tilts each viewer arm slightly outward for positive magnitudes:
        // viewer-left forearm swings outward (left, -X) under positive clockwise rotationZ (+1f)
        // viewer-right forearm swings outward (right, +X) under negative counter-clockwise rotationZ (-1f)
        val sideSign = if (isLeftHand) 1f else -1f
        val shoulder = Offset(
            imgLeft + imgW * if (isLeftHand) LEFT_SHOULDER_X else RIGHT_SHOULDER_X,
            imgTop + imgH * if (isLeftHand) LEFT_SHOULDER_Y else RIGHT_SHOULDER_Y
        )
        val elbow = Offset(
            imgLeft + imgW * if (isLeftHand) LEFT_ELBOW_X else RIGHT_ELBOW_X,
            imgTop + imgH * if (isLeftHand) LEFT_ELBOW_Y else RIGHT_ELBOW_Y
        )
        val wristRest = Offset(
            imgLeft + imgW * if (isLeftHand) LEFT_WRIST_X else RIGHT_WRIST_X,
            imgTop + imgH * if (isLeftHand) LEFT_WRIST_Y else RIGHT_WRIST_Y
        )

        val clampedSpeech = speechGestureWeight.coerceIn(0f, 1f)
        val clampedMouth = mouthOpen.coerceIn(0f, 1f)
        val cadence = (0.35f + clampedMouth * 0.65f) * clampedSpeech
        val breathCoupling = sin(breathPhase) * 0.60f * sideSign
        val contraBalance = -sin(weightShiftPhase) * 0.85f
        val phaseOffset = if (isLeftHand) 0f else 0.82f

        val rawElbowDeg = when (intent) {
            HindiGestureIntent.WELCOME_GREETING -> {
                val lead = if (isLeftHand) 0.74f else 1.06f
                sideSign * (3.8f * lead + (sin(handGracePhase * 1.45f + phaseOffset) * 3.7f + cadence * 2.1f) * lead) + breathCoupling
            }
            HindiGestureIntent.EXPLAINING_DETAIL -> {
                // Alternating teaching emphasis: expressive right/left conversational phrasing
                val alt = sin(handGracePhase * 1.55f + (if (isLeftHand) 0f else 1.85f))
                sideSign * (3.4f + alt * 4.2f + cadence * 2.2f) + breathCoupling
            }
            HindiGestureIntent.POINTING_GUIDE -> {
                // Dominant guiding hand angles clearly outward while opposite arm stays calmly balanced
                if (!isLeftHand) {
                    sideSign * (6.2f + sin(handGracePhase * 1.25f) * 1.8f + cadence * 1.7f) + breathCoupling
                } else {
                    sideSign * (1.1f + sin(handGracePhase * 0.85f) * 1.1f) + breathCoupling
                }
            }
            HindiGestureIntent.HEART_CARING -> {
                sideSign * (-0.8f + sin(handGracePhase * 1.05f + phaseOffset) * 2.8f + cadence * 1.4f) + breathCoupling
            }
            HindiGestureIntent.JOYFUL_EMPHASIS -> {
                sideSign * (4.0f + sin(handGracePhase * 1.75f + phaseOffset) * 4.0f + cadence * 2.2f) + breathCoupling
            }
            HindiGestureIntent.EMPATHY_COMFORT -> {
                sideSign * (0.4f + sin(handGracePhase * 0.85f + phaseOffset) * 1.8f + cadence * 0.9f) + breathCoupling
            }
            HindiGestureIntent.OPEN_EXPLAIN -> {
                sideSign * (2.6f + sin(handGracePhase * 1.38f + phaseOffset) * 3.6f + cos(fingerFlowPhase + phaseOffset) * 1.2f + cadence * 1.8f) + breathCoupling
            }
            HindiGestureIntent.GENTLE_LISTEN -> {
                sideSign * (1.2f + sin(handGracePhase * 0.9f + phaseOffset) * 0.85f) + breathCoupling
            }
            HindiGestureIntent.THOUGHTFUL -> {
                val asym = if (isLeftHand) 0.7f else -1.8f
                asym + sin(handGracePhase * 0.8f + phaseOffset) * 0.80f + breathCoupling
            }
            HindiGestureIntent.CALM_IDLE -> {
                sideSign * (0.75f + sin(handGracePhase * 0.92f + phaseOffset) * 1.30f) + contraBalance + breathCoupling
            }
        }
        val elbowAngleDeg = rawElbowDeg.coerceIn(-MAX_ELBOW_SWING_DEG, MAX_ELBOW_SWING_DEG)

        val rawWristDeg = when (intent) {
            HindiGestureIntent.WELCOME_GREETING ->
                sideSign * (4.2f + cos(fingerFlowPhase * 1.25f + phaseOffset) * 5.4f * (0.45f + clampedSpeech * 0.55f))
            HindiGestureIntent.EXPLAINING_DETAIL ->
                sideSign * (3.6f + cos(fingerFlowPhase * 1.35f + phaseOffset) * 6.2f * (0.45f + clampedSpeech * 0.55f))
            HindiGestureIntent.POINTING_GUIDE -> {
                if (!isLeftHand) {
                    sideSign * (5.6f + sin(fingerFlowPhase * 1.05f) * 2.4f + cadence * 1.8f)
                } else {
                    sideSign * (0.8f + sin(fingerFlowPhase * 0.72f) * 1.6f)
                }
            }
            HindiGestureIntent.HEART_CARING ->
                sideSign * (-2.1f + sin(fingerFlowPhase * 0.95f + phaseOffset) * 3.9f * (0.4f + clampedSpeech * 0.6f))
            HindiGestureIntent.JOYFUL_EMPHASIS ->
                sideSign * (4.0f + cos(fingerFlowPhase * 1.45f + phaseOffset) * 6.0f * (0.5f + clampedSpeech * 0.5f))
            HindiGestureIntent.EMPATHY_COMFORT ->
                sideSign * (-0.9f + sin(fingerFlowPhase * 0.8f + phaseOffset) * 2.3f)
            HindiGestureIntent.OPEN_EXPLAIN ->
                sideSign * (2.2f + cos(fingerFlowPhase * 1.20f + phaseOffset) * 5.6f * (0.35f + clampedSpeech * 0.65f))
            HindiGestureIntent.GENTLE_LISTEN ->
                sideSign * (1.4f + sin(fingerFlowPhase * 0.75f + phaseOffset) * 1.8f)
            HindiGestureIntent.THOUGHTFUL ->
                sideSign * (-1.4f + sin(fingerFlowPhase * 0.7f + phaseOffset) * 1.6f)
            HindiGestureIntent.CALM_IDLE ->
                sideSign * (sin(fingerFlowPhase * 0.78f + phaseOffset) * 2.4f)
        }
        val wristAngleDeg = rawWristDeg.coerceIn(-MAX_WRIST_FLEX_DEG, MAX_WRIST_FLEX_DEG)

        val baseOpenness = when (intent) {
            HindiGestureIntent.WELCOME_GREETING -> 0.76f
            HindiGestureIntent.JOYFUL_EMPHASIS -> 0.72f
            HindiGestureIntent.EXPLAINING_DETAIL -> 0.68f
            HindiGestureIntent.OPEN_EXPLAIN -> 0.56f
            HindiGestureIntent.POINTING_GUIDE -> if (!isLeftHand) 0.52f else 0.34f
            HindiGestureIntent.HEART_CARING -> 0.44f
            HindiGestureIntent.GENTLE_LISTEN -> 0.36f
            HindiGestureIntent.THOUGHTFUL -> 0.28f
            HindiGestureIntent.EMPATHY_COMFORT -> 0.34f
            HindiGestureIntent.CALM_IDLE -> 0.30f
        }
        val targetPointBlend = if (intent == HindiGestureIntent.POINTING_GUIDE && !isLeftHand) {
            (0.82f + clampedSpeech * 0.18f).coerceIn(0f, 1f)
        } else {
            0f
        }
        val dynamicPulse = 0.07f * sin(handGracePhase + phaseOffset) +
            0.20f * clampedSpeech * (0.45f + 0.55f * sin(fingerFlowPhase + phaseOffset + clampedMouth * 1.15f))
        val openness = (baseOpenness + dynamicPulse).coerceIn(0.16f, 0.94f)

        val wristWorld = rotatePoint(wristRest, elbow, elbowAngleDeg)
        val restLen = dist(elbow, wristRest)
        val curLen = dist(elbow, wristWorld)

        val hand = computeFiveFingerHandLocal(
            isLeftHand = isLeftHand,
            wristOrigin = wristRest,
            handWidth = imgW * HAND_WIDTH_RATIO,
            handHeight = imgH * HAND_HEIGHT_RATIO,
            wristAngleDeg = wristAngleDeg,
            openness = openness,
            fingerFlowPhase = fingerFlowPhase + phaseOffset,
            pointBlend = targetPointBlend
        )

        return ArmRigPose(
            isLeftHand = isLeftHand,
            shoulder = shoulder,
            elbow = elbow,
            wristRest = wristRest,
            wrist = wristWorld,
            restForearmLength = restLen,
            currentForearmLength = curLen,
            elbowAngleDeg = elbowAngleDeg,
            wristAngleDeg = wristAngleDeg,
            hand = hand
        )
    }

    /**
     * Generates all 5 anatomically proportioned digits (Thumb, Index, Middle, Ring, Pinky) in the
     * forearm-local frame anchored at [wristOrigin], with convex knuckle arch, exact bone-length
     * conservation across curled poses (including [pointBlend] for pointing gestures), and 3-phalanx
     * natural taper.
     */
    fun computeFiveFingerHandLocal(
        isLeftHand: Boolean,
        wristOrigin: Offset,
        handWidth: Float,
        handHeight: Float,
        wristAngleDeg: Float,
        openness: Float,
        fingerFlowPhase: Float,
        pointBlend: Float = 0f
    ): HandAnatomyPose {
        // palmDir points medially (toward the body centerline, where the thumb naturally sits)
        val palmDir = if (isLeftHand) 1f else -1f
        val clampedOpen = openness.coerceIn(0.12f, 0.96f)
        val clampedPoint = pointBlend.coerceIn(0f, 1f)
        val palmHalfW = handWidth * 0.44f
        val palmTop = wristOrigin.y + handHeight * 0.08f
        val palmBottom = wristOrigin.y + handHeight * 0.49f
        val fingers = ArrayList<FingerPose>(5)

        // Helper that builds a 3-phalanx chain from exact anatomical angles so segment arc lengths
        // remain faithful to human skeletal proportions in open, resting, and curled pointing poses.
        fun buildChain(
            mcp: Offset,
            seg1: Float,
            seg2: Float,
            seg3: Float,
            ang1Rad: Float,
            ang2Rad: Float,
            ang3Rad: Float
        ): Triple<Offset, Offset, Offset> {
            val pip = Offset(
                x = mcp.x + sin(ang1Rad) * seg1,
                y = mcp.y + cos(ang1Rad) * seg1
            )
            val dip = Offset(
                x = pip.x + sin(ang2Rad) * seg2,
                y = pip.y + cos(ang2Rad) * seg2
            )
            val tip = Offset(
                x = dip.x + sin(ang3Rad) * seg3,
                y = dip.y + cos(ang3Rad) * seg3
            )
            return Triple(pip, dip, tip)
        }

        // 1. Opposable Thumb (3 articulated joints: CMC/MCP -> IP -> Tip)
        val relaxedThumbOpen = (clampedOpen + 0.08f * sin(fingerFlowPhase - 0.25f)).coerceIn(0.14f, 0.96f)
        val thumbOpen = relaxedThumbOpen * (1f - clampedPoint) + 0.28f * clampedPoint
        val thumbBase = Offset(
            x = wristOrigin.x + palmDir * palmHalfW * 0.72f,
            y = palmTop + handHeight * 0.16f
        )
        val thumbTotal = handHeight * 0.355f
        val thumbSpread = palmDir * (0.42f + thumbOpen * 0.28f)
        val thumbCurlStep = -palmDir * ((1f - thumbOpen) * 0.38f + clampedPoint * 0.22f)
        val (thumbPip, thumbDip, thumbTip) = buildChain(
            mcp = thumbBase,
            seg1 = thumbTotal * 0.40f,
            seg2 = thumbTotal * 0.34f,
            seg3 = thumbTotal * 0.26f,
            ang1Rad = thumbSpread,
            ang2Rad = thumbSpread * 0.62f + thumbCurlStep * 0.55f,
            ang3Rad = thumbSpread * 0.26f + thumbCurlStep
        )
        val thumbBaseW = handWidth * 0.202f
        fingers.add(
            FingerPose(
                id = FingerId.THUMB,
                mcp = thumbBase,
                pip = thumbPip,
                dip = thumbDip,
                tip = thumbTip,
                baseWidth = thumbBaseW,
                midWidth = thumbBaseW * 0.85f,
                tipWidth = thumbBaseW * 0.66f,
                curlAmount = (1f - thumbOpen).coerceIn(0f, 1f),
                totalLength = dist(thumbBase, thumbPip) + dist(thumbPip, thumbDip) + dist(thumbDip, thumbTip)
            )
        )

        // 2. Four fingers arranged Index (medial) -> Pinky (lateral) along a convex MCP knuckle arch
        data class DigitTemplate(
            val id: FingerId,
            val lateralNorm: Float,
            val archDropNorm: Float,
            val lengthNorm: Float,
            val widthNorm: Float,
            val phaseLag: Float,
            val baseCurlBias: Float
        )

        val templates = listOf(
            DigitTemplate(FingerId.INDEX, 0.60f, 0.014f, 0.460f, 0.174f, 0.00f, 0.00f),
            DigitTemplate(FingerId.MIDDLE, 0.21f, 0.036f, 0.518f, 0.180f, 0.42f, 0.05f),
            DigitTemplate(FingerId.RING, -0.19f, 0.022f, 0.472f, 0.166f, 0.84f, 0.12f),
            DigitTemplate(FingerId.PINKY, -0.57f, -0.015f, 0.362f, 0.144f, 1.26f, 0.20f)
        )

        for (spec in templates) {
            val digitWave = 0.085f * sin(fingerFlowPhase + spec.phaseLag) * (1f - clampedPoint * 0.65f)
            val baseDigitOpen = (clampedOpen - spec.baseCurlBias * (1f - clampedOpen) + digitWave)
                .coerceIn(0.10f, 0.96f)

            val digitOpen = when {
                clampedPoint <= 0.001f -> baseDigitOpen
                spec.id == FingerId.INDEX -> baseDigitOpen * (1f - clampedPoint) + 0.96f * clampedPoint
                spec.id == FingerId.MIDDLE -> baseDigitOpen * (1f - clampedPoint) + 0.18f * clampedPoint
                spec.id == FingerId.RING -> baseDigitOpen * (1f - clampedPoint) + 0.14f * clampedPoint
                else -> baseDigitOpen * (1f - clampedPoint) + 0.12f * clampedPoint
            }.coerceIn(0.08f, 0.98f)

            val curl = 1f - digitOpen
            val splayScale = 0.89f + digitOpen * 0.22f
            val baseXOffset = spec.lateralNorm * palmDir * palmHalfW * splayScale
            val mcp = Offset(
                x = wristOrigin.x + baseXOffset,
                y = palmBottom + handHeight * spec.archDropNorm
            )

            // Realistic phalanx segment ratios: proximal 46%, middle 31%, distal 23%
            val segTotal = handHeight * spec.lengthNorm
            val baseSplayAngle = spec.lateralNorm * palmDir * (0.045f + digitOpen * 0.145f)
            val isPointingCurledDigit = clampedPoint > 0.05f && spec.id != FingerId.INDEX

            val ang1: Float
            val ang2: Float
            val ang3: Float
            if (isPointingCurledDigit) {
                // Curled middle/ring/pinky fold inward and back toward the palmar pad while keeping
                // true anatomical segment lengths intact so the extended index finger stands clearly proud.
                val fold = clampedPoint
                ang1 = baseSplayAngle * (1f - fold) + palmDir * 0.55f * fold
                ang2 = ang1 + palmDir * (0.28f * curl + 1.38f * fold)
                ang3 = ang2 + palmDir * (0.30f * curl + 0.72f * fold)
            } else {
                val pointAimAngle = if (spec.id == FingerId.INDEX) -palmDir * 0.08f * clampedPoint else 0f
                ang1 = baseSplayAngle + pointAimAngle + palmDir * curl * 0.07f
                ang2 = ang1 + palmDir * curl * 0.16f
                ang3 = ang2 + palmDir * curl * 0.22f
            }

            val (pip, dip, tip) = buildChain(
                mcp = mcp,
                seg1 = segTotal * 0.46f,
                seg2 = segTotal * 0.31f,
                seg3 = segTotal * 0.23f,
                ang1Rad = ang1,
                ang2Rad = ang2,
                ang3Rad = ang3
            )

            val baseW = handWidth * spec.widthNorm
            fingers.add(
                FingerPose(
                    id = spec.id,
                    mcp = mcp,
                    pip = pip,
                    dip = dip,
                    tip = tip,
                    baseWidth = baseW,
                    midWidth = baseW * 0.83f,
                    tipWidth = baseW * 0.62f,
                    curlAmount = curl,
                    totalLength = dist(mcp, pip) + dist(pip, dip) + dist(dip, tip)
                )
            )
        }

        return HandAnatomyPose(
            isLeftHand = isLeftHand,
            wrist = wristOrigin,
            wristAngleDeg = wristAngleDeg,
            openness = clampedOpen,
            palmWidth = palmHalfW * 2f,
            palmHeight = palmBottom - palmTop,
            fingers = fingers,
            pointBlend = clampedPoint
        )
    }

    data class ShoulderPosturePose(
        val leftShoulderLiftNorm: Float,
        val rightShoulderLiftNorm: Float,
        val leftUpperArmSwingDeg: Float,
        val rightUpperArmSwingDeg: Float,
        val torsoBreathExpansion: Float,
        val torsoSpeakLeanDeg: Float
    )

    const val MESH_COLS = 18
    const val MESH_ROWS = 26
    const val MESH_VERTEX_COUNT = (MESH_COLS + 1) * (MESH_ROWS + 1)

    fun computeHeadExpressionPose(
        intent: HindiGestureIntent,
        mood: AartiMoodMode,
        isSpeaking: Boolean,
        breathPhase: Float,
        weightShiftPhase: Float,
        handGracePhase: Float,
        fingerFlowPhase: Float,
        speechGestureWeight: Float,
        mouthOpen: Float
    ): HeadExpressionPose {
        val weightBias = sin(weightShiftPhase)
        val clampedSpeech = speechGestureWeight.coerceIn(0f, 1f)
        val clampedMouth = mouthOpen.coerceIn(0f, 1f)

        val rawRoll = when (intent) {
            HindiGestureIntent.WELCOME_GREETING -> -0.95f + sin(handGracePhase * 1.2f) * 0.70f
            HindiGestureIntent.EXPLAINING_DETAIL -> sin(handGracePhase * 1.35f) * 0.95f * clampedSpeech + weightBias * 0.30f
            HindiGestureIntent.POINTING_GUIDE -> 0.85f + sin(handGracePhase * 0.95f) * 0.35f
            HindiGestureIntent.HEART_CARING -> -1.15f + sin(handGracePhase * 0.9f) * 0.55f
            HindiGestureIntent.JOYFUL_EMPHASIS -> sin(handGracePhase * 1.55f) * 1.15f
            HindiGestureIntent.EMPATHY_COMFORT -> 0.85f + sin(handGracePhase * 0.7f) * 0.35f
            HindiGestureIntent.GENTLE_LISTEN -> -1.05f + weightBias * 0.32f
            HindiGestureIntent.THOUGHTFUL -> 0.95f + weightBias * 0.30f
            HindiGestureIntent.OPEN_EXPLAIN -> sin(handGracePhase * 1.25f) * 0.82f * clampedSpeech + weightBias * 0.35f
            HindiGestureIntent.CALM_IDLE -> weightBias * 0.55f
        }

        val rawYaw = (weightBias * 1.75f) + when (intent) {
            HindiGestureIntent.WELCOME_GREETING -> sin(handGracePhase * 1.1f) * 1.45f
            HindiGestureIntent.EXPLAINING_DETAIL -> sin(handGracePhase * 1.2f) * 1.55f * clampedSpeech
            HindiGestureIntent.POINTING_GUIDE -> 1.35f * clampedSpeech
            HindiGestureIntent.JOYFUL_EMPHASIS -> sin(handGracePhase * 1.4f) * 1.65f
            HindiGestureIntent.OPEN_EXPLAIN -> sin(handGracePhase * 1.05f) * 1.35f * clampedSpeech
            HindiGestureIntent.THOUGHTFUL -> 1.15f
            else -> sin(handGracePhase * 0.85f) * 0.75f * clampedSpeech
        }

        val rawPitch = when (intent) {
            HindiGestureIntent.WELCOME_GREETING -> 0.85f + sin(fingerFlowPhase * 1.4f) * 0.95f * clampedSpeech
            HindiGestureIntent.EXPLAINING_DETAIL -> 0.35f + sin(fingerFlowPhase * 1.6f) * 1.15f * clampedSpeech
            HindiGestureIntent.POINTING_GUIDE -> 0.65f + sin(fingerFlowPhase * 1.15f) * 0.55f * clampedSpeech
            HindiGestureIntent.HEART_CARING -> 0.70f + sin(breathPhase) * 0.55f
            HindiGestureIntent.JOYFUL_EMPHASIS -> 0.55f + sin(fingerFlowPhase * 1.75f) * 1.15f * clampedSpeech
            HindiGestureIntent.EMPATHY_COMFORT -> -0.95f + sin(breathPhase) * 0.35f
            HindiGestureIntent.GENTLE_LISTEN -> 1.25f + sin(breathPhase) * 0.35f
            HindiGestureIntent.THOUGHTFUL -> -0.55f + sin(breathPhase) * 0.30f
            HindiGestureIntent.OPEN_EXPLAIN -> sin(fingerFlowPhase * 1.55f) * 1.10f * clampedSpeech
            HindiGestureIntent.CALM_IDLE -> sin(breathPhase) * 0.42f
        }

        val isSad = mood == AartiMoodMode.SAD || intent == HindiGestureIntent.EMPATHY_COMFORT
        val isWarmSmile = !isSad && (
            mood == AartiMoodMode.HAPPY ||
                mood == AartiMoodMode.LOVE ||
                intent == HindiGestureIntent.WELCOME_GREETING ||
                intent == HindiGestureIntent.HEART_CARING ||
                intent == HindiGestureIntent.JOYFUL_EMPHASIS ||
                intent == HindiGestureIntent.EXPLAINING_DETAIL
            )

        val browLift = when {
            isSad -> -0.24f
            mood == AartiMoodMode.HERO -> 0.24f
            intent == HindiGestureIntent.WELCOME_GREETING || intent == HindiGestureIntent.JOYFUL_EMPHASIS ->
                0.28f + clampedMouth * 0.24f
            intent == HindiGestureIntent.POINTING_GUIDE || intent == HindiGestureIntent.EXPLAINING_DETAIL ->
                0.22f + clampedMouth * 0.22f
            isSpeaking -> 0.18f + clampedMouth * 0.24f
            isWarmSmile -> 0.20f
            else -> 0.08f
        }

        val baseWarmth = when {
            mood == AartiMoodMode.LOVE || intent == HindiGestureIntent.HEART_CARING -> 0.21f
            isSad -> 0.05f
            mood == AartiMoodMode.HERO -> 0.11f
            else -> 0.15f
        }
        val smileIntensity = when {
            isSad -> 0f
            intent == HindiGestureIntent.JOYFUL_EMPHASIS -> 0.44f
            intent == HindiGestureIntent.WELCOME_GREETING || intent == HindiGestureIntent.HEART_CARING -> 0.40f
            isWarmSmile -> 0.38f
            else -> 0.26f
        } + 0.06f * sin(breathPhase)

        return HeadExpressionPose(
            neckRollDeg = rawRoll.coerceIn(-MAX_HEAD_ROLL_DEG, MAX_HEAD_ROLL_DEG),
            neckPitchDeg = rawPitch.coerceIn(-MAX_HEAD_PITCH_DEG, MAX_HEAD_PITCH_DEG),
            neckYawDeg = rawYaw.coerceIn(-MAX_HEAD_YAW_DEG, MAX_HEAD_YAW_DEG),
            browLift = browLift.coerceIn(-0.35f, 0.60f),
            smileIntensity = smileIntensity.coerceIn(0f, 0.52f),
            cheekWarmth = (baseWarmth + if (isSpeaking) clampedMouth * 0.06f else 0f).coerceIn(0.03f, 0.30f),
            isSadBrow = isSad,
            isWarmEyeSmile = isWarmSmile
        )
    }

    /**
     * Synchronizes subtle chest breathing, shoulder lift, and asymmetric upper-arm conversational
     * poise across speaking, listening, thinking, idle, and all four mood modes.
     */
    fun computeShoulderPosturePose(
        intent: HindiGestureIntent,
        mood: AartiMoodMode,
        isSpeaking: Boolean,
        breathPhase: Float,
        weightShiftPhase: Float,
        handGracePhase: Float,
        speechGestureWeight: Float,
        mouthOpen: Float
    ): ShoulderPosturePose {
        val clampedSpeech = speechGestureWeight.coerceIn(0f, 1f)
        val clampedMouth = mouthOpen.coerceIn(0f, 1f)
        val breathSin = sin(breathPhase)
        val weightBias = sin(weightShiftPhase)

        val moodActivity = when (mood) {
            AartiMoodMode.HAPPY -> 1.05f
            AartiMoodMode.HERO -> 1.12f
            AartiMoodMode.LOVE -> 0.88f
            AartiMoodMode.SAD -> 0.56f
        }
        val speechPulse = if (isSpeaking) (0.35f + 0.65f * clampedMouth) * clampedSpeech else 0f

        val baseBreathLift = -0.0014f * breathSin
        val speakAsym = sin(handGracePhase * 1.15f) * 0.0016f * speechPulse * moodActivity
        val leftLift = (baseBreathLift + speakAsym - speechPulse * 0.0008f).coerceIn(-0.0038f, 0.0038f)
        val rightLift = (baseBreathLift - speakAsym * 0.85f - speechPulse * 0.0012f).coerceIn(-0.0038f, 0.0038f)

        val rawLeftUpperSwing = (0.35f * sin(handGracePhase * 0.85f) + 1.15f * speechPulse * moodActivity)
            .coerceIn(-2.2f, 2.2f)
        val rawRightUpperSwing = (-0.35f * sin(handGracePhase * 0.85f + 0.7f) - 1.35f * speechPulse * moodActivity)
            .coerceIn(-2.2f, 2.2f)

        val intentForwardLean = when (intent) {
            HindiGestureIntent.GENTLE_LISTEN -> 0.9f
            HindiGestureIntent.HEART_CARING -> 0.7f
            HindiGestureIntent.EMPATHY_COMFORT -> 0.6f
            HindiGestureIntent.POINTING_GUIDE -> 0.5f * speechPulse
            else -> 0.35f * speechPulse
        }
        val chestExpand = 1.0f + 0.0048f * breathSin + (0.0018f * speechPulse * moodActivity)

        return ShoulderPosturePose(
            leftShoulderLiftNorm = leftLift,
            rightShoulderLiftNorm = rightLift,
            leftUpperArmSwingDeg = rawLeftUpperSwing,
            rightUpperArmSwingDeg = rawRightUpperSwing,
            torsoBreathExpansion = chestExpand.coerceIn(0.992f, 1.012f),
            torsoSpeakLeanDeg = (intentForwardLean + weightBias * 0.35f).coerceIn(-1.4f, 1.4f)
        )
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /**
     * Generates a smooth, gap-free, non-folding `(MESH_COLS + 1) * (MESH_ROWS + 1)` 2D vertex mesh
     * for [android.graphics.Canvas.drawBitmapMesh] over the segmented photographic arm+hand crop.
     *
     * Hierarchy (strictly zero detached joints):
     * 1. Upper shoulder border stays locked (`weight = 0`) to torso hoodie pixels.
     * 2. Upper arm follows shoulder breathing/conversational lift & micro-swing.
     * 3. Forearm smoothly pivots at the photographic elbow (`elbowAngleDeg`).
     * 4. Hand smoothly rotates at the photographic wrist (`wristAngleDeg`), performs 3D palm turn
     *    foreshortening/expansion (`openness`), and softly articulates all five fingers in sync
     *    with [fingerFlowPhase], [speechGestureWeight], and [pointBlend] without texture distortion.
     */
    fun computeArmMeshVertices(
        isLeftHand: Boolean,
        cropU0: Float,
        cropU1: Float,
        cropV0: Float,
        cropV1: Float,
        imgLeft: Float,
        imgTop: Float,
        imgW: Float,
        imgH: Float,
        armPose: ArmRigPose,
        elbowAngleDeg: Float,
        wristAngleDeg: Float,
        openness: Float,
        pointBlend: Float,
        fingerFlowPhase: Float,
        speechGestureWeight: Float,
        shoulderLiftNorm: Float,
        upperArmSwingDeg: Float
    ): FloatArray {
        val verts = FloatArray(MESH_VERTEX_COUNT * 2)
        val clampedOpen = openness.coerceIn(0.14f, 0.96f)
        val clampedPoint = pointBlend.coerceIn(0f, 1f)
        val clampedSpeech = speechGestureWeight.coerceIn(0f, 1f)

        val shoulderV = if (isLeftHand) LEFT_SHOULDER_Y else RIGHT_SHOULDER_Y
        val elbowV = if (isLeftHand) LEFT_ELBOW_Y else RIGHT_ELBOW_Y
        val wristV = if (isLeftHand) LEFT_WRIST_Y else RIGHT_WRIST_Y
        val wristU = if (isLeftHand) LEFT_WRIST_X else RIGHT_WRIST_X

        // Photographed fingertip extent in normalized image Y
        val handTipV = if (isLeftHand) 0.532f else 0.521f
        val fingerStartV = wristV + 0.015f
        val fingerSpanV = (handTipV - fingerStartV).coerceAtLeast(0.02f)

        // Medial-to-lateral X center & half-span of the photographed hand (for 5-digit phase mapping)
        val handCenterU = if (isLeftHand) 0.310f else 0.664f
        val handHalfSpanU = if (isLeftHand) 0.032f else 0.035f
        val palmDir = if (isLeftHand) 1f else -1f

        val liftPx = shoulderLiftNorm * imgH
        val baseShoulder = armPose.shoulder
        val baseElbow = armPose.elbow
        val baseWrist = armPose.wristRest

        // Subtle 3D palm pronation/supination width modulation & palm lift
        val palmTurnWidthScale = 1.0f + (clampedOpen - 0.34f) * 0.11f * (0.40f + 0.60f * clampedSpeech)
        val palmPhaseSkew = sin(fingerFlowPhase * 0.92f) * 0.0028f * (0.30f + 0.70f * clampedSpeech) * imgW

        var idx = 0
        for (row in 0..MESH_ROWS) {
            val rowT = row.toFloat() / MESH_ROWS.toFloat()
            val v = cropV0 + rowT * (cropV1 - cropV0)

            val shoulderLockWeight = smoothstep(shoulderV + 0.004f, shoulderV + 0.058f, v)
            val elbowWeight = smoothstep(elbowV - 0.024f, elbowV + 0.024f, v)
            val wristWeight = smoothstep(wristV - 0.011f, wristV + 0.011f, v)
            val palmWeight = smoothstep(wristV + 0.003f, wristV + 0.024f, v)
            val fingerProgress = ((v - fingerStartV) / fingerSpanV).coerceIn(0f, 1f)
            val fingerEase = fingerProgress * fingerProgress

            for (col in 0..MESH_COLS) {
                val colT = col.toFloat() / MESH_COLS.toFloat()
                val u = cropU0 + colT * (cropU1 - cropU0)

                var px = imgLeft + u * imgW
                var py = imgTop + v * imgH

                // 1. Subtle 3D palm breadth & natural 5-finger conversational articulation
                if (palmWeight > 0.001f) {
                    // digitNorm: 0 = medial thumb edge, 1 = lateral pinky edge
                    val medialOffset = (u - handCenterU) * palmDir
                    val digitNorm = ((0.5f - medialOffset / (handHalfSpanU * 2f))).coerceIn(0f, 1f)

                    // Palm openness lateral breath & gentle skew turn
                    val centerPx = imgLeft + handCenterU * imgW
                    val lateralFromCenter = px - centerPx
                    px = centerPx + lateralFromCenter * (1f + (palmTurnWidthScale - 1f) * palmWeight) +
                        palmPhaseSkew * palmWeight

                    if (fingerProgress > 0.001f) {
                        // Four staggered digit waves (Thumb/Index/Middle/Ring/Pinky)
                        val digitPhase = fingerFlowPhase + digitNorm * 1.42f
                        val flexWave = sin(digitPhase) * (0.35f + 0.65f * clampedSpeech)

                        // Pointing pose on right hand: medial index (digitNorm in 0.22..0.46) reaches cleanly
                        // while lateral digits (middle/ring/pinky) curl slightly inward.
                        val isRightIndexBand = !isLeftHand && digitNorm in 0.20f..0.48f
                        val isRightOuterBand = !isLeftHand && digitNorm > 0.48f
                        val pointReachDy = when {
                            clampedPoint <= 0.01f -> 0f
                            isRightIndexBand -> 0.0065f * clampedPoint * imgH
                            isRightOuterBand -> -0.0075f * clampedPoint * imgH
                            else -> -0.0025f * clampedPoint * imgH
                        }

                        // Subtle natural vertical reach / curl & horizontal splay per finger
                        val openCurlDy = ((clampedOpen - 0.34f) * 0.0065f + flexWave * 0.0042f) * imgH
                        val clampedLocalDy = (openCurlDy + pointReachDy).coerceIn(-0.012f * imgH, 0.011f * imgH)

                        // Gentle natural finger spread outward during open talking gestures
                        val spreadStrength = (clampedOpen - 0.30f) * 0.0045f + flexWave * 0.0018f
                        val splayDx = (u - wristU) * imgW * (spreadStrength / 0.032f).coerceIn(-0.08f, 0.12f)

                        px += splayDx * fingerEase
                        py += clampedLocalDy * fingerEase
                    }
                }

                var pt = Offset(px, py)

                // 2. Hierarchical Wrist Rotation around wrist pivot (keeps cuff-to-wrist locked)
                if (wristWeight > 0.001f) {
                    pt = rotatePoint(pt, baseWrist, wristAngleDeg * wristWeight)
                }

                // 3. Hierarchical Elbow Rotation around elbow pivot (preserves forearm length)
                if (elbowWeight > 0.001f) {
                    pt = rotatePoint(pt, baseElbow, elbowAngleDeg * elbowWeight)
                }

                // 4. Synchronized Shoulder Breathing Lift & Upper-Arm Conversational Swing
                if (shoulderLockWeight > 0.001f) {
                    pt = rotatePoint(pt, baseShoulder, upperArmSwingDeg * shoulderLockWeight)
                    pt = Offset(pt.x, pt.y + liftPx * shoulderLockWeight)
                }

                verts[idx++] = pt.x
                verts[idx++] = pt.y
            }
        }
        return verts
    }
}
