# MockLocations 虚拟定位项目 — 深度架构分析报告

> **初始分析日期**：2026-05-22  
> **最后更新**：2026-05-22 20:30 GMT+8  
> **代码规模**：98 个 Kotlin 文件 / 约 13,984 行  
> **Sprint 1 进度**：1/4 完成（H1 ✅）

---

## 一、项目架构现状评估

### 1.1 现有架构优点

#### ✅ 分层结构清晰，职责边界明确

项目已形成完整的五层结构：

```
UI 层       ──  MainActivity / MainFragment + 8 个 Delegate / HistoryActivity / FavoriteActivity
ViewModel 层──  MainViewModel / MapViewModel / SimulationViewModel / RouteViewModel / SettingsViewModel
Service 层  ──  LocationService + SimulationController + RoutePlaybackEngine + MovementController + PositionInjector
Repository 层── LocationRepository / SearchRepository / RouteRepository / FavoriteRepository
Data 层     ──  Room DB (4 表) + PoiSearchHelper + Koin DI 模块
```

各层之间的依赖方向正确（UI → ViewModel → Repository → Data），无逆向依赖。

#### ✅ Koin DI 完整覆盖

所有 ViewModel 和 Repository 均通过 `DatabaseModule` + `RepositoryModule` 声明，构造函数注入，无手动 `new` 实例化。`LocationServiceConnector` 同样通过 Koin 管理，服务连接生命周期可预期。

#### ✅ LocationServiceConnector 抽象层设计优秀

用 `flatMapLatest` 替代 500ms 轮询，ViewModel 不直接持有 `LocationService?`，消除了大量 `?.` 空判断。`execute`/`query` 安全接口在 Service 断开时静默处理，完全解耦 ViewModel 与 Service 生命周期。

#### ✅ 并发安全设计层次分明

- `PositionInjector`：`ReentrantLock` 保护位置数据读写
- `SimulationController`：`Mutex`（协程级） + `synchronized(loopLock)` 双重保护
- `RoutePlaybackEngine`：`ReentrantLock` 保护路线点集合
- `MovementController`：单线程 `ExecutorService` 隔离移动计算

#### ✅ 统一错误处理模型

`AppResult<T>` sealed class + `safeCall`/`onSuccess`/`onError`/`map` 扩展，贯穿全部 Repository 操作，避免了裸 try-catch 散落各处。

#### ✅ MainFragment Delegate 拆分合理

8 个 Delegate（SearchDelegate / SimulationDelegate / RouteEditDelegate / MapDelegate / ThemeDelegate / DialogDelegate / PermissionDelegate / ActivityResultHandler）使 MainFragment 控制在 ~293 行，职责清晰，可独立修改。

#### ✅ Service 层模块化彻底

`LocationService` (~270 行) 通过提取 `SimulationController`、`RoutePlaybackEngine`、`MovementController`、`PositionInjector`、`FloatingWindowManager`、`ServiceCommandHandler`、`ServiceNotificationManager` 等专职类，已从最初的"神类"演变为轻量协调器。

#### ✅ PrefsConfig 统一常量管理

所有 SharedPreferences 文件名和键名集中在 `PrefsConfig` 嵌套 object 中，消除了 magic string 散落代码各处的问题。

#### ✅ 坐标系边界明确

GCJ-02 / WGS-84 的转换责任明确：UI 层传 GCJ-02，`ServiceCommandHandler` 负责统一转换，`ServiceCommandHelper` 注释清楚标注了约定。`isGcj02=false` 时有运行时断言警告，防止上下游误用。

---

### 1.2 核心问题与痛点

#### 🔴 P0 级：必须关注

**P0-1：~~`MapUtils` 类名冲突（二义性）~~**  ✅ **[已修复 2026-05-22]**  
> `com.mockloc.util.MapUtils` → `com.mockloc.util.CoordConverter`（重命名 + 合并 `CoordinateUtils.roundCoordinate()`），10 个引用文件全部更新，全限定名 workaround 已消除，`MapInteractionHandler` 别名已移除。详见 #方案A 执行记录。

