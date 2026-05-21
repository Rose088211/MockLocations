package com.mockloc.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Binder
import android.os.IBinder
import android.provider.Settings
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import com.mockloc.util.PrefsConfig
import timber.log.Timber
import com.mockloc.core.common.SimulationState

class LocationService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, throwable ->
        Timber.e(throwable, "serviceScope uncaught exception")
        _simulationState.update { it.copy(error = throwable.message) }
    })

    private val _simulationState = MutableStateFlow(SimulationState())
    val simulationState: StateFlow<SimulationState> = _simulationState.asStateFlow()

    private val routePlaybackEngineRef = MutableStateFlow<RoutePlaybackEngine?>(null)
    val routePlaybackState: StateFlow<RoutePlaybackState> = routePlaybackEngineRef
        .flatMapLatest { engine -> engine?.state ?: flowOf(RoutePlaybackState()) }
        .stateIn(serviceScope, SharingStarted.Eagerly, RoutePlaybackState())

    data class SharedMapState(
        val centerLat: Double = 0.0, val centerLng: Double = 0.0, val zoom: Float = 15f,
        val markedLat: Double = 0.0, val markedLng: Double = 0.0, val hasMarkedPosition: Boolean = false
    )
    private val _sharedMapState = MutableStateFlow(SharedMapState())
    val sharedMapState: StateFlow<SharedMapState> = _sharedMapState.asStateFlow()

    fun updateSharedMapState(centerLat: Double, centerLng: Double, zoom: Float,
                            markedLat: Double? = null, markedLng: Double? = null) {
        _sharedMapState.update { state ->
            state.copy(centerLat = centerLat, centerLng = centerLng, zoom = zoom,
                markedLat = markedLat ?: state.markedLat, markedLng = markedLng ?: state.markedLng,
                hasMarkedPosition = if (markedLat != null && markedLng != null) true else state.hasMarkedPosition)
        }
    }

    companion object {
        const val ACTION_START = "com.mockloc.action.START"
        const val ACTION_STOP = "com.mockloc.action.STOP"
        const val ACTION_UPDATE = "com.mockloc.action.UPDATE"
        const val EXTRA_LATITUDE = "latitude"
        const val EXTRA_LONGITUDE = "longitude"
        const val EXTRA_ALTITUDE = "altitude"
        const val EXTRA_COORD_GCJ02 = "coord_gcj02"
        private const val DEFAULT_LOCATION_UPDATE_INTERVAL_MS = 100L

        @Volatile private var staticIsRunning = false
        fun isSimulating(): Boolean = staticIsRunning
        fun setStaticRunning(running: Boolean) { staticIsRunning = running }
    }

    private lateinit var positionInjector: PositionInjector
    private lateinit var movementController: MovementController
    private val positionLock = Mutex()
    @Volatile private var isCleaningUp = false
    private val binder = LocalBinder()
    private lateinit var prefs: SharedPreferences
    private lateinit var notificationManager: ServiceNotificationManager
    private lateinit var historyCleanup: HistoryCleanupHelper
    private lateinit var simulationController: SimulationController
    private lateinit var commandHandler: ServiceCommandHandler
    
    // ✅ 修复 H2：添加初始化状态标志，防止未初始化时访问
    @Volatile private var isInitialized = false

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        when (key) {
            PrefsConfig.Settings.KEY_ALTITUDE -> positionInjector.updateAltitude(prefs.getFloat(PrefsConfig.Settings.KEY_ALTITUDE, 55.0f).toDouble())
            PrefsConfig.Settings.KEY_WALK_SPEED, PrefsConfig.Settings.KEY_RUN_SPEED, PrefsConfig.Settings.KEY_BIKE_SPEED -> movementController.applySpeedMode(movementController.getCurrentSpeedMode())
            PrefsConfig.Settings.KEY_JOYSTICK_TYPE -> floatingWindowManager?.onJoystickTypeChanged()
            PrefsConfig.Settings.KEY_LOGGING -> updateLoggingTree(prefs.getBoolean(PrefsConfig.Settings.KEY_LOGGING, true))
            PrefsConfig.Settings.KEY_LOCATION_UPDATE_INTERVAL -> Unit
            PrefsConfig.Settings.KEY_HISTORY_EXPIRY -> historyCleanup.cleanupExpiredHistory()
        }
    }

    private var floatingWindowManager: FloatingWindowManager? = null
    private var isJoystickVisible = false
    private var routePlaybackEngine: RoutePlaybackEngine? = null
    private var routeControlStateListener: ((Boolean) -> Unit)? = null
    
    // ✅ 新增：路线播放的当前运动模式（默认 WALK）
    @Volatile private var routeMovementMode = RoutePlaybackEngine.MovementMode.WALK

    fun setRouteControlStateListener(listener: ((Boolean) -> Unit)?) { routeControlStateListener = listener }
    
    // ✅ 新增：设置路线播放的运动模式
    fun setRouteMovementMode(mode: RoutePlaybackEngine.MovementMode) {
        routeMovementMode = mode
        Timber.d("Route movement mode changed to: $mode")
    }

    inner class LocalBinder : Binder() { fun getService(): LocationService = this@LocationService }

    fun setRoute(points: List<RoutePoint>) = routePlaybackEngine?.setRoute(points) ?: Unit
    fun addRoutePoint(point: RoutePoint) = routePlaybackEngine?.addPoint(point) ?: Unit
    fun removeLastRoutePoint(): RoutePoint? = routePlaybackEngine?.removeLastPoint()
    fun removeRoutePointAt(index: Int): RoutePoint? = routePlaybackEngine?.removePointAt(index)
    fun insertRoutePointAt(index: Int, point: RoutePoint) = routePlaybackEngine?.insertPointAt(index, point) ?: Unit
    fun clearRoute() = routePlaybackEngine?.clearRoute() ?: Unit
    fun playRoute() { routePlaybackEngine?.play() ?: return }
    fun pauseRoute() { routePlaybackEngine?.pause() ?: return }
    fun stopRoute() { simulationController.stopRoute() }
    fun setRouteLooping(loop: Boolean) = routePlaybackEngine?.setLooping(loop) ?: Unit
    fun setRouteSpeedMultiplier(multiplier: Float) = routePlaybackEngine?.setSpeedMultiplier(multiplier) ?: Unit
    fun getRoutePoints(): List<RoutePoint> = routePlaybackEngine?.getPoints() ?: emptyList()
    fun getRoutePlaybackState(): RoutePlaybackState = routePlaybackEngine?.state?.value ?: RoutePlaybackState()

    fun hideFloatingWindow() { if (isJoystickVisible) { floatingWindowManager?.hide(); isJoystickVisible = false } }
    fun showFloatingWindow() {
        if (!Settings.canDrawOverlays(this)) return
        val isRoutePlaying = routePlaybackEngine?.state?.value?.isPlaying == true
        if (!isRoutePlaying && !isJoystickVisible) { floatingWindowManager?.showJoystick(); isJoystickVisible = true }
    }
    fun showRouteControlWindow() { if (!Settings.canDrawOverlays(this)) return; floatingWindowManager?.showRouteControl() }
    fun hideRouteControlWindow() = floatingWindowManager?.hideRouteControl() ?: Unit
    fun stopRoutePlayback() = routePlaybackEngine?.stop() ?: Unit

    override fun onCreate() {
        super.onCreate()
        prefs = getSharedPreferences(PrefsConfig.SETTINGS, Context.MODE_PRIVATE)

        // ✅ 注册配置变更监听器，以便在主题切换时同步悬浮窗
        registerComponentCallbacks(object : android.content.ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
                Timber.d("LocationService: configuration changed, syncing theme")
                floatingWindowManager?.syncMapWithSystemTheme()
            }
            override fun onLowMemory() {}
        })

        positionInjector = PositionInjector(getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager)
        positionInjector.updateAltitude(prefs.getFloat(PrefsConfig.Settings.KEY_ALTITUDE, 55.0f).toDouble())
        movementController = MovementController(positionInjector, prefs)
        movementController.applySpeedMode(prefs.getString(PrefsConfig.Settings.KEY_SPEED_MODE, "walk") ?: "walk")

        notificationManager = ServiceNotificationManager(this,
            onShowJoystick = { floatingWindowManager?.showJoystick(); isJoystickVisible = true },
            onHideJoystick = { floatingWindowManager?.hide(); isJoystickVisible = false })
        historyCleanup = HistoryCleanupHelper(prefs, serviceScope)

        simulationController = SimulationController(serviceScope, positionInjector, movementController, prefs,
            positionLock, _simulationState, _sharedMapState,
            onHideFloatingWindow = { floatingWindowManager?.hide(); isJoystickVisible = false },
            onStopSelf = { stopSelf() })

        commandHandler = ServiceCommandHandler(positionInjector, simulationController) { getAltitudeFromPrefs() }

        prefs.registerOnSharedPreferenceChangeListener(prefsListener)
        initLoggingFromPrefs()
        historyCleanup.cleanupExpiredHistory()
        notificationManager.startForeground()

        try { simulationController.initLocationUpdateLoop(); notificationManager.registerNoteActionReceiver() }
        catch (e: Exception) { Timber.e(e, "onCreate initialization failed") }

        initFloatingWindow()
        initRoutePlaybackEngine()
        
        // ✅ 修复 H2：所有组件初始化完成后，标记为已初始化
        isInitialized = true
        Timber.d("LocationService fully initialized")
    }

    private fun initRoutePlaybackEngine() {
        routePlaybackEngine = RoutePlaybackEngine(
            serviceScope,
            prefs,  // ✅ 传递 SharedPreferences
            { routeMovementMode },  // ✅ 传递获取运动模式的回调
            onPositionUpdate = { latLng, bearing ->
                simulationController.updatePlaybackPosition(latLng.longitude, latLng.latitude, positionInjector.altitude, bearing)
            }
        )
        routePlaybackEngineRef.value = routePlaybackEngine
        serviceScope.launch {
            routePlaybackEngine?.state?.collect { state ->
                routeControlStateListener?.invoke(state.isPlaying)
                if (state.isPlaying) _simulationState.update { it.copy(isSimulating = true) }
                else if (!simulationController.isRunning) _simulationState.update { it.copy(isSimulating = false) }
            }
        }
    }

    private fun createFloatingWindowListener() = object : FloatingWindowManager.FloatingWindowListener {
        override fun onDirection(auto: Boolean, angle: Double, r: Double) { movementController.processDirection(auto, angle, r) }
        override fun onPositionSelected(wgsLat: Double, wgsLng: Double, alt: Double) { simulationController.setPositionWgs84(wgsLat, wgsLng, alt) }  // ✅ 不再交换参数
        override fun onSpeedChanged(speedMs: Float) { movementController.setSpeed(speedMs) }
    }

    private fun initFloatingWindow() {
        floatingWindowManager = FloatingWindowManager(this, serviceScope)
        floatingWindowManager?.setListener(createFloatingWindowListener())
        try { if (Settings.canDrawOverlays(this)) floatingWindowManager?.init() }
        catch (e: Exception) { Timber.e(e, "FloatingWindowManager init failed") }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // ✅ 修复 H2：检查服务是否已完全初始化
        if (!isInitialized) {
            Timber.e("onStartCommand called before service is fully initialized")
            return START_NOT_STICKY
        }
        
        when (intent?.action) {
            ACTION_START -> commandHandler.handleActionStart(intent)
            ACTION_STOP -> simulationController.stopSimulation()
            ACTION_UPDATE -> commandHandler.handleActionUpdate(intent)
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (isCleaningUp) return
        isCleaningUp = true
        try {
            if (simulationController.isRunning) simulationController.stopSimulation()
            if (isJoystickVisible || floatingWindowManager != null) {
                floatingWindowManager?.destroy(); isJoystickVisible = false; floatingWindowManager = null
            }
            stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
        } catch (e: Exception) { Timber.e(e, "onTaskRemoved cleanup failed") }
        finally { isCleaningUp = false }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        runCatching { simulationController.isRunning = false; setStaticRunning(false) }
        runCatching { _simulationState.update { SimulationState() } }
        runCatching { simulationController.cancelMoveJob(); serviceScope.cancel() }
        runCatching { movementController.shutdown() }
        runCatching { floatingWindowManager?.setListener(null); floatingWindowManager?.destroy() }
        isJoystickVisible = false; floatingWindowManager = null
        runCatching { routePlaybackEngine?.destroy(); routePlaybackEngine = null; routePlaybackEngineRef.value = null }
        runCatching { positionInjector.removeTestProviders() }
        runCatching { notificationManager.unregisterNoteActionReceiver() }
        runCatching { prefs.unregisterOnSharedPreferenceChangeListener(prefsListener) }
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }

    fun setSpeedMode(mode: String) { movementController.setSpeedMode(mode) { newMode -> _simulationState.update { it.copy(speedMode = newMode) } } }
    fun setSpeed(speed: Float) = movementController.setSpeed(speed)
    private fun getAltitudeFromPrefs(): Double = prefs.getFloat(PrefsConfig.Settings.KEY_ALTITUDE, 0f).toDouble()
    fun getCurrentLocation(): Pair<Double, Double> = positionInjector.getCurrentPosition()
    fun getCurrentLocationGcj02(): Pair<Double, Double> = positionInjector.getCurrentPositionGcj02()

    private var loggingEnabled = true
    private fun updateLoggingTree(enabled: Boolean) {
        loggingEnabled = enabled
        if (enabled) { if (Timber.forest().none { it is Timber.DebugTree }) Timber.plant(Timber.DebugTree()) }
        else { Timber.forest().filterIsInstance<Timber.DebugTree>().forEach { Timber.uproot(it) } }
    }
    private fun initLoggingFromPrefs() {
        loggingEnabled = prefs.getBoolean(PrefsConfig.Settings.KEY_LOGGING, true)
        if (!loggingEnabled) updateLoggingTree(false)
    }
}
