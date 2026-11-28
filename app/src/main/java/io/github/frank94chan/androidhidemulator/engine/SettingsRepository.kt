package io.github.frank94chan.androidhidemulator.engine

import android.content.Context
import android.content.SharedPreferences
import io.github.frank94chan.androidhidemulator.model.AppSettings
import io.github.frank94chan.androidhidemulator.model.DeviceModeType
import io.github.frank94chan.androidhidemulator.model.HidDescriptorProfile
import io.github.frank94chan.androidhidemulator.model.ModifierKeyMode
import io.github.frank94chan.androidhidemulator.model.TargetOsPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Manages SharedPreferences persistence for [AppSettings] with debounced async writes
 * and immediate lifecycle flush to prevent losing slider changes on rapid exit.
 */
internal class SettingsRepository(
    context: Context?,
    private val scope: CoroutineScope
) {
    private val prefs: SharedPreferences? = try {
        context?.getSharedPreferences("hid_emulator_prefs", Context.MODE_PRIVATE)
    } catch (_: Throwable) {
        null
    }

    private var persistJob: Job? = null
    @Volatile
    private var hasPendingWrite = false

    fun load(defaults: AppSettings): AppSettings {
        val sp = prefs ?: return defaults
        return try {
            val modeName = sp.getString("lastSelectedMode", defaults.lastSelectedMode.name)
            val modModeName = sp.getString("modifierKeyMode", defaults.modifierKeyMode.name)
            val targetOsName = sp.getString("targetOsPlatform", defaults.targetOsPlatform.name)
            val descProfileName = sp.getString("hidDescriptorProfile", defaults.hidDescriptorProfile.name)
            defaults.copy(
                mouseSensitivity = sp.getFloat("mouseSensitivity", defaults.mouseSensitivity).coerceIn(0.5f, 3.0f),
                mouseAcceleration = sp.getBoolean("mouseAcceleration", defaults.mouseAcceleration),
                naturalScrolling = sp.getBoolean("naturalScrolling", defaults.naturalScrolling),
                scrollSpeed = sp.getFloat("scrollSpeed", defaults.scrollSpeed).coerceIn(0.2f, 3.0f),
                hapticFeedbackEnabled = sp.getBoolean("hapticFeedbackEnabled", defaults.hapticFeedbackEnabled),
                hapticIntensity = sp.getFloat("hapticIntensity_v2", defaults.hapticIntensity).coerceIn(0.4f, 2.5f),
                keepScreenOn = sp.getBoolean("keepScreenOn", defaults.keepScreenOn),
                palmRejectionEnabled = sp.getBoolean("palmRejectionEnabled", defaults.palmRejectionEnabled),
                edgeGuardBandDp = sp.getFloat("edgeGuardBandDp", defaults.edgeGuardBandDp).coerceIn(0f, 32f),
                turboFrequencyHz = sp.getInt("turboFrequencyHz", defaults.turboFrequencyHz).coerceIn(5, 20),
                dynamicStickOrigin = sp.getBoolean("dynamicStickOrigin", defaults.dynamicStickOrigin),
                stickDeadzone = sp.getFloat("stickDeadzone", defaults.stickDeadzone).coerceIn(0.05f, 0.30f),
                gyroEnabled = sp.getBoolean("gyroEnabled", defaults.gyroEnabled),
                gyroSensitivity = sp.getFloat("gyroSensitivity", defaults.gyroSensitivity).coerceIn(5.0f, 35.0f),
                modifierKeyMode = modModeName?.let { runCatching { ModifierKeyMode.valueOf(it) }.getOrNull() }
                    ?: defaults.modifierKeyMode,
                lastSelectedMode = modeName?.let { DeviceModeType.fromId(it) }
                    ?: defaults.lastSelectedMode,
                targetOsPlatform = TargetOsPlatform.fromName(targetOsName),
                hidDescriptorProfile = HidDescriptorProfile.fromName(descProfileName),
                keyboardHeightRatio = sp.getFloat("keyboardHeightRatio", defaults.keyboardHeightRatio).coerceIn(0.35f, 0.65f)
            )
        } catch (_: Throwable) {
            defaults
        }
    }

    fun persistDebounced(settings: AppSettings) {
        if (prefs == null) return
        hasPendingWrite = true
        persistJob?.cancel()
        persistJob = scope.launch {
            delay(250L)
            writeNow(settings)
        }
    }

    fun flushPending(settings: AppSettings) {
        if (prefs == null || !hasPendingWrite) return
        persistJob?.cancel()
        persistJob = null
        writeNow(settings)
    }

    fun resetToDefaults(current: AppSettings): AppSettings {
        val defaults = AppSettings()
        return defaults.copy(
            lastSelectedMode = current.lastSelectedMode,
            targetOsPlatform = current.targetOsPlatform,
            hidDescriptorProfile = current.hidDescriptorProfile
        )
    }

    private fun writeNow(s: AppSettings) {
        val sp = prefs ?: return
        hasPendingWrite = false
        try {
            sp.edit()
                .putFloat("mouseSensitivity", s.mouseSensitivity)
                .putBoolean("mouseAcceleration", s.mouseAcceleration)
                .putBoolean("naturalScrolling", s.naturalScrolling)
                .putFloat("scrollSpeed", s.scrollSpeed)
                .putBoolean("hapticFeedbackEnabled", s.hapticFeedbackEnabled)
                .putFloat("hapticIntensity_v2", s.hapticIntensity)
                .putBoolean("keepScreenOn", s.keepScreenOn)
                .putBoolean("palmRejectionEnabled", s.palmRejectionEnabled)
                .putFloat("edgeGuardBandDp", s.edgeGuardBandDp)
                .putInt("turboFrequencyHz", s.turboFrequencyHz)
                .putBoolean("dynamicStickOrigin", s.dynamicStickOrigin)
                .putFloat("stickDeadzone", s.stickDeadzone)
                .putBoolean("gyroEnabled", s.gyroEnabled)
                .putFloat("gyroSensitivity", s.gyroSensitivity)
                .putString("modifierKeyMode", s.modifierKeyMode.name)
                .putString("lastSelectedMode", s.lastSelectedMode.name)
                .putString("targetOsPlatform", s.targetOsPlatform.name)
                .putString("hidDescriptorProfile", s.hidDescriptorProfile.name)
                .putFloat("keyboardHeightRatio", s.keyboardHeightRatio.coerceIn(0.35f, 0.65f))
                .apply()
        } catch (_: Throwable) {
        }
    }
}

