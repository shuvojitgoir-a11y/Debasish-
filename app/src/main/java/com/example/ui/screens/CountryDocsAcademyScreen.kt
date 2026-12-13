package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CountryDocumentCategory
import com.example.data.DgAiGlobalCatalog
import com.example.data.GlobalUserContext
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextSecondary

@Composable
fun CountryDocsAcademyScreen(
    userContext: GlobalUserContext,
    isGenerating: Boolean,
    guideOutput: String?,
    errorMessage: String?,
    onSelectCountry: (String) -> Unit,
    onGenerateDocGuide: (country: String, category: CountryDocumentCategory, question: String) -> Unit,
    onSpeakText: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var selectedCountry by remember(userContext.country) {
        mutableStateOf(
            if (userContext.country == "Global / International") "United States" else userContext.country
        )
    }
    var customCountry by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(DgAiGlobalCatalog.DOCUMENT_CATEGORIES.first()) }
    var question by remember { mutableStateOf("") }

    val activeCountry = customCountry.trim().ifBlank { selectedCountry }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A1B2E), DeepSpace))),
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("docs_academy_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Documents & Gov Services",
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Country-Adaptive Official Process Guide ($activeCountry)",
                        color = NeonGreen,
                        fontSize = 11.sp
                    )
                }
            }

            // Official Issuer & Anti-Fraud Notice
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceCard,
                border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("docs_official_disclaimer_card")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = "Official Verification Notice", tint = StatusSuccess)
                    Text(
                        text = "Aarti adapts guidance to your chosen country and never locks to one country. Official documents can only be issued by authorized government or licensed institutions.",
                        color = Color(0xFFD8E2FF),
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                }
            }

            Text("1. Choose Country / Jurisdiction", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DgAiGlobalCatalog.SUPPORTED_COUNTRIES.filter { it != "Global / International" }.forEach { country ->
                    FilterChip(
                        selected = customCountry.isBlank() && selectedCountry == country,
                        onClick = {
                            customCountry = ""
                            selectedCountry = country
                            onSelectCountry(country)
                        },
                        label = { Text(country, fontSize = 11.sp) }
                    )
                }
            }

            OutlinedTextField(
                value = customCountry,
                onValueChange = { customCountry = it },
                label = { Text("Or type any country (e.g., Kenya, Nigeria, Philippines, Japan...)") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonGreen,
                    unfocusedBorderColor = CardBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = NeonGreen,
                    unfocusedLabelColor = TextSecondary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("docs_custom_country_input")
            )

            Text("2. Select Document or Civic Process", color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DgAiGlobalCatalog.DOCUMENT_CATEGORIES.forEach { cat ->
                    val isSel = cat.id == selectedCategory.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSel) NeonGreen.copy(alpha = 0.16f) else SurfaceCard,
                        border = BorderStroke(1.dp, if (isSel) NeonGreen else CardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedCategory = cat }
                            .testTag("doc_cat_${cat.id}")
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(cat.title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            Text(cat.subtitle, color = TextSecondary, fontSize = 11.sp)
                            Text("Verify: ${cat.verificationTip}", color = NeonCyan, fontSize = 10.5.sp)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = question,
                onValueChange = { question = it },
                label = { Text("Specific need (new, renewal, correction, status check, fees)") },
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
                    .testTag("docs_question_input")
            )

            Button(
                onClick = { onGenerateDocGuide(activeCountry, selectedCategory, question) },
                enabled = !isGenerating,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("btn_generate_doc_guide")
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Checking $activeCountry procedure...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Rounded.AccountBalance, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Get $activeCountry Official Step-by-Step Guide", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusError.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, StatusError),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(errorMessage, color = Color(0xFFFFB4AB), fontSize = 12.sp, modifier = Modifier.padding(12.dp))
                }
            }

            if (!guideOutput.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceCard,
                    border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("docs_guide_result_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("$activeCountry • ${selectedCategory.title}", color = NeonGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onSpeakText(guideOutput) }) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Read guide aloud", tint = NeonGreen)
                            }
                        }
                        Text(guideOutput, color = Color.White, fontSize = 12.5.sp, lineHeight = 19.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
