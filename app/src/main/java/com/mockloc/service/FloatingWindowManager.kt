package com.mockloc.service

import android.content.Context
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import timber.log.Timber

class FloatingWindowManager(
    private val service: LocationService,
    private val serviceScope: CoroutineScope
) {

    private var isNightMode: Boolean = false
    private var isSyncingTheme = false

    private var themedContext: Context = com.mockloc.util.ThemeUtils.createThemedContext(service).also { isNightMode = it.second }.first

    private val windowManager: WindowManager =
        service.getSystemService(android.content.Context.WINDOW_SERVICE) as WindowManager

    private val windowParams = WindowManager.LayoutParams().apply {
        type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        format = PixelFormat.RGBA_8888
        flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        gravity = Gravity.START or Gravity.TOP
        width = WindowManager.LayoutParams.WRAP_CONTENT
        height = WindowManager.LayoutParams.WRAP_CONTENT
        x = 300
        y = 300
    }

    private val stateMachine = WindowStateMachine()
    private val animationHelper = WindowAnimationHelper(service)
    private val viewHelper = WindowViewHelper(windowManager, windowParams, animationHelper)
    private var currentWindowType = WindowType.JOYSTICK

    private var joystickController: JoystickWindowController? = null
    private var mapController: MapWindowController? = null
    private var historyController: HistoryWindowController? = null
    private var routeControlController: RouteControlWindowController? = null

    private var sharedMapStateJob: Job? = null
    private var controllerFactory: WindowControllerFactory? = null

    interface FloatingWindowListener {
        fun onDirection(auto: Boolean, angle: Double, r: Double)
        fun onPositionSelected(wgsLat: Double, wgsLng: Double, alt: Double)
        fun onSpeedChanged(speedMs: Float)
    }

    private var listener: FloatingWindowListener? = null

    fun setListener(l: FloatingWindowListener?) { listener = l }

    private fun ensureControllerFactory() {
        if (controllerFactory == null) {
            controllerFactory = WindowControllerFactory(
                themedContext = themedContext,
                service = service,
                serviceScope = serviceScope,
                windowManager = windowManager,
                windowParams = windowParams,
                switchToJoystick = { switchToJoystick() },
                switchToHistory = { switchToHistory() },
                switchToMap = { switchToMap() },
                onPositionSelected = { lat, lng, alt -> listener?.onPositionSelected(lat, lng, alt) }
            )
        }
    }

    private fun createControllerIfNeeded(windowType: WindowType): WindowController? {
        val existing = getController(windowType)
        if (existing != null) return existing

        ensureControllerFactory()
        return when (windowType) {
            WindowType.JOYSTICK -> controllerFactory?.createJoystickController(
                onDirectionChanged = { auto, angle, r -> listener?.onDirection(auto, angle, r) }
            )?.also { joystickController = it }
            WindowType.MAP -> controllerFactory?.createMapController()?.also {
                mapController = it
                startSharedMapStateListener()
            }
            WindowType.HISTORY -> controllerFactory?.createHistoryController()?.also { historyController = it }
            WindowType.ROUTE_CONTROL -> RouteControlWindowController(themedContext, service, windowManager, windowParams).also {
                it.initialize()
                routeControlController = it
            }
        }
    }

    private fun initializeControllers() {
        if (joystickController != null) return

        try {
            controllerFactory = WindowControllerFactory(
                themedContext = themedContext,
                service = service,
                serviceScope = serviceScope,
                windowManager = windowManager,
                windowParams = windowParams,
                switchToJoystick = { switchToJoystick() },
                switchToHistory = { switchToHistory() },
                switchToMap = { switchToMap() },
                onPositionSelected = { lat, lng, alt -> listener?.onPositionSelected(lat, lng, alt) }
            )

            joystickController = controllerFactory?.createJoystickController(
                onDirectionChanged = { auto, angle, r -> listener?.onDirection(auto, angle, r) }
            ) ?: throw IllegalStateException("JoystickController creation failed")

            mapController = controllerFactory?.createMapController()
                ?: throw IllegalStateException("MapWindowController creation failed")

            historyController = controllerFactory?.createHistoryController()
                ?: throw IllegalStateException("HistoryWindowController creation failed")

            Timber.d("All window controllers initialized successfully")
            startSharedMapStateListener()
        } catch (e: Exception) {
            Timber.e(e, "Failed to initialize window controllers")
            controllerFactory = null
            joystickController = null
            mapController = null
            historyController = null
            routeControlController = null
            throw e
        }
    }

    private fun startSharedMapStateListener() {
        sharedMapStateJob?.cancel()
        sharedMapStateJob = serviceScope.launch {
            service.sharedMapState.collect {
                Timber.d("sharedMapState changed: $it")
                mapController?.takeIf { it.isVisible }?.refreshMapState()
            }
        }
    }

    private fun switchToJoystick() { show(WindowType.JOYSTICK) }
    private fun switchToMap() { show(WindowType.MAP) }
    private fun switchToHistory() { show(WindowType.HISTORY) }

    fun showJoystick() { show(WindowType.JOYSTICK) }

    fun show(windowType: WindowType = currentWindowType) {
        if (!stateMachine.transition(windowType)) {
            Timber.w("Window transition to $windowType blocked by state machine")
            return
        }
        currentWindowType = windowType

        try {
            var controller = getController(windowType)
            if (controller == null) {
                initializeControllers()
                controller = getController(windowType)
            }
            if (controller == null) {
                controller = createControllerIfNeeded(windowType)
            }
            if (controller == null) {
                Timber.e("Failed to initialize controllers for $windowType")
                stateMachine.transitionToHidden()
                return
            }
            viewHelper.showControllerView(controller, windowType, getAllControllers()) { stateMachine.completeTransition(it) }
        } catch (e: Exception) {
            Timber.e(e, "Error showing window $windowType")
            stateMachine.transitionToHidden()
        }
    }

    private fun getController(windowType: WindowType): WindowController? = when (windowType) {
        WindowType.JOYSTICK -> joystickController
        WindowType.MAP -> mapController
        WindowType.HISTORY -> historyController
        WindowType.ROUTE_CONTROL -> routeControlController
    }

    private fun getAllControllers(): Map<WindowType, WindowController?> = mapOf(
        WindowType.JOYSTICK to joystickController,
        WindowType.MAP to mapController,
        WindowType.HISTORY to historyController,
        WindowType.ROUTE_CONTROL to routeControlController
    )

    fun onJoystickTypeChanged() { joystickController?.onJoystickTypeChanged() }

    fun hide() {
        listOf(joystickController, mapController, historyController, routeControlController).forEach {
            it?.rootView?.let { v -> viewHelper.removeViewSafeImmediate(v) }
        }
        stateMachine.transitionToHidden()
        currentWindowType = WindowType.JOYSTICK
    }

    fun showRouteControl() {
        if (stateMachine.isShowing(WindowType.ROUTE_CONTROL)) {
            Timber.d("Route control window already shown")
            return
        }
        if (routeControlController == null) {
            routeControlController = RouteControlWindowController(themedContext, service, windowManager, windowParams)
        }
        show(WindowType.ROUTE_CONTROL)
    }

    fun hideRouteControl() {
        if (!stateMachine.isShowing(WindowType.ROUTE_CONTROL)) return
        val view = routeControlController?.rootView
        if (view != null && view.parent != null) {
            animationHelper.fadeOutAndRemove(view, removeView = {
                try {
                    windowManager.removeView(view)
                    Timber.d("Route control window removed")
                } catch (e: Exception) {
                    Timber.e(e, "Failed to remove route control window")
                }
            })
        }
        stateMachine.transitionToHidden()
        currentWindowType = WindowType.JOYSTICK
    }

    fun destroy() {
        Timber.d("FloatingWindowManager.destroy() called")
        
        // ✅ 第1步：先从 WindowManager 移除所有视图（避免窗口泄漏）
        listOf(joystickController, mapController, historyController, routeControlController).forEach {
            it?.rootView?.let { v -> viewHelper.removeViewSafeImmediate(v) }
        }
        
        // ✅ 第2步：再调用控制器的 destroy() 清理内部资源
        listOf(joystickController, mapController, historyController, routeControlController).forEach {
            it?.destroy()
        }
        
        // ✅ 第3步：重置状态和引用
        stateMachine.reset()
        currentWindowType = WindowType.JOYSTICK
        joystickController = null
        mapController = null
        historyController = null
        routeControlController = null
        controllerFactory = null
        listener = null
        Timber.d("FloatingWindowManager destroyed successfully")
    }

    fun init() { Timber.d("FloatingWindowManager initialized") }

    fun syncMapWithSystemTheme() {
        if (isSyncingTheme) {
            Timber.w("Theme sync already in progress, skipping...")
            return
        }
        
        // ✅ 实时读取系统主题，不依赖缓存的 isNightMode
        val isNight = (service.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        
        if (isNightMode == isNight) {
            Timber.d("Theme unchanged (night=$isNight), skip sync")
            return
        }
        
        Timber.d("Theme changed: ${if (isNightMode) "NIGHT" else "DAY"} → ${if (isNight) "NIGHT" else "DAY"}")
        isNightMode = isNight
        isSyncingTheme = true
        
        try {
            // ✅ 先更新 themedContext，再重置控制器主题
            updateThemedContext()
            controllerFactory = null

            joystickController?.let {
                if (it.isVisible) {
                    it.resetTheme(themedContext)
                } else {
                    // ✅ 不可见时：先移除视图，再销毁控制器
                    it.rootView?.let { v -> viewHelper.removeViewSafeImmediate(v) }
                    it.destroy()
                    joystickController = null
                }
            }

            mapController?.let {
                if (it.isVisible) {
                    it.resetTheme(themedContext)
                } else {
                    // ✅ 不可见时：先移除视图，再销毁控制器
                    it.rootView?.let { v -> viewHelper.removeViewSafeImmediate(v) }
                    it.destroy()
                    mapController = null
                }
            }

            historyController?.let {
                if (it.isVisible) {
                    val scrollState = it.saveScrollState()
                    it.rootView?.let { v -> viewHelper.removeViewSafeImmediate(v) }
                    it.destroy()
                    historyController = null
                    val newController = createControllerIfNeeded(WindowType.HISTORY)
                    if (newController != null) {
                        viewHelper.showControllerView(newController, WindowType.HISTORY, getAllControllers()) { type -> stateMachine.completeTransition(type) }
                        if (newController is HistoryWindowController) {
                            newController.restoreScrollState(scrollState)
                        }
                    }
                } else {
                    // ✅ 不可见时：先移除视图，再销毁控制器
                    it.rootView?.let { v -> viewHelper.removeViewSafeImmediate(v) }
                    it.destroy()
                    historyController = null
                }
            }

            routeControlController?.let {
                if (it.isVisible) {
                    it.rootView?.let { v -> viewHelper.removeViewSafeImmediate(v) }
                    it.destroy()
                    routeControlController = null
                    val newController = createControllerIfNeeded(WindowType.ROUTE_CONTROL)
                    if (newController != null) {
                        viewHelper.showControllerView(newController, WindowType.ROUTE_CONTROL, getAllControllers()) { type -> stateMachine.completeTransition(type) }
                    }
                } else {
                    // ✅ 不可见时：先移除视图，再销毁控制器
                    it.rootView?.let { v -> viewHelper.removeViewSafeImmediate(v) }
                    it.destroy()
                    routeControlController = null
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to sync theme")
        } finally {
            isSyncingTheme = false
        }
    }

    private fun updateThemedContext() {
        // ✅ 只更新 themedContext，isNightMode 已在 syncMapWithSystemTheme 中更新
        themedContext = com.mockloc.util.ThemeUtils.createThemedContext(service).first
        Timber.d("themedContext updated, isNightMode=$isNightMode")
    }

    fun isMapWindowVisible(): Boolean = stateMachine.isShowing(WindowType.MAP)
    fun isHistoryWindowVisible(): Boolean = stateMachine.isShowing(WindowType.HISTORY)
}
