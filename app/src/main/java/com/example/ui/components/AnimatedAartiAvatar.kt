package com.example.ui.components

import android.graphics.Paint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.controller.AartiMoodMode
import com.example.ui.AssistantState
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val AVATAR_IMAGE_ASPECT = AartiHumanKinematics.AVATAR_ASPECT_RATIO

private const val LEFT_EYE_X = 0.431f
private const val LEFT_EYE_Y = 0.091f
private const val LEFT_EYE_W = 0.029f
private const val LEFT_EYE_H = 0.0108f

private const val RIGHT_EYE_X = 0.501f
private const val RIGHT_EYE_Y = 0.097f
private const val RIGHT_EYE_W = 0.030f
private const val RIGHT_EYE_H = 0.0108f

private const val FACE_TILT_DEG = 8.5f

private const val LEFT_BROW_X = 0.431f
private const val LEFT_BROW_Y = 0.0785f
private const val RIGHT_BROW_X = 0.502f
private const val RIGHT_BROW_Y = 0.0840f

private const val MOUTH_X = 0.450f
private const val MOUTH_Y = 0.1285f
private const val MOUTH_W = 0.030f
private const val MOUTH_H = 0.0092f

private const val LEFT_CHEEK_X = 0.415f
private const val LEFT_CHEEK_Y = 0.111f
private const val RIGHT_CHEEK_X = 0.496f
private const val RIGHT_CHEEK_Y = 0.118f

/**
 * Full-body live animated 3D Aarti character preserving her exact face, hairstyle, blue hoodie
 * outfit, and authentic photographic 5-finger hands with:
 * - Zero ghosting, zero flat cartoon polygon hands, zero transparent thigh notches
 * - Continuous hierarchical 18x26 skeletal mesh rigging from shoulders -> elbows -> cuffs -> wrists
 *   -> palms -> 5 articulated fingers using the real photographic pixels of `img_aarti_avatar.png`
 * - Natural left/right conversational coordination, wrist rotation, 3D palm turn, and subtle finger
 *   motion matched to speech rhythm & mood (Happy, Sad, Love, Hero)
 * - Synchronized shoulder lift, torso breathing, head poise, blinking eyes, gaze, and lip-sync.
 */
