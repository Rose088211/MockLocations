package com.mockloc.ui.main.delegate

import android.app.Activity
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.amap.api.maps.model.LatLng
import com.mockloc.ui.main.MapViewModel

class ActivityResultHandler(
    fragment: Fragment,
    private val mapViewModel: MapViewModel,
    private val mapDelegate: MapDelegate,
    private val bindingGetter: () -> com.mockloc.databinding.FragmentMainBinding?
) {

    var pendingPositionFromResult = false
        private set

    fun clearPendingPosition() {
        pendingPositionFromResult = false
    }

    private val handleResult: (ActivityResultContracts.StartActivityForResult, ActivityResultContracts.StartActivityForResult) -> Unit = { _, _ -> }

    val historyLauncher = fragment.registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.let { data ->
                val latitude = data.getDoubleExtra("latitude", 0.0)
                val longitude = data.getDoubleExtra("longitude", 0.0)
                val name = data.getStringExtra("name") ?: ""
                if (latitude != 0.0 && longitude != 0.0) {
                    pendingPositionFromResult = true
                    val latLng = LatLng(latitude, longitude)
                    mapViewModel.selectPosition(latLng, moveCamera = true, clearAddress = false)
                    val binding = bindingGetter()
                    if (binding != null) mapDelegate.updateLocationInfo(latLng, name, binding)
                }
            }
        }
    }

    val favoriteLauncher = fragment.registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.let { data ->
                val latitude = data.getDoubleExtra("latitude", 0.0)
                val longitude = data.getDoubleExtra("longitude", 0.0)
                val name = data.getStringExtra("name") ?: ""
                if (latitude != 0.0 && longitude != 0.0) {
                    pendingPositionFromResult = true
                    val latLng = LatLng(latitude, longitude)
                    mapViewModel.selectPosition(latLng, moveCamera = true, clearAddress = false)
                    val binding = bindingGetter()
                    if (binding != null) mapDelegate.updateLocationInfo(latLng, name, binding)
                }
            }
        }
    }
}
