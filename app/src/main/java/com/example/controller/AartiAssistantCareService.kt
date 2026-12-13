package com.example.controller

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class IncomingMessageEvent(
    val appName: String,
    val senderName: String,
    val messageText: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class PendingMessageReply(
    val appName: String,
    val senderName: String,
    val originalMessage: String,
    var preparedReply: String = ""
)

class AartiAssistantCareService(private val context: Context) {

    private val _pendingReply = MutableStateFlow<PendingMessageReply?>(null)
    val pendingReply: StateFlow<PendingMessageReply?> = _pendingReply.asStateFlow()

    private val _lastAnnouncedMessage = MutableStateFlow<IncomingMessageEvent?>(null)
    val lastAnnouncedMessage: StateFlow<IncomingMessageEvent?> = _lastAnnouncedMessage.asStateFlow()

    /**
     * When a notification arrives from a supported app (WhatsApp, Instagram, Facebook, SMS, etc.)
     * Returns the exact Hindi announcement Aarti will speak.
     */
    fun onNewNotificationReceived(appName: String, sender: String, content: String): String {
        val cleanSender = if (sender.isNotBlank()) sender else "एक अज्ञात संपर्क"
        val cleanApp = if (appName.isNotBlank()) appName else "मैसेजिंग ऐप"
        val event = IncomingMessageEvent(cleanApp, cleanSender, content)
        _lastAnnouncedMessage.value = event

        // Setup pending reply state
        _pendingReply.value = PendingMessageReply(
            appName = cleanApp,
            senderName = cleanSender,
            originalMessage = content
        )

        return "बॉस, $cleanSender का $cleanApp पर नया message आया है। उसने लिखा है: $content। बॉस, इसका क्या reply करना है?"
    }

    /**
     * Checks if user is providing a reply to the pending message.
     */
    fun handleReplyInput(spokenText: String): Pair<Boolean, String> {
        val pending = _pendingReply.value ?: return Pair(false, "")
        val lower = spokenText.lowercase().trim()

        // Cancellation
        if (lower == "नहीं" || lower == "nahi" || lower.contains("मत भेजो") || lower.contains("नहीं मत भेजो") || lower.contains("cancel") || lower == "कैंसिल") {
            _pendingReply.value = null
            return Pair(true, "ठीक है बॉस, reply cancel कर दिया।")
        }

        // Change reply request
        if (lower.contains("बदल दो") || lower.contains("badal do") || lower.contains("change karo") || lower.contains("दूसरा reply")) {
            return Pair(true, "बॉस, इसका क्या reply करना है?")
        }

        // Confirmation to send
        if (lower.contains("हाँ भेज दो") || lower.contains("haan bhej do") || lower == "भेज दो" || lower == "bhej do" || lower == "हाँ" || lower == "haan" || lower == "yes") {
            val replyToSend = pending.preparedReply.ifBlank { "ओके" }
            _pendingReply.value = null
            dispatchReplyToApp(pending.appName, pending.senderName, replyToSend)
            return Pair(true, "Reply भेज दिया गया है।")
        }

        // Extracting draft reply from speech
        var draft = spokenText
            .replace("बोलो कि", "", ignoreCase = true)
            .replace("बोलो", "", ignoreCase = true)
            .replace("bolo ki", "", ignoreCase = true)
            .replace("bolo", "", ignoreCase = true)
            .replace("reply karo", "", ignoreCase = true)
            .replace("रिप्लाई करो", "", ignoreCase = true)
            .trim()
        if (draft.isBlank()) draft = spokenText.trim()

        pending.preparedReply = draft
        return Pair(true, "बॉस, मैंने ये reply तैयार किया है: '$draft' क्या इसे भेज दूँ?")
    }

    private fun dispatchReplyToApp(appName: String, sender: String, replyText: String) {
        try {
            val lowerApp = appName.lowercase()
            when {
                lowerApp.contains("whatsapp") -> {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        data = Uri.parse("https://api.whatsapp.com/send?text=${Uri.encode(replyText)}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
                lowerApp.contains("sms") || lowerApp.contains("message") -> {
                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("smsto:")
                        putExtra("sms_body", replyText)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
                lowerApp.contains("instagram") -> {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        data = Uri.parse("https://instagram.com/direct/inbox/")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
                else -> {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, replyText)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "Send Reply via").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    })
                }
            }
        } catch (_: Exception) {}
    }

    /**
     * Emotion understanding and personal care analysis
     */
    fun analyzeEmotionAndCare(spokenText: String): String? {
        val lower = spokenText.lowercase().trim()

        // 1. Identity & Project query
        if (lower.contains("aarti naam kyu") || lower.contains("aarti naam kyon") ||
            lower.contains("naam aarti kyu") || lower.contains("aarti kiska naam hai") ||
            lower.contains("ortika kaun") || lower.contains("ortika kon") ||
            lower.contains("poora naam kya hai") || lower.contains("full name kya hai") ||
            lower.contains("aarti naam kyu rakha gaya") || lower.contains("aarti naam kyon rakha gaya")
        ) {
            return "मेरा नाम आरती इंडिया है और मैं DG AI प्रोजेक्ट की असिस्टेंट हूँ। इस प्रोजेक्ट के ओनर देवशीष गोर हैं और आपकी प्रोफ़ाइल सुवोजित एपेक्स (Suvojit Apex) के नाम से है।"
        }

        // 2. Personal Care: Food / Health / Water check-ins
        if (lower.contains("khana kha liya") || lower.contains("dinner kar liya") || lower.contains("lunch kiya") || lower.contains("खाना खाया")) {
            return "जी, मैं बिल्कुल ठीक हूँ! पर आपने समय पर खाना खा लिया न? अपनी सेहत का ध्यान रखना सबसे ज़्यादा ज़रूरी है।"
        }
        if (lower.contains("paani") || lower.contains("पानी") || lower.contains("thirst")) {
            return "जी, कृपया एक गिलास ताज़ा पानी पी लीजिए। दिन भर हाइड्रेटेड रहना आपकी सेहत और ऊर्जा के लिए बहुत अच्छा रहता है।"
        }
        if (lower.contains("kya haal hai") || lower.contains("kaisi ho") || lower.contains("kaise ho") || lower.contains("कैसी हो")) {
            return "नमस्ते! मैं आरती इंडिया बिल्कुल ठीक हूँ। आप बताइए, आज आपका दिन कैसा चल रहा है? मैं आपकी किस तरह मदद कर सकती हूँ?"
        }

        // 3. Emotion / Stress Sensing
        if (lower.contains("thak gaya") || lower.contains("tired") || lower.contains("thakan") || lower.contains("थक गया")) {
            return "आप थोड़ा आराम कर लीजिए। अपनी आँखें बंद करके कुछ देर सुकून से बैठिए, बाकी के काम मैं संभाल लूँगी।"
        }
        if (lower.contains("tension") || lower.contains("pareshaan") || lower.contains("mood off") || lower.contains("तनाव")) {
            return "बिल्कुल परेशान मत होइए। हर मुश्किल का हल धीरे-धीरे निकल आता है। एक गहरी सांस लीजिए, मैं हमेशा आपकी मदद के लिए साथ हूँ।"
        }
        if (lower.contains("khush") || lower.contains("happy") || lower.contains("maza aa gaya")) {
            return "वाह, यह सुनकर मुझे बहुत अच्छा लगा! आप हमेशा ऐसे ही मुस्कुराते और खुश रहिए।"
        }

        return null
    }
}
