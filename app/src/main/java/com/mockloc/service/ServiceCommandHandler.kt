package com.mockloc.service

import android.content.Intent
import com.mockloc.util.CoordConverter
import timber.log.Timber

class ServiceCommandHandler(
    private val positionInjector: PositionInjector,
    private val simulationController: SimulationController,
    private val getAltitudeFromPrefs: () -> Double
) {

    fun handleActionStart(intent: Intent) {
        val latitude = intent.getDoubleExtra(LocationService.EXTRA_LATITUDE, 0.0)
        val longitude = intent.getDoubleExtra(LocationService.EXTRA_LONGITUDE, 0.0)
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
            Timber.e("Invalid coordinates in ACTION_START: lat=$latitude, lng=$longitude")
            return
        }
        positionInjector.updateAltitude(intent.getDoubleExtra(LocationService.EXTRA_ALTITUDE, getAltitudeFromPrefs()))
        val isGcj02 = intent.getBooleanExtra(LocationService.EXTRA_COORD_GCJ02, true)
        
        // ✅ 运行时断言：UI 层应该始终传递 isGcj02=true
        if (!isGcj02) {
            Timber.w("⚠️ Received isGcj02=false in ACTION_START, this should not happen from UI layer!")
        }
        
        if (isGcj02 && latitude != 0.0 && longitude != 0.0) {
            val wgs = CoordConverter.gcj02ToWgs84(longitude, latitude)
            simulationController.startSimulation(wgs[1], wgs[0])
        } else {
            simulationController.startSimulation(latitude, longitude)
        }
    }

    fun handleActionUpdate(intent: Intent) {
        val (curLat, curLng) = positionInjector.getCurrentPosition()
        val latitude = intent.getDoubleExtra(LocationService.EXTRA_LATITUDE, curLat)
        val longitude = intent.getDoubleExtra(LocationService.EXTRA_LONGITUDE, curLng)
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
            Timber.e("Invalid coordinates in ACTION_UPDATE: lat=$latitude, lng=$longitude")
            return
        }
        val isGcj02 = intent.getBooleanExtra(LocationService.EXTRA_COORD_GCJ02, true)
        
        // ✅ 运行时断言：UI 层应该始终传递 isGcj02=true
        if (!isGcj02) {
            Timber.w("⚠️ Received isGcj02=false in ACTION_UPDATE, this should not happen from UI layer!")
        }
        
        // ✅ 修复 Y15：统一走 SimulationController.setPositionWgs84() 路径
        // 之前在 positionLock 外单独调用 setLocation()，与 initLocationUpdateLoop 竞态
        // setPositionWgs84 内部持 positionLock，原子完成 updatePosition + setLocation
        val wgsLat: Double
        val wgsLng: Double
        if (isGcj02) {
            val wgs = CoordConverter.gcj02ToWgs84(longitude, latitude)
            wgsLat = wgs[1]
            wgsLng = wgs[0]
        } else {
            wgsLat = latitude
            wgsLng = longitude
        }
        val alt = intent.getDoubleExtra(LocationService.EXTRA_ALTITUDE, getAltitudeFromPrefs())
        positionInjector.updateAltitude(alt)
        simulationController.setPositionWgs84(wgsLat, wgsLng, alt)
    }
}
