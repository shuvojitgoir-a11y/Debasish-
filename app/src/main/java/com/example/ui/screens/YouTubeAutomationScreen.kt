package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.controller.VideoCreationProgress
import com.example.data.youtube.AutomationInteractionEntity
import com.example.data.youtube.YouTubeAutomationSettingsEntity
import com.example.data.youtube.YouTubeChannelEntity
import com.example.data.youtube.YouTubeLogEntity
import com.example.data.youtube.YouTubeUserEntity
import com.example.data.youtube.YouTubeVideoEntity
import com.example.ui.theme.CardDark
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextMuted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun YouTubeAutomationScreen(
    users: List<YouTubeUserEntity>,
    activeUser: YouTubeUserEntity?,
    channels: List<YouTubeChannelEntity>,
    selectedChannel: YouTubeChannelEntity?,
    settings: YouTubeAutomationSettingsEntity?,
    videos: List<YouTubeVideoEntity>,
    interactions: List<AutomationInteractionEntity> = emptyList(),
    logs: List<YouTubeLogEntity>,
    isAutomationRunning: Boolean,
    isInstagramRunning: Boolean = true,
    isFacebookActive: Boolean = true,
    activeProgress: VideoCreationProgress?,
    initialTabIndex: Int = 0,
    onSwitchUser: (String) -> Unit,
    onSelectChannel: (String) -> Unit,
    onAuthorizeNewChannel: (channelTitle: String, handle: String, email: String) -> Unit,
    onAddNewUser: (name: String, email: String, role: String) -> Unit,
    onToggleMasterAutomation: (Boolean) -> Unit = {},
    onToggleInstagramAutomation: (Boolean) -> Unit = {},
    onVoiceActivateMaster: () -> Unit = {},
    onVoiceActivateInstagram: () -> Unit = {},
    onVoiceActivateYouTube: () -> Unit = {},
    onVoiceStopAutomation: () -> Unit = {},
    onStartShortsCreation: () -> Unit = {},
    onStartInstagramReelCreation: () -> Unit = {},
    onStart3DayLongVideoCreation: () -> Unit = {},
    onSimulateDM: (String, String) -> Unit = { _, _ -> },
    onDismissProgress: () -> Unit,
    onSaveSettings: (YouTubeAutomationSettingsEntity) -> Unit,
    onDeleteVideo: (Long) -> Unit,
    onClearLogs: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    androidx.activity.compose.BackHandler { onBack() }
    var selectedTab by remember(initialTabIndex) { mutableIntStateOf(initialTabIndex.coerceIn(0, 5)) }
    var showUserSwitchDialog by remember { mutableStateOf(false) }
    var showAddChannelDialog by remember { mutableStateOf(false) }
    var showAddUserDialog by remember { mutableStateOf(false) }
    var viewingVideoDetail by remember { mutableStateOf<YouTubeVideoEntity?>(null) }
    var testDmInput by remember { mutableStateOf("DG AI") }
    var testDmSender by remember { mutableStateOf("@creator_aarav") }

    val infiniteTransition = rememberInfiniteTransition(label = "pulse_glow")
    val pulseGlow by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "yt_pulse"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DeepSpace)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            // 1. TOP HEADER BAR WITH USER ISOLATION
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "DG AI",
                                fontWeight = FontWeight.Black,
                                fontSize = 18.sp,
                                color = NeonCyan
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Advanced Automation",
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                        }
                        Text(
                            text = "YouTube + Instagram + Facebook ft. Suvojit",
                            fontSize = 11.sp,
                            color = TextMuted
                        )
                    }
                }

                // Active Profile Switcher (Owner vs Regular User)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(SurfaceDark)
                        .border(1.dp, NeonBlue.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                        .clickable { showUserSwitchDialog = true }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (activeUser?.role == "OWNER") NeonCyan else Color(0xFFFF2A85))
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = activeUser?.name ?: "Boss (Owner)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Rounded.SwitchAccount,
                        contentDescription = "Switch User",
                        tint = NeonCyan,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // 2. MASTER AUTOMATION STATUS & VOICE PILLS
            MasterAutomationBanner(
                isMasterRunning = isAutomationRunning,
                isInstagramRunning = isInstagramRunning,
                isFacebookActive = isFacebookActive,
                pulseGlow = pulseGlow,
                onVoiceMasterOn = onVoiceActivateMaster,
                onVoiceInstagramOn = onVoiceActivateInstagram,
                onVoiceYouTubeOn = onVoiceActivateYouTube,
                onVoiceMasterOff = onVoiceStopAutomation
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 3. AUTOMATIC LANGUAGE & AUDIENCE BAR
            LanguageAudienceBar(
                targetRegion = settings?.targetRegion ?: "INDIA",
                onRegionChange = { newRegion ->
                    settings?.let { s ->
                        onSaveSettings(s.copy(targetRegion = newRegion))
                    }
                }
            )

            Spacer(modifier = Modifier.height(6.dp))

            // 4. SCROLLABLE TABS ROW
            val tabTitles = listOf(
                "3D Studio",
                "Queue & Content",
                "Instagram DMs",
                "Connected Accounts",
                "Strategy & Schedule",
                "Audit Logs"
            )
            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                containerColor = SurfaceDark,
                contentColor = NeonCyan,
                edgePadding = 0.dp,
                indicator = { tabPositions ->
                    TabRowDefaults.SecondaryIndicator(
                        Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                        color = NeonCyan
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
            ) {
                tabTitles.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            Text(
                                text = title,
                                fontSize = 11.5.sp,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedTab == index) NeonCyan else Color.White.copy(alpha = 0.7f)
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 5. TAB CONTENT
            when (selectedTab) {
                0 -> AdvancedStudioTabContent(
                    activeProgress = activeProgress,
                    onStartShorts = onStartShortsCreation,
                    onStartReel = onStartInstagramReelCreation,
                    onStartLongVideo = onStart3DayLongVideoCreation,
                    onDismissProgress = onDismissProgress,
                    selectedChannel = selectedChannel,
                    settings = settings
                )
                1 -> QueueAndContentTabContent(
                    videos = videos,
                    onViewDetail = { viewingVideoDetail = it },
                    onDelete = onDeleteVideo
                )
                2 -> InstagramDmTabContent(
                    interactions = interactions,
                    testDmInput = testDmInput,
                    testDmSender = testDmSender,
                    onInputTextChange = { testDmInput = it },
                    onSenderChange = { testDmSender = it },
                    onSendTest = { onSimulateDM(testDmSender, testDmInput) }
                )
                3 -> ConnectedAccountsTabContent(
                    activeUser = activeUser,
                    channels = channels,
                    selectedChannel = selectedChannel,
                    settings = settings,
                    onSelectChannel = onSelectChannel,
                    onAddChannel = { showAddChannelDialog = true },
                    onSaveSettings = onSaveSettings
                )
                4 -> StrategySettingsTabContent(
                    settings = settings,
                    onSave = onSaveSettings
                )
                5 -> LogsTabContent(
                    logs = logs,
                    onClear = onClearLogs
                )
            }
        }

        // USER SWITCHER MODAL
        if (showUserSwitchDialog) {
            UserSwitcherDialog(
                users = users,
                activeUserId = activeUser?.id ?: "",
                onSelectUser = {
                    onSwitchUser(it)
                    showUserSwitchDialog = false
                },
                onAddNewUser = {
                    showUserSwitchDialog = false
                    showAddUserDialog = true
                },
                onDismiss = { showUserSwitchDialog = false }
            )
        }

        // ADD NEW AUTHORIZED CHANNEL MODAL
        if (showAddChannelDialog) {
            AddAuthorizedChannelDialog(
                activeUser = activeUser,
                onAuthorize = { title, handle, email ->
                    onAuthorizeNewChannel(title, handle, email)
                    showAddChannelDialog = false
                },
                onDismiss = { showAddChannelDialog = false }
            )
        }

        // ADD NEW USER MODAL
        if (showAddUserDialog) {
            AddNewUserDialog(
                onAdd = { name, email, role ->
                    onAddNewUser(name, email, role)
                    showAddUserDialog = false
                },
                onDismiss = { showAddUserDialog = false }
            )
        }

        // VIDEO DETAIL MODAL
        viewingVideoDetail?.let { video ->
            VideoDetailModal(
                video = video,
                onDismiss = { viewingVideoDetail = null }
            )
        }
    }
}

