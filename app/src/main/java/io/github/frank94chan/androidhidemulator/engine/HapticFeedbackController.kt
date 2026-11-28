package io.github.frank94chan.androidhidemulator.engine

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Hardware-backed Haptic & Vibration Controller for Keyboard, Gamepad, and Mouse/Touchpad.
 *
 * Uses Android's [Vibrator] / [VibratorManager] APIs directly (backed by `android.permission.VIBRATE`)
 * with high-priority hardware feedback attributes and boosted motor drive durations/amplitudes so
 * tactile feedback feels strong, crisp, and unmistakable even when OEM skins mute standard view haptics.
 */
class HapticFeedbackController(context: Context?) {

    private val appContext: Context? = context?.applicationContext

    private val vibrator: Vibrator? = try {
        if (appContext == null) {
            null
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (_: Throwable) {
        null
    }

    private val legacyAudioAttrs: AudioAttributes? = try {
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
    } catch (_: Throwable) {
        null
    }

    private val hardwareVibrationAttrs: VibrationAttributes? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            VibrationAttributes.Builder()
                .setUsage(VibrationAttributes.USAGE_HARDWARE_FEEDBACK)
                .build()
        } else {
            null
        }
    } catch (_: Throwable) {
        null
    }

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var intensityScale: Float = 1.6f

    @Volatile
    private var lastTickUptimeMs: Long = 0L

    fun hasHardwareVibrator(): Boolean {
        return try {
            vibrator?.hasVibrator() == true
        } catch (_: Throwable) {
            false
        }
    }

    /**
     * Emits a custom one-shot hardware vibration pulse, scaling duration and amplitude by [intensityScale].
     * Returns true if the hardware vibrator handled the pulse.
     */
    fun vibratePulse(
        durationMs: Long,
        baseAmplitude: Int,
        minIntervalMs: Long = 0L,
        fallbackView: View? = null,
        fallbackConstant: Int = HapticFeedbackConstants.KEYBOARD_TAP
    ): Boolean {
        if (!enabled) return false

        if (minIntervalMs > 0L) {
            val now = currentUptimeMs()
            if (now - lastTickUptimeMs < minIntervalMs) return true
            lastTickUptimeMs = now
        }

        val scale = intensityScale.coerceIn(0.4f, 2.5f)
        val scaledDuration = (durationMs * scale).toLong().coerceIn(10L, 140L)
        val scaledAmp = (baseAmplitude * scale).toInt().coerceIn(40, 255)

        val vibrated = try {
            val vib = vibrator
            if (vib != null && vib.hasVibrator()) {
                val amp = if (vib.hasAmplitudeControl()) scaledAmp else VibrationEffect.DEFAULT_AMPLITUDE
                val effect = VibrationEffect.createOneShot(scaledDuration, amp)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && hardwareVibrationAttrs != null) {
                    vib.vibrate(effect, hardwareVibrationAttrs)
                } else if (legacyAudioAttrs != null) {
                    @Suppress("DEPRECATION")
                    vib.vibrate(effect, legacyAudioAttrs)
                } else {
                    vib.vibrate(effect)
                }
                true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }

        if (!vibrated && fallbackView != null) {
            try {
                @Suppress("DEPRECATION")
                fallbackView.performHapticFeedback(
                    fallbackConstant,
                    HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING or
                        HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
                )
            } catch (_: Throwable) {
            }
        }
        return vibrated
    }

    /**
     * Keyboard key press / release tactile feedback (boosted default intensity).
     * - Standard keys: strong 28ms base (45ms @ 1.6x default, 255 peak amplitude) mechanical switch punch.
     * - Special/Modifier keys (Enter, Space, Backspace, CAPS, Shift, Ctrl, Arrows): 42ms base (67ms @ 1.6x) heavy thock.
     * - Key release: crisp 12ms base (19ms @ 1.6x) reset tick.
     */
    fun performKeyboardHaptic(
        isSpecial: Boolean = false,
        isDown: Boolean = true,
        view: View? = null
    ) {
        if (!enabled) return
        if (isDown) {
            if (isSpecial) {
                vibratePulse(
                    durationMs = 42L,
                    baseAmplitude = 255,
                    fallbackView = view,
                    fallbackConstant = HapticFeedbackConstants.LONG_PRESS
                )
            } else {
                vibratePulse(
                    durationMs = 28L,
                    baseAmplitude = 240,
                    fallbackView = view,
                    fallbackConstant = HapticFeedbackConstants.KEYBOARD_TAP
                )
            }
        } else {
            vibratePulse(
                durationMs = 12L,
                baseAmplitude = 175,
                minIntervalMs = 12L,
                fallbackView = view,
                fallbackConstant = HapticFeedbackConstants.CLOCK_TICK
            )
        }
    }

