package com.mockloc.ui.main

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amap.api.maps.model.LatLng
import com.mockloc.core.common.SimulationState
import com.mockloc.core.service.LocationServiceConnector
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

class SimulationViewModel(application: Application, private val serviceConnector: LocationServiceConnector) : ViewModel() {

    private val _simulationState = MutableStateFlow(SimulationState())
    val simulationState: StateFlow<SimulationState> = _simulationState.asStateFlow()

    data class SimulationControlEvent(
        val eventType: EventType,
        val latitude: Double? = null,
        val longitude: Double? = null,
        val altitude: Float = 0f,
        val isTeleport: Boolean = false
    ) {
        enum class EventType {
            START_SIMULATION, STOP_SIMULATION, UPDATE_POSITION
        }
    }

    private val _simulationControlEvents = MutableSharedFlow<SimulationControlEvent>(extraBufferCapacity = 8)
    val simulationControlEvents: SharedFlow<SimulationControlEvent> = _simulationControlEvents.asSharedFlow()

    private val appLifecycleObserver = object : DefaultLifecycleObserver {
        override fun onStart(owner: LifecycleOwner) {
            super.onStart(owner)
            Timber.d("App entered foreground")
            hideRouteControlIfNeeded()
            hideJoystickIfNeeded()
        }

        override fun onStop(owner: LifecycleOwner) {
            super.onStop(owner)
            Timber.d("App entered background")
            showRouteControlIfNeeded()
            showJoystickIfNeeded()
        }
    }

    private var _routeStateForOverlay: RouteStateForOverlay = RouteStateForOverlay()

    data class RouteStateForOverlay(
        val isRouteMode: Boolean = false,
        val isPlaying: Boolean = false
    )

    fun updateRouteStateOverlay(isRouteMode: Boolean, isPlaying: Boolean) {
        _routeStateForOverlay = RouteStateForOverlay(isRouteMode = isRouteMode, isPlaying = isPlaying)
    }

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(appLifecycleObserver)
        Timber.d("Registered app lifecycle observer for route control window")

