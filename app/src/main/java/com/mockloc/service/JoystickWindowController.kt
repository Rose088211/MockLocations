package com.mockloc.service

import android.annotation.SuppressLint
import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.mockloc.util.PrefsConfig
import com.mockloc.widget.ButtonView
import com.mockloc.widget.JoystickView
import timber.log.Timber

class JoystickWindowController(
    private val context: Context,
    private val service: LocationService,
    private val onDirectionChanged: (auto: Boolean, angle: Double, r: Double) -> Unit,
    private val onSwitchToHistory: () -> Unit,
    private val onSwitchToMap: () -> Unit
) : WindowController {

    override var rootView: View? = null
        private set

    override var isInitialized: Boolean = false
        private set

    override var isVisible: Boolean = false
        private set
    override val windowType: WindowType = WindowType.JOYSTICK

    private var joystickView: JoystickView? = null
    private var buttonView: ButtonView? = null
    private var joystickArea: FrameLayout? = null
    private var container: DragLinearLayout? = null

    private val uiBuilder = JoystickUiBuilder(context, service)

    override fun initialize() {
        if (isInitialized) return

        try {
            uiBuilder.initColors()
            createJoystickLayout()
            isInitialized = true
            Timber.d("JoystickWindowController initialized")
        } catch (e: Exception) {
            Timber.e(e, "Failed to initialize JoystickWindowController")
        }
    }

    override fun show() {
        if (!isInitialized) {
            initialize()
        }
        isVisible = true
        Timber.d("Joystick window shown")
    }

    override fun hide() {
        isVisible = false
        // 释放视图引用，防止 View.mContext(ContextThemeWrapper → LocationService) 泄漏
        // View 已从 WindowManager 移除(detached)，但控制器仍持有强引用导致 GC 无法回收
        joystickView?.setOnMoveListener { _, _, _ -> }
        buttonView?.listener = null
        joystickView = null
        buttonView = null
        joystickArea = null
        container = null
        rootView = null
        isInitialized = false
        Timber.d("Joystick window hidden, views released")
    }

    override fun destroy() {
        joystickView?.setOnMoveListener { _, _, _ -> }
        buttonView?.listener = null
        joystickView = null
        buttonView = null
        joystickArea = null
        container = null
        rootView = null
        isInitialized = false
        isVisible = false
        Timber.d("JoystickWindowController destroyed")
    }

    override fun resetTheme(newThemedContext: Context) {
        if (!isInitialized || !isVisible) return

        uiBuilder.initColors(newThemedContext)

        container?.background?.let { bg ->
            if (bg is android.graphics.drawable.GradientDrawable) {
                val density = context.resources.displayMetrics.density
                bg.setColor(uiBuilder.surface)
                bg.setStroke((1 * density + 0.5f).toInt(), uiBuilder.divider)
            }
        }

        uiBuilder.updateViewColors()

        joystickView?.updateColors(newThemedContext)

        buttonView?.updateColors(uiBuilder.primaryColor, newThemedContext)

        Timber.d("Joystick theme reset with new colors: primary=${uiBuilder.primaryColor}")
    }

    fun onJoystickTypeChanged() {
        val spJoystickType = service.getSharedPreferences(PrefsConfig.SETTINGS, 0)
            .getInt("joystick_type", 0)
        updateJoystickVisibility(spJoystickType)
        Timber.d("Joystick type changed to: $spJoystickType")
    }

    private fun updateJoystickVisibility(joystickType: Int) {
        if (joystickType == 1) {
            joystickView?.visibility = android.view.View.GONE
            buttonView?.visibility = android.view.View.VISIBLE
        } else {
            joystickView?.visibility = android.view.View.VISIBLE
            buttonView?.visibility = android.view.View.GONE
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createJoystickLayout() {
        val density = context.resources.displayMetrics.density
        val dp = { v: Int -> (v * density).toInt() }

        container = DragLinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val bg = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                setColor(uiBuilder.surface)
                cornerRadius = 16f * density
                setStroke(dp(1), uiBuilder.divider)
            }
            background = bg
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }

        val topRow = uiBuilder.createTopRow(dp, onSwitchToHistory, onSwitchToMap)
        container!!.addView(topRow)

        joystickArea = createJoystickArea(dp)
        container!!.addView(joystickArea)

        container!!.dragExcludeView = joystickArea

        val bottomRow = uiBuilder.createBottomRow(dp)
        container!!.addView(bottomRow)

        rootView = container
    }

    private fun createJoystickArea(dp: (Int) -> Int): FrameLayout {
        val area = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(4)
                bottomMargin = dp(4)
                gravity = Gravity.CENTER
            }
        }

        joystickView = JoystickView(context).apply {
            val size = dp(96)
            layoutParams = FrameLayout.LayoutParams(size, size, Gravity.CENTER)

            val prefs = context.getSharedPreferences(PrefsConfig.SETTINGS, 0)
            val hapticEnabled = prefs.getBoolean("joystick_haptic", true)
            setHapticEnabled(hapticEnabled)
        }

        buttonView = ButtonView(context).apply {
            updateColors(uiBuilder.primaryColor, uiBuilder.themedContext)
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }

        val spJoystickType = context.getSharedPreferences(PrefsConfig.SETTINGS, 0)
            .getInt("joystick_type", 0)

        updateJoystickVisibility(spJoystickType)

        area.addView(joystickView)
        area.addView(buttonView)

        joystickView?.setOnMoveListener { auto, angle, r ->
            onDirectionChanged(auto, angle, r)
        }

        buttonView?.listener = object : ButtonView.ButtonViewClickListener {
            override fun clickAngleInfo(auto: Boolean, angle: Double, r: Double) {
                onDirectionChanged(auto, angle, r)
            }
        }

        return area
    }

    fun getJoystickView(): JoystickView? = joystickView

    fun getButtonView(): ButtonView? = buttonView
}
