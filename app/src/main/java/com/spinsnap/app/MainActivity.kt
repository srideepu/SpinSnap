package com.spinsnap.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.spinsnap.app.sensor.SensorEngine
import com.spinsnap.app.vibration.VibrationEngine
import com.spinsnap.app.vibration.VibrationPattern
import kotlinx.coroutines.launch

private val Amber = Color(0xFFFF9F1C)
private val OffWhite = Color(0xFFFAFAFA)
private val CardGrey = Color(0xFFF0F0F0)
private val DarkText = Color(0xFF1A1A1A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SpinSnapTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = OffWhite
                ) {
                    SpinSnapHome()
                }
            }
        }
    }
}

@Composable
fun SpinSnapTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Amber,
            background = OffWhite,
            surface = Color.White
        ),
        content = content
    )
}

@Composable
fun SpinSnapHome() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val vibrationEngine = remember { VibrationEngine(context) }
    val sensorEngine = remember { SensorEngine(context) }

    val sensorState by sensorEngine.state.collectAsState()
    var isRunning by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            isRunning = true
            sensorEngine.resetRotation()
            vibrationEngine.startPattern(
                scope = scope,
                pattern = VibrationPattern.PULSE,
                amplitude = 255,
                pulseDurationMs = 120,
                intervalMs = 100
            )
        }
    }

    DisposableEffect(Unit) {
        sensorEngine.start()
        onDispose {
            vibrationEngine.stop()
            sensorEngine.stop()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhite)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "SpinSnap",
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            color = DarkText
        )

        Spacer(modifier = Modifier.height(24.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = CardGrey),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Rotation Z: ${"%.1f".format(sensorState.rotationDegreesZ)}°", color = DarkText)
                Text("Angular Speed: ${"%.1f".format(sensorState.angularSpeedDegPerSec)} °/s", color = DarkText)
                Text("Linear Accel: ${"%.2f".format(sensorState.linearAcceleration)} m/s²", color = DarkText)
                Text(
                    text = if (sensorState.isStationary) "Status: Stationary" else "Status: Moving",
                    color = DarkText,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Vibrator: ${if (vibrationEngine.hasVibrator) "Yes" else "No"} | " +
                            "Amplitude control: ${if (vibrationEngine.hasAmplitudeControl) "Yes" else "No"}",
                    color = DarkText
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(
                onClick = {
                    if (!isRunning) {
                        val granted = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.VIBRATE
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            isRunning = true
                            sensorEngine.resetRotation()
                            vibrationEngine.startPattern(
                                scope = scope,
                                pattern = VibrationPattern.PULSE,
                                amplitude = 255,
                                pulseDurationMs = 120,
                                intervalMs = 100
                            )
                        } else {
                            permissionLauncher.launch(Manifest.permission.VIBRATE)
                        }
                    } else {
                        isRunning = false
                        vibrationEngine.stop()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRunning) Color(0xFFD32F2F) else Amber
                ),
                shape = RoundedCornerShape(24.dp)
            ) {
                Text(
                    text = if (isRunning) "STOP" else "START",
                    fontSize = 20.sp,
                    color = Color.White
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (!vibrationEngine.hasVibrator) {
            Text(
                text = "This device has no vibrator",
                color = Color.Red
            )
        } else if (!vibrationEngine.hasAmplitudeControl) {
            Text(
                text = "Amplitude control not supported on this device; using default intensity.",
                color = Color.Gray,
                fontSize = 12.sp
            )
        }
    }
}
