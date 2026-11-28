package io.github.frank94chan.androidhidemulator.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import io.github.frank94chan.androidhidemulator.HidApplication
import io.github.frank94chan.androidhidemulator.MainActivity
import io.github.frank94chan.androidhidemulator.R
import io.github.frank94chan.androidhidemulator.model.HidConnectionStatus
import io.github.frank94chan.androidhidemulator.model.HostDeviceInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Foreground Service maintaining long Bluetooth HID session and status notification.
 */
class HidForegroundService : Service() {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var wakeLock: PowerManager.WakeLock? = null
    @Volatile private var isUiInForeground: Boolean = true
    @Volatile private var isForegroundStarted: Boolean = false
    private var lastNotificationText: String? = null

    companion object {
        private const val TAG = "HidForegroundService"
        private const val CHANNEL_ID = "hid_service_channel"
        private const val NOTIFICATION_ID = 1001

        const val ACTION_START = "io.github.frank94chan.androidhidemulator.action.START"
        const val ACTION_STOP = "io.github.frank94chan.androidhidemulator.action.STOP"
        const val ACTION_CLEAR_ALL = "io.github.frank94chan.androidhidemulator.action.CLEAR_ALL"
        const val ACTION_DISCONNECT = "io.github.frank94chan.androidhidemulator.action.DISCONNECT"
        const val ACTION_UI_FOREGROUND = "io.github.frank94chan.androidhidemulator.action.UI_FOREGROUND"
        const val ACTION_UI_BACKGROUND = "io.github.frank94chan.androidhidemulator.action.UI_BACKGROUND"
        private const val ACTIVE_WAKELOCK_TIMEOUT_MS = 10 * 60 * 1000L

        @Volatile
        var isServiceRunning: Boolean = false
            private set

        fun start(context: Context) {
            val app = context.applicationContext as? HidApplication
            if (app != null && !app.hasBluetoothConnectPermission()) {
                return
            }
            val intent = Intent(context, HidForegroundService::class.java).apply {
                action = ACTION_START
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to start foreground service: ${e.message}")
            }
        }

        fun stop(context: Context) {
            if (!isServiceRunning) return
            val intent = Intent(context, HidForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to stop foreground service: ${e.message}")
            }
        }

        fun notifyUiVisibility(context: Context, isForeground: Boolean) {
            if (!isServiceRunning) return
            try {
                val intent = Intent(context, HidForegroundService::class.java).apply {
                    action = if (isForeground) ACTION_UI_FOREGROUND else ACTION_UI_BACKGROUND
                }
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        createNotificationChannel()

        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AndroidHID:ServiceWakeLock").apply {
            setReferenceCounted(false)
        }

        observeConnection()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                releaseWakeLockSafely()
                stopForeground(STOP_FOREGROUND_REMOVE)
                isForegroundStarted = false
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_CLEAR_ALL -> {
                if (!ensureForegroundStarted()) return START_NOT_STICKY
                (application as? HidApplication)?.engine?.emergencyClearAll()
                return START_STICKY
            }
            ACTION_DISCONNECT -> {
                if (!ensureForegroundStarted()) return START_NOT_STICKY
                (application as? HidApplication)?.transport?.disconnect()
                return START_STICKY
            }
            ACTION_UI_FOREGROUND -> {
                if (!ensureForegroundStarted()) return START_NOT_STICKY
                isUiInForeground = true
                val status = (application as? HidApplication)?.transport?.connectionStatus?.value
                if (status == HidConnectionStatus.CONNECTED) {
                    acquireWakeLockSafely()
                }
                return START_STICKY
            }
            ACTION_UI_BACKGROUND -> {
                if (!ensureForegroundStarted()) return START_NOT_STICKY
                isUiInForeground = false
                releaseWakeLockSafely()
                return START_STICKY
            }
        }

        return if (ensureForegroundStarted(forceUpdate = true)) {
            START_STICKY
        } else {
            START_NOT_STICKY
        }
    }

    private fun ensureForegroundStarted(forceUpdate: Boolean = false): Boolean {
        if (isForegroundStarted && !forceUpdate) return true
        val app = application as? HidApplication
        val canUseConnectedDeviceType = app?.hasBluetoothConnectPermission() == true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && !canUseConnectedDeviceType) {
            Log.w(TAG, "Skipping startForeground on Android 14+: missing BLUETOOTH_CONNECT")
            stopSelf()
            return false
        }

        val currentStatus = app?.transport?.connectionStatus?.value ?: HidConnectionStatus.REGISTERING_SERVICE
        val currentHost = app?.transport?.connectedHost?.value
        val text = resolveStatusMessage(currentStatus, currentHost)
        val initialNotification = buildNotification(text)

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && canUseConnectedDeviceType) {
                startForeground(
                    NOTIFICATION_ID,
                    initialNotification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            } else {
                startForeground(NOTIFICATION_ID, initialNotification)
            }
            lastNotificationText = text
            isForegroundStarted = true
            true
        } catch (e: Exception) {
            Log.w(TAG, "startForeground failed: ${e.message}")
            stopSelf()
            false
        }
    }

    private fun observeConnection() {
        val app = application as? HidApplication ?: return
        scope.launch {
            combine(
                app.transport.connectionStatus,
                app.transport.connectedHost
            ) { status, host ->
                if (status == HidConnectionStatus.CONNECTED && isUiInForeground) {
                    acquireWakeLockSafely()
                } else {
                    releaseWakeLockSafely()
                }

                updateNotification(resolveStatusMessage(status, host))
            }.collect()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(contentText: String): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingLaunch = PendingIntent.getActivity(
            this, 0, launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val clearAllIntent = Intent(this, HidForegroundService::class.java).apply {
            action = ACTION_CLEAR_ALL
        }
        val pendingClearAll = PendingIntent.getService(
            this, 1, clearAllIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val disconnectIntent = Intent(this, HidForegroundService::class.java).apply {
            action = ACTION_DISCONNECT
        }
        val pendingDisconnect = PendingIntent.getService(
            this, 2, disconnectIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .setContentIntent(pendingLaunch)
            .addAction(0, getString(R.string.action_clear_all), pendingClearAll)
            .addAction(0, getString(R.string.action_disconnect), pendingDisconnect)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun resolveStatusMessage(status: HidConnectionStatus, host: HostDeviceInfo?): String {
        return when (status) {
            HidConnectionStatus.CONNECTED -> "已连接至: ${host?.name?.ifBlank { null } ?: "受控端"}"
            HidConnectionStatus.CONNECTING -> "正在连接受控端…"
            HidConnectionStatus.SERVICE_READY -> "蓝牙HID服务就绪，等待连接"
            HidConnectionStatus.REGISTERING_SERVICE -> "正在向系统注册HID服务…"
            HidConnectionStatus.DISCONNECTING -> "正在断开…"
            HidConnectionStatus.DISCONNECTED -> "未连接"
            HidConnectionStatus.ERROR -> "蓝牙HID服务异常"
        }
    }

    private fun updateNotification(contentText: String) {
        if (contentText == lastNotificationText) return
        lastNotificationText = contentText
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, buildNotification(contentText))
    }

    private fun acquireWakeLockSafely() {
        try {
            if (wakeLock?.isHeld != true) {
                wakeLock?.acquire(ACTIVE_WAKELOCK_TIMEOUT_MS)
            }
        } catch (_: Exception) {
        }
    }

    private fun releaseWakeLockSafely() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
            }
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        isServiceRunning = false
        isForegroundStarted = false
        super.onDestroy()
        scope.cancel()
        releaseWakeLockSafely()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
