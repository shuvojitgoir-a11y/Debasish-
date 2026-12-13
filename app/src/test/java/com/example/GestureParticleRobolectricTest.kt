package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.controller.AssistantModeManager
import com.example.controller.CallManager
import com.example.controller.ConfirmationManager
import com.example.controller.ControllerIntentResult
import com.example.controller.IntentController
import com.example.controller.PhoneControlsManager
import com.example.controller.PhoneGuardManager
import com.example.controller.ProactiveEngine
import com.example.controller.SecurityLogger
import com.example.controller.VerificationManager
import com.example.gesture.CameraHandGestureAnalyzer
import com.example.gesture.GestureFormationBehavior
import com.example.gesture.GestureFormationRegistry
import com.example.gesture.GestureStudioMode
import com.example.gesture.HandGestureType
import com.example.gesture.HandTrackingState
import com.example.gesture.NormalizedLandmarkPoint
import com.example.gesture.ParticleColorConfig
import com.example.gesture.ParticleColorMode
import com.example.gesture.ParticleColorPalette
import com.example.gesture.ParticleColorResolver
import com.example.gesture.ParticleInteractionBounds
import com.example.gesture.ParticlePerformanceMode
import com.example.gesture.ParticlePhysicsEngine
import com.example.gesture.ParticleSingleColor
import com.example.ui.MainViewModel
import com.example.ui.Screen
import com.example.ui.screens.GestureParticleStudioScreen
import com.example.ui.theme.MyApplicationTheme
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
class GestureParticleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `particlePhysicsEngine supports 5000 particles and all 5 dynamic gesture formations`() {
        val engine = ParticlePhysicsEngine(maxParticles = 5000)
        assertEquals(5000, engine.activeParticleCount)

        // 1. Open Hand -> 5,000-particle circular ring
        val openTelemetry = engine.step(
            0.032f,
            HandTrackingState(detectedGesture = HandGestureType.OPEN_HAND, isHandDetected = true)
        )
        assertEquals(5000, openTelemetry.activeParticleCount)
        assertEquals(HandGestureType.OPEN_HAND.effectName, openTelemetry.activeFormationName)

        // 2. Closed Fist -> Gather compactly into an energy sphere
        repeat(35) {
            engine.step(0.032f, HandTrackingState(detectedGesture = HandGestureType.CLOSED_FIST, isHandDetected = true))
        }
        val compactRadius = engine.getParticleDistanceFromOriginMean()

        // 3. Two-Finger Gesture -> Shatter outward much wider than closed sphere
        repeat(28) {
            engine.step(0.032f, HandTrackingState(detectedGesture = HandGestureType.TWO_FINGER_PEACE, isHandDetected = true))
        }
        val scatterRadius = engine.getParticleDistanceFromOriginMean()
        assertTrue(
            "Expected two-finger shatter radius ($scatterRadius) > closed fist sphere radius ($compactRadius)",
            scatterRadius > compactRadius * 1.45f
        )

        // 4. Hand Movement -> Flowing energy trails following moving hand coordinates
        var trailTelemetry = engine.step(
            0.032f,
            HandTrackingState(
                detectedGesture = HandGestureType.HAND_FOLLOW_TRAILS,
                isHandDetected = true,
                handX = 0.65f,
                handY = 0.35f,
                velocityX = 1.6f,
                velocityY = 0.8f
            )
        )
        repeat(18) {
            trailTelemetry = engine.step(
                0.032f,
                HandTrackingState(
                    detectedGesture = HandGestureType.HAND_FOLLOW_TRAILS,
                    isHandDetected = true,
                    handX = 0.65f,
                    handY = 0.35f,
                    velocityX = 1.6f,
                    velocityY = 0.8f
                )
            )
        }
        assertTrue(trailTelemetry.handSpeed > 1.0f)

