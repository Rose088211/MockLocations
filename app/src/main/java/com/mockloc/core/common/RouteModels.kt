package com.mockloc.core.common

import com.amap.api.maps.model.LatLng

data class RoutePoint(
    val latLng: LatLng,
    val timestamp: Long = System.currentTimeMillis()
)

data class RoutePlaybackState(
    val isPlaying: Boolean = false,
    val isLooping: Boolean = false,
    val speedMultiplier: Float = 1f,
    val currentIndex: Int = 0,
    val totalPoints: Int = 0,
    val progress: Float = 0f,
    val isStarting: Boolean = false
)
