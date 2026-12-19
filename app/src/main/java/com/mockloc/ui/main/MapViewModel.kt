package com.mockloc.ui.main

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.amap.api.location.AMapLocation
import com.amap.api.location.AMapLocationClient
import com.amap.api.location.AMapLocationClientOption
import com.amap.api.maps.model.LatLng
import com.mockloc.core.service.LocationServiceConnector
import com.mockloc.util.PrefsConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import timber.log.Timber

class MapViewModel(application: Application, private val serviceConnector: LocationServiceConnector) : ViewModel() {

    private val context: Context = application.applicationContext

    data class MapState(
        val center: LatLng? = null,
        val zoom: Float = 15f,
        val markedPosition: LatLng? = null,
        val isPositionPending: Boolean = false,
        val currentLocation: LatLng? = null,
        val address: String = "",
        val shouldMoveCamera: Boolean = false,
        val shouldMoveToCurrentLocation: Boolean = false
    )

    private val _mapState = MutableStateFlow(MapState())
    val mapState: StateFlow<MapState> = _mapState.asStateFlow()

    private var locationClient: AMapLocationClient? = null
    private val prefs: SharedPreferences = context.getSharedPreferences(PrefsConfig.MAP_STATE, Context.MODE_PRIVATE)
    private val settingsPrefs: SharedPreferences = context.getSharedPreferences(PrefsConfig.SETTINGS, Context.MODE_PRIVATE)
    val prefsAltitude: Float
        get() = settingsPrefs.getFloat(PrefsConfig.Settings.KEY_ALTITUDE, 0f)

    private var locationTimeoutJob: Job? = null

    val connectionState = serviceConnector.connectionState

    companion object {
        private const val LOCATION_TIMEOUT_MS = 10000L
    }

    init {
        viewModelScope.launch {
            serviceConnector.sharedMapState.collect { sharedState ->
                if (sharedState.centerLat > 0 && sharedState.centerLng > 0) {
                    val sharedLatLng = LatLng(sharedState.centerLat, sharedState.centerLng)
                    val localLocation = _mapState.value.currentLocation
                    if (localLocation == null || localLocation.latitude != sharedLatLng.latitude || localLocation.longitude != sharedLatLng.longitude) {
                        _mapState.update { it.copy(currentLocation = sharedLatLng, shouldMoveToCurrentLocation = true) }
                    }
                }
            }
        }
    }

