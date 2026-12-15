package com.example.drishtijava

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import com.example.drishtijava.face.CameraBitmapUtils
import com.example.drishtijava.face.FaceRecognitionManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min
import kotlin.math.roundToInt

/** Immutable detection frame pushed from [DrishtiService] to UI observers. */
data class DetectionFrame(
    val detections: List<Detection> = emptyList(),
    val width: Int = 0,
    val height: Int = 0
)

/** Service-level scene analysis event stream. */
sealed interface SceneEvent {
    data object Capturing : SceneEvent
    data object Analyzing : SceneEvent
    data class Result(val message: String, val isError: Boolean) : SceneEvent
}

/** Snapshot of [DrishtiService] runtime state for Compose ViewModels. */
data class DrishtiServiceSnapshot(
    val statusMessage: String = "Starting camera…",
    val modelReady: Boolean = false,
    val roadMode: Boolean = false,
    val roadModeLoading: Boolean = false,
    val paused: Boolean = false,
    val roadAvailable: Boolean = false,
    val suspendedForSettings: Boolean = false,
    val cameraBound: Boolean = false,
    val hasFlash: Boolean = false,
    val torchOn: Boolean = false,
    val autoTorchEnabled: Boolean = true,
    val lightStatusText: String = "Camera closed",
    val fps: Float = 0f,
    val inferenceLatencyMs: Long = 0L,
    val performanceText: String = "0.0 FPS  |  0 ms",
    val batteryPercent: Int = 100,
    val thermalStatus: Int = PowerManager.THERMAL_STATUS_NONE
)

/** Foreground owner of the camera analysis and assistive alert pipeline. */
class DrishtiService : LifecycleService(), SensorEventListener {

    interface Listener {
        fun onServiceState(
            message: String,
            ready: Boolean,
            roadMode: Boolean,
            paused: Boolean,
            roadAvailable: Boolean
        )
        fun onPreviewAvailable(preview: Preview)
        fun onDetections(detections: List<Detection>, width: Int, height: Int)
        fun onPerformance(value: String)
        fun onLightStatus(value: String)
        fun onSceneResult(value: String, error: Boolean)
        fun onOfflineVoiceUnavailable(language: SpeechLanguage)
    }

    inner class LocalBinder : Binder() {
        fun getService(): DrishtiService = this@DrishtiService
    }

    private val binder: IBinder = LocalBinder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val cameraModelsReleaseRequested = AtomicBoolean(false)
    private val sceneFrameRequested = AtomicBoolean(false)
    private val sceneAnalysisInProgress = AtomicBoolean(false)
    private val runState = DrishtiServiceState()

    private val _serviceSnapshot = MutableStateFlow(DrishtiServiceSnapshot())
    val serviceSnapshot: StateFlow<DrishtiServiceSnapshot> = _serviceSnapshot.asStateFlow()

    private val _detectionFrame = MutableStateFlow(DetectionFrame())
    val detectionFrame: StateFlow<DetectionFrame> = _detectionFrame.asStateFlow()

    private val _previewFlow = MutableStateFlow<Preview?>(null)
    val previewFlow: StateFlow<Preview?> = _previewFlow.asStateFlow()

    private val _sceneEvents = MutableSharedFlow<SceneEvent>(extraBufferCapacity = 8)
    val sceneEvents: SharedFlow<SceneEvent> = _sceneEvents.asSharedFlow()

    private val _offlineVoiceEvents = MutableSharedFlow<SpeechLanguage>(extraBufferCapacity = 4)
    val offlineVoiceEvents: SharedFlow<SpeechLanguage> = _offlineVoiceEvents.asSharedFlow()

    @Volatile
    private var listener: Listener? = null

    private var cameraProvider: ProcessCameraProvider? = null
    private var boundCamera: Camera? = null
    private var cameraPreview: Preview? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var detector: YoloDetector? = null

    @Volatile
    private var potholeDetector: YoloDetector? = null

    @Volatile
    private var faceRecognitionManager: FaceRecognitionManager? = null

    @Volatile
    private var objectAlertSpeaker: ObjectAlertSpeaker? = null

    private var hapticAlertManager: HapticAlertManager? = null
    private var geminiSceneAnalyzer: GeminiSceneAnalyzer? = null

    @Volatile
    private var modelReady: Boolean = false

    @Volatile
    private var potholeModelAvailable: Boolean = false

    @Volatile
    private var roadModeLoading: Boolean = false

    @Volatile
    private var detectionPaused: Boolean = false

    @Volatile
    private var roadMode: Boolean = false

    @Volatile
    private var cameraBound: Boolean = false

    private var cameraHasFlash: Boolean = false

    @Volatile
    private var shuttingDown: Boolean = false

    private var suspendedForSettings: Boolean = false
    private var previewAttached: Boolean = false
    private var previewSurfaceProvider: Preview.SurfaceProvider? = null
    private var cameraStartPending: Boolean = false
    private var startupAnnounced: Boolean = false
    private var cameraUnavailable: Boolean = false
    private var displayRotation: Int = Surface.ROTATION_0
    private var lastFrameWidth: Int = 0
    private var lastFrameHeight: Int = 0
    private var previousFrameNs: Long = 0L
    private var previousPerformanceUpdateNs: Long = 0L
    private var smoothedFps: Float = 0f
    private var lastAnalyzedAtMs: Long = 0L

    @Volatile
    private var minimumFrameIntervalMs: Long = 0L

    private var retryDelayMs: Long = 1_000L
    private var cameraRetryJob: Job? = null

    @Volatile
    private var speechLanguage: SpeechLanguage = SpeechLanguage.ENGLISH

    @Volatile
    private var cameraBrightnessThreshold: Int = AppSettings.DEFAULT_CAMERA_DARKNESS_THRESHOLD

    @Volatile
    private var autoTorchEnabled: Boolean = false

    @Volatile
    private var torchOn: Boolean = false

    @Volatile
    private var manualTorchOverride: Boolean? = null

    private var torchControlFailed: Boolean = false
    private var awaitingPostPulseReading: Boolean = false
    private var lightSensorRegistered: Boolean = false
    private var darkSinceMs: Long = 0L
    private var lastLightStatusUpdateMs: Long = 0L
    private var lastAmbientLux: Float = Float.NaN
    private var lastRearLuminance: Float = Float.NaN
    private var torchPulseTimeoutJob: Job? = null
    private var postPulseDarknessCheckJob: Job? = null
    private var sensorManager: SensorManager? = null
    private var ambientLightSensor: Sensor? = null
    private var powerManager: PowerManager? = null
    private var thermalListener: PowerManager.OnThermalStatusChangedListener? = null
    private var batteryReceiver: BroadcastReceiver? = null
    private var receiverRegistered: Boolean = false

