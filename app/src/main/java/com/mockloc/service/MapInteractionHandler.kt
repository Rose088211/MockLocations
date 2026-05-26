package com.mockloc.service

import android.content.Context
import androidx.core.content.ContextCompat
import com.amap.api.maps.model.LatLng
import com.mockloc.R
import com.mockloc.core.animation.AnimationManager
import com.mockloc.core.utils.MapUtils  // ✅ 冲突已解决（原 util/MapUtils 已重命名为 CoordConverter）
import com.mockloc.util.CoordConverter
import com.mockloc.util.PrefsConfig
import com.mockloc.util.UIFeedbackHelper
import timber.log.Timber

class MapInteractionHandler(
    private val context: Context,
    private val mapDelegate: MapUtils,
    private val callbacks: MapWindowCallbacks,
    private val getBtnGo: () -> android.widget.ImageButton?,
    private val setBtnGoPulseAnimator: (android.animation.ValueAnimator?) -> Unit,
    private val getBtnGoPulseAnimator: () -> android.animation.ValueAnimator?
) {
    var markedLatLng: LatLng? = null
        internal set
    var isPositionConfirmed = false
        internal set

    fun markMapPoint(latLng: LatLng) {
        markedLatLng = latLng

        val prefs = context.getSharedPreferences(PrefsConfig.MAP_STATE, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putFloat(PrefsConfig.MapState.KEY_MARKED_LAT, latLng.latitude.toFloat())
            putFloat(PrefsConfig.MapState.KEY_MARKED_LNG, latLng.longitude.toFloat())
            apply()
        }

        mapDelegate.replaceMarker(latLng, draggable = true)

        getBtnGoPulseAnimator()?.cancel()
        isPositionConfirmed = true
        val btnGo = getBtnGo()
        btnGo?.setImageResource(R.drawable.ic_fly)
        btnGo?.let { setBtnGoPulseAnimator(AnimationManager.pulseInfinite(it, 1200)) }
    }

    fun handleBtnGoClick() {
        val marked = markedLatLng

        if (marked != null) {
            getBtnGoPulseAnimator()?.cancel()

            if (!isPositionConfirmed) {
                val btnGo = getBtnGo()
                btnGo?.animate()
                    ?.scaleX(0.8f)
                    ?.scaleY(0.8f)
                    ?.setDuration(100)
                    ?.withEndAction {
                        btnGo?.setImageResource(R.drawable.ic_fly)
                        btnGo?.setColorFilter(ContextCompat.getColor(context, R.color.on_primary))
                        btnGo?.animate()
                            ?.scaleX(1f)
                            ?.scaleY(1f)
                            ?.setDuration(100)
                            ?.start()
                    }
                    ?.start()
            }

            val wgs = CoordConverter.gcj02ToWgs84(marked.longitude, marked.latitude)
            callbacks.onLocationSelected(wgs[1], wgs[0])
            UIFeedbackHelper.showToast(context, context.getString(R.string.toast_teleport_success))
            mapDelegate.animateCamera(marked)
            markedLatLng = null
            isPositionConfirmed = true
            getBtnGo()?.let { setBtnGoPulseAnimator(AnimationManager.pulseInfinite(it, 1200)) }
        } else {
            if (isPositionConfirmed) {
                stopSimulation()
                getBtnGoPulseAnimator()?.cancel()
                isPositionConfirmed = false
                getBtnGo()?.setImageResource(R.drawable.ic_position)
                UIFeedbackHelper.showToast(context, context.getString(R.string.toast_simulation_stopped))
            } else {
                UIFeedbackHelper.showToast(context, context.getString(R.string.toast_please_select_location_first))
            }
        }
    }

    fun resetMapCamera() {
        val (lat, lng) = callbacks.getCurrentLocationGcj02()
        if (lat != 0.0 || lng != 0.0) {
            mapDelegate.animateCamera(LatLng(lat, lng), 15f)
        }
    }

    fun restoreSimulationState() {
        try {
            val simulating = callbacks.isSimulating()
            Timber.d("恢复模拟状态: isSimulating=$simulating")

            if (simulating) {
                getBtnGoPulseAnimator()?.cancel()
                isPositionConfirmed = true
                getBtnGo()?.setImageResource(R.drawable.ic_fly)
                getBtnGo()?.let { setBtnGoPulseAnimator(AnimationManager.pulseInfinite(it, 1200)) }
            } else {
                getBtnGoPulseAnimator()?.cancel()
                isPositionConfirmed = false
                getBtnGo()?.setImageResource(R.drawable.ic_position)
                getBtnGo()?.let { setBtnGoPulseAnimator(AnimationManager.pulseInfinite(it, 2000)) }
            }
        } catch (e: Exception) {
            Timber.e(e, "恢复模拟状态失败")
        }
    }

    fun restoreMapState() {
        try {
            val sharedState = callbacks.getSharedMapState()
            if (sharedState.centerLat > 0 && sharedState.centerLng > 0) {
                val target = LatLng(sharedState.centerLat, sharedState.centerLng)
                mapDelegate.moveCamera(target, sharedState.zoom)
            }
            if (sharedState.hasMarkedPosition) {
                val markedPos = LatLng(sharedState.markedLat, sharedState.markedLng)
                markMapPoint(markedPos)
            }
            restoreSimulationState()
        } catch (e: Exception) {
            Timber.e(e, "恢复地图状态失败")
        }
    }

    private fun stopSimulation() {
        try {
            callbacks.onStopSimulation()
        } catch (e: Exception) {
            Timber.e(e, "悬浮窗地图：停止模拟失败")
        }
    }
}
