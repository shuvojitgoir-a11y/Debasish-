package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun RedEdgeAlertOverlay(
    isAlertActive: Boolean,
    onDismiss: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (!isAlertActive) return

    val infiniteTransition = rememberInfiniteTransition(label = "red_edge_alert")
    val alphaAnim by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "edge_pulse"
    )

    val redColor = Color(0xFFFF0033).copy(alpha = alphaAnim)

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("red_edge_alert_overlay")
    ) {
        // Top Edge Red Light
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(redColor, Color.Transparent)
                    )
                )
        )

        // Bottom Edge Red Light
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, redColor)
                    )
                )
        )

        // Left Edge Red Light
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(14.dp)
                .align(Alignment.CenterStart)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(redColor, Color.Transparent)
                    )
                )
        )

        // Right Edge Red Light
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(14.dp)
                .align(Alignment.CenterEnd)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color.Transparent, redColor)
                    )
                )
        )

        // Top Alert Banner (tappable to dismiss from any screen)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xEE990000),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 18.dp, start = 16.dp, end = 16.dp)
                .minimumInteractiveComponentSize()
                .clickable(onClick = onDismiss)
                .testTag("red_edge_alert_dismiss_banner")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "🚨 PHONE GUARD ALERT ACTIVE • बंद करने के लिए टैप करें",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}
