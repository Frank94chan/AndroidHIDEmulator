package io.github.frank94chan.androidhidemulator.model

/**
 * State of the Bluetooth HID device connection.
 */
enum class HidConnectionStatus {
    DISCONNECTED,
    REGISTERING_SERVICE,
    SERVICE_READY,
    CONNECTING,
    CONNECTED,
    DISCONNECTING,
    ERROR
}

/**
 * Classification of the remote Bluetooth host based on BluetoothClass & device name heuristics.
 */
enum class HostDeviceCategory(val label: String) {
    COMPUTER("电脑主机"),
    PHONE_TABLET("手机 / 平板"),
    TV_DISPLAY("电视 / 车机"),
    UNKNOWN("蓝牙主机")
}

/**
 * Connected Host information.
 */
data class HostDeviceInfo(
    val name: String,
    val address: String,
    val isBonded: Boolean = false,
    val lastConnectedTime: Long = 0L,
    val category: HostDeviceCategory = HostDeviceCategory.UNKNOWN
)

/**
 * Runtime telemetry and diagnostic indicators.
 */
data class LatencyDiagnostics(
    val lastLatencyMs: Long = 0L,
    val p50LatencyMs: Long = 0L,
    val p95LatencyMs: Long = 0L,
    val packetsSent: Long = 0L,
    val packetsDropped: Long = 0L,
    val queueSize: Int = 0,
    val lastError: String? = null
)

/**
 * Overall connection state snapshot for UI.
 */
data class ConnectionSnapshot(
    val status: HidConnectionStatus = HidConnectionStatus.DISCONNECTED,
    val currentHost: HostDeviceInfo? = null,
    val pairedHosts: List<HostDeviceInfo> = emptyList(),
    val discoveredHosts: List<HostDeviceInfo> = emptyList(),
    val isScanning: Boolean = false,
    val diagnostics: LatencyDiagnostics = LatencyDiagnostics(),
    val errorMessage: String? = null
)
