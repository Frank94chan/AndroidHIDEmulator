package io.github.frank94chan.androidhidemulator.transport

import io.github.frank94chan.androidhidemulator.model.DeviceModeType
import io.github.frank94chan.androidhidemulator.model.HidConnectionStatus
import io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile
import io.github.frank94chan.androidhidemulator.model.HostDeviceCategory
import io.github.frank94chan.androidhidemulator.model.HostDeviceInfo
import io.github.frank94chan.androidhidemulator.model.LatencyDiagnostics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Mock Transport for local preview, UI testing, and devices without Bluetooth HID support.
 */
class MockTransport : TransportAdapter {

    override val capabilities: Set<DeviceModeType> = DeviceModeType.entries.toSet()

    private val _activeDescriptorProfile = MutableStateFlow(HidDescriptorProfile.COMBO_ALL)
    override val activeDescriptorProfile: StateFlow<HidDescriptorProfile> = _activeDescriptorProfile.asStateFlow()

    private val _connectionStatus = MutableStateFlow(HidConnectionStatus.SERVICE_READY)
    override val connectionStatus: StateFlow<HidConnectionStatus> = _connectionStatus.asStateFlow()

    private val _connectedHost = MutableStateFlow<HostDeviceInfo?>(null)
    override val connectedHost: StateFlow<HostDeviceInfo?> = _connectedHost.asStateFlow()

    private val _pairedHosts = MutableStateFlow(
        listOf(
            HostDeviceInfo("Windows PC (Office)", "00:11:22:33:44:55", isBonded = true, category = HostDeviceCategory.COMPUTER),
            HostDeviceInfo("iPhone / iPad Pro", "AA:BB:CC:DD:EE:FF", isBonded = true, category = HostDeviceCategory.PHONE_TABLET),
            HostDeviceInfo("Android 平板 / TV", "12:34:56:78:9A:BC", isBonded = true, category = HostDeviceCategory.PHONE_TABLET)
        )
    )
    override val pairedHosts: StateFlow<List<HostDeviceInfo>> = _pairedHosts.asStateFlow()

    private val _discoveredHosts = MutableStateFlow<List<HostDeviceInfo>>(emptyList())
    override val discoveredHosts: StateFlow<List<HostDeviceInfo>> = _discoveredHosts.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    override val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _diagnostics = MutableStateFlow(LatencyDiagnostics())
    override val diagnostics: StateFlow<LatencyDiagnostics> = _diagnostics.asStateFlow()

    private val _keyboardLedState = MutableStateFlow(0)
    override val keyboardLedState: StateFlow<Int> = _keyboardLedState.asStateFlow()

    override val localDeviceName: String = "Virtual Android HID"

    override fun initialize() {
        _connectionStatus.value = HidConnectionStatus.SERVICE_READY
    }

    override fun setDescriptorProfile(profile: HidDescriptorProfile) {
        _activeDescriptorProfile.value = profile
    }

    override fun refreshPairedDevices() {
        // no-op for mock
    }

    override fun clearLastError() {
        _diagnostics.update { it.copy(lastError = null) }
    }

    override fun startDiscovery() {
        _isScanning.value = true
        _discoveredHosts.value = listOf(
            HostDeviceInfo("Desktop Test Rig", "E0:D5:5E:2B:A1:00", isBonded = false, category = HostDeviceCategory.COMPUTER),
            HostDeviceInfo("OnePlus 13 / Pixel", "F2:23:45:67:89:AB", isBonded = false, category = HostDeviceCategory.PHONE_TABLET)
        )
    }

    override fun stopDiscovery() {
        _isScanning.value = false
    }

    override fun connect(address: String): Boolean {
        _connectionStatus.value = HidConnectionStatus.CONNECTING
        val target = (_pairedHosts.value + _discoveredHosts.value).firstOrNull { it.address == address }
            ?: HostDeviceInfo("Virtual Host", address, isBonded = true)

        _connectedHost.value = target
        _connectionStatus.value = HidConnectionStatus.CONNECTED
        return true
    }

    override fun disconnect() {
        releaseAll()
        _connectedHost.value = null
        _connectionStatus.value = HidConnectionStatus.SERVICE_READY
    }

    private var capsKeyWasDown = false

    override fun sendReport(reportId: Byte, data: ByteArray): Boolean {
        if (reportId == io.github.frank94chan.androidhidemulator.hid.HidConstants.REPORT_ID_KEYBOARD && data.size >= 8) {
            val capsDown = (2 until 8).any { data[it] == io.github.frank94chan.androidhidemulator.hid.HidConstants.KEY_CAPS_LOCK.toByte() }
            if (capsDown && !capsKeyWasDown) {
                _keyboardLedState.update { it xor 0x02 }
            }
            capsKeyWasDown = capsDown
        }
        _diagnostics.update { prev ->
            prev.copy(
                lastLatencyMs = 4L,
                p50LatencyMs = 5L,
                p95LatencyMs = 9L,
                packetsSent = prev.packetsSent + 1
            )
        }
        return true
    }

    override fun releaseAll(): Boolean {
        return true
    }

    override fun cleanup() {
        releaseAll()
        _connectedHost.value = null
        _connectionStatus.value = HidConnectionStatus.DISCONNECTED
    }
}
