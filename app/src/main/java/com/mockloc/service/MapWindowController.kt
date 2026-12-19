package com.mockloc.service

import android.content.Context
import android.view.View
import android.view.WindowManager
import androidx.core.content.ContextCompat
import com.amap.api.maps.AMap
import com.amap.api.maps.model.LatLng
import com.mockloc.R
import com.mockloc.core.utils.MapUtils
import com.mockloc.data.repository.SearchRepository
import com.mockloc.util.PrefsConfig
import kotlinx.coroutines.CoroutineScope
import timber.log.Timber

class MapWindowController(
    private val params: MapWindowControllerParams,
    private val callbacks: MapWindowCallbacks
) : WindowController {

    private val context: Context get() = params.context
    private val searchRepository: SearchRepository get() = params.searchRepository
    private val windowManager: WindowManager get() = params.windowManager
    private val windowParams: WindowManager.LayoutParams get() = params.windowParams
    private val serviceContext: Context get() = params.serviceContext
    private val serviceScope: CoroutineScope get() = params.serviceScope

    override var rootView: View? = null
        private set

    override var isInitialized: Boolean = false
        private set

    override var isVisible: Boolean = false
        private set
    override val windowType: WindowType = WindowType.MAP

    private var aMap: AMap? = null
    private var mapDelegate: MapUtils? = null  // ✅ 使用重命名后的类
    private val locationHelper = FloatingLocationHelper(serviceContext)
    private lateinit var searchDelegate: FloatingSearchDelegate
    private var btnGoPulseAnimator: android.animation.ValueAnimator? = null

    private lateinit var themedContext: Context
    private var isNightMode: Boolean = false

    private lateinit var uiInitializer: MapUiInitializer
    private lateinit var interactionHandler: MapInteractionHandler

    // 保存地图状态，用于 hide() 释放视图后 show() 重新初始化时恢复
    private var savedCameraTarget: LatLng? = null
    private var savedCameraZoom: Float? = null

    override fun initialize() {
        if (isInitialized) return

        try {
            Timber.d("开始初始化 MapWindowController")

            isNightMode = (context.resources.configuration.uiMode
                    and android.content.res.Configuration.UI_MODE_NIGHT_MASK
                    ) == android.content.res.Configuration.UI_MODE_NIGHT_YES

            themedContext = com.mockloc.util.ThemeUtils.createThemedContext(context).first

            val colors = initColors()

            searchDelegate = FloatingSearchDelegate(
                context = context,
                searchRepository = searchRepository,
                textPrimary = colors.textPrimary,
                getSearchCenter = { aMap?.cameraPosition?.target?.let { it.latitude to it.longitude } },
                onResultSelected = { lat, lng ->
                    val pos = LatLng(lat, lng)
                    mapDelegate?.animateCamera(pos, 16f)
                    interactionHandler.markMapPoint(pos)
                    searchDelegate.clearSearch()
                }
            )

            uiInitializer = MapUiInitializer(
                context = context,
                themedContext = themedContext,
                uiColors = colors,
                searchDelegate = searchDelegate
            )

            uiInitializer.createLayout(
                windowManager = windowManager,
                windowParams = windowParams,
                onSearchFocusEnabled = { wm, wp -> this@MapWindowController.enableSearchFocus(wm, wp) },
                onSearchFocusDisabled = { wm, wp -> this@MapWindowController.disableSearchFocus(wm, wp) },
                onSearchPoi = { searchDelegate.searchPoi(it) },
                onCloseClick = {
                    btnGoPulseAnimator?.cancel()
                    interactionHandler.isPositionConfirmed = false
                    this@MapWindowController.disableSearchFocus(windowManager, windowParams)
                    searchDelegate.clearSearch()
                    callbacks.onSwitchToJoystick()
                },
                onBtnGoClick = { interactionHandler.handleBtnGoClick() },
                onBtnBackClick = { interactionHandler.resetMapCamera() }
            )

            val mv = uiInitializer.mapView
            aMap = mv?.map
            com.mockloc.core.utils.MapLanguage.apply(aMap, context)
            val am = aMap
            if (am != null) {
                mapDelegate = MapUtils(am)

                interactionHandler = MapInteractionHandler(
                    context = context,
                    mapDelegate = mapDelegate!!,
                    callbacks = callbacks,
                    getBtnGo = { uiInitializer.btnGo },
                    setBtnGoPulseAnimator = { btnGoPulseAnimator = it },
                    getBtnGoPulseAnimator = { btnGoPulseAnimator }
                )

                uiInitializer.setupMap(
                    aMap = am,
                    mapDelegate = mapDelegate!!,
                    isNightMode = isNightMode,
                    locationHelper = locationHelper,
                    onMarkMapPoint = { interactionHandler.markMapPoint(it) },
                    onMarkerDragEnd = {
                        val marker = am.mapScreenMarkers.firstOrNull()
                        if (marker != null) {
                            interactionHandler.markedLatLng = marker.position
                            if (!interactionHandler.isPositionConfirmed) {
                                btnGoPulseAnimator?.cancel()
                                interactionHandler.isPositionConfirmed = true
                                uiInitializer.btnGo?.setImageResource(R.drawable.ic_fly)
                                btnGoPulseAnimator?.cancel()
                                btnGoPulseAnimator = null
                            }
                        }
                    },
                    onRestoreMapState = { interactionHandler.restoreMapState() }
                )
            }

            rootView = uiInitializer.containerView

            isPositionConfirmed = false
            btnGoPulseAnimator?.cancel()
            btnGoPulseAnimator = null

            isInitialized = true
            updateMapTypeForNightMode()

            Timber.d("MapWindowController initialized with isNightMode=$isNightMode")
        } catch (e: Exception) {
            Timber.e(e, "Failed to initialize MapWindowController")
            isInitialized = false
        }
    }

    private var isPositionConfirmed = false

    override fun show() {
        Timber.d("MapWindowController.show() called: isInitialized=$isInitialized, isNightMode=$isNightMode")

        if (!isInitialized) {
            Timber.d("Initializing MapWindowController for the first time")
            initialize()
            restoreSavedState()
        } else {
            updateMapTypeForNightMode()
        }

        isVisible = true
        uiInitializer.mapView?.onResume()
        locationHelper.startLocation()
        interactionHandler.restoreMapState()
        Timber.d("Map window shown")
    }

    /**
     * 恢复 hide() 时保存的地图状态（相机位置等）
     * 地图交互状态（标记点、模拟状态）由 interactionHandler.restoreMapState() 通过 SharedMapState 恢复
     */
    private fun restoreSavedState() {
        savedCameraTarget?.let { target ->
            mapDelegate?.animateCamera(target, savedCameraZoom ?: 16f)
        }
    }

    override fun hide() {
        isVisible = false

        // 保存相机位置，用于 show() 重新初始化后恢复
        aMap?.cameraPosition?.let {
            savedCameraTarget = it.target
            savedCameraZoom = it.zoom
        }

        // 释放视图引用，防止 View.mContext 泄漏
        uiInitializer.searchEditText?.clearFocus()
        btnGoPulseAnimator?.cancel()
        btnGoPulseAnimator = null
        locationHelper.stopLocation()
        mapDelegate?.cleanup()
        uiInitializer.mapView?.onDestroy()
        mapDelegate = null
        aMap = null
        rootView = null
        isInitialized = false
        Timber.d("Map window hidden, views released")
    }

    override fun destroy() {
        btnGoPulseAnimator?.cancel()
        btnGoPulseAnimator = null
        locationHelper.stopLocation()
        locationHelper.destroy()
        // hide() 可能已经调用过 cleanup/onDestroy，这里做兜底
        mapDelegate?.cleanup()
        mapDelegate = null
        if (::uiInitializer.isInitialized) {
            uiInitializer.mapView?.onDestroy()
        }
        aMap = null
        rootView = null
        isInitialized = false
        isVisible = false
        Timber.d("MapWindowController destroyed")
    }

    private fun initColors(): MapUiColors {
        return MapUiColors(
            primaryColor = ContextCompat.getColor(themedContext, R.color.primary),
            textPrimary = ContextCompat.getColor(themedContext, R.color.text_primary),
            textSecondary = ContextCompat.getColor(themedContext, R.color.text_secondary),
            textHint = ContextCompat.getColor(themedContext, R.color.text_hint),
            surface = ContextCompat.getColor(themedContext, R.color.surface),
            surfaceVariant = ContextCompat.getColor(themedContext, R.color.surface_variant),
            divider = ContextCompat.getColor(themedContext, R.color.divider)
        )
    }

    override fun resetTheme(newThemedContext: Context) {
        if (!isInitialized || !isVisible) return

        isNightMode = (newThemedContext.resources.configuration.uiMode
                and android.content.res.Configuration.UI_MODE_NIGHT_MASK
                ) == android.content.res.Configuration.UI_MODE_NIGHT_YES

        themedContext = newThemedContext
        val newColors = initColors()
        uiInitializer.updateColors(newThemedContext, newColors)
        searchDelegate.updateColors(newColors.textPrimary)
        updateMapTypeForNightMode()

        Timber.d("MapWindowController theme reset: isNightMode=$isNightMode")
    }

    private fun updateMapTypeForNightMode() {
        val prefs = context.getSharedPreferences(PrefsConfig.SETTINGS, Context.MODE_PRIVATE)
        val nightType = prefs.getInt("map_type_night", AMap.MAP_TYPE_NIGHT)
        val dayType = prefs.getInt("map_type_day", AMap.MAP_TYPE_NORMAL)
        mapDelegate?.setNightMode(isNightMode, nightType, dayType)
        com.mockloc.core.utils.MapLanguage.apply(aMap, context)
    }

    fun refreshMapState() {
        interactionHandler.restoreMapState()
    }
}
