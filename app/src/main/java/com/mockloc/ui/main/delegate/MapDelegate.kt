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
import com.mockloc.core.animation.AnimationManager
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

    fun initMap(mapView: com.amap.api.maps.MapView, context: Context) {
        aMap = mapView.map
        Timber.d("AMap instance obtained successfully")

        themeDelegate.updateMapTypeForNightMode(aMap)

        aMap.myLocationStyle = com.amap.api.maps.model.MyLocationStyle().apply {
            myLocationType(com.amap.api.maps.model.MyLocationStyle.LOCATION_TYPE_LOCATION_ROTATE_NO_CENTER)
            showMyLocation(true)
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
        Timber.d("updateMarker called: latLng=$latLng, moveCamera=$moveCamera, currentCenter=${aMap.cameraPosition.target}")

        if (currentMarker != null) {
            currentMarker!!.setPosition(latLng)
            Timber.d("Marker position updated using setPosition")
        } else {
            val markerOptions = MarkerOptions()
                .position(latLng)
                .draggable(true)
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED))
                .anchor(0.5f, 1.0f)

            currentMarker = aMap.addMarker(markerOptions)
            Timber.d("Marker created at: $latLng")
        }

        if (moveCamera) {
            val currentZoom = aMap.cameraPosition.zoom
            aMap.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, currentZoom))
            Timber.d("Camera animated to marker position, zoom=$currentZoom")
        } else {
            Timber.d("Camera NOT moved (moveCamera=false), center after update: ${aMap.cameraPosition.target}")
        }
    }

    fun updateLocationInfo(latLng: LatLng, address: String = "", binding: com.mockloc.databinding.FragmentMainBinding? = null) {
        if (binding == null) return

        AnimationManager.animateNumberChange(
            binding.latitudeText,
            String.format("%.6f°", latLng.latitude)
        )
        AnimationManager.animateNumberChange(
            binding.longitudeText,
            String.format("%.6f°", latLng.longitude)
        )

        if (address.isNotEmpty()) {
            AnimationManager.fadeIn(binding.addressText, 200)
            binding.addressText.text = address
        } else {
            val now = System.currentTimeMillis()
            if (now - lastGeocodeTime < GEOCODE_THROTTLE_MS) return
            lastGeocodeTime = now
            lifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val (_, fullAddress) = mainViewModel.getAddressFromLocation(latLng.latitude, latLng.longitude)
                    withContext(Dispatchers.Main) {
                        if (fullAddress.isNotEmpty()) {
                            AnimationManager.fadeIn(binding.addressText, 200)
                            binding.addressText.text = fullAddress
                        }
                    }
                } catch (e: Exception) {
                    Timber.w(e, "Reverse geocoding failed")
                }
            }
        }
    }

    fun updateMapUI(state: MapViewModel.MapState, binding: com.mockloc.databinding.FragmentMainBinding? = null) {
        Timber.d("updateMapUI called: markedPosition=${state.markedPosition}, currentLocation=${state.currentLocation}, shouldMoveCamera=${state.shouldMoveCamera}, shouldMoveToCurrentLocation=${state.shouldMoveToCurrentLocation}")

        if (state.shouldMoveToCurrentLocation && state.currentLocation != null) {
            val now = System.currentTimeMillis()
            if (now - lastCameraMoveTime >= CAMERA_MOVE_THROTTLE_MS) {
                Timber.d("Moving camera to current location: ${state.currentLocation}, zoom: ${state.zoom}")
                aMap.animateCamera(
                    com.amap.api.maps.CameraUpdateFactory.newLatLngZoom(state.currentLocation, state.zoom)
                )
                lastCameraMoveTime = now
            }
            mapViewModel.resetShouldMoveToCurrentLocation()
        }

        state.markedPosition?.let { position ->
            val positionChanged = currentMarker == null || currentMarker!!.position != position
            if (positionChanged) {
                Timber.d("updateMapUI: updating marker at $position")
                updateMarker(position, moveCamera = state.shouldMoveCamera)
                mapViewModel.resetShouldMoveCamera()
            } else if (state.shouldMoveCamera) {
                Timber.d("updateMapUI: marker position unchanged, but moving camera to $position")
                val currentZoom = aMap.cameraPosition.zoom
                aMap.animateCamera(CameraUpdateFactory.newLatLngZoom(position, currentZoom))
                mapViewModel.resetShouldMoveCamera()
            } else {
                Timber.d("updateMapUI: marker position unchanged, skip update")
            }
        }

        if (state.currentLocation != null) {
            Timber.d("updateMapUI: currentLocation updated to ${state.currentLocation}, but NOT moving camera")
            updateLocationInfo(state.currentLocation!!, state.address, binding)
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
