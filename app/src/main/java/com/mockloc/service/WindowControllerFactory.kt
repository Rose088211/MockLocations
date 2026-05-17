package com.mockloc.service

import android.content.Context
import android.view.WindowManager
import com.mockloc.data.repository.LocationRepository
import com.mockloc.data.repository.SearchRepository
import timber.log.Timber

class WindowControllerFactory(
    private val themedContext: Context,
    private val service: LocationService,
    private val serviceScope: kotlinx.coroutines.CoroutineScope,
    private val windowManager: WindowManager,
    private val windowParams: WindowManager.LayoutParams,
    private val switchToJoystick: () -> Unit,
    private val switchToHistory: () -> Unit,
    private val switchToMap: () -> Unit,
    private val onPositionSelected: (Double, Double, Double) -> Unit
) {

    fun createJoystickController(
        onDirectionChanged: (Boolean, Double, Double) -> Unit
    ): JoystickWindowController? {
        return try {
            JoystickWindowController(
                context = themedContext,
                service = service,
                onDirectionChanged = onDirectionChanged,
                onSwitchToHistory = switchToHistory,
                onSwitchToMap = switchToMap
            ).also {
                it.initialize()
                if (it.rootView == null) {
                    Timber.e("JoystickController initialization failed")
                    throw IllegalStateException("JoystickController rootView is null after initialization")
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to create JoystickController")
            null
        }
    }

    fun createMapController(): MapWindowController? {
        return try {
            val searchRepository = SearchRepository(
                org.koin.java.KoinJavaComponent.get(com.mockloc.data.db.SearchHistoryDao::class.java),
                com.mockloc.data.search.PoiSearchHelper(service)
            )

            MapWindowController(
                params = MapWindowControllerParams(
                    context = themedContext,
                    searchRepository = searchRepository,
                    windowManager = windowManager,
                    windowParams = windowParams,
                    serviceContext = service,
                    serviceScope = serviceScope
                ),
                callbacks = object : MapWindowCallbacks {
                    override fun onSwitchToJoystick() = switchToJoystick()
                    override fun onSwitchToHistory() = switchToHistory()
                    override fun onLocationSelected(lat: Double, lng: Double) {
                        onPositionSelected(lat, lng, 0.0)  // ✅ 不再交换参数
                    }
                    override fun getCurrentLocationGcj02() = service.getCurrentLocationGcj02()
                    override fun isSimulating() = LocationService.isSimulating()
                    override fun onStopSimulation() {
                        val intent = android.content.Intent(service, LocationService::class.java).apply {
                            action = LocationService.ACTION_STOP
                        }
                        service.startService(intent)
                    }
                    override fun getSharedMapState() = service.sharedMapState.value
                }
            ).also {
                it.initialize()
                if (it.rootView == null) {
                    Timber.e("MapWindowController initialization failed")
                    throw IllegalStateException("MapWindowController rootView is null after initialization")
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to create MapWindowController")
            null
        }
    }

    fun createHistoryController(): HistoryWindowController? {
        return try {
            val locationRepository = LocationRepository(
                org.koin.java.KoinJavaComponent.get(com.mockloc.data.db.HistoryLocationDao::class.java),
                org.koin.java.KoinJavaComponent.get(com.mockloc.data.db.FavoriteLocationDao::class.java)
            )
            HistoryWindowController(
                context = themedContext,
                service = service,
                windowManager = windowManager,
                windowParams = windowParams,
                onSwitchToJoystick = switchToJoystick,
                onSwitchToMap = switchToMap,
                onHistorySelected = { location ->
                    val wgs = com.mockloc.util.MapUtils.gcj02ToWgs84(location.longitude, location.latitude)
                    onPositionSelected(wgs[1], wgs[0], 0.0)  // ✅ wgs[1]=lat, wgs[0]=lng，符合 (lat, lng) 顺序
                },
                locationRepository = locationRepository,
                serviceScope = serviceScope
            ).also {
                it.initialize()
                if (it.rootView == null) {
                    Timber.e("HistoryWindowController initialization failed")
                    throw IllegalStateException("HistoryWindowController rootView is null after initialization")
                }
            }
        } catch (e: Exception) {
            Timber.e(e, "Failed to create HistoryWindowController")
            null
        }
    }
}
