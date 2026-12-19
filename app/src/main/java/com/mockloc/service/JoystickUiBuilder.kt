package com.mockloc.service

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import com.mockloc.R
import com.mockloc.util.PrefsConfig

class JoystickUiBuilder(
    private val context: Context,
    private val service: LocationService
) {

    var primaryColor: Int = 0
        private set
    var textSecondary: Int = 0
        private set
    var surface: Int = 0
        private set
    var surfaceVariant: Int = 0
        private set
    var divider: Int = 0
        private set
    var themedContext: Context = context
        private set

    private var btnMove: ImageButton? = null
    private var btnHistory: ImageButton? = null
    private var btnMap: ImageButton? = null
    private var btnWalk: ImageButton? = null
    private var btnRun: ImageButton? = null
    private var btnBike: ImageButton? = null

    fun initColors(externalThemedContext: Context? = null) {
        themedContext = externalThemedContext ?: com.mockloc.util.ThemeUtils.createThemedContext(context).first
        primaryColor = androidx.core.content.ContextCompat.getColor(themedContext, R.color.primary)
        textSecondary = androidx.core.content.ContextCompat.getColor(themedContext, R.color.text_secondary)
        surface = androidx.core.content.ContextCompat.getColor(themedContext, R.color.surface)
        surfaceVariant = androidx.core.content.ContextCompat.getColor(themedContext, R.color.surface_variant)
        divider = androidx.core.content.ContextCompat.getColor(themedContext, R.color.divider)
    }

    fun updateViewColors() {
        val allBtns = listOfNotNull(btnMove, btnHistory, btnMap, btnWalk, btnRun, btnBike)
        allBtns.forEach { btn ->
            btn.background = makeCircleBgSelector()
        }
        btnMove?.setColorFilter(primaryColor)
        btnHistory?.setColorFilter(textSecondary)
        btnMap?.setColorFilter(textSecondary)
        val speedBtns = listOfNotNull(btnWalk, btnRun, btnBike)
        val savedMode = context.getSharedPreferences(PrefsConfig.SETTINGS, Context.MODE_PRIVATE)
            .getString("speed_mode", "walk") ?: "walk"
        speedBtns.forEach { btn ->
            val mode = when (btn) {
                btnWalk -> "walk"
                btnRun -> "run"
                btnBike -> "bike"
                else -> ""
            }
            btn.setColorFilter(if (mode == savedMode) primaryColor else textSecondary)
        }
    }

    fun createTopRow(
        dp: (Int) -> Int,
        onSwitchToHistory: () -> Unit,
        onSwitchToMap: () -> Unit
    ): LinearLayout {
        val ctrlBtnSize = dp(30)

        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        btnMove = makeCircleBtn(R.drawable.ic_move, context.getString(R.string.floating_move)).apply { setColorFilter(primaryColor) }
        btnHistory = makeCircleBtn(R.drawable.ic_history, context.getString(R.string.nav_history))
        btnMap = makeCircleBtn(R.drawable.ic_map, context.getString(R.string.nav_map))

        topRow.addView(btnMove, LinearLayout.LayoutParams(ctrlBtnSize, ctrlBtnSize))
        topRow.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        topRow.addView(btnHistory, LinearLayout.LayoutParams(ctrlBtnSize, ctrlBtnSize))
        topRow.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        topRow.addView(btnMap, LinearLayout.LayoutParams(ctrlBtnSize, ctrlBtnSize))

        btnMove?.setOnClickListener { }
        btnHistory?.setOnClickListener { onSwitchToHistory() }
        btnMap?.setOnClickListener { onSwitchToMap() }

        return topRow
    }

    fun createBottomRow(dp: (Int) -> Int): LinearLayout {
        val speedBtnSize = dp(30)

        val bottomRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        btnWalk = makeCircleBtn(R.drawable.ic_walk, context.getString(R.string.speed_walk)).apply { setColorFilter(primaryColor) }
        btnRun = makeCircleBtn(R.drawable.ic_run, context.getString(R.string.speed_run))
        btnBike = makeCircleBtn(R.drawable.ic_bike, context.getString(R.string.speed_bike))

        bottomRow.addView(btnWalk, LinearLayout.LayoutParams(speedBtnSize, speedBtnSize))
        bottomRow.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        bottomRow.addView(btnRun, LinearLayout.LayoutParams(speedBtnSize, speedBtnSize))
        bottomRow.addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
        bottomRow.addView(btnBike, LinearLayout.LayoutParams(speedBtnSize, speedBtnSize))

        val speedBtns = listOf(btnWalk, btnRun, btnBike)
        fun selectSpeedBtn(selected: ImageButton?) {
            speedBtns.forEach { it?.setColorFilter(textSecondary) }
            selected?.setColorFilter(primaryColor)
        }

        btnWalk?.setOnClickListener {
            selectSpeedBtn(btnWalk)
            service.setSpeedMode("walk")
        }
        btnRun?.setOnClickListener {
            selectSpeedBtn(btnRun)
            service.setSpeedMode("run")
        }
        btnBike?.setOnClickListener {
            selectSpeedBtn(btnBike)
            service.setSpeedMode("bike")
        }

        val savedMode = context.getSharedPreferences(PrefsConfig.SETTINGS, Context.MODE_PRIVATE)
            .getString("speed_mode", "walk") ?: "walk"
        service.setSpeedMode(savedMode)

        when (savedMode) {
            "walk" -> selectSpeedBtn(btnWalk)
            "run" -> selectSpeedBtn(btnRun)
            "bike" -> selectSpeedBtn(btnBike)
        }

        return bottomRow
    }

    private fun makeCircleBgSelector() = android.graphics.drawable.StateListDrawable().apply {
        val normalBg = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setColor(surfaceVariant)
        }
        val pressedBg = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setColor(divider)
        }
        addState(intArrayOf(android.R.attr.state_pressed), pressedBg)
        addState(intArrayOf(), normalBg)
    }

    private fun makeCircleBtn(iconRes: Int, desc: String, iconColor: Int = textSecondary) = ImageButton(context).apply {
        setImageResource(iconRes)
        background = makeCircleBgSelector()
        setColorFilter(iconColor)
        contentDescription = desc
    }
}
