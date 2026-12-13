package com.example.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class GenerationFeature {
    AI_CHAT,
    AI_VOICE,
    AI_IMAGE,
    AI_VIDEO
}

data class SubscriptionPlan(
    val id: String,
    val name: String,
    val priceInr: Int,
    val badge: String,
    val monthlyCredits: Int,
    val voiceLimitPerMonth: Int,
    val videoLimitPerMonth: Int,
    val imageLimitPerMonth: Int,
    val chatLimitPerMonth: Int,
    val maxVideoDurationSec: Int,
    val accentHex: Long,
    val highlights: List<String>
)

object SubscriptionCatalog {
    const val COST_AI_CHAT = 1
    const val COST_AI_VOICE = 5
    const val COST_AI_IMAGE = 10
    const val COST_AI_VIDEO = 20

    val FREE_TRIAL = SubscriptionPlan(
        id = "free_trial",
        name = "Welcome Free",
        priceInr = 0,
        badge = "TRIAL",
        monthlyCredits = 40,
        voiceLimitPerMonth = 5,
        videoLimitPerMonth = 1,
        imageLimitPerMonth = 2,
        chatLimitPerMonth = 25,
        maxVideoDurationSec = 10,
        accentHex = 0xFF00E5FF,
        highlights = listOf(
            "40 welcome credits included",
            "Up to 5 AI Voice generations",
            "Up to 1 AI Video (10s) & 2 AI Images",
            "Aarti Voice Assistant & Mood Modes"
        )
    )

    val MONTHLY_PLANS: List<SubscriptionPlan> = listOf(
        SubscriptionPlan(
            id = "starter",
            name = "Starter",
            priceInr = 99,
            badge = "ENTRY",
            monthlyCredits = 150,
            voiceLimitPerMonth = 15,
            videoLimitPerMonth = 4,
            imageLimitPerMonth = 8,
            chatLimitPerMonth = 100,
            maxVideoDurationSec = 15,
            accentHex = 0xFF38BDF8,
            highlights = listOf(
                "150 monthly credits",
                "Up to 15 AI Voice generations/mo",
                "Up to 4 AI Videos/mo (max 15s)",
                "Up to 8 AI Images/mo + 100 AI Chats"
            )
        ),
        SubscriptionPlan(
            id = "basic",
            name = "Basic",
            priceInr = 199,
            badge = "ESSENTIAL",
            monthlyCredits = 350,
            voiceLimitPerMonth = 40,
            videoLimitPerMonth = 10,
            imageLimitPerMonth = 20,
            chatLimitPerMonth = 250,
            maxVideoDurationSec = 20,
            accentHex = 0xFF00E676,
            highlights = listOf(
                "350 monthly credits",
                "Up to 40 AI Voice generations/mo",
                "Up to 10 AI Videos/mo (max 20s)",
                "Up to 20 AI Images/mo + Natural Female & Male Voices"
            )
        ),
        SubscriptionPlan(
            id = "standard",
            name = "Standard",
            priceInr = 299,
            badge = "POPULAR",
            monthlyCredits = 600,
            voiceLimitPerMonth = 80,
            videoLimitPerMonth = 20,
            imageLimitPerMonth = 35,
            chatLimitPerMonth = 500,
            maxVideoDurationSec = 30,
            accentHex = 0xFFFFD600,
            highlights = listOf(
                "600 monthly credits",
                "Up to 80 AI Voice generations/mo",
                "Up to 20 AI Videos/mo (max 30s)",
                "YouTube & Instagram AI Tools unlocked"
            )
        ),
        SubscriptionPlan(
            id = "plus",
            name = "Plus",
            priceInr = 399,
            badge = "CREATOR",
            monthlyCredits = 900,
            voiceLimitPerMonth = 130,
            videoLimitPerMonth = 32,
            imageLimitPerMonth = 55,
            chatLimitPerMonth = 800,
            maxVideoDurationSec = 30,
            accentHex = 0xFFFB923C,
            highlights = listOf(
                "900 monthly credits",
                "Up to 130 AI Voice generations/mo",
                "Up to 32 AI Videos/mo (max 30s)",
                "55 AI Images/mo + Audio Export"
            )
        ),
        SubscriptionPlan(
            id = "premium",
            name = "Premium",
            priceInr = 599,
            badge = "PRO",
            monthlyCredits = 1500,
            voiceLimitPerMonth = 220,
            videoLimitPerMonth = 55,
            imageLimitPerMonth = 95,
            chatLimitPerMonth = 1500,
            maxVideoDurationSec = 45,
            accentHex = 0xFFE040FB,
            highlights = listOf(
                "1,500 monthly credits",
                "Up to 220 AI Voice generations/mo",
                "Up to 55 AI Videos/mo (max 45s)",
                "95 AI Images/mo + Full Creator Automation"
            )
        ),
        SubscriptionPlan(
            id = "ultra",
            name = "Ultra",
            priceInr = 799,
            badge = "STUDIO",
            monthlyCredits = 2400,
            voiceLimitPerMonth = 350,
            videoLimitPerMonth = 90,
            imageLimitPerMonth = 160,
            chatLimitPerMonth = 3000,
            maxVideoDurationSec = 60,
            accentHex = 0xFFFF2A85,
            highlights = listOf(
                "2,400 monthly credits",
                "Up to 350 AI Voice generations/mo",
                "Up to 90 AI Videos/mo (max 60s)",
                "160 AI Images/mo + Priority AI Processing"
            )
        ),
        SubscriptionPlan(
            id = "ultimate",
            name = "Ultimate",
            priceInr = 999,
            badge = "MAX",
            monthlyCredits = 4000,
            voiceLimitPerMonth = 600,
            videoLimitPerMonth = 160,
            imageLimitPerMonth = 280,
            chatLimitPerMonth = 6000,
            maxVideoDurationSec = 60,
            accentHex = 0xFF00F0FF,
            highlights = listOf(
                "4,000 monthly credits",
                "Up to 600 AI Voice generations/mo",
                "Up to 160 AI Videos/mo (max 60s)",
                "280 AI Images/mo + All Pro Tools"
            )
        )
    )

    val ALL_PLANS: List<SubscriptionPlan> = listOf(FREE_TRIAL) + MONTHLY_PLANS

    fun findPlan(planId: String?): SubscriptionPlan {
        return ALL_PLANS.firstOrNull { it.id.equals(planId, ignoreCase = true) } ?: FREE_TRIAL
    }

    fun costFor(feature: GenerationFeature): Int = when (feature) {
        GenerationFeature.AI_CHAT -> COST_AI_CHAT
        GenerationFeature.AI_VOICE -> COST_AI_VOICE
        GenerationFeature.AI_IMAGE -> COST_AI_IMAGE
        GenerationFeature.AI_VIDEO -> COST_AI_VIDEO
    }

    fun currentBillingPeriodKey(): String {
        return SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
    }
}