**P0-2：`FloatingWindowManager` 直接依赖 `LocationService`**  
`FloatingWindowManager` 构造函数持有 `LocationService` 引用，并直接访问 `service.sharedMapState`、`service.resources`，形成了 Service 内部子组件反向引用宿主的反模式。当悬浮窗逻辑需要单元测试或迁移到其他宿主时，无法解耦。

**P0-3：`FloatingWindowManager.initializeControllers()` 与 `createControllerIfNeeded()` 逻辑重复**  
两个方法均可触发 Controller 创建，且 `initializeControllers()` 中硬编码了与 `ensureControllerFactory()` 几乎相同的 factory 构建逻辑（代码重复约 20 行），违反 DRY 原则，容易出现"修了一处、漏了另一处"的 bug。

**P0-4：`MapViewModel` 直接操作 SharedPreferences**  
`MapViewModel.restoreMapState()` / `saveMapState()` 直接读写 SP，未通过 Repository 层。这违背了 ViewModel 不直接操作持久层的约定，且 `MapViewModel` 中存在 `ClassCastException` 防护（说明 SP 存储格式曾变更过），潜在的数据损坏风险尚未根本消除。

#### 🟡 P1 级：值得关注

**P1-1：`RouteEditDelegate.createRoutePointIcon()` 图形代码不属于 Delegate**  
约 60 行 Bitmap 绘制代码（Bezier 曲线、路线点图标生成）直接写在 `RouteEditDelegate` 中，导致 Delegate 兼顾 UI 交互协调和图形渲染两种职责，应抽取为独立的 `RoutePointIconFactory`。

**P1-2：`MovementController` 使用 `CountDownTimer`（主线程）+ `ExecutorService`（子线程）混合执行**  
`CountDownTimer.onTick()` 在主线程回调，内部 `moveExecutor.execute{}` 再派发到子线程，两套线程管理机制混用，不符合项目已有的 Coroutines 协程风格，且 `CountDownTimer` 在 Activity 重建时需手动管理，容易遗漏。

**P1-3：`service/` 包内存在业务逻辑（`FloatingHistoryAdapter`、`FloatingSearchDelegate`、`HistoryLayoutBuilder` 等）**  
悬浮窗专属的 Adapter、布局构建器等 6 个文件与核心服务文件混在 `service/` 包中，随着悬浮窗功能扩展，`service/` 包将越来越臃肿，应迁移至独立的 `service/floating/` 子包。

**P1-4：`AppDatabase` 注释与实际版本不一致**  
文件头注释写"version 2: 添加搜索历史表"，但 `@Database(version = 6)` 且存在 `MIGRATION_5_6`，注释严重滞后，新成员容易误判数据库演化历史。

**P1-5：`AddressCache` 混合了内存缓存管理与 SharedPreferences 持久化两种职责**  
`AddressCache` 同时承担 LRU 内存缓存管理和 SharedPreferences 持久化存储（`saveCacheToPrefs` / `loadCacheFromPrefs`），导致缓存模块对 Android `Context` 产生框架强依赖，不可在纯 JVM 环境单独测试。逆地理编码实际由 `MainViewModel.getAddressFromLocation()` 调用，AddressCache 本身不含 AMap SDK 依赖。`saveScope` 存在缺少 `SupervisorJob()` 的协程规范偏差（见 P1-8）。

**P1-6：`MapDelegate` 包含地理编码请求（`mainViewModel.getAddressFromLocation()`）**  
`MapDelegate` 在 `updateLocationInfo()` 中直接调用 `mainViewModel.getAddressFromLocation()`，且带有 3 秒节流限制（`GEOCODE_THROTTLE_MS`），但节流状态是 Delegate 局部变量，Fragment 重建后节流计时器重置，可能在快速重建场景下触发重复请求。

**P1-7：`HistoryActivity` 是文件规模最大的 Activity（411 行），有进一步拆分空间**  
历史记录页承担了搜索过滤、批量删除、空状态管理、联动收藏页等多种交互，建议引入专属 `HistoryViewModel`。

