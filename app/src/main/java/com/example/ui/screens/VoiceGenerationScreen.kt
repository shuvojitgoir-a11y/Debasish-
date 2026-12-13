package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import java.util.Locale
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.SubscriptionCatalog
import com.example.data.UserAccountDoc
import com.example.data.VoiceGenerationDoc
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextSecondary

@Composable
fun VoiceGenerationScreen(
    account: UserAccountDoc?,
    prompt: String,
    selectedPersona: String,
    selectedTone: String,
    pitch: Float,
    speed: Float,
    isGenerating: Boolean,
    isPlayingAudio: Boolean,
    error: String?,
    generatedScript: String?,
    history: List<VoiceGenerationDoc>,
    onPromptChange: (String) -> Unit,
    onSelectPersona: (String) -> Unit,
    onSelectTone: (String) -> Unit,
    onPitchChange: (Float) -> Unit,
    onSpeedChange: (Float) -> Unit,
    onToggleConsent: (Boolean) -> Unit,
    onGenerateVoice: () -> Unit,
    onPlayVoice: (String?) -> Unit,
    onStopVoice: () -> Unit,
    onDownloadVoice: () -> Unit,
    onUpgradeClick: () -> Unit,
    onOpenVoiceTester: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var micPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        micPermissionGranted = granted
        Toast.makeText(
            context,
            if (granted) "Microphone permission enabled for voice input."
            else "Microphone permission denied. You can still type voice scripts safely.",
            Toast.LENGTH_SHORT
        ).show()
    }

    val plan = SubscriptionCatalog.findPlan(account?.planId)
    val credits = account?.creditsRemaining ?: plan.monthlyCredits.toLong()
    val voiceUsed = account?.voiceUsedThisMonth ?: 0L
    val consentAccepted = account?.voiceConsentAccepted == true

    val personas = listOf(
        "Cute Female Voice (Aarti)",
        "Natural Male Voice"
    )
    val tones = listOf("Happy", "Sad", "Love", "Caring", "Excited")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpace),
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
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("voice_gen_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "Aarti Voice Generation",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Available to all users • Private & Consent-Gated",
                            color = NeonCyan,
                            fontSize = 11.sp
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = NeonPurple.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, NeonPurple)
                ) {
                    Text(
                        text = "${SubscriptionCatalog.COST_AI_VOICE} cr / gen",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Quota & Credits Banner
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceCard,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("${plan.name} • $credits credits left", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Monthly Voice Quota: $voiceUsed / ${plan.voiceLimitPerMonth}", color = TextSecondary, fontSize = 11.5.sp)
                    }
                    OutlinedButton(
                        onClick = onUpgradeClick,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("voice_gen_upgrade_button")
                    ) {
                        Text("Plans", color = NeonCyan, fontSize = 12.sp)
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenVoiceTester,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.65f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_gen_open_tester_button")
            ) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open Voice Testing Lab (Female / Male & Hindi Test)", color = NeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }

            // Voice Consent, Privacy & Mic Permission Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceCard,
                border = BorderStroke(
                    1.dp,
                    if (consentAccepted) StatusSuccess.copy(alpha = 0.6f) else NeonPink.copy(alpha = 0.7f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_consent_card")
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
                                imageVector = if (consentAccepted) Icons.Rounded.CheckCircle else Icons.Rounded.Lock,
                                contentDescription = "Voice Privacy Consent",
                                tint = if (consentAccepted) StatusSuccess else NeonPink
                            )
                            Column {
                                Text(
                                    text = "Voice Consent & Privacy Control",
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Your scripts and voice outputs stay private to your Google UID and are never shared publicly.",
                                    color = TextSecondary,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }
                        }
                        Switch(
                            checked = consentAccepted,
                            onCheckedChange = onToggleConsent,
                            modifier = Modifier.testTag("voice_consent_switch"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = StatusSuccess
                            )
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (micPermissionGranted) "Microphone Permission: Granted" else "Microphone Permission: Optional",
                            color = if (micPermissionGranted) StatusSuccess else TextSecondary,
                            fontSize = 11.5.sp
                        )
                        if (!micPermissionGranted) {
                            OutlinedButton(
                                onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("voice_mic_permission_button")
                            ) {
                                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(15.dp), tint = NeonCyan)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Grant Mic", color = NeonCyan, fontSize = 11.5.sp)
                            }
                        }
                    }
                }
            }

            // Prompt & Persona Controls
            OutlinedTextField(
                value = prompt,
                onValueChange = onPromptChange,
                label = { Text("Enter topic or message for Aarti AI voice") },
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
                    .testTag("voice_prompt_input")
            )

            Text("Select Voice Persona", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                personas.forEach { persona ->
                    val active = selectedPersona == persona
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) NeonPurple.copy(alpha = 0.28f) else SurfaceCard,
                        border = BorderStroke(1.dp, if (active) NeonCyan else CardBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectPersona(persona) }
                    ) {
                        Text(
                            text = persona,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Text("Speaking Tone", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tones.forEach { tone ->
                    val active = selectedTone == tone
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) NeonBlue.copy(alpha = 0.3f) else SurfaceCard,
                        border = BorderStroke(1.dp, if (active) NeonCyan else CardBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectTone(tone) }
                    ) {
                        Text(
                            text = tone,
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceCard,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Pitch", color = Color.White, fontSize = 12.sp)
                        Text(String.format(Locale.US, "%.2fx", pitch), color = NeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = pitch,
                        onValueChange = onPitchChange,
                        valueRange = 0.65f..1.45f,
                        colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonPurple)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Speech Speed", color = Color.White, fontSize = 12.sp)
                        Text(String.format(Locale.US, "%.2fx", speed), color = NeonCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = speed,
                        onValueChange = onSpeedChange,
                        valueRange = 0.65f..1.45f,
                        colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonBlue)
                    )
                }
            }

            if (!error.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusError.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, StatusError),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(error, color = Color(0xFFFFB4AB), fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                }
            }

            Button(
                onClick = onGenerateVoice,
                enabled = !isGenerating && consentAccepted,
                colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("btn_generate_voice")
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generating AI Voice...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (consentAccepted) "Generate AI Voice (${SubscriptionCatalog.COST_AI_VOICE} Credits)" else "Accept Voice Consent Above",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (!generatedScript.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceCard,
                    border = BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(NeonCyan, NeonPink))),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("voice_generated_result_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Generated Aarti AI Voice Script", color = NeonCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(generatedScript, color = Color.White, fontSize = 13.5.sp, lineHeight = 19.sp)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { if (isPlayingAudio) onStopVoice() else onPlayVoice(generatedScript) },
                                colors = ButtonDefaults.buttonColors(containerColor = if (isPlayingAudio) NeonPink else NeonBlue),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(if (isPlayingAudio) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isPlayingAudio) "Stop" else "Play Audio")
                            }
                            OutlinedButton(
                                onClick = onDownloadVoice,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, tint = NeonCyan)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Export WAV", color = NeonCyan)
                            }
                        }
                    }
                }
            }

            if (history.isNotEmpty()) {
                Text("Your Private Voice History", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                history.take(8).forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceCard,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${item.persona} • ${item.tone}", color = NeonCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                Text(item.generatedScript, color = Color.White, fontSize = 12.sp, maxLines = 2)
                            }
                            IconButton(onClick = { onPlayVoice(item.generatedScript) }) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = "Replay voice", tint = NeonPink)
                            }
                        }
                    }
                }
            }
        }
    }
}
