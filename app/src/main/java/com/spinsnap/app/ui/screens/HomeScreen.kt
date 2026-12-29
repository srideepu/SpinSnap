package com.spinsnap.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spinsnap.app.SpinSnapContainer
import com.spinsnap.app.capture.ShootingMode
import com.spinsnap.app.settings.AppSettings
import com.spinsnap.app.ui.theme.Amber
import com.spinsnap.app.ui.theme.CardGrey
import com.spinsnap.app.ui.theme.DarkText
import com.spinsnap.app.ui.theme.OffWhite
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    container: SpinSnapContainer,
    onStartCapture: (ShootingMode) -> Unit,
    onOpenResults: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val settings by container.settingsRepository.settings.collectAsState(initial = AppSettings())
    val scope = rememberCoroutineScope()
    var selectedMode by remember { mutableStateOf(ShootingMode.AUTO_ROTATE) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhite)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "SpinSnap",
            fontSize = 38.sp,
            fontWeight = FontWeight.Bold,
            color = DarkText
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Automated rotation photography",
            fontSize = 15.sp,
            color = DarkText.copy(alpha = 0.7f),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        Surface(
            color = CardGrey,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Shooting Mode", fontWeight = FontWeight.Bold, color = DarkText)
                Spacer(modifier = Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeChip("Photo", selectedMode == ShootingMode.PHOTO) { selectedMode = ShootingMode.PHOTO }
                    ModeChip("Video", selectedMode == ShootingMode.VIDEO) { selectedMode = ShootingMode.VIDEO }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeChip("Auto Rotate", selectedMode == ShootingMode.AUTO_ROTATE) { selectedMode = ShootingMode.AUTO_ROTATE }
                    ModeChip("Guided", selectedMode == ShootingMode.GUIDED) { selectedMode = ShootingMode.GUIDED }
                }
                Spacer(modifier = Modifier.height(8.dp))
                ModeChip("360° Panorama", selectedMode == ShootingMode.PANORAMA_360) { selectedMode = ShootingMode.PANORAMA_360 }

                Spacer(modifier = Modifier.height(14.dp))
                Text("Camera Selection", fontWeight = FontWeight.Bold, color = DarkText)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeChip("Rear Camera", settings.cameraLens == "back") {
                        container.cameraController.setFrontCamera(false)
                        scope.launch { container.settingsRepository.updateCameraLens("back") }
                    }
                    ModeChip("Front Camera", settings.cameraLens == "front") {
                        container.cameraController.setFrontCamera(true)
                        scope.launch { container.settingsRepository.updateCameraLens("front") }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(30.dp))

        Button(
            onClick = {
                container.cameraController.setFrontCamera(settings.cameraLens == "front")
                container.captureController.setMode(selectedMode)
                onStartCapture(selectedMode)
            },
            modifier = Modifier.size(160.dp),
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = Amber)
        ) {
            Text(
                text = "START",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Selected: ${selectedMode.label}",
            fontSize = 14.sp,
            color = DarkText
        )

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onOpenResults,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(50)
            ) {
                Text("Results")
            }
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(50)
            ) {
                Text("Settings")
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Vibrator: ${if (container.vibrationEngine.hasVibrator) "Yes" else "No"} | Amplitude control: ${if (container.vibrationEngine.hasAmplitudeControl) "Yes" else "No"}",
            fontSize = 12.sp,
            color = DarkText.copy(alpha = 0.7f),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ModeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 13.sp) }
    )
}
