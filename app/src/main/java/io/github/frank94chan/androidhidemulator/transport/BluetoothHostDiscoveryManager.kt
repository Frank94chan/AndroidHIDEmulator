package io.github.frank94chan.androidhidemulator.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.content.Intent
import android.util.Log
import androidx.core.content.IntentCompat
import io.github.frank94chan.androidhidemulator.model.HostDeviceCategory
import io.github.frank94chan.androidhidemulator.model.HostDeviceInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Shared Bluetooth formatting helpers used across transport and diagnostic/device screens.
 */
object BluetoothAddressUtils {
    fun maskMacAddress(address: String?, fallback: String = ""): String {
        if (address.isNullOrBlank()) return fallback
        val parts = address.split(":")
        return if (parts.size == 6) {
            "${parts[0]}:${parts[1]}:**:**:**:${parts[5]}"
        } else {
            address
        }
    }
}

/**
 * Manages Bluetooth inquiry discovery, bonded device enumeration, host classification,
 * and strict filtering of unnamed devices.
 */
@SuppressLint("MissingPermission")
internal class BluetoothHostDiscoveryManager(
    private val bluetoothAdapter: BluetoothAdapter?,
    private val scope: CoroutineScope,
    private val tag: String = "BluetoothHostDiscovery"
) {
    companion object {
        // Auto-stop classic Bluetooth inquiry scan after 12 seconds to prevent radio battery drain.
        private const val DISCOVERY_TIMEOUT_MS = 12_000L
    }

    private val _pairedHosts = MutableStateFlow<List<HostDeviceInfo>>(emptyList())
    val pairedHosts: StateFlow<List<HostDeviceInfo>> = _pairedHosts.asStateFlow()

    private val _discoveredHosts = MutableStateFlow<List<HostDeviceInfo>>(emptyList())
    val discoveredHosts: StateFlow<List<HostDeviceInfo>> = _discoveredHosts.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private var discoveryTimeoutJob: Job? = null

    fun extractValidDeviceName(device: BluetoothDevice?, intentName: String? = null): String? {
        val candidate = (try { device?.name } catch (_: Exception) { null } ?: intentName)?.trim()
        if (candidate.isNullOrEmpty()) return null
        if (candidate.equals("unknown", ignoreCase = true) ||
            candidate.equals("unknown device", ignoreCase = true) ||
            candidate.equals("未知设备", ignoreCase = true)
        ) {
            return null
        }
        return candidate
    }

    fun classifyHostDevice(device: BluetoothDevice?): HostDeviceCategory {
        if (device == null) return HostDeviceCategory.UNKNOWN
        val majorClass = try {
            device.bluetoothClass?.majorDeviceClass
        } catch (_: Exception) {
            null
        }
        when (majorClass) {
            BluetoothClass.Device.Major.COMPUTER -> return HostDeviceCategory.COMPUTER
            BluetoothClass.Device.Major.PHONE -> return HostDeviceCategory.PHONE_TABLET
            BluetoothClass.Device.Major.AUDIO_VIDEO -> return HostDeviceCategory.TV_DISPLAY
        }
        val lowerName = (try { device.name } catch (_: Exception) { null }).orEmpty().lowercase()
        return when {
            lowerName.contains("iphone") || lowerName.contains("ipad") ||
                lowerName.contains("pad") || lowerName.contains("tab") ||
                lowerName.contains("galaxy") || lowerName.contains("pixel") ||
                lowerName.contains("oneplus") || lowerName.contains("xiaomi") ||
                lowerName.contains("redmi") || lowerName.contains("huawei") ||
                lowerName.contains("honor") || lowerName.contains("vivo") ||
                lowerName.contains("iqoo") || lowerName.contains("oppo") ||
                lowerName.contains("realme") || lowerName.contains("lenovo") ||
                lowerName.contains("android") -> HostDeviceCategory.PHONE_TABLET
            lowerName.contains("tv") || lowerName.contains("bravia") ||
                lowerName.contains("apple tv") || lowerName.contains("chromecast") ||
                lowerName.contains("car") -> HostDeviceCategory.TV_DISPLAY
            lowerName.contains("pc") || lowerName.contains("desktop") ||
                lowerName.contains("laptop") || lowerName.contains("macbook") ||
                lowerName.contains("imac") || lowerName.contains("windows") -> HostDeviceCategory.COMPUTER
            else -> HostDeviceCategory.UNKNOWN
        }
    }

    fun refreshPairedDevices() {
        try {
            val bonded = bluetoothAdapter?.bondedDevices.orEmpty()
            _pairedHosts.value = bonded.map {
                HostDeviceInfo(
                    name = extractValidDeviceName(it) ?: it.address,
                    address = it.address,
                    isBonded = true,
                    category = classifyHostDevice(it)
                )
            }
            Log.i(tag, "refreshPairedDevices: found ${bonded.size} bonded devices")
        } catch (e: Exception) {
            Log.e(tag, "Error reading paired devices", e)
        }
    }

    fun startDiscovery(onError: (String) -> Unit) {
        try {
            val adapter = bluetoothAdapter
            if (adapter == null || !adapter.isEnabled) {
                _isScanning.value = false
                onError("系统蓝牙未开启，无法扫描设备")
                return
            }
            if (adapter.isDiscovering) {
                adapter.cancelDiscovery()
            }
            _discoveredHosts.value = emptyList()
            val started = adapter.startDiscovery()
            _isScanning.value = started
            discoveryTimeoutJob?.cancel()
            if (started) {
                discoveryTimeoutJob = scope.launch {
                    delay(DISCOVERY_TIMEOUT_MS)
                    if (_isScanning.value) {
                        Log.i(tag, "Auto-stopping Bluetooth discovery after timeout to save power")
                        stopDiscovery()
                    }
                }
            } else {
                onError("蓝牙扫描启动失败，请确认定位与附近设备权限已开启")
            }
        } catch (e: SecurityException) {
            Log.w(tag, "Missing permission for Bluetooth discovery", e)
            _isScanning.value = false
            onError("缺少附近设备扫描权限 (BLUETOOTH_SCAN)")
        } catch (e: Exception) {
            Log.e(tag, "Error starting discovery", e)
            _isScanning.value = false
            onError("扫描设备异常: ${e.localizedMessage ?: "未知错误"}")
        }
    }

    fun stopDiscovery() {
        discoveryTimeoutJob?.cancel()
        discoveryTimeoutJob = null
        try {
            if (bluetoothAdapter?.isDiscovering == true) {
                bluetoothAdapter.cancelDiscovery()
            }
        } catch (e: Exception) {
            Log.e(tag, "Error stopping discovery", e)
        } finally {
            _isScanning.value = false
        }
    }

    fun handleDiscoveredDevice(intent: Intent) {
        val device = IntentCompat.getParcelableExtra(
            intent,
            BluetoothDevice.EXTRA_DEVICE,
            BluetoothDevice::class.java
        ) ?: return
        val address = device.address ?: return
        val extraName = intent.getStringExtra(BluetoothDevice.EXTRA_NAME)
        val validName = extractValidDeviceName(device, extraName) ?: return

        val info = HostDeviceInfo(
            name = validName,
            address = address,
            isBonded = device.bondState == BluetoothDevice.BOND_BONDED,
            category = classifyHostDevice(device)
        )
        _discoveredHosts.update { current ->
            val existingIdx = current.indexOfFirst { it.address.equals(address, ignoreCase = true) }
            if (existingIdx >= 0) {
                current.toMutableList().also { it[existingIdx] = info }
            } else {
                current + info
            }
        }
    }

    fun onDiscoveryFinished() {
        _isScanning.value = false
    }

    fun resetOnBluetoothOff() {
        discoveryTimeoutJob?.cancel()
        discoveryTimeoutJob = null
        _isScanning.value = false
        _discoveredHosts.value = emptyList()
    }
}

