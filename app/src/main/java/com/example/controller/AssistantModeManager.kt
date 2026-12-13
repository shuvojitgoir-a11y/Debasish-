package com.example.controller

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

data class AssistantMode(
    val id: String,
    val name: String,
    val emoji: String,
    val description: String,
    val autoReplySms: String,
    val autoRejectCalls: Boolean = false,
    val silenceRinger: Boolean = false,
    val isCustom: Boolean = false
)

class AssistantModeManager(
    private val context: Context,
    private val securityLogger: SecurityLogger
) {
    companion object {
        private const val TAG = "DG_AssistantModeManager"
        private const val PREFS_NAME = "dg_assistant_modes_prefs"
        private const val KEY_ACTIVE_MODE_ID = "active_mode_id"
        private const val KEY_CUSTOM_MODES_JSON = "custom_modes_json"

        val MODE_NORMAL = AssistantMode(
            id = "normal",
            name = "Normal Mode",
            emoji = "⚡",
            description = "Standard mode. Saare features, incoming calls aur notifications normally active hain.",
            autoReplySms = "",
            autoRejectCalls = false,
            silenceRinger = false,
            isCustom = false
        )

        val MODE_EATING = AssistantMode(
            id = "eating",
            name = "Eating Mode",
            emoji = "🍽️",
            description = "Khana kha raha hoon. Touchless voice control aur calls par auto-reply.",
            autoReplySms = "Boss abhi khana kha rahe hain, baad mein baat karenge.",
            autoRejectCalls = true,
            silenceRinger = true,
            isCustom = false
        )

        val MODE_WORKING = AssistantMode(
            id = "working",
            name = "Working Mode",
            emoji = "💼",
            description = "Deep work focus mode. Faltu interruptions silent aur calls par auto-reply.",
            autoReplySms = "Boss abhi kaam me busy hain, baad mein baat karenge.",
            autoRejectCalls = true,
            silenceRinger = true,
            isCustom = false
        )

        val MODE_DRIVING = AssistantMode(
            id = "driving",
            name = "Driving Mode",
            emoji = "🚗",
            description = "Safe hands-free driving mode. Caller announce hota hai aur dhyan road par rehta hai.",
            autoReplySms = "Boss abhi drive kar rahe hain, safely ruk kar call karenge.",
            autoRejectCalls = true,
            silenceRinger = false,
            isCustom = false
        )

        val MODE_SLEEPING = AssistantMode(
            id = "sleeping",
            name = "Sleeping Mode",
            emoji = "🌙",
            description = "Raat ka aaraam. DND aur disturbance-free environment.",
            autoReplySms = "Boss abhi so rahe hain, subah baat karenge. Zaroori ho to SMS karein.",
            autoRejectCalls = true,
            silenceRinger = true,
            isCustom = false
        )

        val MODE_MEETING = AssistantMode(
            id = "meeting",
            name = "Meeting Mode",
            emoji = "🔇",
            description = "Important meeting mode. Ringer strict silent rehta hai.",
            autoReplySms = "Boss abhi meeting me hain, disturb nahi kar sakte.",
            autoRejectCalls = true,
            silenceRinger = true,
            isCustom = false
        )

        val MODE_CLASS = AssistantMode(
            id = "class",
            name = "Class Mode",
            emoji = "📚",
            description = "Study & lecture mode. Phone silent aur concentration safe.",
            autoReplySms = "Boss abhi class / lecture attend kar rahe hain, baad mein reply karenge.",
            autoRejectCalls = true,
            silenceRinger = true,
            isCustom = false
        )

        val MODE_REST = AssistantMode(
            id = "rest",
            name = "Rest Mode",
            emoji = "🛋️",
            description = "Relaxation aur break mode. Peace of mind prioritize hota hai.",
            autoReplySms = "Boss abhi aaraam kar rahe hain, thodi der baad baat karenge.",
            autoRejectCalls = true,
            silenceRinger = true,
            isCustom = false
        )

        val MODE_GAMING = AssistantMode(
            id = "gaming",
            name = "Gaming Mode",
            emoji = "🎮",
            description = "Gaming & Esports mode. Match ke beech zero call interference.",
            autoReplySms = "Boss abhi gaming session me hain, match khatam hote hi call back karenge.",
            autoRejectCalls = true,
            silenceRinger = true,
            isCustom = false
        )

        val MODE_WATCHING = AssistantMode(
            id = "watching",
            name = "Watching Mode",
            emoji = "🎬",
            description = "Movie / Video entertainment mode. Screen aur sound bina disturbance ke.",
            autoReplySms = "Boss abhi movie/video dekh rahe hain, baad mein connect karenge.",
            autoRejectCalls = true,
            silenceRinger = true,
            isCustom = false
        )

        val MODE_BUSY = AssistantMode(
            id = "busy",
            name = "Busy Mode",
            emoji = "⛔",
            description = "Extreme priority work. Non-emergency calls instantly declined.",
            autoReplySms = "Boss abhi bohot busy hain, free hote hi call karenge.",
            autoRejectCalls = true,
            silenceRinger = true,
            isCustom = false
        )

        val MODE_DND = AssistantMode(
            id = "dnd",
            name = "Do Not Disturb",
            emoji = "🔕",
            description = "Total silence. Koi bhi sound ya disturbance allowed nahi.",
            autoReplySms = "Boss abhi DND mode par hain, kripya baad mein sampark karein.",
            autoRejectCalls = true,
            silenceRinger = true,
            isCustom = false
        )

        val MODE_GYM = AssistantMode(
            id = "gym",
            name = "Gym / Workout Mode",
            emoji = "💪",
            description = "Workout aur fitness mode. Upbeat energy aur voice timers.",
            autoReplySms = "Boss abhi workout session me hain, baad mein call back karenge.",
            autoRejectCalls = false,
            silenceRinger = false,
            isCustom = false
        )
    }

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val defaultModes = listOf(
        MODE_NORMAL,
        MODE_EATING,
        MODE_WORKING,
        MODE_DRIVING,
        MODE_SLEEPING,
        MODE_MEETING,
        MODE_CLASS,
        MODE_REST,
        MODE_GAMING,
        MODE_WATCHING,
        MODE_BUSY,
        MODE_DND,
        MODE_GYM
    )

    private val _customModes = MutableStateFlow<List<AssistantMode>>(emptyList())
    private val _availableModes = MutableStateFlow<List<AssistantMode>>(defaultModes)
    val availableModes: StateFlow<List<AssistantMode>> = _availableModes.asStateFlow()

    private val _activeMode = MutableStateFlow<AssistantMode>(MODE_NORMAL)
    val activeMode: StateFlow<AssistantMode> = _activeMode.asStateFlow()

    init {
        loadCustomModes()
        val savedModeId = prefs.getString(KEY_ACTIVE_MODE_ID, "normal") ?: "normal"
        val found = _availableModes.value.find { it.id == savedModeId } ?: MODE_NORMAL
        _activeMode.value = found
    }

    private fun loadCustomModes() {
        val jsonStr = prefs.getString(KEY_CUSTOM_MODES_JSON, null)
        val list = mutableListOf<AssistantMode>()
        if (!jsonStr.isNullOrBlank()) {
            try {
                val array = JSONArray(jsonStr)
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    list.add(
                        AssistantMode(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            emoji = obj.optString("emoji", "🎯"),
                            description = obj.optString("description", "Custom user mode"),
                            autoReplySms = obj.optString("autoReplySms", "Boss abhi busy hain, baad mein baat karenge."),
                            autoRejectCalls = obj.optBoolean("autoRejectCalls", false),
                            silenceRinger = obj.optBoolean("silenceRinger", false),
                            isCustom = true
                        )
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse custom modes: ${e.message}")
            }
        }
        _customModes.value = list
        _availableModes.value = defaultModes + list
    }

    private fun saveCustomModes() {
        try {
            val array = JSONArray()
            for (m in _customModes.value) {
                val obj = JSONObject().apply {
                    put("id", m.id)
                    put("name", m.name)
                    put("emoji", m.emoji)
                    put("description", m.description)
                    put("autoReplySms", m.autoReplySms)
                    put("autoRejectCalls", m.autoRejectCalls)
                    put("silenceRinger", m.silenceRinger)
                }
                array.put(obj)
            }
            prefs.edit().putString(KEY_CUSTOM_MODES_JSON, array.toString()).apply()
            _availableModes.value = defaultModes + _customModes.value
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save custom modes: ${e.message}")
        }
    }

    fun activateMode(modeId: String): Pair<AssistantMode, String> {
        val target = _availableModes.value.find { it.id.equals(modeId, ignoreCase = true) } ?: MODE_NORMAL
        _activeMode.value = target
        prefs.edit().putString(KEY_ACTIVE_MODE_ID, target.id).apply()

        // Apply audio settings safely (check DND policy access on API 24+ before changing ringer mode)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? android.app.NotificationManager
        val canModifyDnd = nm?.isNotificationPolicyAccessGranted == true
        if (target.silenceRinger && canModifyDnd) {
            try {
                audioManager?.ringerMode = AudioManager.RINGER_MODE_SILENT
            } catch (_: Exception) {}
        } else if (target.id == "normal" && canModifyDnd) {
            try {
                audioManager?.ringerMode = AudioManager.RINGER_MODE_NORMAL
            } catch (_: Exception) {}
        }

        securityLogger.log(
            severity = LogSeverity.INFO,
            category = LogCategory.ACTION_EXECUTION,
            title = "Mode Changed: ${target.name}",
            message = "Activated ${target.emoji} ${target.name}. Auto-reply: '${target.autoReplySms}'",
            isVerified = true
        )

        val spokenHindi = when (target.id) {
            "eating" -> "ईटिंग मोड चालू कर दिया है। बॉस, आप आराम से खाना खाइए, कॉल्स पर ऑटो-रिप्लाई सेट है।"
            "working" -> "वर्किंग मोड शुरू हो गया है। आपका फोकस बना रहेगा और कॉल्स पर ऑटो-रिप्लाई सक्रिय है।"
            "driving" -> "ड्राइविंग मोड चालू कर दिया है। कृपया ध्यान से गाड़ी चलाएं, कॉल मैं संभाल लूँगी।"
            "sleeping" -> "स्लीपिंग मोड चालू हो गया है। शुभ रात्रि! अनचाही सूचनाएं रोक दी गई हैं।"
            "meeting" -> "मीटिंग मोड चालू कर दिया है। फोन शांत मोड पर है।"
            "class" -> "क्लास मोड चालू है। पढ़ाई पर ध्यान दीजिए, फोन शांत कर दिया गया है।"
            "rest" -> "रेस्ट मोड चालू कर दिया है। आप आराम कीजिए, कॉल्स अपने आप संभाली जाएँगी।"
            "gaming" -> "गेमिंग मोड सक्रिय है। बिना किसी रुकावट के मैच खेलिए।"
            "watching" -> "वॉचिंग मोड चालू है। बिना किसी व्यवधान के मनोरंजन का आनंद लीजिए।"
            "busy" -> "बिज़ी मोड चालू कर दिया है। ज़रूरी सूचनाओं के अलावा सभी अलर्ट शांत हैं।"
            "dnd" -> "डू नॉट डिस्टर्ब मोड सक्रिय हो गया है। फोन पूरी तरह शांत है।"
            "gym" -> "जिम और वर्कआउट मोड चालू है। अपनी फिटनेस का ध्यान रखिए।"
            "normal" -> "सामान्य मोड में वापस आ गए हैं। सभी सुविधाएं सामान्य रूप से सक्रिय हैं।"
            else -> "${target.name} मोड आपके आदेश अनुसार चालू कर दिया गया है।"
        }

        return Pair(target, spokenHindi)
    }

    fun addCustomMode(
        name: String,
        emoji: String,
        description: String,
        autoReplySms: String,
        autoRejectCalls: Boolean,
        silenceRinger: Boolean
    ): AssistantMode {
        val cleanName = name.trim().ifBlank { "Custom Mode" }
        val id = "custom_" + System.currentTimeMillis()
        val newMode = AssistantMode(
            id = id,
            name = cleanName,
            emoji = emoji.ifBlank { "🎯" },
            description = description.ifBlank { "Custom user mode" },
            autoReplySms = autoReplySms.ifBlank { "Boss abhi busy hain, baad mein baat karenge." },
            autoRejectCalls = autoRejectCalls,
            silenceRinger = silenceRinger,
            isCustom = true
        )
        val updated = _customModes.value + newMode
        _customModes.value = updated
        saveCustomModes()
        return newMode
    }

    fun deleteCustomMode(modeId: String) {
        val updated = _customModes.value.filter { it.id != modeId }
        _customModes.value = updated
        saveCustomModes()
        if (_activeMode.value.id == modeId) {
            activateMode("normal")
        }
    }

    /**
     * Resolves voice command queries in Roman Hindi or Hindi to match a mode.
     */
    fun findModeByQuery(query: String): AssistantMode? {
        val lower = query.lowercase().trim()

        if (lower.contains("driving") || lower.contains("drive") || lower.contains("गाड़ी चला") || lower.contains("car chala")) {
            return MODE_DRIVING
        }
        if (lower.contains("eating") || lower.contains("khana kha") || lower.contains("खाना खा") || lower.contains("lunch") || lower.contains("dinner") || lower.contains("khana")) {
            return MODE_EATING
        }
        if (lower.contains("working") || lower.contains("work mode") || lower.contains("kaam kar") || lower.contains("काम कर") || lower.contains("office") || lower.contains("kaam me")) {
            return MODE_WORKING
        }
        if (lower.contains("meeting") || lower.contains("मीटिंग")) {
            return MODE_MEETING
        }
        if (lower.contains("sleeping") || lower.contains("sleep mode") || lower.contains("so raha") || lower.contains("सो रहा") || lower.contains("good night") || lower.contains("sona hai")) {
            return MODE_SLEEPING
        }
        if (lower.contains("class") || lower.contains("lecture") || lower.contains("study") || lower.contains("क्लास") || lower.contains("padhai")) {
            return MODE_CLASS
        }
        if (lower.contains("rest") || lower.contains("aaram") || lower.contains("aaraam") || lower.contains("रिलैक्स") || lower.contains("relax")) {
            return MODE_REST
        }
        if (lower.contains("gaming") || lower.contains("game") || lower.contains("गेमिंग") || lower.contains("khel raha")) {
            return MODE_GAMING
        }
        if (lower.contains("watching") || lower.contains("movie") || lower.contains("film") || lower.contains("video dekh")) {
            return MODE_WATCHING
        }
        if (lower.contains("busy") || lower.contains("व्यस्त") || lower.contains("bohot busy") || lower.contains("bheed")) {
            return MODE_BUSY
        }
        if (lower.contains("dnd") || lower.contains("do not disturb") || lower.contains("disturb mat") || lower.contains("शांत")) {
            return MODE_DND
        }
        if (lower.contains("gym") || lower.contains("workout") || lower.contains("जिम") || lower.contains("कसरत") || lower.contains("exercise")) {
            return MODE_GYM
        }
        if (lower.contains("normal") || lower.contains("default") || lower.contains("mode band") || lower.contains("mode off") || lower.contains("sab normal")) {
            return MODE_NORMAL
        }

        // Check custom modes
        for (cm in _customModes.value) {
            if (lower.contains(cm.name.lowercase())) {
                return cm
            }
        }

        return null
    }
}
