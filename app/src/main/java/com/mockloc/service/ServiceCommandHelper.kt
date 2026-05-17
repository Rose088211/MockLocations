package com.mockloc.service

import android.content.Context
import android.content.Intent
import android.os.Build
import timber.log.Timber

object ServiceCommandHelper {

    /**
     * 发送启动模拟命令
     *
     * ⚠️ 坐标系约定：
     * - UI 层传递的 latitude/longitude 必须是 GCJ-02 坐标系（高德地图）
     * - isGcj02 参数应始终为 true（除非有特殊需求）
     * - Service 层会自动转换为 WGS-84 并注入系统
     *
     * @param context 应用上下文
     * @param latitude GCJ-02 纬度
     * @param longitude GCJ-02 经度
     * @param altitude 海拔高度（米）
     * @param isGcj02 坐标是否为 GCJ-02 坐标系（默认 true）
     */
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

    /**
     * 发送停止模拟命令
     */
    fun sendStop(context: Context) {
        val intent = buildIntent(context, LocationService.ACTION_STOP)
        context.startService(intent)
        Timber.d("Sent ACTION_STOP")
    }

    /**
     * 发送更新位置命令（传送）
     *
     * ⚠️ 坐标系约定：
     * - UI 层传递的 latitude/longitude 必须是 GCJ-02 坐标系（高德地图）
     * - isGcj02 参数应始终为 true（除非有特殊需求）
     * - Service 层会自动转换为 WGS-84 并注入系统
     *
     * @param context 应用上下文
     * @param latitude GCJ-02 纬度
     * @param longitude GCJ-02 经度
     * @param altitude 海拔高度（米）
     * @param isGcj02 坐标是否为 GCJ-02 坐标系（默认 true）
     */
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
