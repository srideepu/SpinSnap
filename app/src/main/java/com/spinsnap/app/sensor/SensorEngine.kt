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
import kotlin.math.sqrt

data class SensorState(
    val gyroAvailable: Boolean = false,
    val accelerometerAvailable: Boolean = false,
    val rotationVectorAvailable: Boolean = false,
    val rotationDegreesZ: Float = 0f,
    val angularSpeedDegPerSec: Float = 0f,
    val linearAcceleration: Float = 0f,
    val isStationary: Boolean = true
)

class SensorEngine(context: Context) : SensorEventListener {

    private val sensorManager =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    private val gyroscope: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val accelerometer: Sensor? = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val rotationVector: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    private val _state = MutableStateFlow(
        SensorState(
            gyroAvailable = gyroscope != null,
            accelerometerAvailable = accelerometer != null,
            rotationVectorAvailable = rotationVector != null
        )
    )
    val state: StateFlow<SensorState> = _state.asStateFlow()

    private var accumulatedRotationZ = 0f
    private var lastGyroTimestampNs = 0L
    private var gravity: FloatArray = FloatArray(3)

    fun start() {
        gyroscope?.let {
            sensorManager.registerListener(
                this, it, SensorManager.SENSOR_DELAY_GAME
            )
        }
        accelerometer?.let {
            sensorManager.registerListener(
                this, it, SensorManager.SENSOR_DELAY_GAME
            )
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
    }

    fun resetRotation() {
        accumulatedRotationZ = 0f
        lastGyroTimestampNs = 0L
        _state.value = _state.value.copy(
            rotationDegreesZ = 0f,
            angularSpeedDegPerSec = 0f
        )
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> handleGyroscope(event)
            Sensor.TYPE_ACCELEROMETER -> handleAccelerometer(event)
        }
    }

    private fun handleGyroscope(event: SensorEvent) {
        val omegaZRad = event.values[2] // Z-axis angular velocity (rad/s)
        val omegaZDeg = Math.toDegrees(omegaZRad.toDouble()).toFloat()

        if (lastGyroTimestampNs != 0L) {
            val dt = (event.timestamp - lastGyroTimestampNs) / 1_000_000_000f
            if (dt > 0f && dt < 0.5f) {
                accumulatedRotationZ += omegaZDeg * dt
            }
        }
        lastGyroTimestampNs = event.timestamp

        _state.value = _state.value.copy(
            rotationDegreesZ = accumulatedRotationZ,
            angularSpeedDegPerSec = omegaZDeg
        )
    }

    private fun handleAccelerometer(event: SensorEvent) {
        val ax = event.values[0]
        val ay = event.values[1]
        val az = event.values[2]

        // Simple low-pass gravity estimate
        val alpha = 0.8f
        gravity[0] = alpha * gravity[0] + (1 - alpha) * ax
        gravity[1] = alpha * gravity[1] + (1 - alpha) * ay
        gravity[2] = alpha * gravity[2] + (1 - alpha) * az

        val linearX = ax - gravity[0]
        val linearY = ay - gravity[1]
        val linearZ = az - gravity[2]

        val linearMag = sqrt(
            linearX * linearX + linearY * linearY + linearZ * linearZ
        )

        // Threshold in m/s² to decide stationary vs moving
        val isStationary = abs(linearMag) < 0.25f

        _state.value = _state.value.copy(
            linearAcceleration = linearMag,
            isStationary = isStationary
        )
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }
}
