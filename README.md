# 虚拟定位（Virtual Location）

<p>
  <img alt="Platform" src="https://img.shields.io/badge/Android-10%2B(API%2029)-3DDC84?logo=android&logoColor=white" />
  <img alt="Language" src="https://img.shields.io/badge/Kotlin-2.0.21-7F52FF?logo=kotlin&logoColor=white" />
  <img alt="UI" src="https://img.shields.io/badge/Material%203-Glassmorphism-4F46E5" />
  <img alt="License" src="https://img.shields.io/badge/License-GPL--3.0-blue" />
  <img alt="Version" src="https://img.shields.io/badge/Version-1.7.0-success" />
</p>

> **最新版本**：v1.7.0 ｜ [下载 APK](https://github.com/Rose088211/MockLocations/releases)

基于 **Kotlin + MVVM + Android 10+** 开发的虚拟定位应用。通过系统 Mock Location Provider 修改设备位置，**无需 ROOT**；采用 **玻璃化（Glassmorphism）UI** 与 **Material Design 3** 设计语言，内置**中英双语**（含地图底图语言）与摇杆、悬浮窗、路线模拟等完整能力。

## 🎬 演示视频

<video src="screenshots/demo.mp4" controls muted playsinline width="320"></video>

> 视频为真机录制的英文界面演示（44 秒）。如果你的客户端不支持内嵌播放，可[点此打开 demo.mp4](screenshots/demo.mp4)。

## 📸 界面截图（English UI）

| 启动页 | 主界面（单点定位） | 路线模拟 |
| :---: | :---: | :---: |
| <img src="screenshots/01-splash.png" width="240" /> | <img src="screenshots/02-main-map.png" width="240" /> | <img src="screenshots/06-route-simulation.png" width="240" /> |
| **Splash** | **Map · Single point** | **Route simulation** |

| 设置 | 历史记录 | 收藏 |
| :---: | :---: | :---: |
| <img src="screenshots/03-settings.png" width="240" /> | <img src="screenshots/04-history.png" width="240" /> | <img src="screenshots/05-favorites.png" width="240" /> |
| **Settings** | **History** | **Favorites** |

## ✨ 项目亮点

- 🌐 **完整中英双语**：应用内 `设置 → Language` 一键切换「跟随系统 / 简体中文 / English」，界面文案、悬浮窗、通知栏、对话框与**地图底图地名**同步切换，英文模式下各缩放级别、各图层均无中文
- 🪟 **玻璃化 UI（Glassmorphism）**：半透明磨砂卡片、高光描边、渐变背景与渐变主视觉，亮色/暗色两套材质分别调校透明度
- 🖼️ **全新自适应图标**：深空蓝紫渐变 + 玻璃拟态定位针，支持暗色背景与 Android 13 单色主题图标（monochrome）
- 🌙 **夜间模式**：手动适配全部界面元素，切换顺滑无闪烁
- 🎮 **悬浮窗控制**：摇杆窗、小地图窗、历史窗、路线控制条，支持自由拖动与一键切换
- 🛣️ **路线模拟**：多点路线规划、0.5x–4x 速度倍率、步行/跑步/骑行模式、循环播放
- 🏗️ **现代架构**：MVVM + Delegate + StateFlow + ServiceConnector 桥接层
- ⚡ **性能优化**：无高频动画常驻重绘、空闲 0 帧渲染、4x 路线播放无掉帧
- 🧠 **内存安全**：LeakCanary（Debug）、LRU 地址缓存、协程作用域规范管理

## 📱 核心功能

### 定位模拟
- ✅ **TestProvider 机制**：无需 ROOT，通过系统 API 模拟 GPS / Network 定位
- ✅ **连续移动**：悬浮摇杆或八方向按钮控制方向与速度，实时更新位置
- ✅ **多速度模式**：步行（默认 5 km/h）、跑步（12 km/h）、骑行（20 km/h），可分别调节
- ✅ **随机偏移**：模拟真实行走轨迹，降低位置异常感
- ✅ **海拔与精度**：自定义海拔、定位精度圈与卫星数量

### 地图交互
- ✅ **高德地图 3D SDK**：3D 地图、POI 搜索、正/逆地理编码
- ✅ **标记选点**：点击或长按地图落点，支持拖拽微调
- ✅ **定位蓝点**：实时显示当前位置
- ✅ **图层切换**：标准地图、卫星地图、夜景地图
- ✅ **智能搜索**：默认 20 km 范围，结果较少时自动扩大至 50 km
- ✅ **坐标输入**：支持 GCJ-02 / WGS-84 / BD-09 坐标系转换输入

### 位置管理
- ✅ **历史记录**：自动记录模拟过的位置与搜索记录，支持删除与过期清理
- ✅ **收藏夹**：收藏常用位置，一键切换
- ✅ **位置分享**：分享坐标给好友
- ✅ **路线库**：保存与复用路线

### 悬浮窗系统
- ✅ **四种窗口**：摇杆窗、小地图窗、历史窗、路线控制条，一键切换
- ✅ **拖动与关闭**：所有悬浮窗支持自由拖动与快速关闭
- ✅ **主题同步**：跟随系统深色/浅色模式自动换肤
- ✅ **通知栏控制**：前台服务通知提供「显示/隐藏摇杆」快捷操作

### 界面与语言
- ✅ **应用内语言切换**：设置 → Language → System default / 简体中文 / English
- ✅ **地图底图语言**：英文模式下通过 `MapLanguage` 强制保持英文，切换卫星/夜景图层与深浅色后仍保持
- ✅ **自适应图标**：渐变背景 + 玻璃定位针，Android 13+ 主题图标支持单色层

## 🛠️ 技术栈

| 类别 | 技术 | 版本 |
|------|------|------|
| 语言 | Kotlin | 2.0.21 |
| 构建 | Android Gradle Plugin / Gradle | 8.13.0 / 9.3.1 |
| 架构 | MVVM + Delegate + StateFlow | - |
| UI | Material Design 3 + ViewBinding | 1.12.0 |
| 地图 | 高德地图 3D SDK（含定位/搜索） | 11.1.001 |
| 数据库 | Room | 2.7.0 |
| 依赖注入 | Koin | 3.5.6 |
| 异步 | Coroutines + Flow | 1.10.2 |
| 网络 | OkHttp + Gson | 4.12.0 / 2.11.0 |
| 日志 | Timber | 5.0.1 |
| 内存检测 | LeakCanary（Debug） | 2.14 |
| 测试 | JUnit4 | 4.13.2 |

### 最低要求
- **Android 10+（API 29–36）**
- **JDK 17+**
- **Gradle 9.3+**

## 🚀 快速开始

### 1. 配置高德地图 Key

高德 Key 需绑定「应用包名 + 签名 SHA1」，请按以下步骤申请：

1. 访问 [高德开放平台](https://console.amap.com/dev/key/app) 创建应用与 Key（服务平台选 Android）
2. 包名填写 `com.mockloc`
3. 获取调试签名 SHA1：

```powershell
keytool -list -v -keystore "$env:USERPROFILE\.android\debug.keystore" -alias androiddebugkey -storepass android -keypass android | Select-String SHA1
```

4. 在项目根目录创建/修改 `local.properties`：

```properties
sdk.dir=D\:\\Android\\SDK
AMAP_API_KEY=你的高德Key
```

> ⚠️ `local.properties` 已被 `.gitignore` 忽略。未配置有效 Key 时，主界面会弹出「Map unavailable」提示卡片而不是空白网格。

### 2. 编译运行

```bash
git clone <repository-url>
cd MockLocations

# Windows
.\gradlew.bat :app:assembleDebug

# macOS / Linux
./gradlew :app:assembleDebug
```

产物位于 `app/build/outputs/apk/debug/app-debug.apk`。也可用 Android Studio 打开项目后点击 Run。

> 💡 体验流畅度建议构建 Release 包；Debug 包包含 Timber 日志与 LeakCanary，会额外消耗性能。

### 3. 开启模拟位置权限

1. 打开 **设置 → 开发者选项**
2. 找到 **选择模拟位置信息应用**
3. 选择 **虚拟定位 / Virtual Location**

## 📋 权限说明

### 必需权限

| 权限 | 说明 | 用途 |
|------|------|------|
| `ACCESS_FINE_LOCATION` | 精确定位 | 模拟 GPS 定位 |
| `ACCESS_COARSE_LOCATION` | 粗略定位 | 模拟网络定位 |
| `ACCESS_MOCK_LOCATION` | 模拟定位 | 在开发者选项中显示本应用 |
| `SYSTEM_ALERT_WINDOW` | 悬浮窗 | 显示摇杆/地图/历史悬浮窗 |

### 可选权限

| 权限 | 说明 | 用途 |
|------|------|------|
| `ACCESS_BACKGROUND_LOCATION` | 后台定位 | Android 10+ 后台持续模拟 |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_LOCATION` | 前台服务 | 保持定位服务运行 |
| `RECEIVE_BOOT_COMPLETED` | 开机自启 | 开机后恢复上次模拟位置 |
| `VIBRATE` | 震动 | 摇杆/按钮触觉反馈 |
| `REQUEST_INSTALL_PACKAGES` | 安装 APK | 应用内检查并安装更新 |

## 🎮 使用说明

1. **选择位置**
   - 点击/长按地图，或拖拽红色标记
   - 搜索框搜索地点、地址
   - 「Enter coords」输入经纬度（支持 GCJ-02 / WGS-84 / BD-09）
2. **开始模拟**：点击左上角定位 FAB 启动，位置卡片显示 `Simulating`
3. **移动控制**：切到后台后浮窗自动出现，拖动摇杆或按方向键移动；可在悬浮窗切换步行/跑步/骑行
4. **路线模拟**：在 BottomSheet 切到 `Route simulation`，依次点击地图添加路线点，使用速度倍率与循环按钮播放
5. **停止模拟**
6. **语言切换**：`Settings → Language → English / 简体中文 / System default`

## ⚙️ 设置选项

### Movement（移动设置）
- **Walking speed**：默认 5 km/h
- **Running speed**：默认 12 km/h
- **Cycling speed**：默认 20 km/h

### Location（定位设置）
- **Altitude**：模拟位置海拔
- **Update frequency**：极速 / 快速 / 标准 / 省电（50 / 100 / 200 / 500 ms）
- **Random offset**：随机偏移
- **Joystick type**：摇杆模式 / 按钮模式
- **Haptic feedback**：拖动摇杆时震动反馈

### Other（其他设置）
- **Language**：System default / 简体中文 / English
- **Start on boot**：开机自动恢复上次模拟位置
- **History retention**：7 / 14 / 30 天或永久保存
- **Logging**：调试日志开关
- **About the app**：版本信息与检查更新

## 🏗️ 架构设计

```mermaid
flowchart TB
    subgraph UI["UI Layer"]
        MainFragment["MainFragment + Delegates"]
        OtherPages["History / Favorites / Settings / Permission"]
    end
    subgraph VM["ViewModel Layer"]
        MV["MainViewModel / MapViewModel / SimulationViewModel / RouteViewModel"]
    end
    subgraph Bridge["Connector"]
        SC["LocationServiceConnector"]
    end
    subgraph Service["Service Layer"]
        LS["LocationService (TestProvider)"]
        FWM["FloatingWindowManager"]
        SIM["SimulationController / MovementController / RoutePlaybackEngine"]
    end
    subgraph Data["Data Layer"]
        Room["Room Database"]
        Repos["Repositories"]
        AMap["高德地图 SDK"]
    end
    UI --> VM --> SC --> LS
    LS --> FWM
    LS --> SIM
    VM --> Repos --> Room
    UI --> AMap
```

### 关键设计

- **Delegate 拆分**：`MainFragment` 的交互逻辑拆为 `SearchDelegate`、`SimulationDelegate`、`RouteEditDelegate`、`ThemeDelegate`、`DialogDelegate`、`PermissionDelegate`、`MapDelegate` 等，职责单一、便于维护。
- **ServiceConnector 桥接层**：`LocationServiceConnector` 通过 `flatMapLatest` 透传 `LocationService` 的 `StateFlow`，ViewModel 不直接持有 Service 引用，断开连接自动回退默认值。
- **Manager + Controller 悬浮窗**：`FloatingWindowManager` 统一管理 `JoystickWindowController`、`MapWindowController`、`HistoryWindowController`、`RouteControlWindowController` 的创建、切换、主题同步与销毁。
- **国际化**：`LocaleHelper` 基于 AppCompat per-app language，配合 `values-en/strings.xml`、`AutoStoreLocales` 与 `locales_config.xml`；`MapLanguage` 处理高德与系统语言相关的特殊行为。

## ⚡ 性能优化

- **移除常驻无限动画**：去掉主界面 FAB 与悬浮窗确认按钮的 `pulseInfinite` 无限动画，空闲时窗口不再以 60fps 持续重绘（实测空闲 5 秒渲染帧数 301 → 0）
- **热路径去抖**：位置卡片文本仅在数值变化时 `setText`；移除 40Hz 更新路径中的 `ObjectAnimator`、淡入动画与日志字符串拼接
- **状态流减负**：`resetShouldMove*` 状态未变化时不触发额外发射；路线播放位置更新直接写入（内部已有锁），不再逐点派发协程
- **地图图层精简**：关闭室内地图，定位蓝点使用 `LOCATION_TYPE_SHOW` + 1 秒间隔，避免随高频模拟位置反复重绘
- **实测（MEIZU 18 Pro / Android 13）**：4x 路线播放 10 秒渲染 400 帧、Janky 0%、99 分位 10ms

## ❓ 常见问题

### Q: 地图一直显示「Map unavailable」或灰白网格？
A: 通常是高德 Key 未配置或鉴权失败（Key 必须绑定包名 `com.mockloc` 与签名 SHA1）。按「快速开始 → 配置高德地图 Key」处理。Key 无效时应用会显示提示卡片。

### Q: 切换成英文后地图上还有中文地名？
A: 高德国内瓦片的地名由服务端下发，SDK 的 `setMapLanguage("en")` 仅对海外图源生效；另外 SDK 在 `setMapType` 时会重置语言。当前实现会在英文模式下通过底层 `MapConfig` 保持英文，并在切换卫星/夜景图层、深浅色主题后重新应用，确保各缩放级别无中文地名。若你仍看到中文，可先确认语言已切到 English 并重新进入地图。

### Q: 桌面上的应用名称不会随应用内语言切换？
A: 桌面图标名称由系统桌面按「系统语言」解析 `@string/app_name`。Android 13+ 通过系统按应用语言设置（`LocaleManager`）可同步更新桌面名称，部分第三方桌面需要刷新或重启后生效；Android 12 及以下系统桌面只跟随系统语言，应用内切换不会影响桌面名称。

### Q: 悬浮窗不显示？
A: 确认已授予悬浮窗权限、模拟服务已启动且应用处于后台（应用在前台时悬浮窗会自动隐藏）。

### Q: 无法模拟定位？
A: 依次检查：定位权限已授予；开发者选项中「选择模拟位置信息应用」已选本应用；是否授予后台定位权限；是否将应用加入电池优化白名单。

### Q: 位置跳动或不稳定？
A: 关闭随机偏移；调低更新频率（选择「省电」）；检查是否有其他定位应用干扰。

## 📁 项目结构

```text
app/src/main/
├── java/com/mockloc/
│   ├── VirtualLocationApp.kt          # Application 初始化（Koin、渠道、高德隐私）
│   ├── ui/
│   │   ├── main/                      # 主界面（MVVM + Delegate）
│   │   ├── history/                   # 历史记录
│   │   ├── favorite/                  # 收藏
│   │   ├── settings/                  # 设置（含语言切换）
│   │   ├── permission/                # 权限引导
│   │   ├── splash/                    # 启动页
│   │   └── update/                    # 更新对话框
│   ├── service/                       # LocationService、悬浮窗控制器、路线引擎
│   ├── core/                          # ServiceConnector、动画库、地图工具
│   ├── data/                          # Room 数据库与 Repository
│   ├── util/                          # LocaleHelper、MapLanguage、坐标转换等
│   └── widget/                        # JoystickView、ButtonView
└── res/
    ├── layout/                        # 玻璃化界面布局
    ├── drawable/ + drawable-night/    # 玻璃材质、图标、渐变
    ├── values/ + values-night/        # 色板、主题、字符串
    ├── values-en/strings.xml          # 英文文案（261 条全覆盖）
    └── xml/locales_config.xml         # 应用语言配置
```

## 📝 版本历史

完整变更见 [CHANGELOG.md](CHANGELOG.md)。

- **Unreleased**：中英双语（含地图底图）、玻璃化 UI、全新自适应图标、地图渲染性能优化、地图语言切换修复
- **v1.7.0**：依赖注入统一（Koin）、代码质量提升、竞态条件修复
- **v1.6.3**：修复悬浮窗内存泄漏风险
- **v1.6.0**：Delegate 模式拆分 + ServiceConnector 桥接层
- **v1.5.0**：路线模拟与循环播放
- **v1.4.1**：修复升级数据丢失问题

## 🚧 路线图

- [ ] 支持用户自定义主题色
- [ ] 添加 E2E 测试（Espresso）
- [ ] 集成性能监控与崩溃上报
- [ ] Release 构建启用代码混淆与资源压缩

## 📄 开源协议

本项目基于 **GPL-3.0** 协议开源，详见 [LICENSE](LICENSE)。

## 🙏 致谢

- [影梭 (gogogo)](https://github.com/zcshou/gogogo) - 参考项目
- [高德地图 SDK](https://lbs.amap.com/) - 地图与定位服务
- [Material Design](https://material.io/) - 设计规范
- [Android Jetpack](https://developer.android.com/jetpack) - 现代化开发组件

## 📮 贡献指南

欢迎提交 Issue 或 Pull Request：

1. Fork 本仓库
2. 创建特性分支（`git checkout -b feature/AmazingFeature`）
3. 提交更改（`git commit -m 'Add some AmazingFeature'`）
4. 推送分支（`git push origin feature/AmazingFeature`）
5. 开启 Pull Request

## ⚠️ 免责声明

**本应用仅供学习与研究使用，请勿用于任何违法用途。** 使用本应用所产生的一切后果由使用者自行承担，开发者不对因使用本应用而导致的任何直接或间接损失负责。

---

<div align="center">

**Made with ❤️ by MockLoc Team**

[⭐ Star this repo](https://github.com/zhai110/MockLocations) · [🐛 Report Bug](https://github.com/zhai110/MockLocations/issues) · [💡 Request Feature](https://github.com/zhai110/MockLocations/issues)

</div>
