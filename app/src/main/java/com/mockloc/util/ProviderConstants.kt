package com.mockloc.util

import android.location.Criteria
import android.location.provider.ProviderProperties
import android.os.Build

/**
 * Location Provider 常量工具类
 *
 * 解决 API 31+ Criteria 常量废弃问题：
 * - API 31+ 使用 ProviderProperties 常量
 * - API 31 以下使用 Criteria 常量（这些版本未废弃）
 *
 * 使用方式：直接用 ProviderConstants.ACCURACY_FINE 替代 Criteria.ACCURACY_FINE
 */
object ProviderConstants {

    /** 低功耗（对应 Network Provider） */
    val POWER_USAGE_LOW: Int
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            ProviderProperties.POWER_USAGE_LOW
        else
            @Suppress("DEPRECATION")
            Criteria.POWER_LOW

    /** 高功耗（对应 GPS Provider） */
    val POWER_USAGE_HIGH: Int
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            ProviderProperties.POWER_USAGE_HIGH
        else
            @Suppress("DEPRECATION")
            Criteria.POWER_HIGH

    /** 粗精度（对应 Network Provider） */
    val ACCURACY_COARSE: Int
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            ProviderProperties.ACCURACY_COARSE
        else
            @Suppress("DEPRECATION")
            Criteria.ACCURACY_COARSE

    /** 精精度（对应 GPS Provider） */
    val ACCURACY_FINE: Int
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
            ProviderProperties.ACCURACY_FINE
        else
            @Suppress("DEPRECATION")
            Criteria.ACCURACY_FINE
}