**P1-8：`WindowControllerFactory` 中 2 处 `KoinJavaComponent.get()` 绕过 DI**  
`createMapController()` 通过 `KoinJavaComponent.get<SearchRepository>()` 和 `createHistoryController()` 通过 `KoinJavaComponent.get<LocationRepository>()` 运行时获取 Repository。虽然 Factory 本身不在 Koin 容器中（构造参数含运行时依赖），但 Repository 可改为构造函数注入，消除 Koin API 直接调用，提升可测试性。建议等 H2（FloatingWindowHost 接口抽取）完成后一并处理。

**P1-9：`AddressCache.saveScope` 缺少 `SupervisorJob()`**  
`private val saveScope = CoroutineScope(Dispatchers.IO)` 使用裸 `Job()`，若 `performSave()` 抛出未捕获异常将导致 saveScope 整体取消，后续所有缓存保存静默失败（无日志、无崩溃）。虽然 `performSave()` 内已有 try-catch 全覆盖，实际故障概率极低（仅 JVM Error 级别异常可穿透），但违反了 Kotlin 协程 IO scope 最佳实践。建议在下一次修改 AddressCache 时顺带改为 `Dispatchers.IO + SupervisorJob()`。

#### 🟢 P2 级：未来可改善

**P2-1：`core/utils/MapUtils`（class）未纳入 Koin DI**  
该类持有 `AMap` 实例，目前在 `MapDelegate` 等处按需 `new MapUtils(aMap)` 实例化，与其他工具类的管理方式不一致。

**P2-2：`UpdateChecker` / `UpdateDownloader` / `UpdateInfo` 未使用 Repository 抽象**  
更新检查逻辑直接在 Application 层通过 `UpdateChecker` 调用，未通过 Repository 抽象，难以替换或 mock 更新来源。

**P2-3：~~`CoordinateUtils` 与 `util/MapUtils` 功能重叠~~**  ✅ **[已修复 2026-05-22]**  
`CoordinateUtils.roundCoordinate()` 已合并入 `CoordConverter`，`CoordinateUtils.kt` 文件已删除。

**P2-4：`core/animation/` 被拆分为 4 个文件，但职责边界不够清晰**  
`AnimationManager`、`FeedbackAnimator`、`MiscAnimator`、`TransitionAnimator` 四个文件的职责划分缺乏文档，外部调用者需要查阅 4 个文件才能确定用哪个。

**P2-5：`FavoriteRepository` 独立存在但可能与 `LocationRepository` 中的收藏逻辑重叠**  
`LocationRepository` 已管理 `FavoriteLocation`，而又存在独立的 `FavoriteRepository`，需确认两者分工清晰，避免双写场景。

---

## 二、重构优先级清单

### 2.1 高优先级（P0，2 周内处理）

| # | 问题 | 风险等级 | 影响范围 |
|---|------|----------|----------|
| H1 | `MapUtils` 类名冲突 | ✅ 已修复 | `util/MapUtils` → `CoordConverter`（2026-05-22 执行） |
| H2 | `FloatingWindowManager` 反向依赖 `LocationService` | 可测试性/可维护性 | 悬浮窗全模块 |
| H3 | `initializeControllers()` 与 `createControllerIfNeeded()` 重复 | 逻辑不一致隐患 | 悬浮窗 Controller 创建 |
| H4 | `MapViewModel` 直接操作 SharedPreferences | 数据可靠性 | 地图状态持久化 |

### 2.2 中优先级（P1，下个迭代处理）

| # | 问题 | 原因 |
|---|------|------|
| M1 | `RouteEditDelegate` 内联图形绘制代码 | 职责混乱 |
| M2 | `MovementController` CountDownTimer + Executor 混用 | 协程化统一风格 |
| M3 | `service/` 包悬浮窗子模块散落 | 可维护性 |
| M4 | `AppDatabase` 注释与版本脱节 | 文档可信度 |
| M5 | `AddressCache` 双重职责 | 可测试性 |
| M6 | `HistoryActivity` 超400行，缺专属 ViewModel | 可维护性 |
| M7 | `WindowControllerFactory` 内 `KoinJavaComponent.get()` 绕过 DI | 可测试性 |
| M8 | `AddressCache.saveScope` 缺 `SupervisorJob()` | 协程规范 |

