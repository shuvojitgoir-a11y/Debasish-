package com.example.controller

import android.content.Context
import android.os.BatteryManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar

class ProactiveEngine(
    private val context: Context,
    private val securityLogger: SecurityLogger,
    private val phoneGuardManager: PhoneGuardManager
) {

    private val prefs = context.getSharedPreferences("dg_proactive_prefs", Context.MODE_PRIVATE)

    private val _isProactiveEnabled = MutableStateFlow(prefs.getBoolean("proactive_enabled", true))
    val isProactiveEnabled: StateFlow<Boolean> = _isProactiveEnabled.asStateFlow()

    private val _latestInsight = MutableStateFlow(
        "DG Proactive Engine active: Phone Guard enabled and system sandbox healthy."
    )
    val latestInsight: StateFlow<String> = _latestInsight.asStateFlow()

    private var proactiveLoopJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile
    private var lastLoggedInsight: String? = null
    @Volatile
    private var isShutdown = false

    init {
        if (_isProactiveEnabled.value) {
            startLoop()
        }
    }

    fun setProactiveEnabled(enabled: Boolean) {
        _isProactiveEnabled.value = enabled
        prefs.edit().putBoolean("proactive_enabled", enabled).apply()
        if (enabled) {
            startLoop()
            val msg = "Proactive Mode enabled. Continuous context monitoring active."
            _latestInsight.value = msg
            securityLogger.log(
                severity = LogSeverity.INFO,
                category = LogCategory.PROACTIVE,
                title = "Proactive Mode Enabled",
                message = msg,
                isVerified = true
            )
        } else {
            stopLoop()
            val msg = "Proactive Mode paused."
            _latestInsight.value = msg
            securityLogger.log(
                severity = LogSeverity.INFO,
                category = LogCategory.PROACTIVE,
                title = "Proactive Mode Disabled",
                message = msg,
                isVerified = true
            )
        }
    }

    private fun startLoop() {
        stopLoop()
        if (isShutdown) return
        proactiveLoopJob = scope.launch {
            while (isActive && !isShutdown) {
                delay(60000L) // every 1 min
                evaluateContext()
            }
        }
    }

    private fun stopLoop() {
        proactiveLoopJob?.cancel()
        proactiveLoopJob = null
    }

    private fun evaluateContext() {
        if (!_isProactiveEnabled.value) return

        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val guardActive = phoneGuardManager.isGuardEnabled.value
        val batteryPct = getBatteryPercentage()

        val insight = when {
            batteryPct in 1..20 -> "बैटरी कम है ($batteryPct%)। चार्जर कनेक्ट करने की सलाह दी जाती है।"
            !guardActive -> "चेतावनी: फोन गार्ड बंद है। अधिकतम सुरक्षा के लिए इसे चालू करें।"
            hour in 6..11 -> "सुप्रभात! DG AI Assistant और Phone Guard तैयार हैं। आज क्या बनाना है?"
            hour in 12..17 -> "नमस्ते! सिस्टम सुरक्षित है। वॉइस या वीडियो स्टूडियो शुरू करने के लिए बोलें।"
            hour in 18..22 -> "शुभ संध्या! आपका फोन सुरक्षित है और सभी शील्ड सक्रिय हैं।"
            else -> "रात्रि मोड: फोन गार्ड शांत पहरेदारी कर रहा है।"
        }

        _latestInsight.value = insight
        if (insight != lastLoggedInsight) {
            lastLoggedInsight = insight
            securityLogger.log(
                severity = LogSeverity.INFO,
                category = LogCategory.PROACTIVE,
                title = "Proactive Context Check",
                message = "$insight (Battery: $batteryPct%, Guard: ${if (guardActive) "ON" else "OFF"})",
                isVerified = true
            )
        }
    }

    internal fun runContextCheckForTest() {
        evaluateContext()
    }

    internal fun isLoopRunningForTest(): Boolean = proactiveLoopJob?.isActive == true

    private fun getBatteryPercentage(): Int {
        return try {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: 85
        } catch (_: Exception) {
            85
        }
    }

    fun getManualInsight(): String {
        evaluateContext()
        return _latestInsight.value
    }

    fun shutdown() {
        isShutdown = true
        stopLoop()
        scope.cancel()
    }
}
