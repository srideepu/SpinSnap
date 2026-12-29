package com.spinsnap.app.capture

import com.spinsnap.app.camera.CameraController
import com.spinsnap.app.movement.MovementController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class ShootingMode(val label: String) {
    PHOTO("Photo"),
    VIDEO("Video"),
    AUTO_ROTATE("Auto Rotate"),
    GUIDED("Guided"),
    PANORAMA_360("360° Panorama")
}

data class CaptureSessionState(
    val mode: ShootingMode = ShootingMode.PHOTO,
    val isAutoCapturing: Boolean = false,
    val isRecordingVideo: Boolean = false,
    val captureIntervalMs: Long = 2000L,
    val capturedPhotoCount: Int = 0,
    val lastPhotoUri: String? = null,
    val lastVideoUri: String? = null,
    val message: String = "Ready"
)

class CaptureController(
    private val cameraController: CameraController,
    private val scope: CoroutineScope
) {

    private val _state = MutableStateFlow(CaptureSessionState())
    val state: StateFlow<CaptureSessionState> = _state.asStateFlow()

    private var autoCaptureJob: Job? = null

    fun setMode(mode: ShootingMode) {
        _state.value = _state.value.copy(mode = mode, message = "Mode: ${mode.label}")
    }

    fun updateCaptureInterval(intervalMs: Long) {
        _state.value = _state.value.copy(
            captureIntervalMs = intervalMs.coerceIn(500L, 5000L)
        )
    }

    fun captureSinglePhoto() {
        val current = _state.value
        _state.value = current.copy(message = "Capturing photo...")

        cameraController.capturePhoto(
            onSaved = { uri ->
                val s = _state.value
                _state.value = s.copy(
                    capturedPhotoCount = s.capturedPhotoCount + 1,
                    lastPhotoUri = uri,
                    message = "Photo saved"
                )
            },
            onError = { error ->
                _state.value = _state.value.copy(message = "Photo error: $error")
            }
        )
    }

    fun startAutoPhotoCapture() {
        if (autoCaptureJob?.isActive == true) return

        _state.value = _state.value.copy(
            isAutoCapturing = true,
            message = "Auto capture started"
        )

        autoCaptureJob = scope.launch {
            while (_state.value.isAutoCapturing) {
                captureSinglePhoto()
                delay(_state.value.captureIntervalMs)
            }
        }
    }

    fun stopAutoPhotoCapture() {
        autoCaptureJob?.cancel()
        autoCaptureJob = null
        _state.value = _state.value.copy(
            isAutoCapturing = false,
            message = "Auto capture stopped"
        )
    }

    fun startVideoRecording() {
        if (_state.value.isRecordingVideo) return

        _state.value = _state.value.copy(
            isRecordingVideo = true,
            message = "Starting video recording..."
        )

        cameraController.startVideoRecording(
            onStarted = {
                _state.value = _state.value.copy(
                    isRecordingVideo = true,
                    message = "Recording video..."
                )
            },
            onSaved = { uri ->
                _state.value = _state.value.copy(
                    isRecordingVideo = false,
                    lastVideoUri = uri,
                    message = "Video saved"
                )
            },
            onError = { error ->
                _state.value = _state.value.copy(
                    isRecordingVideo = false,
                    message = "Video error: $error"
                )
            }
        )
    }

    fun stopVideoRecording() {
        if (!_state.value.isRecordingVideo) return
        cameraController.stopVideoRecording()
        _state.value = _state.value.copy(
            isRecordingVideo = false,
            message = "Video stopped"
        )
    }

    fun startMode(mode: ShootingMode, movementController: MovementController) {
        setMode(mode)
        when (mode) {
            ShootingMode.PHOTO -> {
                stopAutoPhotoCapture()
                captureSinglePhoto()
            }
            ShootingMode.VIDEO -> {
                stopAutoPhotoCapture()
                startVideoRecording()
            }
            ShootingMode.AUTO_ROTATE -> {
                movementController.resetSpin()
                startAutoPhotoCapture()
                movementController.start()
            }
            ShootingMode.PANORAMA_360 -> {
                movementController.resetSpin()
                startAutoPhotoCapture()
                movementController.start()
            }
            ShootingMode.GUIDED -> {
                stopAutoPhotoCapture()
                _state.value = _state.value.copy(
                    message = "Guided mode: control movement and capture manually"
                )
            }
        }
    }

    fun stopMode(movementController: MovementController) {
        stopAutoPhotoCapture()
        stopVideoRecording()
        movementController.stop()
        _state.value = _state.value.copy(message = "Session stopped")
    }

    fun stopAll(movementController: MovementController) {
        stopAutoPhotoCapture()
        if (_state.value.isRecordingVideo) {
            stopVideoRecording()
        }
        movementController.emergencyStop()
        _state.value = _state.value.copy(
            isAutoCapturing = false,
            isRecordingVideo = false,
            message = "Emergency stop"
        )
    }

    fun release() {
        autoCaptureJob?.cancel()
        autoCaptureJob = null
    }
}