@Composable
private fun MasterAutomationBanner(
    isMasterRunning: Boolean,
    isInstagramRunning: Boolean,
    isFacebookActive: Boolean,
    pulseGlow: Float,
    onVoiceMasterOn: () -> Unit,
    onVoiceInstagramOn: () -> Unit,
    onVoiceYouTubeOn: () -> Unit,
    onVoiceMasterOff: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isMasterRunning) Color(0xFF0D1B2A) else SurfaceDark
        ),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isMasterRunning) NeonCyan.copy(alpha = pulseGlow) else NeonBlue.copy(alpha = 0.3f)
        )
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (isMasterRunning) NeonGreen else TextMuted)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isMasterRunning) "Master Automation: ACTIVE" else "Master Automation: IDLE",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color.White
                    )
                }

                Text(
                    text = "Zero-Payment Guaranteed 🛡️",
                    fontSize = 10.sp,
                    color = NeonGreen,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Platform Active Pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PlatformStatusPill(label = "YouTube Shorts", active = isMasterRunning, color = Color(0xFFFF0000))
                PlatformStatusPill(label = "3-Day Long Video", active = isMasterRunning, color = NeonBlue)
                PlatformStatusPill(label = "Instagram Reel + DM", active = isMasterRunning || isInstagramRunning, color = Color(0xFFE1306C))
                PlatformStatusPill(label = "Facebook Post", active = isMasterRunning && isFacebookActive, color = Color(0xFF1877F2))
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Quick Voice Command Trigger Chips
            Text(
                text = "Voice Commands:",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = TextMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    VoiceCommandChip(
                        command = "“Aarti, Automation ON करो।”",
                        color = NeonCyan,
                        onClick = onVoiceMasterOn
                    )
                }
                item {
                    VoiceCommandChip(
                        command = "“Aarti, Instagram Automation ON करो।”",
                        color = Color(0xFFE1306C),
                        onClick = onVoiceInstagramOn
                    )
                }
                item {
                    VoiceCommandChip(
                        command = "“Aarti, YouTube Automation ON करो।”",
                        color = Color(0xFFFF0000),
                        onClick = onVoiceYouTubeOn
                    )
                }
                item {
                    VoiceCommandChip(
                        command = "“Aarti, Automation OFF करो।”",
                        color = Color(0xFFFF2A85),
                        onClick = onVoiceMasterOff
                    )
                }
            }
        }
    }
}

