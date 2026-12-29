package com.spinsnap.app.vibration

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class VibrationPattern {
    CONTINUOUS,
    PULSE,
    ROTATE_LEFT,
    ROTATE_RIGHT,
    EMERGENCY_STOP
}

class VibrationEngine(context: Context) {

    private val appContext = context.applicationContext
    private val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        manager.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    val hasVibrator: Boolean get() = vibrator.hasVibrator()
    val hasAmplitudeControl: Boolean get() = vibrator.hasAmplitudeControl()

    private var vibrationJob: Job? = null

    fun startPattern(
        scope: CoroutineScope,
        pattern: VibrationPattern = VibrationPattern.PULSE,
        amplitude: Int = 255,       // 1..255 if amplitude control supported
        pulseDurationMs: Long = 120,
        intervalMs: Long = 100
    ) {
        stop()
        if (!hasVibrator) return

        val safeAmplitude = amplitude.coerceIn(1, 255)

        vibrationJob = scope.launch(Dispatchers.Default) {
            when (pattern) {
                VibrationPattern.CONTINUOUS -> {
                    while (isActive) {
                        vibrateOnce(1000L, safeAmplitude)
                        delay(1000L)
                    }
                }

                VibrationPattern.PULSE -> {
                    while (isActive) {
                        vibrateOnce(pulseDurationMs, safeAmplitude)
                        delay(intervalMs)
                    }
                }

                VibrationPattern.ROTATE_LEFT -> {
                    // Experimental asymmetric pulsing
                    while (isActive) {
                        vibrateOnce(pulseDurationMs, safeAmplitude)
                        delay(intervalMs)
                        vibrateOnce(pulseDurationMs / 2, safeAmplitude / 2)
                        delay(intervalMs * 2)
                    }
                }

                VibrationPattern.ROTATE_RIGHT -> {
                    // Mirror asymmetric pulsing
                    while (isActive) {
                        vibrateOnce(pulseDurationMs / 2, safeAmplitude / 2)
                        delay(intervalMs)
                        vibrateOnce(pulseDurationMs, safeAmplitude)
                        delay(intervalMs * 2)
                    }
                }

                VibrationPattern.EMERGENCY_STOP -> {
                    stop()
                }
            }
        }
    }

    private fun vibrateOnce(durationMs: Long, amplitude: Int) {
        val effect = if (hasAmplitudeControl) {
            VibrationEffect.createOneShot(durationMs, amplitude)
        } else {
            VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
        }
        vibrator.vibrate(effect)
    }

    fun pause() {
        vibrationJob?.cancel()
        vibrationJob = null
        vibrator.cancel()
    }

    fun stop() {
        vibrationJob?.cancel()
        vibrationJob = null
        vibrator.cancel()
    }
}
