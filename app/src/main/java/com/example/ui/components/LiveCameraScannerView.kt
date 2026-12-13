package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.util.Log
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.gesture.CameraHandGestureAnalyzer
import com.example.gesture.HandTrackingState
import com.example.ui.theme.GlowPurpleLight
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StatusSuccess
import java.util.concurrent.Executors

@Composable
fun LiveCameraScannerView(
    isCameraActive: Boolean,
    onCloseCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!isCameraActive) return

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    var cameraSelector by remember {
        mutableStateOf(CameraSelector.DEFAULT_BACK_CAMERA)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "ar_scanner_animation")
    val scanLaserPosition by infiniteTransition.animateFloat(
        initialValue = 0.05f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser_y"
    )

    val reticlePulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "reticle_pulse"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.88f))
            .testTag("live_camera_scanner_container")
    ) {
        if (hasCameraPermission) {
            var trackingState by remember { mutableStateOf(HandTrackingState()) }
            val previewView = remember(context) {
                PreviewView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            }

            DisposableEffect(cameraSelector, lifecycleOwner, hasCameraPermission) {
                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                val analysisExecutor = Executors.newSingleThreadExecutor()
                val analyzer = CameraHandGestureAnalyzer(
                    isFrontCamera = cameraSelector == CameraSelector.DEFAULT_FRONT_CAMERA
                ) { state ->
                    trackingState = state
                }
                var boundProvider: ProcessCameraProvider? = null
                val listener = Runnable {
                    try {
                        val cameraProvider = cameraProviderFuture.get()
                        boundProvider = cameraProvider
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val imageAnalysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build().also {
                                it.setAnalyzer(analysisExecutor, analyzer)
                            }
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            cameraSelector,
                            preview,
                            imageAnalysis
                        )
                    } catch (e: Exception) {
                        Log.e("LiveCameraScanner", "Camera binding failed", e)
                    }
                }
                cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))

                onDispose {
                    analyzer.release()
                    try {
                        boundProvider?.unbindAll()
                    } catch (_: Exception) {}
                    analysisExecutor.shutdown()
                }
            }

            // Real CameraX Surface Preview (remembered instance rebound on cameraSelector change)
            AndroidView(
                factory = { previewView },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("camerax_preview_surface")
            )

            // Sci-Fi AR Vision Grid & Holographic HUD Overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val canvasWidth = size.width
                val canvasHeight = size.height

                // Moving horizontal cyan laser scanner beam
                val laserY = canvasHeight * scanLaserPosition
                drawLine(
                    color = Color(0xFF00E5FF),
                    start = Offset(0f, laserY),
                    end = Offset(canvasWidth, laserY),
                    strokeWidth = 3.dp.toPx()
                )
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF00E5FF).copy(alpha = 0.25f),
                            Color.Transparent
                        ),
                        startY = laserY,
                        endY = (laserY + 60.dp.toPx()).coerceAtMost(canvasHeight)
                    ),
                    topLeft = Offset(0f, laserY),
                    size = androidx.compose.ui.geometry.Size(canvasWidth, 60.dp.toPx())
                )

                // Corner brackets for AR Viewfinder
                val cornerLen = 40.dp.toPx()
                val cornerPadding = 30.dp.toPx()
                val cornerColor = Color(0xFF00E5FF)
                val strokeW = 3.dp.toPx()

                // Top-Left
                drawLine(cornerColor, Offset(cornerPadding, cornerPadding), Offset(cornerPadding + cornerLen, cornerPadding), strokeW)
                drawLine(cornerColor, Offset(cornerPadding, cornerPadding), Offset(cornerPadding, cornerPadding + cornerLen), strokeW)
                // Top-Right
                drawLine(cornerColor, Offset(canvasWidth - cornerPadding, cornerPadding), Offset(canvasWidth - cornerPadding - cornerLen, cornerPadding), strokeW)
                drawLine(cornerColor, Offset(canvasWidth - cornerPadding, cornerPadding), Offset(canvasWidth - cornerPadding, cornerPadding + cornerLen), strokeW)
                // Bottom-Left
                drawLine(cornerColor, Offset(cornerPadding, canvasHeight - cornerPadding), Offset(cornerPadding + cornerLen, canvasHeight - cornerPadding), strokeW)
                drawLine(cornerColor, Offset(cornerPadding, canvasHeight - cornerPadding), Offset(cornerPadding, canvasHeight - cornerPadding - cornerLen), strokeW)
                // Bottom-Right
                drawLine(cornerColor, Offset(canvasWidth - cornerPadding, canvasHeight - cornerPadding), Offset(canvasWidth - cornerPadding - cornerLen, canvasHeight - cornerPadding), strokeW)
                drawLine(cornerColor, Offset(canvasWidth - cornerPadding, canvasHeight - cornerPadding), Offset(canvasWidth - cornerPadding, canvasHeight - cornerPadding - cornerLen), strokeW)
            }

            // Top HUD Bar: AR Diagnostic Telemetry & Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.Black.copy(alpha = 0.65f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF00E676))
                        )
                        Text(
                            text = "DG AI VISION • LIVE SCAN",
                            color = NeonCyan,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Switch front/back camera (>=48dp touch target)
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, NeonBlue),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
                                    CameraSelector.DEFAULT_FRONT_CAMERA
                                } else {
                                    CameraSelector.DEFAULT_BACK_CAMERA
                                }
                            }
                            .testTag("btn_flip_camera")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.FlipCameraAndroid,
                                contentDescription = "Flip Camera",
                                tint = NeonCyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Close camera button (>=48dp touch target)
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, Color(0xFFFF5252)),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onCloseCamera() }
                            .testTag("btn_close_camera")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close Camera View",
                                tint = Color(0xFFFF5252),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Central Targeting Reticle
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size((140 * reticlePulse).dp)
                        .border(
                            1.5.dp,
                            Brush.sweepGradient(listOf(NeonCyan, NeonPurple, NeonBlue, NeonCyan)),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(NeonCyan)
                    )
                }
            }

            // Bottom Diagnostics & Live Gesture Telemetry Banner (computed dynamically by CameraHandGestureAnalyzer)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 20.dp)
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (trackingState.isHandDetected) StatusSuccess.copy(alpha = 0.22f) else NeonCyan.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, if (trackingState.isHandDetected) StatusSuccess else NeonCyan.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = if (trackingState.isHandDetected) {
                                "Hand Locked (${trackingState.detectedGesture.effectName})"
                            } else {
                                "Scanning for Hand..."
                            },
                            color = if (trackingState.isHandDetected) StatusSuccess else NeonCyan,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = NeonPurple.copy(alpha = 0.2f),
                        border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = "Fingers: ${trackingState.estimatedFingerCount} • Conf: ${(trackingState.confidence * 100).toInt()}%",
                            color = GlowPurpleLight,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.75f),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = if (cameraSelector == CameraSelector.DEFAULT_FRONT_CAMERA) {
                            "Front Camera • Live Hand & Frame Analysis"
                        } else {
                            "Back Camera • Live Hand & Frame Analysis"
                        },
                        color = Color.White.copy(alpha = 0.9f),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }
        } else {
            // Permission Request State
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(NeonBlue.copy(alpha = 0.2f))
                        .border(1.5.dp, NeonCyan, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = "Camera Permission",
                        tint = NeonCyan,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = "Live Camera Vision Permission Required",
                    color = Color.White,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "DG AI आरती को लाइव विज़न और रियल-टाइम ऑब्जेक्ट डिटेक्शन के लिए कैमरा अनुमति की आवश्यकता है।",
                    color = Color.White.copy(alpha = 0.75f),
                    fontSize = 13.sp,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonBlue),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("btn_request_camera_perm")
                    ) {
                        Text("कैमरा अनुमति दें", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = onCloseCamera,
                        colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("बंद करें")
                    }
                }
            }
        }
    }
}