@Composable
private fun PlatformStatusPill(label: String, active: Boolean, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) color.copy(alpha = 0.2f) else DeepSpace)
            .border(0.8.dp, if (active) color else CardDark, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (active) NeonGreen else TextMuted)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (active) Color.White else TextMuted
            )
        }
    }
}

@Composable
private fun VoiceCommandChip(command: String, color: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceDark)
            .border(1.dp, color.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Mic,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(13.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = command,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

@Composable
private fun LanguageAudienceBar(
    targetRegion: String,
    onRegionChange: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, CardDark)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Language,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Automatic Language & Audience System",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    val langDesc = when (targetRegion.uppercase()) {
                        "INDIA" -> "🇮🇳 India Target: Hindi Voice + Hindi Captions"
                        "USA" -> "🇺🇸 USA Target: English Voice + English Captions"
                        "JAPAN" -> "🇯🇵 Japan Target: Japanese Voice + Japanese Captions"
                        else -> "🌐 Global Target: English Voice + English Captions"
                    }
                    Text(text = langDesc, fontSize = 9.5.sp, color = NeonGreen)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("INDIA", "USA", "JAPAN", "GLOBAL").forEach { region ->
                    val isSelected = targetRegion.equals(region, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isSelected) NeonCyan.copy(alpha = 0.25f) else DeepSpace)
                            .border(1.dp, if (isSelected) NeonCyan else CardDark, RoundedCornerShape(4.dp))
                            .clickable { onRegionChange(region) }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = region.take(2),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) NeonCyan else TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdvancedStudioTabContent(
    activeProgress: VideoCreationProgress?,
    onStartShorts: () -> Unit,
    onStartReel: () -> Unit,
    onStartLongVideo: () -> Unit,
    onDismissProgress: () -> Unit,
    selectedChannel: YouTubeChannelEntity?,
    settings: YouTubeAutomationSettingsEntity?
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // SUVOJIT 3D RECURRING CHARACTER CARD
        item {
            SuvojitCharacterShowcaseCard()
        }

        // ACTIVE PIPELINE RENDERING PROGRESS
        item {
            if (activeProgress != null) {
                ActiveProgressCard(progress = activeProgress, onDismiss = onDismissProgress)
            }
        }

        // ONE-CLICK CREATION WORKFLOWS
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, CardDark)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "Autonomous Content Engines",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "13-Step Production: Idea → Story → Script → 3D Model → Scene → Animation → Camera → Voice → Music → Captions → Editing → Render",
                        fontSize = 10.sp,
                        color = TextMuted,
                        lineHeight = 13.sp
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // 1. YouTube Shorts (9:16)
                        Button(
                            onClick = onStartShorts,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF0000)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("YouTube Shorts", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        // 2. Instagram Reel with DG AI Promo
                        Button(
                            onClick = onStartReel,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE1306C)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Instagram Reel", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // 3. 3-Day Long Video (5-10 Min 16:9)
                    Button(
                        onClick = onStartLongVideo,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonBlue),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Movie, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Generate 3-Day Long Video (5–10 Min Documentary)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // ANTI-DUPLICATE & STORY ENGINE STATS
        item {
            AntiDuplicateAndHookEngineCard()
        }
    }
}