### 2.3 低优先级（P2，未来迭代处理）

| # | 问题 |
|---|------|
| L1 | `core/utils/MapUtils` 未纳入 DI |
| L2 | 更新模块缺 Repository 抽象 |
| L3 | 动画模块 4 文件职责文档缺失 |
| L4 | `FavoriteRepository` 与 `LocationRepository` 分工确认 |

---

## 三、详细重构方案

### 3.1 H1 — ~~解决 `MapUtils` 类名冲突~~ ✅ **[已执行 2026-05-22]**

**问题描述**：  
`com.mockloc.util.MapUtils`（object，纯函数，坐标转换） 与 `com.mockloc.core.utils.MapUtils`（class，有状态，封装 AMap 实例）同名，import 语句需要全限定名规避，已在多处文件出现。

**重构方案**：
```
重命名方案（推荐）：
  com.mockloc.util.MapUtils          → com.mockloc.util.CoordConverter
  com.mockloc.core.utils.MapUtils    → com.mockloc.core.utils.AMapHelper  (或保留 MapUtils)

步骤：
1. 将 com.mockloc.util.MapUtils 重命名为 CoordConverter（或 CoordinateConverter）
2. 全局搜索替换所有 import / 引用（约 15 处）
3. 确认 util/CoordinateUtils.kt 是否可合并到 CoordConverter，避免第三个坐标类
4. 更新 ServiceCommandHandler、PositionInjector、SimulationDelegate 等引用方
```

**预期收益**：消除歧义，减少全限定名引用，提升代码可读性。

---

### 3.2 H2 — 解耦 `FloatingWindowManager` 对 `LocationService` 的直接依赖

**问题描述**：  
`FloatingWindowManager` 持有 `service: LocationService`，直接访问 `service.sharedMapState`（Flow）和 `service.resources`（系统资源）。

**重构方案**：
```kotlin
// 抽取接口，仅暴露 FloatingWindowManager 实际需要的能力
interface FloatingWindowHost {
    val sharedMapState: StateFlow<MapState>
    val resources: Resources
    val systemThemeIsNight: Boolean
}

// LocationService 实现接口
class LocationService : Service(), FloatingWindowHost { ... }

// FloatingWindowManager 依赖接口而非具体类
class FloatingWindowManager(
    private val host: FloatingWindowHost,   // 替换 service: LocationService
    private val serviceScope: CoroutineScope
) { ... }
```

**预期收益**：FloatingWindowManager 可独立测试（mock FloatingWindowHost），Service 内部变更不影响悬浮窗逻辑。

---

### 3.3 H3 — 合并 `initializeControllers()` 与 `createControllerIfNeeded()`

**问题描述**：  
两个方法均可触发 WindowControllerFactory 构建和 Controller 创建，逻辑重复，维护时需同步修改两处。

**重构方案**：
```kotlin
// 保留 createControllerIfNeeded() 作为唯一入口（按需懒加载）
// 删除 initializeControllers()，将其唯一调用点改为分别调用 createControllerIfNeeded()

fun show(windowType: WindowType = currentWindowType) {
    // ...
    val controller = createControllerIfNeeded(windowType)  // 统一入口
    // ...
}

// createControllerIfNeeded() 内部已包含 ensureControllerFactory()
// 无需 initializeControllers() 的预热逻辑（Controller 按需创建即可）
```

**预期收益**：消除 ~40 行重复代码，单一入口，维护成本降低。

---

### 3.4 H4 — `MapViewModel` 地图状态持久化通过 Repository 层

**问题描述**：  
`MapViewModel.saveMapState()` 直接调用 `getSharedPreferences(PrefsConfig.MAP_STATE_FILE, ...)` 读写，绕过 Repository 层，且历史格式变更导致的 `ClassCastException` 修复方案为"捕获并清除"，存在潜在数据损坏。

