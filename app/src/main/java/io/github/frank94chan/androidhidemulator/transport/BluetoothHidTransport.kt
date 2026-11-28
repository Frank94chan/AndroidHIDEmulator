package io.github.frank94chan.androidhidemulator.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import io.github.frank94chan.androidhidemulator.hid.HidConstants
import io.github.frank94chan.androidhidemulator.hid.HidDescriptor
import io.github.frank94chan.androidhidemulator.hid.HidReportBuilder
import io.github.frank94chan.androidhidemulator.model.DeviceModeType
import io.github.frank94chan.androidhidemulator.model.HidConnectionStatus
import io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile
import io.github.frank94chan.androidhidemulator.model.HostDeviceInfo
import io.github.frank94chan.androidhidemulator.model.LatencyDiagnostics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Android BluetoothHidDevice transport orchestrating HID profile registration,
 * connection lifecycle, descriptor profile switching, and auto-recovery.
 */
@SuppressLint("MissingPermission")
class BluetoothHidTransport(
    context: Context
) : TransportAdapter {

    private val appContext: Context = context.applicationContext ?: context
    private val tag = "BluetoothHidTransport"

    companion object {
        private const val MANUAL_DISCONNECT_GUARD_MS = 3500L
        private const val POST_BOND_SETTLE_MS = 1200L
        private const val POST_CONNECT_RETRY_WINDOW_MS = 8000L
        private const val POST_CONNECT_RETRY_DELAY_MS = 1000L
        private const val MAX_AUTO_RETRIES = 2
        private const val CONNECT_TIMEOUT_MS = 10_000L
    }

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val bluetoothManager: BluetoothManager? =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private val discoveryManager = BluetoothHostDiscoveryManager(bluetoothAdapter, scope, tag)

    @Volatile private var hidDevice: BluetoothHidDevice? = null
    @Volatile private var activeDevice: BluetoothDevice? = null
    @Volatile private var isDisconnecting = false
    @Volatile private var manualDisconnectAddress: String? = null
    @Volatile private var manualDisconnectTimeMs: Long = 0L
    @Volatile private var pendingOutgoingBondAddress: String? = null
    @Volatile private var lastTargetAddress: String? = null
    @Volatile private var lastTargetActionUptimeMs: Long = 0L
    @Volatile private var autoRetryCount: Int = 0
    @Volatile private var pendingReRegisterProfile = false
    @Volatile private var receiverRegistered = false
    @Volatile private var profileProxyPending = false
    private var bondAutoConnectJob: Job? = null
    private var connectTimeoutJob: Job? = null

    private val _activeDescriptorProfile = MutableStateFlow(HidDescriptorProfile.COMBO_ALL)
    override val activeDescriptorProfile: StateFlow<HidDescriptorProfile> = _activeDescriptorProfile.asStateFlow()

    private val _connectionStatus = MutableStateFlow(HidConnectionStatus.DISCONNECTED)
    override val connectionStatus: StateFlow<HidConnectionStatus> = _connectionStatus.asStateFlow()

    private val _connectedHost = MutableStateFlow<HostDeviceInfo?>(null)
    override val connectedHost: StateFlow<HostDeviceInfo?> = _connectedHost.asStateFlow()

    override val pairedHosts: StateFlow<List<HostDeviceInfo>> = discoveryManager.pairedHosts
    override val discoveredHosts: StateFlow<List<HostDeviceInfo>> = discoveryManager.discoveredHosts
    override val isScanning: StateFlow<Boolean> = discoveryManager.isScanning

    private val reportDispatcher = HidReportDispatcher(
        activeProfileProvider = { _activeDescriptorProfile.value },
        canSend = { !isDisconnecting && hidDevice != null && activeDevice != null },
        sendRaw = { reportId, data ->
            val hid = hidDevice ?: return@HidReportDispatcher false
            val device = activeDevice ?: return@HidReportDispatcher false
            hid.sendReport(device, reportId.toInt(), data)
        },
        tag = tag
    )
    override val diagnostics: StateFlow<LatencyDiagnostics> = reportDispatcher.diagnostics

    private val _keyboardLedState = MutableStateFlow(0)
    override val keyboardLedState: StateFlow<Int> = _keyboardLedState.asStateFlow()

    override val capabilities: Set<DeviceModeType> = setOf(
        DeviceModeType.MOUSE,
        DeviceModeType.KEYBOARD,
        DeviceModeType.GAMEPAD,
        DeviceModeType.PRESENTER
    )

    override val localDeviceName: String
        get() = try {
            bluetoothAdapter?.name?.ifBlank { "Android HID" } ?: "Android HID"
        } catch (_: Exception) {
            "Android HID"
        }

    override fun clearLastError() {
        reportDispatcher.clearError()
    }

    private val serviceListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                Log.i(tag, "BluetoothHidDevice service connected")
                hidDevice = proxy as BluetoothHidDevice
                profileProxyPending = false
                registerHidApp()
            }
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile == BluetoothProfile.HID_DEVICE) {
                Log.i(tag, "BluetoothHidDevice service disconnected")
                connectTimeoutJob?.cancel()
                bondAutoConnectJob?.cancel()
                hidDevice = null
                profileProxyPending = false
                activeDevice = null
                _connectionStatus.value = HidConnectionStatus.DISCONNECTED
                _connectedHost.value = null
            }
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            Log.i(tag, "onAppStatusChanged registered=$registered pluggedDevice=${pluggedDevice?.address}")
            if (registered) {
                pendingReRegisterProfile = false
                _connectionStatus.value = HidConnectionStatus.SERVICE_READY
                refreshPairedDevices()
            } else {
                activeDevice = null
                _connectedHost.value = null
                if (pendingReRegisterProfile) {
                    Log.i(tag, "Re-registering HID App with updated descriptor profile: ${_activeDescriptorProfile.value}")
                    pendingReRegisterProfile = false
                    registerHidApp()
                } else {
                    _connectionStatus.value = HidConnectionStatus.DISCONNECTED
                }
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            val stateName = when (state) {
                BluetoothProfile.STATE_CONNECTED -> "CONNECTED"
                BluetoothProfile.STATE_CONNECTING -> "CONNECTING"
                BluetoothProfile.STATE_DISCONNECTED -> "DISCONNECTED"
                BluetoothProfile.STATE_DISCONNECTING -> "DISCONNECTING"
                else -> "STATE_$state"
            }
            Log.i(tag, "onConnectionStateChanged state=$stateName device=${device?.address}")
            when (state) {
                BluetoothProfile.STATE_CONNECTED -> {
                    if (device != null && isManualDisconnectBounce(device.address)) {
                        Log.w(tag, "Suppressing unsolicited auto-reconnect bounce after manual disconnect")
                        reportDispatcher.clearPendingMouse()
                        try {
                            hidDevice?.disconnect(device)
                        } catch (e: Exception) {
                            Log.w(tag, "Failed to reject auto-reconnect bounce", e)
                        }
                        return
                    }
                    bondAutoConnectJob?.cancel()
                    connectTimeoutJob?.cancel()
                    pendingOutgoingBondAddress = null
                    isDisconnecting = false
                    manualDisconnectAddress = null
                    manualDisconnectTimeMs = 0L
                    reportDispatcher.clearPendingMouse()
                    activeDevice = device
                    val hostInfo = HostDeviceInfo(
                        name = discoveryManager.extractValidDeviceName(device) ?: device?.address ?: "已连接设备",
                        address = device?.address ?: "",
                        isBonded = device?.bondState == BluetoothDevice.BOND_BONDED,
                        lastConnectedTime = System.currentTimeMillis(),
                        category = discoveryManager.classifyHostDevice(device)
                    )
                    _connectedHost.value = hostInfo
                    _connectionStatus.value = HidConnectionStatus.CONNECTED
                    reportDispatcher.clearError()
                    refreshPairedDevices()
                }
                BluetoothProfile.STATE_CONNECTING -> {
                    if (device != null && isManualDisconnectBounce(device.address)) {
                        Log.w(tag, "Rejecting incoming CONNECTING bounce during manual disconnect guard window")
                        try {
                            hidDevice?.disconnect(device)
                        } catch (_: Exception) {
                        }
                        return
                    }
                    _connectionStatus.value = HidConnectionStatus.CONNECTING
                }
                BluetoothProfile.STATE_DISCONNECTED -> {
                    connectTimeoutJob?.cancel()
                    reportDispatcher.clearPendingMouse()
                    val wasManualDisconnect = isDisconnecting || (device != null && isManualDisconnectBounce(device.address))
                    isDisconnecting = false
                    val prevStatus = _connectionStatus.value
                    val wasConnectingOrConnected =
                        prevStatus == HidConnectionStatus.CONNECTING || prevStatus == HidConnectionStatus.CONNECTED
                    if (device == null || activeDevice == null || device.address == activeDevice?.address) {
                        activeDevice = null
                        _connectedHost.value = null
                        _keyboardLedState.value = 0
                        _connectionStatus.value = HidConnectionStatus.SERVICE_READY
                    }

                    val addr = device?.address
                    val elapsedSinceTargetAction = SystemClock.uptimeMillis() - lastTargetActionUptimeMs
                    val canAutoRetry = !wasManualDisconnect &&
                        addr != null &&
                        addr.equals(lastTargetAddress, ignoreCase = true) &&
                        elapsedSinceTargetAction in 0L..POST_CONNECT_RETRY_WINDOW_MS &&
                        autoRetryCount < MAX_AUTO_RETRIES &&
                        device.bondState == BluetoothDevice.BOND_BONDED

                    if (canAutoRetry) {
                        autoRetryCount++
                        val attempt = autoRetryCount
                        val hostLabel = discoveryManager.extractValidDeviceName(device) ?: addr
                        Log.i(tag, "Post-pairing/connect transient disconnect from $hostLabel; scheduling auto-retry #$attempt/$MAX_AUTO_RETRIES")
                        reportDispatcher.setError("受控端 $hostLabel 正在初始化 HID 驱动，正在自动重连 ($attempt/$MAX_AUTO_RETRIES)...")
                        bondAutoConnectJob?.cancel()
                        bondAutoConnectJob = scope.launch {
                            delay(POST_CONNECT_RETRY_DELAY_MS)
                            if (_connectionStatus.value == HidConnectionStatus.SERVICE_READY && !isManualDisconnectBounce(addr)) {
                                initiateHidConnectInternal(device)
                            }
                        }
                    } else if (wasConnectingOrConnected && !wasManualDisconnect) {
                        val hostLabel = discoveryManager.extractValidDeviceName(device) ?: device?.address ?: "受控端"
                        val msg = "与 $hostLabel 的 HID 连接已断开。\n" +
                            "• 若刚完成首次配对或切换过「HID描述符模式」：请先在受控端（平板/手机/电脑）蓝牙设置中【取消配对/忽略本机】，重新配对以刷新驱动缓存；\n" +
                            "• 若受控端为 Android 平板/手机：也可直接在平板的「蓝牙 -> 已配对设备」中点击本手机名称发起连接。"
                        Log.w(tag, msg)
                        reportDispatcher.setError(msg)
                    }
                }
                BluetoothProfile.STATE_DISCONNECTING -> {
                    isDisconnecting = true
                    reportDispatcher.clearPendingMouse()
                    _connectionStatus.value = HidConnectionStatus.DISCONNECTING
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice?, type: Byte, id: Byte, bufferSize: Int) {
            when (id) {
                HidConstants.REPORT_ID_MOUSE -> hidDevice?.replyReport(device, type, id, HidReportBuilder.buildEmptyMouseReport())
                HidConstants.REPORT_ID_KEYBOARD -> hidDevice?.replyReport(device, type, id, HidReportBuilder.buildEmptyKeyboardReport())
                HidConstants.REPORT_ID_GAMEPAD -> hidDevice?.replyReport(device, type, id, HidReportBuilder.buildEmptyGamepadReport())
                HidConstants.REPORT_ID_CONSUMER -> hidDevice?.replyReport(device, type, id, HidReportBuilder.buildEmptyConsumerReport())
                else -> hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_UNSUPPORTED_REQ)
            }
        }

        override fun onSetReport(device: BluetoothDevice?, type: Byte, id: Byte, data: ByteArray?) {
            if (type == BluetoothHidDevice.REPORT_TYPE_OUTPUT && data != null && data.isNotEmpty()) {
                if (id == HidConstants.REPORT_ID_KEYBOARD || id == 0.toByte()) {
                    val ledByte = if (data.size >= 2 && data[0] == HidConstants.REPORT_ID_KEYBOARD) {
                        data[1].toInt() and 0xFF
                    } else {
                        data[0].toInt() and 0xFF
                    }
                    _keyboardLedState.value = ledByte
                }
                hidDevice?.reportError(device, BluetoothHidDevice.ERROR_RSP_SUCCESS)
            }
        }

        override fun onInterruptData(device: BluetoothDevice?, reportId: Byte, data: ByteArray?) {
            if (data != null && data.isNotEmpty() &&
                (reportId == HidConstants.REPORT_ID_KEYBOARD || reportId == 0.toByte())
            ) {
                val ledByte = if (data.size >= 2 && data[0] == HidConstants.REPORT_ID_KEYBOARD) {
                    data[1].toInt() and 0xFF
                } else {
                    data[0].toInt() and 0xFF
                }
                _keyboardLedState.value = ledByte
            }
        }

        override fun onSetProtocol(device: BluetoothDevice?, protocol: Byte) {
            val modeName = if (protocol == BluetoothHidDevice.PROTOCOL_BOOT_MODE) "BOOT_MODE" else "REPORT_MODE"
            Log.i(tag, "onSetProtocol protocol=$modeName ($protocol)")
        }
    }

    private val discoveryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_FOUND,
                BluetoothDevice.ACTION_NAME_CHANGED -> {
                    discoveryManager.handleDiscoveredDevice(intent)
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    Log.i(tag, "Bluetooth discovery finished")
                    discoveryManager.onDiscoveryFinished()
                }
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    val prevState = intent.getIntExtra(BluetoothAdapter.EXTRA_PREVIOUS_STATE, BluetoothAdapter.ERROR)
                    Log.i(tag, "Bluetooth state changed: $prevState -> $state")
                    when (state) {
                        BluetoothAdapter.STATE_TURNING_OFF, BluetoothAdapter.STATE_OFF -> {
                            Log.w(tag, "System Bluetooth turning off or off; resetting HID transport state")
                            connectTimeoutJob?.cancel()
                            bondAutoConnectJob?.cancel()
                            discoveryManager.resetOnBluetoothOff()
                            isDisconnecting = false
                            activeDevice = null
                            _connectedHost.value = null
                            _keyboardLedState.value = 0
                            _connectionStatus.value = HidConnectionStatus.DISCONNECTED
                            reportDispatcher.clearPendingMouse()
                            reportDispatcher.setError("系统蓝牙已关闭，请开启蓝牙后自动恢复 HID 服务")
                            val oldHid = hidDevice
                            hidDevice = null
                            profileProxyPending = false
                            if (oldHid != null && bluetoothAdapter != null) {
                                try {
                                    bluetoothAdapter.closeProfileProxy(BluetoothProfile.HID_DEVICE, oldHid)
                                } catch (_: Exception) {
                                }
                            }
                        }
                        BluetoothAdapter.STATE_ON -> {
                            Log.i(tag, "System Bluetooth turned ON; re-acquiring HID_DEVICE profile proxy")
                            reportDispatcher.clearError()
                            acquireHidProfileProxy()
                        }
                    }
                }
                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    val device = IntentCompat.getParcelableExtra(
                        intent,
                        BluetoothDevice.EXTRA_DEVICE,
                        BluetoothDevice::class.java
                    )
                    val bondState = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.BOND_NONE)
                    val prevBondState = intent.getIntExtra(BluetoothDevice.EXTRA_PREVIOUS_BOND_STATE, BluetoothDevice.BOND_NONE)
                    Log.i(tag, "ACTION_BOND_STATE_CHANGED for ${device?.address}: $prevBondState -> $bondState")
                    refreshPairedDevices()
                    if (bondState == BluetoothDevice.BOND_BONDED && device != null) {
                        val addr = device.address
                        pendingOutgoingBondAddress = null
                        if (addr != null) {
                            lastTargetAddress = addr
                            lastTargetActionUptimeMs = SystemClock.uptimeMillis()
                            autoRetryCount = 0
                        }
                        bondAutoConnectJob?.cancel()
                        bondAutoConnectJob = scope.launch {
                            val hostLabel = discoveryManager.extractValidDeviceName(device) ?: addr ?: "受控端"
                            reportDispatcher.setError("已与 $hostLabel 完成配对，正在等待受控端完成 SDP 服务发现并建立 HID 通道...")
                            delay(POST_BOND_SETTLE_MS)
                            if (_connectionStatus.value == HidConnectionStatus.SERVICE_READY && addr != null) {
                                Log.i(tag, "Initiating post-bond HID connect to $addr after SDP settle window")
                                initiateHidConnectInternal(device)
                            }
                        }
                    } else if (bondState == BluetoothDevice.BOND_NONE && prevBondState == BluetoothDevice.BOND_BONDING) {
                        pendingOutgoingBondAddress = null
                        val msg = "蓝牙配对已被取消或拒绝。建议点击「设为可被发现」后从受控端系统蓝牙设置中主动搜索本机配对。"
                        Log.w(tag, msg)
                        reportDispatcher.setError(msg)
                    }
                }
            }
        }
    }

    override fun initialize() {
        val adapter = bluetoothAdapter
        if (adapter == null) {
            _connectionStatus.value = HidConnectionStatus.ERROR
            reportDispatcher.setError("Bluetooth hardware not supported")
            return
        }

        if (!receiverRegistered) {
            try {
                val filter = IntentFilter().apply {
                    addAction(BluetoothDevice.ACTION_FOUND)
                    addAction(BluetoothDevice.ACTION_NAME_CHANGED)
                    addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
                    addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                    addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ContextCompat.registerReceiver(
                        appContext,
                        discoveryReceiver,
                        filter,
                        ContextCompat.RECEIVER_EXPORTED
                    )
                } else {
                    appContext.registerReceiver(discoveryReceiver, filter)
                }
                receiverRegistered = true
            } catch (e: Exception) {
                Log.e(tag, "Failed to register discovery receiver", e)
            }
        }

        if (!adapter.isEnabled) {
            profileProxyPending = false
            _connectionStatus.value = HidConnectionStatus.DISCONNECTED
            reportDispatcher.setError("系统蓝牙未开启，请先打开系统蓝牙")
            return
        }

        if (hidDevice != null || profileProxyPending) return
        acquireHidProfileProxy()
    }

    private fun acquireHidProfileProxy() {
        val adapter = bluetoothAdapter ?: return
        if (!adapter.isEnabled) {
            profileProxyPending = false
            _connectionStatus.value = HidConnectionStatus.DISCONNECTED
            return
        }
        _connectionStatus.value = HidConnectionStatus.REGISTERING_SERVICE
        profileProxyPending = true
        try {
            val requested = adapter.getProfileProxy(appContext, serviceListener, BluetoothProfile.HID_DEVICE)
            if (!requested) {
                profileProxyPending = false
                _connectionStatus.value = HidConnectionStatus.ERROR
                reportDispatcher.setError("系统未能获取 HID_DEVICE 服务代理，请确认设备支持蓝牙 HID")
            }
        } catch (e: Exception) {
            profileProxyPending = false
            Log.e(tag, "Failed to get HID_DEVICE profile proxy", e)
            _connectionStatus.value = HidConnectionStatus.ERROR
            reportDispatcher.setError(e.localizedMessage)
        }
    }

    override fun setDescriptorProfile(profile: HidDescriptorProfile) {
        val previous = _activeDescriptorProfile.value
        if (previous == profile) return
        _activeDescriptorProfile.value = profile
        val hid = hidDevice ?: return
        Log.i(tag, "Switching HID Descriptor Profile: $previous -> $profile")
        _connectionStatus.value = HidConnectionStatus.REGISTERING_SERVICE
        pendingReRegisterProfile = true
        try {
            val unregistered = hid.unregisterApp()
            if (!unregistered) {
                pendingReRegisterProfile = false
                registerHidApp()
            }
        } catch (e: Exception) {
            Log.w(tag, "unregisterApp failed during profile switch; re-registering directly", e)
            pendingReRegisterProfile = false
            registerHidApp()
        }
    }

    private fun registerHidApp() {
        val hid = hidDevice ?: return
        val profile = _activeDescriptorProfile.value
        val descriptorBytes = HidDescriptor.descriptorForProfile(profile)
        val subclassByte = HidDescriptor.subclassForProfile(profile)
        try {
            val sdp = BluetoothHidDeviceAppSdpSettings(
                "Android Multi-Modal HID (${profile.shortLabel})",
                "Cross-Platform Bluetooth HID Peripheral (PC/Android/iOS)",
                "AndroidHID",
                subclassByte,
                descriptorBytes
            )
            hid.registerApp(sdp, null, null, reportDispatcher.executor, hidCallback)
        } catch (e: SecurityException) {
            Log.e(tag, "SecurityException registering HID App: missing permissions", e)
            _connectionStatus.value = HidConnectionStatus.ERROR
            reportDispatcher.setError("Bluetooth permission denied")
        } catch (e: Exception) {
            Log.e(tag, "Exception registering HID App", e)
            _connectionStatus.value = HidConnectionStatus.ERROR
            reportDispatcher.setError(e.localizedMessage)
        }
    }

    override fun startDiscovery() {
        discoveryManager.startDiscovery { errorMsg ->
            reportDispatcher.setError(errorMsg)
        }
    }

    override fun stopDiscovery() {
        discoveryManager.stopDiscovery()
    }

    override fun refreshPairedDevices() {
        discoveryManager.refreshPairedDevices()
    }

    override fun connect(address: String): Boolean {
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            val msg = "系统蓝牙已关闭，请先开启系统蓝牙"
            Log.w(tag, "connect aborted: Bluetooth disabled")
            reportDispatcher.setError(msg)
            return false
        }
        val hid = hidDevice
        if (hid == null) {
            val msg = "蓝牙HID服务尚未就绪，请稍候重试"
            Log.w(tag, "connect failed: hidDevice is null")
            reportDispatcher.setError(msg)
            return false
        }

        stopDiscovery()

        val device = try {
            adapter.getRemoteDevice(address)
        } catch (e: Exception) {
            val msg = "无效的蓝牙地址: $address"
            Log.e(tag, msg, e)
            reportDispatcher.setError(msg)
            return false
        }
        if (device == null) {
            val msg = "未找到蓝牙设备: $address"
            Log.w(tag, msg)
            reportDispatcher.setError(msg)
            return false
        }

        val targetName = discoveryManager.extractValidDeviceName(device) ?: address
        Log.i(tag, "connect() requested for $targetName ($address), bondState=${device.bondState}")

        lastTargetAddress = address
        lastTargetActionUptimeMs = SystemClock.uptimeMillis()
        autoRetryCount = 0

        if (device.bondState != BluetoothDevice.BOND_BONDED) {
            Log.i(tag, "Device $address is unbonded (bondState=${device.bondState}), starting createBond()...")
            pendingOutgoingBondAddress = address
            reportDispatcher.setError("正在向 $targetName 发起配对，请在受控端和本机确认配对码...")
            return try {
                val bondStarted = device.createBond()
                if (!bondStarted) {
                    pendingOutgoingBondAddress = null
                    val msg = "向 $targetName 发起配对失败，请点击上方「设为可被发现」，然后在受控端蓝牙设置中主动搜索本机进行配对"
                    Log.w(tag, msg)
                    reportDispatcher.setError(msg)
                }
                bondStarted
            } catch (e: Exception) {
                pendingOutgoingBondAddress = null
                val msg = "发起配对异常: ${e.localizedMessage}"
                Log.e(tag, msg, e)
                reportDispatcher.setError(msg)
                false
            }
        }

        isDisconnecting = false
        manualDisconnectAddress = null
        manualDisconnectTimeMs = 0L

        return initiateHidConnectInternal(device)
    }

    private fun initiateHidConnectInternal(device: BluetoothDevice): Boolean {
        val hid = hidDevice ?: return false
        val address = device.address
        _connectionStatus.value = HidConnectionStatus.CONNECTING
        connectTimeoutJob?.cancel()
        return try {
            val initiated = hid.connect(device)
            Log.i(tag, "hid.connect($address) returned: $initiated")
            if (!initiated) {
                _connectionStatus.value = if (activeDevice != null) {
                    HidConnectionStatus.CONNECTED
                } else {
                    HidConnectionStatus.SERVICE_READY
                }
                val msg = "发起HID连接失败。\n提示：若切换过「HID描述符模式」或此前曾配对过，受控端可能缓存了旧驱动，请先在受控端蓝牙设置中【忽略/取消配对本机】，然后重新配对。"
                Log.w(tag, msg)
                reportDispatcher.setError(msg)
            } else {
                connectTimeoutJob = scope.launch {
                    delay(CONNECT_TIMEOUT_MS)
                    if (_connectionStatus.value == HidConnectionStatus.CONNECTING) {
                        val hostLabel = discoveryManager.extractValidDeviceName(device) ?: address ?: "受控端"
                        Log.w(tag, "Connecting to $hostLabel timed out after ${CONNECT_TIMEOUT_MS}ms")
                        try {
                            hidDevice?.disconnect(device)
                        } catch (e: Exception) {
                            Log.w(tag, "Failed to disconnect after timeout", e)
                        }
                        _connectionStatus.value = if (activeDevice != null) HidConnectionStatus.CONNECTED else HidConnectionStatus.SERVICE_READY
                        val msg = "连接「$hostLabel」超时（目标设备可能离线、未开机或超出距离）。\n提示：若受控端在附近，也可在受控端（平板/手机/电脑）蓝牙设置中直接点击本手机名称发起连接。"
                        reportDispatcher.setError(msg)
                    }
                }
            }
            initiated
        } catch (e: Exception) {
            val msg = "连接异常: ${e.localizedMessage}"
            Log.e(tag, msg, e)
            _connectionStatus.value = HidConnectionStatus.SERVICE_READY
            reportDispatcher.setError(msg)
            false
        }
    }

    private fun isManualDisconnectBounce(address: String?): Boolean {
        val guardedAddr = manualDisconnectAddress ?: return false
        if (address.isNullOrBlank() || !address.equals(guardedAddr, ignoreCase = true)) {
            return false
        }
        val elapsed = SystemClock.uptimeMillis() - manualDisconnectTimeMs
        return elapsed in 0L..MANUAL_DISCONNECT_GUARD_MS
    }

    override fun disconnect() {
        val hid = hidDevice ?: return
        val device = activeDevice ?: return
        connectTimeoutJob?.cancel()
        bondAutoConnectJob?.cancel()
        lastTargetAddress = null
        autoRetryCount = MAX_AUTO_RETRIES
        isDisconnecting = true
        manualDisconnectAddress = device.address
        manualDisconnectTimeMs = SystemClock.uptimeMillis()
        reportDispatcher.clearPendingMouse()
        activeDevice = null
        _connectedHost.value = null
        _keyboardLedState.value = 0
        _connectionStatus.value = HidConnectionStatus.DISCONNECTING

        val profile = _activeDescriptorProfile.value
        val emptyMouse = HidReportBuilder.buildEmptyMouseReport()
        val emptyKeyboard = HidReportBuilder.buildEmptyKeyboardReport()
        val emptyGamepad = HidReportBuilder.buildEmptyGamepadReport()
        val emptyConsumer = HidReportBuilder.buildEmptyConsumerReport()
        reportDispatcher.executeOnDispatcher {
            try {
                if (profile.supportsMouse) {
                    hid.sendReport(device, HidConstants.REPORT_ID_MOUSE.toInt(), emptyMouse)
                }
                if (profile.supportsKeyboard) {
                    hid.sendReport(device, HidConstants.REPORT_ID_KEYBOARD.toInt(), emptyKeyboard)
                }
                if (profile.supportsGamepad) {
                    hid.sendReport(device, HidConstants.REPORT_ID_GAMEPAD.toInt(), emptyGamepad)
                }
                if (profile.supportsConsumer) {
                    hid.sendReport(device, HidConstants.REPORT_ID_CONSUMER.toInt(), emptyConsumer)
                }
            } catch (e: Exception) {
                Log.w(tag, "Pre-disconnect release report ignored", e)
            }
            try {
                val initiated = hid.disconnect(device)
                Log.i(tag, "hid.disconnect() returned: $initiated")
                if (!initiated) {
                    isDisconnecting = false
                    _connectionStatus.value = HidConnectionStatus.SERVICE_READY
                }
            } catch (e: Exception) {
                Log.e(tag, "Disconnect call failed", e)
                isDisconnecting = false
                _connectionStatus.value = HidConnectionStatus.SERVICE_READY
            }
        }
    }

    override fun sendReport(reportId: Byte, data: ByteArray): Boolean {
        return reportDispatcher.enqueueReport(reportId, data)
    }

    override fun releaseAll(): Boolean {
        return reportDispatcher.releaseAllAsync()
    }

    override fun cleanup() {
        isDisconnecting = true
        connectTimeoutJob?.cancel()
        bondAutoConnectJob?.cancel()
        discoveryManager.resetOnBluetoothOff()
        if (receiverRegistered) {
            try {
                appContext.unregisterReceiver(discoveryReceiver)
                receiverRegistered = false
            } catch (e: Exception) {
                Log.w(tag, "Failed to unregister discovery receiver", e)
            }
        }
        try {
            stopDiscovery()
            hidDevice?.unregisterApp()
            bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hidDevice)
            hidDevice = null
            activeDevice = null
        } catch (e: Exception) {
            Log.e(tag, "Cleanup error", e)
        } finally {
            scope.cancel()
            reportDispatcher.shutdown()
        }
    }
}
