package com.spinsnap.app.movement

import android.content.Context
import com.spinsnap.app.sensor.MovementState
import com.spinsnap.app.sensor.SensorEngine
import com.spinsnap.app.vibration.VibrationEngine
import com.spinsnap.app.vibration.VibrationPattern
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

data class MovementSessionState(
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val pattern: VibrationPattern = VibrationPattern.PULSE,
    val amplitude: Int = 255,
    val pulseDurationMs: Long = 150L,
    val intervalMs: Long = 100L,
    val sensitivity: Float = 1.0f,
    val accumulatedSpinDeg: Float = 0f,
    val rotationProgress: Float = 0f,
    val is360Reached: Boolean = false,
    val isMoving: Boolean = false,
    val movementFailureDetected: Boolean = false,
    val unexpectedMovementDetected: Boolean = false,
    val statusMessage: String = "Idle"
)

class MovementController(
    context: Context,
    private val sensorEngine: SensorEngine,
    private val vibrationEngine: VibrationEngine,
    private val scope: CoroutineScope
) {

    private val _sessionState = MutableStateFlow(MovementSessionState())
    val sessionState: StateFlow<MovementSessionState> = _sessionState.asStateFlow()

    private var monitorJob: Job? = null

    val hasVibrator: Boolean get() = vibrationEngine.hasVibrator
    val hasAmplitudeControl: Boolean get() = vibrationEngine.hasAmplitudeControl

    fun updateConfig(
        pattern: VibrationPattern? = null,
        amplitude: Int? = null,
        pulseDurationMs: Long? = null,
        intervalMs: Long? = null,
        sensitivity: Float? = null
    ) {
        val current = _sessionState.value
        _sessionState.value = current.copy(
            pattern = pattern ?: current.pattern,
            amplitude = (amplitude ?: current.amplitude).coerceIn(1, 255),
            pulseDurationMs = pulseDurationMs ?: current.pulseDurationMs,
            intervalMs = intervalMs ?: current.intervalMs,
            sensitivity = (sensitivity ?: current.sensitivity).coerceIn(0.2f, 3.0f)
        )
    }

    fun start() {
        if (_sessionState.value.isRunning) return

        val config = _sessionState.value
        _sessionState.value = config.copy(
            isRunning = true,
            isPaused = false,
            movementFailureDetected = false,
            unexpectedMovementDetected = false,
            statusMessage = "Running"
        )

        vibrationEngine.startPattern(
            scope = scope,
            pattern = config.pattern,
            amplitude = config.amplitude,
            pulseDurationMs = config.pulseDurationMs,
            intervalMs = config.intervalMs
        )

        startMonitoring()
    }

    fun pause() {
        val current = _sessionState.value
        if (!current.isRunning) return
        vibrationEngine.pause()
        _sessionState.value = current.copy(
            isPaused = true,
            statusMessage = "Paused"
        )
    }

    fun resume() {
        val current = _sessionState.value
        if (!current.isRunning || !current.isPaused) return

        vibrationEngine.startPattern(
            scope = scope,
            pattern = current.pattern,
            amplitude = current.amplitude,
            pulseDurationMs = current.pulseDurationMs,
            intervalMs = current.intervalMs
        )

        _sessionState.value = current.copy(
            isPaused = false,
            statusMessage = "Running"
        )
    }

    fun stop() {
        vibrationEngine.stop()
        monitorJob?.cancel()
        monitorJob = null
        _sessionState.value = _sessionState.value.copy(
            isRunning = false,
            isPaused = false,
            statusMessage = "Stopped"
        )
    }

    fun emergencyStop() {
        vibrationEngine.stop()
        monitorJob?.cancel()
        monitorJob = null
        _sessionState.value = _sessionState.value.copy(
            isRunning = false,
            isPaused = false,
            movementFailureDetected = false,
            unexpectedMovementDetected = false,
            statusMessage = "Emergency Stop"
        )
    }

    fun resetSpin() {
        sensorEngine.resetSpin()
        _sessionState.value = _sessionState.value.copy(
            accumulatedSpinDeg = 0f,
            rotationProgress = 0f,
            is360Reached = false
        )
    }

    private fun startMonitoring() {
        monitorJob?.cancel()
        monitorJob = scope.launch {
            var stationaryTicksWhileRunning = 0

            while (_sessionState.value.isRunning) {
                val movement: MovementState = sensorEngine.state.value
                val current = _sessionState.value

                val spinDeg = movement.accumulatedSpinDeg
                val progress = (abs(spinDeg) / 360f).coerceIn(0f, 1f)
                val reached360 = progress >= 1.0f

                // Honest movement failure detection: vibrating but stationary for ~3 seconds
                val thresholdSpeed = 2.0f * current.sensitivity
                val thresholdAccel = 0.8f * current.sensitivity
                val movingNow = abs(movement.angularSpeedZDegPerSec) > thresholdSpeed ||
                    movement.linearAccel > thresholdAccel

                if (current.isRunning && !current.isPaused) {
                    if (movingNow) {
                        stationaryTicksWhileRunning = 0
                    } else {
                        stationaryTicksWhileRunning++
                    }
                } else {
                    stationaryTicksWhileRunning = 0
                }

                val failureDetected = stationaryTicksWhileRunning >= 15 // ~3s at 200ms poll
                val unexpectedMovement = !current.isRunning && movingNow

                val status = when {
                    current.isPaused -> "Paused"
                    failureDetected -> "Vibrating but stationary (no physical movement)"
                    movingNow && reached360 -> "360° reached"
                    movingNow -> "Moving"
                    else -> "Stationary"
                }

                _sessionState.value = current.copy(
                    accumulatedSpinDeg = spinDeg,
                    rotationProgress = progress,
                    is360Reached = reached360,
                    isMoving = movingNow,
                    movementFailureDetected = failureDetected,
                    unexpectedMovementDetected = unexpectedMovement,
                    statusMessage = status
                )

                delay(200L)
            }
        }
    }
}
