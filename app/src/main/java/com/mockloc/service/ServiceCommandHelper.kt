package com.mockloc.service

import android.content.Context
import android.content.Intent
import android.os.Build
import timber.log.Timber

object ServiceCommandHelper {

    fun sendStart(
        context: Context,
        latitude: Double,
        longitude: Double,
        altitude: Double,
        isGcj02: Boolean = true
    ) {
        val intent = buildIntent(context, LocationService.ACTION_START).apply {
            putExtra(LocationService.EXTRA_LATITUDE, latitude)
            putExtra(LocationService.EXTRA_LONGITUDE, longitude)
            putExtra(LocationService.EXTRA_ALTITUDE, altitude)
            putExtra(LocationService.EXTRA_COORD_GCJ02, isGcj02)
        }
        startService(context, intent)
        Timber.d("Sent ACTION_START: lat=$latitude, lng=$longitude, alt=$altitude, gcj02=$isGcj02")
    }

    fun sendStop(context: Context) {
        val intent = buildIntent(context, LocationService.ACTION_STOP)
        context.startService(intent)
        Timber.d("Sent ACTION_STOP")
    }

    fun sendUpdate(
        context: Context,
        latitude: Double,
        longitude: Double,
        altitude: Double,
        isGcj02: Boolean = true
    ) {
        val intent = buildIntent(context, LocationService.ACTION_UPDATE).apply {
            putExtra(LocationService.EXTRA_LATITUDE, latitude)
            putExtra(LocationService.EXTRA_LONGITUDE, longitude)
            putExtra(LocationService.EXTRA_ALTITUDE, altitude)
            putExtra(LocationService.EXTRA_COORD_GCJ02, isGcj02)
        }
        context.startService(intent)
        Timber.d("Sent ACTION_UPDATE: lat=$latitude, lng=$longitude, alt=$altitude, gcj02=$isGcj02")
    }

    private fun buildIntent(context: Context, action: String): Intent {
        return Intent(context, LocationService::class.java).apply {
            this.action = action
        }
    }

    private fun startService(context: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
    }
}
