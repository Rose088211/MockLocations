package com.mockloc.ui.main

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import org.koin.androidx.viewmodel.ext.android.viewModel
import com.amap.api.maps.AMap
import com.mockloc.R
import com.mockloc.databinding.FragmentMainBinding
import com.mockloc.ui.history.HistoryActivity
import com.mockloc.util.PermissionHelper
import com.mockloc.util.UIFeedbackHelper
import kotlinx.coroutines.launch
import timber.log.Timber

class MainFragment : Fragment() {

    private var _binding: FragmentMainBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MainViewModel by viewModel()
    private val mapViewModel: MapViewModel by viewModel()
    private val simulationViewModel: SimulationViewModel by viewModel()
    private val routeViewModel: RouteViewModel by viewModel()

    private lateinit var aMap: AMap
    private var isMapLoaded = false

    private var hasFirstLocation = false

    private lateinit var searchDelegate: com.mockloc.ui.main.delegate.SearchDelegate
    private lateinit var simulationDelegate: com.mockloc.ui.main.delegate.SimulationDelegate
    private lateinit var routeEditDelegate: com.mockloc.ui.main.delegate.RouteEditDelegate
    private lateinit var themeDelegate: com.mockloc.ui.main.delegate.ThemeDelegate
    private lateinit var dialogDelegate: com.mockloc.ui.main.delegate.DialogDelegate
    private lateinit var permissionDelegate: com.mockloc.ui.main.delegate.PermissionDelegate
    private lateinit var mapDelegate: com.mockloc.ui.main.delegate.MapDelegate
    private lateinit var activityResultHandler: com.mockloc.ui.main.delegate.ActivityResultHandler
    private lateinit var initializer: com.mockloc.ui.main.delegate.MainFragmentInitializer

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMainBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupImmersiveLayout()
        adjustSearchCardPosition()

        searchDelegate = com.mockloc.ui.main.delegate.SearchDelegate(this, viewModel, mapViewModel, binding)
        searchDelegate.onGetSearchCenter = { if (::aMap.isInitialized) aMap.cameraPosition.target else null }
        searchDelegate.init()

        simulationDelegate = com.mockloc.ui.main.delegate.SimulationDelegate(this, viewModel, mapViewModel, simulationViewModel, routeViewModel, binding)
        simulationDelegate.onPermissionCheckNeeded = { permissionDelegate.checkPermissions() }
        simulationDelegate.onUpdateMarker = { latLng, moveCamera -> mapDelegate.updateMarker(latLng, moveCamera) }
        simulationDelegate.onSaveToHistory = { lat, lng -> viewModel.saveToHistoryAsync(lat, lng) }

        routeEditDelegate = com.mockloc.ui.main.delegate.RouteEditDelegate(this, viewModel, routeViewModel, binding)
        routeEditDelegate.onGetAMap = { if (::aMap.isInitialized) aMap else null }

        themeDelegate = com.mockloc.ui.main.delegate.ThemeDelegate(this, binding)
        themeDelegate.init()

        dialogDelegate = com.mockloc.ui.main.delegate.DialogDelegate(this)
        permissionDelegate = com.mockloc.ui.main.delegate.PermissionDelegate(this, mapViewModel)
        mapDelegate = com.mockloc.ui.main.delegate.MapDelegate(
            lifecycleOwner = viewLifecycleOwner,
            mapViewModel = mapViewModel,
            mainViewModel = viewModel,
            themeDelegate = themeDelegate,
            onMapClickSinglePoint = { latLng ->
                routeEditDelegate.hideRoutePointEditButtons()
                val routeState = routeViewModel.routeState.value
                if (routeState.isRouteMode && !routeState.playbackState.isPlaying) {
                    routeViewModel.addRoutePoint(latLng)
                    Timber.d("Route point added: ${latLng.latitude}, ${latLng.longitude}")
                    return@MapDelegate
                }
                Timber.d("Map clicked: ${latLng.latitude}, ${latLng.longitude}")
                viewModel.hideSearchResults()
                mapViewModel.selectPosition(latLng, moveCamera = false)
                mapDelegate.updateLocationInfo(latLng, "", binding)
            },
            onLocationInfoUpdate = { latLng, address -> mapDelegate.updateLocationInfo(latLng, address, binding) }
        )

