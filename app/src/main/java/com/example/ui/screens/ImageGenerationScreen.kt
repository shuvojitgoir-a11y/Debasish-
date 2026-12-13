package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ImageGenerationDoc
import com.example.data.SubscriptionCatalog
import com.example.data.UserAccountDoc
import com.example.ui.ImageGenUiState
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StatusError
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextSecondary

@Composable
fun ImageGenerationScreen(
    account: UserAccountDoc?,
    prompt: String,
    aspectRatio: String,
    uiState: ImageGenUiState,
    history: List<ImageGenerationDoc>,
    onPromptChange: (String) -> Unit,
    onSelectAspectRatio: (String) -> Unit,
    onGenerateImage: () -> Unit,
    onSaveImage: () -> Unit,
    onUpgradeClick: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val plan = SubscriptionCatalog.findPlan(account?.planId)
    val credits = account?.creditsRemaining ?: plan.monthlyCredits.toLong()
    val imageUsed = account?.imageUsedThisMonth ?: 0L
    val ratios = listOf("1:1 Square", "16:9 Landscape", "9:16 Portrait", "4:3 Standard")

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("image_gen_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "AI Image Generation",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Powered by Gemini Nano Banana 2.1",
                            color = Color(0xFFFFD600),
                            fontSize = 11.sp
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFFFD600).copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, Color(0xFFFFD600))
                ) {
                    Text(
                        text = "${SubscriptionCatalog.COST_AI_IMAGE} cr / img",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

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
                        Text("Monthly Image Quota: $imageUsed / ${plan.imageLimitPerMonth}", color = TextSecondary, fontSize = 11.5.sp)
                    }
                    OutlinedButton(onClick = onUpgradeClick, shape = RoundedCornerShape(10.dp)) {
                        Text("Plans", color = NeonCyan, fontSize = 12.sp)
                    }
                }
            }

            OutlinedTextField(
                value = prompt,
                onValueChange = onPromptChange,
                label = { Text("Describe the image you want to create") },
                minLines = 3,
                maxLines = 5,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFFFFD600),
                    unfocusedBorderColor = CardBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = Color(0xFFFFD600),
                    unfocusedLabelColor = TextSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("image_prompt_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ratios.forEach { ratio ->
                    val active = aspectRatio == ratio
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) NeonBlue.copy(alpha = 0.28f) else SurfaceCard,
                        border = BorderStroke(1.dp, if (active) NeonCyan else CardBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectAspectRatio(ratio) }
                    ) {
                        Text(
                            text = ratio,
                            color = Color.White,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            Button(
                onClick = onGenerateImage,
                enabled = uiState !is ImageGenUiState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = NeonBlue),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("btn_generate_image")
            ) {
                Icon(Icons.Rounded.Image, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Generate AI Image (${SubscriptionCatalog.COST_AI_IMAGE} Credits)", fontWeight = FontWeight.Bold)
            }

            when (uiState) {
                is ImageGenUiState.Idle -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceCard,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Enter a detailed visual prompt above to generate artwork via Firebase AI Logic.",
                            color = TextSecondary,
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                is ImageGenUiState.Loading -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceCard,
                        border = BorderStroke(1.dp, NeonCyan),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = NeonCyan)
                            Text("Generating image with Gemini Nano Banana 2.1 (30-60s)...", color = Color.White, fontSize = 13.sp)
                        }
                    }
                }

                is ImageGenUiState.Success -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceCard,
                        border = BorderStroke(1.2.dp, NeonCyan),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("image_generated_result_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Image(
                                bitmap = uiState.bitmap.asImageBitmap(),
                                contentDescription = "Generated AI Image",
                                contentScale = ContentScale.FillWidth,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Button(
                                onClick = onSaveImage,
                                colors = ButtonDefaults.buttonColors(containerColor = NeonBlue),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save to Gallery", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                is ImageGenUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StatusError.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, StatusError),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("image_error_card")
                    ) {
                        Text(
                            text = uiState.message,
                            color = Color(0xFFFFB4AB),
                            fontSize = 12.5.sp,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            if (history.isNotEmpty()) {
                Text("Recent Image Generations", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                history.take(6).forEach { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceCard,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("${item.aspectRatio} • ${item.creditsUsed} cr", color = Color(0xFFFFD600), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(item.prompt, color = Color.White, fontSize = 12.5.sp, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}
