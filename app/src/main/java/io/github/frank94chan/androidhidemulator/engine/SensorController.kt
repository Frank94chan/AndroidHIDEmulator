package io.github.frank94chan.androidhidemulator.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

/**
 * Handles device hardware sensors (Gyroscope) for Gamepad motion aiming & Air Mouse pointing.
 */
class SensorController(
    context: Context,
    private val onMotionSample: (dx: Float, dy: Float) -> Unit
) : SensorEventListener {

    private val tag = "SensorController"
    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val displayManager = appContext.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    @Suppress("DEPRECATION")
    private val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
    private val gyroSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    private val _isSensorAvailable = MutableStateFlow(gyroSensor != null)
    val isSensorAvailable: StateFlow<Boolean> = _isSensorAvailable.asStateFlow()

    private val _isTracking = MutableStateFlow(false)
    val isTracking: StateFlow<Boolean> = _isTracking.asStateFlow()

    @Volatile
    var sensitivity: Float = 15.0f

    @Volatile
    var deadzone: Float = 0.02f

    @Volatile
    private var wasMoving: Boolean = false

    private var lastSampleTimeNs = 0L
    private var cachedRotation = Surface.ROTATION_0
    private var lastRotationCheckNs = 0L

    fun isAvailable(): Boolean = gyroSensor != null

    fun start() {
        if (gyroSensor == null || _isTracking.value) return
        try {
            cachedRotation = queryDisplayRotation()
            lastRotationCheckNs = System.nanoTime()
            sensorManager?.registerListener(
                this,
                gyroSensor,
                SensorManager.SENSOR_DELAY_GAME,
                10_000,
                mainHandler
            )
            _isTracking.value = true
            Log.d(tag, "Gyroscope sensor tracking started")
        } catch (e: Exception) {
            Log.e(tag, "Failed to start gyro sensor", e)
        }
    }

    fun stop() {
        if (!_isTracking.value) return
        try {
            sensorManager?.unregisterListener(this)
            _isTracking.value = false
            lastSampleTimeNs = 0L
            if (wasMoving) {
                wasMoving = false
                onMotionSample(0f, 0f)
            }
            Log.d(tag, "Gyroscope sensor tracking stopped")
        } catch (e: Exception) {
            Log.e(tag, "Failed to stop gyro sensor", e)
        }
    }

    private fun queryDisplayRotation(): Int {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
            } else {
                @Suppress("DEPRECATION")
                windowManager?.defaultDisplay?.rotation ?: Surface.ROTATION_0
            }
        } catch (_: Exception) {
            Surface.ROTATION_0
        }
    }

    private fun currentDisplayRotation(nowNs: Long): Int {
        if (nowNs - lastRotationCheckNs >= 500_000_000L) {
            lastRotationCheckNs = nowNs
            cachedRotation = queryDisplayRotation()
        }
        return cachedRotation
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || !_isTracking.value) return
        if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {
            val wx = event.values[0]
            val wy = event.values[1]
            val wz = event.values[2]

            val nowNs = System.nanoTime()
            val (rawYaw, rawPitch) = when (currentDisplayRotation(nowNs)) {
                Surface.ROTATION_90 -> -wz to wy
                Surface.ROTATION_270 -> -wz to -wy
                Surface.ROTATION_180 -> -wz to wx
                else -> -wz to -wx
            }

            val filteredYaw = if (abs(rawYaw) < deadzone) 0f else rawYaw
            val filteredPitch = if (abs(rawPitch) < deadzone) 0f else rawPitch

            if (filteredYaw == 0f && filteredPitch == 0f) {
                if (wasMoving) {
                    wasMoving = false
                    onMotionSample(0f, 0f)
                }
                return
            }

            wasMoving = true
            val dtMs = if (lastSampleTimeNs == 0L) 20f else
                ((nowNs - lastSampleTimeNs) / 1_000_000f).coerceIn(1f, 100f)
            lastSampleTimeNs = nowNs
            val timeScale = (dtMs / 20f).coerceIn(0.25f, 2f)
            val dx = filteredYaw * sensitivity * timeScale
            val dy = filteredPitch * sensitivity * timeScale
            onMotionSample(dx, dy)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
    }
}
