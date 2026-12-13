package com.example.lockscreen

enum class WakeWordPreset(
    val id: String,
    val displayLabel: String,
    val hindiLabel: String,
    val phrases: List<String>
) {
    HEY_AARTI(
        id = "hey_aarti",
        displayLabel = "Hey Aarti (Default)",
        hindiLabel = "हे आरती",
        phrases = listOf(
            "hey aarti", "he aarti", "hi aarti", "hello aarti",
            "hey arti", "hay aarti", "hay arti", "hey aarty",
            "hey arthi", "hey aarthi",
            "हे आरती", "हे आरति", "हे आर्थी", "हाय आरती", "हेलो आरती",
            "ए आरती", "अरे आरती", "है आरती", "ओ आरती"
        )
    ),
    SUNO_AARTI(
        id = "suno_aarti",
        displayLabel = "Suno Aarti",
        hindiLabel = "सुनो आरती",
        phrases = listOf(
            "suno aarti", "सुनो आरती", "सुनो आर्थी", "aarti suno", "आरती सुनो"
        )
    ),
    OK_AARTI(
        id = "ok_aarti",
        displayLabel = "Ok Aarti",
        hindiLabel = "ओके आरती",
        phrases = listOf(
            "ok aarti", "okay aarti", "ओके आरती", "ओके आर्थी"
        )
    ),
    AARTI_ONLY(
        id = "aarti",
        displayLabel = "Aarti (Short)",
        hindiLabel = "आरती",
        phrases = listOf(
            "hey aarti", "he aarti", "hi aarti", "hello aarti", "hey arti", "hay aarti",
            "suno aarti", "ok aarti", "okay aarti", "aarti", "arti", "arthi", "aarthi",
            "हे आरती", "हे आरति", "सुनो आरती", "ओके आरती", "आरती", "आरति", "आर्थी"
        )
    );

    companion object {
        fun fromId(id: String?): WakeWordPreset {
            return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: HEY_AARTI
        }
    }
}

enum class AartiWakeState {
    STOPPED,
    LISTENING_FOR_WAKE,
    LISTENING_FOR_COMMAND,
    PROCESSING_COMMAND,
    SPEAKING_RESPONSE,
    PAUSED_MIC_IN_USE,
    PAUSED_BATTERY_SAVER,
    ERROR_MIC_PERMISSION,
    ERROR_SPEECH_UNAVAILABLE,
    ERROR_AUDIO_HARDWARE,
    ERROR_SERVICE_START_BLOCKED
}

data class AartiWakeStatusInfo(
    val state: AartiWakeState = AartiWakeState.STOPPED,
    val hindiMessage: String = "Always Listening बंद है।",
    val lastHeardText: String = "",
    val lastReplyText: String = "",
    val isOverlayEnabled: Boolean = false,
    val isBatteryUnrestricted: Boolean = false,
    val isSpeechServiceReady: Boolean = true,
    val activeWakeWord: WakeWordPreset = WakeWordPreset.HEY_AARTI,
    val isScreenLockedNow: Boolean = false
)

object WakeWordMatcher {

    private val PUNCTUATION_REGEX = Regex("[,.:;!?\\-।\"'()\\[\\]{}]+")
    private val MULTI_SPACE_REGEX = Regex("\\s+")

    internal fun normalizeForMatching(raw: String): String {
        return raw.trim()
            .lowercase()
            .replace(PUNCTUATION_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    fun matchesWakePreset(raw: String, preset: WakeWordPreset): Boolean {
        val lower = raw.trim().lowercase()
        val normalized = normalizeForMatching(raw)
        if (normalized.isBlank()) return false
        return preset.phrases.any { phrase ->
            lower == phrase ||
                lower.startsWith("$phrase ") ||
                lower.startsWith("$phrase,") ||
                lower.contains(phrase) ||
                normalized == phrase ||
                normalized.startsWith("$phrase ") ||
                normalized.contains(" $phrase ") ||
                normalized.endsWith(" $phrase")
        }
    }

    fun extractCommandForPreset(raw: String, preset: WakeWordPreset): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return ""
        val lower = trimmed.lowercase()
        val sortedPhrases = preset.phrases.sortedByDescending { it.length }
        for (phrase in sortedPhrases) {
            val idx = lower.indexOf(phrase)
            if (idx >= 0) {
                return trimmed.substring((idx + phrase.length).coerceAtMost(trimmed.length))
                    .trimStart(',', ':', ';', '!', '?', '.', '-', '।')
                    .trim()
            }
        }
        // Fallback when punctuation sits between wake words (e.g., "Hey, Aarti! समय क्या है")
        for (phrase in sortedPhrases) {
            val parts = phrase.split(' ').filter { it.isNotBlank() }
            if (parts.isEmpty()) continue
            val pattern = parts.joinToString("[\\s,.:;!?\\-।]+") { Regex.escape(it) }
            val match = Regex(pattern, RegexOption.IGNORE_CASE).find(trimmed)
            if (match != null) {
                return trimmed.substring((match.range.last + 1).coerceAtMost(trimmed.length))
                    .trimStart(',', ':', ';', '!', '?', '.', '-', '।')
                    .trim()
            }
        }
        return ""
    }

    fun computeAdaptiveBackoffMs(
        isScreenOn: Boolean,
        previousDelayMs: Long,
        isBatterySaverOn: Boolean = false
    ): Long {
        val minDelay = if (isScreenOn) 1500L else 2800L
        val maxDelay = when {
            isBatterySaverOn -> 14000L
            isScreenOn -> 5500L
            else -> 11000L
        }
        val safePrev = previousDelayMs.coerceAtLeast(minDelay)
        return (safePrev * 1.45f).toLong().coerceIn(minDelay, maxDelay)
    }

    fun evaluateCanLaunchActivityFromBackground(
        isAppInForeground: Boolean,
        hasOverlayPermission: Boolean,
        isAccessibilityConnected: Boolean
    ): Boolean {
        return isAppInForeground || hasOverlayPermission || isAccessibilityConnected
    }

    private val ACTIVITY_LAUNCH_TOOL_IDS = setOf(
        "YOUTUBE", "YOUTUBE_SEARCH",
        "WHATSAPP", "WHATSAPP_SEND",
        "INSTAGRAM", "INSTAGRAM_REELS", "INSTAGRAM_DM", "INSTAGRAM_EXPLORE",
        "CHROME", "WEB_BROWSER",
        "FACEBOOK", "FACEBOOK_REELS",
        "TELEGRAM", "SPOTIFY", "CAMERA", "GALLERY",
        "GEMINI", "CHATGPT", "FIREFOX", "DRIVE", "FILES",
        "DOWNLOADS", "CALENDAR", "MX_PLAYER", "KUAISHOU",
        "YT_STUDIO", "PLAY_STORE", "RECORDER",
        "PHONE_DIALER", "SMS_MESSAGING", "GMAIL", "SETTINGS",
        "GOOGLE_MAPS", "CLOCK_ALARM", "CALCULATOR",
        "WIFI_SETTINGS", "HOTSPOT_SETTINGS", "AIRPLANE_SETTINGS",
        "MOBILE_DATA_SETTINGS", "BLUETOOTH_SETTINGS",
        "GOOGLE_SEARCH", "LIVE_LOCATION_SHARE",
        "CONTACTS_SEARCH", "CONTACT_SAVE", "DIRECT_CALL"
    )

    fun requiresActivityLaunchTool(toolId: String): Boolean {
        return toolId in ACTIVITY_LAUNCH_TOOL_IDS
    }
}
