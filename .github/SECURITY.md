# Security Policy

## Supported Versions

AndroidHIDEmulator (`io.github.frank94chan.androidhidemulator`) supports **Android 9+ (API Level 28+)** using native `BluetoothHidDevice` APIs. Security fixes are released on the latest `main` branch and tagged releases.

| Version | Supported |
| :--- | :--- |
| Latest release / `main` | :white_check_mark: |
| Older snapshots | :x: |

## Security Scope

We take security and privacy reports seriously across all core boundaries of the app, including:

- Local-only input pipeline (ensuring keystrokes, text injection, and sensor data are never logged, persisted, or transmitted over network sockets)
- Bluetooth HID transport (`BluetoothHidDevice` pairing, bonding, profile registration, and fail-safe zero-report reset on disconnect)
- Runtime permission handling (`BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN`, `BLUETOOTH_ADVERTISE`, `POST_NOTIFICATIONS`, and legacy location fallback)
- Foreground service (`HidForegroundService` with `connectedDevice` type) and exported component boundaries

## Reporting a Vulnerability

**Please do not report security vulnerabilities through public GitHub Issues, discussions, or pull requests.**

Instead, please report them privately via GitHub Security Advisories:

- **Security Advisory**: <https://github.com/Frank94Chan/AndroidHIDEmulator/security/advisories/new>

When reporting, please include:

1. Affected component or file path
2. Clear reproduction steps or proof-of-concept
3. Device model, Android OS version, target host OS, and app version (from「设置 -> 版本信息与恢复默认」, redacting any Bluetooth MAC addresses)
4. Potential impact and any suggested remediation

We aim to acknowledge receipt within **72 hours** and coordinate disclosure responsibly after a fix is verified and released.