@Composable
fun AnimatedAartiAvatar(
    assistantState: AssistantState,
    isListening: Boolean,
    isPlayingAudio: Boolean,
    rmsVolume: Float,
    speechAmplitude: Float,
    activeMood: AartiMoodMode = AartiMoodMode.HAPPY,
    isNeonLightsEnabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    spokenText: String = ""
) {
    val context = LocalContext.current
    val rigBitmaps = remember(context) {
        AartiAvatarRigAssets.getOrCreate(context.resources, R.drawable.img_aarti_avatar)
    }
    val baseBodyImage = remember(rigBitmaps) {
        rigBitmaps?.baseBodyBitmap?.asImageBitmap()
    }
    val meshPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            isDither = true
        }
    }

    val isSpeaking = isPlayingAudio || assistantState == AssistantState.SPEAKING
    val isActivelyListening = isListening || assistantState == AssistantState.LISTENING
    val isThinking = assistantState == AssistantState.THINKING && !isSpeaking && !isActivelyListening

    val gestureIntent = remember(spokenText, activeMood, isSpeaking, isActivelyListening, isThinking) {
        AartiHumanKinematics.classifyHindiGestureIntent(
            spokenText = spokenText,
            mood = activeMood,
            isSpeaking = isSpeaking,
            isListening = isActivelyListening,
            isThinking = isThinking
        )
    }

    val moodColor by animateColorAsState(
        targetValue = activeMood.primaryColor,
        animationSpec = tween(durationMillis = 500),
        label = "mood_primary_glow"
    )
    val moodSecondary by animateColorAsState(
        targetValue = activeMood.secondaryColor,
        animationSpec = tween(durationMillis = 500),
        label = "mood_secondary_glow"
    )

    val voiceActivity = when {
        isSpeaking -> speechAmplitude.coerceIn(0.16f, 1f)
        isActivelyListening -> (0.24f + rmsVolume * 0.52f).coerceIn(0.20f, 0.82f)
        isThinking -> 0.30f
        else -> 0.08f
    }

    val smoothVoiceEnergy by animateFloatAsState(
        targetValue = voiceActivity,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "aarti_voice_energy"
    )

    // Non-repetitive harmonic clocks with prime-related durations
    val infiniteTransition = rememberInfiniteTransition(label = "aarti_realistic_human_motion")

    val breathPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "calm_breath_phase"
    )

    val weightShiftPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "weight_shift_phase"
    )

    val handGracePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "hand_grace_phase"
    )

    val fingerFlowPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "finger_flow_phase"
    )

    val speechGestureWeight by animateFloatAsState(
        targetValue = if (isSpeaking) (0.56f + smoothVoiceEnergy * 0.44f) else 0f,
        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
        label = "aarti_speech_gesture_weight"
    )

    val activeSpeakingMouthCadence = if (isSpeaking && speechAmplitude <= 0.03f) {
        (0.20f + 0.42f * abs(sin(fingerFlowPhase * 4.2f))).coerceIn(0f, 0.74f)
    } else {
        speechAmplitude
    }
    val mouthOpen by animateFloatAsState(
        targetValue = if (isSpeaking) activeSpeakingMouthCadence.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 70),
        label = "aarti_lip_sync"
    )

    // Organic single and occasional soft double blinking
    val blinkProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(Random.nextLong(2800L, 5000L))
            blinkProgress.animateTo(1f, animationSpec = tween(durationMillis = 85))
            blinkProgress.animateTo(0f, animationSpec = tween(durationMillis = 130))
            if (Random.nextFloat() < 0.22f) {
                delay(165L)
                blinkProgress.animateTo(1f, animationSpec = tween(durationMillis = 80))
                blinkProgress.animateTo(0f, animationSpec = tween(durationMillis = 120))
            }
        }
    }

    // Gentle, attentive gaze contact strictly inside iris bounds
    var targetGazeX by remember { mutableFloatStateOf(0f) }
    var targetGazeY by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(assistantState, isActivelyListening, isSpeaking, activeMood) {
        while (true) {
            when {
                isThinking -> {
                    targetGazeX = 0.20f
                    targetGazeY = -0.16f
                    delay(1800L)
                    targetGazeX = -0.14f
                    targetGazeY = -0.10f
                    delay(1800L)
                }
                isActivelyListening -> {
                    targetGazeX = 0f
                    targetGazeY = 0f
                    delay(2100L)
                }
                isSpeaking -> {
                    targetGazeX = (Random.nextFloat() - 0.5f) * 0.16f
                    targetGazeY = (Random.nextFloat() - 0.5f) * 0.12f
                    delay(1650L)
                }
                else -> {
                    targetGazeX = (Random.nextFloat() - 0.5f) * 0.12f
                    targetGazeY = if (activeMood == AartiMoodMode.SAD) 0.09f else 0f
                    delay(3200L)
                }
            }
        }
    }

    val smoothGazeX by animateFloatAsState(
        targetValue = targetGazeX,
        animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
        label = "eye_gaze_x"
    )
    val smoothGazeY by animateFloatAsState(
        targetValue = targetGazeY,
        animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
        label = "eye_gaze_y"
    )

    // Synchronized upper-body, shoulder, and head orientation
    val shoulderPose = AartiHumanKinematics.computeShoulderPosturePose(
        intent = gestureIntent,
        mood = activeMood,
        isSpeaking = isSpeaking,
        breathPhase = breathPhase,
        weightShiftPhase = weightShiftPhase,
        handGracePhase = handGracePhase,
        speechGestureWeight = speechGestureWeight,
        mouthOpen = mouthOpen
    )

    val weightBias = sin(weightShiftPhase)
    val bodyWeightShiftX = weightBias * 2.1f
    val breathVerticalPx = -0.90f * sin(breathPhase) - abs(cos(weightShiftPhase)) * 0.85f

    val headPose = AartiHumanKinematics.computeHeadExpressionPose(
        intent = gestureIntent,
        mood = activeMood,
        isSpeaking = isSpeaking,
        breathPhase = breathPhase,
        weightShiftPhase = weightShiftPhase,
        handGracePhase = handGracePhase,
        fingerFlowPhase = fingerFlowPhase,
        speechGestureWeight = speechGestureWeight,
        mouthOpen = mouthOpen
    )

    val smoothBodyTilt by animateFloatAsState(
        targetValue = headPose.neckRollDeg,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "body_tilt"
    )
    val smoothBodyYawDeg by animateFloatAsState(
        targetValue = headPose.neckYawDeg,
        animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing),
        label = "body_3d_yaw"
    )
    val smoothBodyPitchDeg by animateFloatAsState(
        targetValue = (headPose.neckPitchDeg + shoulderPose.torsoSpeakLeanDeg)
            .coerceIn(-AartiHumanKinematics.MAX_HEAD_PITCH_DEG, AartiHumanKinematics.MAX_HEAD_PITCH_DEG),
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "body_3d_pitch"
    )
    val smoothLeftShoulderLift by animateFloatAsState(
        targetValue = shoulderPose.leftShoulderLiftNorm,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "left_shoulder_lift"
    )
    val smoothRightShoulderLift by animateFloatAsState(
        targetValue = shoulderPose.rightShoulderLiftNorm,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "right_shoulder_lift"
    )
    val smoothLeftUpperSwing by animateFloatAsState(
        targetValue = shoulderPose.leftUpperArmSwingDeg,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "left_upper_swing"
    )
    val smoothRightUpperSwing by animateFloatAsState(
        targetValue = shoulderPose.rightUpperArmSwingDeg,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "right_upper_swing"
    )

    val stateLabel = when {
        isSpeaking -> "Speaking"
        isActivelyListening -> "Listening"
        isThinking -> "Thinking"
        else -> null
    }

    Box(
        modifier = modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .semantics {
                contentDescription = "Aarti Full Body 3D AI Assistant, ${activeMood.title}, ${stateLabel ?: "Ready"}"
            }
            .testTag("aarti_character_center_view"),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val boxW = constraints.maxWidth.toFloat().coerceAtLeast(1f)
            val boxH = constraints.maxHeight.toFloat().coerceAtLeast(1f)

            val imgH = minOf(boxH, boxW / AVATAR_IMAGE_ASPECT)
            val imgW = imgH * AVATAR_IMAGE_ASPECT
            val imgLeft = (boxW - imgW) / 2f
            val imgTop = (boxH - imgH) / 2f

            val rawLeftArm = AartiHumanKinematics.computeArmRigPose(
                isLeftHand = true,
                imgLeft = imgLeft,
                imgTop = imgTop,
                imgW = imgW,
                imgH = imgH,
                intent = gestureIntent,
                breathPhase = breathPhase,
                weightShiftPhase = weightShiftPhase,
                handGracePhase = handGracePhase,
                fingerFlowPhase = fingerFlowPhase,
                speechGestureWeight = speechGestureWeight,
                mouthOpen = mouthOpen
            )
            val rawRightArm = AartiHumanKinematics.computeArmRigPose(
                isLeftHand = false,
                imgLeft = imgLeft,
                imgTop = imgTop,
                imgW = imgW,
                imgH = imgH,
                intent = gestureIntent,
                breathPhase = breathPhase,
                weightShiftPhase = weightShiftPhase,
                handGracePhase = handGracePhase,
                fingerFlowPhase = fingerFlowPhase,
                speechGestureWeight = speechGestureWeight,
                mouthOpen = mouthOpen
            )

            val smoothLeftElbowDeg by animateFloatAsState(
                targetValue = rawLeftArm.elbowAngleDeg,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                label = "left_elbow_deg"
            )
            val smoothRightElbowDeg by animateFloatAsState(
                targetValue = rawRightArm.elbowAngleDeg,
                animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
                label = "right_elbow_deg"
            )
            val smoothLeftWristDeg by animateFloatAsState(
                targetValue = rawLeftArm.wristAngleDeg,
                animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
                label = "left_wrist_deg"
            )
            val smoothRightWristDeg by animateFloatAsState(
                targetValue = rawRightArm.wristAngleDeg,
                animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
                label = "right_wrist_deg"
            )
            val smoothLeftOpenness by animateFloatAsState(
                targetValue = rawLeftArm.hand.openness,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                label = "left_hand_openness"
            )
            val smoothRightOpenness by animateFloatAsState(
                targetValue = rawRightArm.hand.openness,
                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                label = "right_hand_openness"
            )
            val smoothRightPointBlend by animateFloatAsState(
                targetValue = rawRightArm.hand.pointBlend,
                animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
                label = "right_hand_point_blend"
            )

            val leftArmVerts = AartiHumanKinematics.computeArmMeshVertices(
                isLeftHand = true,
                cropU0 = AartiAvatarRigAssets.LEFT_ARM_U0,
                cropU1 = AartiAvatarRigAssets.LEFT_ARM_U1,
                cropV0 = AartiAvatarRigAssets.LEFT_ARM_V0,
                cropV1 = AartiAvatarRigAssets.LEFT_ARM_V1,
                imgLeft = imgLeft,
                imgTop = imgTop,
                imgW = imgW,
                imgH = imgH,
                armPose = rawLeftArm,
                elbowAngleDeg = smoothLeftElbowDeg,
                wristAngleDeg = smoothLeftWristDeg,
                openness = smoothLeftOpenness,
                pointBlend = 0f,
                fingerFlowPhase = fingerFlowPhase,
                speechGestureWeight = speechGestureWeight,
                shoulderLiftNorm = smoothLeftShoulderLift,
                upperArmSwingDeg = smoothLeftUpperSwing
            )
            val rightArmVerts = AartiHumanKinematics.computeArmMeshVertices(
                isLeftHand = false,
                cropU0 = AartiAvatarRigAssets.RIGHT_ARM_U0,
                cropU1 = AartiAvatarRigAssets.RIGHT_ARM_U1,
                cropV0 = AartiAvatarRigAssets.RIGHT_ARM_V0,
                cropV1 = AartiAvatarRigAssets.RIGHT_ARM_V1,
                imgLeft = imgLeft,
                imgTop = imgTop,
                imgW = imgW,
                imgH = imgH,
                armPose = rawRightArm,
                elbowAngleDeg = smoothRightElbowDeg,
                wristAngleDeg = smoothRightWristDeg,
                openness = smoothRightOpenness,
                pointBlend = smoothRightPointBlend,
                fingerFlowPhase = fingerFlowPhase + 0.82f,
                speechGestureWeight = speechGestureWeight,
                shoulderLiftNorm = smoothRightShoulderLift,
                upperArmSwingDeg = smoothRightUpperSwing
            )

            // Ambient floor shadow & optional neon mood aura
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (isNeonLightsEnabled) {
                    val auraCenter = Offset(imgLeft + imgW * 0.50f + bodyWeightShiftX * 0.35f, imgTop + imgH * 0.40f)
                    val auraRadius = imgW * (0.70f + smoothVoiceEnergy * 0.14f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                moodColor.copy(alpha = 0.19f + smoothVoiceEnergy * 0.14f),
                                moodSecondary.copy(alpha = 0.10f + smoothVoiceEnergy * 0.09f),
                                Color.Transparent
                            ),
                            center = auraCenter,
                            radius = auraRadius
                        ),
                        radius = auraRadius,
                        center = auraCenter
                    )
                }

                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            moodColor.copy(alpha = 0.34f),
                            Color(0xFF9D4EDD).copy(alpha = 0.16f),
                            Color.Transparent
                        ),
                        center = Offset(imgLeft + imgW * 0.55f, imgTop + imgH * 0.985f),
                        radius = imgW * 0.32f
                    ),
                    topLeft = Offset(imgLeft + imgW * 0.29f, imgTop + imgH * 0.962f),
                    size = Size(imgW * 0.54f, imgH * 0.036f)
                )
            }

            // FULL-BODY CHARACTER ROOT (body, face, eyes, lips, sleeves, wrists & real hands share exact transform)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0.54f, 0.96f)
                        cameraDistance = 15f * density
                        scaleX = shoulderPose.torsoBreathExpansion
                        scaleY = shoulderPose.torsoBreathExpansion
                        translationX = bodyWeightShiftX
                        translationY = breathVerticalPx
                        rotationZ = smoothBodyTilt
                        rotationY = smoothBodyYawDeg
                        rotationX = smoothBodyPitchDeg
                    }
            ) {
                // 1. Clean segmented photographic body (torso, head, shorts, seamless healed thighs, legs)
                if (baseBodyImage != null) {
                    Image(
                        bitmap = baseBodyImage,
                        contentDescription = "Aarti Full Body 3D Assistant",
                        modifier = Modifier.fillMaxSize(),
                        alignment = Alignment.Center,
                        contentScale = ContentScale.Fit
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_aarti_avatar),
                        contentDescription = "Aarti Full Body 3D Assistant",
                        modifier = Modifier.fillMaxSize(),
                        alignment = Alignment.Center,
                        contentScale = ContentScale.Fit
                    )
                }

                // 2. Photorealistic deformable mesh arms, sleeves, wrists, palms & 5 fingers + aligned face overlays
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (rigBitmaps != null && !rigBitmaps.leftArmBitmap.isRecycled && !rigBitmaps.rightArmBitmap.isRecycled) {
                        drawIntoCanvas { canvas ->
                            val nc = canvas.nativeCanvas
                            nc.drawBitmapMesh(
                                rigBitmaps.leftArmBitmap,
                                AartiHumanKinematics.MESH_COLS,
                                AartiHumanKinematics.MESH_ROWS,
                                leftArmVerts,
                                0,
                                null,
                                0,
                                meshPaint
                            )
                            nc.drawBitmapMesh(
                                rigBitmaps.rightArmBitmap,
                                AartiHumanKinematics.MESH_COLS,
                                AartiHumanKinematics.MESH_ROWS,
                                rightArmVerts,
                                0,
                                null,
                                0,
                                meshPaint
                            )
                        }
                    }

                    val cheekColor = when {
                        headPose.isSadBrow -> Color(0xFF80D8FF)
                        activeMood == AartiMoodMode.HERO -> Color(0xFFFF5252)
                        else -> Color(0xFFFF7A9A)
                    }
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(cheekColor.copy(alpha = headPose.cheekWarmth), Color.Transparent),
                            center = Offset(imgLeft + imgW * LEFT_CHEEK_X, imgTop + imgH * LEFT_CHEEK_Y),
                            radius = imgW * 0.027f
                        ),
                        radius = imgW * 0.027f,
                        center = Offset(imgLeft + imgW * LEFT_CHEEK_X, imgTop + imgH * LEFT_CHEEK_Y)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(cheekColor.copy(alpha = headPose.cheekWarmth), Color.Transparent),
                            center = Offset(imgLeft + imgW * RIGHT_CHEEK_X, imgTop + imgH * RIGHT_CHEEK_Y),
                            radius = imgW * 0.027f
                        ),
                        radius = imgW * 0.027f,
                        center = Offset(imgLeft + imgW * RIGHT_CHEEK_X, imgTop + imgH * RIGHT_CHEEK_Y)
                    )

                    drawNaturalEye(
                        center = Offset(imgLeft + imgW * LEFT_EYE_X, imgTop + imgH * LEFT_EYE_Y),
                        eyeWidth = imgW * LEFT_EYE_W,
                        eyeHeight = imgH * LEFT_EYE_H,
                        tiltDeg = FACE_TILT_DEG,
                        gazeX = smoothGazeX,
                        gazeY = smoothGazeY,
                        blink = blinkProgress.value,
                        isWarmSmile = headPose.isWarmEyeSmile
                    )
                    drawNaturalEye(
                        center = Offset(imgLeft + imgW * RIGHT_EYE_X, imgTop + imgH * RIGHT_EYE_Y),
                        eyeWidth = imgW * RIGHT_EYE_W,
                        eyeHeight = imgH * RIGHT_EYE_H,
                        tiltDeg = FACE_TILT_DEG,
                        gazeX = smoothGazeX,
                        gazeY = smoothGazeY,
                        blink = blinkProgress.value,
                        isWarmSmile = headPose.isWarmEyeSmile
                    )

                    drawExpressiveEyebrow(
                        center = Offset(imgLeft + imgW * LEFT_BROW_X, imgTop + imgH * LEFT_BROW_Y),
                        browWidth = imgW * LEFT_EYE_W * 1.06f,
                        browHeight = imgH * LEFT_EYE_H * 0.54f,
                        tiltDeg = FACE_TILT_DEG,
                        isLeft = true,
                        liftAmount = headPose.browLift,
                        isSadMood = headPose.isSadBrow
                    )
                    drawExpressiveEyebrow(
                        center = Offset(imgLeft + imgW * RIGHT_BROW_X, imgTop + imgH * RIGHT_BROW_Y),
                        browWidth = imgW * RIGHT_EYE_W * 1.06f,
                        browHeight = imgH * RIGHT_EYE_H * 0.54f,
                        tiltDeg = FACE_TILT_DEG,
                        isLeft = false,
                        liftAmount = headPose.browLift,
                        isSadMood = headPose.isSadBrow
                    )

                    if (mouthOpen > 0.025f) {
                        drawAnimatedMouth(
                            center = Offset(imgLeft + imgW * MOUTH_X, imgTop + imgH * MOUTH_Y),
                            mouthWidth = imgW * MOUTH_W,
                            mouthHeight = imgH * MOUTH_H,
                            tiltDeg = FACE_TILT_DEG,
                            openAmount = mouthOpen
                        )
                    } else if (headPose.smileIntensity > 0.05f) {
                        drawGentleSmileGloss(
                            center = Offset(imgLeft + imgW * MOUTH_X, imgTop + imgH * MOUTH_Y),
                            mouthWidth = imgW * MOUTH_W,
                            mouthHeight = imgH * MOUTH_H,
                            tiltDeg = FACE_TILT_DEG,
                            smileIntensity = headPose.smileIntensity
                        )
                    }
                }
            }

            if (stateLabel != null) {
                val badgeColor = when {
                    isSpeaking -> moodColor
                    isActivelyListening -> Color(0xFF00F0FF)
                    else -> Color(0xFFFFD54F)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xDD130826),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.90f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 4.dp)
                        .semantics(mergeDescendants = true) {}
                ) {
                    Text(
                        text = when {
                            isSpeaking -> "● Speaking (${activeMood.emoji})"
                            isActivelyListening -> "● Listening"
                            else -> "✦ Thinking"
                        },
                        color = badgeColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        softWrap = false,
                        maxLines = 1,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                            .testTag("aarti_state_aura_indicator")
                    )
                }
            }
        }
    }
}