    fun initLocation() {
        try {
            locationTimeoutJob?.cancel()

            locationClient?.stopLocation()
            locationClient?.onDestroy()

            locationClient = AMapLocationClient(context)
            locationClient?.setLocationOption(AMapLocationClientOption().apply {
                locationMode = AMapLocationClientOption.AMapLocationMode.Hight_Accuracy
                isOnceLocation = true
                isNeedAddress = true
                httpTimeOut = LOCATION_TIMEOUT_MS
            })

            locationClient?.setLocationListener { location ->
                handleLocationResult(location)
            }

            locationClient?.startLocation()
            Timber.d("定位客户端已初始化，超时时间: ${LOCATION_TIMEOUT_MS}ms")

            locationTimeoutJob = viewModelScope.launch {
                delay(LOCATION_TIMEOUT_MS)
                if (_mapState.value.currentLocation == null) {
                    Timber.w("定位超时，使用默认位置或上次缓存的位置")
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "初始化定位客户端失败")
        }
    }

    private fun handleLocationResult(location: AMapLocation?) {
        locationTimeoutJob?.cancel()
        locationTimeoutJob = null

        if (location != null && location.errorCode == 0) {
            val latLng = LatLng(location.latitude, location.longitude)
            Timber.d("定位成功: ${latLng.latitude}, ${latLng.longitude}")

            _mapState.update { state ->
                state.copy(
                    currentLocation = latLng,
                    address = location.address ?: "",
                    zoom = 15f,
                    shouldMoveToCurrentLocation = true
                )
            }
        } else {
            Timber.e("定位失败: ${location?.errorInfo}")
        }
    }

    fun resetShouldMoveToCurrentLocation() {
        _mapState.update { if (it.shouldMoveToCurrentLocation) it.copy(shouldMoveToCurrentLocation = false) else it }
    }

    fun saveMapState(center: LatLng? = null, zoom: Float? = null) {
        val currentState = _mapState.value
        val centerToSave = center ?: currentState.center
        val zoomToSave = zoom ?: currentState.zoom

        _mapState.update { state ->
            state.copy(
                center = centerToSave,
                zoom = zoomToSave
            )
        }

        val markedPos = currentState.markedPosition
        serviceConnector.execute {
            updateSharedMapState(
                centerLat = centerToSave?.latitude ?: 0.0,
                centerLng = centerToSave?.longitude ?: 0.0,
                zoom = zoomToSave,
                markedLat = markedPos?.latitude,
                markedLng = markedPos?.longitude
            )
        }

        prefs.edit().apply {
            centerToSave?.let {
                putFloat(PrefsConfig.MapState.KEY_LATITUDE, it.latitude.toFloat())
                putFloat(PrefsConfig.MapState.KEY_LONGITUDE, it.longitude.toFloat())
            }
            putFloat(PrefsConfig.MapState.KEY_ZOOM, zoomToSave)

            currentState.markedPosition?.let {
                putFloat(PrefsConfig.MapState.KEY_MARKED_LAT, it.latitude.toFloat())
                putFloat(PrefsConfig.MapState.KEY_MARKED_LNG, it.longitude.toFloat())
            }

            apply()
        }
        Timber.d("地图状态已保存: center=$centerToSave, zoom=$zoomToSave")
    }

    fun restoreMapState(): LatLng? {
        return try {
            // ✅ 修复崩溃：添加类型安全检查，防止 ClassCastException
            val lat = prefs.getFloat(PrefsConfig.MapState.KEY_LATITUDE, -1f)
            val lng = prefs.getFloat(PrefsConfig.MapState.KEY_LONGITUDE, -1f)
            val zoom = prefs.getFloat(PrefsConfig.MapState.KEY_ZOOM, 15f)

            if (lat > 0 && lng > 0) {
                val center = LatLng(lat.toDouble(), lng.toDouble())
                _mapState.update { state ->
                    state.copy(center = center, zoom = zoom)
                }
                Timber.d("恢复地图状态: $center, zoom=$zoom")
                center
            } else {
                // ✅ 修复：首次启动默认 zoom=15，符合设计要求
                val chinaCenter = LatLng(35.8617, 104.1954)
                _mapState.update { state ->
                    state.copy(center = chinaCenter, zoom = 15f)
                }
                Timber.d("显示默认视图: 中国地图（zoom=15）")
                chinaCenter
            }
        } catch (e: ClassCastException) {
            // ✅ 如果数据类型不匹配（String vs Float），清除旧数据并返回默认值
            Timber.w(e, "地图状态数据类型错误，清除旧数据")
            prefs.edit().remove(PrefsConfig.MapState.KEY_LATITUDE)
                .remove(PrefsConfig.MapState.KEY_LONGITUDE)
                .remove(PrefsConfig.MapState.KEY_ZOOM)
                .remove(PrefsConfig.MapState.KEY_MARKED_LAT)
                .remove(PrefsConfig.MapState.KEY_MARKED_LNG)
                .apply()
            
            // ✅ 修复：返回默认中国中心点，zoom=15
            val chinaCenter = LatLng(35.8617, 104.1954)
            _mapState.update { state ->
                state.copy(center = chinaCenter, zoom = 15f)
            }
            chinaCenter
        } catch (e: Exception) {
            // ✅ 捕获其他异常，防止崩溃
            Timber.e(e, "恢复地图状态失败")
            // ✅ 修复：返回默认中国中心点，zoom=15
            val chinaCenter = LatLng(35.8617, 104.1954)
            _mapState.update { state ->
                state.copy(center = chinaCenter, zoom = 15f)
            }
            chinaCenter
        }
    }

    fun restoreMarkedPosition(): LatLng? {
        return try {
            // ✅ 修复崩溃：添加类型安全检查
            val lat = prefs.getFloat(PrefsConfig.MapState.KEY_MARKED_LAT, -1f)
            val lng = prefs.getFloat(PrefsConfig.MapState.KEY_MARKED_LNG, -1f)

            if (lat > 0 && lng > 0) {
                val marked = LatLng(lat.toDouble(), lng.toDouble())
                _mapState.update { state ->
                    state.copy(markedPosition = marked)
                }
                Timber.d("恢复标记位置: $marked")
                marked
            } else {
                null
            }
        } catch (e: ClassCastException) {
            // ✅ 如果数据类型不匹配，清除旧数据
            Timber.w(e, "标记位置数据类型错误，清除旧数据")
            prefs.edit().remove(PrefsConfig.MapState.KEY_MARKED_LAT)
                .remove(PrefsConfig.MapState.KEY_MARKED_LNG)
                .apply()
            null
        } catch (e: Exception) {
            Timber.e(e, "恢夏标记位置失败")
            null
        }
    }

    fun selectPosition(latLng: LatLng, moveCamera: Boolean = false, clearAddress: Boolean = true) {
        Timber.d("selectPosition called: latLng=$latLng, moveCamera=$moveCamera, clearAddress=$clearAddress")
        _mapState.update { state ->
            state.copy(
                markedPosition = latLng,
                isPositionPending = true,
                shouldMoveCamera = moveCamera,
                address = if (clearAddress) "" else state.address
            )
        }

        serviceConnector.execute {
            updateSharedMapState(
                centerLat = _mapState.value.center?.latitude ?: 0.0,
                centerLng = _mapState.value.center?.longitude ?: 0.0,
                zoom = _mapState.value.zoom,
                markedLat = latLng.latitude,
                markedLng = latLng.longitude
            )
        }

        prefs.edit().apply {
            putFloat(PrefsConfig.MapState.KEY_MARKED_LAT, latLng.latitude.toFloat())
            putFloat(PrefsConfig.MapState.KEY_MARKED_LNG, latLng.longitude.toFloat())
            apply()
        }

        Timber.d("selectPosition: markedPosition updated to $latLng")
    }

    fun updateLocationInfo(latLng: LatLng, address: String = "") {
        _mapState.update { state ->
            state.copy(
                currentLocation = latLng,
                address = address
            )
        }
    }

    fun clearPositionPending() {
        _mapState.update { state ->
            state.copy(isPositionPending = false)
        }
    }

    fun resetShouldMoveCamera() {
        _mapState.update { state ->
            if (state.shouldMoveCamera) state.copy(shouldMoveCamera = false) else state
        }
    }

    fun getServiceConnector(): LocationServiceConnector = serviceConnector

    override fun onCleared() {
        super.onCleared()
        locationClient?.stopLocation()
        locationClient?.onDestroy()
        locationClient = null
        Timber.d("MapViewModel cleared")
    }
}
