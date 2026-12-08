package com.example.autoquiz

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs

class QuizOverlayManager(
    private val context: Context,
    private val optionCoords: MutableMap<String, Pair<Float, Float>>,
    private val onToggleAuto: () -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var statusBarView: View? = null
    private lateinit var statusTextView: TextView
    private lateinit var toggleButtonView: TextView

    private val markerViews = mutableMapOf<String, View>()
    private var isShowing = false

    private val overlayType: Int
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    fun show(defaultPositions: Map<String, Pair<Float, Float>>) {
        if (isShowing) return
        isShowing = true

        createStatusBar()

        listOf("A", "B", "C", "D").forEach { label ->
            val pos = optionCoords[label] ?: defaultPositions[label] ?: Pair(500f, 1200f)
            optionCoords[label] = pos
            createDraggableMarker(label, pos.first, pos.second)
        }
    }

    fun updateStatus(text: String) {
        mainHandler.post {
            if (::statusTextView.isInitialized) {
                statusTextView.text = text
            }
        }
    }

    fun setRunningState(running: Boolean) {
        mainHandler.post {
            if (::toggleButtonView.isInitialized) {
                toggleButtonView.text = if (running) "STOP" else "AUTO"
                (toggleButtonView.background as? GradientDrawable)?.setColor(
                    if (running) Color.parseColor("#D93025") else Color.parseColor("#1A73E8")
                )
            }
        }
    }

    fun hide() {
        if (!isShowing) return
        isShowing = false

        statusBarView?.let { runCatching { windowManager.removeView(it) } }
        statusBarView = null

        markerViews.values.forEach { view ->
            runCatching { windowManager.removeView(view) }
        }
        markerViews.clear()
    }

    private fun createStatusBar() {
        val container = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 14, 16, 14)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC14171F"))
                cornerRadius = 48f
                setStroke(2, Color.parseColor("#33FFFFFF"))
            }
        }

        statusTextView = TextView(context).apply {
            text = "Siap"
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(0, 0, 18, 0)
        }

        toggleButtonView = TextView(context).apply {
            text = "AUTO"
            setTextColor(Color.WHITE)
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(22, 10, 22, 10)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#1A73E8"))
                cornerRadius = 36f
            }
            setOnClickListener { onToggleAuto() }
        }

        container.addView(statusTextView)
        container.addView(toggleButtonView)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 80
            y = 180
        }

        attachDragListener(container, params) { _, _ -> }

        windowManager.addView(container, params)
        statusBarView = container
    }

    private fun createDraggableMarker(label: String, centerX: Float, centerY: Float) {
        val sizePx = dpToPx(38)

        val marker = TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#E61A73E8"))
                setStroke(3, Color.WHITE)
            }
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (centerX - sizePx / 2f).toInt()
            y = (centerY - sizePx / 2f).toInt()
        }

        attachDragListener(marker, params) { newX, newY ->
            val targetCenterX = newX + sizePx / 2f
            val targetCenterY = newY + sizePx / 2f
            optionCoords[label] = Pair(targetCenterX, targetCenterY)
        }

        windowManager.addView(marker, params)
        markerViews[label] = marker
    }

    private fun attachDragListener(
        view: View,
        params: WindowManager.LayoutParams,
        onMoved: (newX: Int, newY: Int) -> Unit
    ) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        view.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (abs(dx) > 6 || abs(dy) > 6) {
                        moved = true
                    }
                    params.x = initialX + dx
                    params.y = initialY + dy
                    runCatching { windowManager.updateViewLayout(v, params) }
                    onMoved(params.x, params.y)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved && v.hasOnClickListeners()) {
                        v.performClick()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun dpToPx(dp: Int): Int {
        return (dp * context.resources.displayMetrics.density).toInt()
    }
}
