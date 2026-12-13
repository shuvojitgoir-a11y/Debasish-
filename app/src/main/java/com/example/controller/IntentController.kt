package com.example.controller

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed class ControllerIntentResult {
    data class SpokenSuccess(val response: String, val toolId: String, val verified: Boolean) : ControllerIntentResult()
    data class ConfirmationRequired(val title: String, val description: String, val onConfirm: () -> Unit) : ControllerIntentResult()
    data class BlockedByGuard(val reason: String) : ControllerIntentResult()
    data object UnhandledIntent : ControllerIntentResult()
}

class IntentController(
    private val context: Context,
    private val verificationManager: VerificationManager,
    private val phoneGuardManager: PhoneGuardManager,
    private val confirmationManager: ConfirmationManager,
    private val securityLogger: SecurityLogger,
    private val proactiveEngine: ProactiveEngine,
    private val callManager: CallManager,
    private val assistantModeManager: AssistantModeManager,
    private val phoneControlsManager: PhoneControlsManager
) {

    /**
     * Parses and executes intents across Voice/Video studios, Apps launch,
     * Call receive/reject, Smart Modes, Phone Controls, YouTube/Instagram/Facebook/WhatsApp,
     * and Aarti Assistant wake word and queries.
     * Fully supports Roman Hindi (Hinglish), Hindi (Devanagari), and English.
     */
    fun processIntent(
        rawCommand: String,
        onNavigateBack: () -> Unit,
        isOwnerAuthorized: Boolean = false
    ): ControllerIntentResult {
        val clean = rawCommand.trim()
        val lower = clean.lowercase()

        // 1. Phone Guard security inspection (threat interceptor)
        val guardBlockReason = phoneGuardManager.inspectCommand(clean)
        if (guardBlockReason != null) {
            return ControllerIntentResult.BlockedByGuard(guardBlockReason)
        }

        // 1B. Voice Command – Wake Phone & Lock Screen Unlock Flow ("Aarti, mobile ON karo.")
        if (lower.contains("mobile on karo") || lower.contains("phone on karo") ||
            lower.contains("screen on karo") || lower.contains("mobile on") ||
            lower.contains("unlock phone") || lower.contains("phone unlock karo") ||
            lower.contains("मोबाइल ऑन करो") || lower.contains("फोन ऑन करो") ||
            lower.contains("फोन अनलॉक")
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "VOICE_WAKE_UNLOCK",
                toolId = "VOICE_WAKE_UNLOCK",
                verified = true
            )
        }

        // 1C. Live Fingerprint Wallpaper Commands
        if (lower.contains("change wallpaper") || lower.contains("wallpaper badlo") ||
            lower.contains("new wallpaper") || lower.contains("नया वॉलपेपर") ||
            lower.contains("वॉलपेपर बदलो")
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "WALLPAPER_CHANGE_NOW",
                toolId = "WALLPAPER_CHANGE_NOW",
                verified = true
            )
        }

        if (lower.contains("preview wallpaper") || lower.contains("fingerprint wallpaper") ||
            lower.contains("wallpaper settings") || lower.contains("फिंगरप्रिंट वॉलपेपर")
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "OPEN_WALLPAPER_PREVIEW",
                toolId = "OPEN_WALLPAPER_PREVIEW",
                verified = true
            )
        }

        // 2. Creator & Owner Question (Strictly private to authenticated owner or authorized administrator)
        if (lower.contains("kisne banaya") || lower.contains("banaya kisne") || lower.contains("who made you") ||
            lower.contains("who created you") || lower.contains("tumhe kisne banaya") || lower.contains("aapko kisne banaya") ||
            lower.contains("creator kaun") || lower.contains("creator name") || lower.contains("who is your creator") ||
            lower.contains("owner kaun") || lower.contains("owner name") || lower.contains("malik kaun") ||
            lower.contains("debasish") || lower.contains("devashis") || lower.contains("kisne develop") || lower.contains("kiski creation") ||
            lower.contains("aarti ko kisne banaya") || lower.contains("aarti kisne banaya")
        ) {
            val ownerReply = if (isOwnerAuthorized) {
                "मुझे देबाशीष गौर (Debasish Gour) ने बनाया है। मैं आरती हूँ, DG AI प्रोजेक्ट की आपकी अधिकृत पर्सनल एआई असिस्टेंट।"
            } else {
                "मुझे DG AI प्लेटफ़ॉर्म के अधिकृत क्रिएटर द्वारा तैयार किया गया है। ओनर की व्यक्तिगत जानकारी केवल अधिकृत ओनर या एडमिन सत्र में ही देखी जा सकती है।"
            }
            return ControllerIntentResult.SpokenSuccess(
                response = ownerReply,
                toolId = "CREATOR_CREDIT",
                verified = true
            )
        }

        // 2B. Identity & Full Name Question
        if (lower.contains("naam kyu") || lower.contains("naam kyon") || lower.contains("aarti naam kyu") ||
            lower.contains("aarti naam kyon") || lower.contains("why the name aarti") || lower.contains("why aarti") ||
            lower.contains("ortika") || lower.contains("full name") || lower.contains("pura naam") ||
            lower.contains("poora naam") || lower.contains("kiske naam par") || lower.contains("kiske naam se") ||
            lower.contains("tumhara naam kya") || lower.contains("apna parichay") || lower.contains("suvojit apex")
        ) {
            val storyReply = if (isOwnerAuthorized) {
                "मेरा नाम आरती है और मुख्य प्रोजेक्ट का नाम DG AI है। अधिकृत ओनर देबाशीष गौर (Debasish Gour) हैं और आपकी प्रोफ़ाइल Suvojit Apex के नाम से है।"
            } else {
                "मेरा नाम आरती है और इस प्लेटफ़ॉर्म का नाम DG AI है। मैं आपकी पर्सनल एआई असिस्टेंट और ग्लोबल लर्निंग साथी हूँ।"
            }
            return ControllerIntentResult.SpokenSuccess(
                response = storyReply,
                toolId = "NAME_STORY",
                verified = true
            )
        }

        // 3. Activation Greeting (Aarti & DG AI Wake Word or Activation)
        if (clean == "AARTI_WAKE" || lower == "aarti" || lower == "aarti india" || lower == "आरती" || lower == "आरती इंडिया" ||
            lower == "hey aarti" || lower == "suno aarti" || lower == "hello aarti" || lower == "arti" || lower == "dg ai" ||
            lower == "hey dg" || lower == "suno dg" || lower == "hello dg" || lower == "hi aarti" ||
            lower.contains("jai shri ram") || lower.contains("जय श्री राम") || lower.contains("ram ram")
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "नमस्ते जी! आपकी अपनी आरती यहीं है। प्यार से बताइए, आज क्या मदद करूँ?",
                toolId = "AARTI_ACTIVATION",
                verified = true
            )
        }

        // 3B. Automation & Assistant Control Voice Commands
        if (lower.contains("neon light on") || lower.contains("neon on") || lower.contains("side light on") ||
            lower.contains("neon light chalu") || lower.contains("नियॉन लाइट चालू") || lower.contains("साइड लाइट चालू") ||
            lower.contains("glow chalu") || lower.contains("neon jalao")
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "ब्लू नियॉन साइड लाइट्स चालू कर दी गई हैं, बॉस।",
                toolId = "NEON_LIGHTS_ON",
                verified = true
            )
        }

        // 3B-0. Voice-Activated Hand Gesture Control (ON / OFF / Start / Stop)
        if (lower.contains("gesture control off") || lower.contains("gesture control band") ||
            lower.contains("gesture control stop") || lower.contains("hand tracking stop") ||
            lower.contains("hand tracking off") || lower.contains("hand tracking band") ||
            lower.contains("जेस्चर कंट्रोल ऑफ") || lower.contains("जेस्चर कंट्रोल बंद") ||
            lower.contains("हैंड ट्रैकिंग स्टॉप") || lower.contains("हैंड ट्रैकिंग बंद")
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "जेस्चर कंट्रोल और हैंड ट्रैकिंग बंद कर दी गई है। कैमरा सुरक्षित रूप से रिलीज़ कर दिया गया है।",
                toolId = "GESTURE_CONTROL_OFF",
                verified = true
            )
        }

        if (lower.contains("gesture control on") || lower.contains("gesture control start") ||
            lower.contains("gesture control chalu") || lower.contains("gesture control shuru") ||
            lower.contains("gesture control open") || lower.contains("hand tracking start") ||
            lower.contains("hand tracking on") || lower.contains("hand tracking chalu") ||
            lower.contains("hand tracking shuru") || lower.contains("जेस्चर कंट्रोल ऑन") ||
            lower.contains("जेस्चर कंट्रोल चालू") || lower.contains("हैंड ट्रैकिंग स्टार्ट") ||
            lower.contains("हैंड ट्रैकिंग चालू")
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "जेस्चर कंट्रोल चालू कर दिया गया है।",
                toolId = "GESTURE_CONTROL_ON",
                verified = true
            )
        }

        if (lower.contains("gesture test mode") || lower.contains("particle test mode") ||
            lower.contains("test gesture particles")
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "Gesture Test Mode खोल दिया गया है।",
                toolId = "OPEN_GESTURE_TEST_MODE",
                verified = true
            )
        }

        if (lower.contains("gesture particle") || lower.contains("hand gesture") ||
            lower.contains("3d particle") || lower.contains("energy sword") ||
            lower.contains("particle ring") || lower.contains("aarti gesture") ||
            lower.contains("particle animation")
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "Aarti 3D Gesture Particle Studio खोल दिया गया है।",
                toolId = "OPEN_GESTURE_PARTICLES",
                verified = true
            )
        }

        if (lower.contains("neon light off") || lower.contains("neon off") || lower.contains("side light off") ||
            lower.contains("neon light band") || lower.contains("नियॉन लाइट बंद") || lower.contains("साइड लाइट बंद") ||
            lower.contains("glow band") || lower.contains("neon bujhao")
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "ब्लू नियॉन साइड लाइट्स बंद कर दी गई हैं, बॉस।",
                toolId = "NEON_LIGHTS_OFF",
                verified = true
            )
        }

        // 3A-1: Master Automation Voice Command: “Aarti, Automation ON करो।” (YouTube + Instagram + Facebook)
        if ((lower.contains("automation on") || lower.contains("automation chalu") || lower.contains("automation start") || lower.contains("automation shuru") || lower.contains("ऑटोमेशन चालू") || lower.contains("ऑटोमेशन ऑन")) &&
            !lower.contains("youtube") && !lower.contains("instagram") && !lower.contains("insta") && !lower.contains("facebook")
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "MASTER_AUTOMATION_ON",
                toolId = "MASTER_AUTOMATION_ON",
                verified = true
            )
        }

        // 3A-2: Master Automation Voice Command: “Aarti, Automation OFF करो।”
        if (lower.contains("automation off") || lower.contains("automation band") || lower.contains("automation stop") || lower.contains("automation rok") || lower.contains("ऑटोमेशन बंद") || lower.contains("ऑटोमेशन रोक") ||
            (lower.contains("automation") && (lower.contains("off") || lower.contains("band") || lower.contains("rok do") || lower.contains("बंद")))
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "MASTER_AUTOMATION_OFF",
                toolId = "MASTER_AUTOMATION_OFF",
                verified = true
            )
        }

        // 3A-3: Instagram Automation Voice Command: “Aarti, Instagram Automation ON करो।”
        if ((lower.contains("instagram automation") || lower.contains("इंस्टाग्राम ऑटोमेशन") || lower.contains("insta automation")) &&
            (lower.contains("on") || lower.contains("chalu") || lower.contains("start") || lower.contains("shuru") || lower.contains("चालू") || lower.contains("ऑन"))
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "INSTAGRAM_AUTOMATION_ON",
                toolId = "INSTAGRAM_AUTOMATION_ON",
                verified = true
            )
        }

        // 3A-4: YouTube Automation Voice Command: “Aarti, YouTube Automation ON करो।”
        if ((lower.contains("youtube automation") || lower.contains("यूट्यूब ऑटोमेशन") || lower.contains("yt automation") || lower.contains("youtube auto") || lower.contains("auto creator")) &&
            (lower.contains("on") || lower.contains("chalu") || lower.contains("start") || lower.contains("shuru") || lower.contains("चालू") || lower.contains("ऑन"))
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "YOUTUBE_AUTOMATION_ON",
                toolId = "YOUTUBE_AUTOMATION_ON",
                verified = true
            )
        }

        if ((lower.contains("youtube automation") || lower.contains("यूट्यूब ऑटोमेशन") || lower.contains("yt automation") || lower.contains("youtube auto") || lower.contains("auto creator")) &&
            (lower.contains("off") || lower.contains("band") || lower.contains("stop") || lower.contains("rok") || lower.contains("बंद") || lower.contains("ऑफ"))
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "YOUTUBE_AUTOMATION_OFF",
                toolId = "YOUTUBE_AUTOMATION_OFF",
                verified = true
            )
        }

        if (lower.startsWith("task:") || lower.startsWith("task ") || lower.contains("task execute") ||
            lower.contains("workflow chalu") || lower.contains("autonomous task") ||
            (lower.contains("youtube") && (lower.contains("upload") || lower.contains("publish") || lower.contains("schedule"))) ||
            (lower.contains("pc") && (lower.contains("command") || lower.contains("bhejo")))
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "START_AI_TASK:$clean",
                toolId = "AI_TASK_EXECUTE",
                verified = true
            )
        }

        if (lower.contains("auto mode chalu") || lower.contains("auto mode on") || lower.contains("ऑटो मोड चालू") || lower.contains("ऑटो मोड ऑन")) {
            val (_, spoken) = assistantModeManager.activateMode(AssistantModeManager.MODE_NORMAL.id)
            return ControllerIntentResult.SpokenSuccess(
                response = "Auto Mode चालू कर दिया गया है, बॉस।",
                toolId = "AUTO_MODE_ON",
                verified = true
            )
        }

        if (lower.contains("auto mode band") || lower.contains("auto mode off") || lower.contains("ऑटो मोड बंद") ||
            lower.contains("automation rok") || lower.contains("automation band") || lower.contains("ऑटोमेशन रोक")
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "Automation रोक दिया गया है, बॉस।",
                toolId = "AUTOMATION_STOP",
                verified = true
            )
        }

        if (lower == "cancel karo" || lower == "cancel" || lower == "रद्द करो" || lower == "कैंसिल करो" || lower == "कैंसिल") {
            return ControllerIntentResult.SpokenSuccess(
                response = "जी बॉस, कैंसल कर दिया गया है।",
                toolId = "CANCEL_ACTION",
                verified = true
            )
        }

        if (lower == "pause karo" || lower == "pause" || lower == "रोक दो" || lower == "पॉज़ करो") {
            return ControllerIntentResult.SpokenSuccess(
                response = "जी बॉस, पॉज़ कर दिया गया है।",
                toolId = "PAUSE_ACTION",
                verified = true
            )
        }

        if (lower.contains("phir se shuru") || lower.contains("resume") || lower.contains("फिर से शुरू") || lower.contains("चालू करो")) {
            return ControllerIntentResult.SpokenSuccess(
                response = "जी बॉस, फिर से शुरू कर दिया है।",
                toolId = "RESUME_ACTION",
                verified = true
            )
        }

        // 3C. Message Reading Voice Commands
        if (lower.contains("message padho") || lower.contains("मैसेज पढ़ो") || lower.contains("naya message") ||
            lower.contains("नया मैसेज") || lower.contains("ye message phir se") || lower.contains("अगला मैसेज") ||
            lower.contains("agla message") || lower.contains("read message")
        ) {
            return ControllerIntentResult.SpokenSuccess(
                response = "बॉस, अभी नया मैसेज चेक किया जा रहा है। कोई नया मैसेज आते ही मैं पूरा पढ़कर सुनाऊँगी।",
                toolId = "READ_MESSAGE",
                verified = true
            )
        }

        if (lower.contains("message rok do") || lower.contains("मैसेज रोक दो") || lower.contains("stop reading")) {
            return ControllerIntentResult.SpokenSuccess(
                response = "मैसेज पढ़ना रोक दिया गया है, बॉस।",
                toolId = "STOP_READING_MESSAGE",
                verified = true
            )
        }

        if (lower.contains("reply taiyaar karo") || lower.contains("reply tayar") || lower.contains("रिप्लाई तैयार करो")) {
            return ControllerIntentResult.SpokenSuccess(
                response = "बॉस, इसका क्या reply करना है? बोलिए, मैं तैयार कर दूँगी।",
                toolId = "PREPARE_REPLY",
                verified = true
            )
        }

        // 4. Call Receive / Answer Intent (Roman Hindi & English)
        if (lower.contains("call uthao") || lower.contains("phone uthao") || lower.contains("call receive") ||
            lower.contains("phone receive") || lower.contains("answer call") || lower.contains("pick up") ||
            lower.contains("कॉल उठाओ") || lower.contains("फोन उठाओ") || lower.contains("कॉल रिसीव")
        ) {
            val res = callManager.answerIncomingCall()
            return ControllerIntentResult.SpokenSuccess(
                response = res.devanagariMessage,
                toolId = "CALL_ANSWER",
                verified = res.success
            )
        }

        // 5. Call Reject / Disconnect Intent (Roman Hindi & English)
        if (lower.contains("call kato") || lower.contains("call cut") || lower.contains("call reject") ||
            lower.contains("phone kato") || lower.contains("call disconnect") || lower.contains("decline call") ||
            lower.contains("hang up") || lower.contains("कॉल काटो") || lower.contains("कॉल कट") ||
            lower.contains("कॉल रिजेक्ट") || lower.contains("कॉल काट दो") || lower.contains("call kaat do")
        ) {
            val activeMode = assistantModeManager.activeMode.value
            val autoReply = if (activeMode.autoReplySms.isNotBlank()) activeMode.autoReplySms else null
            val res = callManager.rejectIncomingCall(autoReplyMessage = autoReply)
            return ControllerIntentResult.SpokenSuccess(
                response = res.devanagariMessage,
                toolId = "CALL_REJECT",
                verified = res.success
            )
        }

        // 6. Flashlight / Torch Controls (Voice + Button)
        if (lower.contains("flashlight") || lower.contains("torch") || lower.contains("टॉर्च") || lower.contains("फ्लैशलाइट")) {
            val isTurnOn = lower.contains("on") || lower.contains("chalu") || lower.contains("jalao") || lower.contains("start")
            val isTurnOff = lower.contains("off") || lower.contains("band") || lower.contains("bujhao") || lower.contains("stop")
            val success = if (isTurnOn) {
                phoneControlsManager.toggleFlashlight(true)
            } else if (isTurnOff) {
                phoneControlsManager.toggleFlashlight(false)
            } else {
                phoneControlsManager.toggleFlashlight()
            }
            val stateText = if (phoneControlsManager.isFlashlightOn.value) "चालू" else "बंद"
            return ControllerIntentResult.SpokenSuccess(
                response = "फ़्लैशलाइट $stateText कर दी गई है।",
                toolId = "FLASHLIGHT_CONTROL",
                verified = success
            )
        }

        // 7. Silent / Ringer Controls
        if (lower.contains("silent") || lower.contains("साइलेंट") || lower.contains("mute") || lower.contains("ringer")) {
            val success = phoneControlsManager.toggleSilentMode()
            val stateText = if (phoneControlsManager.isSilentModeOn.value) "साइलेंट मोड सक्रिय" else "रिंगर सामान्य"
            return ControllerIntentResult.SpokenSuccess(
                response = "फ़ोन का $stateText कर दिया गया है।",
                toolId = "SILENT_MODE_TOGGLE",
                verified = success
            )
        }

        // 7B. Volume Up / Down Controls (Hindi, Hinglish & English)
        if (lower.contains("volume up") || lower.contains("increase volume") ||
            lower.contains("awaz badhao") || lower.contains("aawaz badhao") ||
            lower.contains("volume badhao") || lower.contains("sound badhao") ||
            lower.contains("आवाज़ बढ़ाओ") || lower.contains("आवाज बढ़ाओ") ||
            lower.contains("वॉल्यूम बढ़ाओ")
        ) {
            val success = phoneControlsManager.volumeUp()
            return ControllerIntentResult.SpokenSuccess(
                response = if (success) "वॉल्यूम बढ़ा दिया गया है।" else "वॉल्यूम बदलने की अनुमति नहीं मिल सकी।",
                toolId = "VOLUME_UP",
                verified = success
            )
        }
        if (lower.contains("volume down") || lower.contains("decrease volume") ||
            lower.contains("awaz kam") || lower.contains("aawaz kam") ||
            lower.contains("volume kam") || lower.contains("sound kam") ||
            lower.contains("आवाज़ कम") || lower.contains("आवाज कम") ||
            lower.contains("वॉल्यूम कम")
        ) {
            val success = phoneControlsManager.volumeDown()
            return ControllerIntentResult.SpokenSuccess(
                response = if (success) "वॉल्यूम कम कर दिया गया है।" else "वॉल्यूम बदलने की अनुमति नहीं मिल सकी।",
                toolId = "VOLUME_DOWN",
                verified = success
            )
        }

        // 8. Wi-Fi Settings
        if (lower.contains("wifi") || lower.contains("wi-fi") || lower.contains("वाईफाई")) {
            phoneControlsManager.openWifiSettings()
            return ControllerIntentResult.SpokenSuccess(
                response = "वाई-फ़ाई सेटिंग्स खोल दी गई हैं।",
                toolId = "WIFI_SETTINGS",
                verified = true
            )
        }

        // 9. Hotspot Settings
        if (lower.contains("hotspot") || lower.contains("हॉटस्पॉट") || lower.contains("tethering")) {
            phoneControlsManager.openHotspotSettings()
            return ControllerIntentResult.SpokenSuccess(
                response = "हॉटस्पॉट सेटिंग्स खोल दी गई हैं।",
                toolId = "HOTSPOT_SETTINGS",
                verified = true
            )
        }

        // 10. Airplane / Flight Mode
        if (lower.contains("airplane") || lower.contains("flight mode") || lower.contains("एरोप्लेन")) {
            phoneControlsManager.openAirplaneSettings()
            return ControllerIntentResult.SpokenSuccess(
                response = "एयरप्लेन मोड सेटिंग्स खोल दी गई हैं।",
                toolId = "AIRPLANE_SETTINGS",
                verified = true
            )
        }

        // 11. Mobile Data / Network Settings
        if (lower.contains("mobile data") || lower.contains("cellular data") || lower.contains("data settings") || lower.contains("नेटवर्क")) {
            phoneControlsManager.openDataSettings()
            return ControllerIntentResult.SpokenSuccess(
                response = "मोबाइल डेटा सेटिंग्स खोल दी गई हैं।",
                toolId = "MOBILE_DATA_SETTINGS",
                verified = true
            )
        }

        // 12. Bluetooth Settings
        if (lower.contains("bluetooth") || lower.contains("ब्लूटूथ")) {
            phoneControlsManager.openBluetoothSettings()
            return ControllerIntentResult.SpokenSuccess(
                response = "ब्लूटूथ सेटिंग्स खोल दी गई हैं।",
                toolId = "BLUETOOTH_SETTINGS",
                verified = true
            )
        }

        // 13. Screenshot Guidance
        if (lower.contains("screenshot") || lower.contains("स्क्रीनशॉट") || lower.contains("screen capture")) {
            return ControllerIntentResult.SpokenSuccess(
                response = "स्क्रीनशॉट लेने के लिए पावर बटन और वॉल्यूम डाउन बटन को एक साथ दबाएँ।",
                toolId = "SCREENSHOT_GUIDANCE",
                verified = true
            )
        }

        // 14. Live Location Share
        if (lower.contains("live location") || lower.contains("location share") || lower.contains("location bhejo") || lower.contains("लोकेशन")) {
            phoneControlsManager.shareLiveLocation()
            return ControllerIntentResult.SpokenSuccess(
                response = "लाइव लोकेशन शेयर करने का मेनू खोल दिया गया है।",
                toolId = "LIVE_LOCATION_SHARE",
                verified = true
            )
        }

        // 15. Google Search
        if (lower.startsWith("google search") || lower.contains("google par search") || lower.contains("google par dhoondho") || lower.startsWith("search karo")) {
            val query = clean
                .replace("google search", "", ignoreCase = true)
                .replace("google par search karo", "", ignoreCase = true)
                .replace("google par dhoondho", "", ignoreCase = true)
                .replace("search karo", "", ignoreCase = true)
                .trim()
            val effectiveQuery = if (query.isNotBlank()) query else "Google AI"
            phoneControlsManager.searchGoogle(effectiveQuery)
            return ControllerIntentResult.SpokenSuccess(
                response = "गूगल पर खोज दिया गया है: $effectiveQuery",
                toolId = "GOOGLE_SEARCH",
                verified = true
            )
        }

        // 16. YouTube Voice Song Search, Play & Scroll
        if (lower.contains("youtube") || lower.contains("यूट्यूब")) {
            val isSongOrSearch = lower.contains("search") || lower.contains("gaana") || lower.contains("song") ||
                    lower.contains("play") || lower.contains("chalao") || lower.contains("bajao") || lower.contains("scroll")
            if (isSongOrSearch) {
                val searchQuery = clean
                    .replace("youtube", "", ignoreCase = true)
                    .replace("par", "", ignoreCase = true)
                    .replace("search karo", "", ignoreCase = true)
                    .replace("gaana chalao", "", ignoreCase = true)
                    .replace("song bajao", "", ignoreCase = true)
                    .replace("play karo", "", ignoreCase = true)
                    .replace("scroll karo", "", ignoreCase = true)
                    .trim()
                val target = if (searchQuery.isNotBlank()) searchQuery else "Bollywood Songs"
                val res = verificationManager.verifyAndLaunchApp(
                    toolId = "YOUTUBE_SEARCH",
                    packageName = "com.google.android.youtube",
                    webFallback = "https://www.youtube.com/results?search_query=" + Uri.encode(target),
                    successSpokenResponse = "यूट्यूब पर $target खोज दिया गया है।",
                    fallbackSpokenResponse = "ब्राउज़र में यूट्यूब सर्च खोल रही हूँ।",
                    unsupportedSpokenResponse = "यूट्यूब सर्च नहीं हो सका।"
                )
                return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "YOUTUBE_SEARCH", res.isVerified)
            }
        }

        // 17. Instagram Reels, Message, Search, Follow
        if (lower.contains("instagram") || lower.contains("insta") || lower.contains("इंस्टाग्राम")) {
            if (lower.contains("reel") || lower.contains("scroll")) {
                val res = verificationManager.verifyAndLaunchApp(
                    toolId = "INSTAGRAM_REELS",
                    packageName = "com.instagram.android",
                    webFallback = "https://www.instagram.com/reels/",
                    successSpokenResponse = "इंस्टाग्राम रील्स खोल दिया गया है।",
                    fallbackSpokenResponse = "ब्राउज़र में इंस्टाग्राम रील्स खोल रही हूँ।",
                    unsupportedSpokenResponse = "इंस्टाग्राम नहीं खुल सका।"
                )
                return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "INSTAGRAM_REELS", res.isVerified)
            }
            if (lower.contains("message") || lower.contains("dm") || lower.contains("chat") || lower.contains("direct")) {
                val res = verificationManager.verifyAndLaunchApp(
                    toolId = "INSTAGRAM_DM",
                    packageName = "com.instagram.android",
                    webFallback = "https://www.instagram.com/direct/inbox/",
                    successSpokenResponse = "इंस्टाग्राम डायरेक्ट मैसेज खोल दिए गए हैं।",
                    fallbackSpokenResponse = "ब्राउज़र में इंस्टाग्राम इनबॉक्स खोल रही हूँ।",
                    unsupportedSpokenResponse = "इंस्टाग्राम नहीं खुल सका।"
                )
                return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "INSTAGRAM_DM", res.isVerified)
            }
            if (lower.contains("search") || lower.contains("explore") || lower.contains("follow")) {
                val res = verificationManager.verifyAndLaunchApp(
                    toolId = "INSTAGRAM_EXPLORE",
                    packageName = "com.instagram.android",
                    webFallback = "https://www.instagram.com/explore/",
                    successSpokenResponse = "इंस्टाग्राम सर्च और एक्सप्लोर खोल दिया गया है।",
                    fallbackSpokenResponse = "ब्राउज़र में इंस्टाग्राम सर्च खोल रही हूँ।",
                    unsupportedSpokenResponse = "इंस्टाग्राम नहीं खुल सका।"
                )
                return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "INSTAGRAM_EXPLORE", res.isVerified)
            }
        }

        // 18. Facebook Reels & Scroll
        if (lower.contains("facebook") || lower.contains("fb") || lower.contains("फेसबुक")) {
            if (lower.contains("reel") || lower.contains("scroll") || lower.contains("watch") || lower.contains("video")) {
                val res = verificationManager.verifyAndLaunchApp(
                    toolId = "FACEBOOK_REELS",
                    packageName = "com.facebook.katana",
                    webFallback = "https://www.facebook.com/reel/",
                    successSpokenResponse = "फ़ेसबुक रील्स खोल दिया गया है।",
                    fallbackSpokenResponse = "ब्राउज़र में फ़ेसबुक रील्स खोल रही हूँ।",
                    unsupportedSpokenResponse = "फ़ेसबुक नहीं खुल सका।"
                )
                return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "FACEBOOK_REELS", res.isVerified)
            }
        }

        // 19. WhatsApp Message with Mandatory Confirmation
        if (lower.contains("whatsapp") || lower.contains("व्हाट्सएप") || lower.contains("व्हाट्सऐप")) {
            if (lower.contains("message") || lower.contains("sandesh") || lower.contains("bhejo") || lower.contains("send")) {
                val msgContent = clean
                    .replace("whatsapp par message bhejo", "", ignoreCase = true)
                    .replace("whatsapp message", "", ignoreCase = true)
                    .replace("whatsapp", "", ignoreCase = true)
                    .trim()
                val targetText = if (msgContent.isNotBlank()) msgContent else "नमस्ते!"
                return ControllerIntentResult.ConfirmationRequired(
                    title = "WhatsApp संदेश पुष्टि",
                    description = "क्या आप व्हाट्सएप पर यह संदेश भेजना चाहते हैं?\n“$targetText”",
                    onConfirm = {
                        val sendIntent = Intent(Intent.ACTION_VIEW).apply {
                            data = Uri.parse("https://api.whatsapp.com/send?text=" + Uri.encode(targetText))
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        verificationManager.verifyAndLaunchIntent(
                            toolId = "WHATSAPP_SEND",
                            intent = sendIntent,
                            successSpokenResponse = "व्हाट्सएप संदेश भेजने के लिए तैयार कर दिया गया है।",
                            failureSpokenResponse = "व्हाट्सएप खोलने में समस्या आई।"
                        )
                    }
                )
            }
        }

        // 20. Contact Save (Name + Number)
        if (lower.contains("contact save") || lower.contains("number save") || lower.contains("save contact") || lower.contains("नंबर सेव")) {
            val phone = clean.filter { it.isDigit() || it == '+' }
            val nameCandidate = clean
                .replace("contact save karo", "", ignoreCase = true)
                .replace("number save karo", "", ignoreCase = true)
                .replace("contact save", "", ignoreCase = true)
                .replace("save contact", "", ignoreCase = true)
                .replace(phone, "")
                .trim()
            val effectiveName = if (nameCandidate.isNotBlank()) nameCandidate else "New Contact"
            phoneControlsManager.saveContact(name = effectiveName, phone = phone)
            return ControllerIntentResult.SpokenSuccess(
                response = "कॉन्टैक्ट सेव करने का पेज खोल दिया गया है ($effectiveName $phone)।",
                toolId = "CONTACT_SAVE",
                verified = true
            )
        }

        // 21. Contact Search (By Name or Full List)
        if (lower.contains("contact search") || lower.contains("contact dhoondho") || lower.contains("contact dhoondo") ||
            lower.contains("contact list") || lower.contains("phonebook") || lower.contains("ka contact") || lower.contains("का कांटेक्ट")
        ) {
            val contactName = clean
                .replace("contact search karo", "", ignoreCase = true)
                .replace("contact search", "", ignoreCase = true)
                .replace("contact dhoondho", "", ignoreCase = true)
                .replace("contact dhoondo", "", ignoreCase = true)
                .replace("ka contact dhoondho", "", ignoreCase = true)
                .replace("ka contact", "", ignoreCase = true)
                .replace("dhoondho", "", ignoreCase = true)
                .trim()
            phoneControlsManager.searchContact(contactName.ifBlank { null })
            val resMsg = if (contactName.isNotBlank()) "कॉन्टैक्ट '$contactName' खोजा जा रहा है।" else "कॉन्टैक्ट्स सूची खोल दी गई है।"
            return ControllerIntentResult.SpokenSuccess(
                response = resMsg,
                toolId = "CONTACTS_SEARCH",
                verified = true
            )
        }

        // 22. Voice Dial Number
        if (lower.contains("dial karo") || lower.contains("call lagao") || lower.contains("make call") ||
            lower.contains("phone milao") || lower.startsWith("dial ") || lower.contains("dial number")
        ) {
            val number = clean.filter { it.isDigit() || it == '+' }.ifBlank { "100" }
            return ControllerIntentResult.ConfirmationRequired(
                title = "कॉल पुष्टि",
                description = "क्या आप नंबर $number पर कॉल लगाना चाहते हैं?",
                onConfirm = {
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    verificationManager.verifyAndLaunchIntent(
                        toolId = "DIRECT_CALL",
                        intent = intent,
                        successSpokenResponse = "नंबर $number पर कॉल डायल किया जा रहा है।",
                        failureSpokenResponse = "कॉल लगाने में समस्या आई।"
                    )
                }
            )
        }

        // 22B. Phone Guard Red Light Alert Controls
        if (lower.contains("phone guard alert") || lower.contains("touch guard") || lower.contains("red light alert") || lower.contains("red alert")) {
            phoneGuardManager.triggerTouchAlert()
            return ControllerIntentResult.SpokenSuccess(
                response = "फ़ोन गार्ड रेड लाइट अलर्ट सक्रिय कर दिया गया है! चारों किनारों पर सुरक्षा अलर्ट चल रहा है।",
                toolId = "PHONE_GUARD_RED_ALERT",
                verified = true
            )
        }
        if (lower.contains("alert band karo") || lower.contains("stop alert") || lower.contains("dismiss alert")) {
            phoneGuardManager.dismissRedEdgeAlert()
            return ControllerIntentResult.SpokenSuccess(
                response = "फ़ोन गार्ड रेड अलर्ट बंद कर दिया गया है।",
                toolId = "DISMISS_ALERT",
                verified = true
            )
        }

        // 23. Smart Assistant Modes (Eating, Working, Driving, Sleeping, Meeting, Class, Rest, Gaming, Watching, Busy, DND, Normal)
        val matchedMode = assistantModeManager.findModeByQuery(clean)
        if (matchedMode != null && (
            lower.contains("mode") || lower.contains("karo") || lower.contains("raha") || lower.contains("rahi") ||
            lower.contains("chalu") || lower.contains("on") || lower.contains("off") || lower.contains("lagao") ||
            lower.contains("activate") || lower.contains("main") || lower.contains("hum") || lower.contains("मोड") ||
            lower.contains("रहा")
        )) {
            val (_, spokenText) = assistantModeManager.activateMode(matchedMode.id)
            return ControllerIntentResult.SpokenSuccess(
                response = spokenText,
                toolId = "ASSISTANT_MODE_${matchedMode.id.uppercase()}",
                verified = true
            )
        }

        // 24. Proactive status queries
        if (lower.contains("proactive") || lower.contains("सिस्टम रिपोर्ट") || lower.contains("system status") ||
            lower.contains("kya haal") || lower.contains("haal chaal") || lower.contains("sab theek")
        ) {
            val insight = proactiveEngine.getManualInsight()
            return ControllerIntentResult.SpokenSuccess(insight, "PROACTIVE_STATUS", true)
        }

        // 25. Phone Guard security scan command
        if (lower.contains("security scan") || lower.contains("phone guard") || lower.contains("सुरक्षा चेक") ||
            lower.contains("scan phone") || lower.contains("virus scan")
        ) {
            val scanResult = phoneGuardManager.triggerSecurityScan()
            return ControllerIntentResult.SpokenSuccess(scanResult, "PHONE_GUARD_SCAN", true)
        }

        // 28. Navigation: "Back जाओ" / "Go back"
        if (lower.contains("back") || lower.contains("पीछे") || lower.contains("peeche") || lower.contains("wapas") || lower.contains("वापस")) {
            onNavigateBack()
            return ControllerIntentResult.SpokenSuccess("जी बॉस, हम पिछली स्क्रीन पर वापस आ गए हैं।", "NAVIGATE_BACK", true)
        }

        // 29. Time & Date checks
        if (lower.contains("kitne baje") || lower.contains("time") || lower.contains("समय") || lower.contains("कितने बज") || lower.contains("samay")) {
            val timeStr = getCurrentTimeFormatted()
            val reply = "अभी $timeStr हो रहे हैं।"
            return ControllerIntentResult.SpokenSuccess(reply, "CHECK_TIME", true)
        }

        if (lower.contains("तारीख") || lower.contains("date") || lower.contains("kaun sa din") || lower.contains("which day") || lower.contains("tarikh")) {
            val dateStr = getCurrentDateFormatted()
            val reply = "आज की तारीख $dateStr है।"
            return ControllerIntentResult.SpokenSuccess(reply, "CHECK_DATE", true)
        }

        // ==========================================
        // APPS LAUNCH (Universal Verified Apps)
        // ==========================================

        // YouTube general
        if (lower.contains("youtube") || lower.contains("यूट्यूब") || (lower.contains("yt") && !lower.contains("studio"))) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "YOUTUBE",
                packageName = "com.google.android.youtube",
                webFallback = "https://www.youtube.com",
                successSpokenResponse = "जी हाँ, यूट्यूब खोल दिया गया है।",
                fallbackSpokenResponse = "ब्राउज़र में यूट्यूब खोल रही हूँ।",
                unsupportedSpokenResponse = "यूट्यूब नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "YOUTUBE", res.isVerified)
        }

        // WhatsApp general (word-boundary regex prevents false match on words like "awaz" or "wallpaper")
        if (lower.contains("whatsapp") || lower.contains("व्हाट्सएप") || lower.contains("व्हाट्सऐप") ||
            Regex("\\bwa\\b").containsMatchIn(lower)
        ) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "WHATSAPP",
                packageName = "com.whatsapp",
                webFallback = "https://web.whatsapp.com",
                successSpokenResponse = "व्हाट्सएप खोल दिया गया है।",
                fallbackSpokenResponse = "ब्राउज़र में व्हाट्सएप खोला जा रहा है।",
                unsupportedSpokenResponse = "व्हाट्सएप नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "WHATSAPP", res.isVerified)
        }

        // Instagram general
        if (lower.contains("instagram") || lower.contains("insta") || lower.contains("इंस्टाग्राम")) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "INSTAGRAM",
                packageName = "com.instagram.android",
                webFallback = "https://www.instagram.com",
                successSpokenResponse = "इंस्टाग्राम खोल दिया गया है।",
                fallbackSpokenResponse = "ब्राउज़र में इंस्टाग्राम खोल रही हूँ।",
                unsupportedSpokenResponse = "इंस्टाग्राम नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "INSTAGRAM", res.isVerified)
        }

        // Telegram
        if (lower.contains("telegram") || lower.contains("टेलीग्राम")) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "TELEGRAM",
                packageName = "org.telegram.messenger",
                webFallback = "https://web.telegram.org",
                successSpokenResponse = "टेलीग्राम खोल दिया गया है।",
                fallbackSpokenResponse = "वेब टेलीग्राम खोल रही हूँ।",
                unsupportedSpokenResponse = "टेलीग्राम नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "TELEGRAM", res.isVerified)
        }

        // Facebook general
        if (lower.contains("facebook") || lower.contains("fb kholo") || lower.contains("फेसबुक")) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "FACEBOOK",
                packageName = "com.facebook.katana",
                webFallback = "https://www.facebook.com",
                successSpokenResponse = "फ़ेसबुक खोल दिया गया है।",
                fallbackSpokenResponse = "ब्राउज़र में फ़ेसबुक खोल रही हूँ।",
                unsupportedSpokenResponse = "फ़ेसबुक नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "FACEBOOK", res.isVerified)
        }

        // Spotify / Music
        if (lower.contains("spotify") || lower.contains("music") || lower.contains("gaana") || lower.contains("gana")) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "SPOTIFY",
                packageName = "com.spotify.music",
                webFallback = "https://open.spotify.com",
                successSpokenResponse = "स्पॉटिफ़ाई म्यूज़िक खोल दिया गया है।",
                fallbackSpokenResponse = "वेब स्पॉटिफ़ाई खोल रही हूँ।",
                unsupportedSpokenResponse = "म्यूज़िक प्लेयर नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "SPOTIFY", res.isVerified)
        }

        // Camera
        if (lower.contains("camera") || lower.contains("कैमरा") || lower.contains("photo khicho") || lower.contains("फोटो खींचो")) {
            val res = verificationManager.verifyAndLaunchIntent(
                toolId = "CAMERA",
                intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE),
                successSpokenResponse = "कैमरा खोल दिया गया है।",
                failureSpokenResponse = "कैमरा खोलने में समस्या आई।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "CAMERA", res.isVerified)
        }

        // Gallery
        if (lower.contains("gallery") || lower.contains("photos") || lower.contains("photo dikhao") || lower.contains("गैलरी")) {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                type = "image/*"
            }
            val res = verificationManager.verifyAndLaunchIntent(
                toolId = "GALLERY",
                intent = intent,
                successSpokenResponse = "गैलरी और फ़ोटोज़ खोल दिए गए हैं।",
                failureSpokenResponse = "गैलरी ऐप नहीं मिल सकी।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "GALLERY", res.isVerified)
        }

        // Gemini AI
        if (lower.contains("gemini") || lower.contains("bard") || lower.contains("जेमिनी")) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "GEMINI",
                packageName = "com.google.android.apps.bard",
                webFallback = "https://gemini.google.com",
                successSpokenResponse = "जेमिनी एआई खोल दिया गया है।",
                fallbackSpokenResponse = "वेब ब्राउज़र में जेमिनी खोल रही हूँ।",
                unsupportedSpokenResponse = "जेमिनी नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "GEMINI", res.isVerified)
        }

        // ChatGPT
        if (lower.contains("chatgpt") || lower.contains("chat gpt") || lower.contains("openai")) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "CHATGPT",
                packageName = "com.openai.chatgpt",
                webFallback = "https://chatgpt.com",
                successSpokenResponse = "चैट जीपीटी खोल दिया गया है।",
                fallbackSpokenResponse = "ब्राउज़र में चैट जीपीटी खोल रही हूँ।",
                unsupportedSpokenResponse = "चैट जीपीटी नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "CHATGPT", res.isVerified)
        }

        // Firefox
        if (lower.contains("firefox") || lower.contains("फ़ायरफ़ॉक्स") || lower.contains("mozilla")) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "FIREFOX",
                packageName = "org.mozilla.firefox",
                webFallback = "https://www.mozilla.org/firefox",
                successSpokenResponse = "फ़ायरफ़ॉक्स ब्राउज़र खोल दिया गया है।",
                fallbackSpokenResponse = "डिफ़ॉल्ट ब्राउज़र खोल रही हूँ।",
                unsupportedSpokenResponse = "फ़ायरफ़ॉक्स नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "FIREFOX", res.isVerified)
        }

        // Google Drive
        if (lower.contains("drive") || lower.contains("गूगल ड्राइव") || lower.contains("google drive")) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "DRIVE",
                packageName = "com.google.android.apps.docs",
                webFallback = "https://drive.google.com",
                successSpokenResponse = "गूगल ड्राइव खोल दिया गया है।",
                fallbackSpokenResponse = "वेब ड्राइव खोल रही हूँ।",
                unsupportedSpokenResponse = "गूगल ड्राइव नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "DRIVE", res.isVerified)
        }

        // Files
        if (lower.contains("files") || lower.contains("file manager") || lower.contains("फ़ाइलें")) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "FILES",
                packageName = "com.google.android.apps.nbu.files",
                webFallback = null,
                successSpokenResponse = "फ़ाइल मैनेजर ऐप खोल दी गई है।",
                fallbackSpokenResponse = "फ़ाइल मैनेजर ऐप खोल दी गई है।",
                unsupportedSpokenResponse = "फ़ाइल्स ऐप नहीं मिल सकी।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "FILES", res.isVerified)
        }

        // Downloads
        if (lower.contains("download") || lower.contains("डाउनलोड")) {
            val intent = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)
            val res = verificationManager.verifyAndLaunchIntent(
                toolId = "DOWNLOADS",
                intent = intent,
                successSpokenResponse = "डाउनलोड्स फ़ोल्डर खोल दिया गया है।",
                failureSpokenResponse = "डाउनलोड्स नहीं खुल सके।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "DOWNLOADS", res.isVerified)
        }

        // Calendar
        if (lower.contains("calendar") || lower.contains("कैलेंडर") || lower.contains("panchang")) {
            val intent = Intent(Intent.ACTION_VIEW).setData(CalendarContract.CONTENT_URI)
            val res = verificationManager.verifyAndLaunchIntent(
                toolId = "CALENDAR",
                intent = intent,
                successSpokenResponse = "कैलेंडर खोल दिया गया है।",
                failureSpokenResponse = "कैलेंडर ऐप नहीं खुल पाई।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "CALENDAR", res.isVerified)
        }

        // MX Player
        if (lower.contains("mx player") || lower.contains("mxplayer") || lower.contains("एमएक्स प्लेयर")) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "MX_PLAYER",
                packageName = "com.mxtech.videoplayer.ad",
                webFallback = "https://www.mxplayer.in",
                successSpokenResponse = "एमएक्स प्लेयर खोल दिया गया है।",
                fallbackSpokenResponse = "एमएक्स प्लेयर वेबसाइट खोल रही हूँ।",
                unsupportedSpokenResponse = "एमएक्स प्लेयर नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "MX_PLAYER", res.isVerified)
        }

        // Kuaishou
        if (lower.contains("kuaishou") || lower.contains("kwai") || lower.contains("कुआइशौ")) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "KUAISHOU",
                packageName = "com.kuaishou.nebula",
                webFallback = "https://www.kuaishou.com",
                successSpokenResponse = "कुआइशौ खोल दिया गया है।",
                fallbackSpokenResponse = "ब्राउज़र में कुआइशौ खोल रही हूँ।",
                unsupportedSpokenResponse = "कुआइशौ नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "KUAISHOU", res.isVerified)
        }

        // YT Studio
        if (lower.contains("yt studio") || lower.contains("youtube studio") || lower.contains("studio kholo")) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "YT_STUDIO",
                packageName = "com.google.android.apps.youtube.creator",
                webFallback = "https://studio.youtube.com",
                successSpokenResponse = "यूट्यूब स्टूडियो खोल दिया गया है।",
                fallbackSpokenResponse = "वेब स्टूडियो खोल रही हूँ।",
                unsupportedSpokenResponse = "यूट्यूब स्टूडियो नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "YT_STUDIO", res.isVerified)
        }

        // Play Store
        if (lower.contains("play store") || lower.contains("playstore") || lower.contains("प्ले स्टोर")) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "PLAY_STORE",
                packageName = "com.android.vending",
                webFallback = "https://play.google.com",
                successSpokenResponse = "गूगल प्ले स्टोर खोल दिया गया है।",
                fallbackSpokenResponse = "प्ले स्टोर नहीं खुल सका।",
                unsupportedSpokenResponse = "प्ले स्टोर नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "PLAY_STORE", res.isVerified)
        }

        // Recorder
        if (lower.contains("recorder") || lower.contains("record voice") || lower.contains("वॉइस रिकॉर्डर")) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "RECORDER",
                packageName = "com.google.android.apps.recorder",
                webFallback = null,
                successSpokenResponse = "वॉइस रिकॉर्डर खोल दिया गया है।",
                fallbackSpokenResponse = "वॉइस रिकॉर्डर खोल दिया गया है।",
                unsupportedSpokenResponse = "रिकॉर्डर ऐप नहीं मिल सकी।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "RECORDER", res.isVerified)
        }

        // Dialer
        if (lower.contains("dialer") || lower.contains("phone kholo") || lower.contains("डायल") || lower.contains("dial pad")) {
            val res = verificationManager.verifyAndLaunchIntent(
                toolId = "PHONE_DIALER",
                intent = Intent(Intent.ACTION_DIAL),
                successSpokenResponse = "फ़ोन डायलर खोल दिया गया है।",
                failureSpokenResponse = "फ़ोन डायलर नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "PHONE_DIALER", res.isVerified)
        }

        // SMS
        if (lower.contains("sms") || lower.contains("message kholo") || lower.contains("मैसेज")) {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                data = Uri.parse("smsto:")
            }
            val res = verificationManager.verifyAndLaunchIntent(
                toolId = "SMS_MESSAGING",
                intent = intent,
                successSpokenResponse = "मैसेजिंग ऐप खोल दी गई है।",
                failureSpokenResponse = "मैसेजिंग ऐप नहीं खुल सकी।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "SMS_MESSAGING", res.isVerified)
        }

        // Gmail
        if (lower.contains("gmail") || lower.contains("email") || lower.contains("mail kholo")) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "GMAIL",
                packageName = "com.google.android.gm",
                webFallback = "https://mail.google.com",
                successSpokenResponse = "जीमेल खोल दिया गया है।",
                fallbackSpokenResponse = "ब्राउज़र में वेब मेल खोल रही हूँ।",
                unsupportedSpokenResponse = "जीमेल नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "GMAIL", res.isVerified)
        }

        // Settings
        if (lower.contains("setting") || lower.contains("सेटिंग") || lower.contains("phone settings")) {
            val res = verificationManager.verifyAndLaunchIntent(
                toolId = "SETTINGS",
                intent = Intent(Settings.ACTION_SETTINGS),
                successSpokenResponse = "फ़ोन सेटिंग्स खोल दी गई हैं।",
                failureSpokenResponse = "सेटिंग्स नहीं खुल पाईं।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "SETTINGS", res.isVerified)
        }

        // Maps
        if (lower.contains("map") || lower.contains("नक्शा") || lower.contains("location") || lower.contains("rasta dikhao")) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q="))
            val res = verificationManager.verifyAndLaunchIntent(
                toolId = "GOOGLE_MAPS",
                intent = intent,
                successSpokenResponse = "गूगल मैप्स खोल दिया गया है।",
                failureSpokenResponse = "मैप्स ऐप उपलब्ध नहीं है।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "GOOGLE_MAPS", res.isVerified)
        }

        // Clock & Alarms
        if (lower.contains("clock") || lower.contains("alarm") || lower.contains("अलार्म") || lower.contains("ghadi")) {
            val res = verificationManager.verifyAndLaunchIntent(
                toolId = "CLOCK_ALARM",
                intent = Intent(AlarmClock.ACTION_SHOW_ALARMS),
                successSpokenResponse = "घड़ी और अलार्म खोल दिए गए हैं।",
                failureSpokenResponse = "घड़ी ऐप नहीं खुल सकी।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "CLOCK_ALARM", res.isVerified)
        }

        // Calculator
        if (lower.contains("calculator") || lower.contains("कैलकुलेटर") || lower.contains("hisaab")) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "CALCULATOR",
                packageName = "com.google.android.calculator",
                webFallback = "https://www.google.com/search?q=calculator",
                successSpokenResponse = "कैलकुलेटर खोल दिया गया है।",
                fallbackSpokenResponse = "वेब कैलकुलेटर खोल रही हूँ।",
                unsupportedSpokenResponse = "कैलकुलेटर नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "CALCULATOR", res.isVerified)
        }

        // Google Chrome (direct verified app launch with web fallback)
        if (lower.contains("chrome") || lower.contains("क्रोम")) {
            val res = verificationManager.verifyAndLaunchApp(
                toolId = "CHROME",
                packageName = "com.android.chrome",
                webFallback = "https://www.google.com",
                successSpokenResponse = "गूगल क्रोम खोल दिया गया है।",
                fallbackSpokenResponse = "डिफ़ॉल्ट ब्राउज़र खोल रही हूँ।",
                unsupportedSpokenResponse = "क्रोम नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "CHROME", res.isVerified)
        }

        // General Browser / Google Search Portal
        if (lower.contains("browser") || lower.contains("ब्राउज़र") || lower.contains("google kholo") || lower.contains("गूगल खोलो")) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com"))
            val res = verificationManager.verifyAndLaunchIntent(
                toolId = "WEB_BROWSER",
                intent = intent,
                successSpokenResponse = "गूगल ब्राउज़र खोल दिया गया है।",
                failureSpokenResponse = "ब्राउज़र नहीं खुल सका।"
            )
            return ControllerIntentResult.SpokenSuccess(res.spokenResponse, "WEB_BROWSER", res.isVerified)
        }

        // Unhandled by local controller rules -> Hand over to open-ended Gemini AI conversation engine
        return ControllerIntentResult.UnhandledIntent
    }

    private fun extractStudioPrompt(raw: String, triggerKeywords: List<String>): String {
        var result = raw
        for (k in triggerKeywords) {
            val idx = result.indexOf(k, ignoreCase = true)
            if (idx != -1) {
                result = result.substring(idx + k.length).trim()
                break
            }
        }
        return result.removePrefix(":").removePrefix("-").trim()
    }

    private fun getCurrentTimeFormatted(): String {
        val cal = Calendar.getInstance()
        val hour12 = cal.get(Calendar.HOUR).let { if (it == 0) 12 else it }
        val minute = cal.get(Calendar.MINUTE)
        val amPm = if (cal.get(Calendar.AM_PM) == Calendar.AM) "सुबह के" else "शाम के"
        val minStr = if (minute < 10) "0$minute" else "$minute"
        return "$amPm $hour12 बजकर $minStr मिनट"
    }

    private fun getCurrentDateFormatted(): String {
        val sdf = SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.forLanguageTag("hi-IN"))
        return try {
            sdf.format(Date())
        } catch (_: Exception) {
            SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date())
        }
    }
}
