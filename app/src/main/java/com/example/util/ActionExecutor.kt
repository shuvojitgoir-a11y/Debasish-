package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed class DgAction {
    data object OpenYouTube : DgAction()
    data object OpenWhatsApp : DgAction()
    data object OpenCamera : DgAction()
    data object OpenSettings : DgAction()
    data object OpenBrowser : DgAction()
    data object OpenClock : DgAction()
    data object OpenCalculator : DgAction()
    data object OpenMaps : DgAction()
    data object OpenDialer : DgAction()
    data object NavigateBack : DgAction()
    data object CheckTime : DgAction()
    data object CheckDate : DgAction()
    data object AssistantGreeting : DgAction()
    data object UnknownAction : DgAction()
}

data class ExecutionResult(
    val action: DgAction,
    val spokenResponse: String,
    val isAppLaunched: Boolean = false,
    val isNavigatedBack: Boolean = false
)

class ActionExecutor(private val context: Context) {

    fun matchAndExecute(rawCommand: String, onNavigateBack: () -> Unit): ExecutionResult? {
        val cmd = rawCommand.lowercase().trim()

        // 1. "DG AI, क्या कर रही हो?" / "kya kar rahi ho" / "what are you doing"
        if (cmd.contains("क्या कर रही") || cmd.contains("kya kar rahi") ||
            cmd.contains("kya kar rahe") || cmd.contains("what are you doing") ||
            cmd.contains("what r u doing") || (cmd.contains("dg") && cmd.contains("kya"))
        ) {
            val reply = "नमस्ते! मैं बिल्कुल तैयार हूँ और आपके आदेशों का पालन करने के लिए एक्टिव हूँ। बताइए, क्या करना है?"
            return ExecutionResult(DgAction.AssistantGreeting, reply)
        }

        // 2. "अभी कितने बज रहे हैं?" / "What time is it?" / "time kya hai"
        if (cmd.contains("कितने बज") || cmd.contains("time") ||
            cmd.contains("समय") || cmd.contains("samay") || cmd.contains("kitne baje")
        ) {
            val timeStr = getCurrentTimeFormatted()
            val reply = "अभी $timeStr बज रहे हैं।"
            return ExecutionResult(DgAction.CheckTime, reply)
        }

        // 3. Date check: "आज क्या तारीख है" / "today's date"
        if (cmd.contains("तारीख") || cmd.contains("taarikh") ||
            cmd.contains("date") || cmd.contains("aaj kaun sa din") || cmd.contains("which day")
        ) {
            val dateStr = getCurrentDateFormatted()
            val reply = "आज की तारीख $dateStr है।"
            return ExecutionResult(DgAction.CheckDate, reply)
        }

        // 4. "Back जाओ" / "Go back" / "Peeche jao"
        if (cmd.contains("back") || cmd.contains("पीछे") || cmd.contains("peeche") ||
            cmd.contains("वापस") || cmd.contains("wapas")
        ) {
            onNavigateBack()
            val reply = "जी, वापस जा रहे हैं।"
            return ExecutionResult(DgAction.NavigateBack, reply, isNavigatedBack = true)
        }

        // 5. "YouTube खोलो" / "Open YouTube" / "YouTube chalao"
        if (cmd.contains("youtube") || cmd.contains("यूट्यूब")) {
            val launched = launchApp(
                packageName = "com.google.android.youtube",
                webFallback = "https://www.youtube.com"
            )
            val reply = if (launched) "YouTube खोल दिया है।" else "YouTube नहीं मिल पाया, वेब ब्राउज़र में खोल रहा हूँ।"
            return ExecutionResult(DgAction.OpenYouTube, reply, isAppLaunched = launched)
        }

        // 6. "WhatsApp खोलो" / "Open WhatsApp"
        if (cmd.contains("whatsapp") || cmd.contains("व्हाट्सएप") || cmd.contains("व्हाट्सऐप")) {
            val launched = launchApp(
                packageName = "com.whatsapp",
                webFallback = "https://web.whatsapp.com"
            )
            val reply = if (launched) "WhatsApp खोला जा रहा है।" else "WhatsApp इंस्टॉल नहीं है।"
            return ExecutionResult(DgAction.OpenWhatsApp, reply, isAppLaunched = launched)
        }

        // 7. "Camera खोलो" / "Open Camera"
        if (cmd.contains("camera") || cmd.contains("कैमरा") || cmd.contains("photo khincho")) {
            val launched = launchIntent(Intent(MediaStore.ACTION_IMAGE_CAPTURE))
            val reply = if (launched) "कैमरा खोल दिया है।" else "कैमरा खोलने में असमर्थ।"
            return ExecutionResult(DgAction.OpenCamera, reply, isAppLaunched = launched)
        }

        // 8. "Settings खोलो" / "Open Settings"
        if (cmd.contains("setting") || cmd.contains("सेटिंग")) {
            val launched = launchIntent(Intent(Settings.ACTION_SETTINGS))
            val reply = if (launched) "Settings खोल दी हैं।" else "Settings नहीं खुल पाई।"
            return ExecutionResult(DgAction.OpenSettings, reply, isAppLaunched = launched)
        }

        // 9. "Google खोलो" / "Browser खोलो" / "Open Google"
        if (cmd.contains("google") || cmd.contains("browser") || cmd.contains("गूगल") || cmd.contains("ब्राउज़र")) {
            val launched = launchUrl("https://www.google.com")
            val reply = if (launched) "Google खोल दिया है।" else "Browser नहीं खुल सका।"
            return ExecutionResult(DgAction.OpenBrowser, reply, isAppLaunched = launched)
        }

        // 10. "Clock खोलो" / "Alarm खोलो" / "Open Alarm"
        if (cmd.contains("clock") || cmd.contains("alarm") || cmd.contains("अलार्म") || cmd.contains("घड़ी")) {
            val launched = launchIntent(Intent(AlarmClock.ACTION_SHOW_ALARMS))
            val reply = if (launched) "Clock और Alarms खोल दिया है।" else "Clock ऐप नहीं खुल सकी।"
            return ExecutionResult(DgAction.OpenClock, reply, isAppLaunched = launched)
        }

        // 11. "Calculator खोलो" / "Open Calculator"
        if (cmd.contains("calculator") || cmd.contains("कैलकुलेटर") || cmd.contains("hisaab")) {
            val launched = launchApp(
                packageName = "com.google.android.calculator",
                webFallback = null
            )
            val reply = if (launched) "कैलकुलेटर खोल दिया है।" else "कैलकुलेटर ऐप नहीं मिली।"
            return ExecutionResult(DgAction.OpenCalculator, reply, isAppLaunched = launched)
        }

        // 12. "Maps खोलो" / "Location खोलो" / "Open Maps"
        if (cmd.contains("map") || cmd.contains("नक्शा") || cmd.contains("लोकेशन") || cmd.contains("location")) {
            val launched = launchUrl("geo:0,0?q=")
            val reply = if (launched) "Google Maps खोल दिया है।" else "Maps उपलब्ध नहीं है।"
            return ExecutionResult(DgAction.OpenMaps, reply, isAppLaunched = launched)
        }

        // 13. "Phone खोलो" / "Dialer खोलो" / "Call lagao"
        if (cmd.contains("phone") || cmd.contains("dialer") || cmd.contains("कॉल") || cmd.contains("फोन")) {
            val launched = launchIntent(Intent(Intent.ACTION_DIAL))
            val reply = if (launched) "Phone Dialer खोल दिया है।" else "Dialer नहीं खुल सका।"
            return ExecutionResult(DgAction.OpenDialer, reply, isAppLaunched = launched)
        }

        // General greeting: "hello", "hi", "namaste", "suno", "dg"
        if (cmd == "hello" || cmd == "hi" || cmd == "namaste" || cmd == "नमस्ते" || cmd == "dg" || cmd == "dg ai") {
            val reply = "नमस्ते! मैं आपकी DG AI Assistant हूँ। बताइए मैं क्या मदद करूँ?"
            return ExecutionResult(DgAction.AssistantGreeting, reply)
        }

        return null
    }

    private fun launchApp(packageName: String, webFallback: String?): Boolean {
        try {
            val pm = context.packageManager
            val launchIntent = pm.getLaunchIntentForPackage(packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return true
            }
        } catch (_: Exception) {}

        if (webFallback != null) {
            return launchUrl(webFallback)
        }
        return false
    }

    private fun launchIntent(intent: Intent): Boolean {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun launchUrl(url: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun getCurrentTimeFormatted(): String {
        val cal = Calendar.getInstance()
        val hour12 = cal.get(Calendar.HOUR).let { if (it == 0) 12 else it }
        val minute = cal.get(Calendar.MINUTE)
        val amPm = if (cal.get(Calendar.AM_PM) == Calendar.AM) "सुबह" else "दोपहर/शाम"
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
