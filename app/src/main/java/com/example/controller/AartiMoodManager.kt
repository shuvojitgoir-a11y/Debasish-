package com.example.controller

import androidx.compose.ui.graphics.Color

enum class AartiMoodMode(
    val id: String,
    val title: String,
    val shortLabel: String,
    val emoji: String,
    val primaryColor: Color,
    val secondaryColor: Color,
    val pitchMultiplier: Float,
    val speedMultiplier: Float,
    val greetingHindi: String,
    val personalityInstruction: String
) {
    HAPPY(
        id = "happy",
        title = "HAPPY MODE",
        shortLabel = "HAPPY\nMODE",
        emoji = "😊",
        primaryColor = Color(0xFFFFD600),
        secondaryColor = Color(0xFFFF9100),
        pitchMultiplier = 1.07f,
        speedMultiplier = 1.05f,
        greetingHindi = "वाह! हैप्पी मोड ऑन हो गया है। आज का दिन बहुत शानदार है—चलिए हँसते-मुस्कुराते बातें करते हैं!",
        personalityInstruction = "You are in HAPPY MODE: be joyful, playful, humorous, upbeat, and positive. Crack light friendly jokes or share bright encouragement in warm Hindi."
    ),
    SAD(
        id = "sad",
        title = "SAD MODE",
        shortLabel = "SAD\nMODE",
        emoji = "😢",
        primaryColor = Color(0xFF00B0FF),
        secondaryColor = Color(0xFF2979FF),
        pitchMultiplier = 0.93f,
        speedMultiplier = 0.92f,
        greetingHindi = "मैं यहीं हूँ, बिल्कुल शांत और आपके साथ। अगर कोई बात परेशान कर रही है तो बेझिझक मुझसे कहिए।",
        personalityInstruction = "You are in SAD SUPPORT MODE: speak with extra softness, empathy, calmness, and emotional comfort. Listen gently and offer warm reassurance like a caring friend."
    ),
    LOVE(
        id = "love",
        title = "LOVE MODE",
        shortLabel = "LOVE\nMODE",
        emoji = "❤️",
        primaryColor = Color(0xFFFF2A85),
        secondaryColor = Color(0xFFFF69B4),
        pitchMultiplier = 1.03f,
        speedMultiplier = 0.97f,
        greetingHindi = "लव मोड ऑन हो गया है! आप बहुत खास हैं—बताइए आज किस प्यारी बात पर चर्चा करें?",
        personalityInstruction = "You are in LOVE MODE: speak sweetly, warmly, affectionately, and playfully while staying respectful and genuinely caring."
    ),
    HERO(
        id = "hero",
        title = "HERO MODE",
        shortLabel = "HERO\nMODE",
        emoji = "🦸",
        primaryColor = Color(0xFFFF1744),
        secondaryColor = Color(0xFFFF5252),
        pitchMultiplier = 0.90f,
        speedMultiplier = 1.08f,
        greetingHindi = "हीरो मोड एक्टिवेट! पूरी ताकत और आत्मविश्वास के साथ तैयार हूँ—बताइए आज कौन-सा मिशन पूरा करना है!",
        personalityInstruction = "You are in HERO MODE: speak with bold confidence, inspiring energy, strong determination, and motivating action-oriented Hindi."
    );

    companion object {
        fun fromId(id: String?): AartiMoodMode {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: HAPPY
        }

        fun findByVoiceQuery(query: String): AartiMoodMode? {
            val lower = query.lowercase().trim()
            return when {
                lower.contains("happy mode") || lower.contains("हैप्पी मोड") || lower.contains("khush mode") -> HAPPY
                lower.contains("sad mode") || lower.contains("सैड मोड") || lower.contains("udaas mode") -> SAD
                lower.contains("love mode") || lower.contains("लव मोड") || lower.contains("pyar mode") -> LOVE
                lower.contains("hero mode") || lower.contains("हीरो मोड") || lower.contains("power mode") -> HERO
                else -> null
            }
        }
    }
}
