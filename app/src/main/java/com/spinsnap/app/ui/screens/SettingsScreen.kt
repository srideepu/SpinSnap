package com.spinsnap.app.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spinsnap.app.SpinSnapContainer
import com.spinsnap.app.settings.AppSettings
import com.spinsnap.app.ui.theme.Amber
import com.spinsnap.app.ui.theme.CardGrey
import com.spinsnap.app.ui.theme.DarkText
import com.spinsnap.app.ui.theme.OffWhite
import com.spinsnap.app.vibration.VibrationPattern
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    container: SpinSnapContainer,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by container.settingsRepository.settings.collectAsState(initial = AppSettings())

    val sensorManager = remember {
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    }
    val hasGyro = remember { sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null }
    val hasAccel = remember { sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null }
    val hasRotation = remember { sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null }

    var amplitude by remember { mutableFloatStateOf(settings.amplitude.toFloat()) }
    var pulseDuration by remember { mutableFloatStateOf(settings.pulseDurationMs.toFloat()) }
    var interval by remember { mutableFloatStateOf(settings.intervalMs.toFloat()) }
    var sensitivity by remember { mutableFloatStateOf(settings.movementSensitivity) }
    var captureInterval by remember { mutableFloatStateOf(settings.captureIntervalMs.toFloat()) }
    var selectedPattern by remember { mutableStateOf(VibrationPattern.PULSE) }

    LaunchedEffect(settings) {
        amplitude = settings.amplitude.toFloat()
        pulseDuration = settings.pulseDurationMs.toFloat()
        interval = settings.intervalMs.toFloat()
        sensitivity = settings.movementSensitivity
        captureInterval = settings.captureIntervalMs.toFloat()
        selectedPattern = try {
            VibrationPattern.valueOf(settings.vibrationPattern)
        } catch (e: Exception) {
            VibrationPattern.PULSE
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhite)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onBack, shape = RoundedCornerShape(50)) {
                Text("Home")
            }
            Text("Settings", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DarkText)
            Spacer(modifier = Modifier.width(64.dp))
        }

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            color = CardGrey,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Device Compatibility", fontWeight = FontWeight.Bold, color = DarkText)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Vibrator: ${if (container.vibrationEngine.hasVibrator) "Supported" else "Not available"}", fontSize = 14.sp, color = DarkText)
                Text("Amplitude Control: ${if (container.vibrationEngine.hasAmplitudeControl) "Supported" else "Not supported"}", fontSize = 14.sp, color = DarkText)
                Text("Gyroscope: ${if (hasGyro) "Available" else "Not available"}", fontSize = 14.sp, color = DarkText)
                Text("Accelerometer: ${if (hasAccel) "Available" else "Not available"}", fontSize = 14.sp, color = DarkText)
                Text("Rotation Vector: ${if (hasRotation) "Available" else "Not available"}", fontSize = 14.sp, color = DarkText)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            color = CardGrey,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Vibration Settings", fontWeight = FontWeight.Bold, color = DarkText)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        VibrationPattern.PULSE to "Pulse",
                        VibrationPattern.CONTINUOUS to "Cont",
                        VibrationPattern.ROTATE_LEFT to "Left",
                        VibrationPattern.ROTATE_RIGHT to "Right"
                    ).forEach { (p, label) ->
                        FilterChip(
                            selected = selectedPattern == p,
                            onClick = {
                                selectedPattern = p
                                container.movementController.updateConfig(pattern = p)
                                scope.launch { container.settingsRepository.updateVibrationPattern(p.name) }
                            },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }

                Text("Amplitude: ${amplitude.toInt()}", fontSize = 14.sp, color = DarkText)
                Slider(
                    value = amplitude,
                    onValueChange = { amplitude = it },
                    onValueChangeFinished = {
                        container.movementController.updateConfig(amplitude = amplitude.toInt())
                        scope.launch { container.settingsRepository.updateAmplitude(amplitude.toInt()) }
                    },
                    valueRange = 1f..255f
                )

                Text("Pulse Duration: ${pulseDuration.toInt()} ms", fontSize = 14.sp, color = DarkText)
                Slider(
                    value = pulseDuration,
                    onValueChange = { pulseDuration = it },
                    onValueChangeFinished = {
                        container.movementController.updateConfig(pulseDurationMs = pulseDuration.toLong())
                        scope.launch { container.settingsRepository.updatePulseDuration(pulseDuration.toInt()) }
                    },
                    valueRange = 30f..500f
                )

                Text("Pulse Interval: ${interval.toInt()} ms", fontSize = 14.sp, color = DarkText)
                Slider(
                    value = interval,
                    onValueChange = { interval = it },
                    onValueChangeFinished = {
                        container.movementController.updateConfig(intervalMs = interval.toLong())
                        scope.launch { container.settingsRepository.updateInterval(interval.toInt()) }
                    },
                    valueRange = 30f..500f
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            color = CardGrey,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Movement Settings", fontWeight = FontWeight.Bold, color = DarkText)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Movement Sensitivity: %.2f".format(sensitivity), fontSize = 14.sp, color = DarkText)
                Slider(
                    value = sensitivity,
                    onValueChange = { sensitivity = it },
                    onValueChangeFinished = {
                        container.movementController.updateConfig(sensitivity = sensitivity)
                        scope.launch { container.settingsRepository.updateSensitivity(sensitivity) }
                    },
                    valueRange = 0.2f..3.0f
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            color = CardGrey,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Capture Settings", fontWeight = FontWeight.Bold, color = DarkText)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Auto Capture Interval: ${captureInterval.toInt()} ms", fontSize = 14.sp, color = DarkText)
                Slider(
                    value = captureInterval,
                    onValueChange = { captureInterval = it },
                    onValueChangeFinished = {
                        container.captureController.updateCaptureInterval(captureInterval.toLong())
                        scope.launch { container.settingsRepository.updateCaptureInterval(captureInterval.toInt()) }
                    },
                    valueRange = 500f..5000f
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Hardware Limitation: A vibration motor does not guarantee directional movement. Movement depends on phone design, motor characteristics, surface friction, and orientation. SpinSnap measures actual movement using built-in sensors.",
            fontSize = 12.sp,
            color = DarkText.copy(alpha = 0.75f)
        )

        Spacer(modifier = Modifier.height(20.dp))
    }
}
