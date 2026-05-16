package com.mockloc.ui.main.delegate

import android.Manifest
import android.content.pm.PackageManager
import android.view.View
import android.animation.ObjectAnimator
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.chip.Chip
import com.mockloc.R
import com.mockloc.databinding.FragmentMainBinding
import com.mockloc.core.common.SimulationState
import com.mockloc.service.LocationService
import com.mockloc.ui.main.MainViewModel
import com.mockloc.ui.main.MapViewModel
import com.mockloc.ui.main.SimulationViewModel
import com.mockloc.ui.main.RouteViewModel
import com.mockloc.core.animation.AnimationManager
import com.mockloc.util.UIFeedbackHelper
import timber.log.Timber

class SimulationDelegate(
    private val fragment: Fragment,
    private val viewModel: MainViewModel,
    private val mapViewModel: MapViewModel,
    private val simulationViewModel: SimulationViewModel,
    private val routeViewModel: RouteViewModel,
    private val binding: FragmentMainBinding
) {
    
    private var idlePulseAnimator: ObjectAnimator? = null

    var onUpdateMarker: ((latLng: com.amap.api.maps.model.LatLng, moveCamera: Boolean) -> Unit)? = null
    var onSaveToHistory: ((latitude: Double, longitude: Double) -> Unit)? = null

    fun setupClickListeners() {
        binding.fab.setOnClickListener {
            if (currentTabMode == 0) {
                toggleSimulation()
            } else {
                toggleRoutePlaybackFromFab()
            }
        }

        binding.routePlayFabBtn.setOnClickListener {
            if (routeViewModel.routeState.value.routePoints.size < 2) {
                UIFeedbackHelper.showToast(fragment.requireContext(), fragment.getString(R.string.toast_need_at_least_2_points))
                return@setOnClickListener
            }
            routeViewModel.toggleRoutePlayback(
                isSimulating = simulationViewModel.simulationState.value.isSimulating,
                startRouteSimulation = { lat, lng -> simulationViewModel.startRouteSimulation(lat, lng) }
            )
        }

        binding.routeSpeedFabBtn.setOnClickListener {
            val currentSpeed = routeViewModel.routeState.value.playbackState.speedMultiplier
            val nextSpeed = when (currentSpeed) {
                1f -> 2f
                2f -> 4f
                4f -> 0.5f
                else -> 1f
            }
            routeViewModel.setRouteSpeedMultiplier(nextSpeed)
            UIFeedbackHelper.showToast(fragment.requireContext(), fragment.getString(R.string.toast_speed_changed, nextSpeed))
        }

        binding.routeStopFabBtn.setOnClickListener {
            routeViewModel.stopRoutePlayback()
        }

        binding.speed05x.setOnClickListener {
            routeViewModel.setRouteSpeedMultiplier(0.5f)
            updateSpeedChipSelection(binding.speed05x)
        }
        binding.speed1x.setOnClickListener {
            routeViewModel.setRouteSpeedMultiplier(1f)
            updateSpeedChipSelection(binding.speed1x)
        }
        binding.speed2x.setOnClickListener {
            routeViewModel.setRouteSpeedMultiplier(2f)
            updateSpeedChipSelection(binding.speed2x)
        }
        binding.speed4x.setOnClickListener {
            routeViewModel.setRouteSpeedMultiplier(4f)
            updateSpeedChipSelection(binding.speed4x)
        }

        binding.routeLoopBtn.setOnClickListener {
            val isLooping = !routeViewModel.routeState.value.playbackState.isLooping
            routeViewModel.setRouteLooping(isLooping)
        }

        binding.routeMovementModeBtn.setOnClickListener {
            routeViewModel.toggleMovementMode()
        }

        binding.routeClearBtn.setOnClickListener {
            routeViewModel.clearRoute()
        }
    }

    fun startSimulation(latitude: Double, longitude: Double, altitude: Float) {
        try {
            Timber.d("startSimulation called: lat=$latitude, lng=$longitude, alt=$altitude")
            onSaveToHistory?.invoke(latitude, longitude)

            Timber.d("Starting simulation: lat=$latitude, lng=$longitude (GCJ-02)")

            com.mockloc.service.ServiceCommandHelper.sendStart(
                fragment.requireContext(), latitude, longitude, altitude.toDouble(), isGcj02 = true
            )

            onUpdateMarker?.invoke(com.amap.api.maps.model.LatLng(latitude, longitude), true)

            val wgs84 = com.mockloc.util.MapUtils.gcj02ToWgs84(longitude, latitude)
            Timber.d("Red marker (GCJ-02): ($latitude, $longitude)")
            Timber.d("Blue dot expected (WGS-84 injected): (${wgs84[1]}, ${wgs84[0]})")

            UIFeedbackHelper.showToast(fragment.requireContext(), fragment.getString(R.string.toast_simulation_started))
        } catch (e: Exception) {
            Timber.e(e, "启动模拟失败")
            UIFeedbackHelper.showToast(fragment.requireContext(), fragment.getString(R.string.toast_simulation_start_failed, e.message))
        }
    }

    fun stopSimulation() {
        try {
            com.mockloc.service.ServiceCommandHelper.sendStop(fragment.requireContext())
            UIFeedbackHelper.showToast(fragment.requireContext(), fragment.getString(R.string.toast_simulation_stopped))
        } catch (e: Exception) {
            Timber.e(e, "停止模拟失败")
            UIFeedbackHelper.showToast(fragment.requireContext(), fragment.getString(R.string.toast_simulation_stop_failed, e.message))
        }
    }

    fun teleportToPosition(latitude: Double, longitude: Double, altitude: Float) {
        try {
            com.mockloc.service.ServiceCommandHelper.sendUpdate(
                fragment.requireContext(), latitude, longitude, altitude.toDouble(), isGcj02 = true
            )
            onUpdateMarker?.invoke(com.amap.api.maps.model.LatLng(latitude, longitude), true)
            UIFeedbackHelper.showToast(fragment.requireContext(), fragment.getString(R.string.toast_teleport_success))
        } catch (e: Exception) {
            Timber.e(e, "传送失败")
            UIFeedbackHelper.showToast(fragment.requireContext(), fragment.getString(R.string.toast_teleport_failed, e.message))
        }
    }

    fun updatePosition(latitude: Double, longitude: Double, altitude: Float) {
        try {
            com.mockloc.service.ServiceCommandHelper.sendUpdate(
                fragment.requireContext(), latitude, longitude, altitude.toDouble(), isGcj02 = false
            )
            onUpdateMarker?.invoke(com.amap.api.maps.model.LatLng(latitude, longitude), true)
        } catch (e: Exception) {
            Timber.e(e, "更新位置失败")
            UIFeedbackHelper.showToast(fragment.requireContext(), fragment.getString(R.string.toast_update_location_failed, e.message))
        }
    }

    fun handleSimulationControlEvent(event: SimulationViewModel.SimulationControlEvent) {
        Timber.d("handleSimulationControlEvent: eventType=${event.eventType}")
        when (event.eventType) {
            SimulationViewModel.SimulationControlEvent.EventType.START_SIMULATION -> {
                val lat = event.latitude
                val lng = event.longitude
                if (lat == null || lng == null) {
                    Timber.w("START_SIMULATION event missing coordinates: lat=$lat, lng=$lng")
                    return
                }
                startSimulation(lat, lng, event.altitude)
            }
            SimulationViewModel.SimulationControlEvent.EventType.STOP_SIMULATION -> {
                stopSimulation()
            }
            SimulationViewModel.SimulationControlEvent.EventType.UPDATE_POSITION -> {
                val lat = event.latitude
                val lng = event.longitude
                if (lat == null || lng == null) {
                    Timber.w("UPDATE_POSITION event missing coordinates: lat=$lat, lng=$lng")
                    return
                }
                teleportToPosition(lat, lng, event.altitude)
                onSaveToHistory?.invoke(lat, lng)
            }
        }
    }
    
    fun updateSimulationUI(state: SimulationState, currentTabMode: Int) {
        if (state.isSimulating) {
            binding.fab.setImageResource(R.drawable.ic_fly)
            binding.fab.imageTintList = null
            idlePulseAnimator?.cancel()
            idlePulseAnimator = null
            binding.statusText.text = "模拟中"
        } else {
            binding.fab.setImageResource(R.drawable.ic_position)
            binding.fab.imageTintList = null
            if (idlePulseAnimator == null) {
                idlePulseAnimator = AnimationManager.pulseInfinite(binding.fab, 2000)
            }
            binding.statusText.text = "未模拟"
        }
    }
    
    fun cleanup() {
        idlePulseAnimator?.cancel()
        idlePulseAnimator = null
    }
    
    fun toggleSimulation() {
        if (ContextCompat.checkSelfPermission(fragment.requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            onPermissionCheckNeeded?.invoke()
            return
        }
        
        val mapState = mapViewModel.mapState.value
        val simState = simulationViewModel.simulationState.value
        
        if (!simState.isSimulating && mapState.markedPosition == null) {
            UIFeedbackHelper.showToast(fragment.requireContext(), fragment.getString(R.string.toast_please_select_location))
            return
        }

        when (val result = simulationViewModel.confirmSimulation(mapState, mapViewModel.prefsAltitude)) {
            is SimulationViewModel.ConfirmResult.TeleportUpdate -> {
                mapViewModel.clearPositionPending()
            }
            is SimulationViewModel.ConfirmResult.StartSimulation -> {
                mapViewModel.clearPositionPending()
            }
            is SimulationViewModel.ConfirmResult.StopSimulation -> {
            }
            is SimulationViewModel.ConfirmResult.Failed -> {
            }
        }
    }
    
    fun toggleRoutePlaybackFromFab() {
        val routeState = routeViewModel.routeState.value
        
        if (routeState.routePoints.size < 2) {
            UIFeedbackHelper.showToast(fragment.requireContext(), fragment.getString(R.string.toast_need_at_least_2_points))
            return
        }
        
        routeViewModel.toggleRoutePlayback(
            isSimulating = simulationViewModel.simulationState.value.isSimulating,
            startRouteSimulation = { lat, lng -> simulationViewModel.startRouteSimulation(lat, lng) }
        )
    }
    
    fun updateSpeedChipSelection(selected: Chip) {
        listOf(binding.speed05x, binding.speed1x, binding.speed2x, binding.speed4x).forEach {
            it.isChecked = (it == selected)
        }
    }
    
    var onPermissionCheckNeeded: (() -> Unit)? = null
    var currentTabMode: Int = 0
}
