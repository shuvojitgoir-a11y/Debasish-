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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SubscriptionCatalog
import com.example.data.SubscriptionPlan
import com.example.data.UserAccountDoc
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepSpace
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.TextSecondary

@Composable
fun SubscriptionPlansScreen(
    account: UserAccountDoc?,
    isProcessing: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    onActivatePlan: (plan: SubscriptionPlan, explicitConsent: Boolean, autoRenew: Boolean) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val activePlanId = account?.planId ?: SubscriptionCatalog.FREE_TRIAL.id
    val activePlan = SubscriptionCatalog.findPlan(activePlanId)

    var pendingPlan by remember { mutableStateOf<SubscriptionPlan?>(null) }
    var confirmConsentChecked by remember { mutableStateOf(false) }
    var enableAutoRenewChecked by remember { mutableStateOf(false) }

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
                    modifier = Modifier.testTag("plans_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column {
                    Text(
                        text = "Premium Subscription Plans",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Active: ${activePlan.name} • Manual Consent Required",
                        color = NeonCyan,
                        fontSize = 11.5.sp
                    )
                }
            }

            // Explicit No Auto-Payment Policy Notice
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SurfaceCard,
                border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("no_autopay_notice_card")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = StatusSuccess)
                    Text(
                        text = "No automatic payments: DG AI never activates billing or auto-renewal without your explicit confirmation checkbox.",
                        color = Color(0xFFD8E2FF),
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    )
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusSuccess.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, StatusSuccess),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(statusMessage, color = StatusSuccess, fontSize = 12.5.sp, modifier = Modifier.padding(12.dp))
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusError.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, StatusError),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(errorMessage, color = Color(0xFFFFB4AB), fontSize = 12.5.sp, modifier = Modifier.padding(12.dp))
                }
            }

            // Display all 7 monthly INR plans
            SubscriptionCatalog.MONTHLY_PLANS.forEach { plan ->
                val isActive = activePlanId.equals(plan.id, ignoreCase = true)
                val accent = Color(plan.accentHex)

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceCard,
                    border = BorderStroke(if (isActive) 2.dp else 1.dp, if (isActive) StatusSuccess else accent.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("plan_card_${plan.id}")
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
                                Icon(Icons.Rounded.CreditCard, contentDescription = null, tint = accent)
                                Column {
                                    Text(plan.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                                    Text("₹${plan.priceInr}/month", color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isActive) StatusSuccess.copy(alpha = 0.2f) else accent.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, if (isActive) StatusSuccess else accent)
                            ) {
                                Text(
                                    text = if (isActive) "ACTIVE" else plan.badge,
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        plan.highlights.forEach { bullet ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                                Text(bullet, color = Color.White.copy(alpha = 0.9f), fontSize = 12.5.sp)
                            }
                        }

                        Button(
                            onClick = {
                                confirmConsentChecked = false
                                enableAutoRenewChecked = false
                                pendingPlan = plan
                            },
                            enabled = !isProcessing,
                            colors = ButtonDefaults.buttonColors(containerColor = if (isActive) NeonBlue.copy(alpha = 0.7f) else NeonBlue),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_select_plan_${plan.id}")
                        ) {
                            Text(
                                text = if (isActive) "Renew / Re-Confirm ${plan.name}" else "Choose ${plan.name} • ₹${plan.priceInr}/mo",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    val selectedForDialog = pendingPlan
    if (selectedForDialog != null) {
        AlertDialog(
            onDismissRequest = { pendingPlan = null },
            containerColor = SurfaceDark,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = "Confirm ${selectedForDialog.name} Plan (₹${selectedForDialog.priceInr}/mo)",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.testTag("plan_consent_dialog")
                ) {
                    Text(
                        text = "Includes ${selectedForDialog.monthlyCredits} credits, up to ${selectedForDialog.voiceLimitPerMonth} voice generations, ${selectedForDialog.videoLimitPerMonth} AI videos, and ${selectedForDialog.imageLimitPerMonth} AI images per month.",
                        color = TextSecondary,
                        fontSize = 12.5.sp
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = confirmConsentChecked,
                            onCheckedChange = { confirmConsentChecked = it },
                            colors = CheckboxDefaults.colors(checkedColor = NeonCyan),
                            modifier = Modifier.testTag("plan_explicit_consent_checkbox")
                        )
                        Text(
                            text = "I explicitly confirm activating the ${selectedForDialog.name} plan (₹${selectedForDialog.priceInr}/month).",
                            color = Color.White,
                            fontSize = 12.sp
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = enableAutoRenewChecked,
                            onCheckedChange = { enableAutoRenewChecked = it },
                            colors = CheckboxDefaults.colors(checkedColor = NeonBlue),
                            modifier = Modifier.testTag("plan_autorenew_checkbox")
                        )
                        Text(
                            text = "Optional: Enable auto-renew preference (kept OFF by default — never enabled automatically).",
                            color = TextSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = selectedForDialog
                        val autoRenew = enableAutoRenewChecked
                        pendingPlan = null
                        onActivatePlan(target, true, autoRenew)
                    },
                    enabled = confirmConsentChecked && !isProcessing,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                    modifier = Modifier.testTag("plan_confirm_activate_button")
                ) {
                    Text("Confirm & Activate", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingPlan = null }) {
                    Text("Cancel", color = Color.White)
                }
            }
        )
    }
}
