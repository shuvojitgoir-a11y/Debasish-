package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.BuildConfig

class ApiKeyStorage(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("dg_ai_config", Context.MODE_PRIVATE)

    fun getApiKey(): String {
        val userKey = prefs.getString("custom_gemini_api_key", "")?.trim().orEmpty()
        if (userKey.isNotBlank()) {
            return userKey
        }
        val buildKey = BuildConfig.GEMINI_API_KEY.trim()
        if (buildKey.isNotBlank() && buildKey != "MY_GEMINI_API_KEY") {
            return buildKey
        }
        return ""
    }

    fun saveCustomApiKey(key: String) {
        prefs.edit().putString("custom_gemini_api_key", key.trim()).apply()
    }

    fun clearCustomApiKey() {
        prefs.edit().remove("custom_gemini_api_key").apply()
    }

    fun isConfigured(): Boolean {
        return getApiKey().isNotBlank()
    }

    fun isAssistantEnabled(): Boolean {
        return prefs.getBoolean("assistant_enabled", true)
    }

    fun setAssistantEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("assistant_enabled", enabled).apply()
    }

    fun isLockScreenEnabled(): Boolean {
        return prefs.getBoolean("lockscreen_enabled", false)
    }

    fun setLockScreenEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("lockscreen_enabled", enabled).apply()
    }

    fun isOwnerDirectAccess(): Boolean {
        return prefs.getBoolean("owner_direct_access", false)
    }

    fun setOwnerDirectAccess(enabled: Boolean) {
        prefs.edit().putBoolean("owner_direct_access", enabled).apply()
    }

    fun isOwnerVoiceConsentAccepted(): Boolean {
        return prefs.getBoolean("owner_voice_consent", true)
    }

    fun setOwnerVoiceConsentAccepted(accepted: Boolean) {
        prefs.edit().putBoolean("owner_voice_consent", accepted).apply()
    }

    // Voice Tuning & Hindi Persona Preferences
    fun getPreferredVoiceId(): String {
        val stored = prefs.getString("preferred_voice_id", com.example.controller.AartiVoiceManager.ID_FEMALE_AARTI)
        return com.example.controller.AartiVoiceManager.normalizeVoiceId(stored)
    }

    fun setPreferredVoiceId(voiceId: String) {
        prefs.edit().putString(
            "preferred_voice_id",
            com.example.controller.AartiVoiceManager.normalizeVoiceId(voiceId)
        ).apply()
    }

    fun getVoicePitch(): Float {
        return prefs.getFloat("tts_pitch", 1.03f).coerceIn(0.75f, 1.25f)
    }

    fun setVoicePitch(pitch: Float) {
        prefs.edit().putFloat("tts_pitch", pitch.coerceIn(0.75f, 1.25f)).apply()
    }

    fun getVoiceSpeed(): Float {
        return prefs.getFloat("tts_speed", 0.94f).coerceIn(0.75f, 1.25f)
    }

    fun setVoiceSpeed(speed: Float) {
        prefs.edit().putFloat("tts_speed", speed.coerceIn(0.75f, 1.25f)).apply()
    }

    fun getVoiceVolume(): Float {
        return prefs.getFloat("tts_volume", 1.0f).coerceIn(0f, 1f)
    }

    fun setVoiceVolume(volume: Float) {
        prefs.edit().putFloat("tts_volume", volume.coerceIn(0f, 1f)).apply()
    }

    fun getVoiceLanguageMode(): String {
        return prefs.getString("tts_language_mode", "HINDI") ?: "HINDI"
    }

    fun setVoiceLanguageMode(modeId: String) {
        prefs.edit().putString("tts_language_mode", modeId).apply()
    }

    fun getVoiceEmotionId(): String {
        return prefs.getString("tts_emotion_id", com.example.controller.VoiceEmotion.CARING.id)
            ?: com.example.controller.VoiceEmotion.CARING.id
    }

    fun setVoiceEmotionId(emotionId: String) {
        prefs.edit().putString(
            "tts_emotion_id",
            com.example.controller.VoiceEmotion.fromId(emotionId).id
        ).apply()
    }

    fun isOnlineNeuralVoicePreferred(): Boolean {
        return prefs.getBoolean("online_neural_voice_preferred", true)
    }

    fun setOnlineNeuralVoicePreferred(enabled: Boolean) {
        prefs.edit().putBoolean("online_neural_voice_preferred", enabled).apply()
    }

    fun isLabModeEnabled(): Boolean {
        return prefs.getBoolean("voice_lab_mode_strict_lock", false)
    }

    fun setLabModeEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("voice_lab_mode_strict_lock", enabled).apply()
    }

    fun getVoiceSynthesisModeId(): String {
        return prefs.getString("voice_synthesis_mode_id", "NATURAL_AI") ?: "NATURAL_AI"
    }

    fun setVoiceSynthesisModeId(modeId: String) {
        prefs.edit().putString("voice_synthesis_mode_id", modeId).apply()
    }

    // Always-Listening ("Hey Aarti") Mode Persistence
    fun isAlwaysListeningEnabled(): Boolean {
        return prefs.getBoolean("always_listening_enabled", false)
    }

    fun setAlwaysListeningEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("always_listening_enabled", enabled).apply()
    }

    fun getSelectedWakeWordId(): String {
        return prefs.getString("selected_wake_word_id", "hey_aarti") ?: "hey_aarti"
    }

    fun setSelectedWakeWordId(wakeWordId: String) {
        prefs.edit().putString("selected_wake_word_id", wakeWordId).apply()
    }

    fun isAlwaysListenPauseOnBatterySaver(): Boolean {
        return prefs.getBoolean("always_listen_pause_battery_saver", true)
    }

    fun setAlwaysListenPauseOnBatterySaver(pause: Boolean) {
        prefs.edit().putBoolean("always_listen_pause_battery_saver", pause).apply()
    }

    fun isAlwaysListeningHindiOnly(): Boolean {
        return prefs.getBoolean("always_listen_hindi_only", true)
    }

    fun setAlwaysListeningHindiOnly(hindiOnly: Boolean) {
        prefs.edit().putBoolean("always_listen_hindi_only", hindiOnly).apply()
    }

    // App Lock & Salted SHA-256 PIN Fallback Persistence
    fun isAppLockEnabled(): Boolean {
        return prefs.getBoolean("app_biometric_lock_enabled", false)
    }

    fun setAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("app_biometric_lock_enabled", enabled).apply()
    }

    fun hasAppPin(): Boolean {
        return !prefs.getString("app_pin_hash", null).isNullOrBlank() &&
            !prefs.getString("app_pin_salt", null).isNullOrBlank()
    }

    fun setAppPin(pin: String): Boolean {
        val clean = pin.trim()
        if (clean.length < 4 || !clean.all { it.isDigit() }) return false
        val saltBytes = ByteArray(16).also { java.security.SecureRandom().nextBytes(it) }
        val saltHex = saltBytes.joinToString("") { "%02x".format(it) }
        val hashHex = sha256Hex("$saltHex:$clean")
        prefs.edit()
            .putString("app_pin_salt", saltHex)
            .putString("app_pin_hash", hashHex)
            .apply()
        return true
    }

    fun verifyAppPin(pin: String): Boolean {
        val clean = pin.trim()
        val saltHex = prefs.getString("app_pin_salt", null) ?: return false
        val expectedHash = prefs.getString("app_pin_hash", null) ?: return false
        val actualHash = sha256Hex("$saltHex:$clean")
        return java.security.MessageDigest.isEqual(
            expectedHash.toByteArray(Charsets.UTF_8),
            actualHash.toByteArray(Charsets.UTF_8)
        )
    }

    fun clearAppPin() {
        prefs.edit()
            .remove("app_pin_salt")
            .remove("app_pin_hash")
            .apply()
    }

    private fun sha256Hex(input: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val OWNER_UID = "boss_owner"
        const val OWNER_EMAIL = "shuvojitgoir@gmail.com"
        const val OWNER_ADMIN_EMAIL = "boss.dgai.admin@gmail.com"

        fun isOwnerEmail(email: String?): Boolean {
            val normalized = email?.trim()?.lowercase().orEmpty()
            return normalized == OWNER_EMAIL || normalized == OWNER_ADMIN_EMAIL
        }
    }
}
