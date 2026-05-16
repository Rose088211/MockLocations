package com.mockloc.service

import android.content.SharedPreferences
import com.mockloc.util.PrefsConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber

class HistoryCleanupHelper(
    private val prefs: SharedPreferences,
    private val serviceScope: CoroutineScope
) {

    private val locationRepository by lazy {
        com.mockloc.data.repository.LocationRepository(
            org.koin.java.KoinJavaComponent.get(com.mockloc.data.db.HistoryLocationDao::class.java),
            org.koin.java.KoinJavaComponent.get(com.mockloc.data.db.FavoriteLocationDao::class.java)
        )
    }

    fun cleanupExpiredHistory() {
        val expiryDays = prefs.getInt(PrefsConfig.Settings.KEY_HISTORY_EXPIRY, 30)
        if (expiryDays <= 0) return
        val cutoffTime = System.currentTimeMillis() - (expiryDays.toLong() * 24 * 60 * 60 * 1000)
        serviceScope.launch(Dispatchers.IO) {
            try { locationRepository.deleteHistoryOlderThan(cutoffTime) } catch (e: Exception) { Timber.w(e) }
        }
    }
}
