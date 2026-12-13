package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.AssistantState
import com.example.ui.theme.CardBorder
import com.example.ui.theme.GlowBlueLight
import com.example.ui.theme.GlowPurpleLight
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun FuturisticMicArea(
    isListening: Boolean,
    isPlayingAudio: Boolean,
    assistantState: AssistantState,
    speechStatusText: String,
    rmsVolume: Float,
    textCommandInput: String,
    onTextInputChange: (String) -> Unit,
    onSubmitTextCommand: () -> Unit,
    onTapAarti: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "mic_shockwave")

    // Shockwave pulse animation when mic is listening
    val shockwaveScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shockwave"
    )

    val shockwaveAlpha by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shockwave_alpha"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("futuristic_mic_area"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Status Pill Badge
        val (stateBg, stateBorder, stateText, stateColor) = when {
            isListening -> Quadruple(
                NeonCyan.copy(alpha = 0.2f),
                NeonCyan,
                if (speechStatusText.isNotBlank()) speechStatusText else "सुन रहा हूँ... बोलिए (Listening...)",
                NeonCyan
            )
            assistantState == AssistantState.THINKING -> Quadruple(
                NeonPurple.copy(alpha = 0.2f),
                NeonPurple,
                "कमांड प्रोसेस हो रही है...",
                GlowPurpleLight
            )
            isPlayingAudio || assistantState == AssistantState.SPEAKING -> Quadruple(
                NeonBlue.copy(alpha = 0.2f),
                NeonBlue,
                "आरती बोल रही है...",
                GlowBlueLight
            )
            else -> Quadruple(SurfaceDark, CardBorder, "Ready • बोलिए या टाइप करें", TextSecondary)
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = stateBg,
            modifier = Modifier
                .border(1.dp, stateBorder, RoundedCornerShape(20.dp))
                .padding(horizontal = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                if (isListening || assistantState == AssistantState.THINKING) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 2.dp,
                        color = stateColor
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = stateText,
                    color = stateColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 2. HERO MIC BUTTON ROW (Hero Tap Aarti Button with Shockwave Ripple)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            // Animated Shockwave Rings when listening
            if (isListening) {
                Box(
                    modifier = Modifier
                        .size((74 * shockwaveScale).dp)
                        .clip(CircleShape)
                        .border(
                            2.dp,
                            NeonCyan.copy(alpha = shockwaveAlpha),
                            CircleShape
                        )
                )
            }

            // Hero Tap Aarti Button
            Button(
                onClick = onTapAarti,
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(28.dp),
                contentPadding = PaddingValues(horizontal = 34.dp, vertical = 13.dp),
                modifier = Modifier
                    .background(
                        Brush.horizontalGradient(
                            if (isListening) listOf(NeonCyan, NeonBlue)
                            else listOf(NeonBlue, NeonPurple)
                        ),
                        RoundedCornerShape(28.dp)
                    )
                    .shadow(
                        elevation = if (isListening || isPlayingAudio) 18.dp else 8.dp,
                        shape = RoundedCornerShape(28.dp),
                        spotColor = NeonCyan
                    )
                    .testTag("tap_aarti_hero_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Rounded.Mic else Icons.Rounded.GraphicEq,
                        contentDescription = "Tap Aarti",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = if (isListening) "आरती सुन रही है..." else "Tap Aarti",
                        color = Color.White,
                        fontSize = 17.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 3. TEXT COMMAND INPUT BAR + QUICK MIC BUTTON
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = textCommandInput,
                onValueChange = onTextInputChange,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("command_text_input"),
                placeholder = {
                    Text(
                        text = "Aarti se baat karein ya type karein...",
                        color = TextMuted,
                        fontSize = 12.5.sp
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSubmitTextCommand() }),
                colors = TextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = SurfaceCard,
                    unfocusedContainerColor = SurfaceCard,
                    focusedIndicatorColor = NeonBlue,
                    unfocusedIndicatorColor = CardBorder,
                    cursorColor = NeonCyan
                ),
                shape = RoundedCornerShape(16.dp),
                trailingIcon = {
                    if (textCommandInput.isNotBlank()) {
                        IconButton(onClick = onSubmitTextCommand) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send Command",
                                tint = NeonCyan
                            )
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.width(10.dp))

            // Quick floating mic action
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            if (isListening) listOf(NeonCyan, NeonBlue)
                            else listOf(NeonBlue, NeonPurple)
                        )
                    )
                    .clickable { onTapAarti() }
                    .shadow(elevation = 8.dp, shape = CircleShape)
                    .testTag("main_mic_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = "Quick Mic",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
