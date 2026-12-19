package com.mockloc.core.utils

import android.content.Context
import com.amap.api.maps.AMap
import com.amap.api.maps.model.CameraPosition
import com.mockloc.util.LocaleHelper
import timber.log.Timber

/**
 * 高德地图语言设置。
 *
 * 注意高德 SDK 的两个限制：
 * 1. `setMapType()` 会把地图语言重置为 zh_cn，所以每次切换底图后都需要重新应用语言；
 * 2. `setMapLanguage("en")` 在当前底图不是标准图时会强制切回标准图，
 *    因此非标准底图（卫星/夜景）下只更新底层 MapConfig 的语言。
 */
object MapLanguage {

    private const val LANG_CHINESE = "zh_cn"
    private const val LANG_ENGLISH = "en"

    fun apply(aMap: AMap?, context: Context) {
        if (aMap == null) return
        val english = LocaleHelper.isEnglish(context)
        try {
            if (!english) {
                aMap.setMapLanguage(LANG_CHINESE)
                return
            }
            if (aMap.mapType == AMap.MAP_TYPE_NORMAL) {
                aMap.setMapLanguage(LANG_ENGLISH)
            } else {
                applyEnglishKeepingMapType(aMap)
            }
        } catch (t: Throwable) {
            Timber.w(t, "Unable to apply map language")
            if (english) {
                try {
                    aMap.setMapLanguage(LANG_ENGLISH)
                } catch (t2: Throwable) {
                    Timber.w(t2, "Unable to apply map language (fallback)")
                }
            }
        }
    }

    /**
     * 与 AMap.setMapLanguage("en") 等效，但不会因为底图不是标准图而把底图切回标准图。
     */
    private fun applyEnglishKeepingMapType(aMap: AMap) {
        val amapClass = AMap::class.java
        val delegateField = amapClass.getDeclaredField("mapDelegate").apply { isAccessible = true }
        val delegate = delegateField.get(aMap) ?: return

        val config = delegate.javaClass.getMethod("getMapConfig").invoke(delegate) ?: return
        config.javaClass.getMethod("setMapLanguage", String::class.java).invoke(config, LANG_ENGLISH)

        try {
            val textZIndexField = delegate.javaClass.getDeclaredField("Q").apply { isAccessible = true }
            textZIndexField.setInt(delegate, -10000)
        } catch (_: Throwable) {
            // 字段名随 SDK 版本变化，忽略即可
        }

        try {
            val refresh = delegate.javaClass.getDeclaredMethod("b", CameraPosition::class.java)
            refresh.isAccessible = true
            refresh.invoke(delegate, aMap.cameraPosition)
        } catch (_: Throwable) {
            // 非关键步骤
        }
    }
}
