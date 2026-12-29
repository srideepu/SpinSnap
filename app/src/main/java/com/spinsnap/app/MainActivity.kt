package com.spinsnap.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.spinsnap.app.camera.CameraController
import com.spinsnap.app.sensor.SensorEngine
import com.spinsnap.app.vibration.VibrationEngine
import com.spinsnap.app.vibration.VibrationPattern

private val Amber = Color(0xFFFF9F1C)
private val OffWhite = Color(0xFFFAFAFA)
private val CardGrey = Color(0xFFF0F0F0)
private val DarkText = Color(0xFF1A1A1A)
private val DangerRed = Color(0xFFD32F2F)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                SpinSnapHomeScreen()
            }
        }
    }
}

@Composable
fun SpinSnapHomeScreen() {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val scope = rememberCoroutineScope()

    val sensorEngine = remember { SensorEngine(context) }
    val vibrationEngine = remember { VibrationEngine(context) }
    val cameraController = remember { CameraController(context) }

    val movement by sensorEngine.state.collectAsState()

    var isVibrating by remember { mutableStateOf(false) }
    var pattern by remember { mutableStateOf(VibrationPattern.PULSE) }
    var amplitude by remember { mutableFloatStateOf(255f) }
    var pulseDuration by remember { mutableFloatStateOf(150f) }
    var interval by remember { mutableFloatStateOf(100f) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var cameraMessage by remember { mutableStateOf("Camera not started") }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            previewView?.let {
                cameraController.startCamera(activity, it) { err -> cameraMessage = err }
                cameraMessage = "Camera ready"
            }
        } else {
            cameraMessage = "Camera permission denied"
        }
    }

    DisposableEffect(Unit) {
        sensorEngine.start()
        onDispose {
            vibrationEngine.stop()
            sensorEngine.stop()
            cameraController.release()
        }
    }

    fun startVibration() {
        vibrationEngine.startPattern(
            scope = scope,
            pattern = pattern,
            amplitude = amplitude.toInt().coerceIn(1, 255),
            pulseDurationMs = pulseDuration.toLong(),
            intervalMs = interval.toLong()
        )
        isVibrating = true
    }

    fun stopVibration() {
        vibrationEngine.stop()
        isVibrating = false
    }

    val statusText = when {
        isVibrating && movement.isMoving -> "Vibrating | Moving"
        isVibrating -> "Vibrating | Stationary"
        movement.isMoving -> "Moving"
        else -> "Stationary"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhite)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "SpinSnap",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = DarkText
        )
        Spacer(modifier = Modifier.height(12.dp))

        // Sensor Card
        Surface(
            color = CardGrey,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Orientation Z: %.1f°".format(movement.orientationZDeg), fontSize = 15.sp, color = DarkText)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Accumulated Spin: %.1f°".format(movement.accumulatedSpinDeg), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = DarkText)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Angular Speed: %.1f °/s".format(movement.angularSpeedZDegPerSec), fontSize = 15.sp, color = DarkText)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Linear Accel: %.2f m/s²".format(movement.linearAccel), fontSize = 15.sp, color = DarkText)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Status: $statusText", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = DarkText)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Vibrator: ${if (vibrationEngine.hasVibrator) "Yes" else "No"} | Amplitude: ${if (vibrationEngine.hasAmplitudeControl) "Yes" else "No"}",
                    fontSize = 13.sp,
                    color = DarkText
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Camera Card
        Surface(
            color = CardGrey,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Camera Preview", fontWeight = FontWeight.Bold, color = DarkText)
                Spacer(modifier = Modifier.height(8.dp))

                if (hasCameraPermission) {
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).also { pv ->
                                previewView = pv
                                cameraController.startCamera(activity, pv) { err ->
                                    cameraMessage = err
                                }
                                cameraMessage = "Camera ready"
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                    )
                } else {
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(containerColor = Amber),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Allow Camera Permission", color = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(cameraMessage, fontSize = 13.sp, color = DarkText)

                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            cameraController.capturePhoto(
                                onSaved = { uri -> cameraMessage = "Saved: $uri" },
                                onError = { err -> cameraMessage = err }
                            )
                        },
                        enabled = hasCameraPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = Amber),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Capture Photo", color = Color.White)
                    }

                    OutlinedButton(
                        onClick = {
                            previewView?.let { pv ->
                                cameraController.switchCamera(activity, pv) { err ->
                                    cameraMessage = err
                                }
                                cameraMessage = "Camera switched"
                            }
                        },
                        enabled = hasCameraPermission,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Switch Camera")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Vibration Controls Card
        Surface(
            color = CardGrey,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Vibration Pattern", fontWeight = FontWeight.Bold, color = DarkText)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        VibrationPattern.PULSE to "Pulse",
                        VibrationPattern.CONTINUOUS to "Cont",
                        VibrationPattern.ROTATE_LEFT to "Left",
                        VibrationPattern.ROTATE_RIGHT to "Right"
                    ).forEach { (p, label) ->
                        FilterChip(
                            selected = pattern == p,
                            onClick = { pattern = p },
                            label = { Text(label, fontSize = 12.sp) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text("Amplitude: ${amplitude.toInt()}", fontSize = 14.sp, color = DarkText)
                Slider(value = amplitude, onValueChange = { amplitude = it }, valueRange = 1f..255f)

                Text("Pulse Duration: ${pulseDuration.toInt()} ms", fontSize = 14.sp, color = DarkText)
                Slider(value = pulseDuration, onValueChange = { pulseDuration = it }, valueRange = 30f..500f)

                Text("Interval: ${interval.toInt()} ms", fontSize = 14.sp, color = DarkText)
                Slider(value = interval, onValueChange = { interval = it }, valueRange = 30f..500f)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { if (isVibrating) stopVibration() else startVibration() },
                colors = ButtonDefaults.buttonColors(containerColor = Amber),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = if (isVibrating) "STOP" else "START",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            OutlinedButton(
                onClick = { sensorEngine.resetSpin() },
                shape = RoundedCornerShape(50)
            ) {
                Text("Reset Spin")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = { stopVibration() },
            colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("EMERGENCY STOP", color = Color.White, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}
