package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class JournalEntryItem(
    val id: Long,
    val title: String,
    val content: String,
    val moodTag: String,
    val timestamp: Long
)

data class MemoryItem(
    val id: Long,
    val note: String,
    val category: String,
    val timestamp: Long
)

data class ChatHistoryItem(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val moodTitle: String,
    val timestamp: Long
)

class PersonalSpaceStorage(context: Context) {
    private val prefs = context.getSharedPreferences("dg_ai_personal_space", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_ACTIVE_MOOD = "active_mood_id"
        private const val KEY_JOURNAL = "journal_entries_json"
        private const val KEY_MEMORIES = "memories_json"
        private const val KEY_CHAT = "chat_history_json"
        private const val KEY_GLOBAL_CONTEXT = "global_user_context_json"
        private const val KEY_SMART_TASKS = "smart_life_tasks_json"
        private const val KEY_COMPLETED_TOPICS = "completed_academy_topics_json"
    }

    fun getSavedMoodId(): String = prefs.getString(KEY_ACTIVE_MOOD, "happy") ?: "happy"

    fun saveMoodId(id: String) {
        prefs.edit().putString(KEY_ACTIVE_MOOD, id).apply()
    }

    fun loadGlobalContext(): GlobalUserContext {
        val raw = prefs.getString(KEY_GLOBAL_CONTEXT, null) ?: return GlobalUserContext()
        return try {
            val o = JSONObject(raw)
            GlobalUserContext(
                country = o.optString("country", "Global / International"),
                preferredLanguage = o.optString("preferredLanguage", "English"),
                knowledgeLevel = o.optString("knowledgeLevel", "Beginner"),
                ageGroup = o.optString("ageGroup", "Adult / Professional"),
                learningGoal = o.optString("learningGoal", "Learn practical skills & grow independently"),
                memoryEnabled = o.optBoolean("memoryEnabled", true)
            )
        } catch (_: Exception) {
            GlobalUserContext()
        }
    }

    fun saveGlobalContext(ctx: GlobalUserContext) {
        val json = JSONObject().apply {
            put("country", ctx.country)
            put("preferredLanguage", ctx.preferredLanguage)
            put("knowledgeLevel", ctx.knowledgeLevel)
            put("ageGroup", ctx.ageGroup)
            put("learningGoal", ctx.learningGoal)
            put("memoryEnabled", ctx.memoryEnabled)
        }
        prefs.edit().putString(KEY_GLOBAL_CONTEXT, json.toString()).apply()
    }

    fun loadSmartTasks(): List<SmartTaskItem> {
        val raw = prefs.getString(KEY_SMART_TASKS, null)
        if (raw.isNullOrBlank()) {
            return listOf(
                SmartTaskItem(1L, "Practice 15 min in Universal Language Academy", "Learning", "09:00 AM", false),
                SmartTaskItem(2L, "Review today's Skill Department safety & steps", "Skill", "05:30 PM", false)
            )
        }
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                SmartTaskItem(
                    id = o.optLong("id", idx.toLong()),
                    title = o.optString("title", ""),
                    category = o.optString("category", "General"),
                    timeLabel = o.optString("timeLabel", "Today"),
                    isCompleted = o.optBoolean("isCompleted", false),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveSmartTasks(items: List<SmartTaskItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("category", item.category)
                put("timeLabel", item.timeLabel)
                put("isCompleted", item.isCompleted)
                put("createdAt", item.createdAt)
            })
        }
        prefs.edit().putString(KEY_SMART_TASKS, arr.toString()).apply()
    }

    fun loadCompletedLearningKeys(): Set<String> {
        val raw = prefs.getString(KEY_COMPLETED_TOPICS, null) ?: return emptySet()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }.toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun saveCompletedLearningKeys(keys: Set<String>) {
        val arr = JSONArray()
        keys.forEach { arr.put(it) }
        prefs.edit().putString(KEY_COMPLETED_TOPICS, arr.toString()).apply()
    }

    fun loadJournalEntries(): List<JournalEntryItem> {
        val raw = prefs.getString(KEY_JOURNAL, null)
        if (raw.isNullOrBlank()) {
            return listOf(
                JournalEntryItem(
                    id = 1L,
                    title = "Welcome to DG AI Journal",
                    content = "Aaj Aarti India ke saath naye purple-pink fantasy look me din ki shuruat hui.",
                    moodTag = "HAPPY 😊",
                    timestamp = System.currentTimeMillis()
                )
            )
        }
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                JournalEntryItem(
                    id = o.optLong("id", idx.toLong()),
                    title = o.optString("title", "Journal Note"),
                    content = o.optString("content", ""),
                    moodTag = o.optString("moodTag", "HAPPY 😊"),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveJournalEntries(items: List<JournalEntryItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("content", item.content)
                put("moodTag", item.moodTag)
                put("timestamp", item.timestamp)
            })
        }
        prefs.edit().putString(KEY_JOURNAL, arr.toString()).apply()
    }

    fun loadMemories(): List<MemoryItem> {
        val raw = prefs.getString(KEY_MEMORIES, null)
        if (raw.isNullOrBlank()) {
            return listOf(
                MemoryItem(
                    id = 1L,
                    note = "DG AI • Aarti personalizes guidance based on the preferences you approve.",
                    category = "Preference",
                    timestamp = System.currentTimeMillis()
                ),
                MemoryItem(
                    id = 2L,
                    note = "Aarti India speaks in a soft, caring voice adapted to your chosen language.",
                    category = "Preference",
                    timestamp = System.currentTimeMillis()
                )
            )
        }
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                MemoryItem(
                    id = o.optLong("id", idx.toLong()),
                    note = o.optString("note", ""),
                    category = o.optString("category", "General"),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveMemories(items: List<MemoryItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("note", item.note)
                put("category", item.category)
                put("timestamp", item.timestamp)
            })
        }
        prefs.edit().putString(KEY_MEMORIES, arr.toString()).apply()
    }

    fun loadChatHistory(): List<ChatHistoryItem> {
        val raw = prefs.getString(KEY_CHAT, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                ChatHistoryItem(
                    id = o.optLong("id", idx.toLong()),
                    isUser = o.optBoolean("isUser", true),
                    text = o.optString("text", ""),
                    moodTitle = o.optString("moodTitle", "HAPPY MODE"),
                    timestamp = o.optLong("timestamp", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveChatHistory(items: List<ChatHistoryItem>) {
        val arr = JSONArray()
        items.takeLast(60).forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("isUser", item.isUser)
                put("text", item.text)
                put("moodTitle", item.moodTitle)
                put("timestamp", item.timestamp)
            })
        }
        prefs.edit().putString(KEY_CHAT, arr.toString()).apply()
    }
}
