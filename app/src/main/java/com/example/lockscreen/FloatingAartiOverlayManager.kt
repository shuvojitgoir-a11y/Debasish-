package com.example.lockscreen

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Lightweight, privacy-safe WindowManager floating overlay pill shown only when
 * Display Over Other Apps (SYSTEM_ALERT_WINDOW) is granted and Aarti is actively
 * responding to a wake command outside the DG AI app (Home Screen / other apps).
 */
class FloatingAartiOverlayManager(
    private val context: Context,
    private val onDismissRequested: () -> Unit = {}
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private var rootView: LinearLayout? = null
    private var titleView: TextView? = null
    private var subtitleView: TextView? = null

    fun canShowOverlay(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                Settings.canDrawOverlays(context)
            } catch (_: Exception) {
                false
            }
        } else {
            true
        }
    }

    fun showOrUpdate(title: String, subtitle: String) {
        if (!canShowOverlay() || windowManager == null) return
        try {
            if (rootView == null) {
                createOverlayView()
                val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }
                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    y = dpToPx(44)
                }
                windowManager.addView(rootView, params)
            }
            titleView?.text = title
            subtitleView?.text = subtitle
            subtitleView?.visibility = if (subtitle.isBlank()) View.GONE else View.VISIBLE
        } catch (_: Exception) {
            hide()
        }
    }

    fun hide() {
        val view = rootView ?: return
        try {
            windowManager?.removeViewImmediate(view)
        } catch (_: Exception) {
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {}
        } finally {
            rootView = null
            titleView = null
            subtitleView = null
        }
    }

    private fun createOverlayView() {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpToPx(16), dpToPx(12), dpToPx(14), dpToPx(12))
            val margin = dpToPx(14)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(margin, 0, margin, 0)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(22).toFloat()
                setColor(Color.parseColor("#EE100926"))
                setStroke(dpToPx(2), Color.parseColor("#FF00E5FF"))
            }
            elevation = dpToPx(10).toFloat()
        }

        val dot = View(context).apply {
            val size = dpToPx(10)
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginEnd = dpToPx(10)
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FF00E676"))
            }
        }

        val textColumn = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val tView = TextView(context).apply {
            setTextColor(Color.parseColor("#FF00E5FF"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }

        val sView = TextView(context).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
        }

        val closeBtn = TextView(context).apply {
            text = "बंद"
            setTextColor(Color.parseColor("#FFFF7597"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(dpToPx(10), dpToPx(6), dpToPx(4), dpToPx(6))
            setOnClickListener {
                hide()
                onDismissRequested()
            }
        }

        textColumn.addView(tView)
        textColumn.addView(sView)
        container.addView(dot)
        container.addView(textColumn)
        container.addView(closeBtn)

        rootView = container
        titleView = tView
        subtitleView = sView
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }
}