**重构方案**：
```kotlin
// 新增 MapStateRepository（或并入现有 Repository）
interface MapStateRepository {
    fun saveMapState(center: LatLng, zoom: Float)
    fun restoreMapState(): MapSavedState?
    fun saveMarkedPosition(latLng: LatLng, altitude: Double)
    fun restoreMarkedPosition(): MarkedPositionState?
}

class MapStateRepositoryImpl(context: Context) : MapStateRepository {
    // 封装 SP 读写，统一处理历史格式兼容
    // 所有 ClassCastException 防护集中于此
}

// MapViewModel 构造注入 MapStateRepository
class MapViewModel(private val mapStateRepo: MapStateRepository) : ViewModel()
```

**预期收益**：ViewModel 无 SP 直接操作，历史格式兼容逻辑集中管理，可 mock 测试。

---

### 3.5 M1 — 提取 `RoutePointIconFactory`

**问题描述**：  
`RouteEditDelegate.createRoutePointIcon()` 包含约 60 行 Bezier + Canvas 图形代码，Delegate 不应负责 Bitmap 生成。

**重构方案**：
```kotlin
// 新建 com.mockloc.core.graphics.RoutePointIconFactory
object RoutePointIconFactory {
    fun createIcon(label: String, bgColor: Int, density: Float): BitmapDescriptor { ... }
}

// RouteEditDelegate 调用
val icon = RoutePointIconFactory.createIcon(label, bgColor, fragment.resources.displayMetrics.density)
```

**预期收益**：Delegate 行数减少 ~60 行，图标生成逻辑可独立单测（Bitmap 输出可验证）。

---

### 3.6 M2 — `MovementController` 协程化

**问题描述**：  
`CountDownTimer`（主线程） + `ExecutorService`（子线程）混合，与项目其余 Coroutines 风格不一致，且 `ExecutorService.awaitTermination()` 在 Service 销毁时存在最多 2 秒阻塞。

**重构方案**：
```kotlin
class MovementController(
    private val positionInjector: PositionInjector,
    private val prefs: SharedPreferences,
    private val scope: CoroutineScope  // 注入 scope，由 LocationService 管理生命周期
) {
    private var moveJob: Job? = null

    private fun startAutoMove() {
        if (moveJob?.isActive == true) return
        moveJob = scope.launch(Dispatchers.Default) {
            while (isActive && joystickR > 0.01) {
                performAutoMoveStep()
                delay(JOYSTICK_MOVE_INTERVAL_MS)
            }
            isAutoMoving = false
        }
        isAutoMoving = true
    }

    fun cancelAutoMove() {
        moveJob?.cancel()
        moveJob = null
        isAutoMoving = false
    }

    fun shutdown() {
        cancelAutoMove()  // 无需等待线程结束，协程取消即时
    }
}
```

**预期收益**：统一协程风格，消除线程池管理代码，`shutdown()` 无阻塞，内存安全。

---

### 3.7 M3 — `service/` 包悬浮窗子模块归档

**当前 `service/` 包中属于"悬浮窗子模块"的文件**（建议迁入 `service/floating/`）：
```
FloatingHistoryAdapter.kt
FloatingLocationHelper.kt
FloatingSearchDelegate.kt
HistoryCleanupHelper.kt
HistoryLayoutBuilder.kt
HistoryWindowController.kt
JoystickUiBuilder.kt
JoystickWindowController.kt
MapInteractionHandler.kt
MapUiInitializer.kt
MapWindowController.kt
MapWindowControllerParams.kt
RouteControlWindowController.kt
WindowAnimationHelper.kt
WindowController.kt
WindowControllerFactory.kt
WindowStateMachine.kt
WindowViewHelper.kt
DragHelper.kt
DragLinearLayout.kt
```

**保留在 `service/` 根目录的文件**：
```
LocationService.kt
ServiceCommandHandler.kt
ServiceCommandHelper.kt
ServiceNotificationManager.kt
SimulationController.kt
RoutePlaybackEngine.kt
MovementController.kt
PositionInjector.kt
FloatingWindowManager.kt
```

