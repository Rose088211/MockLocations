package com.mockloc.service

import android.content.SharedPreferences
import android.location.Criteria
import android.location.LocationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.mockloc.core.common.SimulationState
import com.mockloc.util.MapUtils
import com.mockloc.util.PrefsConfig
import timber.log.Timber

class SimulationController(
    private val serviceScope: CoroutineScope,
    private val positionInjector: PositionInjector,
    private val movementController: MovementController,
    private val prefs: SharedPreferences,
    private val positionLock: Mutex,
    private val _simulationState: MutableStateFlow<SimulationState>,
    private val _sharedMapState: MutableStateFlow<LocationService.SharedMapState>,
    private val onHideFloatingWindow: () -> Unit,
    private val onStopSelf: () -> Unit
) {

    @Volatile
    var isRunning = false
        internal set

    private var moveJob: Job? = null

    companion object {
        private const val DEFAULT_LOCATION_UPDATE_INTERVAL_MS = 100L
    }

    fun initLocationUpdateLoop() {
        moveJob?.cancel()
        moveJob = serviceScope.launch {
            var loopCount = 0
            while (isActive) {
                loopCount++
                val interval = prefs.getLong(PrefsConfig.Settings.KEY_LOCATION_UPDATE_INTERVAL, DEFAULT_LOCATION_UPDATE_INTERVAL_MS)
                delay(interval)
                if (isRunning) {
                    positionInjector.setLocation(LocationManager.NETWORK_PROVIDER, Criteria.ACCURACY_COARSE)
                    positionInjector.setLocation(LocationManager.GPS_PROVIDER, Criteria.ACCURACY_FINE)
                    if (loopCount % 10 == 0) Timber.d("位置更新循环 #$loopCount: isRunning=$isRunning")
                }
            }
        }
    }

    fun startSimulation(latitude: Double, longitude: Double) {
        serviceScope.launch(Dispatchers.IO) {
            positionLock.withLock {
                if (isRunning) { updateTargetLocation(latitude, longitude); return@withLock }
                if (!positionInjector.registerTestProviders()) {
                    Timber.e("startSimulation: registerTestProviders failed, cannot start")
                    _simulationState.update { it.copy(isSimulating = false) }
                    return@withLock
                }
                positionInjector.updatePosition(latitude, longitude)
                val networkOk = positionInjector.setLocation(LocationManager.NETWORK_PROVIDER, Criteria.ACCURACY_COARSE)
                val gpsOk = positionInjector.setLocation(LocationManager.GPS_PROVIDER, Criteria.ACCURACY_FINE)
                if (!networkOk || !gpsOk) {
                    Timber.e("startSimulation: setLocation failed (network=$networkOk, gps=$gpsOk), rolling back")
                    _simulationState.update { it.copy(isSimulating = false) }
                    return@withLock
                }
                isRunning = true
                LocationService.setStaticRunning(true)
                _simulationState.update { it.copy(isSimulating = true) }
                if (moveJob?.isActive != true) initLocationUpdateLoop()
                saveLastLocation()
            }
        }
    }

    fun stopSimulation() {
        serviceScope.launch(Dispatchers.IO) {
            positionLock.withLock {
                if (!isRunning) return@withLock
                isRunning = false
                LocationService.setStaticRunning(false)
                _simulationState.update { it.copy(isSimulating = false, isAutoMoving = false) }
                moveJob?.cancel()
                movementController.cancelAutoMove()
                positionInjector.removeTestProviders()
                onHideFloatingWindow()
                onStopSelf()
            }
        }
    }

    fun stopRoute() {
        serviceScope.launch(Dispatchers.IO) {
            positionLock.withLock {
                if (!isRunning) return@withLock
                isRunning = false
                LocationService.setStaticRunning(false)
                _simulationState.update { it.copy(isSimulating = false, isAutoMoving = false) }
                moveJob?.cancel()
                movementController.cancelAutoMove()
                positionInjector.removeTestProviders()
                onHideFloatingWindow()
                Timber.d("Route stopped, all states reset")
            }
        }
    }

    fun setPositionWgs84(lat: Double, lng: Double, alt: Double) {
        serviceScope.launch(Dispatchers.IO) {
            positionLock.withLock {
                if (!isRunning) {
                    if (!positionInjector.registerTestProviders()) {
                        Timber.e("setPositionWgs84: registerTestProviders failed, cannot start")
                        _simulationState.update { it.copy(isSimulating = false) }
                        return@withLock
                    }
                    positionInjector.updatePosition(lat, lng, alt)
                    val networkOk = positionInjector.setLocation(LocationManager.NETWORK_PROVIDER, Criteria.ACCURACY_COARSE)
                    val gpsOk = positionInjector.setLocation(LocationManager.GPS_PROVIDER, Criteria.ACCURACY_FINE)
                    if (!networkOk || !gpsOk) {
                        Timber.e("setPositionWgs84: setLocation failed (network=$networkOk, gps=$gpsOk), rolling back")
                        positionInjector.removeTestProviders()
                        _simulationState.update { it.copy(isSimulating = false) }
                        return@withLock
                    }
                    isRunning = true
                    LocationService.setStaticRunning(true)
                    _simulationState.update { it.copy(isSimulating = true) }
                    if (moveJob?.isActive != true) initLocationUpdateLoop()
                    saveLastLocation()
                } else {
                    positionInjector.updatePosition(lat, lng, alt)
                    positionInjector.setLocation(LocationManager.NETWORK_PROVIDER, Criteria.ACCURACY_COARSE)
                    positionInjector.setLocation(LocationManager.GPS_PROVIDER, Criteria.ACCURACY_FINE)
                }
            }
        }
    }

    fun updatePlaybackPosition(gcjLng: Double, gcjLat: Double, alt: Double, bearing: Float) {
        _sharedMapState.update { it.copy(centerLat = gcjLat, centerLng = gcjLng) }
        serviceScope.launch(Dispatchers.IO) {
            val wgs = MapUtils.gcj02ToWgs84(gcjLng, gcjLat)
            if (kotlin.math.abs(wgs[1]) > 90 || kotlin.math.abs(wgs[0]) > 180) return@launch
            positionInjector.updatePosition(wgs[1], wgs[0], alt)
            positionInjector.updateBearing(bearing)
        }
    }

    fun updateTargetLocation(latitude: Double, longitude: Double) = positionInjector.updatePosition(latitude, longitude)

    fun cancelMoveJob() { moveJob?.cancel() }

    private fun saveLastLocation() {
        try {
            val (lat, lng, alt) = positionInjector.getPositionTriple()
            val gcj = MapUtils.wgs84ToGcj02(lng, lat)
            prefs.edit()
                .putString(PrefsConfig.Settings.KEY_LAST_LAT, gcj[1].toString())
                .putString(PrefsConfig.Settings.KEY_LAST_LNG, gcj[0].toString())
                .putString(PrefsConfig.Settings.KEY_LAST_ALT, alt.toString())
                .apply()
        } catch (e: Exception) { Timber.e(e, "Failed to save last location") }
    }
}
