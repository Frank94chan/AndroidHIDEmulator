package io.github.frank94chan.androidhidemulator

import android.Manifest
import android.app.Application
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import io.github.frank94chan.androidhidemulator.engine.InputEngine
import io.github.frank94chan.androidhidemulator.service.HidForegroundService
import io.github.frank94chan.androidhidemulator.transport.BluetoothHidTransport
import io.github.frank94chan.androidhidemulator.transport.MockTransport
import io.github.frank94chan.androidhidemulator.transport.TransportAdapter

class HidApplication : Application() {

    lateinit var transport: TransportAdapter
        private set

    lateinit var engine: InputEngine
        private set

    @Volatile
    private var transportInitialized = false

    override fun onCreate() {
        super.onCreate()

        val bluetoothManager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val hasBluetooth = bluetoothManager?.adapter != null

        transport = if (hasBluetooth) {
            BluetoothHidTransport(this)
        } else {
            MockTransport()
        }

        engine = InputEngine(transport, context = this)
        ensureTransportInitialized()
    }

    @Synchronized
    fun ensureTransportInitialized() {
        if (!hasBluetoothConnectPermission()) return
        if (!transportInitialized) {
            try {
                transport.initialize()
                transportInitialized = true
            } catch (e: Exception) {
                android.util.Log.w("HidApplication", "Init failed: ${e.message}")
            }
        }
        HidForegroundService.start(this)
    }

    fun hasBluetoothConnectPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
    }

    override fun onTerminate() {
        super.onTerminate()
        engine.cleanup()
        transport.cleanup()
    }
}
