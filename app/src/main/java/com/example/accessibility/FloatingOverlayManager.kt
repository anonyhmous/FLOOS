package com.example.accessibility

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.example.model.BotRuntimeState
import com.example.model.BotStatus
import com.example.parser.ArabicNumberParser

/**
 * Draggable TYPE_ACCESSIBILITY_OVERLAY floating control widget.
 * Keeps the screen awake (FLAG_KEEP_SCREEN_ON) while the bot is running
 * and exposes an instant emergency stop button.
 */
class FloatingOverlayManager(
    private val context: Context,
    private val onToggleRun: () -> Unit,
    private val onEmergencyStop: () -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var rootView: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var statusView: TextView? = null
    private var cashView: TextView? = null
    private var toggleBtn: TextView? = null

    fun showOrUpdate(state: BotRuntimeState) {
        mainHandler.post {
            if (!Settings.canDrawOverlays(context)) {
                // Accessibility overlay type works even without SYSTEM_ALERT_WINDOW on API 22+,
                // but we still create safely with try/catch.
            }
            if (rootView == null) {
                createOverlayView(state)
            } else {
                updateOverlayView(state)
            }
        }
    }

    fun hide() {
        mainHandler.post {
            rootView?.let { view ->
                runCatching { windowManager.removeViewImmediate(view) }
            }
            rootView = null
            layoutParams = null
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createOverlayView(state: BotRuntimeState) {
        val density = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(10), dp(7), dp(10), dp(7))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EA0C162A"))
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), Color.parseColor("#FFE5B842"))
            }
        }

        val playPause = TextView(context).apply {
            text = if (state.isRunning) "⏸" else "▶"
            textSize = 15f
            setTextColor(Color.parseColor("#0A1324"))
            gravity = Gravity.CENTER
            setPadding(dp(9), dp(4), dp(9), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FFE5B842"))
                cornerRadius = dp(12).toFloat()
            }
            setOnClickListener { onToggleRun() }
        }

        val stopBtn = TextView(context).apply {
            text = "⏹"
            textSize = 15f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(9), dp(4), dp(9), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FFDC2626"))
                cornerRadius = dp(12).toFloat()
            }
            setOnClickListener { onEmergencyStop() }
        }

        val infoCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), 0, dp(8), 0)
        }

        val cashTv = TextView(context).apply {
            text = ArabicNumberParser.formatCompactArabic(state.currentCash)
            textSize = 12f
            setTextColor(Color.parseColor("#FFF5CE5E"))
        }

        val statusTv = TextView(context).apply {
            text = state.status.arabicLabel
            textSize = 10f
            setTextColor(Color.parseColor("#FFCBD5E1"))
            maxLines = 1
        }

        infoCol.addView(cashTv)
        infoCol.addView(statusTv)

        container.addView(playPause)
        container.addView(infoCol)
        container.addView(stopBtn)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            buildFlags(state.isRunning),
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(90)
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    runCatching { windowManager.updateViewLayout(container, params) }
                    true
                }
                else -> false
            }
        }

        val added = runCatching { windowManager.addView(container, params) }.isSuccess
        if (added) {
            rootView = container
            layoutParams = params
            cashView = cashTv
            statusView = statusTv
            toggleBtn = playPause
        }
    }

    private fun updateOverlayView(state: BotRuntimeState) {
        val view = rootView ?: return
        val params = layoutParams ?: return
        cashView?.text = ArabicNumberParser.formatCompactArabic(state.currentCash)
        val shortMsg = if (state.status == BotStatus.DRY_RUN) {
            "محاكاة • ${state.lastActionSummary.take(18)}"
        } else {
            "${state.status.arabicLabel} • ${state.lastActionSummary.take(18)}"
        }
        statusView?.text = shortMsg
        toggleBtn?.text = if (state.isRunning) "⏸" else "▶"
        params.flags = buildFlags(state.isRunning)
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    private fun buildFlags(keepScreenOn: Boolean): Int {
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        if (keepScreenOn) {
            flags = flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        }
        return flags
    }
}