---

## 四、重构路线图

### 4.1 第一阶段 — 消除高风险问题（建议 Sprint 1，1~2 周）

> **当前 Sprint 1 进度：1/4 完成（2026-05-22）**

| 任务 | 具体动作 | 状态 |
|------|----------|------|
| 解决 MapUtils 类名冲突 | `util/MapUtils` → `CoordConverter` + 合并 `CoordinateUtils` | ✅ **已完成** |
| 合并 Controller 创建方法 | 删除 `initializeControllers()`，统一到 `createControllerIfNeeded()` | ⬜ 待执行 |
| 修复 AppDatabase 注释 | 补全 v3~v6 迁移历史描述 | ⬜ 待执行 |
| 整理 service/floating/ 子包 | IDE Refactor > Move，不改文件内容 | ⬜ 待执行 |

### 4.2 第二阶段 — 架构边界修复（建议 Sprint 2，2~3 周）

| 任务 | 具体动作 | 风险 |
|------|----------|------|
| 抽取 `FloatingWindowHost` 接口 | 新建接口，LocationService 实现，FloatingWindowManager 改用接口 | 中（需同步修改两个类） |
| 新增 `MapStateRepository` | 封装地图状态 SP 读写，MapViewModel 注入 | 中（需修改 Koin 模块 + ViewModel 构造） |
| 提取 `RoutePointIconFactory` | 移动图形代码，Delegate 调用工厂 | 低（纯抽取，功能不变） |
| 分离 `AddressCache` 职责 | 让 AddressCache 只做存储，geocode 调用移到 ViewModel 或 Repository | 中（需调整调用链） |

### 4.3 第三阶段 — 协程化与质量提升（建议 Sprint 3，2~3 周）

| 任务 | 具体动作 | 风险 |
|------|----------|------|
| `MovementController` 协程化 | 替换 CountDownTimer + ExecutorService | 中（需仔细验证移动精度） |
| `HistoryActivity` 引入专属 ViewModel | 提取数据逻辑，Activity 降至 < 200 行 | 中（需迁移 Flow 订阅） |
| 核查 `FavoriteRepository` vs `LocationRepository` 分工 | 确认无重叠写入，统一接口 | 低 |
| 补全单元测试（Repository 层） | 利用 Koin test 模块 mock | 低（功能不变） |

---

## 五、重构后项目结构

