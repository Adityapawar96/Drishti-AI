package com.example.drishtijava.ui.face

import android.app.Application
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewModelScope
import com.example.drishtijava.R
import com.example.drishtijava.face.CameraBitmapUtils
import com.example.drishtijava.face.FaceAligner
import com.example.drishtijava.face.FaceEmbedder
import com.example.drishtijava.face.FaceMath
import com.example.drishtijava.face.FaceProfileStore
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs

@Immutable
data class FaceEnrollmentUiState(
    val personName: String = "",
    val modelReady: Boolean = false,
    val scanning: Boolean = false,
    val currentPose: Int = 0,
    val currentPoseSamples: Int = 0,
    val samplesPerPose: Int = 3,
    val statusText: String = "",
    val completed: Boolean = false
)

class FaceEnrollmentViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val profileStore = FaceProfileStore(appContext)
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val workerExecutor = Executors.newSingleThreadExecutor()
    private val workerDispatcher = workerExecutor.asCoroutineDispatcher()
    private val faceDetector: FaceDetector
    private val frameInFlight = AtomicBoolean(false)
    private val frameNumber = AtomicInteger()
    private val samples = Array(3) { ArrayList<FloatArray>() }

    private val _uiState = MutableStateFlow(
        FaceEnrollmentUiState(
            statusText = appContext.getString(R.string.preparing_face_recognition)
        )
    )
    val uiState: StateFlow<FaceEnrollmentUiState> = _uiState.asStateFlow()

    private var personName: String = ""
    private var embedder: FaceEmbedder? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var cameraPreview: Preview? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var currentPose: Int = 0
    private var lastSampleAtMs: Long = 0L

    @Volatile
    private var scanning: Boolean = false

    @Volatile
    private var closed: Boolean = false

    init {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .setMinFaceSize(0.08f)
            .build()
        faceDetector = FaceDetection.getClient(options)
    }

    fun initialize(rawName: String) {
        val cleanName = rawName.trim()
        if (personName == cleanName && (embedder != null || _uiState.value.modelReady)) return
        personName = cleanName
        _uiState.update { it.copy(personName = cleanName) }
        viewModelScope.launch(workerDispatcher) {
            try {
                if (embedder == null) {
                    embedder = FaceEmbedder(appContext)
                }
                if (closed) return@launch
                _uiState.update {
                    it.copy(
                        modelReady = true,
                        statusText = appContext.getString(R.string.face_model_ready, cleanName)
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Could not load face embedding model", e)
                _uiState.update {
                    it.copy(
                        modelReady = false,
                        statusText = appContext.getString(
                            R.string.face_model_start_failed,
                            e.message ?: ""
                        )
                    )
                }
            }
        }
    }

    fun onCameraPermissionDenied() {
        _uiState.update {
            it.copy(
                scanning = false,
                statusText = appContext.getString(R.string.enrollment_camera_permission_denied)
            )
        }
    }

    fun startFrontCamera(
        lifecycleOwner: LifecycleOwner,
        surfaceProvider: Preview.SurfaceProvider,
        displayRotation: Int
    ) {
        if (closed || scanning) return
        scanning = true
        _uiState.update {
            it.copy(scanning = true, statusText = poseInstructionText())
        }
        val future = ProcessCameraProvider.getInstance(appContext)
        future.addListener({
            if (closed) return@addListener
            try {
                val provider = future.get()
                cameraProvider = provider
                val preview = Preview.Builder().build().apply {
                    setSurfaceProvider(surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                    .setTargetRotation(displayRotation)
                    .build().apply {
                        setAnalyzer(cameraExecutor) { image -> analyze(image) }
                    }
                cameraPreview = preview
                imageAnalysis = analysis
                provider.unbindAll()
                provider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_FRONT_CAMERA,
                    preview,
                    analysis
                )
            } catch (e: Exception) {
                Log.e(TAG, "Could not open the front camera", e)
                scanning = false
                _uiState.update {
                    it.copy(
                        scanning = false,
                        statusText = appContext.getString(R.string.front_camera_open_failed)
                    )
                }
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    private fun analyze(image: ImageProxy) {
        try {
            if (!scanning || frameNumber.incrementAndGet() % 3 != 0 ||
                !frameInFlight.compareAndSet(false, true)
            ) {
                return
            }
            val frame = CameraBitmapUtils.fromRgba(image, CameraBitmapUtils.FACE_FRAME_MAX_DIMENSION)
            val input = BitmapFrame(frame.bitmap, frame.scaleX, frame.scaleY)
            faceDetector.process(InputImage.fromBitmap(input.bitmap, 0))
                .addOnSuccessListener { faces -> onFaces(input, faces) }
                .addOnFailureListener { error ->
                    Log.w(TAG, "Enrollment face detection failed", error)
                    releaseFrame(input.bitmap)
                    showStatus(appContext.getString(R.string.enrollment_face_detection_failed))
                }
        } catch (e: Exception) {
            Log.w(TAG, "Could not copy enrollment camera frame", e)
            frameInFlight.set(false)
        } finally {
            image.close()
        }
    }

    private fun onFaces(frame: BitmapFrame, faces: List<Face>) {
        if (closed || !scanning) {
            releaseFrame(frame.bitmap)
            return
        }
        if (faces.size != 1) {
            showStatus(
                appContext.getString(
                    if (faces.isEmpty()) R.string.move_center_camera
                    else R.string.one_person_enrollment
                )
            )
            releaseFrame(frame.bitmap)
            return
        }
        val face = faces[0]
        val bounds = face.boundingBox
        if (bounds.width() / frame.scaleX < 100f ||
            bounds.height() / frame.scaleY < 100f ||
            !hasAllLandmarks(face)
        ) {
            showStatus(appContext.getString(R.string.move_closer_light))
            releaseFrame(frame.bitmap)
            return
        }
        val yaw = face.headEulerAngleY
        val correctPose = when (currentPose) {
            0 -> abs(yaw) <= 10f
            1 -> yaw <= -12f
            else -> yaw >= 12f
        }
        if (!correctPose) {
            showStatus(poseInstructionText())
            releaseFrame(frame.bitmap)
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastSampleAtMs < SAMPLE_INTERVAL_MS) {
            releaseFrame(frame.bitmap)
            return
        }
        lastSampleAtMs = now
        val poseAtCapture = currentPose
        showStatus(
            appContext.getString(
                R.string.capture_sample_status,
                poseName(poseAtCapture),
                samples[poseAtCapture].size + 1,
                SAMPLES_PER_POSE
            )
        )
        viewModelScope.launch(workerDispatcher) {
            captureEmbedding(frame, face, poseAtCapture)
        }
    }

    private fun captureEmbedding(frame: BitmapFrame, face: Face, poseAtCapture: Int) {
        try {
            val activeEmbedder = embedder ?: return
            val aligned = FaceAligner.align(frame.bitmap, face)
            if (aligned == null) {
                showStatus(appContext.getString(R.string.face_landmarks_unclear))
                return
            }
            val embedding = try {
                activeEmbedder.embed(aligned)
            } finally {
                aligned.recycle()
            }
            if (embedding.isEmpty()) return
            samples[poseAtCapture].add(embedding)
            if (samples[poseAtCapture].size >= SAMPLES_PER_POSE) {
                if (poseAtCapture < 2) {
                    currentPose = poseAtCapture + 1
                    lastSampleAtMs = 0L
                    updatePoseState()
                } else {
                    saveCompletedProfile()
                }
            } else {
                updatePoseState()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not create enrollment embedding", e)
            showStatus(appContext.getString(R.string.capture_sample_failed))
        } finally {
            if (!frame.bitmap.isRecycled) frame.bitmap.recycle()
            frameInFlight.set(false)
        }
    }

    private fun saveCompletedProfile() {
        val poseAverages = ArrayList<FloatArray>()
        for (poseSamples in samples) {
            if (poseSamples.size < SAMPLES_PER_POSE) {
                showStatus(appContext.getString(R.string.pose_samples_needed))
                return
            }
            poseAverages.add(FaceMath.averageNormalized(poseSamples))
        }
        try {
            profileStore.save(personName, poseAverages)
            scanning = false
            _uiState.update { it.copy(scanning = false, completed = true) }
        } catch (e: Exception) {
            Log.w(TAG, "Could not save encrypted face profile", e)
            scanning = false
            _uiState.update {
                it.copy(
                    scanning = false,
                    statusText = e.message ?: appContext.getString(R.string.save_face_profile_failed)
                )
            }
        }
    }

    private fun updatePoseState() {
        if (closed || currentPose >= 3) return
        _uiState.update {
            it.copy(
                currentPose = currentPose,
                currentPoseSamples = samples[currentPose].size,
                statusText = poseInstructionText()
            )
        }
    }

    private fun poseInstructionText(): String {
        val count = samples[currentPose].size
        val cueId = when (currentPose) {
            0 -> R.string.look_straight_camera
            1 -> R.string.turn_head_left
            else -> R.string.turn_head_right
        }
        return appContext.getString(
            R.string.pose_sample_progress,
            appContext.getString(cueId),
            count,
            SAMPLES_PER_POSE
        )
    }

    private fun poseName(pose: Int): String = appContext.getString(
        when (pose) {
            0 -> R.string.pose_front
            1 -> R.string.pose_slight_left
            else -> R.string.pose_slight_right
        }
    )

    private fun showStatus(value: String) {
        _uiState.update { state ->
            if (state.statusText == value) state else state.copy(statusText = value)
        }
    }

    private fun releaseFrame(bitmap: Bitmap) {
        if (!bitmap.isRecycled) bitmap.recycle()
        frameInFlight.set(false)
    }

    fun releaseCamera() {
        scanning = false
        val provider = cameraProvider ?: return
        try {
            when {
                cameraPreview != null && imageAnalysis != null ->
                    provider.unbind(cameraPreview, imageAnalysis)
                cameraPreview != null -> provider.unbind(cameraPreview)
                imageAnalysis != null -> provider.unbind(imageAnalysis)
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not release enrollment camera use cases", e)
        }
        cameraPreview = null
        imageAnalysis = null
    }

    override fun onCleared() {
        closed = true
        releaseCamera()
        faceDetector.close()
        cameraExecutor.shutdownNow()
        try {
            workerExecutor.execute { embedder?.close() }
            workerExecutor.shutdown()
        } catch (_: Exception) {
        }
        super.onCleared()
    }

    private class BitmapFrame(
        val bitmap: Bitmap,
        val scaleX: Float,
        val scaleY: Float
    )

    companion object {
        private const val TAG = "FaceEnrollment"
        private const val SAMPLE_INTERVAL_MS = 650L
        private const val SAMPLES_PER_POSE = 3

        private fun hasAllLandmarks(face: Face): Boolean =
            face.getLandmark(FaceLandmark.LEFT_EYE) != null &&
                face.getLandmark(FaceLandmark.RIGHT_EYE) != null &&
                face.getLandmark(FaceLandmark.NOSE_BASE) != null &&
                face.getLandmark(FaceLandmark.MOUTH_LEFT) != null &&
                face.getLandmark(FaceLandmark.MOUTH_RIGHT) != null
    }
}
