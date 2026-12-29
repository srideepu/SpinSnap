package com.spinsnap.app.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "spinsnap_settings")

data class AppSettings(
    val amplitude: Int = 255,
    val pulseDurationMs: Int = 150,
    val intervalMs: Int = 100,
    val movementSensitivity: Float = 1.0f,
    val cameraLens: String = "back",       // "back" or "front"
    val captureIntervalMs: Int = 2000,
    val autoCapture: Boolean = false,
    val vibrationPattern: String = "PULSE"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val amplitude = intPreferencesKey("amplitude")
        val pulseDuration = intPreferencesKey("pulse_duration")
        val interval = intPreferencesKey("interval")
        val sensitivity = floatPreferencesKey("movement_sensitivity")
        val cameraLens = stringPreferencesKey("camera_lens")
        val captureInterval = intPreferencesKey("capture_interval")
        val autoCapture = booleanPreferencesKey("auto_capture")
        val vibrationPattern = stringPreferencesKey("vibration_pattern")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            amplitude = prefs[Keys.amplitude] ?: 255,
            pulseDurationMs = prefs[Keys.pulseDuration] ?: 150,
            intervalMs = prefs[Keys.interval] ?: 100,
            movementSensitivity = prefs[Keys.sensitivity] ?: 1.0f,
            cameraLens = prefs[Keys.cameraLens] ?: "back",
            captureIntervalMs = prefs[Keys.captureInterval] ?: 2000,
            autoCapture = prefs[Keys.autoCapture] ?: false,
            vibrationPattern = prefs[Keys.vibrationPattern] ?: "PULSE"
        )
    }

    suspend fun updateAmplitude(value: Int) =
        context.dataStore.edit { it[Keys.amplitude] = value.coerceIn(1, 255) }

    suspend fun updatePulseDuration(value: Int) =
        context.dataStore.edit { it[Keys.pulseDuration] = value.coerceIn(30, 500) }

    suspend fun updateInterval(value: Int) =
        context.dataStore.edit { it[Keys.interval] = value.coerceIn(30, 500) }

    suspend fun updateSensitivity(value: Float) =
        context.dataStore.edit { it[Keys.sensitivity] = value.coerceIn(0.2f, 3.0f) }

    suspend fun updateCameraLens(value: String) =
        context.dataStore.edit { it[Keys.cameraLens] = value }

    suspend fun updateCaptureInterval(value: Int) =
        context.dataStore.edit { it[Keys.captureInterval] = value.coerceIn(500, 5000) }

    suspend fun updateAutoCapture(value: Boolean) =
        context.dataStore.edit { it[Keys.autoCapture] = value }

    suspend fun updateVibrationPattern(value: String) =
        context.dataStore.edit { it[Keys.vibrationPattern] = value }
}
