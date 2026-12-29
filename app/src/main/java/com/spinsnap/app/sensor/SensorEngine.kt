package com.spinsnap.app.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

data class MovementState(
    val orientationZDeg: Float = 0f,
    val angularSpeedZDegPerSec: Float = 0f,
    val linearAccel: Float = 0f,
    val accumulatedSpinDeg: Float = 0f,
    val isMoving: Boolean = false
)

class SensorEngine(context: Context) : SensorEventListener {

    private val sensorManager =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val _state = MutableStateFlow(MovementState())
    val state: StateFlow<MovementState> = _state.asStateFlow()

    private var lastGyroTimestampNs: Long = 0L

    private val gyroSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val linearAccelSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val accelSensor: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val rotationSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    fun start() {
        lastGyroTimestampNs = 0L
        gyroSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        (linearAccelSensor ?: accelSensor)?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        rotationSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        lastGyroTimestampNs = 0L
    }

    fun resetSpin() {
        _state.value = _state.value.copy(accumulatedSpinDeg = 0f)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val current = _state.value

        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> {
                val gyroZRad = event.values[2]
                val angularSpeedDeg = Math.toDegrees(gyroZRad.toDouble()).toFloat()

                var accumulated = current.accumulatedSpinDeg
                if (lastGyroTimestampNs != 0L) {
                    val dtSec = (event.timestamp - lastGyroTimestampNs) / 1_000_000_000f
                    if (dtSec in 0f..0.5f) {
                        accumulated += angularSpeedDeg * dtSec
                    }
                }
                lastGyroTimestampNs = event.timestamp

                val moving = abs(angularSpeedDeg) > 2f || current.linearAccel > 1.0f
                _state.value = current.copy(
                    angularSpeedZDegPerSec = angularSpeedDeg,
                    accumulatedSpinDeg = accumulated,
                    isMoving = moving
                )
            }

            Sensor.TYPE_LINEAR_ACCELERATION -> {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val mag = kotlin.math.sqrt(x * x + y * y + z * z)
                val moving = abs(current.angularSpeedZDegPerSec) > 2f || mag > 1.0f
                _state.value = current.copy(
                    linearAccel = mag,
                    isMoving = moving
                )
            }

            Sensor.TYPE_ACCELEROMETER -> {
                if (linearAccelSensor == null) {
                    val x = event.values[0]
                    val y = event.values[1]
                    val z = event.values[2] - SensorManager.GRAVITY_EARTH
                    val mag = kotlin.math.sqrt(x * x + y * y + z * z)
                    val moving = abs(current.angularSpeedZDegPerSec) > 2f || mag > 1.0f
                    _state.value = current.copy(
                        linearAccel = mag,
                        isMoving = moving
                    )
                }
            }

            Sensor.TYPE_ROTATION_VECTOR -> {
                val rotationMatrix = FloatArray(9)
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                val orientation = FloatArray(3)
                SensorManager.getOrientation(rotationMatrix, orientation)
                val zDeg = Math.toDegrees(orientation[0].toDouble()).toFloat()
                _state.value = current.copy(orientationZDeg = zDeg)
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
