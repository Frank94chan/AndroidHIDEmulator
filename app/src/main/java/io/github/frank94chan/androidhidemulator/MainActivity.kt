package io.github.frank94chan.androidhidemulator

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import io.github.frank94chan.androidhidemulator.engine.InputEngine
import io.github.frank94chan.androidhidemulator.model.HidConnectionStatus
import io.github.frank94chan.androidhidemulator.service.HidForegroundService
import io.github.frank94chan.androidhidemulator.ui.screens.MainContainerScreen
import io.github.frank94chan.androidhidemulator.ui.theme.AndroidHIDEmulatorTheme

class MainActivity : ComponentActivity() {

    private lateinit var engine: InputEngine

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        (application as? HidApplication)?.ensureTransportInitialized()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        val app = application as HidApplication
        engine = app.engine

        checkAndRequestPermissions()

        setContent {
            val currentSettings by engine.settingsFlow.collectAsState()
            val connectionStatus by engine.transport.connectionStatus.collectAsState()
            val shouldKeepScreenAwake = currentSettings.keepScreenOn &&
                (connectionStatus == HidConnectionStatus.CONNECTED ||
                    connectionStatus == HidConnectionStatus.CONNECTING)
            LaunchedEffect(shouldKeepScreenAwake) {
                if (shouldKeepScreenAwake) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            AndroidHIDEmulatorTheme {
                MainContainerScreen(engine = engine)
            }
        }
    }

    private fun checkAndRequestPermissions() {
        val permissionsToRequest = mutableListOf<String>()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH_SCAN)
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_ADVERTISE) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.BLUETOOTH_ADVERTISE)
            }
        } else {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        if (permissionsToRequest.isNotEmpty()) {
            permissionLauncher.launch(permissionsToRequest.toTypedArray())
        } else {
            (application as? HidApplication)?.ensureTransportInitialized()
        }
    }

    override fun onResume() {
        super.onResume()
        (application as? HidApplication)?.ensureTransportInitialized()
        HidForegroundService.notifyUiVisibility(this, isForeground = true)
        engine.resumeSensors()
    }

    override fun onPause() {
        super.onPause()
        // P0 Fail-Safe: Pause gyro sensors, release all pressed inputs, and flush pending settings.
        engine.pauseSensors()
        engine.emergencyClearAll(clearLatches = false)
        engine.flushPendingSettings()
    }

    override fun onStop() {
        super.onStop()
        HidForegroundService.notifyUiVisibility(this, isForeground = false)
        engine.pauseSensors()
    }

    override fun onDestroy() {
        super.onDestroy()
        engine.pauseSensors()
        engine.emergencyClearAll(clearLatches = true)
        engine.flushPendingSettings()
    }
}
