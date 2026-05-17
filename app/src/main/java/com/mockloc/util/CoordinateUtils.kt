package com.mockloc.util

/**
 * 统一坐标精度为 6 位小数（约 0.1 米精度）
 */
fun roundCoordinate(value: Double): Double {
    return Math.round(value * 1_000_000) / 1_000_000.0
}
