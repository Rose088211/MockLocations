package com.mockloc.ui.main.delegate

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.amap.api.maps.AMap
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.model.BitmapDescriptorFactory
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MarkerOptions
import com.mockloc.R
import com.mockloc.ui.main.MainViewModel
import com.mockloc.ui.main.MapViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

class MapDelegate(
    private val lifecycleOwner: LifecycleOwner,
    private val mapViewModel: MapViewModel,
    private val mainViewModel: MainViewModel,
    private val themeDelegate: ThemeDelegate,
    private val onMapClickSinglePoint: (LatLng) -> Unit,
    private val onLocationInfoUpdate: (LatLng, String) -> Unit
) {

    lateinit var aMap: AMap
        private set

    private var currentMarker: Marker? = null
    private var isMapDragging = false

    private var lastCameraMoveTime = 0L
    private val CAMERA_MOVE_THROTTLE_MS = 500L

    private var lastGeocodeTime = 0L
    private val GEOCODE_THROTTLE_MS = 3000L

    private var lastLatText: String? = null
    private var lastLngText: String? = null
    private var lastAddressText: String? = null

    fun initMap(mapView: com.amap.api.maps.MapView, context: Context) {
        aMap = mapView.map
        com.mockloc.core.utils.MapLanguage.apply(aMap, context)
        Timber.d("AMap instance obtained successfully")

        themeDelegate.updateMapTypeForNightMode(aMap)

        aMap.showIndoorMap(false)
        aMap.myLocationStyle = com.amap.api.maps.model.MyLocationStyle().apply {
            // 仅展示蓝点，不做跟随/旋转动画，降低模拟过程中的重绘开销
            myLocationType(com.amap.api.maps.model.MyLocationStyle.LOCATION_TYPE_SHOW)
            showMyLocation(true)
            interval(1000L)
            strokeColor(R.color.primary)
            radiusFillColor(ContextCompat.getColor(context, R.color.location_accuracy_fill))
            strokeWidth(2f)
        }
        aMap.isMyLocationEnabled = true
        Timber.d("My location layer enabled with LOCATION_TYPE_LOCATION_ROTATE_NO_CENTER")

        themeDelegate.updateMapTypeForNightMode(aMap)

        aMap.setOnMapClickListener { latLng -> onMapClick(latLng) }
        aMap.setOnMapLongClickListener { latLng ->
            Timber.d("Map long clicked: ${latLng.latitude}, ${latLng.longitude}")
            onMapClick(latLng)
        }
        aMap.setOnMarkerDragListener(object : AMap.OnMarkerDragListener {
            override fun onMarkerDragStart(marker: Marker) {}
            override fun onMarkerDrag(marker: Marker) {}
            override fun onMarkerDragEnd(marker: Marker) {
                val position = marker.position
                mapViewModel.selectPosition(position, moveCamera = false)
                onLocationInfoUpdate(position, "")
            }
        })
        aMap.addOnCameraChangeListener(object : AMap.OnCameraChangeListener {
            override fun onCameraChange(cameraPosition: com.amap.api.maps.model.CameraPosition) {
                isMapDragging = true
                Timber.d("onCameraChange: isMapDragging = true, target=${cameraPosition.target}")
            }

            override fun onCameraChangeFinish(cameraPosition: com.amap.api.maps.model.CameraPosition) {
                mapViewModel.saveMapState(
                    center = cameraPosition.target,
                    zoom = cameraPosition.zoom
                )
                Timber.d("onCameraChangeFinish: target=${cameraPosition.target}, zoom=${cameraPosition.zoom}, will reset isMapDragging after 300ms")
                lifecycleOwner.lifecycleScope.launch {
                    delay(300)
                    isMapDragging = false
                    Timber.d("isMapDragging reset to false")
                }
            }
        })
    }

    fun onMapClick(latLng: LatLng) {
        if (isMapDragging) {
            Timber.d("Map click ignored (after drag), isMapDragging=$isMapDragging")
            return
        }
        onMapClickSinglePoint(latLng)
    }

    fun updateMarker(latLng: LatLng, moveCamera: Boolean = false) {
        val marker = currentMarker
        if (marker != null) {
            marker.position = latLng
        } else {
            val markerOptions = MarkerOptions()
                .position(latLng)
                .draggable(true)
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
                .anchor(0.5f, 1.0f)

            currentMarker = aMap.addMarker(markerOptions)
        }

        if (moveCamera) {
            val currentZoom = aMap.cameraPosition.zoom
            aMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, currentZoom))
        }
    }

    fun updateLocationInfo(latLng: LatLng, address: String = "", binding: com.mockloc.databinding.FragmentMainBinding? = null) {
        if (binding == null) return

        // 文本未变化时跳过 setText，避免高频位置更新触发无谓重绘
        val latText = String.format("%.6f°", latLng.latitude)
        if (latText != lastLatText) {
            lastLatText = latText
            binding.latitudeText.text = latText
        }
        val lngText = String.format("%.6f°", latLng.longitude)
        if (lngText != lastLngText) {
            lastLngText = lngText
            binding.longitudeText.text = lngText
        }

        if (address.isNotEmpty()) {
            updateAddressText(binding, address)
        } else {
            val now = System.currentTimeMillis()
            if (now - lastGeocodeTime < GEOCODE_THROTTLE_MS) return
            lastGeocodeTime = now
            lifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val (_, fullAddress) = mainViewModel.getAddressFromLocation(latLng.latitude, latLng.longitude)
                    withContext(Dispatchers.Main) {
                        if (fullAddress.isNotEmpty()) updateAddressText(binding, fullAddress)
                    }
                } catch (e: Exception) {
                    Timber.w(e, "Reverse geocoding failed")
                }
            }
        }
    }

    private fun updateAddressText(binding: com.mockloc.databinding.FragmentMainBinding, address: String) {
        if (address == lastAddressText) return
        lastAddressText = address
        binding.addressText.text = address
    }

    fun updateMapUI(state: MapViewModel.MapState, binding: com.mockloc.databinding.FragmentMainBinding? = null) {
        if (state.shouldMoveToCurrentLocation && state.currentLocation != null) {
            val now = System.currentTimeMillis()
            if (now - lastCameraMoveTime >= CAMERA_MOVE_THROTTLE_MS) {
                aMap.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(state.currentLocation, state.zoom)
                )
                lastCameraMoveTime = now
            }
            mapViewModel.resetShouldMoveToCurrentLocation()
        }

        state.markedPosition?.let { position ->
            val positionChanged = currentMarker == null || currentMarker?.position != position
            if (positionChanged) {
                updateMarker(position, moveCamera = state.shouldMoveCamera)
                mapViewModel.resetShouldMoveCamera()
            } else if (state.shouldMoveCamera) {
                val currentZoom = aMap.cameraPosition.zoom
                aMap.animateCamera(CameraUpdateFactory.newLatLngZoom(position, currentZoom))
                mapViewModel.resetShouldMoveCamera()
            }
        }

        state.currentLocation?.let { current ->
            updateLocationInfo(current, state.address, binding)
        }
    }

    fun clearListeners() {
        aMap.setOnMapClickListener(null)
        aMap.setOnMapLongClickListener(null)
        aMap.setOnMarkerDragListener(null)
    }

    fun animateCameraZoomIn() { aMap.animateCamera(CameraUpdateFactory.zoomIn()) }
    fun animateCameraZoomOut() { aMap.animateCamera(CameraUpdateFactory.zoomOut()) }
    fun animateCameraToPosition(latLng: LatLng, zoom: Float = 15f) { aMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, zoom)) }
    fun moveCamera(latLng: LatLng, zoom: Float) { aMap.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, zoom)) }
}
