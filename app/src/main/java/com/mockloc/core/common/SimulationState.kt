package com.mockloc.core.common

/**
 * 模拟状态（全局唯一数据类）
 *
 * 统一 LocationService 和 MainViewModel 的模拟状态定义，
 * 消除两套 data class 之间的手动映射。
 *
 * 数据流：LocationService._simulationState → ServiceConnector(flatMapLatest) → ViewModel 直接赋值
 *
 * 坐标系说明：
 * - 模拟位置注入使用 WGS-84（TestProvider 要求）
 * - 地图显示使用 GCJ-02（高德地图）
 * - 速度单位：m/s
 */
data class SimulationState(
    val isSimulating: Boolean = false,
    val isAutoMoving: Boolean = false,
    val speedMode: String = "walk",
    val currentSpeed: Float = 1.4f,
    val error: String? = null
)
