package com.example.lockscreen

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.ApiKeyStorage
import com.example.data.SmartLockWallpaperStorage

/**
 * Attempts to restore Aarti Always Listening safely after device reboot or app update.
 * On Android 14+ (API 34+), if the OS blocks starting a FOREGROUND_SERVICE_MICROPHONE directly
 * from BOOT_COMPLETED, posts an actionable one-tap resume notification without crashing.
 */
class AartiBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val apiStorage = ApiKeyStorage(context)
        val wallpaperConfig = SmartLockWallpaperStorage(context).loadConfig()
        val shouldRestore = apiStorage.isAlwaysListeningEnabled() ||
            (wallpaperConfig.voiceLockAutomationEnabled && wallpaperConfig.wakeScreenByVoiceEnabled)
        if (!shouldRestore) return

        val started = AartiVoiceWakeService.syncServiceState(context)
        if (!started) {
            showResumeNotification(context)
        }
    }

    private fun showResumeNotification(context: Context) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val ch = NotificationChannel(
                    RESUME_CHANNEL_ID,
                    "Aarti Listener Resume",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
                nm.createNotificationChannel(ch)
            }
            val openIntent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(AartiVoiceWakeService.EXTRA_POST_UNLOCK_OPEN_DGAI, true)
            }
            val pi = PendingIntent.getActivity(
                context,
                4049,
                openIntent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notif = NotificationCompat.Builder(context, RESUME_CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("DG AI • आरती को फिर से शुरू करें")
                .setContentText("फ़ोन रीस्टार्ट हुआ है — Hey Aarti Always Listening चालू करने के लिए टैप करें।")
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            nm.notify(4049, notif)
        } catch (_: Exception) {}
    }

    companion object {
        private const val RESUME_CHANNEL_ID = "dg_ai_boot_resume_channel"
    }
}
