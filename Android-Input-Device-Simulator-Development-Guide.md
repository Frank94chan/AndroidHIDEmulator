# AndroidHIDEmulator 工程架构与开发指导书

> **文档适用范围**：本文档面向参与 `AndroidHIDEmulator` 维护与二次开发的工程师，内容严格对应当前代码仓库真实实现与工具链配置。

---

## 第 1 章 系统整体架构与模块边界

### 1.1 技术栈基线
- **开发语言与运行时**：Kotlin `2.4.21`（通过 AGP Built-in Kotlin 编译，`JvmTarget.JVM_17`），Kotlinx Coroutines `1.11.0`。
- **构建系统与 SDK**：Gradle `9.9.2` + Android Gradle Plugin `9.5.3`，`compileSdk = 37.1`、`targetSdk = 37`、`minSdk = 28`。
- **界面框架**：Jetpack Compose BOM `2026.11.01`（Material3 `1.5.0`，使用非弃用的 `SliderState` / `rememberSliderState` API）。
- **测试体系**：JUnit Jupiter `6.1.3`（运行于 Gradle 9 JUnit Platform）。

### 1.2 单向分层依赖架构
代码库严格遵循 **自底向上单向依赖**，禁止底层（`model` / `hid` / `transport` / `engine`）反向依赖 Jetpack Compose UI 组件，确保核心算法与状态机可在纯 JVM 环境毫秒级运行单元测试：

```text
ui (Compose Screens / Components / Keyboard / Icons / Theme)
        │  订阅 StateFlow，调用 Engine 操作与触觉接口
        ▼
engine (InputEngine / InputStateMachine / TouchFilter / GestureRecognizer / InertiaScroller / OsShortcutRouter / MobileMacroRunner / SensorController / HapticFeedbackController / SettingsRepository)
        │  构建 HID 字节报文、调用 TransportAdapter 发送
        ▼
transport (TransportAdapter / BluetoothHidTransport / BluetoothHostDiscoveryManager / HidReportDispatcher / MockTransport)
        │  依赖标准 HID 描述符与报文规范
        ▼
hid (HidConstants / HidDescriptor / HidReportBuilder / KeycodeMapper)
        │  零 Android 运行时依赖的纯协议层
        ▼
model (AppSettings / DeviceModeType / ConnectionState / UnifiedEvent)
```

### 1.3 应用生命周期与前台保活 (`HidApplication` / `MainActivity` / `HidForegroundService`)
1. **`HidApplication`**：全局单例持有唯一的 `BluetoothHidTransport` 与 `InputEngine` 实例；当用户授予 `BLUETOOTH_CONNECT` 等蓝牙权限或应用进入前台时完成 `ensureTransportInitialized()`。
2. **`MainActivity`**：
   - 使用 `enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT), navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))` 配合 `WindowInsets.systemBars` 实现 API 36/37 强制 Edge-to-Edge 全屏适配（`themes.xml` 中不配置过时的状态栏着色属性）。
   - 运行时动态请求 Android 12+ 的 `BLUETOOTH_CONNECT` / `BLUETOOTH_SCAN` / `BLUETOOTH_ADVERTISE`（旧版系统回退 `ACCESS_FINE_LOCATION`）以及 Android 13+ 的 `POST_NOTIFICATIONS`。
   - 基于 `settingsFlow.keepScreenOn` 与连接状态动态控制 `WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON`。
3. **`HidForegroundService`**：
   - 声明 `android:foregroundServiceType="connectedDevice"`，在蓝牙连接建立时维持高优先级进程存活，并使用带 10 分钟超时上限的 WakeLock。
   - 通知栏直接暴露 `ACTION_CLEAR_ALL`（紧急复位全键防卡死）与 `ACTION_DISCONNECT` 快捷动作。

---

## 第 2 章 蓝牙 HID 协议栈与传输层

### 2.1 HID 描述符策略与跨系统兼容性 (`HidDescriptor` / `HidDescriptorProfile`)
传统单一固定 HID 描述符在多平台场景存在两大痛点：
1. **iOS / iPadOS 兼容性问题**：复合描述符中若包含非 MFi 认证的游戏手柄集合（Report ID 3），iPhone/iPad 可能拒绝激活鼠标指针或连接失败。
2. **移动端软键盘冲突**：Android / iOS 只要检测到外设声明了键盘集合（Usage `0x06`），便会自动隐藏受控机自身的屏幕虚拟输入法。

