package com.example.drishtijava.ui.camera

import android.os.PowerManager
import androidx.compose.runtime.Immutable
import com.example.drishtijava.SpeechLanguage

sealed interface GeminiSheetState {
    data object Hidden : GeminiSheetState
    data class Loading(val message: String) : GeminiSheetState
    data class Result(val message: String, val isError: Boolean) : GeminiSheetState
}

@Immutable
data class CameraUiState(
    val statusMessage: String = "",
    val modelReady: Boolean = false,
    val roadMode: Boolean = false,
    val roadModeLoading: Boolean = false,
    val detectionPaused: Boolean = false,
    val roadAvailable: Boolean = false,
    val cameraBound: Boolean = false,
    val hasFlash: Boolean = false,
    val torchOn: Boolean = false,
    val autoTorchEnabled: Boolean = true,
    val lightStatusText: String = "",
    val fps: Float = 0f,
    val inferenceLatencyMs: Long = 0L,
    val performanceText: String = "0.0 FPS  |  0 ms",
    val batteryPercent: Int = 100,
    val thermalStatus: Int = PowerManager.THERMAL_STATUS_NONE,
    val previewStreaming: Boolean = false,
    val startupComplete: Boolean = false,
    val startupFailed: Boolean = false,
    val cameraPermissionGranted: Boolean = false,
    val showNotificationPermissionDialog: Boolean = false,
    val missingOfflineVoiceLanguage: SpeechLanguage? = null,
    val pocketTouchLockEnabled: Boolean = true,
    val pocketTouchLocked: Boolean = false,
    val setupInstructionsSeenThisLaunch: Boolean = false,
    val showSetupInstructions: Boolean = false,
    val geminiSheetState: GeminiSheetState = GeminiSheetState.Hidden
)
