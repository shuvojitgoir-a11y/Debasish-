package com.example.controller

import android.Manifest
import android.os.Build

enum class ActionCategory(val displayName: String) {
    COMMUNICATION("Phone & Communication"),
    UTILITIES("Apps & Utilities"),
    SYSTEM_SECURITY("System & Security")
}

data class ActionTool(
    val id: String,
    val label: String,
    val description: String,
    val category: ActionCategory,
    val hindiTriggers: List<String>,
    val englishTriggers: List<String>,
    val requiredPermission: String? = null,
    val isDangerous: Boolean = false,
    val isSupported: Boolean = true,
    val sampleVoiceCommand: String
)

object ToolRegistry {

    private val answerPhoneCallsPermission: String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Manifest.permission.ANSWER_PHONE_CALLS else null

    val tools: List<ActionTool> = listOf(
        // Communication
        ActionTool(
            id = "CALL_ANSWER",
            label = "Answer / Receive Call",
            description = "Answers ringing phone call hands-free via voice or quick tap.",
            category = ActionCategory.COMMUNICATION,
            hindiTriggers = listOf("call uthao", "phone uthao", "call receive karo", "phone receive", "कॉल उठाओ"),
            englishTriggers = listOf("answer call", "pick up call", "receive call"),
            requiredPermission = answerPhoneCallsPermission,
            sampleVoiceCommand = "Call uthao"
        ),
        ActionTool(
            id = "CALL_REJECT",
            label = "Reject / Hang Up Call",
            description = "Disconnects incoming or active phone call and sends mode auto-reply SMS.",
            category = ActionCategory.COMMUNICATION,
            hindiTriggers = listOf("call kato", "call cut karo", "phone kato", "call reject karo", "कॉल काटो"),
            englishTriggers = listOf("reject call", "decline call", "hang up", "end call"),
            requiredPermission = answerPhoneCallsPermission,
            sampleVoiceCommand = "Call kato"
        ),
        ActionTool(
            id = "ASSISTANT_MODES",
            label = "Smart Modes (Eating, Working, Driving, etc.)",
            description = "Switches to Driving, Eating, Working, Meeting, Sleeping, Gym, or Custom Modes.",
            category = ActionCategory.SYSTEM_SECURITY,
            hindiTriggers = listOf("driving mode on karo", "khana kha raha hu", "kaam kar raha hu", "so raha hu", "meeting mode", "gym mode"),
            englishTriggers = listOf("driving mode", "eating mode", "work mode", "sleeping mode", "meeting mode"),
            sampleVoiceCommand = "Driving mode on karo"
        ),
        ActionTool(
            id = "INSTAGRAM",
            label = "Instagram",
            description = "Opens Instagram application with web fallback.",
            category = ActionCategory.UTILITIES,
            hindiTriggers = listOf("instagram kholo", "insta kholo", "इंस्टाग्राम"),
            englishTriggers = listOf("open instagram", "launch insta"),
            sampleVoiceCommand = "Instagram kholo"
        ),
        ActionTool(
            id = "TELEGRAM",
            label = "Telegram Messenger",
            description = "Opens Telegram chat application.",
            category = ActionCategory.COMMUNICATION,
            hindiTriggers = listOf("telegram kholo", "टेलीग्राम"),
            englishTriggers = listOf("open telegram", "launch telegram"),
            sampleVoiceCommand = "Telegram kholo"
        ),
        ActionTool(
            id = "SPOTIFY",
            label = "Spotify Music",
            description = "Opens Spotify music streaming player.",
            category = ActionCategory.UTILITIES,
            hindiTriggers = listOf("spotify kholo", "music bajao", "gaana bajao"),
            englishTriggers = listOf("open spotify", "play music", "stream music"),
            sampleVoiceCommand = "Spotify kholo"
        ),
        ActionTool(
            id = "GALLERY",
            label = "Gallery & Photos",
            description = "Opens system photo gallery and images.",
            category = ActionCategory.UTILITIES,
            hindiTriggers = listOf("gallery kholo", "photos dikhao", "गैलरी"),
            englishTriggers = listOf("open gallery", "open photos", "show pictures"),
            sampleVoiceCommand = "Gallery kholo"
        ),
        ActionTool(
            id = "GMAIL",
            label = "Gmail & Email",
            description = "Opens Gmail inbox or webmail.",
            category = ActionCategory.COMMUNICATION,
            hindiTriggers = listOf("gmail kholo", "email kholo", "mail check karo"),
            englishTriggers = listOf("open gmail", "check email", "launch mail"),
            sampleVoiceCommand = "Gmail kholo"
        ),
        ActionTool(
            id = "PHONE_DIALER",
            label = "Phone Dialer",
            description = "Opens the native phone dialer pad for calling contacts.",
            category = ActionCategory.COMMUNICATION,
            hindiTriggers = listOf("phone खोलो", "dialer खोलो", "कॉल पैड", "फोन लगाओ"),
            englishTriggers = listOf("open dialer", "open phone", "call dialer", "launch phone"),
            sampleVoiceCommand = "Phone dialer kholo"
        ),
        ActionTool(
            id = "DIRECT_CALL",
            label = "Direct Call (Confirmed)",
            description = "Initiates direct phone call after explicit user confirmation.",
            category = ActionCategory.COMMUNICATION,
            hindiTriggers = listOf("कॉल करो", "call lagao", "phone lagao"),
            englishTriggers = listOf("make call", "call to", "dial number"),
            requiredPermission = Manifest.permission.CALL_PHONE,
            isDangerous = true,
            sampleVoiceCommand = "Call lagao 9876543210"
        ),
        ActionTool(
            id = "SMS_MESSAGING",
            label = "SMS & Messaging",
            description = "Opens SMS composer or messaging app with optional draft text.",
            category = ActionCategory.COMMUNICATION,
            hindiTriggers = listOf("message खोलो", "sms भेजो", "मैसेज करो", "sms खोलो"),
            englishTriggers = listOf("open sms", "open messages", "send message", "send sms"),
            sampleVoiceCommand = "SMS kholo"
        ),
        ActionTool(
            id = "WHATSAPP",
            label = "WhatsApp Messenger",
            description = "Opens WhatsApp app with web messenger fallback if uninstalled.",
            category = ActionCategory.COMMUNICATION,
            hindiTriggers = listOf("whatsapp खोलो", "व्हाट्सएप", "व्हाट्सऐप चलाओ"),
            englishTriggers = listOf("open whatsapp", "launch whatsapp", "start whatsapp"),
            sampleVoiceCommand = "WhatsApp kholo"
        ),

        // Apps & Utilities
        ActionTool(
            id = "CAMERA",
            label = "Device Camera",
            description = "Launches system camera preview for capturing photos or videos.",
            category = ActionCategory.UTILITIES,
            hindiTriggers = listOf("camera खोलो", "कैमरा", "फोटो खींचो", "तस्वीर खींचो"),
            englishTriggers = listOf("open camera", "take photo", "capture picture", "launch camera"),
            requiredPermission = Manifest.permission.CAMERA,
            sampleVoiceCommand = "Camera kholo"
        ),
        ActionTool(
            id = "YOUTUBE",
            label = "YouTube Video Stream",
            description = "Launches official YouTube player with browser fallback if unavailable.",
            category = ActionCategory.UTILITIES,
            hindiTriggers = listOf("youtube खोलो", "यूट्यूब चलाओ", "यूट्यूब"),
            englishTriggers = listOf("open youtube", "launch youtube", "play youtube"),
            sampleVoiceCommand = "YouTube chalao"
        ),
        ActionTool(
            id = "GOOGLE_MAPS",
            label = "Google Maps & GPS",
            description = "Opens Maps navigation, location search, or nearby routing.",
            category = ActionCategory.UTILITIES,
            hindiTriggers = listOf("maps खोलो", "नक्शा", "लोकेशन", "रास्ता दिखाओ"),
            englishTriggers = listOf("open maps", "show location", "find directions", "open navigation"),
            sampleVoiceCommand = "Maps kholo"
        ),
        ActionTool(
            id = "CLOCK_ALARM",
            label = "Clock & Alarms",
            description = "Opens Android clock, stopwatch, timer, and active alarms.",
            category = ActionCategory.UTILITIES,
            hindiTriggers = listOf("clock खोलो", "alarm खोलो", "अलार्म", "घड़ी"),
            englishTriggers = listOf("open clock", "show alarms", "set alarm", "open timer"),
            sampleVoiceCommand = "Alarm kholo"
        ),
        ActionTool(
            id = "CALCULATOR",
            label = "Calculator",
            description = "Opens system math calculator for arithmetic equations.",
            category = ActionCategory.UTILITIES,
            hindiTriggers = listOf("calculator खोलो", "कैलकुलेटर", "हिसाब करो", "जोड़ बाकी"),
            englishTriggers = listOf("open calculator", "calculate math", "launch calculator"),
            sampleVoiceCommand = "Calculator kholo"
        ),
        ActionTool(
            id = "WEB_BROWSER",
            label = "Web Browser",
            description = "Opens secure web browser to search or visit URLs.",
            category = ActionCategory.UTILITIES,
            hindiTriggers = listOf("browser खोलो", "गूगल खोलो", "ब्राउज़र", "वेब सर्च"),
            englishTriggers = listOf("open browser", "search web", "open google", "launch chrome"),
            sampleVoiceCommand = "Browser kholo"
        ),

        // System & Security
        ActionTool(
            id = "CHECK_TIME",
            label = "Voice Time Announcer",
            description = "Queries device hardware clock and vocalizes real-time hour & minute.",
            category = ActionCategory.SYSTEM_SECURITY,
            hindiTriggers = listOf("कितने बज रहे हैं", "time क्या है", "समय बताओ", "kitne baje hain"),
            englishTriggers = listOf("what time is it", "tell me the time", "current time", "what is time"),
            sampleVoiceCommand = "Time kya hai"
        ),
        ActionTool(
            id = "CHECK_DATE",
            label = "Voice Date Announcer",
            description = "Queries system calendar and vocalizes day, month, and year.",
            category = ActionCategory.SYSTEM_SECURITY,
            hindiTriggers = listOf("आज क्या तारीख है", "तारीख बताओ", "aaj kaun sa din hai", "date kya hai"),
            englishTriggers = listOf("what is today's date", "what date is it", "current date", "today date"),
            sampleVoiceCommand = "Aaj kya taarikh hai"
        ),
        ActionTool(
            id = "PHONE_GUARD_SCAN",
            label = "Phone Guard Security Scan",
            description = "Performs real-time threat scan, permissions audit, and sandbox verification.",
            category = ActionCategory.SYSTEM_SECURITY,
            hindiTriggers = listOf("security scan karo", "phone guard check", "सुरक्षा चेक", "scan virus"),
            englishTriggers = listOf("run security scan", "scan phone", "check security", "phone guard scan"),
            sampleVoiceCommand = "Security scan karo"
        ),
        ActionTool(
            id = "SETTINGS",
            label = "Android System Settings",
            description = "Direct jump to phone settings, Wi-Fi, Bluetooth, or application preferences.",
            category = ActionCategory.SYSTEM_SECURITY,
            hindiTriggers = listOf("settings खोलो", "सेटिंग्स", "phone settings"),
            englishTriggers = listOf("open settings", "system settings", "phone settings"),
            sampleVoiceCommand = "Settings kholo"
        )
    )

    fun findToolById(id: String): ActionTool? = tools.find { it.id == id }

    fun getToolsByCategory(category: ActionCategory): List<ActionTool> {
        return tools.filter { it.category == category }
    }
}
