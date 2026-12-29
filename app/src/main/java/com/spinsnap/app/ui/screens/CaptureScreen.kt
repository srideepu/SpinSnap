package com.spinsnap.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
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
import com.spinsnap.app.SpinSnapContainer
import com.spinsnap.app.capture.ShootingMode
import com.spinsnap.app.ui.theme.Amber
import com.spinsnap.app.ui.theme.CardGrey
import com.spinsnap.app.ui.theme.DangerRed
import com.spinsnap.app.ui.theme.DarkText
import com.spinsnap.app.ui.theme.OffWhite
import com.spinsnap.app.vibration.VibrationPattern
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun CaptureScreen(
    container: SpinSnapContainer,
    autoStart: Boolean = true,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val scope = rememberCoroutineScope()

    val sensorState by container.sensorEngine.state.collectAsState()
    val movementState by container.movementController.sessionState.collectAsState()
    val captureState by container.captureController.state.collectAsState()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasAudioPermission = granted }

    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var cameraMessage by remember { mutableStateOf("Camera not started") }
    var cameraReady by remember { mutableStateOf(false) }
    var hasAutoStarted by remember { mutableStateOf(false) }

    var pattern by remember { mutableStateOf(VibrationPattern.PULSE) }
    var amplitude by remember { mutableFloatStateOf(255f) }
    var pulseDuration by remember { mutableFloatStateOf(150f) }
    var interval by remember { mutableFloatStateOf(100f) }
    var sensitivity by remember { mutableFloatStateOf(1.0f) }
    var autoCaptureInterval by remember { mutableFloatStateOf(2000f) }

    LaunchedEffect(cameraReady, autoStart) {
        if (cameraReady && autoStart && !hasAutoStarted) {
            hasAutoStarted = true
            container.captureController.startMode(
                container.captureController.state.value.mode,
                container.movementController
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            if (captureState.isAutoCapturing ||
                captureState.isRecordingVideo ||
                movementState.isRunning
            ) {
                container.captureController.stopMode(container.movementController)
            }
            container.cameraController.unbindCamera()
        }
    }

    val spinProgress = abs(movementState.accumulatedSpinDeg) / 360f
    val clampedProgress = spinProgress.coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhite)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onBack, shape = RoundedCornerShape(50)) {
                Text("Home")
            }
            Text(
                text = captureState.mode.label,
                fontWeight = FontWeight.Bold,
                color = DarkText,
                fontSize = 18.sp
            )
            OutlinedButton(onClick = onOpenSettings, shape = RoundedCornerShape(50)) {
                Text("Settings")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            color = CardGrey,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (hasCameraPermission) {
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).also { pv ->
                                pv.scaleType = PreviewView.ScaleType.FIT_CENTER
                                previewView = pv
                                container.cameraController.startCamera(activity, pv) { err ->
                                    cameraMessage = err
                                }
                                cameraMessage = "Camera ready"
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    )
                    LaunchedEffect(previewView) {
                        delay(600)
                        cameraReady = true
                    }
                } else {
                    Button(
                        onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                        colors = ButtonDefaults.buttonColors(containerColor = Amber),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Allow Camera Permission", color = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(cameraMessage, fontSize = 12.sp, color = DarkText)

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { container.captureController.captureSinglePhoto() },
                        enabled = hasCameraPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = Amber),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Capture Photo", color = Color.White, fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            previewView?.let { pv ->
                                container.cameraController.switchCamera(activity, pv) { err ->
                                    cameraMessage = err
                                }
                                val nowFront = container.cameraController.isFrontCamera
                                scope.launch {
                                    container.settingsRepository.updateCameraLens(
                                        if (nowFront) "front" else "back"
                                    )
                                }
                                cameraMessage = "Camera switched"
                            }
                        },
                        enabled = hasCameraPermission && !captureState.isRecordingVideo,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Switch", fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            if (captureState.isRecordingVideo) {
                                container.captureController.stopVideoRecording()
                            } else {
                                container.captureController.startVideoRecording()
                            }
                        },
                        enabled = hasCameraPermission,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (captureState.isRecordingVideo) DangerRed else Amber
                        ),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (captureState.isRecordingVideo) "Stop Video" else "Record Video",
                            color = Color.White,
                            fontSize = 12.sp
                        )
                    }

                    if (!hasAudioPermission) {
                        OutlinedButton(
                            onClick = {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            shape = RoundedCornerShape(50)
                        ) {
                            Text("Allow Mic", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            color = CardGrey,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Movement Status", fontWeight = FontWeight.Bold, color = DarkText)
                Spacer(modifier = Modifier.height(6.dp))
                Text("Orientation Z: %.1f°".format(sensorState.orientationZDeg), fontSize = 14.sp, color = DarkText)
                Text("Accumulated Spin: %.1f°".format(movementState.accumulatedSpinDeg), fontSize = 14.sp, color = DarkText, fontWeight = FontWeight.SemiBold)
                Text(
                    "360° Progress: %.1f%% (%s)".format(
                        clampedProgress * 100f,
                        if (movementState.is360Reached) "360° reached" else "Not complete"
                    ),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkText
                )
                LinearProgressIndicator(
                    progress = { clampedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    color = Amber
                )
                Text("Angular Speed: %.1f °/s".format(sensorState.angularSpeedZDegPerSec), fontSize = 14.sp, color = DarkText)
                Text("Linear Accel: %.2f m/s²".format(sensorState.linearAccel), fontSize = 14.sp, color = DarkText)
                Text("Status: ${movementState.statusMessage}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = DarkText)

                if (movementState.movementFailureDetected) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Warning: Vibrating but phone is stationary. Hardware cannot guarantee movement on all surfaces.",
                        fontSize = 12.sp,
                        color = DangerRed
                    )
                }
                if (movementState.unexpectedMovementDetected) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Unexpected movement detected while idle.", fontSize = 12.sp, color = Amber)
                }
                if (captureState.isRecordingVideo) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("● Recording video...", fontSize = 13.sp, color = DangerRed, fontWeight = FontWeight.Bold)
                }
                if (captureState.isAutoCapturing) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("● Auto capture active (${captureState.capturedPhotoCount} photos)", fontSize = 13.sp, color = Amber, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Surface(
            color = CardGrey,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Vibration Controls", fontWeight = FontWeight.Bold, color = DarkText)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        VibrationPattern.PULSE to "Pulse",
                        VibrationPattern.CONTINUOUS to "Cont",
                        VibrationPattern.ROTATE_LEFT to "Left",
                        VibrationPattern.ROTATE_RIGHT to "Right"
                    ).forEach { (p, label) ->
                        FilterChip(
                            selected = pattern == p,
                            onClick = {
                                pattern = p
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

                Text("Interval: ${interval.toInt()} ms", fontSize = 14.sp, color = DarkText)
                Slider(
                    value = interval,
                    onValueChange = { interval = it },
                    onValueChangeFinished = {
                        container.movementController.updateConfig(intervalMs = interval.toLong())
                        scope.launch { container.settingsRepository.updateInterval(interval.toInt()) }
                    },
                    valueRange = 30f..500f
                )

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Auto Capture", fontWeight = FontWeight.Bold, color = DarkText)
                    Switch(
                        checked = captureState.isAutoCapturing,
                        onCheckedChange = { checked ->
                            if (checked) container.captureController.startAutoPhotoCapture()
                            else container.captureController.stopAutoPhotoCapture()
                        }
                    )
                }
                Text("Capture Interval: ${autoCaptureInterval.toInt()} ms", fontSize = 14.sp, color = DarkText)
                Slider(
                    value = autoCaptureInterval,
                    onValueChange = { autoCaptureInterval = it },
                    onValueChangeFinished = {
                        container.captureController.updateCaptureInterval(autoCaptureInterval.toLong())
                        scope.launch { container.settingsRepository.updateCaptureInterval(autoCaptureInterval.toInt()) }
                    },
                    valueRange = 500f..5000f
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (!movementState.isRunning) {
                Button(
                    onClick = { container.movementController.start() },
                    colors = ButtonDefaults.buttonColors(containerColor = Amber),
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Start Movement", color = Color.White)
                }
            } else if (!movementState.isPaused) {
                Button(
                    onClick = { container.movementController.pause() },
                    colors = ButtonDefaults.buttonColors(containerColor = Amber),
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Pause", color = Color.White)
                }
            } else {
                Button(
                    onClick = { container.movementController.resume() },
                    colors = ButtonDefaults.buttonColors(containerColor = Amber),
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Resume", color = Color.White)
                }
            }

            OutlinedButton(
                onClick = { container.movementController.stop() },
                shape = RoundedCornerShape(50)
            ) {
                Text("Stop")
            }

            OutlinedButton(
                onClick = { container.movementController.resetSpin() },
                shape = RoundedCornerShape(50)
            ) {
                Text("Reset Spin")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = { container.captureController.stopAll(container.movementController) },
            colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
            shape = RoundedCornerShape(50),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("EMERGENCY STOP", color = Color.White, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}