@Composable
private fun SuvojitCharacterShowcaseCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, NeonBlue.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(NeonGreen)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Main Character — Suvojit",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                }
                Text(
                    text = "Recurring 3D Identity Locked",
                    fontSize = 10.5.sp,
                    color = NeonCyan,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(105.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.5.dp, Brush.linearGradient(listOf(NeonCyan, NeonPurple)), RoundedCornerShape(12.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_suvojit_character),
                        contentDescription = "Suvojit 3D Character",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SpecRow(label = "Face & Eyes", value = "Young Indian tech creator, almond warm brown eyes")
                    SpecRow(label = "Hairstyle", value = "Dark textured modern fade with stylish fringe")
                    SpecRow(label = "Outfit", value = "Deep blue & charcoal tech bomber jacket")
                    SpecRow(label = "Captions", value = "Synchronized full captions throughout the video")
                    SpecRow(label = "Voice Persona", value = "Warm, natural creator voice (Hindi/English/Japanese)")
                }
            }
        }
    }
}

@Composable
private fun AntiDuplicateAndHookEngineCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, CardDark)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SmartToy, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Advanced AI Content & Anti-Duplicate Engine",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    color = Color.White
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "• Duplicate Detection: Compares new storylines against generation history to ensure 100% unique plots.\n• High Retention Hooks: Generates curiosity-driven opening lines in the first 3 seconds.\n• 3-Day Long Video Engine: Generates full 5-10 minute 4-chapter deep-dive 3D documentaries every 3 days.\n• Zero Repetition: Never simply re-edits or recycles old scenes.",
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.8f),
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            text = "$label: ",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = NeonCyan
        )
        Text(
            text = value,
            fontSize = 10.sp,
            color = Color.White.copy(alpha = 0.85f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ActiveProgressCard(
    progress: VideoCreationProgress,
    onDismiss: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1828)),
        shape = RoundedCornerShape(14.dp),
        border = androidx.compose.foundation.BorderStroke(1.5.dp, NeonCyan.copy(alpha = 0.8f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (progress.isComplete) Icons.Rounded.CheckCircle else Icons.Rounded.SmartToy,
                        contentDescription = null,
                        tint = if (progress.isComplete) NeonGreen else NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (progress.isComplete) "Complete & Scheduled! 🎉" else "Live 3D Pipeline (Step ${progress.currentStepIndex}/${progress.totalSteps})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.5.sp,
                        color = Color.White
                    )
                }
                if (progress.isComplete) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = TextMuted)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            LinearProgressIndicator(
                progress = { progress.progressPercent / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = if (progress.isComplete) NeonGreen else NeonCyan,
                trackColor = SurfaceDark
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = progress.currentStepTitle,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = NeonCyan
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = progress.stepDescription,
                fontSize = 10.5.sp,
                color = Color.White.copy(alpha = 0.85f),
                lineHeight = 14.sp
            )

            if (progress.captionsPreview.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(SurfaceDark)
                        .padding(6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Subtitles, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Synchronized Captions: ${progress.captionsPreview.take(60)}...",
                            fontSize = 9.5.sp,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }

            if (progress.dgAiPromoPreview.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(0xFF2A153A))
                        .padding(6.dp)
                ) {
                    Text(
                        text = "DG AI Promotion CTA: \"${progress.dgAiPromoPreview}\"",
                        fontSize = 9.5.sp,
                        color = Color(0xFFFF80DF),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueAndContentTabContent(
    videos: List<YouTubeVideoEntity>,
    onViewDetail: (YouTubeVideoEntity) -> Unit,
    onDelete: (Long) -> Unit
) {
    if (videos.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = TextMuted, modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(8.dp))
                Text("No Content Generated Yet", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Speak “Aarti, Automation ON करो।” to start generating YouTube Shorts, 3-Day Long Videos, and Instagram Reels.",
                    fontSize = 11.sp,
                    color = TextMuted,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(videos, key = { it.id }) { video ->
                VideoQueueItemCard(
                    video = video,
                    onClick = { onViewDetail(video) },
                    onDelete = { onDelete(video.id) }
                )
            }
        }
    }
}

@Composable
private fun VideoQueueItemCard(
    video: YouTubeVideoEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, CardDark)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(if (video.videoFormat == "LONG_16_9") 95.dp else 55.dp)
                    .height(80.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(1.dp, NeonBlue.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_suvojit_shorts_cover),
                    contentDescription = "Cover",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(2.dp)
                        .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    val durationStr = if (video.videoFormat == "LONG_16_9") "08:12" else "0:42"
                    Text(text = durationStr, fontSize = 8.sp, color = Color.White)
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val (platformBadge, platformColor) = when (video.platform) {
                        "YOUTUBE_LONG" -> "YT Long (3-Day)" to NeonBlue
                        "INSTAGRAM_REEL" -> "Instagram Reel" to Color(0xFFE1306C)
                        "FACEBOOK_POST" -> "Facebook" to Color(0xFF1877F2)
                        else -> "YT Shorts" to Color(0xFFFF0000)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(platformColor.copy(alpha = 0.2f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(text = platformBadge, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = platformColor)
                    }

                    val dateStr = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(video.scheduledEpoch))
                    Text(text = dateStr, fontSize = 9.sp, color = TextMuted)
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = video.videoTitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Lang: ${video.languageVoice} • Captions: ✓",
                        fontSize = 9.5.sp,
                        color = NeonGreen
                    )
                    if (video.hasDgAiPromotion) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "• DG AI Promo: ✓", fontSize = 9.5.sp, color = Color(0xFFFF80DF))
                    }
                }
            }

            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Delete",
                    tint = TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun InstagramDmTabContent(
    interactions: List<AutomationInteractionEntity>,
    testDmInput: String,
    testDmSender: String,
    onInputTextChange: (String) -> Unit,
    onSenderChange: (String) -> Unit,
    onSendTest: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE1306C).copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.QuestionAnswer, contentDescription = null, tint = Color(0xFFE1306C), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Instagram DM & Comments Keyword Responder",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Rules:\n1. If any user DMs or comments “DG AI”, automatically reply with official DG AI link.\n2. Strictly no promotion of pricing, paid plan, or free trial.\n3. User privacy protected; sensitive queries flagged for manual review.",
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.85f),
                        lineHeight = 14.sp
                    )
                }
            }
        }

        // Test DM simulator
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, CardDark)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(text = "Simulate Incoming Instagram DM:", fontWeight = FontWeight.Bold, fontSize = 11.5.sp, color = NeonCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = testDmSender,
                            onValueChange = onSenderChange,
                            label = { Text("Sender Handle") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonCyan, unfocusedBorderColor = CardDark)
                        )
                        OutlinedTextField(
                            value = testDmInput,
                            onValueChange = onInputTextChange,
                            label = { Text("Message") },
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonCyan, unfocusedBorderColor = CardDark)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onSendTest,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE1306C)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Send Simulated DM & Trigger Auto-Reply", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Text(
                text = "Automated Interaction Log (${interactions.size}):",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = Color.White
            )
        }

        items(interactions) { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1626)),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, CardDark)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = "${item.platform} • ${item.senderHandle}", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = NeonCyan)
                        Text(
                            text = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(item.timestamp)),
                            fontSize = 9.sp,
                            color = TextMuted
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(text = "Received: \"${item.incomingMessage}\"", fontSize = 10.sp, color = Color.White.copy(alpha = 0.8f))
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(text = "Auto-Reply: \"${item.autoReplySent}\"", fontSize = 10.sp, color = NeonGreen)
                }
            }
        }
    }
}