    @Volatile
    private var batteryPercent: Int = 100

    @Volatile
    private var thermalStatus: Int = PowerManager.THERMAL_STATUS_NONE

    private var lowPowerWarningSpoken: Boolean = false
    private var offlineVoicePromptSent: Boolean = false
    private var sceneCaptureTimeoutJob: Job? = null
    @Volatile
    private var lastSceneAnalysisFinishedAtMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        sensorManager = getSystemService(SENSOR_SERVICE) as? SensorManager
        ambientLightSensor = findRearLightSensor()
        powerManager = getSystemService(POWER_SERVICE) as? PowerManager
        registerPowerMonitors()
        val settings = readSettings()
        autoTorchEnabled = settings.autoTorch
        cameraBrightnessThreshold = settings.threshold
        speechLanguage = settings.language
        val haptics = HapticAlertManager(applicationContext)
        hapticAlertManager = haptics
        val speaker = ObjectAlertSpeaker(applicationContext, haptics)
        objectAlertSpeaker = speaker
        geminiSceneAnalyzer = GeminiSceneAnalyzer(applicationContext)
        faceRecognitionManager = FaceRecognitionManager(applicationContext, speaker)
        applySpeechLanguage()
        potholeModelAvailable = assetExists("pothole.tflite") && assetExists("pothole_labels.txt")
        syncSnapshot(statusMessage = currentStatus())
        analysisExecutor.execute { loadModels() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        runState.requestStart()
        startAsForeground()
        when (intent?.action) {
            ACTION_STOP -> {
                stopDetection(userInitiated = true)
                return START_NOT_STICKY
            }
            ACTION_SWITCH_MODE -> switchDetectionMode()
            "suspend" -> suspendForSettings()
            "resume" -> resumeFromSettings()
            else -> if (!cameraBound && !suspendedForSettings) startCameraWhenReady()
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // A foreground service outlives its activity. Explicitly stop detection when
        // the user removes Drishti's task from Recents.
        if (!shuttingDown) stopDetection(userInitiated = true)
        super.onTaskRemoved(rootIntent)
    }

    override fun onBind(intent: Intent): IBinder {
        super.onBind(intent)
        return binder
    }

    fun setListener(listener: Listener?) {
        this.listener = listener
        if (listener == null) return
        postState(currentStatus(), modelReady, roadMode, detectionPaused, potholeModelAvailable)
        cameraPreview?.let { preview -> post { listener.onPreviewAvailable(preview) } }
        post { listener.onLightStatus(lightStatusText()) }
    }

    fun attachPreview(surfaceProvider: Preview.SurfaceProvider?, rotation: Int) {
        displayRotation = rotation
        if (surfaceProvider == null) return
        previewSurfaceProvider = surfaceProvider
        previewAttached = true
        val preview = cameraPreview ?: return
        preview.targetRotation = rotation
        preview.setSurfaceProvider(ContextCompat.getMainExecutor(this), surfaceProvider)
    }

    fun detachPreview() {
        cameraPreview?.setSurfaceProvider(null)
        previewSurfaceProvider = null
        previewAttached = false
    }

    fun pauseDetection() {
        detectionPaused = !detectionPaused
        previousFrameNs = 0L
        smoothedFps = 0f
        if (detectionPaused) {
            faceRecognitionManager?.resetAppearances()
            unregisterLightSensor()
            if (manualTorchOverride != true) {
                requestTorchState(false)
            }
            _detectionFrame.value = DetectionFrame(emptyList(), lastFrameWidth, lastFrameHeight)
            syncSnapshot(
                fps = 0f,
                inferenceLatencyMs = 0L,
                performanceText = "0.0 FPS  |  0 ms",
                lightStatusText = lightStatusText()
            )
            listener?.let { current ->
                post { current.onDetections(emptyList(), lastFrameWidth, lastFrameHeight) }
                post { current.onPerformance("0.0 FPS  |  0 ms") }
                post { current.onLightStatus(lightStatusText()) }
            }
        } else {
            registerLightSensorIfReady()
            val lightText = lightStatusText()
            syncSnapshot(lightStatusText = lightText)
            listener?.let { current -> post { current.onLightStatus(lightText) } }
        }
        postState(
            if (detectionPaused) "Detection paused. Camera preview is still on." else currentStatus(),
            modelReady,
            roadMode,
            detectionPaused,
            potholeModelAvailable
        )
        updateNotification()
    }

    fun switchDetectionMode() {
        if (!modelReady || roadModeLoading || shuttingDown) return
        if (!roadMode && !potholeModelAvailable) {
            postState(
                "Pothole model is unavailable. Object mode is still working.",
                ready = true,
                road = false,
                paused = detectionPaused,
                roadAvailable = false
            )
            return
        }
        roadMode = !roadMode
        previousFrameNs = 0L
        smoothedFps = 0f
        objectAlertSpeaker?.resetDetections()
        faceRecognitionManager?.resetAppearances()
        _detectionFrame.value = DetectionFrame(emptyList(), lastFrameWidth, lastFrameHeight)
        listener?.let { current ->
            post { current.onDetections(emptyList(), lastFrameWidth, lastFrameHeight) }
        }
        if (roadMode && potholeDetector == null) {
            roadModeLoading = true
            postState(
                "Loading pothole detector. This may take a moment.",
                ready = true,
                road = true,
                paused = detectionPaused,
                roadAvailable = potholeModelAvailable
            )
            analysisExecutor.execute {
                try {
                    val loaded = YoloDetector(applicationContext, "pothole.tflite", "pothole_labels.txt")
                    if (shuttingDown) {
                        loaded.close()
                        return@execute
                    }
                    potholeDetector = loaded
                    roadModeLoading = false
                    hapticAlertManager?.play(HapticPattern.MODE_ROAD)
                    postState(currentStatus(), ready = true, road = true, paused = detectionPaused, roadAvailable = true)
                    updateNotification()
                } catch (e: Exception) {
                    handlePotholeLoadError(e)
                } catch (e: LinkageError) {
                    handlePotholeLoadError(e)
                } catch (e: OutOfMemoryError) {
                    handlePotholeLoadError(e)
                }
            }
            return
        }
        hapticAlertManager?.play(if (roadMode) HapticPattern.MODE_ROAD else HapticPattern.MODE_OBJECT)
        postState(currentStatus(), modelReady, roadMode, detectionPaused, potholeModelAvailable)
        updateNotification()
    }

    private fun handlePotholeLoadError(error: Throwable) {
        Log.e(TAG, "Could not load pothole detector", error)
        potholeModelAvailable = false
        roadMode = false
        roadModeLoading = false
        postState(
            "Pothole model could not load. Object mode is still available.",
            ready = true,
            road = false,
            paused = detectionPaused,
            roadAvailable = false
        )
        updateNotification()
    }

    fun toggleTorch() {
        if (!cameraBound || !cameraHasFlash || torchControlFailed) return
        val next = !torchOn
        manualTorchOverride = next
        cancelTorchPulseTimeout()
        cancelPostPulseDarknessCheck()
        applyTorchState(next, fromManualToggle = true)
    }

    fun suspendForSettings() {
        suspendedForSettings = true
        detachPreview()
        unbindCamera()
        postState(
            "Detection paused while Settings is open.",
            modelReady,
            roadMode,
            detectionPaused,
            potholeModelAvailable
        )
        updateNotification()
    }

    fun resumeFromSettings() {
        suspendedForSettings = false
        applySettings()
        faceRecognitionManager?.apply {
            refreshProfiles()
            resetAppearances()
        }
        if (!shuttingDown) startCameraWhenReady()
    }

    fun requestSceneAnalysis() {
        if (geminiSceneAnalyzer == null) {
            sceneResult("Scene analysis is unavailable right now.", error = true)
            return
        }
        if (!cameraBound || imageAnalysis == null) {
            sceneResult("The camera preview is not ready. Try again when the preview is visible.", error = true)
            return
        }
        if (!sceneAnalysisInProgress.compareAndSet(false, true)) {
            sceneResult("Scene analysis is already in progress. Please wait.", error = true)
            return
        }
        val nowMs = SystemClock.elapsedRealtime()
        val lastFinishedAt = lastSceneAnalysisFinishedAtMs
        if (lastFinishedAt > 0L && nowMs - lastFinishedAt < SCENE_ANALYSIS_COOLDOWN_MS) {
            sceneAnalysisInProgress.set(false)
            sceneResult("Please wait a moment before asking Gemini again.", error = true)
            return
        }
        hapticAlertManager?.play(HapticPattern.GEMINI_STARTED)
        _sceneEvents.tryEmit(SceneEvent.Capturing)
        sceneResult("Capturing one camera image for Gemini…", error = false)
        sceneFrameRequested.set(true)
        sceneCaptureTimeoutJob?.cancel()
        sceneCaptureTimeoutJob = scope.launch {
            delay(5_000L)
            if (!sceneFrameRequested.compareAndSet(true, false)) return@launch
            sceneAnalysisInProgress.set(false)
            sceneResult("Could not capture a camera image. Please try again.", error = true)
        }
    }

    fun applySettings() {
        val settings = readSettings()
        autoTorchEnabled = settings.autoTorch
        cameraBrightnessThreshold = settings.threshold
        if (settings.language != speechLanguage) {
            speechLanguage = settings.language
            offlineVoicePromptSent = false
        }
        hapticAlertManager?.reloadPreferences()
        objectAlertSpeaker?.let { speaker ->
            speaker.setEnabled(settings.voiceAlerts)
            speaker.resetHapticAnnouncements()
            applySpeechLanguage()
        }
        if (!autoTorchEnabled) {
            cancelTorchPulseTimeout()
            cancelPostPulseDarknessCheck()
            if (manualTorchOverride != true) {
                requestTorchState(false)
            }
            unregisterLightSensor()
        } else {
            if (manualTorchOverride == false) manualTorchOverride = null
            registerLightSensorIfReady()
        }
        val lightText = lightStatusText()
        syncSnapshot(lightStatusText = lightText)
        listener?.let { current -> post { current.onLightStatus(lightText) } }
        updateNotification()
    }

    fun speakNotificationPermissionInfo() {
        objectAlertSpeaker?.speakOperationalStatus(
            localize("Notifications are off. Detection continues, but the status notification may be hidden."),
            requiredNotice = true
        )
    }

    private fun applySpeechLanguage() {
        val speaker = objectAlertSpeaker ?: return
        speaker.setSpeechLanguage(speechLanguage) { ready ->
            if (!ready && speaker.isEnabled() && !offlineVoicePromptSent) {
                offlineVoicePromptSent = true
                _offlineVoiceEvents.tryEmit(speechLanguage)
                listener?.let { current -> post { current.onOfflineVoiceUnavailable(speechLanguage) } }
            }
            if (ready) maybeSpeakBackgroundPrompt(speaker)
        }
    }

    private fun maybeSpeakBackgroundPrompt(speaker: ObjectAlertSpeaker) {
        val prefs = getSharedPreferences(AppSettings.PREFERENCES, MODE_PRIVATE)
        if (prefs.getBoolean(AppSettings.BACKGROUND_PROMPT_SHOWN, false)) return
        prefs.edit().putBoolean(AppSettings.BACKGROUND_PROMPT_SHOWN, true).apply()
        speaker.speakOperationalStatus(
            localize("Some phones may stop background detection. Allow Drishti to run without battery restrictions for more reliable alerts."),
            requiredNotice = true
        )
    }

    private fun loadModels() {
        try {
            if (!assetExists("yolo26n.tflite")) throw IOException("Object model is missing.")
            val loaded = YoloDetector(applicationContext)
            if (shuttingDown) {
                loaded.close()
                return
            }
            detector = loaded
            modelReady = true
            faceRecognitionManager?.refreshProfiles()
            scope.launch {
                if (shuttingDown) return@launch
                postState(currentStatus(), true, roadMode, detectionPaused, potholeModelAvailable)
                startCameraWhenReady()
            }
        } catch (e: Exception) {
            handleObjectModelError(e)
        } catch (e: LinkageError) {
            handleObjectModelError(e)
        } catch (e: OutOfMemoryError) {
            handleObjectModelError(e)
        }
    }

    private fun handleObjectModelError(error: Throwable) {
        Log.e(TAG, "Could not load object detector", error)
        runState.markError()
        postState("Model error: ${error.message}", false, roadMode, detectionPaused, false)
    }

    private fun startCameraWhenReady() {
        if (shuttingDown || suspendedForSettings || !modelReady || cameraBound || cameraStartPending ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        cameraStartPending = true
        cameraRetryJob?.cancel()
        cameraRetryJob = null
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            if (shuttingDown || suspendedForSettings || cameraBound) {
                cameraStartPending = false
                return@addListener
            }
            try {
                val provider = future.get()
                cameraProvider = provider
                val preview = Preview.Builder().build().apply {
                    targetRotation = displayRotation
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .setTargetRotation(displayRotation)
                    .build().apply {
                        setAnalyzer(analysisExecutor) { image -> analyze(image) }
                    }
                val camera = provider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
                cameraPreview = preview
                imageAnalysis = analysis
                boundCamera = camera
                cameraBound = true
                cameraStartPending = false
                runState.markRunning()
                retryDelayMs = 1_000L
                _previewFlow.value = preview
                camera.cameraInfo.cameraState.observe(this) { state ->
                    if (state?.error != null && !shuttingDown) {
                        reportCameraProblem("Camera unavailable. Trying to reconnect.")
                        scheduleCameraRetry()
                    }
                }
                if (previewAttached && previewSurfaceProvider != null) {
                    preview.setSurfaceProvider(ContextCompat.getMainExecutor(this), previewSurfaceProvider)
                }
                if (previewAttached) {
                    listener?.let { current -> post { current.onPreviewAvailable(preview) } }
                }
                cameraHasFlash = camera.cameraInfo.hasFlashUnit()
                torchControlFailed = false
                torchOn = false
                manualTorchOverride = null
                lastAmbientLux = Float.NaN
                lastRearLuminance = Float.NaN
                registerLightSensorIfReady()
                if (cameraUnavailable) {
                    cameraUnavailable = false
                    objectAlertSpeaker?.speakOperationalStatus(localize("Camera restored."), requiredNotice = true)
                } else if (!startupAnnounced) {
                    startupAnnounced = true
                    objectAlertSpeaker?.speakOperationalStatus(localize("Drishti started."), requiredNotice = true)
                    hapticAlertManager?.play(HapticPattern.MODE_OBJECT)
                }
                postState(currentStatus(), true, roadMode, detectionPaused, potholeModelAvailable)
                val lightText = lightStatusText()
                syncSnapshot(lightStatusText = lightText)
                listener?.let { current -> post { current.onLightStatus(lightText) } }
            } catch (e: Exception) {
                handleCameraBindFailure(e)
            } catch (e: LinkageError) {
                handleCameraBindFailure(e)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun handleCameraBindFailure(error: Throwable) {
        Log.e(TAG, "Camera binding failed", error)
        unbindCamera()
        runState.markError()
        reportCameraProblem("Camera unavailable. Trying to reconnect.")
        scheduleCameraRetry()
    }

    private fun scheduleCameraRetry() {
        if (shuttingDown || suspendedForSettings || cameraRetryJob?.isActive == true) return
        val delayMs = retryDelayMs
        retryDelayMs = min(30_000L, retryDelayMs * 2L)
        cameraRetryJob = scope.launch {
            delay(delayMs)
            cameraRetryJob = null
            unbindCamera()
            runState.requestStart()
            startCameraWhenReady()
        }
    }

    private fun reportCameraProblem(message: String) {
        cameraUnavailable = true
        runState.markError()
        postState(message, modelReady, roadMode, detectionPaused, potholeModelAvailable)
        objectAlertSpeaker?.speakOperationalStatus(localize(message), requiredNotice = true)
    }

    private fun analyze(image: ImageProxy) {
        val started = System.nanoTime()
        try {
            if (shuttingDown) return
            // Capture a requested scene frame before local inference so Gemini's
            // image preparation and network request can overlap with detection.
            captureSceneFrameIfRequested(image)
            evaluateRearLightFromFrame(image)
            val nowMs = SystemClock.elapsedRealtime()
            if (minimumFrameIntervalMs > 0 && nowMs - lastAnalyzedAtMs < minimumFrameIntervalMs) {
                return
            }
            lastAnalyzedAtMs = nowMs
            val frameRoadMode = roadMode
            val activeDetector = if (frameRoadMode) potholeDetector else detector
            val rotation = image.imageInfo.rotationDegrees
            val width = if (rotation == 90 || rotation == 270) image.height else image.width
            val height = if (rotation == 90 || rotation == 270) image.width else image.height
            lastFrameWidth = width
            lastFrameHeight = height
            if (activeDetector == null || detectionPaused || activePowerStop()) {
                return
            }
            val plane = image.planes[0]
            val pixels = plane.buffer
            pixels.rewind()
            val detections = activeDetector.detect(
                pixels,
                plane.rowStride,
                plane.pixelStride,
                image.width,
                image.height,
                rotation
            )
            if (frameRoadMode != roadMode || detectionPaused) {
                return
            }
            val elapsedNs = System.nanoTime() - started
            val nowNs = System.nanoTime()
            if (previousFrameNs != 0L) {
                val instant = 1_000_000_000f / (nowNs - previousFrameNs)
                smoothedFps = if (smoothedFps == 0f) instant else smoothedFps * 0.85f + instant * 0.15f
            }
            previousFrameNs = nowNs

            val snapshot = detections.toList()
            _detectionFrame.value = DetectionFrame(snapshot, width, height)

            val current = listener
            if (current != null) {
                post { current.onDetections(snapshot, width, height) }
            }
            val nowElapsed = SystemClock.elapsedRealtime()
            if (nowElapsed - previousPerformanceUpdateNs >= 250L) {
                previousPerformanceUpdateNs = nowElapsed
                val latencyMs = TimeUnit.NANOSECONDS.toMillis(elapsedNs)
                val metrics = String.format(Locale.US, "%.1f FPS  |  %d ms", smoothedFps, latencyMs)
                syncSnapshot(
                    fps = smoothedFps,
                    inferenceLatencyMs = latencyMs,
                    performanceText = metrics
                )
                if (current != null) {
                    post { current.onPerformance(metrics) }
                }
            }

            val faceManager = faceRecognitionManager
            val speaker = objectAlertSpeaker
            val faceAlertsActive = !frameRoadMode && faceManager != null && speaker != null &&
                (speaker.isEnabled() || hapticAlertManager?.isEnabled == true) &&
                faceManager.hasProfiles()
            if (faceAlertsActive) {
                val people = ArrayList<Detection>()
                val otherObjects = ArrayList<Detection>()
                for (item in detections) {
                    if ("person".equals(item.label, ignoreCase = true)) people.add(item)
                    else otherObjects.add(item)
                }
                faceManager.onPersonDetections(people, width)
                if (faceManager.hasRecentPersonTrack() && faceManager.isReady() &&
                    faceManager.canAcceptSampledFrame()
                ) {
                    val frame = CameraBitmapUtils.fromRgba(image, CameraBitmapUtils.FACE_FRAME_MAX_DIMENSION)
                    faceManager.onSampledFrame(frame, width)
                }
                speaker.onDetections(otherObjects, width, height)
            } else {
                speaker?.onDetections(detections, width, height)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Frame inference failed", e)
        } catch (e: LinkageError) {
            Log.e(TAG, "Frame inference failed", e)
        } finally {
            image.close()
        }
    }

    private fun captureSceneFrameIfRequested(image: ImageProxy) {
        if (!sceneFrameRequested.compareAndSet(true, false)) return
        sceneCaptureTimeoutJob?.cancel()
        sceneCaptureTimeoutJob = null
        _sceneEvents.tryEmit(SceneEvent.Analyzing)
        sceneResult("Analyzing the scene with Gemini…", error = false)
        objectAlertSpeaker?.takeIf { it.isEnabled() }?.speakOperationalStatus(
            localize("Analyzing the scene.")
        )
        val analyzer = geminiSceneAnalyzer
        if (analyzer == null) {
            sceneAnalysisInProgress.set(false)
            sceneResult("Scene analysis is unavailable right now.", error = true)
            return
        }
        analyzer.analyze(image, speechLanguage) { result ->
            lastSceneAnalysisFinishedAtMs = SystemClock.elapsedRealtime()
            sceneAnalysisInProgress.set(false)
            when (result) {
                is SceneAnalysisResult.Success -> {
                    hapticAlertManager?.play(HapticPattern.GEMINI_DONE)
                    objectAlertSpeaker?.takeIf { it.isEnabled() }?.speakSceneSummary(result.description)
                    sceneResult(result.description, error = false)
                }
                is SceneAnalysisResult.Failure -> {
                    sceneResult(result.message, error = true)
                }
            }
        }
    }

    private fun sceneResult(message: String, error: Boolean) {
        if (error) {
            hapticAlertManager?.play(HapticPattern.GEMINI_ERROR)
            objectAlertSpeaker?.takeIf { it.isEnabled() }?.speakSceneSummary(message)
        }
        _sceneEvents.tryEmit(SceneEvent.Result(message, error))
        listener?.let { current -> post { current.onSceneResult(message, error) } }
    }

    private fun activePowerStop(): Boolean =
        batteryPercent <= 5 || thermalStatus >= PowerManager.THERMAL_STATUS_SEVERE

    private fun registerPowerMonitors() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                if (level >= 0 && scale > 0) {
                    batteryPercent = (level * 100f / scale).roundToInt()
                }
                updatePowerPolicy()
            }
        }
        batteryReceiver = receiver
        val sticky = registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        receiverRegistered = true
        if (sticky != null) receiver.onReceive(this, sticky)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            powerManager?.let { pm ->
                thermalStatus = pm.currentThermalStatus
                val listener = PowerManager.OnThermalStatusChangedListener { status ->
                    thermalStatus = status
                    updatePowerPolicy()
                }
                thermalListener = listener
                pm.addThermalStatusListener(ContextCompat.getMainExecutor(this), listener)
            }
        }
    }

    private fun updatePowerPolicy() {
        val warning = batteryPercent < 15 || thermalStatus >= PowerManager.THERMAL_STATUS_MODERATE
        minimumFrameIntervalMs = if (warning) 500L else 0L
        if (warning && !lowPowerWarningSpoken) {
            lowPowerWarningSpoken = true
            objectAlertSpeaker?.speakOperationalStatus(
                localize("Low battery or high temperature. Detection speed reduced."),
                requiredNotice = true
            )
        }
        if (!warning) lowPowerWarningSpoken = false
        syncSnapshot()
        if (activePowerStop()) stopDetection(userInitiated = false)
    }

    private fun stopDetection(userInitiated: Boolean) {
        if (shuttingDown) return
        shuttingDown = true
        runState.requestStop()
        objectAlertSpeaker?.speakOperationalStatus(
            localize(if (userInitiated) "Drishti stopped." else "Detection stopped for device safety."),
            requiredNotice = true
        )
        hapticAlertManager?.play(HapticPattern.MODE_OBJECT)
        postState(
            if (userInitiated) "Detection stopped. Reopen Drishti to resume."
            else "Detection stopped for device safety.",
            ready = false,
            road = roadMode,
            paused = true,
            roadAvailable = potholeModelAvailable
        )
        releaseCameraAndModels()
        scope.launch {
            delay(1_800L)
            objectAlertSpeaker?.close()
            hapticAlertManager?.close()
            runState.markStopped()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Drishti detection",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows when camera detection is active"
            setSound(null, null)
            enableVibration(false)
        }
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun startAsForeground() {
        val notification = buildNotification()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        )
    }

    private fun buildNotification(): Notification {
        val open = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val openPending = PendingIntent.getActivity(
            this,
            100,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = serviceAction(ACTION_STOP, 101)
        val mode = serviceAction(ACTION_SWITCH_MODE, 102)
        val language = speechLanguage
        val title = when (language) {
            SpeechLanguage.HINDI -> "दृष्टि आपके रास्ते पर नज़र रख रहा है"
            SpeechLanguage.MARATHI -> "दृष्टी तुमच्या मार्गावर लक्ष ठेवत आहे"
            SpeechLanguage.ENGLISH -> "Drishti is watching your path"
        }
        val text = when (language) {
            SpeechLanguage.HINDI -> when {
                suspendedForSettings -> "सेटिंग्ज में रुका हुआ"
                detectionPaused -> "पहचान रुकी हुई है"
                roadMode -> "सड़क मोड · गड्ढा पहचान चालू"
                else -> "वस्तु पहचान चालू"
            }
            SpeechLanguage.MARATHI -> when {
                suspendedForSettings -> "सेटिंग्जमध्ये थांबवले"
                detectionPaused -> "ओळख थांबवली आहे"
                roadMode -> "रस्ता मोड · खड्डा ओळख सुरू"
                else -> "वस्तू ओळख सुरू"
            }
            SpeechLanguage.ENGLISH -> when {
                suspendedForSettings -> "Paused while Settings is open"
                detectionPaused -> "Detection paused"
                roadMode -> "Road mode · pothole detection active"
                else -> "Object detection active"
            }
        }
        val stopLabel = when (language) {
            SpeechLanguage.HINDI -> "रोकें"
            SpeechLanguage.MARATHI -> "थांबवा"
            SpeechLanguage.ENGLISH -> "Stop"
        }
        val switchLabel = when (language) {
            SpeechLanguage.HINDI -> "मोड बदलें"
            SpeechLanguage.MARATHI -> "मोड बदला"
            SpeechLanguage.ENGLISH -> "Switch mode"
        }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openPending)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, switchLabel, mode)
            .addAction(0, stopLabel, stop)
            .build()
    }

    private fun serviceAction(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, DrishtiService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun updateNotification() {
        getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun unbindCamera() {
        awaitingPostPulseReading = false
        cancelTorchPulseTimeout()
        cancelPostPulseDarknessCheck()
        unregisterLightSensor()
        manualTorchOverride = null
        requestTorchState(false)
        val provider = cameraProvider
        if (provider != null) {
            try {
                when {
                    cameraPreview != null && imageAnalysis != null ->
                        provider.unbind(cameraPreview, imageAnalysis)
                    cameraPreview != null -> provider.unbind(cameraPreview)
                    imageAnalysis != null -> provider.unbind(imageAnalysis)
                }
            } catch (e: RuntimeException) {
                Log.w(TAG, "Could not unbind camera use cases", e)
            }
        }
        cameraPreview = null
        imageAnalysis = null
        boundCamera = null
        cameraBound = false
        cameraStartPending = false
        cameraHasFlash = false
        torchOn = false
        _previewFlow.value = null
        syncSnapshot()
    }

    private fun registerLightSensorIfReady() {
        val sensor = ambientLightSensor ?: return
        val manager = sensorManager ?: return
        if (!autoTorchEnabled || detectionPaused || !cameraBound || boundCamera == null || !cameraHasFlash ||
            torchControlFailed || lightSensorRegistered
        ) {
            return
        }
        lightSensorRegistered = manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    private fun unregisterLightSensor() {
        if (lightSensorRegistered && ambientLightSensor != null) {
            sensorManager?.unregisterListener(this, ambientLightSensor)
        }
        lightSensorRegistered = false
        darkSinceMs = 0L
        cancelTorchPulseTimeout()
        cancelPostPulseDarknessCheck()
        awaitingPostPulseReading = false
        lastRearLuminance = Float.NaN
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.values.isEmpty() || !autoTorchEnabled || detectionPaused || !cameraBound ||
            !cameraHasFlash || torchControlFailed || torchOn ||
            manualTorchOverride == false || event.sensor.type != Sensor.TYPE_LIGHT
        ) {
            return
        }
        val lux = event.values[0]
        if (lux.isNaN() || lux.isInfinite() || lux < 0f) return
        lastAmbientLux = lux
        val now = SystemClock.elapsedRealtime()
        if (now - lastLightStatusUpdateMs >= 1_000L) {
            lastLightStatusUpdateMs = now
            val lightText = lightStatusText()
            syncSnapshot(lightStatusText = lightText)
            listener?.let { current -> post { current.onLightStatus(lightText) } }
        }
        if (awaitingPostPulseReading) {
            awaitingPostPulseReading = false
            darkSinceMs = 0L
            if (lux <= TORCH_DARKNESS_THRESHOLD) schedulePostPulseDarknessCheck()
            return
        }
        if (postPulseDarknessCheckJob?.isActive == true) return
        if (lux <= TORCH_DARKNESS_THRESHOLD) {
            if (darkSinceMs == 0L) darkSinceMs = now
            if (now - darkSinceMs >= TORCH_THRESHOLD_DWELL_MS) requestTorchState(true)
        } else {
            darkSinceMs = 0L
        }
    }

    private fun evaluateRearLightFromFrame(image: ImageProxy) {
        if (!autoTorchEnabled || detectionPaused || !cameraBound || !cameraHasFlash || torchControlFailed ||
            (ambientLightSensor != null && lightSensorRegistered) || torchOn ||
            manualTorchOverride == false
        ) {
            return
        }
        val plane = image.planes[0]
        val buffer = plane.buffer
        buffer.rewind()
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val width = image.width
        val height = image.height
        var total = 0L
        var samples = 0
        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val index = y * rowStride + x * pixelStride
                if (index + 2 < buffer.remaining()) {
                    val r = buffer.get(index).toInt() and 0xff
                    val g = buffer.get(index + 1).toInt() and 0xff
                    val b = buffer.get(index + 2).toInt() and 0xff
                    total += (299 * r + 587 * g + 114 * b) / 1000
                    samples++
                }
                x += 16
            }
            y += 16
        }
        if (samples == 0) return
        val luminance = total / samples.toFloat()
        lastRearLuminance = luminance
        val now = SystemClock.elapsedRealtime()
        if (now - lastLightStatusUpdateMs >= 1_000L) {
            lastLightStatusUpdateMs = now
            val lightText = lightStatusText()
            syncSnapshot(lightStatusText = lightText)
            listener?.let { current -> post { current.onLightStatus(lightText) } }
        }
        if (awaitingPostPulseReading) {
            awaitingPostPulseReading = false
            darkSinceMs = 0L
            if (luminance <= cameraBrightnessThreshold) schedulePostPulseDarknessCheck()
            return
        }
        if (postPulseDarknessCheckJob?.isActive == true) return
        if (luminance <= cameraBrightnessThreshold) {
            if (darkSinceMs == 0L) darkSinceMs = now
            if (now - darkSinceMs >= TORCH_THRESHOLD_DWELL_MS) {
                scope.launch { requestTorchState(true) }
            }
        } else {
            darkSinceMs = 0L
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun requestTorchState(enabled: Boolean) {
        applyTorchState(enabled, fromManualToggle = false)
    }

    private fun applyTorchState(enabled: Boolean, fromManualToggle: Boolean) {
        val camera = boundCamera
        if (!enabled) cancelTorchPulseTimeout()
        if (camera == null || !cameraHasFlash || torchOn == enabled ||
            (enabled && !fromManualToggle && (!autoTorchEnabled || detectionPaused || torchControlFailed)) ||
            (enabled && fromManualToggle && torchControlFailed)
        ) {
            return
        }
        torchOn = enabled
        darkSinceMs = 0L
        if (enabled && !fromManualToggle) {
            cancelPostPulseDarknessCheck()
            awaitingPostPulseReading = false
            lastAmbientLux = Float.NaN
            lastRearLuminance = Float.NaN
            scheduleTorchPulseTimeout()
        } else {
            lastAmbientLux = Float.NaN
            lastRearLuminance = Float.NaN
        }
        val request = camera.cameraControl.enableTorch(enabled)
        request.addListener({
            try {
                request.get()
            } catch (e: Exception) {
                Log.w(TAG, "Torch request failed", e)
                if (boundCamera === camera) {
                    torchOn = false
                    torchControlFailed = true
                    unregisterLightSensor()
                    syncSnapshot()
                }
            }
        }, ContextCompat.getMainExecutor(this))
        val lightText = lightStatusText()
        syncSnapshot(lightStatusText = lightText)
        listener?.let { current -> post { current.onLightStatus(lightText) } }
    }

    private fun scheduleTorchPulseTimeout() {
        cancelTorchPulseTimeout()
        torchPulseTimeoutJob = scope.launch {
            delay(TORCH_PULSE_DURATION_MS)
            torchPulseTimeoutJob = null
            if (!torchOn || !autoTorchEnabled || !cameraBound || !cameraHasFlash) return@launch
            if (manualTorchOverride == true) return@launch
            awaitingPostPulseReading = true
            requestTorchState(false)
        }
    }

    private fun cancelTorchPulseTimeout() {
        torchPulseTimeoutJob?.cancel()
        torchPulseTimeoutJob = null
    }

    private fun schedulePostPulseDarknessCheck() {
        cancelPostPulseDarknessCheck()
        postPulseDarknessCheckJob = scope.launch {
            delay(TORCH_POST_PULSE_RECHECK_MS)
            postPulseDarknessCheckJob = null
            val dark = if (ambientLightSensor != null && lightSensorRegistered) {
                !lastAmbientLux.isNaN() && lastAmbientLux <= TORCH_DARKNESS_THRESHOLD
            } else {
                !lastRearLuminance.isNaN() && lastRearLuminance <= cameraBrightnessThreshold
            }
            if (autoTorchEnabled && !detectionPaused && cameraBound && cameraHasFlash && !torchOn &&
                !torchControlFailed && manualTorchOverride != false && dark
            ) {
                requestTorchState(true)
            } else {
                darkSinceMs = 0L
            }
        }
    }

    private fun cancelPostPulseDarknessCheck() {
        postPulseDarknessCheckJob?.cancel()
        postPulseDarknessCheckJob = null
    }

    private fun lightStatusText(): String {
        if (!cameraBound || boundCamera == null) return "Camera closed"
        if (!cameraHasFlash) return "No camera flash"
        if (torchOn && manualTorchOverride == true) return "Torch on"
        if (!autoTorchEnabled) return "Auto torch off"
        if (detectionPaused) return "Auto torch paused"
        if (torchOn) return "Auto torch on (25s)"
        val sensor = ambientLightSensor
        if (sensor != null && lightSensorRegistered) {
            return if (lastAmbientLux.isNaN()) {
                "Light sensor ready"
            } else {
                String.format(
                    Locale.US,
                    "Light %.1f lux · Dark ≤%.1f",
                    lastAmbientLux,
                    TORCH_DARKNESS_THRESHOLD
                )
            }
        }
        return if (lastRearLuminance.isNaN()) {
            "Checking light…"
        } else {
            String.format(
                Locale.US,
                "Light %d / 255 · Dark ≤%d",
                lastRearLuminance.roundToInt(),
                cameraBrightnessThreshold
            )
        }
    }

    private fun findRearLightSensor(): Sensor? {
        val manager = sensorManager ?: return null
        val lightSensors = manager.getSensorList(Sensor.TYPE_LIGHT)
        for (pass in 0..1) {
            for (sensor in lightSensors) {
                if (sensor.isWakeUpSensor != (pass == 1)) continue
                val text = "${sensor.name} ${sensor.vendor} ${sensor.stringType}".lowercase(Locale.ROOT)
                if ("back" in text || "rear" in text) return sensor
            }
        }
        val defaultSensor = manager.getDefaultSensor(Sensor.TYPE_LIGHT)
        if (lightSensors.size == 2 && defaultSensor != null) {
            for (sensor in lightSensors) {
                if (sensor.id != defaultSensor.id) return sensor
            }
        }
        return null
    }

    private fun currentStatus(): String {
        if (roadModeLoading) return "Loading pothole detector…"
        if (!modelReady) return "Loading object detection model…"
        return if (roadMode) {
            "Road mode is on. Detecting potholes only."
        } else {
            "Object mode is on. Detecting the usual objects."
        }
    }

    private fun postState(
        value: String,
        ready: Boolean,
        road: Boolean,
        paused: Boolean,
        roadAvailable: Boolean
    ) {
        syncSnapshot(statusMessage = value)
        listener?.let { current ->
            post { current.onServiceState(value, ready, road, paused, roadAvailable) }
        }
    }

    private fun syncSnapshot(
        statusMessage: String = _serviceSnapshot.value.statusMessage,
        fps: Float = _serviceSnapshot.value.fps,
        inferenceLatencyMs: Long = _serviceSnapshot.value.inferenceLatencyMs,
        performanceText: String = _serviceSnapshot.value.performanceText,
        lightStatusText: String = _serviceSnapshot.value.lightStatusText
    ) {
        _serviceSnapshot.update {
            DrishtiServiceSnapshot(
                statusMessage = statusMessage,
                modelReady = modelReady,
                roadMode = roadMode,
                roadModeLoading = roadModeLoading,
                paused = detectionPaused,
                roadAvailable = potholeModelAvailable,
                suspendedForSettings = suspendedForSettings,
                cameraBound = cameraBound,
                hasFlash = cameraHasFlash,
                torchOn = torchOn,
                autoTorchEnabled = autoTorchEnabled,
                lightStatusText = lightStatusText,
                fps = fps,
                inferenceLatencyMs = inferenceLatencyMs,
                performanceText = performanceText,
                batteryPercent = batteryPercent,
                thermalStatus = thermalStatus
            )
        }
    }

    private fun post(runnable: () -> Unit) {
        scope.launch { runnable() }
    }

    private fun assetExists(name: String): Boolean = try {
        assets.open(name).use { true }
    } catch (_: IOException) {
        false
    }

    private fun readSettings(): SharedPreferencesSnapshot {
        val preferences = getSharedPreferences(AppSettings.PREFERENCES, MODE_PRIVATE)
        return SharedPreferencesSnapshot(
            autoTorch = preferences.getBoolean(AppSettings.AUTO_TORCH_ENABLED, true),
            threshold = preferences.getInt(
                AppSettings.CAMERA_DARKNESS_THRESHOLD,
                AppSettings.DEFAULT_CAMERA_DARKNESS_THRESHOLD
            ),
            voiceAlerts = preferences.getBoolean(AppSettings.VOICE_ALERTS_ENABLED, true),
            language = SpeechLanguage.fromPreference(
                preferences.getString(AppSettings.SPEECH_LANGUAGE, AppSettings.DEFAULT_SPEECH_LANGUAGE)
            )
        )
    }

    private fun localize(english: String): String {
        if (speechLanguage == SpeechLanguage.HINDI) {
            return when {
                english.startsWith("Drishti started") -> "दृष्टि शुरू हो गया।"
                english.startsWith("Drishti stopped") -> "दृष्टि बंद हो गया।"
                english.startsWith("Camera unavailable") -> "कैमरा उपलब्ध नहीं है। फिर से जोड़ने की कोशिश की जा रही है।"
                english.startsWith("Camera restored") -> "कैमरा फिर से शुरू हो गया।"
                english.startsWith("Low battery") -> "बैटरी कम है या फोन गर्म है। पहचान की गति कम की गई है।"
                english.startsWith("Battery critically") -> "बैटरी बहुत कम है या फोन बहुत गर्म है। पहचान रोक दी गई है।"
                english.startsWith("Detection stopped") -> "बैटरी बहुत कम है या फोन बहुत गर्म है। पहचान रोक दी गई है।"
                english.startsWith("Notifications are off") -> "सूचनाएं बंद हैं। पहचान जारी रहेगी, लेकिन स्थिति सूचना छिपी हो सकती है।"
                english.startsWith("Some phones") -> "कुछ फोन बैकग्राउंड में पहचान बंद कर सकते हैं। बेहतर अलर्ट के लिए Drishti को बैटरी प्रतिबंधों से छूट दें।"
                else -> english
            }
        }
        if (speechLanguage == SpeechLanguage.MARATHI) {
            return when {
                english.startsWith("Drishti started") -> "दृष्टी सुरू झाले."
                english.startsWith("Drishti stopped") -> "दृष्टी थांबवले."
                english.startsWith("Camera unavailable") -> "कॅमेरा उपलब्ध नाही. पुन्हा जोडण्याचा प्रयत्न सुरू आहे."
                english.startsWith("Camera restored") -> "कॅमेरा पुन्हा सुरू झाला."
                english.startsWith("Low battery") -> "बॅटरी कमी आहे किंवा फोन गरम आहे. ओळखीचा वेग कमी केला आहे."
                english.startsWith("Battery critically") -> "बॅटरी खूप कमी आहे किंवा फोन खूप गरम आहे. ओळख थांबवली आहे."
                english.startsWith("Detection stopped") -> "बॅटरी खूप कमी आहे किंवा फोन खूप गरम आहे. ओळख थांबवली आहे."
                english.startsWith("Notifications are off") -> "सूचना बंद आहेत. ओळख सुरू राहील, पण स्थिती सूचना लपलेली असू शकते."
                english.startsWith("Some phones") -> "काही फोन पार्श्वभूमीतील ओळख बंद करू शकतात. चांगल्या अलर्टसाठी Drishti ला बॅटरी निर्बंधांमधून सूट द्या."
                else -> english
            }
        }
        return english
    }

    private fun releaseCameraAndModels() {
        if (!cameraModelsReleaseRequested.compareAndSet(false, true)) return
        cameraRetryJob?.cancel()
        cameraRetryJob = null
        sceneCaptureTimeoutJob?.cancel()
        sceneCaptureTimeoutJob = null
        sceneFrameRequested.set(false)
        sceneAnalysisInProgress.set(false)
        cancelTorchPulseTimeout()
        cancelPostPulseDarknessCheck()
        unregisterLightSensor()
        requestTorchState(false)
        unbindCamera()
        // ImageAnalysis and model loading share this single-thread executor. Queue model
        // disposal there so a safety stop cannot close a TFLite delegate during inference.
        analysisExecutor.execute {
            faceRecognitionManager?.close()
            geminiSceneAnalyzer?.close()
            val objectDetector = detector
            detector = null
            objectDetector?.close()
            val roadDetector = potholeDetector
            potholeDetector = null
            roadDetector?.close()
        }
    }

    private fun cleanupCameraAndModels() {
        releaseCameraAndModels()
        objectAlertSpeaker?.close()
        hapticAlertManager?.close()
    }

    override fun onDestroy() {
        val unexpectedStop = !shuttingDown && modelReady
        shuttingDown = true
        cleanupCameraAndModels()
        runState.markStopped()
        if (receiverRegistered && batteryReceiver != null) {
            try {
                unregisterReceiver(batteryReceiver)
            } catch (_: IllegalArgumentException) {
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && thermalListener != null) {
            powerManager?.removeThermalStatusListener(thermalListener!!)
        }
        // releaseCameraAndModels() queues native model disposal on this executor;
        // orderly shutdown lets that cleanup run after any in-flight analysis.
        analysisExecutor.shutdown()
        scope.cancel()
        if (unexpectedStop) showReopenNotification()
        super.onDestroy()
    }

    private fun showReopenNotification() {
        val open = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(
            this,
            103,
            open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setContentTitle("Detection stopped")
            .setContentText("Reopen Drishti to resume camera detection.")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID + 1, notification)
    }

    private data class SharedPreferencesSnapshot(
        val autoTorch: Boolean,
        val threshold: Int,
        val voiceAlerts: Boolean,
        val language: SpeechLanguage
    )

    companion object {
        private const val TAG = "DrishtiService"
        private const val CHANNEL_ID = "drishti_detection"
        private const val NOTIFICATION_ID = 42
        private const val ACTION_STOP = "com.example.drishtijava.action.STOP"
        private const val ACTION_SWITCH_MODE = "com.example.drishtijava.action.SWITCH_MODE"
        private const val TORCH_DARKNESS_THRESHOLD = 0.5f
        private const val TORCH_THRESHOLD_DWELL_MS = 1_000L
        private const val TORCH_PULSE_DURATION_MS = 25_000L
        private const val TORCH_POST_PULSE_RECHECK_MS = 1_000L
        private const val SCENE_ANALYSIS_COOLDOWN_MS = 3_000L
    }
}
