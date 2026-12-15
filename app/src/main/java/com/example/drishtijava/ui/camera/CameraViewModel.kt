package com.example.drishtijava.ui.camera

import android.app.Application
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.camera.core.Preview
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.drishtijava.AppSettings
import com.example.drishtijava.DetectionFrame
import com.example.drishtijava.DrishtiService
import com.example.drishtijava.R
import com.example.drishtijava.SceneEvent
import com.example.drishtijava.SpeechLanguage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CameraViewModel(application: Application) : AndroidViewModel(application), SensorEventListener {

    private val prefs = application.getSharedPreferences(AppSettings.PREFERENCES, Context.MODE_PRIVATE)
    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private val _detectionFrame = MutableStateFlow(DetectionFrame())
    val detectionFrame: StateFlow<DetectionFrame> = _detectionFrame.asStateFlow()

    private val _previewFlow = MutableStateFlow<Preview?>(null)
    val previewFlow: StateFlow<Preview?> = _previewFlow.asStateFlow()

    private var boundService: DrishtiService? = null
    private var serviceJobs: Job? = null
    private var sensorManager: SensorManager? = null
    private var proximitySensor: Sensor? = null
    private var pocketDebounceJob: Job? = null
    private var pendingVoiceLanguage: String? = null
    private var surfaceProvider: Preview.SurfaceProvider? = null
    private var displayRotation: Int = android.view.Surface.ROTATION_0
    private var notificationPromptChecked = false

    fun attachService(service: DrishtiService) {
        if (boundService === service) return
        boundService = service
        serviceJobs?.cancel()
        surfaceProvider?.let { provider ->
            service.attachPreview(provider, displayRotation)
        }
        serviceJobs = viewModelScope.launch {
            launch {
                service.serviceSnapshot.collect { snapshot ->
                    _uiState.update { state ->
                        val isModelError = snapshot.statusMessage.startsWith("Model error:")
                        val failed = when {
                            isModelError -> true
                            snapshot.modelReady -> false
                            else -> state.startupFailed
                        }
                        val startupDone = when {
                            !snapshot.modelReady && isModelError -> false
                            !state.startupComplete && snapshot.modelReady && state.previewStreaming -> true
                            else -> state.startupComplete
                        }
                        state.copy(
                            statusMessage = snapshot.statusMessage,
                            modelReady = snapshot.modelReady,
                            roadMode = snapshot.roadMode,
                            roadModeLoading = snapshot.roadModeLoading,
                            detectionPaused = snapshot.paused,
                            roadAvailable = snapshot.roadAvailable,
                            cameraBound = snapshot.cameraBound,
                            hasFlash = snapshot.hasFlash,
                            torchOn = snapshot.torchOn,
                            autoTorchEnabled = snapshot.autoTorchEnabled,
                            lightStatusText = snapshot.lightStatusText,
                            fps = snapshot.fps,
                            inferenceLatencyMs = snapshot.inferenceLatencyMs,
                            performanceText = snapshot.performanceText,
                            batteryPercent = snapshot.batteryPercent,
                            thermalStatus = snapshot.thermalStatus,
                            startupFailed = failed,
                            startupComplete = startupDone
                        )
                    }
                }
            }
            launch {
                service.detectionFrame.collect { frame ->
                    _detectionFrame.value = frame
                    if (!_uiState.value.startupComplete && _uiState.value.modelReady && !_uiState.value.startupFailed) {
                        _uiState.update { it.copy(startupComplete = true) }
                    }
                }
            }
            launch {
                service.previewFlow.collect { preview ->
                    _previewFlow.value = preview
                    if (preview != null) {
                        surfaceProvider?.let { provider ->
                            service.attachPreview(provider, displayRotation)
                        }
                    }
                }
            }
            launch {
                service.sceneEvents.collect { event ->
                    when (event) {
                        SceneEvent.Capturing,
                        SceneEvent.Analyzing -> {
                            val app = getApplication<Application>()
                            val msg = if (event == SceneEvent.Capturing) {
                                app.getString(R.string.gemini_capturing_status)
                            } else {
                                app.getString(R.string.gemini_analyzing_status)
                            }
                            _uiState.update { it.copy(geminiSheetState = GeminiSheetState.Loading(msg)) }
                        }
                        is SceneEvent.Result -> {
                            val nextSheet = if (!event.isError &&
                                event.message.startsWith("Analyzing") ||
                                event.message.startsWith("Capturing")
                            ) {
                                GeminiSheetState.Loading(event.message)
                            } else {
                                GeminiSheetState.Result(event.message, event.isError)
                            }
                            _uiState.update { it.copy(geminiSheetState = nextSheet) }
                        }
                    }
                }
            }
            launch {
                service.offlineVoiceEvents.collect { language ->
                    onOfflineVoiceUnavailable(language)
                }
            }
        }
    }

    fun detachService() {
        boundService?.detachPreview()
        serviceJobs?.cancel()
        serviceJobs = null
        boundService = null
    }

    fun attachPreviewSurface(provider: Preview.SurfaceProvider?, rotation: Int) {
        surfaceProvider = provider
        displayRotation = rotation
        if (provider != null) {
            boundService?.attachPreview(provider, rotation)
        } else {
            boundService?.detachPreview()
        }
    }

    fun onPreviewStreamingChanged(streaming: Boolean) {
        _uiState.update { state ->
            val startupDone = state.startupComplete || (state.modelReady && streaming)
            state.copy(previewStreaming = streaming, startupComplete = startupDone)
        }
    }

    fun onCameraPermissionResult(granted: Boolean) {
        _uiState.update {
            it.copy(
                cameraPermissionGranted = granted,
                startupFailed = !granted
            )
        }
    }

    fun onServiceStartFailed() {
        _uiState.update { it.copy(startupFailed = true) }
    }

    fun checkNotificationPermissionPrompt(hasNotificationPermission: Boolean) {
        if (notificationPromptChecked || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            hasNotificationPermission
        ) {
            return
        }
        notificationPromptChecked = true
        if (prefs.getBoolean(AppSettings.NOTIFICATION_PERMISSION_PROMPTED, false)) return
        boundService?.speakNotificationPermissionInfo()
        _uiState.update { it.copy(showNotificationPermissionDialog = true) }
    }

    fun dismissNotificationPermissionDialog(markPrompted: Boolean) {
        if (markPrompted) {
            prefs.edit().putBoolean(AppSettings.NOTIFICATION_PERMISSION_PROMPTED, true).apply()
        }
        _uiState.update { it.copy(showNotificationPermissionDialog = false) }
    }

    fun onNotificationPermissionResult(granted: Boolean) {
        prefs.edit().putBoolean(AppSettings.NOTIFICATION_PERMISSION_PROMPTED, true).apply()
        _uiState.update { it.copy(showNotificationPermissionDialog = false) }
        if (!granted) {
            boundService?.speakNotificationPermissionInfo()
        }
    }

    fun selectObjectsMode() {
        if (_uiState.value.roadMode) boundService?.switchDetectionMode()
    }

    fun selectRoadMode() {
        if (!_uiState.value.roadMode) boundService?.switchDetectionMode()
    }

    fun togglePauseDetection() {
        boundService?.pauseDetection()
    }

    fun toggleTorch() {
        boundService?.toggleTorch()
    }

    fun requestSceneAnalysis() {
        val service = boundService
        if (service != null) {
            service.requestSceneAnalysis()
        } else {
            _uiState.update {
                it.copy(
                    geminiSheetState = GeminiSheetState.Result(
                        message = getApplication<Application>().getString(R.string.camera_service_starting),
                        isError = true
                    )
                )
            }
        }
    }

    fun dismissGeminiSheet() {
        _uiState.update { it.copy(geminiSheetState = GeminiSheetState.Hidden) }
    }

    fun openSetupInstructions() {
        _uiState.update {
            it.copy(setupInstructionsSeenThisLaunch = true, showSetupInstructions = true)
        }
    }

    fun dismissSetupInstructions() {
        _uiState.update { it.copy(showSetupInstructions = false) }
    }

    fun suspendForSettings() {
        boundService?.suspendForSettings()
    }

    fun resumeFromSettings() {
        boundService?.resumeFromSettings()
    }

    fun dismissOfflineVoiceDialog() {
        pendingVoiceLanguage = null
        _uiState.update { it.copy(missingOfflineVoiceLanguage = null) }
    }

    private fun onOfflineVoiceUnavailable(language: SpeechLanguage) {
        if (language.preferenceValue == pendingVoiceLanguage) return
        pendingVoiceLanguage = language.preferenceValue
        _uiState.update { it.copy(missingOfflineVoiceLanguage = language) }
    }

    fun registerPocketSensor() {
        val enabled = prefs.getBoolean(
            AppSettings.POCKET_TOUCH_LOCK_ENABLED,
            AppSettings.DEFAULT_POCKET_TOUCH_LOCK_ENABLED
        )
        val manager = getApplication<Application>().getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_PROXIMITY)
        sensorManager = manager
        proximitySensor = sensor
        _uiState.update { it.copy(pocketTouchLockEnabled = enabled) }
        if (!enabled || sensor == null) {
            setPocketTouchLocked(false)
            return
        }
        manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    fun unregisterPocketSensor() {
        pocketDebounceJob?.cancel()
        pocketDebounceJob = null
        sensorManager?.unregisterListener(this)
        sensorManager = null
        proximitySensor = null
        setPocketTouchLocked(false)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val sensor = proximitySensor ?: return
        if (!_uiState.value.pocketTouchLockEnabled || event.sensor != sensor || event.values.isEmpty()) {
            return
        }
        val covered = event.values[0] < sensor.maximumRange
        if (covered == _uiState.value.pocketTouchLocked && pocketDebounceJob == null) return
        pocketDebounceJob?.cancel()
        pocketDebounceJob = viewModelScope.launch {
            delay(POCKET_STATE_DEBOUNCE_MS)
            pocketDebounceJob = null
            setPocketTouchLocked(covered)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun setPocketTouchLocked(locked: Boolean) {
        if (_uiState.value.pocketTouchLocked == locked) return
        _uiState.update { state ->
            state.copy(
                pocketTouchLocked = locked,
                showSetupInstructions = if (locked) false else state.showSetupInstructions
            )
        }
    }

    override fun onCleared() {
        unregisterPocketSensor()
        detachService()
        super.onCleared()
    }

    companion object {
        private const val POCKET_STATE_DEBOUNCE_MS = 250L
    }
}
