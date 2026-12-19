package com.mockloc.service

import android.annotation.SuppressLint
import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.core.content.ContextCompat
import com.amap.api.maps.AMap
import com.amap.api.maps.MapView
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MyLocationStyle
import com.mockloc.R
import com.mockloc.core.animation.AnimationManager
import com.mockloc.core.utils.MapUtils
import com.mockloc.util.PrefsConfig
import timber.log.Timber

class MapUiInitializer(
    private val context: Context,
    private var themedContext: Context,
    private var uiColors: MapUiColors,
    private val searchDelegate: FloatingSearchDelegate
) {
    var searchEditText: EditText? = null
        private set
    var btnClose: ImageButton? = null
        private set
    var btnGo: ImageButton? = null
        private set
    var btnBack: ImageButton? = null
        private set
    var searchScroll: ScrollView? = null
        private set
    var searchList: LinearLayout? = null
        private set
    var containerView: View? = null
        private set
    var mapView: MapView? = null
        private set
    var aMap: AMap? = null

    @SuppressLint("ClickableViewAccessibility")
    fun createLayout(
        windowManager: WindowManager,
        windowParams: WindowManager.LayoutParams,
        onSearchFocusEnabled: (WindowManager, WindowManager.LayoutParams) -> Unit,
        onSearchFocusDisabled: (WindowManager, WindowManager.LayoutParams) -> Unit,
        onSearchPoi: (String) -> Unit,
        onCloseClick: () -> Unit,
        onBtnGoClick: () -> Unit,
        onBtnBackClick: () -> Unit
    ) {
        val density = context.resources.displayMetrics.density
        val dp = { v: Int -> (v * density).toInt() }

        val container = DragLinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val bg = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                setColor(uiColors.surface)
                cornerRadius = 10f * density
                setStroke(dp(3), uiColors.divider)
            }
            background = bg
            setPadding(dp(3), dp(3), dp(3), dp(3))
            minimumWidth = dp(320)
        }

        val topBar = createTopBar(dp)
        container.addView(topBar)

        val mapFrame = FrameLayout(context).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(450)).apply { topMargin = dp(8) }
        }

        mapView = MapView(themedContext).apply {
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        mapFrame.addView(mapView)

        btnBack = ImageButton(context).apply {
            setImageResource(R.drawable.ic_home_position)
            background = null
            setColorFilter(uiColors.primaryColor)
            contentDescription = context.getString(R.string.floating_back_to_location)
            layoutParams = FrameLayout.LayoutParams(dp(32), dp(32)).apply { topMargin = dp(240); leftMargin = dp(260) }
        }
        mapFrame.addView(btnBack)

        btnGo = ImageButton(context).apply {
            setImageResource(R.drawable.ic_position)
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(uiColors.primaryColor)
            }
            setColorFilter(ContextCompat.getColor(themedContext, R.color.on_primary))
            contentDescription = context.getString(R.string.floating_confirm_point)
            elevation = dp(8).toFloat()
            layoutParams = FrameLayout.LayoutParams(dp(48), dp(48)).apply {
                gravity = Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM; bottomMargin = dp(40)
            }
        }
        mapFrame.addView(btnGo)

        createSearchOverlay(dp, mapFrame)
        container.addView(mapFrame)
        container.dragExcludeView = mapFrame

        setupSearchBarListeners(windowManager, windowParams, onSearchFocusEnabled, onSearchFocusDisabled, onSearchPoi)
        btnClose?.setOnClickListener { onCloseClick() }
        btnBack?.setOnClickListener { onBtnBackClick() }
        btnGo?.setOnClickListener { onBtnGoClick() }

        containerView = container

        val et = searchEditText; val scroll = searchScroll; val list = searchList
        if (et != null && scroll != null && list != null) {
            searchDelegate.bindViews(et, scroll, list)
        }
    }

    fun updateColors(newThemedContext: Context, newColors: MapUiColors) {
        themedContext = newThemedContext
        uiColors = newColors

        val density = context.resources.displayMetrics.density
        val dp = { v: Int -> (v * density).toInt() }

        (containerView as? DragLinearLayout)?.background?.let { bg ->
            if (bg is android.graphics.drawable.GradientDrawable) {
                bg.setColor(uiColors.surface)
                bg.setStroke(dp(3), uiColors.divider)
            }
        }

        searchEditText?.apply {
            setTextColor(uiColors.textPrimary)
            setHintTextColor(uiColors.textHint)
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                setColor(uiColors.surfaceVariant)
                cornerRadius = 8f * density
                setStroke(dp(1), uiColors.divider)
            }
            val searchIcon = ContextCompat.getDrawable(context, R.drawable.ic_search)
            searchIcon?.setBounds(0, 0, dp(16), dp(16))
            setCompoundDrawables(searchIcon, null, null, null)
        }

        btnClose?.setColorFilter(uiColors.textSecondary)
        btnBack?.setColorFilter(uiColors.primaryColor)

        btnGo?.apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(uiColors.primaryColor)
            }
            setColorFilter(ContextCompat.getColor(newThemedContext, R.color.on_primary))
        }

        searchScroll?.background?.let { bg ->
            if (bg is android.graphics.drawable.GradientDrawable) {
                bg.setColor(uiColors.surface)
            }
        }

        aMap?.myLocationStyle = MyLocationStyle().apply {
            myLocationType(MyLocationStyle.LOCATION_TYPE_SHOW)
            showMyLocation(true)
            strokeColor(ContextCompat.getColor(themedContext, R.color.primary))
            radiusFillColor(ContextCompat.getColor(themedContext, R.color.location_accuracy_fill))
            strokeWidth(2f)
        }
    }

    private fun createTopBar(dp: (Int) -> Int): LinearLayout {
        val topBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(40))
        }

        searchEditText = EditText(themedContext).apply {
            hint = context.getString(R.string.floating_search_hint); textSize = 14f
            setTextColor(uiColors.textPrimary); setHintTextColor(uiColors.textHint)
            setSingleLine(true)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            inputType = android.text.InputType.TYPE_CLASS_TEXT
            setPadding(dp(8), 0, dp(8), 0)
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                setColor(uiColors.surfaceVariant); cornerRadius = 8f * context.resources.displayMetrics.density
                setStroke(dp(1), uiColors.divider)
            }
            layoutParams = LinearLayout.LayoutParams(0, dp(32)).apply { weight = 1f; leftMargin = dp(4) }
            val searchIcon = ContextCompat.getDrawable(context, R.drawable.ic_search)
            searchIcon?.setBounds(0, 0, dp(16), dp(16))
            setCompoundDrawables(searchIcon, null, null, null)
        }.also { topBar.addView(it) }

        btnClose = ImageButton(context).apply {
            setImageResource(R.drawable.ic_close); background = null
            setColorFilter(uiColors.textSecondary); contentDescription = context.getString(R.string.desc_close)
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
        }.also { topBar.addView(it) }

        return topBar
    }

    private fun createSearchOverlay(dp: (Int) -> Int, mapFrame: FrameLayout) {
        val density = context.resources.displayMetrics.density
        searchScroll = ScrollView(context).apply {
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, dp(200)).apply { gravity = Gravity.TOP }
            val bg = android.graphics.drawable.GradientDrawable().apply {
                setColor(uiColors.surface)
                cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, dp(8).toFloat(), dp(8).toFloat(), dp(8).toFloat(), dp(8).toFloat())
            }
            background = bg; elevation = dp(8).toFloat()
        }
        searchList = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        }
        searchScroll?.addView(searchList)
        mapFrame.addView(searchScroll)
    }

    fun setupMap(
        aMap: AMap,
        mapDelegate: MapUtils,
        isNightMode: Boolean,
        locationHelper: FloatingLocationHelper,
        onMarkMapPoint: (com.amap.api.maps.model.LatLng) -> Unit,
        onMarkerDragEnd: () -> Unit,
        onRestoreMapState: () -> Unit
    ) {
        this.aMap = aMap
        mapView?.onCreate(null)

        aMap.apply {
            val prefs = context.getSharedPreferences(PrefsConfig.SETTINGS, Context.MODE_PRIVATE)
            val nightType = prefs.getInt("map_type_night", AMap.MAP_TYPE_NIGHT)
            val dayType = prefs.getInt("map_type_day", AMap.MAP_TYPE_NORMAL)
            mapDelegate.setNightMode(isNightMode, nightType, dayType)
            com.mockloc.core.utils.MapLanguage.apply(aMap, context)

            uiSettings.isMyLocationButtonEnabled = false
            showIndoorMap(false)
            myLocationStyle = MyLocationStyle().apply {
                myLocationType(MyLocationStyle.LOCATION_TYPE_SHOW)
                showMyLocation(true)
                interval(1000L)
                strokeColor(ContextCompat.getColor(themedContext, R.color.primary))
                radiusFillColor(ContextCompat.getColor(themedContext, R.color.location_accuracy_fill))
                strokeWidth(2f)
            }
            isMyLocationEnabled = true
            mapDelegate.setupDefaultSettings(showLocationButton = false, zoomControlsEnabled = false, compassEnabled = false)

            setOnMapClickListener { searchDelegate.hideSearchResults(); onMarkMapPoint(it) }
            setOnMapLongClickListener { searchDelegate.hideSearchResults(); onMarkMapPoint(it) }

            setOnMarkerDragListener(object : AMap.OnMarkerDragListener {
                override fun onMarkerDragStart(marker: Marker) {}
                override fun onMarkerDrag(marker: Marker) {}
                override fun onMarkerDragEnd(marker: Marker) { onMarkerDragEnd() }
            })

            setOnCameraChangeListener(object : AMap.OnCameraChangeListener {
                override fun onCameraChange(cameraPosition: com.amap.api.maps.model.CameraPosition) {}
                override fun onCameraChangeFinish(cameraPosition: com.amap.api.maps.model.CameraPosition) {
                    val prefs = context.getSharedPreferences(PrefsConfig.MAP_STATE, Context.MODE_PRIVATE)
                    prefs.edit().apply {
                        putFloat(PrefsConfig.MapState.KEY_LATITUDE, cameraPosition.target.latitude.toFloat())
                        putFloat(PrefsConfig.MapState.KEY_LONGITUDE, cameraPosition.target.longitude.toFloat())
                        putFloat(PrefsConfig.MapState.KEY_ZOOM, cameraPosition.zoom)
                        apply()
                    }
                }
            })
        }

        locationHelper.initLocationClient()
        onRestoreMapState()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupSearchBarListeners(
        windowManager: WindowManager, windowParams: WindowManager.LayoutParams,
        onSearchFocusEnabled: (WindowManager, WindowManager.LayoutParams) -> Unit,
        onSearchFocusDisabled: (WindowManager, WindowManager.LayoutParams) -> Unit,
        onSearchPoi: (String) -> Unit
    ) {
        searchEditText?.setOnTouchListener { v, event ->
            if (event.action == android.view.MotionEvent.ACTION_DOWN) {
                onSearchFocusEnabled(windowManager, windowParams)
                v.post {
                    v.requestFocus()
                    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT)
                    val len = (v as? EditText)?.text?.length ?: 0
                    if (len > 0) (v as? EditText)?.setSelection(len)
                }
            }
            false
        }
        searchEditText?.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) onSearchFocusEnabled(windowManager, windowParams)
            else onSearchFocusDisabled(windowManager, windowParams)
        }
        searchEditText?.setOnEditorActionListener(android.widget.TextView.OnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH) {
                val query = searchEditText?.text?.toString()?.trim()
                if (!query.isNullOrEmpty()) onSearchPoi(query)
                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.hideSoftInputFromWindow(searchEditText?.windowToken, 0)
                searchEditText?.clearFocus()
            }
            true
        })
    }
}

data class MapUiColors(
    val primaryColor: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val textHint: Int,
    val surface: Int,
    val surfaceVariant: Int,
    val divider: Int
)
