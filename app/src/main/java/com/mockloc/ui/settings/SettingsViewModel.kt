package com.mockloc.ui.settings

import android.app.Application
import android.content.SharedPreferences
import androidx.lifecycle.AndroidViewModel
import com.mockloc.util.PrefsConfig
import com.mockloc.util.PrefsConfig.Settings
import timber.log.Timber

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs: SharedPreferences =
        application.getSharedPreferences(PrefsConfig.SETTINGS, android.content.Context.MODE_PRIVATE)

    fun getWalkSpeed(): Int = prefs.getInt(Settings.KEY_WALK_SPEED, Settings.DEFAULT_WALK_SPEED)
    fun getRunSpeed(): Int = prefs.getInt(Settings.KEY_RUN_SPEED, Settings.DEFAULT_RUN_SPEED)
    fun getBikeSpeed(): Int = prefs.getInt(Settings.KEY_BIKE_SPEED, Settings.DEFAULT_BIKE_SPEED)
    fun getAltitude(): Float = prefs.getFloat(Settings.KEY_ALTITUDE, Settings.DEFAULT_ALTITUDE)
    fun getLocationUpdateInterval(): Long =
        prefs.getLong(Settings.KEY_LOCATION_UPDATE_INTERVAL, Settings.DEFAULT_LOCATION_UPDATE_INTERVAL)

    fun getRandomOffset(): Boolean =
        prefs.getBoolean(Settings.KEY_RANDOM_OFFSET, Settings.DEFAULT_RANDOM_OFFSET)

    fun getJoystickType(): Int =
        prefs.getInt(Settings.KEY_JOYSTICK_TYPE, Settings.DEFAULT_JOYSTICK_TYPE)

    fun getJoystickHaptic(): Boolean =
        prefs.getBoolean(Settings.KEY_JOYSTICK_HAPTIC, Settings.DEFAULT_JOYSTICK_HAPTIC)

    fun getAutoStart(): Boolean =
        prefs.getBoolean(Settings.KEY_AUTO_START, Settings.DEFAULT_AUTO_START)

    fun getLogging(): Boolean =
        prefs.getBoolean(Settings.KEY_LOGGING, Settings.DEFAULT_LOGGING)

    fun getHistoryExpiry(): Int =
        prefs.getInt(Settings.KEY_HISTORY_EXPIRY, Settings.DEFAULT_HISTORY_EXPIRY)

    fun saveWalkSpeed(speed: Int) {
        prefs.edit().putInt(Settings.KEY_WALK_SPEED, speed).apply()
        Timber.d("Walking speed saved: $speed km/h")
    }

    fun saveRunSpeed(speed: Int) {
        prefs.edit().putInt(Settings.KEY_RUN_SPEED, speed).apply()
        Timber.d("Running speed saved: $speed km/h")
    }

    fun saveBikeSpeed(speed: Int) {
        prefs.edit().putInt(Settings.KEY_BIKE_SPEED, speed).apply()
        Timber.d("Cycling speed saved: $speed km/h")
    }

    fun saveAltitude(altitude: Float) {
        prefs.edit().putFloat(Settings.KEY_ALTITUDE, altitude).apply()
        Timber.d("Altitude saved: $altitude")
    }

    fun saveLocationUpdateInterval(interval: Long) {
        prefs.edit().putLong(Settings.KEY_LOCATION_UPDATE_INTERVAL, interval).apply()
        Timber.d("Location update interval saved: ${interval}ms")
    }

    fun saveRandomOffset(enabled: Boolean) {
        prefs.edit().putBoolean(Settings.KEY_RANDOM_OFFSET, enabled).apply()
        Timber.d("Random offset saved: $enabled")
    }

    fun saveJoystickType(type: Int) {
        prefs.edit().putInt(Settings.KEY_JOYSTICK_TYPE, type).apply()
        Timber.d("Joystick type saved: $type")
    }

    fun saveJoystickHaptic(enabled: Boolean) {
        prefs.edit().putBoolean(Settings.KEY_JOYSTICK_HAPTIC, enabled).apply()
        Timber.d("Joystick haptic feedback saved: $enabled")
    }

    fun saveAutoStart(enabled: Boolean) {
        prefs.edit().putBoolean(Settings.KEY_AUTO_START, enabled).apply()
        Timber.d("Auto start saved: $enabled")
    }

    fun saveLogging(enabled: Boolean) {
        prefs.edit().putBoolean(Settings.KEY_LOGGING, enabled).apply()
        Timber.d("Logging saved: $enabled")
    }

    fun saveHistoryExpiry(days: Int) {
        prefs.edit().putInt(Settings.KEY_HISTORY_EXPIRY, days).apply()
        Timber.d("History expiry saved: $days")
    }

    fun clearAllSettings() {
        prefs.edit().clear().apply()
        Timber.d("All settings cleared, restored to defaults")
    }

    fun getIntervalDisplayText(interval: Long): String = when (interval) {
        50L -> "极速模式"
        100L -> "快速模式"
        200L -> "标准模式"
        500L -> "省电模式"
        else -> "快速模式"
    }

    fun getJoystickTypeDisplayText(type: Int): String =
        if (type == 0) "摇杆模式" else "按钮模式"

    fun getHistoryExpiryDisplayText(days: Int): String = when (days) {
        7 -> "7天有效"
        14 -> "14天有效"
        30 -> "30天有效"
        else -> "永久保存"
    }

    fun findIntervalIndex(interval: Long): Int {
        val intervals = longArrayOf(50L, 100L, 200L, 500L)
        return intervals.indexOf(interval).takeIf { it >= 0 } ?: 1
    }

    fun findHistoryExpiryIndex(days: Int): Int = when (days) {
        7 -> 0
        14 -> 1
        30 -> 2
        else -> 3
    }
}