为此，系统在 [`HidDescriptor.kt`](app/src/main/java/io/github/frank94chan/androidhidemulator/hid/HidDescriptor.kt) 将四大 HID 集合拆分为独立字节片段，并通过 `descriptorForProfile()` 与 `subclassForProfile()` 动态组合：

| Profile 枚举 | 包含集合字节数组 | SDP Subclass | 设计用途 |
| :--- | :--- | :---: | :--- |
| `COMBO_ALL` | Keyboard + Mouse + Gamepad + Consumer | `SUBCLASS_COMBO` (`0xC0`) | PC / Linux / macOS / Android 全功能控制 |
| `IOS_COMPAT` | Keyboard + Mouse + Consumer | `SUBCLASS_COMBO` (`0xC0`) | 专优适配 iOS / iPadOS 键鼠指针与遥控 |
| `MOUSE_MEDIA_ONLY` | Mouse + Consumer | `SUBCLASS_MOUSE` (`0x80`) | 纯鼠媒遥控，使受控手机保留系统软键盘 |
| `GAMEPAD_ONLY` | Gamepad + Consumer | `SUBCLASS_NONE` (`0x00`) | 专用于游戏，避免被主机识别为外接键盘 |

> 注意：`GAMEPAD_COLLECTION_BYTES` 在 Hat Switch（Unit: Angular Pos `0x14`, Physical Max `315`）之后**显式重置** `Physical Maximum = 0` 与 `Unit = None`，防止全局项目状态泄漏到后续 Button 位图导致主机驱动解析异常。

### 2.2 四类 HID Input/Output 报文 Schema (`HidConstants` / `HidReportBuilder`)

| Report ID | 设备类型 | 长度 | 字节分布定义 |
| :---: | :--- | :---: | :--- |
| **`1`** | **Keyboard** | 8 B | `[0]` Modifiers 位图（Bit 0–7: LCtrl/LShift/LAlt/LGui/RCtrl/RShift/RAlt/RGui）；`[1]` 保留字节 `0x00`；`[2..7]` 排序后的 6-Key Rollover HID Usage 阵列（超过 6 键全 slot 填 `0x01` `ErrorRollOver`）；含 5-bit Output LEDs（Bit 1 = CapsLock） |
| **`2`** | **Mouse** | 5 B | `[0]` 5 键位图（Left/Right/Middle/Back/Forward）；`[1]` X 位移 `[-127, 127]`；`[2]` Y 位移 `[-127, 127]`；`[3]` 垂直滚轮 `[-127, 127]`；`[4]` 水平滚轮 AC Pan `[-127, 127]` |
| **`3`** | **Gamepad** | 9 B | `[0]` 左摇杆 X、`[1]` 左摇杆 Y、`[2]` 右摇杆 X、`[3]` 右摇杆 Y（均 `[-127, 127]`）；`[4]` 左扳机 LT、`[5]` 右扳机 RT（`[0, 255]`）；`[6]` 低 4 位为 8 向 Hat（`0` 归中、`1..8` 顺时针方向），高 4 位填充；`[7..8]` 16 个按键位图 |
| **`4`** | **Consumer** | 2 B | 16 位位掩码：`[0]`（Play/Pause, Next, Prev, Stop, Vol+, Vol-, Mute, AC Back）；`[1]`（AC Home, AC Search, Brightness+, Brightness-, AL Keyboard Layout, iOS Keyboard Eject, AL Terminal Lock (`0x019E`), Menu） |

> Per Bluetooth HID Profile v1.1 Section 3.3.2，Report ID `1` 与 `2` 严格固定分配给 Keyboard 与 Mouse。

