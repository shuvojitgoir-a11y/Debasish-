package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SubscriptionCatalog
import com.example.data.UserAccountDoc
import com.example.ui.Screen
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextSecondary

private data class DashboardToolItem(
    val title: String,
    val subtitle: String,
    val badge: String,
    val icon: ImageVector,
    val accent: Color,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun DashboardScreen(
    account: UserAccountDoc?,
    fallbackEmail: String,
    fallbackName: String,
    onNavigate: (Screen) -> Unit,
    onOpenVoiceAssistant: () -> Unit,
    onOpenYouTubeTools: () -> Unit,
    onOpenInstagramTools: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val plan = SubscriptionCatalog.findPlan(account?.planId)
    val creditsRemaining = account?.creditsRemaining ?: plan.monthlyCredits.toLong()
    val monthlyLimit = (account?.monthlyCreditsLimit ?: plan.monthlyCredits.toLong()).coerceAtLeast(1L)
    val creditFraction = (creditsRemaining.toFloat() / monthlyLimit.toFloat()).coerceIn(0f, 1f)

    val displayName = account?.displayName?.ifBlank { fallbackName } ?: fallbackName.ifBlank { "DG AI Creator" }
    val email = account?.email?.ifBlank { fallbackEmail } ?: fallbackEmail

    val tools = listOf(
        DashboardToolItem(
            title = "AI Chat",
            subtitle = "Stream chat + vision Q&A",
            badge = "${SubscriptionCatalog.COST_AI_CHAT} cr",
            icon = Icons.AutoMirrored.Rounded.Chat,
            accent = NeonCyan,
            testTag = "dash_card_chat"
        ) { onNavigate(Screen.AiChat) },
        DashboardToolItem(
            title = "Aarti Voice Assistant",
            subtitle = "Live 3D companion & mic",
            badge = "LIVE",
            icon = Icons.Rounded.AutoAwesome,
            accent = NeonPink,
            testTag = "dash_card_voice_assistant"
        ) { onOpenVoiceAssistant() },
        DashboardToolItem(
            title = "AI Voice Generation",
            subtitle = "Script & speech for all users",
            badge = "${SubscriptionCatalog.COST_AI_VOICE} cr",
            icon = Icons.Rounded.GraphicEq,
            accent = NeonPurple,
            testTag = "dash_card_voice_gen"
        ) { onNavigate(Screen.VoiceGeneration) },
        DashboardToolItem(
            title = "AI Image Generation",
            subtitle = "Gemini Nano Banana 2.1",
            badge = "${SubscriptionCatalog.COST_AI_IMAGE} cr",
            icon = Icons.Rounded.Image,
            accent = Color(0xFFFFD600),
            testTag = "dash_card_image_gen"
        ) { onNavigate(Screen.ImageGeneration) },
        DashboardToolItem(
            title = "AI Video Generation",
            subtitle = "Storyboard & voiceover player",
            badge = "${SubscriptionCatalog.COST_AI_VIDEO} cr",
            icon = Icons.Rounded.VideoLibrary,
            accent = Color(0xFF00E5FF),
            testTag = "dash_card_video_gen"
        ) { onNavigate(Screen.VideoGeneration) },
        DashboardToolItem(
            title = "YouTube AI Tools",
            subtitle = "Shorts & channel automation",
            badge = "PRO",
            icon = Icons.Rounded.PlayCircle,
            accent = Color(0xFFFF1744),
            testTag = "dash_card_youtube"
        ) { onOpenYouTubeTools() },
        DashboardToolItem(
            title = "Instagram AI Tools",
            subtitle = "Reels & DM smart assistant",
            badge = "REELS",
            icon = Icons.Rounded.CameraAlt,
            accent = Color(0xFFFF2A85),
            testTag = "dash_card_instagram"
        ) { onOpenInstagramTools() },
        DashboardToolItem(
            title = "Subscription Plans",
            subtitle = "Starter ₹99 to Ultimate ₹999",
            badge = plan.name,
            icon = Icons.Rounded.CreditCard,
            accent = Color(0xFFFB923C),
            testTag = "dash_card_subscriptions"
        ) { onNavigate(Screen.SubscriptionPlans) },
        DashboardToolItem(
            title = "Usage Credits",
            subtitle = "$creditsRemaining cr remaining",
            badge = "LEDGER",
            icon = Icons.Rounded.AccountBalanceWallet,
            accent = NeonGreen,
            testTag = "dash_card_credits"
        ) { onNavigate(Screen.UsageCredits) },
        DashboardToolItem(
            title = "Account Settings",
            subtitle = "Google account, voice consent",
            badge = "GOOGLE",
            icon = Icons.Rounded.ManageAccounts,
            accent = NeonBlue,
            testTag = "dash_card_settings"
        ) { onNavigate(Screen.Profile) },
        DashboardToolItem(
            title = "Academies & 20 Skills",
            subtitle = "Languages, STEM, Coding, Business & 20 Depts",
            badge = "GLOBAL",
            icon = Icons.Rounded.School,
            accent = NeonCyan,
            testTag = "dash_card_academies"
        ) { onNavigate(Screen.AcademiesHub) },
        DashboardToolItem(
            title = "Docs & Gov Services",
            subtitle = "Country-adaptive IDs, passports & portals",
            badge = "WORLD",
            icon = Icons.Rounded.AccountBalance,
            accent = NeonGreen,
            testTag = "dash_card_docs_gov"
        ) { onNavigate(Screen.CountryDocsAcademy) },
        DashboardToolItem(
            title = "Website & App Builder",
            subtitle = "Web, Android, API, UI/UX & debugging",
            badge = "BUILD",
            icon = Icons.Rounded.Code,
            accent = Color(0xFFFFD600),
            testTag = "dash_card_app_builder"
        ) { onNavigate(Screen.AppWebBuilder) },
        DashboardToolItem(
            title = "PDF & File Assistant",
            subtitle = "Summarize, explain, CSV & report Q&A",
            badge = "FILES",
            icon = Icons.Rounded.Description,
            accent = NeonPurple,
            testTag = "dash_card_pdf_docs"
        ) { onNavigate(Screen.DocumentAssistant) },
        DashboardToolItem(
            title = "Smart Life Planner",
            subtitle = "Daily routine, tasks & calendar reminders",
            badge = "LIFE",
            icon = Icons.AutoMirrored.Rounded.EventNote,
            accent = NeonPink,
            testTag = "dash_card_life_planner"
        ) { onNavigate(Screen.SmartLifePlanner) },
        DashboardToolItem(
            title = "Smart Lock & Wallpaper",
            subtitle = "Voice wake & 120+ live fingerprint designs",
            badge = "LIVE",
            icon = Icons.Rounded.Fingerprint,
            accent = NeonCyan,
            testTag = "dash_card_lock_wallpaper"
        ) { onNavigate(Screen.WallpaperPreview) },
        DashboardToolItem(
            title = "3D Gesture Particles",
            subtitle = "5,000-particle camera hand & sword studio",
            badge = "3D FX",
            icon = Icons.Rounded.PanTool,
            accent = Color(0xFF9EFF00),
            testTag = "dash_card_gesture_particles"
        ) { onNavigate(Screen.GestureParticles) }
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF15072D), DeepSpace, Color(0xFF0B0A1A)))
            ),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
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
                        modifier = Modifier.testTag("dashboard_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Home",
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column {
                        Text(
                            text = "DG AI User Dashboard",
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "All AI Studios, Automations & Credits",
                            color = Color(0xFFE0AAFF),
                            fontSize = 11.5.sp
                        )
                    }
                }
            }

            // Account + Plan + Credit Summary Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceCard,
                border = BorderStroke(
                    1.2.dp,
                    Brush.horizontalGradient(listOf(NeonCyan, Color(plan.accentHex)))
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_account_summary")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = email.ifBlank { "Google Account Connected" },
                                color = TextSecondary,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(plan.accentHex).copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, Color(plan.accentHex))
                        ) {
                            Text(
                                text = "${plan.name} • ${if (plan.priceInr == 0) "Free" else "₹${plan.priceInr}/mo"}",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Usage Credits",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                        Text(
                            text = "$creditsRemaining / $monthlyLimit credits",
                            color = NeonCyan,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    LinearProgressIndicator(
                        progress = { creditFraction },
                        color = NeonCyan,
                        trackColor = Color.White.copy(alpha = 0.1f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val voiceUsed = account?.voiceUsedThisMonth ?: 0L
                        val videoUsed = account?.videoUsedThisMonth ?: 0L
                        val imageUsed = account?.imageUsedThisMonth ?: 0L
                        Text(
                            text = "Voice: $voiceUsed/${plan.voiceLimitPerMonth}",
                            color = Color(0xFFD8B4FE),
                            fontSize = 11.sp
                        )
                        Text(
                            text = "Video: $videoUsed/${plan.videoLimitPerMonth}",
                            color = Color(0xFF93C5FD),
                            fontSize = 11.sp
                        )
                        Text(
                            text = "Images: $imageUsed/${plan.imageLimitPerMonth}",
                            color = Color(0xFFFDE68A),
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // 10 Dashboard Feature Cards (2-Column Grid)
            tools.chunked(2).forEach { rowTools ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowTools.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SurfaceCard,
                            border = BorderStroke(1.dp, item.accent.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 98.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable(onClick = item.onClick)
                                .testTag(item.testTag)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(item.accent.copy(alpha = 0.18f))
                                            .border(1.dp, item.accent.copy(alpha = 0.7f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = item.title,
                                            tint = item.accent,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = item.accent.copy(alpha = 0.16f),
                                        border = BorderStroke(0.8.dp, CardBorder)
                                    ) {
                                        Text(
                                            text = item.badge,
                                            color = item.accent,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = item.title,
                                    color = Color.White,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.subtitle,
                                    color = TextSecondary,
                                    fontSize = 10.5.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (rowTools.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