```
com.mockloc/
├── VirtualLocationApp.kt
│
├── core/                          # 跨模块共享的基础设施
│   ├── animation/
│   │   ├── AnimationManager.kt
│   │   ├── FeedbackAnimator.kt
│   │   ├── MiscAnimator.kt
│   │   └── TransitionAnimator.kt
│   ├── common/
│   │   ├── AppResult.kt
│   │   ├── RouteModels.kt
│   │   └── SimulationState.kt
│   ├── graphics/
│   │   └── RoutePointIconFactory.kt   # 新增：路线点图标工厂
│   ├── service/
│   │   └── LocationServiceConnector.kt
│   └── utils/
│       └── MapUtils.kt                # AMap 封装类（待重命名 AMapHelper）
│
├── data/
│   ├── db/
│   │   ├── AppDatabase.kt             # 注释补全，v1~v6 完整迁移历史
│   │   ├── FavoriteLocation(Dao).kt
│   │   ├── HistoryLocation(Dao).kt
│   │   ├── SavedRoute(Dao).kt
│   │   └── SearchHistory(Dao).kt
│   ├── di/
│   │   ├── DatabaseModule.kt
│   │   └── RepositoryModule.kt        # 新增 MapStateRepository 绑定
│   ├── repository/
│   │   ├── FavoriteRepository.kt
│   │   ├── LocationRepository.kt
│   │   ├── MapStateRepository.kt      # 新增：地图状态持久化
│   │   ├── RouteRepository.kt
│   │   └── SearchRepository.kt
│   └── search/
│       └── PoiSearchHelper.kt
│
├── receiver/
│   └── BootReceiver.kt
│
├── service/                           # 核心服务
│   ├── LocationService.kt             # 实现 FloatingWindowHost 接口
│   ├── FloatingWindowManager.kt       # 依赖 FloatingWindowHost 接口
│   ├── MovementController.kt          # 协程化（替换 CountDownTimer）
│   ├── PositionInjector.kt
│   ├── RoutePlaybackEngine.kt
│   ├── ServiceCommandHandler.kt
│   ├── ServiceCommandHelper.kt
│   ├── ServiceNotificationManager.kt
│   ├── SimulationController.kt
│   └── floating/                      # 悬浮窗子模块（新增子包）
│       ├── DragHelper.kt
│       ├── DragLinearLayout.kt
│       ├── FloatingHistoryAdapter.kt
│       ├── FloatingLocationHelper.kt
│       ├── FloatingSearchDelegate.kt
│       ├── HistoryCleanupHelper.kt
│       ├── HistoryLayoutBuilder.kt
│       ├── HistoryWindowController.kt
│       ├── JoystickUiBuilder.kt
│       ├── JoystickWindowController.kt
│       ├── MapInteractionHandler.kt
│       ├── MapUiInitializer.kt
│       ├── MapWindowController.kt
│       ├── MapWindowControllerParams.kt
│       ├── RouteControlWindowController.kt
│       ├── WindowAnimationHelper.kt
│       ├── WindowController.kt
│       ├── WindowControllerFactory.kt
│       ├── WindowStateMachine.kt
│       └── WindowViewHelper.kt
│
├── ui/
│   ├── favorite/
│   │   ├── FavoriteActivity.kt
│   │   └── FavoriteAdapter.kt
│   ├── history/
│   │   ├── HistoryActivity.kt         # 精简至 < 200 行
│   │   ├── HistoryAdapter.kt
│   │   ├── HistoryViewModel.kt        # 新增：HistoryActivity 专属 ViewModel
│   │   └── SearchHistoryAdapter.kt
│   ├── main/
│   │   ├── MainActivity.kt
│   │   ├── MainFragment.kt
│   │   ├── MainViewModel.kt
│   │   ├── MapViewModel.kt            # 注入 MapStateRepository，移除直接 SP 操作
│   │   ├── RouteViewModel.kt
│   │   ├── SimulationViewModel.kt
│   │   └── delegate/
│   │       ├── ActivityResultHandler.kt
│   │       ├── DialogDelegate.kt
│   │       ├── MainFragmentInitializer.kt
│   │       ├── MapDelegate.kt
│   │       ├── PermissionDelegate.kt
│   │       ├── RouteEditDelegate.kt   # 移除图标绘制代码，调用 RoutePointIconFactory
│   │       ├── SearchDelegate.kt
│   │       ├── SimulationDelegate.kt
│   │       ├── ThemeDelegate.kt
│   │       └── ThemeStyleHelper.kt
│   ├── permission/
│   │   └── PermissionGuideActivity.kt
│   ├── search/
│   │   └── SearchResultAdapter.kt
│   ├── settings/
│   │   ├── SettingsActivity.kt
│   │   ├── SettingsThemeHelper.kt
│   │   └── SettingsViewModel.kt
│   ├── splash/
│   │   └── SplashActivity.kt
│   └── update/
│       └── UpdateDialogFragment.kt
│
├── util/
│   ├── AddressCache.kt                # 拆分：仅保留缓存存储逻辑
│   ├── CoordConverter.kt              # ✅ 坐标转换 + 精度统一（原 MapUtils + CoordinateUtils 已合并）
│   ├── CrashHandler.kt
│   ├── PermissionHelper.kt
│   ├── PrefsConfig.kt
│   ├── ProviderConstants.kt
│   ├── ThemeUtils.kt
│   ├── UIFeedbackHelper.kt
│   ├── UpdateChecker.kt
│   ├── UpdateDownloader.kt
│   └── UpdateInfo.kt
│
└── widget/
    ├── ButtonView.kt
    └── JoystickView.kt
```

---

## 六、风险评估与规避措施

