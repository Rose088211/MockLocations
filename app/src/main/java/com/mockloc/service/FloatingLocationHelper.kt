package com.mockloc.service

import android.content.Context
import com.amap.api.location.AMapLocationClient
import com.amap.api.location.AMapLocationClientOption
import timber.log.Timber

class FloatingLocationHelper(private val serviceContext: Context) {

    private var locationClient: AMapLocationClient? = null

    fun initLocationClient() {
        try {
            if (locationClient != null) {
                locationClient?.stopLocation()
                locationClient?.onDestroy()
            }

            locationClient = AMapLocationClient(serviceContext)
            locationClient?.setLocationOption(AMapLocationClientOption().apply {
                locationMode = AMapLocationClientOption.AMapLocationMode.Hight_Accuracy
                isOnceLocation = false
                isNeedAddress = false
                interval = 1000
                isMockEnable = true
            })

            locationClient?.setLocationListener { location ->
                if (location != null && location.errorCode == 0) {
                    Timber.d("悬浮窗地图定位成功: ${location.latitude}, ${location.longitude}")
                } else {
                    Timber.w("悬浮窗地图定位失败: ${location?.errorInfo}")
                }
            }

            locationClient?.startLocation()
            Timber.d("悬浮窗地图 AMapLocationClient 已启动")
        } catch (e: Exception) {
            Timber.e(e, "悬浮窗地图初始化定位客户端失败")
        }
    }

    fun startLocation() {
        locationClient?.startLocation()
    }

    fun stopLocation() {
        locationClient?.stopLocation()
    }

    fun destroy() {
        locationClient?.stopLocation()
        locationClient?.onDestroy()
        locationClient = null
    }
}
