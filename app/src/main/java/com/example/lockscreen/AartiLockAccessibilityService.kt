package com.example.lockscreen

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Optional, user-enabled AccessibilityService to perform a bottom-to-top swipe gesture
 * on the lock screen ONLY when Voice Lock Automation is enabled and triggered by the user.
 *
 * Strictly complies with Android security:
 * - Never inspects window text/passwords (canRetrieveWindowContent="false")
 * - Never reads, stores, or enters PIN, pattern, password, or biometric data
 * - Never attempts to bypass or disable lock-screen security
 */
class AartiLockAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isServiceConnected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally no-op: does not read window content or private user input.
    }

    override fun onInterrupt() {
        // Nothing ongoing to interrupt
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        _isServiceConnected.value = false
        super.onDestroy()
    }

    /**
     * Dispatches a single upward swipe gesture to reveal Android's PIN/Pattern/Password keypad
     * when the lock screen is showing. Fails gracefully if unsupported by the OEM or Android API.
     */
    fun performLockScreenSwipeUp(onResult: ((Boolean) -> Unit)? = null): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            onResult?.invoke(false)
            return false
        }
        return try {
            val metrics = resources.displayMetrics
            val width = metrics.widthPixels.toFloat().coerceAtLeast(360f)
            val height = metrics.heightPixels.toFloat().coerceAtLeast(640f)

            val path = Path().apply {
                moveTo(width * 0.5f, height * 0.84f)
                lineTo(width * 0.5f, height * 0.24f)
            }
            val gesture = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0L, 280L))
                .build()

            dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        onResult?.invoke(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        onResult?.invoke(false)
                    }
                },
                null
            )
        } catch (_: Exception) {
            onResult?.invoke(false)
            false
        }
    }

    companion object {
        @Volatile
        private var instance: AartiLockAccessibilityService? = null

        private val _isServiceConnected = MutableStateFlow(false)
        val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

        fun dispatchSwipeUpIfAvailable(onResult: ((Boolean) -> Unit)? = null): Boolean {
            val svc = instance ?: run {
                onResult?.invoke(false)
                return false
            }
            return svc.performLockScreenSwipeUp(onResult)
        }
    }
}