        // 5. Rock Sign -> Energy sword falling continuously top to bottom
        val swordStart = engine.step(
            0.032f,
            HandTrackingState(detectedGesture = HandGestureType.ROCK_SIGN_SWORD, isHandDetected = true)
        )
        val swordLater = engine.step(
            0.032f,
            HandTrackingState(detectedGesture = HandGestureType.ROCK_SIGN_SWORD, isHandDetected = true)
        )
        assertTrue(swordLater.swordFallProgress > swordStart.swordFallProgress)
    }

    @Test
    fun `autoAdaptive performance mode dynamically lowers particle count on sustained slow frames`() {
        val engine = ParticlePhysicsEngine(maxParticles = 5000)
        engine.performanceMode = ParticlePerformanceMode.AUTO_ADAPTIVE

        // Simulate 40 slow 50ms (~20 FPS) frames
        repeat(40) {
            engine.step(
                0.05f,
                HandTrackingState(detectedGesture = HandGestureType.OPEN_HAND, isHandDetected = true)
            )
        }
        assertTrue(
            "Expected adaptive mode to reduce active particle budget below 5000, was ${engine.activeParticleCount}",
            engine.activeParticleCount < 5000
        )
    }

    @Test
    fun `gestureFormationRegistry allows extensible custom gesture behaviors`() {
        val original = GestureFormationRegistry.resolveFormation(HandGestureType.IDLE_ORBIT)
        try {
            val customBehavior = object : GestureFormationBehavior {
                override val gestureId = HandGestureType.IDLE_ORBIT.name
                override val displayName = "Custom Lotus Spiral"
                override fun computeTargetPoint(
                    index: Int,
                    totalCount: Int,
                    timeSec: Float,
                    effectElapsedSec: Float,
                    hand: HandTrackingState,
                    bounds: ParticleInteractionBounds,
                    trailX: FloatArray,
                    trailY: FloatArray,
                    trailCount: Int,
                    outXyz: FloatArray
                ) {
                    outXyz[0] = bounds.clampPointX(0.1f)
                    outXyz[1] = bounds.clampPointY(0.2f)
                    outXyz[2] = 0.3f
                }
            }
            GestureFormationRegistry.registerFormation(HandGestureType.IDLE_ORBIT.name, customBehavior)
            val resolved = GestureFormationRegistry.resolveFormation(HandGestureType.IDLE_ORBIT)
            assertEquals("Custom Lotus Spiral", resolved.displayName)
        } finally {
            GestureFormationRegistry.registerFormation(HandGestureType.IDLE_ORBIT.name, original)
        }
    }

    @Test
    fun `cameraHandGestureAnalyzer classifies all 21-point hand poses accurately`() {
        val openLandmarks = CameraHandGestureAnalyzer.buildEstimatedLandmarks21(0f, 0f, HandGestureType.OPEN_HAND)
        assertEquals(HandGestureType.OPEN_HAND, CameraHandGestureAnalyzer.classifyFromLandmarks21(openLandmarks))

        val peaceLandmarks = CameraHandGestureAnalyzer.buildEstimatedLandmarks21(0f, 0f, HandGestureType.TWO_FINGER_PEACE)
        assertEquals(HandGestureType.TWO_FINGER_PEACE, CameraHandGestureAnalyzer.classifyFromLandmarks21(peaceLandmarks))

        val fistLandmarks = CameraHandGestureAnalyzer.buildEstimatedLandmarks21(0f, 0f, HandGestureType.CLOSED_FIST)
        assertEquals(HandGestureType.CLOSED_FIST, CameraHandGestureAnalyzer.classifyFromLandmarks21(fistLandmarks))

        val rockLandmarks = CameraHandGestureAnalyzer.buildEstimatedLandmarks21(0f, 0f, HandGestureType.ROCK_SIGN_SWORD)
        assertEquals(HandGestureType.ROCK_SIGN_SWORD, CameraHandGestureAnalyzer.classifyFromLandmarks21(rockLandmarks))

        assertEquals(
            HandGestureType.HAND_FOLLOW_TRAILS,
            CameraHandGestureAnalyzer.classifyFromLandmarks21(openLandmarks, velocityX = 1.4f, velocityY = 0.5f)
        )
        assertEquals(HandGestureType.IDLE_ORBIT, CameraHandGestureAnalyzer.classifyFromLandmarks21(emptyList<NormalizedLandmarkPoint>()))
    }

    @Test
    fun `intentController recognizes gesture particle studio and test mode voice commands`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val logger = SecurityLogger(context)
        val guard = PhoneGuardManager(context, logger)
        val controller = IntentController(
            context = context,
            verificationManager = VerificationManager(context, logger),
            phoneGuardManager = guard,
            confirmationManager = ConfirmationManager(),
            securityLogger = logger,
            proactiveEngine = ProactiveEngine(context, logger, guard),
            callManager = CallManager(context, logger),
            assistantModeManager = AssistantModeManager(context, logger),
            phoneControlsManager = PhoneControlsManager(context, logger)
        )

        val liveRes = controller.processIntent("Aarti open 3D gesture particles", onNavigateBack = {})
        assertTrue(liveRes is ControllerIntentResult.SpokenSuccess)
        assertEquals("OPEN_GESTURE_PARTICLES", (liveRes as ControllerIntentResult.SpokenSuccess).toolId)

        val testRes = controller.processIntent("Open gesture test mode", onNavigateBack = {})
        assertTrue(testRes is ControllerIntentResult.SpokenSuccess)
        assertEquals("OPEN_GESTURE_TEST_MODE", (testRes as ControllerIntentResult.SpokenSuccess).toolId)

        val gestureOnRes = controller.processIntent("Aarti, Gesture Control On Karo", onNavigateBack = {})
        assertTrue(gestureOnRes is ControllerIntentResult.SpokenSuccess)
        assertEquals("GESTURE_CONTROL_ON", (gestureOnRes as ControllerIntentResult.SpokenSuccess).toolId)

        val trackingStartRes = controller.processIntent("Aarti, Hand Tracking Start Karo", onNavigateBack = {})
        assertTrue(trackingStartRes is ControllerIntentResult.SpokenSuccess)
        assertEquals("GESTURE_CONTROL_ON", (trackingStartRes as ControllerIntentResult.SpokenSuccess).toolId)

        val gestureOffRes = controller.processIntent("Aarti, Gesture Control Off Karo", onNavigateBack = {})
        assertTrue(gestureOffRes is ControllerIntentResult.SpokenSuccess)
        assertEquals("GESTURE_CONTROL_OFF", (gestureOffRes as ControllerIntentResult.SpokenSuccess).toolId)

        val trackingStopRes = controller.processIntent("Aarti, Hand Tracking Stop Karo", onNavigateBack = {})
        assertTrue(trackingStopRes is ControllerIntentResult.SpokenSuccess)
        assertEquals("GESTURE_CONTROL_OFF", (trackingStopRes as ControllerIntentResult.SpokenSuccess).toolId)
    }

    @Test
    fun `mainViewModel activates and deactivates gesture control by voice and returns home on stop`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val viewModel = MainViewModel(app)
        viewModel.setAssistantEnabled(true)
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        viewModel.processCommand("Aarti, Gesture Control On Karo")
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertEquals(Screen.GestureParticles, viewModel.currentScreen.value)
        assertEquals(GestureStudioMode.LIVE_CAMERA, viewModel.gestureStudioMode.value)
        assertTrue(viewModel.isGestureControlVoiceActivated.value)

        viewModel.processCommand("Aarti, Gesture Control Off Karo")
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        assertFalse(viewModel.isGestureControlVoiceActivated.value)
        assertEquals(Screen.Home, viewModel.currentScreen.value)

        viewModel.processCommand("Aarti, Hand Tracking Start Karo")
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertEquals(Screen.GestureParticles, viewModel.currentScreen.value)
        assertTrue(viewModel.isGestureControlVoiceActivated.value)

        viewModel.processCommand("Aarti, Hand Tracking Stop Karo")
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertFalse(viewModel.isGestureControlVoiceActivated.value)
        assertEquals(Screen.Home, viewModel.currentScreen.value)
    }

    @Test
    fun `gestureParticleStudioScreen Test Mode renders 5000 particles and switches all 5 gesture effects cleanly`() {
        composeRule.setContent {
            MyApplicationTheme {
                GestureParticleStudioScreen(
                    initialMode = GestureStudioMode.TEST_MODE,
                    initialGesture = HandGestureType.OPEN_HAND,
                    initialPerformanceMode = ParticlePerformanceMode.ULTRA_5000,
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("gesture_particle_viewport").assertIsDisplayed()
        composeRule.onNodeWithTag("gesture_particle_count_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("gesture_active_formation_title").assertIsDisplayed()

        // Switch through every required gesture manually in Test Mode
        val gestures = listOf(
            HandGestureType.TWO_FINGER_PEACE,
            HandGestureType.HAND_FOLLOW_TRAILS,
            HandGestureType.CLOSED_FIST,
            HandGestureType.ROCK_SIGN_SWORD,
            HandGestureType.OPEN_HAND
        )
        gestures.forEach { gesture ->
            composeRule.onNodeWithTag("gesture_btn_${gesture.name}").performScrollTo().performClick()
            composeRule.onNodeWithTag("gesture_aarti_reaction_banner").assertIsDisplayed()
            composeRule.onNodeWithText(gesture.aartiReaction).assertIsDisplayed()
        }

        // Switch to Live Camera mode -> shows camera permission prompt cleanly when permission not granted
        composeRule.onNodeWithTag("gesture_mode_live_tab").performClick()
        composeRule.onNodeWithTag("gesture_camera_permission_card").assertIsDisplayed()
    }

    @Test
    fun `gestureParticleStudioScreen displays voice active banner, mic button, and stop callback`() {
        var deactivatedCalled = false
        composeRule.setContent {
            MyApplicationTheme {
                GestureParticleStudioScreen(
                    initialMode = GestureStudioMode.LIVE_CAMERA,
                    isVoiceActivated = true,
                    isSpeechRecognitionAvailable = true,
                    onDeactivateByVoice = { deactivatedCalled = true },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("gesture_voice_mic_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("gesture_voice_status_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("gesture_camera_permission_card").assertIsDisplayed()
        composeRule.onNodeWithTag("gesture_stop_release_btn").performClick()
        assertTrue(deactivatedCalled)
    }

    @Test
    fun `particleColorResolver supports simultaneous multicolor gradients, palettes, and all 8 single colors`() {
        val hand = HandTrackingState(detectedGesture = HandGestureType.OPEN_HAND, isHandDetected = true)
        val rgbA = FloatArray(3)
        val rgbB = FloatArray(3)

        // Rainbow mode produces distinct simultaneous hues across particle indices
        val rainbowCfg = ParticleColorConfig(colorMode = ParticleColorMode.RAINBOW)
        ParticleColorResolver.evaluateRgb(0, 5000, 1.0f, 1.0f, hand, rainbowCfg, rgbA)
        ParticleColorResolver.evaluateRgb(1800, 5000, 1.0f, 1.0f, hand, rainbowCfg, rgbB)
        val rainbowDiff = abs(rgbA[0] - rgbB[0]) + abs(rgbA[1] - rgbB[1]) + abs(rgbA[2] - rgbB[2])
        assertTrue("Expected distinct simultaneous rainbow particle colors, diff=$rainbowDiff", rainbowDiff > 0.25f)

        // Multicolor mode produces distinct simultaneous hues across particle indices
        val multiCfg = ParticleColorConfig(colorMode = ParticleColorMode.MULTICOLOR)
        ParticleColorResolver.evaluateRgb(10, 5000, 1.0f, 1.0f, hand, multiCfg, rgbA)
        ParticleColorResolver.evaluateRgb(25, 5000, 1.0f, 1.0f, hand, multiCfg, rgbB)
        val multiDiff = abs(rgbA[0] - rgbB[0]) + abs(rgbA[1] - rgbB[1]) + abs(rgbA[2] - rgbB[2])
        assertTrue("Expected distinct simultaneous multicolor particle colors, diff=$multiDiff", multiDiff > 0.25f)

        // Single Color mode respects each of the 8 requested colors
        ParticleSingleColor.entries.forEach { singleColor ->
            val singleCfg = ParticleColorConfig(
                colorMode = ParticleColorMode.SINGLE,
                singleColor = singleColor,
                autoColorCycling = false,
                brightness = 1.0f
            )
            ParticleColorResolver.evaluateRgb(500, 5000, 0.5f, 0.5f, hand, singleCfg, rgbA)
            assertTrue(
                "Single color ${singleColor.label} red channel mismatch",
                abs(rgbA[0] - singleColor.r) < 0.20f
            )
        }
    }

    @Test
    fun `particlePhysicsEngine interpolates colors smoothly and enforces bounded centered interaction area`() {
        val bounds = ParticleInteractionBounds(sizeScale = 0.55f, centerX = 0.05f, centerY = -0.04f)
        val engine = ParticlePhysicsEngine(maxParticles = 5000)
        engine.colorConfig = ParticleColorConfig(
            colorMode = ParticleColorMode.SINGLE,
            singleColor = ParticleSingleColor.CYAN,
            autoColorCycling = false,
            brightness = 1.0f,
            bounds = bounds
        )
        engine.resetParticles()
        val initialRed = engine.curR[0]

        // Switch to Red -> single small frame step should transition smoothly without instant jump
        engine.colorConfig = engine.colorConfig.copy(singleColor = ParticleSingleColor.RED)
        engine.step(0.016f, HandTrackingState(detectedGesture = HandGestureType.OPEN_HAND, isHandDetected = true))
        val afterOneFrameRed = engine.curR[0]
        assertTrue(
            "Expected smooth color transition after 1 frame (initial=$initialRed, step1=$afterOneFrameRed)",
            afterOneFrameRed > initialRed && afterOneFrameRed < ParticleSingleColor.RED.r * 0.85f
        )

        // Verify ALL 5,000 particles remain strictly inside bounded area across every gesture, even with out-of-bounds hand
        val minX = bounds.safeCenterX - bounds.halfWidth - 0.001f
        val maxX = bounds.safeCenterX + bounds.halfWidth + 0.001f
        val minY = bounds.safeCenterY - bounds.halfHeight - 0.001f
        val maxY = bounds.safeCenterY + bounds.halfHeight + 0.001f

        val extremeOutHandGestures = listOf(
            HandGestureType.OPEN_HAND,
            HandGestureType.TWO_FINGER_PEACE,
            HandGestureType.HAND_FOLLOW_TRAILS,
            HandGestureType.CLOSED_FIST,
            HandGestureType.ROCK_SIGN_SWORD
        )
        extremeOutHandGestures.forEach { gesture ->
            repeat(15) {
                engine.step(
                    0.032f,
                    HandTrackingState(
                        detectedGesture = gesture,
                        isHandDetected = true,
                        handX = 1.9f,
                        handY = -1.9f,
                        velocityX = 2.0f,
                        velocityY = -2.0f,
                        isHandOutsideBounds = true
                    )
                )
            }
            for (i in 0 until engine.activeParticleCount) {
                assertTrue(
                    "Particle $i escaped X bounds [$minX..$maxX] during $gesture: x=${engine.posX[i]}",
                    engine.posX[i] in minX..maxX
                )
                assertTrue(
                    "Particle $i escaped Y bounds [$minY..$maxY] during $gesture: y=${engine.posY[i]}",
                    engine.posY[i] in minY..maxY
                )
            }
        }
    }

    @Test
    fun `gestureParticleStudioScreen opens multicolor and bounded area customization panel and persists changes`() {
        var latestConfig = ParticleColorConfig()
        composeRule.setContent {
            MyApplicationTheme {
                GestureParticleStudioScreen(
                    initialMode = GestureStudioMode.TEST_MODE,
                    initialGesture = HandGestureType.OPEN_HAND,
                    initialColorConfig = latestConfig,
                    onColorConfigChange = { latestConfig = it },
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("gesture_interaction_boundary_frame").assertIsDisplayed()
        composeRule.onNodeWithTag("gesture_customize_btn").performClick()
        composeRule.onNodeWithTag("gesture_customization_panel").assertIsDisplayed()

        // Switch palette -> updates mode to PALETTE & selectedPalette
        composeRule.onNodeWithTag("gesture_palette_${ParticleColorPalette.AURORA_COSMIC.name}")
            .performScrollTo()
            .performClick()
        assertEquals(ParticleColorMode.PALETTE, latestConfig.colorMode)
        assertEquals(ParticleColorPalette.AURORA_COSMIC, latestConfig.selectedPalette)

        // Pick Pink single color -> updates mode to SINGLE & singleColor = PINK
        composeRule.onNodeWithTag("gesture_single_color_${ParticleSingleColor.PINK.name}")
            .performScrollTo()
            .performClick()
        assertEquals(ParticleColorMode.SINGLE, latestConfig.colorMode)
        assertEquals(ParticleSingleColor.PINK, latestConfig.singleColor)

        // Toggle Auto Color Cycling off
        composeRule.onNodeWithTag("gesture_auto_cycle_switch").performScrollTo().performClick()
        assertFalse(latestConfig.autoColorCycling)

        // Reset bounded area to centered default
        composeRule.onNodeWithTag("gesture_area_reset_btn").performScrollTo().performClick()
        assertEquals(ParticleInteractionBounds(), latestConfig.bounds)
    }
}