    /**
     * Gamepad button press / release rumble (boosted default intensity).
     * - Heavy buttons (LT, RT, L3, R3, HOME, Mouse Right/Middle): 52ms base (83ms @ 1.6x) full-power rumble.
     * - Action/Shoulder buttons (A, B, X, Y, LB, RB, START, SELECT): 36ms base (58ms @ 1.6x) strong thump.
     * - Button release: 14ms base (22ms @ 1.6x) reset pulse.
     */
    fun performGamepadButtonHaptic(
        isHeavy: Boolean = false,
        isDown: Boolean = true,
        view: View? = null
    ) {
        if (!enabled) return
        if (isDown) {
            if (isHeavy) {
                vibratePulse(
                    durationMs = 52L,
                    baseAmplitude = 255,
                    fallbackView = view,
                    fallbackConstant = HapticFeedbackConstants.LONG_PRESS
                )
            } else {
                vibratePulse(
                    durationMs = 36L,
                    baseAmplitude = 250,
                    fallbackView = view,
                    fallbackConstant = HapticFeedbackConstants.VIRTUAL_KEY
                )
            }
        } else {
            vibratePulse(
                durationMs = 14L,
                baseAmplitude = 185,
                minIntervalMs = 12L,
                fallbackView = view,
                fallbackConstant = HapticFeedbackConstants.CLOCK_TICK
            )
        }
    }

    /**
     * Gamepad 8-way D-Pad directional detent click.
     */
    fun performDpadHaptic(isCenterRelease: Boolean, view: View? = null) {
        if (!enabled) return
        if (isCenterRelease) {
            vibratePulse(
                durationMs = 14L,
                baseAmplitude = 175,
                minIntervalMs = 14L,
                fallbackView = view,
                fallbackConstant = HapticFeedbackConstants.CLOCK_TICK
            )
        } else {
            vibratePulse(
                durationMs = 30L,
                baseAmplitude = 245,
                minIntervalMs = 16L,
                fallbackView = view,
                fallbackConstant = HapticFeedbackConstants.VIRTUAL_KEY
            )
        }
    }

    /**
     * Gamepad analog stick tactile feedback (touch down, deadzone crossing, outer rim collision).
     */
    fun performStickHaptic(isRimHit: Boolean, view: View? = null) {
        if (!enabled) return
        if (isRimHit) {
            vibratePulse(
                durationMs = 40L,
                baseAmplitude = 255,
                minIntervalMs = 40L,
                fallbackView = view,
                fallbackConstant = HapticFeedbackConstants.LONG_PRESS
            )
        } else {
            vibratePulse(
                durationMs = 22L,
                baseAmplitude = 215,
                minIntervalMs = 25L,
                fallbackView = view,
                fallbackConstant = HapticFeedbackConstants.VIRTUAL_KEY
            )
        }
    }

    /**
     * Synchronized strong rumble pulse emitted on each Gamepad Turbo auto-fire cycle.
     */
    fun performTurboPulseHaptic() {
        if (!enabled) return
        vibratePulse(durationMs = 24L, baseAmplitude = 245, minIntervalMs = 25L)
    }

    /**
     * Notched scroll wheel tick feedback.
     */
    fun performScrollTickHaptic(view: View? = null) {
        if (!enabled) return
        vibratePulse(
            durationMs = 16L,
            baseAmplitude = 210,
            minIntervalMs = 18L,
            fallbackView = view,
            fallbackConstant = HapticFeedbackConstants.CLOCK_TICK
        )
    }

    private fun currentUptimeMs(): Long {
        return try {
            val u = SystemClock.uptimeMillis()
            if (u > 0L) u else System.currentTimeMillis()
        } catch (_: Throwable) {
            System.currentTimeMillis()
        }
    }
}
