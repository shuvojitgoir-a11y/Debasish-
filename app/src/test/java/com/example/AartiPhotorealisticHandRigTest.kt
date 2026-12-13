package com.example

import android.app.Application
import android.graphics.Color as AndroidColor
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.controller.AartiMoodMode
import com.example.ui.AssistantState
import com.example.ui.components.AartiAvatarRigAssets
import com.example.ui.components.AartiHumanKinematics
import com.example.ui.components.AnimatedAartiAvatar
import com.example.ui.components.HindiGestureIntent
import com.example.ui.theme.MyApplicationTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class AartiPhotorealisticHandRigTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `rig segmentation restores seamless thigh skin and extracts opaque 5-finger photographic hands`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val rig = AartiAvatarRigAssets.getOrCreate(app.resources, R.drawable.img_aarti_avatar)
        assertNotNull("Rig bitmaps must decode and build cleanly", rig)
        rig!!

        val w = rig.sourceWidth
        val h = rig.sourceHeight
        assertEquals(941, w)
        assertEquals(1672, h)
        assertEquals(w, rig.baseBodyBitmap.width)
        assertEquals(h, rig.baseBodyBitmap.height)

        // 1. Verify zero ghost left-hand pixels remain on baseBodyBitmap outer side
        var leftGhostPixels = 0
        for (yf in listOf(0.492f, 0.502f, 0.512f)) {
            val y = (yf * h).toInt()
            for (xf in listOf(0.285f, 0.300f, 0.315f, 0.328f)) {
                val a = AndroidColor.alpha(rig.baseBodyBitmap.getPixel((xf * w).toInt(), y))
                if (a > 20) leftGhostPixels++
            }
        }
        assertEquals("Base body must have zero residual left hand pixels", 0, leftGhostPixels)

        // 2. Verify right outer thigh behind hand is smoothly healed with warm photographic skin (no transparent hole)
        for (yf in listOf(0.472f, 0.485f, 0.500f, 0.515f)) {
            val y = (yf * h).toInt()
            val px = rig.baseBodyBitmap.getPixel((0.638f * w).toInt(), y)
            val a = AndroidColor.alpha(px)
            val r = AndroidColor.red(px)
            val b = AndroidColor.blue(px)
            assertTrue("Healed right thigh pixel at y=$yf must be opaque (alpha=$a)", a >= 230)
            assertTrue("Healed right thigh pixel at y=$yf must stay warm skin tone (r=$r, b=$b)", r > 175 && r > b)
        }

        // 3. Verify both cropped arm+hand bitmaps preserve solid opaque 5-finger photographic hands
        fun countOpaqueHandPixels(
            bmp: android.graphics.Bitmap,
            u0: Float,
            u1: Float,
            v0: Float,
            v1: Float,
            testU0: Float,
            testU1: Float,
            testV0: Float,
            testV1: Float
        ): Int {
            var count = 0
            val cw = bmp.width
            val ch = bmp.height
            val xStart = (((testU0 - u0) / (u1 - u0)) * cw).toInt().coerceIn(0, cw - 1)
            val xEnd = (((testU1 - u0) / (u1 - u0)) * cw).toInt().coerceIn(xStart, cw - 1)
            val yStart = (((testV0 - v0) / (v1 - v0)) * ch).toInt().coerceIn(0, ch - 1)
            val yEnd = (((testV1 - v0) / (v1 - v0)) * ch).toInt().coerceIn(yStart, ch - 1)
            for (y in yStart..yEnd) {
                for (x in xStart..xEnd) {
                    if (AndroidColor.alpha(bmp.getPixel(x, y)) > 220) count++
                }
            }
            return count
        }

        val leftOpaque = countOpaqueHandPixels(
            rig.leftArmBitmap,
            AartiAvatarRigAssets.LEFT_ARM_U0,
            AartiAvatarRigAssets.LEFT_ARM_U1,
            AartiAvatarRigAssets.LEFT_ARM_V0,
            AartiAvatarRigAssets.LEFT_ARM_V1,
            0.285f,
            0.336f,
            0.484f,
            0.522f
        )
        val rightOpaque = countOpaqueHandPixels(
            rig.rightArmBitmap,
            AartiAvatarRigAssets.RIGHT_ARM_U0,
            AartiAvatarRigAssets.RIGHT_ARM_U1,
            AartiAvatarRigAssets.RIGHT_ARM_V0,
            AartiAvatarRigAssets.RIGHT_ARM_V1,
            0.642f,
            0.692f,
            0.470f,
            0.512f
        )
        assertTrue("Left photographic hand crop must contain dense opaque pixels ($leftOpaque)", leftOpaque > 1800)
        assertTrue("Right photographic hand crop must contain dense opaque pixels ($rightOpaque)", rightOpaque > 1800)
    }

    @Test
    fun `arm mesh remains distortion-free locked at shoulder and distinct between talking and silent across all 4 modes`() {
        val imgLeft = 40f
        val imgTop = 20f
        val imgW = 360f
        val imgH = imgW / AartiHumanKinematics.AVATAR_ASPECT_RATIO

        val cols = AartiHumanKinematics.MESH_COLS
        val rows = AartiHumanKinematics.MESH_ROWS
        val stride = cols + 1

        for (mood in AartiMoodMode.entries) {
            for (isSpeaking in listOf(false, true)) {
                val intent = AartiHumanKinematics.classifyHindiGestureIntent(
                    spokenText = if (isSpeaking) "देखिए यहाँ समझिए, मैं हमेशा आपके साथ हूँ।" else "",
                    mood = mood,
                    isSpeaking = isSpeaking,
                    isListening = false,
                    isThinking = false
                )
                for (phase in listOf(0f, 1.1f, 2.4f, 3.8f, 5.1f)) {
                    val shoulder = AartiHumanKinematics.computeShoulderPosturePose(
                        intent = intent,
                        mood = mood,
                        isSpeaking = isSpeaking,
                        breathPhase = phase,
                        weightShiftPhase = phase * 0.7f,
                        handGracePhase = phase * 1.1f,
                        speechGestureWeight = if (isSpeaking) 0.9f else 0f,
                        mouthOpen = if (isSpeaking) 0.65f else 0f
                    )

                    for (isLeft in listOf(true, false)) {
                        val u0 = if (isLeft) AartiAvatarRigAssets.LEFT_ARM_U0 else AartiAvatarRigAssets.RIGHT_ARM_U0
                        val u1 = if (isLeft) AartiAvatarRigAssets.LEFT_ARM_U1 else AartiAvatarRigAssets.RIGHT_ARM_U1
                        val v0 = if (isLeft) AartiAvatarRigAssets.LEFT_ARM_V0 else AartiAvatarRigAssets.RIGHT_ARM_V0
                        val v1 = if (isLeft) AartiAvatarRigAssets.LEFT_ARM_V1 else AartiAvatarRigAssets.RIGHT_ARM_V1

                        val arm = AartiHumanKinematics.computeArmRigPose(
                            isLeftHand = isLeft,
                            imgLeft = imgLeft,
                            imgTop = imgTop,
                            imgW = imgW,
                            imgH = imgH,
                            intent = intent,
                            breathPhase = phase,
                            weightShiftPhase = phase * 0.7f,
                            handGracePhase = phase * 1.1f,
                            fingerFlowPhase = phase * 1.4f,
                            speechGestureWeight = if (isSpeaking) 0.9f else 0f,
                            mouthOpen = if (isSpeaking) 0.65f else 0f
                        )
                        val verts = AartiHumanKinematics.computeArmMeshVertices(
                            isLeftHand = isLeft,
                            cropU0 = u0,
                            cropU1 = u1,
                            cropV0 = v0,
                            cropV1 = v1,
                            imgLeft = imgLeft,
                            imgTop = imgTop,
                            imgW = imgW,
                            imgH = imgH,
                            armPose = arm,
                            elbowAngleDeg = arm.elbowAngleDeg,
                            wristAngleDeg = arm.wristAngleDeg,
                            openness = arm.hand.openness,
                            pointBlend = arm.hand.pointBlend,
                            fingerFlowPhase = phase * 1.4f,
                            speechGestureWeight = if (isSpeaking) 0.9f else 0f,
                            shoulderLiftNorm = if (isLeft) shoulder.leftShoulderLiftNorm else shoulder.rightShoulderLiftNorm,
                            upperArmSwingDeg = if (isLeft) shoulder.leftUpperArmSwingDeg else shoulder.rightUpperArmSwingDeg
                        )

                        assertEquals(AartiHumanKinematics.MESH_VERTEX_COUNT * 2, verts.size)

                        // Top shoulder border (row 0) stays anchored cleanly to torso hoodie
                        for (c in 0..cols) {
                            val expectedX = imgLeft + (u0 + (c.toFloat() / cols) * (u1 - u0)) * imgW
                            val expectedY = imgTop + v0 * imgH
                            val vx = verts[c * 2]
                            val vy = verts[c * 2 + 1]
                            assertFalse(vx.isNaN() || vy.isNaN())
                            assertEquals("Top shoulder anchor X must remain locked", expectedX, vx, 0.01f)
                            assertEquals("Top shoulder anchor Y must remain locked", expectedY, vy, 0.01f)
                        }

                        // Zero mesh fold-over / self-intersection along rows & columns
                        for (r in 0 until rows) {
                            for (c in 0 until cols) {
                                val i00 = (r * stride + c) * 2
                                val i10 = (r * stride + (c + 1)) * 2
                                val i01 = ((r + 1) * stride + c) * 2
                                val dx = verts[i10] - verts[i00]
                                val dy = verts[i01 + 1] - verts[i00 + 1]
                                assertTrue("Horizontal cell width must remain positive ($mood/$intent)", dx > 0.25f)
                                assertTrue("Vertical cell height must remain positive ($mood/$intent)", dy > 0.5f)
                            }
                        }
                    }
                }
            }

            // Speaking gesture must displace wrist/fingers noticeably more than calm silent idle
            val idleRight = AartiHumanKinematics.computeArmRigPose(
                isLeftHand = false,
                imgLeft = imgLeft,
                imgTop = imgTop,
                imgW = imgW,
                imgH = imgH,
                intent = HindiGestureIntent.CALM_IDLE,
                breathPhase = 1.2f,
                weightShiftPhase = 0.8f,
                handGracePhase = 1.1f,
                fingerFlowPhase = 1.4f,
                speechGestureWeight = 0f,
                mouthOpen = 0f
            )
            val speakRight = AartiHumanKinematics.computeArmRigPose(
                isLeftHand = false,
                imgLeft = imgLeft,
                imgTop = imgTop,
                imgW = imgW,
                imgH = imgH,
                intent = when (mood) {
                    AartiMoodMode.LOVE -> HindiGestureIntent.HEART_CARING
                    AartiMoodMode.SAD -> HindiGestureIntent.EMPATHY_COMFORT
                    AartiMoodMode.HERO -> HindiGestureIntent.JOYFUL_EMPHASIS
                    AartiMoodMode.HAPPY -> HindiGestureIntent.OPEN_EXPLAIN
                },
                breathPhase = 1.2f,
                weightShiftPhase = 0.8f,
                handGracePhase = 1.1f,
                fingerFlowPhase = 1.4f,
                speechGestureWeight = 0.95f,
                mouthOpen = 0.80f
            )
            val wristMotionGap = hypot(
                speakRight.wrist.x - idleRight.wrist.x,
                speakRight.wrist.y - idleRight.wrist.y
            ) + abs(speakRight.wristAngleDeg - idleRight.wristAngleDeg)
            assertTrue("Speaking must animate wrist & hand noticeably in $mood mode ($wristMotionGap)", wristMotionGap > 1.2f)
        }
    }

    @Test
    fun `animatedAartiAvatar renders cleanly in all 4 modes across speaking listening thinking and idle`() {
        var state by mutableStateOf(AssistantState.IDLE)
        var listening by mutableStateOf(false)
        var playing by mutableStateOf(false)
        var rms by mutableStateOf(0f)
        var amp by mutableStateOf(0f)
        var mood by mutableStateOf(AartiMoodMode.HAPPY)
        var spoken by mutableStateOf("")

        composeRule.setContent {
            MyApplicationTheme {
                AnimatedAartiAvatar(
                    assistantState = state,
                    isListening = listening,
                    isPlayingAudio = playing,
                    rmsVolume = rms,
                    speechAmplitude = amp,
                    activeMood = mood,
                    isNeonLightsEnabled = true,
                    onClick = {},
                    spokenText = spoken
                )
            }
        }

        for (targetMood in listOf(AartiMoodMode.HAPPY, AartiMoodMode.SAD, AartiMoodMode.LOVE, AartiMoodMode.HERO)) {
            mood = targetMood

            // Silent idle
            state = AssistantState.IDLE
            listening = false
            playing = false
            amp = 0f
            spoken = ""
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("aarti_character_center_view").assertIsDisplayed()

            // Listening
            state = AssistantState.LISTENING
            listening = true
            rms = 0.6f
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("aarti_state_aura_indicator", useUnmergedTree = true).assertIsDisplayed()

            // Speaking with conversational gesture text
            state = AssistantState.SPEAKING
            listening = false
            playing = true
            amp = 0.82f
            spoken = "नमस्ते जी, देखिए यहाँ सब कुछ बहुत अच्छे से काम कर रहा है।"
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("aarti_character_center_view").assertIsDisplayed()
            composeRule.onNodeWithTag("aarti_state_aura_indicator", useUnmergedTree = true).assertIsDisplayed()
        }
    }
}
