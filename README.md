# AndroidHIDEmulator（Android 多模态蓝牙 HID 外设模拟器）

[![Android 9+ (API 28+)](https://img.shields.io/badge/Android-9%2B%20(API%2028%2B)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
[![CI](https://github.com/Frank94Chan/AndroidHIDEmulator/actions/workflows/ci.yml/badge.svg)](https://github.com/Frank94Chan/AndroidHIDEmulator/actions/workflows/ci.yml)
[![Release](https://img.shields.io/badge/Release-v0.1.0-007ACC?style=flat-square&logo=git&logoColor=white)](https://github.com/Frank94Chan/AndroidHIDEmulator/releases)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![AGP](https://img.shields.io/badge/AGP-9.5.3-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com/build)
[![Gradle](https://img.shields.io/badge/Gradle-9.9.2-02303A?style=flat-square&logo=gradle&logoColor=white)](https://gradle.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203%20(1.5.0)-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg?style=flat-square)](LICENSE)

> **AndroidHIDEmulator**（`io.github.frank94chan.androidhidemulator`）是一款基于 Android 原生 `BluetoothHidDevice` Profile（Android 9 / API 28+）构建的低延迟多模态无线外设控制器，可将 Android 手机直接模拟为免驱标准蓝牙**键鼠一体控制器、双摇杆游戏手柄与跨平台媒体演示遥控器**，适用于 Windows / Linux PC、macOS、Android 手机/平板/TV 及 iOS / iPadOS 设备。

---

## 🌟 核心特性

### 1. 三大工作空间与四合一 HID 能力
- **键鼠一体（`MOUSE` / `KEYBOARD` 统一竖屏工作空间）**：上半区高精度多指触控板（单指移动/点击、双击拖拽、双指滚动与惯性 Fling、三指系统手势、陀螺仪飞鼠）+ 下半区可调节高度（默认 `48%`，`35%–65%` 可调）的多分组竖屏键盘（ABC 字母、123 符号、方向/编辑、Fn/快捷键与文本批量注入）。
- **游戏手柄（`GAMEPAD` 横屏双持）**：双虚拟摇杆（动态/固定原点与死区平滑重映射）、LT/RT 扳机、8 向十字键（Hat Switch）、ABXY/肩键与 Turbo 连发控制（`5–20 Hz` 可调）、体感辅助瞄准。
- **演示 / 媒体（`PRESENTER`）**：根据目标宿主操作系统在桌面演示快捷控键与移动端系统导航遥控间自适应切换。

### 2. 四套蓝牙 HID 描述符策略（跨系统兼容）
| 描述符配置 (`HidDescriptorProfile`) | SDP Subclass | 包含 Report 集合 | 典型适用场景 |
| :--- | :---: | :--- | :--- |
| `COMBO_ALL`（默认） | `0xC0` | 键盘(ID 1) + 鼠标(ID 2) + 手柄(ID 3) + 媒体(ID 4) | Windows / Linux / macOS / Android 全功能控制 |
| `IOS_COMPAT` | `0xC0` | 键盘(ID 1) + 鼠标(ID 2) + 媒体(ID 4) | 兼容 iPhone / iPad（规避非 MFi 手柄导致光标失效/拒连） |
| `MOUSE_MEDIA_ONLY` | `0x80` | 鼠标(ID 2) + 媒体(ID 4) | 控制 Android/iOS 时保留受控端系统软键盘 |
| `GAMEPAD_ONLY` | `0x00` | 手柄(ID 3) + 媒体(ID 4) | 纯手柄场景，避免被主机误识别为外接键盘 |

### 3. 工程质量与安全保障
- **低延迟与防误触**：`HidReportDispatcher` 8ms 鼠标合包调度 + 64 槽位延迟环状诊断缓冲区；`TouchFilter` 边缘防误触保护带与大面积掌心误触锁定（兼容 `size == 1.0f` 触控面板哨兵值）。
- **P0 故障安全复位**：断连、切后台或一键紧急释放时分步发送全零清理报文，防止键盘粘滞或鼠标左键卡死；`InputEngine` 对 CapsLock 乐观切换与主机 HID LED 回调做同步互斥防护。
- **隐私与本地隔离**：绝不收集、记录或上传任何用户输入序列，所有 HID 报文均在本地经单播蓝牙直连受控主机。
- **物理马达反馈**：通过 `HapticFeedbackController` 驱动 `VibratorManager` / `Vibrator` 提供可调倍率硬件震动反馈。

---

## 🛠️ 技术栈与工具链版本

| 组件 / 依赖 | 版本 |
| :--- | :--- |
| **JDK / JVM Target** | **JDK 25**（字节码目标 `JvmTarget.JVM_17`） |
| **Gradle Wrapper** | `9.9.2`（含 SHA-256 分发包校验） |
| **Android Gradle Plugin (AGP)** | `9.5.3`（启用 Built-in Kotlin） |
| **Kotlin / Compose Compiler** | `2.4.21` |
| **Android SDK (`compileSdk` / `targetSdk` / `minSdk`)** | `37.1`（`platforms;android-37.1`）/ `37` / `28`（Android 9+） |
| **Jetpack Compose BOM** | `2026.11.01`（Material3 `1.5.0`） |
| **AndroidX 核心库** | `core-ktx:1.19.1`、`lifecycle:2.11.1`、`activity-compose:1.13.0` |
| **Kotlinx Coroutines** | `1.11.0` |
| **单元测试框架** | JUnit Jupiter `6.1.3`（`junit-bom` + `junit-platform-launcher`） |

---

## 🏗️ 工程目录结构

```text
AndroidHIDEmulator/
├── .github/
│   ├── ISSUE_TEMPLATE/                   # Bug 反馈与功能建议模板
│   ├── workflows/                        # GitHub Actions CI 测试打包 & Tag 自动签名发版
│   ├── SECURITY.md                       # 安全漏洞私密披露指南
│   └── pull_request_template.md          # Pull Request 检查清单
├── app/
│   ├── build.gradle.kts                  # AGP 9 DSL、SDK 37.1、ABI 分包与 Release 签名配置
│   ├── proguard-rules.pro                # R8 混淆规则
│   └── src/
│       ├── main/java/io/github/frank94chan/androidhidemulator/
│       │   ├── HidApplication.kt         # 应用级 Engine / Transport 生命周期与权限协调
│       │   ├── MainActivity.kt           # Edge-to-Edge 沉浸式容器与运行时权限申请
│       │   ├── model/                    # 领域枚举与不可变状态模型 (AppSettings, DeviceModeType, ConnectionState, UnifiedEvent)
│       │   ├── hid/                      # HID 常量、4 套描述符字节码、报文构造器、字符键值映射
│       │   ├── transport/                # TransportAdapter、BluetoothHidTransport、发现管理器、调度器、MockTransport
│       │   ├── engine/                   # InputEngine、InputStateMachine、TouchFilter、手势/惯性/传感器/震动/快捷键路由
│       │   ├── service/                  # HidForegroundService (connectedDevice 前台服务与 WakeLock 保活)
│       │   └── ui/                       # Compose UI (components, keyboard, screens, icons, theme)
│       └── test/java/io/github/frank94chan/androidhidemulator/
│           ├── HidReportBuilderTest.kt   # HID 描述符、Report 格式、6KRO、键值映射测试
│           ├── InputEngineFeatureTest.kt # 跨平台导航路由、文本注入与配置重置测试
│           ├── InputStateMachineTest.kt  # 修饰键/CapsLock 状态机、亚像素累积、防卡死复位测试
│           └── TouchAndGestureTest.kt    # 掌心/边缘防误触与多指手势测试
├── gradle/
│   ├── libs.versions.toml                # 统一依赖版本目录 (Version Catalog)
│   └── wrapper/gradle-wrapper.properties # Gradle 9.9.2 Wrapper 配置
├── AGENTS.md                             # 开发与构建规范
├── LICENSE                               # GNU General Public License v3.0
├── README.md                             # 项目说明文档
├── THIRD_PARTY_NOTICES.md                # 第三方开源组件声明
├── Android-Input-Device-Simulator-Development-Guide.md  # 架构设计与开发指导书
├── build.gradle.kts                      # 根工程插件声明
└── version.json                          # 语义化版本号与 base versionCode 清单
```

---

## 🚀 快速上手与编译指南

### 1. 检出与环境准备
确保本地已安装 **JDK 25**，且 Android SDK 已安装 **Android SDK Platform 37.1 (`platforms;android-37.1`)** 与 **Build-Tools 36.0.0**。

> **硬件说明**：真机运行蓝牙外设模拟需目标 Android 设备支持系统 `BluetoothHidDevice` Profile（Android 9 / API 28+）；在无蓝牙硬件的桌面 JVM 测试或模拟器环境中，应用会自动回退至 `MockTransport` 以便界面预览与纯逻辑验证。

```bash
git clone https://github.com/Frank94Chan/AndroidHIDEmulator.git
cd AndroidHIDEmulator
```

### 2. 运行单元测试、Lint 检查与 Debug 打包
```bash
# 运行 JUnit 6 单元测试（共 4 个测试套件）与 Lint 静态检查
./gradlew clean testDebugUnitTest lintDebug --continue --warning-mode all

# 构建 Debug APK（输出 arm64-v8a / armeabi-v7a / x86_64 / universal 4 个包）
./gradlew assembleDebug
```

### 3. Release 签名配置
项目严禁将私钥或口令提交至 Git 仓库，支持以下方式提供 Release 签名凭据：
- **方式 A（本地开发，默认优先）**：在 Git 忽略目录 `keystore/` 中放置 PKCS12 密钥库 `release.jks` 与 `keystore.properties`：
  ```properties
  storeFile=keystore/release.jks
  storePassword=<your_store_password>
  keyAlias=<your_key_alias>
  keyPassword=<your_key_password>
  ```
- **方式 B（CI / CD 环境变量，覆盖本地配置）**：设置 `RELEASE_STORE_FILE` / `RELEASE_STORE_PASSWORD` / `RELEASE_KEY_ALIAS` / `RELEASE_KEY_PASSWORD`（亦兼容 `ANDROID_KEYSTORE_PATH` / `ANDROID_KEYSTORE_PASSWORD` / `ANDROID_KEY_ALIAS` / `ANDROID_KEY_PASSWORD`）。

> 缺少签名凭据时将由 `verifyReleaseSigningConfig` 明确阻断；仅本地/CI 无签名构建验证时可显式附加 `-PallowUnsignedRelease=true`。

### 4. Release 分 CPU 架构（ABI）打包说明
项目开启了按 CPU 架构拆分 APK（`arm64-v8a`、`armeabi-v7a`、`x86_64` 与 `universal` 通用包），通过 AGP 9 `androidComponents` API 分配确定性 `versionCode`（规则：`baseVersionCode * 10 + offset`）：
- `universal`：`+0`（全架构通用包）
- `armeabi-v7a`：`+1`（32 位 ARM 旧设备）
- `arm64-v8a`：`+2`（现代 64 位 ARM 真机首选）
- `x86_64`：`+4`（模拟器 / ChromeOS / x86_64 桌面）

```bash
# 签名构建 Release APK（输出 4 个架构包）
./gradlew assembleRelease

# 仅作未签名构建验证
./gradlew assembleRelease -PallowUnsignedRelease=true
```

---

## 📚 相关文档与开源许可

- 深入架构设计与开发扩展指南：[Android-Input-Device-Simulator-Development-Guide.md](Android-Input-Device-Simulator-Development-Guide.md)
- 开发与构建流程规范：[AGENTS.md](AGENTS.md)
- 第三方开源组件声明：[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)
- 安全漏洞私密反馈：[SECURITY.md](.github/SECURITY.md)
- 本项目由 [Frank Chan (Frank94Chan)](https://github.com/Frank94Chan) 维护，基于 [GNU General Public License v3.0 (GPL-3.0)](LICENSE) 协议开源。