### 6.1 ~~重命名 `MapUtils` 风险~~ ✅ **[已执行完毕，风险已消除]**

> 2026-05-22 执行结果：10 个引用文件全部更新，零残留引用，零编译错误。历史记录保留供后续类似重构参考。

| 风险 | 概率 | 影响 | 实际结果 |
|------|------|------|----------|
| 遗漏某处引用导致编译失败 | 中 | 低 | 未发生 — 通过 grep 全量验证确认零残留 |
| 测试文件中的引用未同步更新 | 低 | 低 | 已同步 — `MapUtilsTest.kt` → `CoordConverterTest.kt` |

### 6.2 `FloatingWindowHost` 接口抽取风险

| 风险 | 概率 | 影响 | 规避措施 |
|------|------|------|----------|
| 接口定义不完整，漏掉方法 | 中 | 中（运行时 NPE） | 先让接口只包含 `sharedMapState` 和 `resources`，后续按需扩展 |
| `LocationService` 实现接口时漏掉方法 | 低 | 低（编译时发现） | 利用 Kotlin `is` 检查进行接口约束 |

### 6.3 `MovementController` 协程化风险

| 风险 | 概率 | 影响 | 规避措施 |
|------|------|------|----------|
| `delay()` 精度低于 `CountDownTimer` | 低 | 低（200ms 间隔，误差可接受） | 设备实测对比，允许 ±10ms 误差 |
| scope 取消时移动步骤正在执行导致位置"卡帧" | 低 | 低 | `cancelAndJoin()` 代替 `cancel()`，等待当前步骤完成 |
| 注入 scope 的生命周期与 MovementController 不匹配 | 中 | 中（内存泄漏） | 使用 `LocationService.serviceScope`（与 Service 生命周期绑定）注入 |

### 6.4 `MapStateRepository` 引入风险

| 风险 | 概率 | 影响 | 规避措施 |
|------|------|------|----------|
| 历史 SP 数据格式与新 Repository 不兼容 | 中 | 中（地图状态重置） | Repository 实现中保留 `ClassCastException` 防护和默认值回退逻辑 |
| Koin 模块注册顺序导致 ViewModel 获取 null | 低 | 低（编译时 Koin 验证） | 在 `RepositoryModule` 中声明 `MapStateRepository`，与其他 repo 统一管理 |

### 6.5 `service/floating/` 子包迁移风险

| 风险 | 概率 | 影响 | 规避措施 |
|------|------|------|----------|
| 移动文件后包内部循环引用 | 低 | 低（编译时发现） | 使用 IDE Refactor > Move，让 IDE 自动更新所有 import |
| XML 布局文件中的 class 引用（`DragLinearLayout`）未更新 | 中 | 中（运行时 ClassNotFoundException） | 迁移后全局搜索 XML 中的 `com.mockloc.service.DragLinearLayout`，统一更新包路径 |

### 6.6 总体建议

1. **每个重构点单独一个 PR**，避免大爆炸式合并，出问题时可精确回滚。
2. **每个 PR 先写/更新单元测试**，保证重构前后行为不变。
3. **阶段一（高优先级）完成后运行全量 Gradle Build + Lint**，确保无编译错误再进入阶段二。
4. **`FloatingWindowManager` 的测试**：引入 `FloatingWindowHost` mock 接口后，建议编写基础集成测试，验证 `show/hide/destroy` 状态机转换正确。
5. **DB Migration**：每次新增 Room 实体字段或表结构变更时，`AppDatabase` 注释必须同步更新，建议在 Code Review checklist 中加入此项。

---

> **分析日期**：2026-05-22（初次生成）  
> **最后更新**：2026-05-22 20:30（审计修正）  
> **变更记录**：
> - 2026-05-22 20:30：修复 P1-5 事实性错误、标记 H1/P2-3 已修复、补录 P1-8/P1-9、更新 Sprint 1 进度、修正第五节结构图
> - 2026-05-22 20:04：初次生成，基于 98 文件 / ~13,984 行全量分析

*代码持续演进中，建议每次大规模重构后重新运行分析。*
