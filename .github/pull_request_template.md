## Summary

<!-- 简要说明本次 PR 的改动目的、受影响层次（ui / engine / transport / hid / model）及关联 Issue -->

## Type of Change

- [ ] `feat`: 新功能
- [ ] `fix`: 缺陷修复
- [ ] `ui`: 界面与交互优化
- [ ] `refactor`: 重构（无功能变化）
- [ ] `perf` / `docs` / `build` / `ci`

## Verification Checklist

- [ ] `./gradlew testDebugUnitTest --no-daemon` 全部通过
- [ ] `./gradlew lintDebug --continue` 无新增 Error
- [ ] 遵守单向分层约束（`model` / `hid` / `transport` / `engine` 不反向依赖 Compose UI）
- [ ] 涉及断连、切换模式或紧急清零时已验证全零复位报文（防按键粘滞）
- [ ] 未包含任何 `keystore/`、`*.jks`、`keystore.properties`、`*.apk` 等敏感或二进制文件
- [ ] 本次贡献同意以 GNU GPL v3.0 协议发布