@Composable
private fun ConnectedAccountsTabContent(
    activeUser: YouTubeUserEntity?,
    channels: List<YouTubeChannelEntity>,
    selectedChannel: YouTubeChannelEntity?,
    settings: YouTubeAutomationSettingsEntity?,
    onSelectChannel: (String) -> Unit,
    onAddChannel: () -> Unit,
    onSaveSettings: (YouTubeAutomationSettingsEntity) -> Unit
) {
    var showInstagramDialog by remember { mutableStateOf(false) }
    var showFacebookDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, NeonGreen.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "OAuth Security & Account Isolation",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "• All platforms connect strictly via official Google OAuth 2.0 and Meta Graph API.\n• User data, tokens, and content are completely isolated to profile '${activeUser?.name}'.\n• Zero-Payment: No automatic spending or paid ad campaigns ever run.",
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.8f),
                        lineHeight = 14.sp
                    )
                }
            }
        }

        // Platform 1: YouTube Channels
        item {
            AccountSectionHeader(title = "1. YouTube Channel (Google OAuth 2.0)", onAdd = onAddChannel)
        }
        items(channels) { ch ->
            val isSelected = ch.channelId == selectedChannel?.channelId
            ConnectedAccountCard(
                title = ch.channelTitle,
                handle = ch.channelHandle,
                stats = "${ch.subscriberCount} Subscribers",
                isSelected = isSelected,
                platformColor = Color(0xFFFF0000),
                onClick = { onSelectChannel(ch.channelId) }
            )
        }

        // Platform 2: Instagram Account
        item {
            val isInstaActive = settings?.isInstagramEnabled != false
            AccountSectionHeader(
                title = "2. Instagram Account (Meta OAuth)",
                onAdd = { showInstagramDialog = true }
            )
            ConnectedAccountCard(
                title = "DG AI Instagram Creator",
                handle = settings?.connectedInstagramHandle ?: "@dgai.official",
                stats = if (isInstaActive) "Auto-DM Responder Ready" else "Automation Paused",
                isSelected = isInstaActive,
                platformColor = Color(0xFFE1306C),
                onClick = { showInstagramDialog = true }
            )
        }

        // Platform 3: Facebook Page
        item {
            val isFbActive = settings?.isFacebookEnabled != false
            AccountSectionHeader(
                title = "3. Facebook Page (Meta Cross-Post)",
                onAdd = { showFacebookDialog = true }
            )
            ConnectedAccountCard(
                title = settings?.connectedFacebookPageTitle ?: "DG AI Official Creator Studio",
                handle = if (isFbActive) "Meta Cross-Post Active" else "Paused",
                stats = "Authorized Page • Zero-Spend Mode",
                isSelected = isFbActive,
                platformColor = Color(0xFF1877F2),
                onClick = { showFacebookDialog = true }
            )
        }
    }

    if (showInstagramDialog && settings != null) {
        var handleInput by remember(settings) { mutableStateOf(settings.connectedInstagramHandle) }
        var enabledInput by remember(settings) { mutableStateOf(settings.isInstagramEnabled) }
        AlertDialog(
            onDismissRequest = { showInstagramDialog = false },
            title = { Text("Configure Instagram Account", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = handleInput,
                        onValueChange = { handleInput = it },
                        label = { Text("Instagram Handle") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { enabledInput = !enabledInput },
                        colors = ButtonDefaults.buttonColors(containerColor = if (enabledInput) Color(0xFFE1306C) else CardDark),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (enabledInput) "Instagram Automation: ON" else "Instagram Automation: PAUSED")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val normalized = handleInput.trim().ifBlank { "@dgai.official" }.let {
                            if (it.startsWith("@")) it else "@$it"
                        }
                        onSaveSettings(
                            settings.copy(
                                connectedInstagramHandle = normalized,
                                isInstagramEnabled = enabledInput
                            )
                        )
                        showInstagramDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonBlue)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showInstagramDialog = false }) { Text("Cancel", color = TextMuted) }
            },
            containerColor = SurfaceDark,
            shape = RoundedCornerShape(16.dp)
        )
    }

    if (showFacebookDialog && settings != null) {
        var pageTitleInput by remember(settings) { mutableStateOf(settings.connectedFacebookPageTitle) }
        var enabledInput by remember(settings) { mutableStateOf(settings.isFacebookEnabled) }
        AlertDialog(
            onDismissRequest = { showFacebookDialog = false },
            title = { Text("Configure Facebook Page", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pageTitleInput,
                        onValueChange = { pageTitleInput = it },
                        label = { Text("Facebook Page Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { enabledInput = !enabledInput },
                        colors = ButtonDefaults.buttonColors(containerColor = if (enabledInput) Color(0xFF1877F2) else CardDark),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (enabledInput) "Facebook Cross-Post: ON" else "Facebook Cross-Post: PAUSED")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanTitle = pageTitleInput.trim().ifBlank { "DG AI Official Creator Studio" }
                        onSaveSettings(
                            settings.copy(
                                connectedFacebookPageTitle = cleanTitle,
                                isFacebookEnabled = enabledInput
                            )
                        )
                        showFacebookDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonBlue)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showFacebookDialog = false }) { Text("Cancel", color = TextMuted) }
            },
            containerColor = SurfaceDark,
            shape = RoundedCornerShape(16.dp)
        )
    }
}

