package com.example.controller

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogSeverity {
    INFO,
    SUCCESS,
    WARNING,
    DANGER
}

enum class LogCategory {
    PERMISSION,
    ACTION_EXECUTION,
    VERIFICATION,
    PHONE_GUARD,
    INTENT,
    PROACTIVE,
    SYSTEM
}

data class SecurityLogEntry(
    val id: String = System.currentTimeMillis().toString() + "_" + (100..999).random(),
    val timestamp: Long = System.currentTimeMillis(),
    val severity: LogSeverity,
    val category: LogCategory,
    val title: String,
    val message: String,
    val actionTarget: String? = null,
    val isVerified: Boolean = false
) {
    val formattedTime: String
        get() {
            val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
            return sdf.format(Date(timestamp))
        }

    val formattedDate: String
        get() {
            val sdf = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
            return sdf.format(Date(timestamp))
        }
}