### 2.3 `BluetoothHidTransport`、`HidReportDispatcher` 与 `MockTransport`
- **连接与恢复状态机**：`BluetoothHidTransport` 通过 `BluetoothHidDevice.registerApp(...)` 注册选定 `HidDescriptorProfile` 的 SDP Settings，监听 `ACTION_CONNECTION_STATE_CHANGED` 与 `ACTION_BOND_STATE_CHANGED`，支持断链自动重试（上限 2 次）、手动断连保护窗口（`3500ms`）以及连接超时防护（`10_000ms`）。切换 `HidDescriptorProfile` 时支持热重注册 App。
- **非阻塞包调度 (`HidReportDispatcher`)**：
  - 使用单线程 `ScheduledExecutorService` 避免 `Thread.sleep` 阻塞关键 P0/P1 键盘/鼠标按键报文。
  - 针对高频触摸鼠标位移（`REPORT_ID_MOUSE` 且 `dx/dy/wheel/pan` 非全零），采用 **8ms 时间窗口增量合包（Coalescing）**，显著降低蓝牙 L2CAP 队列拥塞。
  - 发送前根据 `HidDescriptorProfile` 自动过滤当前描述符未声明的 Report ID（如 `MOUSE_MEDIA_ONLY` 下丢弃键盘/手柄报文）。
  - 使用无装箱原始 `LongArray(64)` 环形缓冲区统计延迟直方图（`LatencyDiagnostics`），每 `500ms` 节流刷新 UI 状态流。
  - **P0 分步释放**：紧急清空与断连时按 `5ms` 节拍依次发送全零键盘/鼠标/手柄/媒体复位包。
- **`MockTransport`**：实现完全一致的 `TransportAdapter` 接口，模拟连接状态与 CapsLock HID LED 回环切换，支撑在无蓝牙硬件的桌面 JVM 上执行全量引擎测试。

---

## 第 3 章 核心输入引擎与触摸算法 (`engine/`)

### 3.1 `InputStateMachine` 并发安全与修饰键策略
- 使用 `AtomicInteger` / `AtomicBoolean` / `CopyOnWriteArraySet` / `ConcurrentHashMap` 维护键鼠、手柄与媒体按键状态，并通过不可变缓存集合减少 120Hz 高频输入下的堆内存分配。
- 支持三种修饰键模式（`ModifierKeyMode`）：`LATCH`（点击锁定/再点解锁）、`ONE_SHOT`（触发下一次普通按键后自动释放且不泄漏给多键 Rollover）与 `HOLD`（仅按住生效）。
- `resetAll(clearLatches)` 配合 `InputEngine.emergencyClearAll()` 在 `150ms` 事务边界内清空亚像素累积残留、取消连发协程并复位所有状态。

### 3.2 `InputEngine` 关键机制
1. **亚像素指针与滚轮平滑累加**：对浮点移动与双指滑动余数在 `residualLock` 保护下保留小数部分并在超时后自动清零，兼顾慢速精确瞄准与快速甩动加速。
2. **CapsLock 双向同步并发防护**：
   - 本地按下 `KEY_CAPS_LOCK` 时在 `capsLockSync` 锁内原子切换 `stateMachine` 并下发键盘报文；
   - `init` 中使用 `CoroutineStart.UNDISPATCHED` 启动 `transport.keyboardLedState.drop(1).collect` 监听主机 LED 回调，并在写入前校验 `transport.keyboardLedState.value == ledByte`，防止 Coroutines 异步初始重放或快速双击时旧事件回写覆盖最新状态。
3. **OS 自适应快捷键路由 (`OsShortcutRouter`)**：根据 `TargetOsPlatform`（`PC_WINDOWS_LINUX`、`ANDROID`、`IOS_IPADOS`、`MACOS`）及当前是否支持键盘描述符，智能路由“返回、回到桌面、应用切换、软键盘弹出/切换、系统搜索”等操作（无键盘描述符时自动回退至 Consumer Control HID 指令）。
4. **文本注入归一化 (`KeycodeMapper` + `InputEngine.sendString`)**：自动将全角中文标点/数字（如 `，。！？（）：「」`、全角数字与 `\r\n`）归一化映射为标准 ASCII HID 按键序列并串行稳定下发。

### 3.3 防误触 (`TouchFilter`) 与手势识别 (`GestureRecognizer` / `InertiaScroller`)
- **`TouchFilter`**：
  - 优先过滤硬件 `toolType == 5`（`TOOL_TYPE_PALM`）并锁定当前触摸序列直到所有手指抬起；
  - 对触控面积过滤特别跳过 `size == 1.0f` 哨兵值（部分机型将所有正常手指上报表征为 `1.0f`），仅过滤真正过大的 `size in 0.01f..0.99f && size > palmSizeThreshold`；
  - 边缘保护带（`edgeGuardBandDp`，默认 `16dp`）仅拦截主指初次 `ACTION_DOWN`，避免误杀双指滚动时贴近边缘落下的第二根手指。
