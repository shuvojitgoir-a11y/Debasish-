package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CreditTransactionDoc
import com.example.data.SubscriptionCatalog
import com.example.data.UserAccountDoc
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.TextSecondary

@Composable
fun UsageCreditsScreen(
    account: UserAccountDoc?,
    transactions: List<CreditTransactionDoc>,
    onUpgradePlanClick: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val plan = SubscriptionCatalog.findPlan(account?.planId)
    val credits = account?.creditsRemaining ?: plan.monthlyCredits.toLong()
    val limit = (account?.monthlyCreditsLimit ?: plan.monthlyCredits.toLong()).coerceAtLeast(1L)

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
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("usage_credits_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Usage Credits & Quotas",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Billing Period: ${account?.billingPeriodKey ?: SubscriptionCatalog.currentBillingPeriodKey()}",
                        color = NeonCyan,
                        fontSize = 11.5.sp
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceCard,
                border = BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(NeonGreen, NeonCyan))),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("credits_balance_card")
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
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = NeonGreen)
                            Column {
                                Text("Available Credits", color = TextSecondary, fontSize = 12.sp)
                                Text(
                                    text = "$credits / $limit",
                                    color = Color.White,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(plan.accentHex).copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, Color(plan.accentHex))
                        ) {
                            Text(
                                text = plan.name,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { (credits.toFloat() / limit.toFloat()).coerceIn(0f, 1f) },
                        color = NeonGreen,
                        trackColor = Color.White.copy(alpha = 0.1f),
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                    )

                    Button(
                        onClick = onUpgradePlanClick,
                        colors = ButtonDefaults.buttonColors(containerColor = NeonBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("credits_upgrade_plan_button")
                    ) {
                        Icon(Icons.Rounded.Upgrade, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Upgrade Subscription Plan", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Monthly Quota Breakdown
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceCard,
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Monthly Feature Limits (${plan.name})", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    QuotaRow("AI Voice Generation (${SubscriptionCatalog.COST_AI_VOICE} cr)", account?.voiceUsedThisMonth ?: 0L, plan.voiceLimitPerMonth, NeonPurple)
                    QuotaRow("AI Video Generation (${SubscriptionCatalog.COST_AI_VIDEO} cr)", account?.videoUsedThisMonth ?: 0L, plan.videoLimitPerMonth, NeonCyan)
                    QuotaRow("AI Image Generation (${SubscriptionCatalog.COST_AI_IMAGE} cr)", account?.imageUsedThisMonth ?: 0L, plan.imageLimitPerMonth, Color(0xFFFFD600))
                    QuotaRow("AI Chat Turns (${SubscriptionCatalog.COST_AI_CHAT} cr)", account?.chatUsedThisMonth ?: 0L, plan.chatLimitPerMonth, NeonPink)
                }
            }

            // Credit Ledger
            Text("Recent Credit Transactions", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)

            if (transactions.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceCard,
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Your usage credits and plan grants will appear here as you create voice, image, and video outputs.",
                        color = TextSecondary,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                transactions.forEach { tx ->
                    val isPositive = tx.amountDelta >= 0
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceCard,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.description.ifBlank { tx.type }, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("Type: ${tx.type} • Bal: ${tx.balanceAfter} cr", color = TextSecondary, fontSize = 11.sp)
                            }
                            Text(
                                text = if (isPositive) "+${tx.amountDelta} cr" else "${tx.amountDelta} cr",
                                color = if (isPositive) StatusSuccess else StatusError,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuotaRow(label: String, used: Long, limit: Int, accent: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color.White, fontSize = 12.5.sp)
            Text("$used / $limit", color = accent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { if (limit <= 0) 1f else (used.toFloat() / limit.toFloat()).coerceIn(0f, 1f) },
            color = accent,
            trackColor = Color.White.copy(alpha = 0.08f),
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
        )
    }
}
