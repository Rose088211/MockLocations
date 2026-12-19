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
            .setTitle(fragment.getString(R.string.permission_rationale_title))
            .setMessage(fragment.getString(R.string.permission_rationale_message))
            .setPositiveButton(fragment.getString(R.string.permission_grant)) { _, _ ->
                permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            .setNegativeButton(fragment.getString(R.string.action_cancel), null)
            .show()
    }

    private fun showDeniedDialog() {
        AlertDialog.Builder(fragment.requireContext(), R.style.RoundedDialogTheme)
            .setTitle(fragment.getString(R.string.permission_rationale_title))
            .setMessage(fragment.getString(R.string.permission_rationale_message))
            .setPositiveButton(fragment.getString(R.string.action_ok)) { _, _ ->
                PermissionHelper.openAppSettings(fragment.requireContext())
            }
            .setNegativeButton(fragment.getString(R.string.action_cancel), null)
            .show()
    }
}