        viewModelScope.launch {
            serviceConnector.simulationState.collect { serviceState ->
                val localState = _simulationState.value
                if (localState != serviceState) {
                    Timber.d("Service simulationState 变化: $serviceState, 同步到本地")
                    _simulationState.update { local ->
                        local.copy(
                            isSimulating = serviceState.isSimulating,
                            isAutoMoving = serviceState.isAutoMoving,
                            speedMode = serviceState.speedMode,
                            currentSpeed = serviceState.currentSpeed,
                            error = serviceState.error
                        )
                    }
                }
            }
        }
    }

    private fun sendSimulationControlEvent(event: SimulationControlEvent) {
        if (!_simulationControlEvents.tryEmit(event)) {
            viewModelScope.launch { _simulationControlEvents.emit(event) }
        }
    }

    sealed class ConfirmResult {
        data class TeleportUpdate(val markedPosition: LatLng) : ConfirmResult()
        object StopSimulation : ConfirmResult()
        data class StartSimulation(val markedPosition: LatLng) : ConfirmResult()
        object Failed : ConfirmResult()
    }

    fun confirmSimulation(
        mapState: MapViewModel.MapState,
        prefsAltitude: Float
    ): ConfirmResult {
        val simulationState = _simulationState.value

        Timber.d("confirmSimulation called: isSimulating=${simulationState.isSimulating}, markedPosition=${mapState.markedPosition}, isPositionPending=${mapState.isPositionPending}")

        return if (simulationState.isSimulating) {
            if (mapState.isPositionPending && mapState.markedPosition != null) {
                val marked = mapState.markedPosition
                sendSimulationControlEvent(
                    SimulationControlEvent(
                        eventType = SimulationControlEvent.EventType.UPDATE_POSITION,
                        latitude = marked.latitude,
                        longitude = marked.longitude,
                        altitude = prefsAltitude,
                        isTeleport = true
                    )
                )

                Timber.d("Clearing markedPosition after position update")
                Timber.d("传送到新位置: $marked")
                ConfirmResult.TeleportUpdate(marked)
            } else {
                sendSimulationControlEvent(
                    SimulationControlEvent(
                        eventType = SimulationControlEvent.EventType.STOP_SIMULATION
                    )
                )

                _simulationState.update { state ->
                    state.copy(isSimulating = false)
                }
                Timber.d("停止模拟")
                ConfirmResult.StopSimulation
            }
        } else {
            if (mapState.markedPosition != null) {
                val marked = mapState.markedPosition
                Timber.d("Starting simulation at: $marked")
                sendSimulationControlEvent(
                    SimulationControlEvent(
                        eventType = SimulationControlEvent.EventType.START_SIMULATION,
                        latitude = marked.latitude,
                        longitude = marked.longitude,
                        altitude = prefsAltitude
                    )
                )

                _simulationState.update { state ->
                    state.copy(isSimulating = true)
                }

                Timber.d("启动模拟: $marked")
                ConfirmResult.StartSimulation(marked)
            } else {
                Timber.w("❌ 未选择位置，无法启动模拟 (markedPosition is null)")
                ConfirmResult.Failed
            }
        }
    }

    fun updateSpeedMode(mode: String) {
        _simulationState.update { state ->
            state.copy(speedMode = mode)
        }
        serviceConnector.execute { setSpeedMode(mode) }
        Timber.d("更新速度模式: $mode")
    }

    fun bindService() {
        serviceConnector.bind()
    }

    fun unbindService() {
        serviceConnector.unbind()
    }

    fun showRouteControlIfNeeded() {
        if (_routeStateForOverlay.isRouteMode && _routeStateForOverlay.isPlaying) {
            serviceConnector.execute { showRouteControlWindow() }
            Timber.d("Showing route control window for background control")
        }
    }

    fun hideRouteControlIfNeeded() {
        if (_routeStateForOverlay.isRouteMode) {
            serviceConnector.execute { hideRouteControlWindow() }
            Timber.d("Hiding route control window when returning to foreground")
        }
    }

    private fun showJoystickIfNeeded() {
        val isRouteMode = _routeStateForOverlay.isRouteMode
        val isSimulating = _simulationState.value.isSimulating
        Timber.d("🔍 showJoystickIfNeeded: isRouteMode=$isRouteMode, isSimulating=$isSimulating")

        if (!isRouteMode && isSimulating) {
            serviceConnector.execute { showFloatingWindow() }
            Timber.d("✅ Showing joystick window for background control (single-point mode)")
        } else {
            Timber.w("❌ Not showing joystick: isRouteMode=$isRouteMode, isSimulating=$isSimulating")
        }
    }

    private fun hideJoystickIfNeeded() {
        if (!_routeStateForOverlay.isRouteMode) {
            serviceConnector.execute { hideFloatingWindow() }
            Timber.d("Hiding joystick window when returning to foreground (single-point mode)")
        }
    }

    fun startRouteSimulation(latitude: Double, longitude: Double) {
        Timber.d("🚀 startRouteSimulation called: lat=$latitude, lng=$longitude")
        sendSimulationControlEvent(
            SimulationControlEvent(
                eventType = SimulationControlEvent.EventType.START_SIMULATION,
                latitude = latitude,
                longitude = longitude
            )
        )
        _simulationState.update { it.copy(isSimulating = true) }
    }

    val connectionState = serviceConnector.connectionState

    fun getServiceConnector(): LocationServiceConnector = serviceConnector

    override fun onCleared() {
        super.onCleared()
        ProcessLifecycleOwner.get().lifecycle.removeObserver(appLifecycleObserver)
        Timber.d("Removed app lifecycle observer")
        Timber.d("SimulationViewModel cleared")
    }
}