        activityResultHandler = com.mockloc.ui.main.delegate.ActivityResultHandler(
            this, mapViewModel, mapDelegate, { _binding }
        )

        initializer = com.mockloc.ui.main.delegate.MainFragmentInitializer(
            binding, simulationDelegate, routeViewModel, activityResultHandler
        )
        simulationDelegate.currentTabMode = initializer.getTabMode()

        initMap(savedInstanceState)
        initializer.initBottomSheet()
        initializer.initPanelTabs()
        initializer.initBottomNavigation(requireContext(), { startActivity(it) }) { applyNavTransition() }
        setupClickListeners()
        permissionDelegate.checkPermissions()
        observeViewModel()

        mapViewModel.restoreMapState()?.let {
            mapDelegate.moveCamera(it, mapViewModel.mapState.value.zoom)
        }
    }

    private companion object {
        private const val MAP_LOAD_TIMEOUT_MS = 4000L
    }

    private fun setupImmersiveLayout() {
        try {
            @Suppress("DEPRECATION")
            requireActivity().window.setDecorFitsSystemWindows(false)
            requireActivity().window.insetsController?.let { controller ->
                controller.show(android.view.WindowInsets.Type.statusBars())
                controller.systemBarsBehavior = android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to set immersive layout")
        }
    }

    private fun adjustSearchCardPosition() {
        try {
            var statusBarHeight = 0
            val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
            if (resourceId > 0) {
                statusBarHeight = resources.getDimensionPixelSize(resourceId)
            }
            if (statusBarHeight > 0) {
                (binding.searchCard.layoutParams as? androidx.coordinatorlayout.widget.CoordinatorLayout.LayoutParams)?.let { params ->
                    params.topMargin = statusBarHeight + (16 * resources.displayMetrics.density + 0.5f).toInt()
                    binding.searchCard.layoutParams = params
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to adjust search card position")
        }
    }

    private fun initMap(savedInstanceState: Bundle?) {
        try {
            binding.mapView.onCreate(savedInstanceState)
            mapDelegate.initMap(binding.mapView, requireContext())
            aMap = mapDelegate.aMap
            watchMapLoading()
        } catch (e: Exception) {
            Timber.e(e, "Failed to initialize map")
            UIFeedbackHelper.showToast(requireContext(), getString(R.string.map_init_failed))
        }
    }

    /**
     * 底图需要有效的高德 Key 才能加载。Key 缺失或鉴权失败时底图会一直停留在灰白网格，
     * 这里在超时后给出明确提示，避免被误认为界面异常。
     */
    private fun watchMapLoading() {
        aMap.setOnMapLoadedListener {
            isMapLoaded = true
            // 底图样式的文字开关在首次渲染后可能被样式加载重置，加载完成后再应用一次
            com.mockloc.core.utils.MapLanguage.apply(aMap, requireContext())
            binding.mapStatusCard.visibility = View.GONE
        }

        if (!hasAmapKey()) {
            showMapUnavailable()
            return
        }

        binding.root.postDelayed({
            if (!isMapLoaded) showMapUnavailable()
        }, MAP_LOAD_TIMEOUT_MS)
    }

    private fun hasAmapKey(): Boolean {
        val key = com.mockloc.BuildConfig.AMAP_API_KEY
        return key.isNotBlank() && !key.startsWith("YOUR_")
    }

    private fun showMapUnavailable() {
        if (isMapLoaded) return
        binding.mapStatusCard.visibility = View.VISIBLE
        binding.mapStatusMessage.text =
            getString(if (hasAmapKey()) R.string.map_unavailable_short else R.string.map_unavailable_message)
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { mapViewModel.mapState.collect { mapDelegate.updateMapUI(it, binding) } }
                launch { viewModel.searchState.collect { updateSearchUI(it) } }
                launch { simulationViewModel.simulationState.collect { simulationDelegate.updateSimulationUI(it, initializer.currentTabMode) } }
                launch {
                    routeViewModel.routeState.collect { state ->
                        routeEditDelegate.updateRouteUI(state)
                        simulationViewModel.updateRouteStateOverlay(state.isRouteMode, state.playbackState.isPlaying)
                    }
                }
                launch { simulationViewModel.simulationControlEvents.collect { simulationDelegate.handleSimulationControlEvent(it) } }
                launch { viewModel.favoriteResult.collect { UIFeedbackHelper.showToast(requireContext(), it) } }
            }
        }
    }

    private fun updateSearchUI(state: MainViewModel.SearchState) {
        binding.searchProgress.visibility = if (state.isLoading) View.VISIBLE else View.GONE
        if (state.isVisible && state.results.isNotEmpty()) {
            searchDelegate.updateResults(state.results)
        } else {
            searchDelegate.hideSearchResults()
        }
        searchDelegate.updateClearButtonVisibility()
    }

    private fun setupClickListeners() {
        binding.zoomInBtn.setOnClickListener { mapDelegate.animateCameraZoomIn() }
        binding.zoomOutBtn.setOnClickListener { mapDelegate.animateCameraZoomOut() }
        binding.locationBtn.setOnClickListener {
            mapViewModel.mapState.value.currentLocation?.let { mapDelegate.animateCameraToPosition(it) }
                ?: mapViewModel.initLocation()
        }
        binding.layerBtn.setOnClickListener { themeDelegate.showMapLayerDialog(aMap) }
        binding.inputCoordsBtn.setOnClickListener {
            dialogDelegate.showInputCoordsDialog { gcjLatLng ->
                mapViewModel.selectPosition(gcjLatLng, moveCamera = true)
                mapDelegate.updateLocationInfo(gcjLatLng, "", binding)
            }
        }
        binding.historyBtn.setOnClickListener { activityResultHandler.historyLauncher.launch(Intent(requireContext(), HistoryActivity::class.java)) }
        binding.favoriteBtn.setOnClickListener {
            mapViewModel.mapState.value.markedPosition?.let { viewModel.addToFavoriteAsync(it.latitude, it.longitude) }
                ?: UIFeedbackHelper.showToast(requireContext(), getString(R.string.toast_please_select_location))
        }
        binding.routeBtn.setOnClickListener { binding.panelTabs.getTabAt(1)?.select() }
        simulationDelegate.setupClickListeners()
        routeEditDelegate.setupClickListeners()
    }

    private fun applyNavTransition() {
        if (Build.VERSION.SDK_INT >= 34) {
            requireActivity().overrideActivityTransition(android.app.Activity.OVERRIDE_TRANSITION_OPEN, R.anim.slide_in_right, R.anim.slide_out_left)
        } else {
            @Suppress("DEPRECATION")
            requireActivity().overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left)
        }
    }

    override fun onResume() {
        super.onResume()

        if (_binding != null) {
            binding.mapView.onResume()

            if (!activityResultHandler.pendingPositionFromResult) {
                val restored = mapViewModel.restoreMapState()
                if (restored != null) {
                    mapDelegate.moveCamera(restored, mapViewModel.mapState.value.zoom)
                    Timber.d("onResume: restored map state $restored, zoom=${mapViewModel.mapState.value.zoom}")
                }
            }

            if (activityResultHandler.pendingPositionFromResult) {
                activityResultHandler.clearPendingPosition()
                Timber.d("onResume: skipping restoreMarkedPosition (from history/favorite)")
            } else {
                mapViewModel.restoreMarkedPosition()
            }

            if (::aMap.isInitialized) {
                val themedContext = com.mockloc.util.ThemeUtils.createThemedContext(requireContext()).first
                val isNight = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
                Timber.d("onResume: updating theme, isNight=$isNight")
                themeDelegate.handleThemeUpdate(aMap, themedContext)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        binding.mapView.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        binding.mapView.onSaveInstanceState(outState)
    }

    override fun onDestroyView() {
        super.onDestroyView()

        mapDelegate.clearListeners()
        simulationDelegate.cleanup()
        binding.fab.clearAnimation()
        binding.mapView.onDestroy()
        _binding = null
    }

    override fun onDestroy() {
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)

        val isNight = (newConfig.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        Timber.d("MainFragment configuration changed: isNight=$isNight")

        val newConfigContext = requireContext().createConfigurationContext(newConfig)
        val themedContext = com.mockloc.util.ThemeUtils.createThemedContext(newConfigContext).first
        themeDelegate.handleThemeUpdate(if (::aMap.isInitialized) aMap else null, themedContext)
    }
}
