package com.mockloc.ui.main.delegate

import android.view.View
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.amap.api.maps.AMap
import com.amap.api.maps.model.BitmapDescriptorFactory
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.Polyline
import com.amap.api.maps.model.PolylineOptions
import com.mockloc.R
import com.mockloc.databinding.FragmentMainBinding
import com.mockloc.ui.main.MainViewModel
import com.mockloc.ui.main.RouteViewModel
import com.mockloc.core.animation.AnimationManager
import timber.log.Timber

class RouteEditDelegate(
    private val fragment: Fragment,
    private val viewModel: MainViewModel,
    private val routeViewModel: RouteViewModel,
    private val binding: FragmentMainBinding
) {
    
    private var routePolyline: Polyline? = null
    private var routePointMarkers: MutableList<Marker> = mutableListOf()
    private var selectedPointIndex: Int = -1
    private var markerClickListenerSet = false

    private var lastRoutePointsHash: Int = 0
    
    fun updateRouteUI(state: RouteViewModel.RouteState) {
        val aMap = onGetAMap?.invoke() ?: return
        
        val pointsHash = state.routePoints.hashCode()
        if (pointsHash != lastRoutePointsHash) {
            lastRoutePointsHash = pointsHash
            clearRouteDisplay(aMap)
            
            if (state.routePoints.size >= 2) {
                val points = state.routePoints.map { it.latLng }
                routePolyline = aMap.addPolyline(PolylineOptions()
                    .addAll(points)
                    .width(8f)
                    .color(ContextCompat.getColor(fragment.requireContext(), R.color.primary))
                    .geodesic(true))
            }
            
            state.routePoints.forEachIndexed { index, point ->
                val label = when {
                    index == 0 -> fragment.getString(R.string.route_marker_start)
                    index == state.routePoints.size - 1 && state.routePoints.size > 1 -> fragment.getString(R.string.route_marker_end)
                    else -> "${index + 1}"
                }
                val bgColor = when {
                    index == 0 -> ContextCompat.getColor(fragment.requireContext(), R.color.route_point_start)
                    index == state.routePoints.size - 1 && state.routePoints.size > 1 -> ContextCompat.getColor(fragment.requireContext(), R.color.route_point_end)
                    else -> ContextCompat.getColor(fragment.requireContext(), R.color.route_point_middle)
                }
                val marker = aMap.addMarker(MarkerOptions()
                    .position(point.latLng)
                    .icon(createRoutePointIcon(label, bgColor))
                    .anchor(0.5f, 1.0f)
                    .draggable(false))
                
                routePointMarkers.add(marker)
            }
            
            if (!markerClickListenerSet) {
                setupMarkerClickListener(aMap)
                markerClickListenerSet = true
            }
        }
        
        val pointCount = state.routePoints.size
        binding.routePointCount.text = fragment.getString(R.string.route_point_count, pointCount)
        
        updatePlaybackUI(state)
    }
    
    private fun clearRouteDisplay(aMap: AMap) {
        routePolyline?.remove()
        routePolyline = null
        routePointMarkers.forEach { it.remove() }
        routePointMarkers.clear()
    }
    
    private fun setupMarkerClickListener(aMap: AMap) {
        aMap.setOnMarkerClickListener { clickedMarker ->
            val clickedIndex = routePointMarkers.indexOf(clickedMarker)
            if (clickedIndex >= 0) {
                showRoutePointEditButtons(clickedIndex)
                true
            } else {
                false
            }
        }
    }
    
    private fun updatePlaybackUI(state: RouteViewModel.RouteState) {
        val playback = state.playbackState
        
        if (playback.isPlaying) {
            binding.routePlayFabBtn.setImageResource(R.drawable.ic_stop)
            binding.routeProgressSection.visibility = View.VISIBLE
            binding.routeProgress.progress = (playback.progress * 100).toInt()
        } else {
            binding.routePlayFabBtn.setImageResource(R.drawable.ic_play)
            binding.routeProgressSection.visibility = View.VISIBLE
            binding.routeProgress.progress = (playback.progress * 100).toInt()
        }
        
        val loopColor = if (playback.isLooping) R.color.primary else R.color.text_hint
        binding.routeLoopBtn.imageTintList = android.content.res.ColorStateList.valueOf(
            ContextCompat.getColor(fragment.requireContext(), loopColor)
        )
        
        val movementIconRes = when (state.movementMode) {
            RouteViewModel.MovementMode.WALK -> R.drawable.ic_walk
            RouteViewModel.MovementMode.RUN -> R.drawable.ic_run
            RouteViewModel.MovementMode.BIKE -> R.drawable.ic_bike
        }
        binding.routeMovementModeBtn.setImageResource(movementIconRes)
    }
    
    fun showRoutePointEditButtons(index: Int) {
        hideRoutePointEditButtons()
        
        selectedPointIndex = index
        
        binding.routePointEditContainer.visibility = View.VISIBLE
        AnimationManager.slideUp(binding.routePointEditContainer, 200)
    }
    
    fun hideRoutePointEditButtons() {
        selectedPointIndex = -1
        binding.routePointEditContainer.visibility = View.GONE
    }
    
    fun deleteSelectedRoutePoint() {
        if (selectedPointIndex < 0) return
        
        val routeState = routeViewModel.routeState.value
        val pointCount = routeState.routePoints.size
        val pointLabel = when {
            selectedPointIndex == 0 -> fragment.getString(R.string.route_label_start)
            selectedPointIndex == pointCount - 1 -> fragment.getString(R.string.route_label_end)
            else -> fragment.getString(R.string.route_label_index, selectedPointIndex + 1)
        }
        
        routeViewModel.removeRoutePointAt(selectedPointIndex)
        hideRoutePointEditButtons()
        
        com.mockloc.util.UIFeedbackHelper.showToast(fragment.requireContext(), fragment.getString(R.string.toast_route_point_deleted, pointLabel))
    }
    
    private fun createRoutePointIcon(label: String, bgColor: Int): com.amap.api.maps.model.BitmapDescriptor {
        val dp = fragment.resources.displayMetrics.density
        val circleR = 10f * dp
        val tipH = 8f * dp
        val pad = 2f * dp
        val w = (circleR * 2 + pad * 2).toInt()
        val h = (circleR * 2 + tipH + pad * 2).toInt()
        val cx = w / 2f
        val cy = circleR + pad
        val tipY = cy + circleR + tipH

        val dist = tipY - cy
        val halfAngleRad = Math.asin((circleR / dist).toDouble())
        val halfAngleDeg = Math.toDegrees(halfAngleRad).toFloat()
        val rightX = cx + circleR * Math.sin(halfAngleRad).toFloat()
        val rightY = cy + circleR * Math.cos(halfAngleRad).toFloat()
        val leftX = cx - circleR * Math.sin(halfAngleRad).toFloat()
        val leftY = rightY

        val arcStart = 90f - halfAngleDeg
        val arcSweep = -(360f - halfAngleDeg * 2)

        val bitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

        val shape = android.graphics.Path()
        shape.moveTo(cx, tipY)
        val ctrl1x = cx
        val ctrl1y = tipY - (tipY - rightY) * 0.6f
        val ctrl2x = rightX - (rightX - cx) * 0.15f
        val ctrl2y = rightY + (rightY - cy) * 0.15f
        shape.cubicTo(ctrl1x, ctrl1y, ctrl2x, ctrl2y, rightX, rightY)
        shape.arcTo(android.graphics.RectF(cx - circleR, cy - circleR, cx + circleR, cy + circleR), arcStart, arcSweep)
        val ctrl3x = leftX + (leftX - cx) * (-0.15f)
        val ctrl3y = leftY + (leftY - cy) * 0.15f
        val ctrl4x = cx
        val ctrl4y = tipY - (tipY - leftY) * 0.6f
        shape.cubicTo(ctrl3x, ctrl3y, ctrl4x, ctrl4y, cx, tipY)
        shape.close()

        paint.color = bgColor
        canvas.drawPath(shape, paint)

        paint.style = android.graphics.Paint.Style.STROKE
        paint.strokeWidth = 1.5f * dp
        paint.color = 0x33FFFFFF
        canvas.drawPath(shape, paint)

        paint.style = android.graphics.Paint.Style.FILL
        paint.color = android.graphics.Color.WHITE
        paint.textSize = 11f * dp
        paint.textAlign = android.graphics.Paint.Align.CENTER
        paint.isFakeBoldText = true
        val fm = paint.fontMetrics
        val textY = cy - (fm.ascent + fm.descent) / 2f
        canvas.drawText(label, cx, textY, paint)

        return BitmapDescriptorFactory.fromBitmap(bitmap)
    }
    
    fun setupClickListeners() {
        binding.btnDeleteRoutePoint.setOnClickListener {
            deleteSelectedRoutePoint()
        }

        binding.btnCancelSelect.setOnClickListener {
            hideRoutePointEditButtons()
        }
    }

    var onGetAMap: (() -> AMap?)? = null
}
