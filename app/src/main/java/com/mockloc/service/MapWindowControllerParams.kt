package com.mockloc.service

import android.content.Context
import android.view.WindowManager
import com.mockloc.data.repository.SearchRepository
import kotlinx.coroutines.CoroutineScope

data class MapWindowControllerParams(
    val context: Context,
    val searchRepository: SearchRepository,
    val windowManager: WindowManager,
    val windowParams: WindowManager.LayoutParams,
    val serviceContext: Context,
    val serviceScope: CoroutineScope
)

interface MapWindowCallbacks {
    fun onSwitchToJoystick()
    fun onSwitchToHistory()
    fun onLocationSelected(lat: Double, lng: Double)
    fun getCurrentLocationGcj02(): Pair<Double, Double>
    fun isSimulating(): Boolean
    fun onStopSimulation()
    fun getSharedMapState(): LocationService.SharedMapState
}
