package com.mockloc.ui.main.delegate

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.mockloc.R
import com.mockloc.ui.main.MapViewModel
import com.mockloc.util.PermissionHelper
import timber.log.Timber

class PermissionDelegate(
    private val fragment: Fragment,
    private val mapViewModel: MapViewModel
) {

    private val permissionLauncher: ActivityResultLauncher<String> =
        fragment.registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                Timber.d("Location permission granted")
                mapViewModel.initLocation()
            } else {
                val showRationale = fragment.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION)
                if (showRationale) {
                    showRationaleDialog()
                } else {
                    showDeniedDialog()
                }
            }
        }

    fun checkPermissions() {
        if (ContextCompat.checkSelfPermission(fragment.requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            val lastLocation = mapViewModel.mapState.value.currentLocation
            if (lastLocation == null) {
                Timber.d("First launch or no cached location, auto-location enabled")
                mapViewModel.initLocation()
            } else {
                Timber.d("Using cached location: $lastLocation")
            }
        }
    }

    private fun showRationaleDialog() {
        AlertDialog.Builder(fragment.requireContext(), R.style.RoundedDialogTheme)
            .setTitle("需要定位权限")
            .setMessage("虚拟定位功能需要访问您的位置信息。\n\n请允许定位权限以使用此功能。")
            .setPositiveButton("授予权限") { _, _ ->
                permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun showDeniedDialog() {
        AlertDialog.Builder(fragment.requireContext(), R.style.RoundedDialogTheme)
            .setTitle("需要定位权限")
            .setMessage("虚拟定位功能需要访问您的位置信息。\n\n请允许定位权限以使用此功能。")
            .setPositiveButton("确定") { _, _ ->
                PermissionHelper.openAppSettings(fragment.requireContext())
            }
            .setNegativeButton("取消", null)
            .show()
    }
}
