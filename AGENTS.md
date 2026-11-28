# AGENTS.md - 开发与构建规范

## 1. 架构分层铁律

代码库遵循严格的自底向上单向依赖（`io.github.frank94chan.androidhidemulator`）：

- `model` / `hid`：零 Android 运行时或 Jetpack Compose 依赖，确保报文构造、描述符组合与键值映射可在纯 JVM 快速单测。
- `transport` / `engine`：禁止反向依赖 Compose UI，所有状态通过不可变 `StateFlow` 暴露。
- `ui`：仅订阅 `InputEngine` / `TransportAdapter` 状态并派发操控事件。

## 2. 标准开发与验证流程

1. **运行单元测试与 Lint 检查**：
   ```bash
   ./gradlew clean testDebugUnitTest lintDebug --continue --warning-mode all
   ```
2. **Debug 调试打包**：
   ```bash
   ./gradlew assembleDebug
   ```
3. **Release 正式打包**：
   - 签名构建（配置 `keystore/keystore.properties` 或环境变量）：`./gradlew assembleRelease`
   - 未签名验证构建：`./gradlew assembleRelease -PallowUnsignedRelease=true`

## 3. 安全与合规红线

- 严禁将 `keystore/`、`*.jks`、`*.keystore`、`keystore.properties`、`local.properties` 或真实签名口令提交至 Git。
- 涉及蓝牙断连、模式切换或紧急清零（`emergencyClearAll`）路径时，必须保证发送全零复位报文并取消连发协程，杜绝按键或左键卡死。
- 所有贡献以 GNU GPL v3.0 协议发布。
