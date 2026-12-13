package com.example.util

import android.app.Notification
import android.content.Intent
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

class AartiNotificationListenerService : NotificationListenerService() {

    companion object {
        private const val TAG = "AartiNotifListener"
        const val ACTION_NEW_MESSAGE = "com.example.ACTION_AARTI_NEW_MESSAGE"
        const val EXTRA_APP_NAME = "extra_app_name"
        const val EXTRA_SENDER_NAME = "extra_sender_name"
        const val EXTRA_MESSAGE_TEXT = "extra_message_text"
        internal const val DEDUPE_WINDOW_MS = 15_000L
        private const val MAX_CACHE_ENTRIES = 40

        private val recentNotifications = object : LinkedHashMap<String, Long>(MAX_CACHE_ENTRIES + 4, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean {
                return size > MAX_CACHE_ENTRIES
            }
        }

        internal fun shouldEmitNotification(key: String, nowMs: Long = SystemClock.elapsedRealtime()): Boolean {
            val normalized = key.trim().lowercase()
            if (normalized.isBlank()) return false
            synchronized(recentNotifications) {
                val previousMs = recentNotifications[normalized]
                if (previousMs != null && (nowMs - previousMs) in 0L until DEDUPE_WINDOW_MS) {
                    return false
                }
                recentNotifications[normalized] = nowMs
                return true
            }
        }

        internal fun clearDedupeCacheForTest() {
            synchronized(recentNotifications) {
                recentNotifications.clear()
            }
        }

        private val SUPPORTED_PACKAGES = mapOf(
            "com.whatsapp" to "WhatsApp",
            "com.instagram.android" to "Instagram",
            "com.facebook.katana" to "Facebook",
            "com.facebook.orca" to "Messenger",
            "com.google.android.apps.messaging" to "Messages (SMS)",
            "com.google.android.youtube" to "YouTube",
            "org.telegram.messenger" to "Telegram"
        )
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return

        val notification = sbn.notification ?: return
        val flags = notification.flags
        if ((flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
            (flags and Notification.FLAG_GROUP_SUMMARY) != 0
        ) {
            return
        }

        val pkg = sbn.packageName ?: return
        val appName = SUPPORTED_PACKAGES[pkg] ?: return // Only supported communication/social apps

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim() ?: ""
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim() ?: ""

        // Ignore empty or system status notifications
        if (title.isBlank() || text.isBlank() || text.contains("new messages", ignoreCase = true)) {
            return
        }

        val dedupeKey = "$pkg|$title|$text"
        if (!shouldEmitNotification(dedupeKey)) {
            Log.d(TAG, "Suppressed repeated notification from $appName by $title")
            return
        }

        Log.d(TAG, "Notification detected from $appName by $title: $text")

        // Broadcast to Aarti Assistant so she can announce and read
        val broadcastIntent = Intent(ACTION_NEW_MESSAGE).apply {
            putExtra(EXTRA_APP_NAME, appName)
            putExtra(EXTRA_SENDER_NAME, title)
            putExtra(EXTRA_MESSAGE_TEXT, text)
            setPackage(packageName)
        }
        sendBroadcast(broadcastIntent)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
    }
}
