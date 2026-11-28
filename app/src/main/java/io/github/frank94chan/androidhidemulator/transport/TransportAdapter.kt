package io.github.frank94chan.androidhidemulator.transport

import io.github.frank94chan.androidhidemulator.model.DeviceModeType
import io.github.frank94chan.androidhidemulator.model.HidConnectionStatus
import io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile
import io.github.frank94chan.androidhidemulator.model.HostDeviceInfo
import io.github.frank94chan.androidhidemulator.model.LatencyDiagnostics
import kotlinx.coroutines.flow.StateFlow

/**
 * Pluggable Transport Adapter Interface.
 */
interface TransportAdapter {

    /**
     * Set of device mode capabilities supported by this transport.
     */
    val capabilities: Set<DeviceModeType>

    /**
     * Currently registered HID Descriptor Profile.
     */
    val activeDescriptorProfile: StateFlow<HidDescriptorProfile>

    /**
     * Flow of connection status.
     */
    val connectionStatus: StateFlow<HidConnectionStatus>

    /**
     * Flow of currently connected host.
     */
    val connectedHost: StateFlow<HostDeviceInfo?>

    /**
     * Flow of paired host devices.
     */
    val pairedHosts: StateFlow<List<HostDeviceInfo>>

    /**
     * Flow of discovered host devices.
     */
    val discoveredHosts: StateFlow<List<HostDeviceInfo>>

    /**
     * Flow of scanning state.
     */
    val isScanning: StateFlow<Boolean>

    /**
     * Flow of real-time latency diagnostics.
     */
    val diagnostics: StateFlow<LatencyDiagnostics>

    /**
     * Flow of keyboard LED state (bit 0: NumLock, bit 1: CapsLock, bit 2: ScrollLock).
     */
    val keyboardLedState: StateFlow<Int>

    /**
     * Local Bluetooth adapter friendly name.
     */
    val localDeviceName: String

    /**
     * Initialize / Register the transport service.
     */
    fun initialize()

    /**
     * Dynamically switch the active HID Report Descriptor & SDP Subclass profile
     * (re-registers BluetoothHidDevice SDP record when changed).
     */
    fun setDescriptorProfile(profile: HidDescriptorProfile)

    /**
     * Refresh bonded host devices list.
     */
    fun refreshPairedDevices()

    /**
     * Clear active diagnostics error message.
     */
    fun clearLastError()

    /**
     * Start Bluetooth device discovery.
     */
    fun startDiscovery()

    /**
     * Stop Bluetooth device discovery.
     */
    fun stopDiscovery()

    /**
     * Connect to a specific host by Bluetooth MAC address.
     */
    fun connect(address: String): Boolean

    /**
     * Disconnect active host session.
     */
    fun disconnect()

    /**
     * Send raw HID report to active host.
     */
    fun sendReport(reportId: Byte, data: ByteArray): Boolean

    /**
     * Fail-safe: release all buttons, keys, sticks, and reports immediately (P0).
     */
    fun releaseAll(): Boolean

    /**
     * Release all resources when application terminates.
     */
    fun cleanup()
}