- **`GestureRecognizer` & `InertiaScroller`**：区分点击间隔识别单击左键、双击按住拖拽（取消挂起的左键脉冲计时避免状态打架）、双指点击右键、双指滚动与离手惯性 Fling、以及三指滑动桌面手势（3 指退化为 2 指时重设质心防止产生瞬移跳变）。

---

## 第 4 章 Jetpack Compose UI 体系 (`ui/`)

- **导航与屏幕方向锁定 (`MainContainerScreen`)**：
  - 顶部统一状态栏（蓝牙连接态胶囊、实时延迟、紧急全部释放、设备管理/诊断日志/设置入口）+ 模式切换栏。
  - `MOUSE`（键鼠一体）与 `PRESENTER` 锁定竖屏；`GAMEPAD` 自动切换 `SCREEN_ORIENTATION_SENSOR_LANDSCAPE`；切屏通过 `InputEngine.switchMode` 互斥加锁并执行 `150ms` 冷却事务。
- **工作空间面板**：
  - [`MouseScreen.kt`](app/src/main/java/io/github/frank94chan/androidhidemulator/ui/screens/MouseScreen.kt)：支持“触控板优先 / 键盘鼠标协同”工作区布局切换，动态分配上下比例并绑定独立手势热区。
  - [`PortraitKeyboard.kt`](app/src/main/java/io/github/frank94chan/androidhidemulator/ui/keyboard/PortraitKeyboard.kt) 与 [`KeyboardGroups.kt`](app/src/main/java/io/github/frank94chan/androidhidemulator/ui/keyboard/KeyboardGroups.kt)：四组切换布局（ABC 字母、123 符号、方向/编辑、Fn/快捷键），支持 CapsLock LED 状态实时高亮与文本注入弹窗（[`TextInjectionDialog.kt`](app/src/main/java/io/github/frank94chan/androidhidemulator/ui/keyboard/TextInjectionDialog.kt)）。
  - [`GamepadScreen.kt`](app/src/main/java/io/github/frank94chan/androidhidemulator/ui/screens/GamepadScreen.kt) & 通用组件（[`VirtualStick.kt`](app/src/main/java/io/github/frank94chan/androidhidemulator/ui/components/VirtualStick.kt)、[`DpadWidget.kt`](app/src/main/java/io/github/frank94chan/androidhidemulator/ui/components/DpadWidget.kt)、[`PadButton.kt`](app/src/main/java/io/github/frank94chan/androidhidemulator/ui/components/PadButton.kt)）。
  - [`SettingsScreen.kt`](app/src/main/java/io/github/frank94chan/androidhidemulator/ui/screens/SettingsScreen.kt)：统一封装 `SettingSlider` 组件适配 Material3 `1.5.0` 的 `Slider(state = rememberSliderState(...))`，配合 `LaunchedEffect` 同步外部参数重置状态，消除全部 Compose 弃用警告。

---

## 第 5 章 构建工具链、安全签名、ABI 分包与自动化流

### 5.1 AGP 9.5.3 与 Built-in Kotlin DSL
- 根工程 [build.gradle.kts](build.gradle.kts) 与模块 [app/build.gradle.kts](app/build.gradle.kts) 已全面迁移至 **AGP 9 内置 Kotlin 支持**：
  - 已移除过时的 `org.jetbrains.kotlin.android` 插件声明。
  - 使用 `compileSdk { version = release(37) { minorApiLevel = 1 } }` 与 `targetSdk = 37`。
  - 编译目标使用类型安全的 `kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }`，替代废弃的 `kotlinOptions {}`。
  - 单元测试在 `testOptions.unitTests.all { it.useJUnitPlatform() }` 启用 JUnit Platform 运行 JUnit Jupiter `6.1.3`。

