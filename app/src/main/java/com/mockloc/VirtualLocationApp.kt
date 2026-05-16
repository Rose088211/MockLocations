package com.mockloc

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import com.amap.api.location.AMapLocationClient
import com.mockloc.data.di.databaseModule
import com.mockloc.data.di.repositoryModule
import com.mockloc.util.AddressCache
import com.mockloc.core.animation.AnimationManager
import com.mockloc.util.CrashHandler
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin
import org.koin.core.logger.Level.NONE
import timber.log.Timber

class VirtualLocationApp : Application() {

    companion object {
        const val CHANNEL_ID_LOCATION = "location_service"
        const val CHANNEL_ID_FLOATING = "floating_window"

        @Volatile
        private var instance: VirtualLocationApp? = null

        fun getInstance(): VirtualLocationApp {
            return instance ?: throw IllegalStateException("Application not initialized")
        }
    }

    override fun onCreate() {
        super.onCreate()
        instance = this

        CrashHandler.init(this)
        Timber.d("CrashHandler initialized")

        initTimber()

        initKoin()

        createNotificationChannels()

        initAMap()

        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)

        AnimationManager.initialize(this)

        AddressCache.init(this)

        Timber.d("Application initialized")
    }

    override fun onTerminate() {
        super.onTerminate()
        AddressCache.destroy()
        Timber.d("Application terminated, resources cleaned up")
    }

    private fun initKoin() {
        startKoin {
            androidLogger(NONE)
            androidContext(this@VirtualLocationApp)
            modules(databaseModule, repositoryModule)
        }
    }

    private fun initTimber() {
        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            
            val locationChannel = NotificationChannel(
                CHANNEL_ID_LOCATION,
                "定位服务",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "虚拟定位服务运行状态"
                setShowBadge(false)
            }
            
            val floatingChannel = NotificationChannel(
                CHANNEL_ID_FLOATING,
                "悬浮窗",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "悬浮窗控制面板"
                setShowBadge(false)
            }
            
            notificationManager.createNotificationChannels(listOf(locationChannel, floatingChannel))
        }
    }

    private fun initAMap() {
        try {
            AMapLocationClient.updatePrivacyShow(this, true, true)
            AMapLocationClient.updatePrivacyAgree(this, true)
            Timber.d("AMap privacy initialized successfully")
        } catch (e: Exception) {
            Timber.e(e, "Failed to initialize AMap privacy")
        }
    }
}
