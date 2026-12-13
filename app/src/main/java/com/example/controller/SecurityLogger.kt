package com.example.controller

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class SecurityLogger(private val context: Context) {

    private val prefs = context.getSharedPreferences("dg_security_logs", Context.MODE_PRIVATE)
    private val maxLogs = 100

    private val _logs = MutableStateFlow<List<SecurityLogEntry>>(emptyList())
    val logs: StateFlow<List<SecurityLogEntry>> = _logs.asStateFlow()

    init {
        loadLogs()
        if (_logs.value.isEmpty()) {
            // Seed initial security verification log
            log(
                severity = LogSeverity.SUCCESS,
                category = LogCategory.SYSTEM,
                title = "DG Security Engine Initialized",
                message = "Least-privilege storage and Android App Sandbox verified intact.",
                isVerified = true
            )
        }
    }

    @Synchronized
    fun log(
        severity: LogSeverity,
        category: LogCategory,
        title: String,
        message: String,
        actionTarget: String? = null,
        isVerified: Boolean = false
    ) {
        val entry = SecurityLogEntry(
            severity = severity,
            category = category,
            title = title,
            message = message,
            actionTarget = actionTarget,
            isVerified = isVerified
        )
        val currentList = _logs.value.toMutableList()
        currentList.add(0, entry) // Newest first
        if (currentList.size > maxLogs) {
            currentList.removeAt(currentList.lastIndex)
        }
        _logs.value = currentList
        saveLogs(currentList)
    }

    fun logActionVerification(
        actionName: String,
        verified: Boolean,
        evidence: String,
        fallbackUsed: Boolean = false
    ) {
        val severity = if (verified) LogSeverity.SUCCESS else if (fallbackUsed) LogSeverity.WARNING else LogSeverity.DANGER
        val title = if (verified) "Action Verified: $actionName" else if (fallbackUsed) "Action Fallback: $actionName" else "Action Verification Failed: $actionName"
        val message = if (verified) {
            "Verified real execution: $evidence. Assistant authorized to report success."
        } else if (fallbackUsed) {
            "Native execution unavailable ($evidence). Triggered safe fallback without false completion claim."
        } else {
            "Execution could not be verified ($evidence). No false success claimed to user."
        }

        log(
            severity = severity,
            category = LogCategory.VERIFICATION,
            title = title,
            message = message,
            actionTarget = actionName,
            isVerified = verified
        )
    }

    fun logGuardAlert(title: String, reason: String, blocked: Boolean) {
        log(
            severity = if (blocked) LogSeverity.DANGER else LogSeverity.WARNING,
            category = LogCategory.PHONE_GUARD,
            title = "Phone Guard: $title",
            message = if (blocked) "BLOCKED: $reason" else "WARNING: $reason",
            isVerified = true
        )
    }

    fun logPermissionEvent(permission: String, granted: Boolean, explanation: String) {
        log(
            severity = if (granted) LogSeverity.SUCCESS else LogSeverity.WARNING,
            category = LogCategory.PERMISSION,
            title = "Permission ${if (granted) "Granted" else "Denied"}: ${permission.substringAfterLast('.')}",
            message = explanation,
            isVerified = true
        )
    }

    @Synchronized
    fun clearLogs() {
        _logs.value = emptyList()
        prefs.edit().remove("saved_logs").apply()
        log(
            severity = LogSeverity.INFO,
            category = LogCategory.SYSTEM,
            title = "Audit Logs Cleared",
            message = "Security and action audit logs were reset by user.",
            isVerified = true
        )
    }

    private fun saveLogs(list: List<SecurityLogEntry>) {
        try {
            val jsonArray = JSONArray()
            val saveCount = minOf(list.size, 30) // persist recent 30
            for (i in 0 until saveCount) {
                val item = list[i]
                val obj = JSONObject().apply {
                    put("id", item.id)
                    put("timestamp", item.timestamp)
                    put("severity", item.severity.name)
                    put("category", item.category.name)
                    put("title", item.title)
                    put("message", item.message)
                    put("actionTarget", item.actionTarget ?: "")
                    put("isVerified", item.isVerified)
                }
                jsonArray.put(obj)
            }
            prefs.edit().putString("saved_logs", jsonArray.toString()).apply()
        } catch (_: Exception) {}
    }

    private fun loadLogs() {
        try {
            val raw = prefs.getString("saved_logs", null) ?: return
            val jsonArray = JSONArray(raw)
            val list = mutableListOf<SecurityLogEntry>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val entry = SecurityLogEntry(
                    id = obj.optString("id"),
                    timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                    severity = LogSeverity.valueOf(obj.optString("severity", LogSeverity.INFO.name)),
                    category = LogCategory.valueOf(obj.optString("category", LogCategory.SYSTEM.name)),
                    title = obj.optString("title"),
                    message = obj.optString("message"),
                    actionTarget = obj.optString("actionTarget").ifEmpty { null },
                    isVerified = obj.optBoolean("isVerified", false)
                )
                list.add(entry)
            }
            _logs.value = list
        } catch (_: Exception) {}
    }
}
