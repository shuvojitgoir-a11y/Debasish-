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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.AcademyDomain
import com.example.data.DgAiGlobalCatalog
import com.example.data.GlobalUserContext
import com.example.data.SkillDepartment
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextSecondary

@Composable
fun AcademiesHubScreen(
    userContext: GlobalUserContext,
    completedKeys: Set<String>,
    isGenerating: Boolean,
    outputText: String?,
    errorMessage: String?,
    onUpdateContext: (GlobalUserContext) -> Unit,
    onRunAcademySession: (academy: AcademyDomain, topic: String, mode: String, question: String) -> Unit,
    onRunDepartmentGuide: (department: SkillDepartment, focusTopic: String) -> Unit,
    onToggleComplete: (String) -> Unit,
    onSpeakText: (String) -> Unit,
    onOpenCountryDocs: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = 7 Academies, 1 = 20 Skill Departments
    var selectedAcademy by remember { mutableStateOf(DgAiGlobalCatalog.ACADEMIES.first()) }
    var selectedTopic by remember(selectedAcademy.id) { mutableStateOf(selectedAcademy.topics.first()) }
    var selectedDepartment by remember { mutableStateOf(DgAiGlobalCatalog.SKILL_DEPARTMENTS.first()) }
    var customQuestion by remember { mutableStateOf("") }
    var showProfileEditor by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF14082E), DeepSpace))),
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
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("academies_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = "DG AI Global Academies",
                            color = Color.White,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "7 Academies • 20 Skill Departments • ${completedKeys.size} completed",
                            color = NeonCyan,
                            fontSize = 11.sp
                        )
                    }
                }
                OutlinedButton(
                    onClick = { showProfileEditor = !showProfileEditor },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("btn_toggle_learner_context")
                ) {
                    Icon(Icons.Rounded.Public, contentDescription = "Region & Language", tint = NeonCyan, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(userContext.preferredLanguage, color = NeonCyan, fontSize = 11.sp)
                }
            }

            // Adaptive Country / Language / Level / Memory Card
            if (showProfileEditor) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceCard,
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("learner_context_editor")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Adaptive Learning & Privacy Controls", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Language (no unnecessary mixing):", color = TextSecondary, fontSize = 11.5.sp)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DgAiGlobalCatalog.SUPPORTED_LANGUAGES.forEach { lang ->
                                FilterChip(
                                    selected = userContext.preferredLanguage == lang,
                                    onClick = { onUpdateContext(userContext.copy(preferredLanguage = lang)) },
                                    label = { Text(lang, fontSize = 11.sp) }
                                )
                            }
                        }
                        Text("Country / Jurisdiction:", color = TextSecondary, fontSize = 11.5.sp)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            DgAiGlobalCatalog.SUPPORTED_COUNTRIES.forEach { country ->
                                FilterChip(
                                    selected = userContext.country == country,
                                    onClick = { onUpdateContext(userContext.copy(country = country)) },
                                    label = { Text(country, fontSize = 11.sp) }
                                )
                            }
                        }
                        Text("Knowledge Level:", color = TextSecondary, fontSize = 11.5.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DgAiGlobalCatalog.KNOWLEDGE_LEVELS.forEach { lvl ->
                                FilterChip(
                                    selected = userContext.knowledgeLevel == lvl,
                                    onClick = { onUpdateContext(userContext.copy(knowledgeLevel = lvl)) },
                                    label = { Text(lvl, fontSize = 11.sp) }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Save Learning Memory & Progress", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                Text("You control whether Aarti remembers preferences", color = TextSecondary, fontSize = 10.5.sp)
                            }
                            Switch(
                                checked = userContext.memoryEnabled,
                                onCheckedChange = { onUpdateContext(userContext.copy(memoryEnabled = it)) },
                                modifier = Modifier.testTag("academies_memory_switch")
                            )
                        }
                    }
                }
            }

            // Tab Switcher + Country Docs Quick Jump
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { selectedTab = 0 },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedTab == 0) NeonBlue else SurfaceCard
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("tab_global_academies")
                ) {
                    Icon(Icons.Rounded.School, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("7 Academies", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = { selectedTab = 1 },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (selectedTab == 1) NeonPurple else SurfaceCard
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("tab_20_skill_departments")
                ) {
                    Icon(Icons.Rounded.Engineering, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("20 Skill Depts", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onOpenCountryDocs,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, NeonGreen),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_open_country_docs")
                ) {
                    Text("Gov Docs", color = NeonGreen, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (selectedTab == 0) {
                // 7 Global Academies
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DgAiGlobalCatalog.ACADEMIES.forEach { academy ->
                        val isSel = academy.id == selectedAcademy.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSel) academy.accentColor.copy(alpha = 0.16f) else SurfaceCard,
                            border = BorderStroke(1.dp, if (isSel) academy.accentColor else CardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedAcademy = academy }
                                .testTag("academy_card_${academy.id}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(academy.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                    Surface(shape = RoundedCornerShape(6.dp), color = academy.accentColor.copy(alpha = 0.2f)) {
                                        Text(
                                            text = academy.badge,
                                            color = academy.accentColor,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(academy.subtitle, color = TextSecondary, fontSize = 11.5.sp)
                                if (academy.policyNote != null) {
                                    Text(academy.policyNote, color = StatusSuccess, fontSize = 10.5.sp)
                                }
                            }
                        }
                    }
                }

                // Topic Chips for selected Academy
                Text("Select Lesson / Module:", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    selectedAcademy.topics.forEach { topic ->
                        val key = "${selectedAcademy.id}:$topic"
                        val done = completedKeys.contains(key)
                        FilterChip(
                            selected = selectedTopic == topic,
                            onClick = { selectedTopic = topic },
                            label = { Text(if (done) "✓ $topic" else topic, fontSize = 11.sp) }
                        )
                    }
                }

                OutlinedTextField(
                    value = customQuestion,
                    onValueChange = { customQuestion = it },
                    label = { Text("Ask Aarti or enter custom goal/question (optional)") },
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
                        .testTag("academy_question_input")
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onRunAcademySession(selectedAcademy, selectedTopic, "LESSON", customQuestion) },
                        enabled = !isGenerating,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_academy_lesson")
                    ) {
                        Text("Teach Me", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { onRunAcademySession(selectedAcademy, selectedTopic, "QUIZ", customQuestion) },
                        enabled = !isGenerating,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_academy_quiz")
                    ) {
                        Text("Quiz & Test", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onToggleComplete("${selectedAcademy.id}:$selectedTopic") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_mark_topic_done")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Mark Complete", tint = NeonGreen, modifier = Modifier.size(18.dp))
                    }
                }
            } else {
                // 20 Universal Skill Departments
                Text(
                    text = "20 Practical Skill Departments (${userContext.knowledgeLevel})",
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DgAiGlobalCatalog.SKILL_DEPARTMENTS.forEach { dept ->
                        val isSel = dept.id == selectedDepartment.id
                        val done = completedKeys.contains("dept:${dept.id}")
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSel) NeonPurple.copy(alpha = 0.2f) else SurfaceCard,
                            border = BorderStroke(1.dp, if (isSel) NeonCyan else CardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selectedDepartment = dept }
                                .testTag("skill_dept_card_${dept.number}")
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${dept.number}. ${dept.title}",
                                        color = Color.White,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (done) {
                                        Text("DONE", color = StatusSuccess, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(dept.focusSummary, color = TextSecondary, fontSize = 11.sp)
                                Text("Safety: ${dept.safetyFocus}", color = Color(0xFFFDE68A), fontSize = 10.5.sp)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = customQuestion,
                    onValueChange = { customQuestion = it },
                    label = { Text("Task / Repair / Project focus (e.g., ${selectedDepartment.starterProject})") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonPurple,
                        unfocusedBorderColor = CardBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = NeonPurple,
                        unfocusedLabelColor = TextSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dept_focus_input")
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onRunDepartmentGuide(selectedDepartment, customQuestion) },
                        enabled = !isGenerating,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_generate_dept_guide")
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Start Practical Tutorial & Safety", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onToggleComplete("dept:${selectedDepartment.id}") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_mark_dept_done")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Complete Department", tint = NeonGreen, modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (isGenerating) {
                Surface(shape = RoundedCornerShape(14.dp), color = SurfaceDark, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = NeonCyan, strokeWidth = 2.dp)
                        Text("Aarti is preparing personalized ${userContext.preferredLanguage} guidance...", color = Color.White, fontSize = 12.5.sp)
                    }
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

            if (!outputText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceCard,
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("academy_ai_output_card")
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Aarti Mentor Output", color = NeonCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { onSpeakText(outputText) }) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = "Listen", tint = NeonCyan)
                            }
                        }
                        Text(outputText, color = Color.White, fontSize = 12.5.sp, lineHeight = 19.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
