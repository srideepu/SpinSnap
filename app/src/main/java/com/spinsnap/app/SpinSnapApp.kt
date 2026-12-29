package com.spinsnap.app

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.spinsnap.app.camera.CameraController
import com.spinsnap.app.capture.CaptureController
import com.spinsnap.app.capture.ShootingMode
import com.spinsnap.app.movement.MovementController
import com.spinsnap.app.sensor.SensorEngine
import com.spinsnap.app.settings.SettingsRepository
import com.spinsnap.app.storage.MediaRepository
import com.spinsnap.app.ui.screens.CaptureScreen
import com.spinsnap.app.ui.screens.HomeScreen
import com.spinsnap.app.ui.screens.ResultsScreen
import com.spinsnap.app.ui.screens.SettingsScreen
import com.spinsnap.app.vibration.VibrationEngine
import com.spinsnap.app.vibration.VibrationPattern
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

enum class AppScreen {
    HOME,
    CAPTURE,
    RESULTS,
    SETTINGS
}

class SpinSnapContainer(context: Context) {
    private val appContext = context.applicationContext

    val sensorEngine = SensorEngine(appContext)
    val vibrationEngine = VibrationEngine(appContext)
    val cameraController = CameraController(appContext)
    val settingsRepository = SettingsRepository(appContext)
    val mediaRepository = MediaRepository(appContext)

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val movementController = MovementController(
        appContext,
        sensorEngine,
        vibrationEngine,
        scope
    )

    val captureController = CaptureController(
        cameraController,
        scope
    )

    fun dispose() {
        captureController.release()
        captureController.stopAll(movementController)
        movementController.emergencyStop()
        sensorEngine.stop()
        cameraController.release()
        scope.cancel()
    }
}

private fun parsePattern(name: String): VibrationPattern {
    return try {
        VibrationPattern.valueOf(name)
    } catch (e: Exception) {
        VibrationPattern.PULSE
    }
}

@Composable
fun SpinSnapApp(container: SpinSnapContainer) {
    var screen by rememberSaveable { mutableStateOf(AppScreen.HOME) }
    var captureAutoStart by remember { mutableStateOf(true) }

    BackHandler(enabled = screen != AppScreen.HOME) {
        screen = AppScreen.HOME
    }

    LaunchedEffect(Unit) {
        container.sensorEngine.start()
        container.settingsRepository.settings.collectLatest { s ->
            container.movementController.updateConfig(
                pattern = parsePattern(s.vibrationPattern),
                amplitude = s.amplitude,
                pulseDurationMs = s.pulseDurationMs.toLong(),
                intervalMs = s.intervalMs.toLong(),
                sensitivity = s.movementSensitivity
            )
            container.captureController.updateCaptureInterval(s.captureIntervalMs.toLong())
            container.cameraController.setFrontCamera(s.cameraLens == "front")
        }
    }

    when (screen) {
        AppScreen.HOME -> HomeScreen(
            container = container,
            onStartCapture = { mode ->
                container.captureController.setMode(mode)
                captureAutoStart = true
                screen = AppScreen.CAPTURE
            },
            onOpenResults = { screen = AppScreen.RESULTS },
            onOpenSettings = { screen = AppScreen.SETTINGS }
        )

        AppScreen.CAPTURE -> CaptureScreen(
            container = container,
            autoStart = captureAutoStart,
            onBack = { screen = AppScreen.HOME },
            onOpenSettings = { screen = AppScreen.SETTINGS }
        )

        AppScreen.RESULTS -> ResultsScreen(
            container = container,
            onBack = { screen = AppScreen.HOME }
        )

        AppScreen.SETTINGS -> SettingsScreen(
            container = container,
            onBack = { screen = AppScreen.HOME }
        )
    }
}
