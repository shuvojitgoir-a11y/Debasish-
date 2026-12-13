package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.controller.AartiVoiceManager
import com.example.controller.VoiceEmotion
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceTestingScreen(
    currentVoiceId: String,
    selectedEmotion: VoiceEmotion,
    useOnlineNeuralVoice: Boolean,
    isOnline: Boolean,
    isPlaying: Boolean,
    isSynthesizing: Boolean,
    engineStatusLabel: String,
    voiceError: String?,
    quotaStatusText: String? = null,
    onSelectVoice: (String) -> Unit,
    onSwitchVoice: () -> Unit,
    onPreviewFemale: (VoiceEmotion) -> Unit,
    onPreviewMale: (VoiceEmotion) -> Unit,
    onSelectEmotion: (VoiceEmotion) -> Unit,
    onToggleOnlineNeuralVoice: (Boolean) -> Unit,
    onSpeakHindiText: (String, VoiceEmotion) -> Unit,
    onStopVoice: () -> Unit,
    isLabModeEnabled: Boolean = false,
    onToggleLabMode: (Boolean) -> Unit = {},
    sessionTurnCount: Int = 0,
    onRetryNaturalVoice: () -> Unit = {},
    onPlayDeviceVoiceOnce: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val femaleVoice = AartiVoiceManager.ALL_VOICES.first()
    val maleVoice = AartiVoiceManager.ALL_VOICES[1]
    val normalizedSelectedId = AartiVoiceManager.normalizeVoiceId(currentVoiceId)
    val isFemaleSelected = normalizedSelectedId == AartiVoiceManager.ID_FEMALE_AARTI

    var customHindiText by remember {
        mutableStateOf("नमस्ते! मैं आरती हूँ। आज का दिन बहुत प्यारा है—बताइए, अभी मैं आपकी क्या मदद कर सकती हूँ?")
    }

    val presetHindiLines = listOf(
        "नमस्ते! आप कैसे हैं? थोड़ा आराम कीजिए और अपना ध्यान रखिए।",
        "वाह! आज बहुत अच्छी खबर मिली है, सच में दिल खुश हो गया!",
        "मैं हमेशा आपके साथ हूँ, बिना किसी चिंता के जो पूछना हो पूछिए।"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF15062C), DeepSpace, Color(0xFF120829))
                )
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("voice_tester_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "Ultra Natural Voice Lab",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Hindi Default • Cute Female (Aarti) & Natural Male",
                            color = NeonCyan,
                            fontSize = 11.sp
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isOnline) StatusSuccess.copy(alpha = 0.16f) else Color(0xFFFFB74D).copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, if (isOnline) StatusSuccess else Color(0xFFFFB74D))
                ) {
                    Text(
                        text = if (isOnline) "Online" else "Offline",
                        color = if (isOnline) StatusSuccess else Color(0xFFFFE082),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Engine Mode & Live Playback Status Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceCard,
                border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = 0.7f), NeonPurple.copy(alpha = 0.7f)))),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_tester_status_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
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
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Neural Voice Engine",
                                tint = NeonCyan
                            )
                            Column {
                                Text(
                                    text = "Gemini 3.1 Neural Cloud Voice",
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (useOnlineNeuralVoice) {
                                        "Human-like neural speech online; safe Hindi voice fallback offline."
                                    } else {
                                        "On-device natural Hindi voice selected."
                                    },
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                        Switch(
                            checked = useOnlineNeuralVoice,
                            onCheckedChange = onToggleOnlineNeuralVoice,
                            modifier = Modifier.testTag("voice_tester_neural_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = NeonCyan
                            )
                        )
                    }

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
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Lab Mode Strict Voice Lock",
                                tint = if (isLabModeEnabled) NeonPink else TextSecondary
                            )
                            Column {
                                Text(
                                    text = "Lab Mode: Strict Natural Voice Lock",
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isLabModeEnabled) {
                                        "ON • Blocks silent switch to robotic device TTS; retries safely & shows error."
                                    } else {
                                        "OFF • Switches smoothly to offline device voice if Gemini quota/network fails."
                                    },
                                    color = if (isLabModeEnabled) Color(0xFFFFC1E3) else TextSecondary,
                                    fontSize = 10.5.sp
                                )
                            }
                        }
                        Switch(
                            checked = isLabModeEnabled,
                            onCheckedChange = onToggleLabMode,
                            modifier = Modifier.testTag("voice_tester_lab_mode_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = NeonPink
                            )
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("voice_tester_session_status")
                    ) {
                        if (isSynthesizing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = NeonCyan,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = if (isPlaying) NeonPink else NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    isSynthesizing -> "Synthesizing natural Hindi voice..."
                                    isPlaying -> "Playing: $engineStatusLabel"
                                    else -> engineStatusLabel
                                },
                                color = if (isPlaying) NeonPink else Color.White.copy(alpha = 0.9f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            val activeVoiceName = if (isFemaleSelected) femaleVoice.geminiVoiceName else maleVoice.geminiVoiceName
                            Text(
                                text = "Locked voice: $activeVoiceName • ${selectedEmotion.label} • Lab ${if (isLabModeEnabled) "ON" else "OFF"} • Turns: $sessionTurnCount",
                                color = TextSecondary,
                                fontSize = 10.5.sp
                            )
                        }
                    }
                }
            }

            if (!quotaStatusText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFFB74D).copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, Color(0xFFFFB74D).copy(alpha = 0.85f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_tester_quota_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Automatic Voice Fallback",
                            tint = Color(0xFFFFE082)
                        )
                        Text(
                            text = quotaStatusText,
                            color = Color(0xFFFFECB3),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            if (!voiceError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusError.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, StatusError),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_tester_error_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = StatusError)
                            Text(
                                text = voiceError,
                                color = Color(0xFFFFB4AB),
                                fontSize = 12.sp
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onRetryNaturalVoice,
                                enabled = !isSynthesizing,
                                colors = ButtonDefaults.buttonColors(containerColor = NeonPink),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("voice_tester_retry_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Retry Natural Voice", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Retry Natural Voice", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onPlayDeviceVoiceOnce,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, Color(0xFFFFB4AB).copy(alpha = 0.75f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("voice_tester_manual_fallback_button")
                            ) {
                                Text("Device Voice Once", color = Color(0xFFFFDAD6), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Switch Between Both Voices Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Only Two Voices (Tap Preview or Switch)",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = onSwitchVoice,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("voice_tester_switch_button")
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = "Switch Voice", tint = NeonCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isFemaleSelected) "Switch to Male" else "Switch to Aarti",
                        color = NeonCyan,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Voice 1 – Cute Female Voice (Aarti)
            VoiceOptionTestCard(
                title = femaleVoice.name,
                subtitle = femaleVoice.characterTitle,
                description = femaleVoice.description,
                accentColor = NeonPink,
                emoji = "🌸",
                isSelected = isFemaleSelected,
                previewButtonLabel = "Preview Female",
                cardTag = "voice_tester_card_female",
                selectTag = "voice_tester_select_female",
                previewTag = "voice_tester_preview_female",
                onSelect = { onSelectVoice(femaleVoice.id) },
                onPreview = { onPreviewFemale(selectedEmotion) }
            )

            // Voice 2 – Natural Male Voice
            VoiceOptionTestCard(
                title = maleVoice.name,
                subtitle = maleVoice.characterTitle,
                description = maleVoice.description,
                accentColor = NeonBlue,
                emoji = "🎙️",
                isSelected = !isFemaleSelected,
                previewButtonLabel = "Preview Male",
                cardTag = "voice_tester_card_male",
                selectTag = "voice_tester_select_male",
                previewTag = "voice_tester_preview_male",
                onSelect = { onSelectVoice(maleVoice.id) },
                onPreview = { onPreviewMale(selectedEmotion) }
            )

            // Five Human Emotions
            Text(
                text = "Voice Emotion (5 Natural Expressions)",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VoiceEmotion.entries.forEach { emotion ->
                    val active = emotion == selectedEmotion
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) NeonPurple.copy(alpha = 0.34f) else SurfaceDark,
                        border = BorderStroke(1.2.dp, if (active) NeonCyan else CardBorder),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectEmotion(emotion) }
                            .testTag("voice_tester_emotion_${emotion.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = emotion.label,
                                color = if (active) NeonCyan else Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold
                            )
                            Text(
                                text = emotion.hindiLabel,
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            // Custom Hindi Text Input & Play
            Text(
                text = "Type Hindi Text & Listen",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = customHindiText,
                onValueChange = { customHindiText = it },
                label = { Text("यहाँ कोई भी हिंदी वाक्य लिखें (Type Hindi text)") },
                minLines = 3,
                maxLines = 5,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = CardBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = NeonCyan,
                    unfocusedLabelColor = TextSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_tester_hindi_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                presetHindiLines.forEachIndexed { idx, line ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceDark,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { customHindiText = line }
                            .testTag("voice_tester_preset_$idx")
                    ) {
                        Text(
                            text = line,
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.5.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onSpeakHindiText(customHindiText, selectedEmotion) },
                    enabled = customHindiText.isNotBlank() && !isSynthesizing,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("voice_tester_speak_hindi_button")
                ) {
                    Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Speak Hindi (${if (isFemaleSelected) "Aarti" else "Male"})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }

                OutlinedButton(
                    onClick = onStopVoice,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFFFF7597)),
                    modifier = Modifier
                        .height(50.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("voice_tester_stop_button")
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = "Stop Voice", tint = Color(0xFFFF7597))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Stop", color = Color(0xFFFF7597), fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun VoiceOptionTestCard(
    title: String,
    subtitle: String,
    description: String,
    accentColor: Color,
    emoji: String,
    isSelected: Boolean,
    previewButtonLabel: String,
    cardTag: String,
    selectTag: String,
    previewTag: String,
    onSelect: () -> Unit,
    onPreview: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) accentColor.copy(alpha = 0.14f) else SurfaceCard,
        border = BorderStroke(1.4.dp, if (isSelected) accentColor else CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onSelect)
            .testTag(cardTag)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = emoji, fontSize = 20.sp)
                    }
                    Column {
                        Text(
                            text = title,
                            color = Color.White,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = subtitle,
                            color = accentColor,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "$title Selected",
                        tint = StatusSuccess
                    )
                }
            }

            Text(
                text = description,
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 11.5.sp,
                lineHeight = 16.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSelect,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (isSelected) StatusSuccess else CardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag(selectTag)
                ) {
                    Text(
                        text = if (isSelected) "Active Voice" else "Use This Voice",
                        color = if (isSelected) StatusSuccess else Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Button(
                    onClick = onPreview,
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag(previewTag)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = previewButtonLabel,
                        modifier = Modifier.size(16.dp),
                        tint = Color.Black
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = previewButtonLabel,
                        color = Color.Black,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}