### 5.2 Release 按 CPU 架构（ABI）分包与 `versionCode` 映射
在 `app/build.gradle.kts` 中配置：
```kotlin
splits {
    abi {
        isEnable = true
        reset()
        include("arm64-v8a", "armeabi-v7a", "x86_64")
        isUniversalApk = true
    }
}
```
并通过 AGP 9 `androidComponents.onVariants(selector().withBuildType("release"))` 为各 Release 变体输出映射唯一 `versionCode`（`appVersionCode * 10 + offset`）：

| 输出包类型 (`ABI Filter`) | `versionCode` 偏移量 | 说明 |
| :--- | :---: | :--- |
| `universal` (`null`) | `+0` | 包含全部架构原生库（如 `libandroidx.graphics.path.so`）的通用包 |
| `armeabi-v7a` | `+1` | 32 位 ARM 设备精简包 |
| `arm64-v8a` | `+2` | 64 位 ARM 主流真机首选精简包 |
| `x86_64` | `+4` | 64 位 x86 模拟器 / 桌面环境精简包 |

### 5.3 Release 签名安全策略
1. **凭据优先级**：`app/build.gradle.kts` 按顺序读取 `keystore/keystore.properties`、`keystore.properties`，并允许环境变量 `RELEASE_*` / `ANDROID_KEYSTORE_*` 覆盖，统一采用 PKCS12 密钥库。
2. **密钥隔离与门禁**：`.gitignore` 屏蔽 `keystore/` 与 `*.jks`/`*.properties`；`verifyReleaseSigningConfig` 在缺少完整签名凭据时阻断正式构建（仅在显式传入 `-PallowUnsignedRelease=true` 时允许未签名验证编译）。

---

## 第 6 章 测试策略与扩展开发指南

### 6.1 单元测试体系（JUnit Jupiter `6.1.3`）
四个单元测试套件均运行在纯 JVM（`unitTests.isReturnDefaultValues = true`）：
1. [`HidReportBuilderTest.kt`](app/src/test/java/io/github/frank94chan/androidhidemulator/HidReportBuilderTest.kt)：校验四大 Report 字节结构、范围钳位、6KRO 溢出标记、4 套描述符集合尺寸与 SDP Subclass、字母/符号键值映射。
2. [`InputStateMachineTest.kt`](app/src/test/java/io/github/frank94chan/androidhidemulator/InputStateMachineTest.kt)：校验鼠标按住与拖拽冲突消解、CapsLock 本地切换与 `MockTransport` LED 同步、亚像素累积、慢速指针去加速、手柄重复包节流与 Fail-Safe 重置。
3. [`InputEngineFeatureTest.kt`](app/src/test/java/io/github/frank94chan/androidhidemulator/InputEngineFeatureTest.kt)：校验全角标点归一化、不可映射字符检测、跨平台（macOS/Android/iOS/PC）导航路由与 Profile 降级回退、宏中断复位。
4. [`TouchAndGestureTest.kt`](app/src/test/java/io/github/frank94chan/androidhidemulator/TouchAndGestureTest.kt)：校验掌心过滤与序列锁、边缘保护带只限主指、单击/双击拖拽/双指滚动惯性及三指切换质心防跳变。

执行命令：
```bash
./gradlew testDebugUnitTest --no-daemon
```

### 6.2 常见扩展步骤
- **新增目标系统平台或系统级快捷键**：
  1. 在 `model/AppSettings.kt` 扩展 `TargetOsPlatform`；
  2. 在 `hid/HidConstants.kt` 补充对应 Usage，并在 `engine/OsShortcutRouter.kt` 增加映射及无键盘描述符下的 Consumer Control 回退逻辑；
  3. 在 `InputEngineFeatureTest.kt` 补充跨 Profile 路由断言。
- **调整或新增 HID 描述符模板**：
  1. 在 `model/AppSettings.kt` 新增 `HidDescriptorProfile`；
  2. 在 `hid/HidDescriptor.kt` 组合所需字节集合并在 `subclassForProfile()` 返回匹配的 SDP Subclass；
  3. 同步在 `HidReportBuilderTest.kt` 校验 Report ID 存在性与字节长度边界。
- **修改发布版本号策略**：
  - 手动调整根目录 [`version.json`](version.json) 中的 `"version"` 与 `"versionCode"`，Release 分架构包将自动继承基础 `versionCode * 10 + offset` 编码。
