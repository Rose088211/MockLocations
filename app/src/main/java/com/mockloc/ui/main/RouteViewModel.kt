package com.mockloc.ui.main

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amap.api.maps.model.LatLng
import com.mockloc.core.common.AppResult
import com.mockloc.core.service.LocationServiceConnector
import com.mockloc.data.repository.RouteRepository
import com.mockloc.service.RoutePlaybackState
import com.mockloc.service.RoutePoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

class RouteViewModel(
    application: Application,
    private val serviceConnector: LocationServiceConnector,
    private val routeRepository: RouteRepository  // ✅ 修复 DI：通过构造函数注入 RouteRepository
) : ViewModel() {

    data class RouteState(
        val isRouteMode: Boolean = false,
        val routePoints: List<RoutePoint> = emptyList(),
        val playbackState: RoutePlaybackState = RoutePlaybackState(),
        val currentPlaybackPosition: LatLng? = null,
        val movementMode: MovementMode = MovementMode.WALK
    )

    enum class MovementMode {
        WALK,
        RUN,
        BIKE
    }

    private val _routeState = MutableStateFlow(RouteState())
    val routeState: StateFlow<RouteState> = _routeState.asStateFlow()

    // ✅ 修复 DI：routeRepository 已通过构造函数注入，不再手动创建
    // 之前 by lazy { RouteRepository(KoinJavaComponent.get(SavedRouteDao::class.java)) } 会创建重复实例

    init {
        viewModelScope.launch {
            serviceConnector.routePlaybackState.collect { servicePlayback ->
                val localPlayback = _routeState.value.playbackState
                if (localPlayback != servicePlayback) {
                    Timber.d("Service routePlaybackState 变化: isPlaying=${servicePlayback.isPlaying}, progress=${servicePlayback.progress}, 同步到本地")
                    _routeState.update { it.copy(playbackState = servicePlayback) }
                }
            }
        }
    }

    fun setRouteMode(enabled: Boolean) {
        _routeState.update { it.copy(isRouteMode = enabled) }
        if (!enabled) {
            serviceConnector.execute { stopRoute() }
            serviceConnector.execute { hideRouteControlWindow() }
        } else {
            serviceConnector.execute { hideFloatingWindow() }
        }
        Timber.d("Route mode: $enabled")
    }

    fun addRoutePoint(latLng: LatLng) {
        if (!_routeState.value.isRouteMode) return
        serviceConnector.execute { addRoutePoint(RoutePoint(latLng)) }
        val points = serviceConnector.query { getRoutePoints() }
        if (points != null) _routeState.update { it.copy(routePoints = points) }
    }

    fun removeLastRoutePoint() {
        serviceConnector.execute { removeLastRoutePoint() }
        val points = serviceConnector.query { getRoutePoints() }
        if (points != null) _routeState.update { it.copy(routePoints = points) }
    }

    fun removeRoutePointAt(index: Int) {
        serviceConnector.execute { removeRoutePointAt(index) }
        val points = serviceConnector.query { getRoutePoints() }
        if (points != null) _routeState.update { it.copy(routePoints = points) }
    }

    fun insertRoutePointAt(index: Int, latLng: LatLng) {
        serviceConnector.execute { insertRoutePointAt(index, RoutePoint(latLng)) }
        val points = serviceConnector.query { getRoutePoints() }
        if (points != null) _routeState.update { it.copy(routePoints = points) }
    }

    fun clearRoute() {
        serviceConnector.execute { clearRoute() }
        _routeState.update { it.copy(routePoints = emptyList(), playbackState = RoutePlaybackState()) }
    }

    fun toggleRoutePlayback(isSimulating: Boolean, startRouteSimulation: (Double, Double) -> Unit) {
        val state = serviceConnector.query { getRoutePlaybackState() } ?: RoutePlaybackState()
        if (state.isPlaying) {
            serviceConnector.execute { pauseRoute() }
        } else {
            val isFirstStart = !isSimulating && state.currentIndex == 0 && state.progress == 0f
            if (isFirstStart && _routeState.value.routePoints.size >= 2) {
                val firstPoint = _routeState.value.routePoints.first().latLng
                startRouteSimulation(firstPoint.latitude, firstPoint.longitude)
            }
            serviceConnector.execute { playRoute() }
        }
    }

    fun stopRoutePlayback() {
        Timber.d("stopRoutePlayback called")
        serviceConnector.execute { stopRoute() }
        Timber.d("Route playback stopped: isSimulating will be synced by Service")
    }

    fun setRouteLooping(loop: Boolean) {
        serviceConnector.execute { setRouteLooping(loop) }
    }

    fun setRouteSpeedMultiplier(multiplier: Float) {
        serviceConnector.execute { setRouteSpeedMultiplier(multiplier) }
    }

    fun toggleMovementMode() {
        val currentMode = _routeState.value.movementMode
        val nextMode = when (currentMode) {
            MovementMode.WALK -> MovementMode.RUN
            MovementMode.RUN -> MovementMode.BIKE
            MovementMode.BIKE -> MovementMode.WALK
        }
        _routeState.update { it.copy(movementMode = nextMode) }
        
        // ✅ 修复：通知 LocationService 更新运动模式
        val serviceMode = when (nextMode) {
            MovementMode.WALK -> com.mockloc.service.RoutePlaybackEngine.MovementMode.WALK
            MovementMode.RUN -> com.mockloc.service.RoutePlaybackEngine.MovementMode.RUN
            MovementMode.BIKE -> com.mockloc.service.RoutePlaybackEngine.MovementMode.BIKE
        }
        serviceConnector.execute { setRouteMovementMode(serviceMode) }
        
        Timber.d("Movement mode changed to: $nextMode")
    }

    fun saveRouteToDb(name: String) {
        val points = serviceConnector.query { getRoutePoints() } ?: emptyList()
        if (points.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val result = routeRepository.saveRoute(name, points)
            if (result is AppResult.Error) {
                Timber.e(result.exception, "Failed to save route")
            }
        }
    }

    fun loadRouteFromDb(group: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = routeRepository.loadRoute(group)
            when (result) {
                is AppResult.Success -> {
                    val points = result.data
                    if (points.isEmpty()) return@launch
                    serviceConnector.execute { setRoute(points) }
                    _routeState.update {
                        it.copy(routePoints = points, isRouteMode = true)
                    }
                    Timber.d("Route loaded: $group, ${points.size} points")
                }
                is AppResult.Error -> Timber.e(result.exception, "Failed to load route")
            }
        }
    }

    suspend fun getSavedRouteGroups(): List<String> {
        return routeRepository.getAllGroups()
    }

    fun getServiceConnector(): LocationServiceConnector = serviceConnector

    override fun onCleared() {
        super.onCleared()
        Timber.d("RouteViewModel cleared")
    }
}
