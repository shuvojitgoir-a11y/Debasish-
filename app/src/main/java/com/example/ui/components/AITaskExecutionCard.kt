package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.TaskPlanEntity
import com.example.ui.theme.CardBorder
import com.example.ui.theme.GlowBlueLight
import com.example.ui.theme.GlowPurpleLight
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import org.json.JSONArray

@Composable
fun AITaskExecutionCard(
    task: TaskPlanEntity?,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (task == null) return

    val stepsList = remember(task.stepsJson) {
        val list = mutableListOf<String>()
        try {
            val arr = JSONArray(task.stepsJson)
            for (i in 0 until arr.length()) {
                list.add(arr.getString(i))
            }
        } catch (_: Exception) {
            list.add("Task execution in progress...")
        }
        list
    }

    val isRunning = task.status == "IN_PROGRESS"
    val isPaused = task.status == "PAUSED"
    val isCompleted = task.status == "COMPLETED"
    val isFailed = task.status == "FAILED"

    val infiniteTransition = rememberInfiniteTransition(label = "task_card_glow")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val borderBrush = when {
        isRunning -> Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = pulseAlpha), NeonBlue))
        isPaused -> Brush.horizontalGradient(listOf(Color(0xFFFFB300), NeonPurple))
        isCompleted -> Brush.horizontalGradient(listOf(StatusSuccess, NeonCyan))
        else -> Brush.horizontalGradient(listOf(StatusError, NeonPurple))
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceCard,
        modifier = modifier
            .fillMaxWidth()
            .border(1.5.dp, borderBrush, RoundedCornerShape(18.dp))
            .testTag("ai_task_execution_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header: Category Icon + Title + Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                when (task.category) {
                                    "YOUTUBE" -> Color(0xFFFF0000).copy(alpha = 0.2f)
                                    "DEVICE_SYNC" -> NeonBlue.copy(alpha = 0.2f)
                                    "SCHEDULED" -> Color(0xFFFFB300).copy(alpha = 0.2f)
                                    else -> NeonCyan.copy(alpha = 0.2f)
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (task.category) {
                                "YOUTUBE" -> Icons.Rounded.PlayCircle
                                "VIDEO_GEN" -> Icons.Rounded.VideoLibrary
                                "DEVICE_SYNC" -> Icons.Rounded.Computer
                                "SCHEDULED" -> Icons.Rounded.Schedule
                                else -> Icons.Rounded.SmartToy
                            },
                            contentDescription = null,
                            tint = when (task.category) {
                                "YOUTUBE" -> Color(0xFFFF5252)
                                "DEVICE_SYNC" -> GlowBlueLight
                                "SCHEDULED" -> Color(0xFFFFB300)
                                else -> NeonCyan
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column {
                        Text(
                            text = "AI TASK AGENT",
                            color = GlowBlueLight,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = task.title,
                            color = TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                // Status Badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when {
                        isRunning -> NeonCyan.copy(alpha = 0.2f)
                        isPaused -> Color(0xFFFFB300).copy(alpha = 0.2f)
                        isCompleted -> StatusSuccess.copy(alpha = 0.2f)
                        else -> StatusError.copy(alpha = 0.2f)
                    },
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        when {
                            isRunning -> NeonCyan
                            isPaused -> Color(0xFFFFB300)
                            isCompleted -> StatusSuccess
                            else -> StatusError
                        }
                    )
                ) {
                    Text(
                        text = when {
                            isRunning -> "EXECUTING"
                            isPaused -> "PAUSED"
                            isCompleted -> "COMPLETED"
                            else -> "FAILED"
                        },
                        color = when {
                            isRunning -> NeonCyan
                            isPaused -> Color(0xFFFFB300)
                            isCompleted -> StatusSuccess
                            else -> StatusError
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Progress Bar & Percentage
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Progress",
                    color = TextSecondary,
                    fontSize = 11.5.sp
                )
                Text(
                    text = "${task.progressPercent}%",
                    color = if (isCompleted) StatusSuccess else NeonCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            LinearProgressIndicator(
                progress = { (task.progressPercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (isCompleted) StatusSuccess else NeonCyan,
                trackColor = SurfaceDark
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Step List
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                stepsList.forEachIndexed { index, step ->
                    val stepProgress = ((index + 1) * 100) / stepsList.size
                    val isStepDone = task.progressPercent >= stepProgress || isCompleted
                    val isStepCurrent = isRunning && !isStepDone && (index == 0 || task.progressPercent >= (index * 100 / stepsList.size))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (isStepCurrent) NeonBlue.copy(alpha = 0.12f) else Color.Transparent,
                                RoundedCornerShape(6.dp)
                            )
                            .padding(vertical = 3.dp, horizontal = 4.dp)
                    ) {
                        if (isStepDone) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = StatusSuccess,
                                modifier = Modifier.size(14.dp)
                            )
                        } else if (isStepCurrent) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = NeonCyan,
                                modifier = Modifier.size(13.dp)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, CardBorder, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    color = TextSecondary,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Text(
                            text = step,
                            color = if (isStepDone) TextPrimary else if (isStepCurrent) NeonCyan else TextSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = if (isStepCurrent) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Action Buttons: Pause, Resume, Cancel, Dismiss
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isRunning) {
                    OutlinedButton(
                        onClick = onPause,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(32.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFFB300))
                    ) {
                        Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pause", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(32.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cancel", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                } else if (isPaused) {
                    Button(
                        onClick = onResume,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(32.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonBlue)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Resume", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onCancel,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(32.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cancel", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    // Completed or Failed
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(32.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isCompleted) StatusSuccess.copy(alpha = 0.25f) else StatusError.copy(alpha = 0.25f)
                        )
                    ) {
                        Text("Dismiss", color = if (isCompleted) StatusSuccess else StatusError, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