@Composable
private fun AccountSectionHeader(title: String, onAdd: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
        TextButton(onClick = onAdd, contentPadding = PaddingValues(0.dp)) {
            Text(text = "+ Connect", fontSize = 10.5.sp, color = NeonCyan)
        }
    }
}

@Composable
private fun ConnectedAccountCard(
    title: String,
    handle: String,
    stats: String,
    isSelected: Boolean,
    platformColor: Color,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = if (isSelected) Color(0xFF0F1E33) else SurfaceDark),
        shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (isSelected) platformColor else CardDark)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(platformColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(text = title, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                    Text(text = "$handle • $stats", fontSize = 10.sp, color = TextMuted)
                }
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(NeonGreen.copy(alpha = 0.2f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(text = "AUTHORIZED", fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = NeonGreen)
                }
            }
        }
    }
}

@Composable
private fun StrategySettingsTabContent(
    settings: YouTubeAutomationSettingsEntity?,
    onSave: (YouTubeAutomationSettingsEntity) -> Unit
) {
    if (settings == null) return

    var category by remember(settings) { mutableStateOf(settings.preferredCategory) }
    var audience by remember(settings) { mutableStateOf(settings.targetAudience) }
    var publishTime by remember(settings) { mutableStateOf(settings.preferredPublishTime) }
    var dailyTarget by remember(settings) { mutableIntStateOf(settings.dailyVideosTarget) }
    var dgAiLink by remember(settings) { mutableStateOf(settings.officialDgAiLink) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(text = "Publishing Schedule & Strategy", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Content Topics & Categories") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonCyan, unfocusedBorderColor = CardDark)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = audience,
                        onValueChange = { audience = it },
                        label = { Text("Target Audience") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonCyan, unfocusedBorderColor = CardDark)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = dgAiLink,
                        onValueChange = { dgAiLink = it },
                        label = { Text("Official DG AI Link for DMs/Promotions") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonCyan, unfocusedBorderColor = CardDark)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = publishTime,
                        onValueChange = { publishTime = it },
                        label = { Text("Preferred Publish Time (e.g. 18:30)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = NeonCyan, unfocusedBorderColor = CardDark)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Daily YouTube Shorts: $dailyTarget", fontSize = 11.5.sp, color = Color.White)
                        Row {
                            Button(
                                onClick = { if (dailyTarget > 1) dailyTarget-- },
                                colors = ButtonDefaults.buttonColors(containerColor = CardDark),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) { Text("-") }
                            Spacer(modifier = Modifier.width(6.dp))
                            Button(
                                onClick = { if (dailyTarget < 5) dailyTarget++ },
                                colors = ButtonDefaults.buttonColors(containerColor = CardDark),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) { Text("+") }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "YouTube Long Video Cadence: Every 3 Days (5-10 Min 3D Documentary)",
                        fontSize = 11.sp,
                        color = NeonCyan,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            onSave(
                                settings.copy(
                                    preferredCategory = category,
                                    targetAudience = audience,
                                    preferredPublishTime = publishTime,
                                    dailyVideosTarget = dailyTarget,
                                    officialDgAiLink = dgAiLink
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NeonBlue),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Strategy Settings", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LogsTabContent(
    logs: List<YouTubeLogEntity>,
    onClear: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Audit Logs & Error Recovery (${logs.size})", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
            TextButton(onClick = onClear) {
                Text(text = "Clear Logs", fontSize = 11.sp, color = Color(0xFFFF2A85))
            }
        }

        if (logs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "No logs recorded yet.", fontSize = 12.sp, color = TextMuted)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(logs, key = { it.id }) { log ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = log.action,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (log.level == "SUCCESS") NeonGreen else NeonCyan
                                )
                                val timeStr = SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(Date(log.timestamp))
                                Text(text = timeStr, fontSize = 9.sp, color = TextMuted)
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = log.details,
                                fontSize = 9.5.sp,
                                color = Color.White.copy(alpha = 0.85f),
                                lineHeight = 13.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UserSwitcherDialog(
    users: List<YouTubeUserEntity>,
    activeUserId: String,
    onSelectUser: (String) -> Unit,
    onAddNewUser: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Switch User Profile (Multi-User)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        },
        text = {
            Column {
                Text(
                    text = "Boss (Owner) and each User have strictly isolated YouTube channels, settings, tokens, and video queue.",
                    fontSize = 11.sp,
                    color = TextMuted
                )
                Spacer(modifier = Modifier.height(10.dp))
                users.forEach { user ->
                    val isActive = user.id == activeUserId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isActive) Color(0xFF0F1E33) else DeepSpace)
                            .border(1.dp, if (isActive) NeonCyan else CardDark, RoundedCornerShape(8.dp))
                            .clickable { onSelectUser(user.id) }
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text = user.name, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (user.role == "OWNER") NeonCyan.copy(alpha = 0.2f) else NeonPurple.copy(alpha = 0.2f))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = user.role,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (user.role == "OWNER") NeonCyan else NeonPurple
                                    )
                                }
                            }
                            Text(text = user.email, fontSize = 9.5.sp, color = TextMuted)
                        }
                        if (isActive) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onAddNewUser,
                    colors = ButtonDefaults.buttonColors(containerColor = CardDark),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add New User Profile", fontSize = 11.5.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = NeonCyan) }
        },
        containerColor = SurfaceDark,
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
private fun AddAuthorizedChannelDialog(
    activeUser: YouTubeUserEntity?,
    onAuthorize: (title: String, handle: String, email: String) -> Unit,
    onDismiss: () -> Unit
) {
    var channelTitle by remember { mutableStateOf("") }
    var channelHandle by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(activeUser?.email ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Connect Official YouTube Channel", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        },
        text = {
            Column {
                Text(
                    text = "Authorizing for profile: ${activeUser?.name}. Requires Google OAuth with youtube.upload scope.",
                    fontSize = 11.sp,
                    color = TextMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = channelTitle,
                    onValueChange = { channelTitle = it },
                    label = { Text("Channel Name") },
                    placeholder = { Text("e.g. Suvojit Tech Arena") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = channelHandle,
                    onValueChange = { channelHandle = it },
                    label = { Text("Channel Handle") },
                    placeholder = { Text("@SuvojitTechArena") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Google Account Email") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (channelTitle.isNotBlank()) {
                        val handle = if (channelHandle.startsWith("@")) channelHandle else "@${channelHandle.ifBlank { "mychannel" }}"
                        onAuthorize(channelTitle, handle, email)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonBlue)
            ) {
                Text("Authorize & Connect")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
        },
        containerColor = SurfaceDark,
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
private fun AddNewUserDialog(
    onAdd: (name: String, email: String, role: String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Create New User Account", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        },
        text = {
            Column {
                Text(
                    text = "Regular users get their own separate workspace, channel authorization, and video generation queue.",
                    fontSize = 11.sp,
                    color = TextMuted
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("User Name") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email Address") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onAdd(name, email, "REGULAR_USER")
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonBlue)
            ) {
                Text("Create User")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
        },
        containerColor = SurfaceDark,
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
private fun VideoDetailModal(
    video: YouTubeVideoEntity,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = video.videoTitle,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "Platform: ${video.platform}", fontWeight = FontWeight.Bold, color = NeonGreen, fontSize = 10.5.sp)
                    Text(text = "Format: ${video.videoFormat}", color = NeonCyan, fontSize = 10.5.sp)
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(text = "Language: ${video.languageVoice} • Captions: ${video.languageCaptions}", fontWeight = FontWeight.Bold, color = NeonPurple, fontSize = 10.sp)

                Spacer(modifier = Modifier.height(6.dp))

                Text(text = "3D Story Plot:", fontWeight = FontWeight.Bold, color = NeonPurple, fontSize = 10.5.sp)
                Text(text = video.storyPlot, color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, lineHeight = 14.sp)

                Spacer(modifier = Modifier.height(6.dp))

                Text(text = "Suvojit's Script & Lines:", fontWeight = FontWeight.Bold, color = NeonPurple, fontSize = 10.5.sp)
                Text(text = video.scriptText, color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, lineHeight = 14.sp)

                if (video.hasDgAiPromotion) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(text = "Ending Promotion CTA (No Pricing):", fontWeight = FontWeight.Bold, color = Color(0xFFFF80DF), fontSize = 10.sp)
                    Text(text = video.promotionText, color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp)
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(text = "Hashtags:", fontWeight = FontWeight.Bold, color = NeonPurple, fontSize = 10.sp)
                Text(text = video.hashtags, color = NeonCyan, fontSize = 9.5.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = NeonCyan) }
        },
        containerColor = SurfaceDark,
        shape = RoundedCornerShape(16.dp)
    )
}
