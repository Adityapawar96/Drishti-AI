package com.example.drishtijava.face

import android.content.Context
import android.graphics.Bitmap
import android.graphics.RectF
import android.os.SystemClock
import android.util.Log
import com.example.drishtijava.Detection
import com.example.drishtijava.ObjectAlertSpeaker
import com.example.drishtijava.SpeechLocalizer
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetector
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlin.math.min

/** Owns local face matching and person appearance alerts; YOLO remains the person detector. */
class FaceRecognitionManager(
    context: Context,
    private val speaker: ObjectAlertSpeaker
) : AutoCloseable {
    private val appContext = context.applicationContext
    private val profileStore = FaceProfileStore(appContext)
    private val faceDetector: FaceDetector
    private val workerExecutor = Executors.newSingleThreadExecutor()
    private val workerDispatcher = workerExecutor.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val tracker = PersonAppearanceTracker()
    private val peoplePeriodLock = Any()
    private val faceTaskInFlight = AtomicBoolean(false)
    private val closeStarted = AtomicBoolean(false)
    private val lastFaceSampleAtMs = AtomicLong()

    @Volatile
    private var profiles: List<FaceProfile> = emptyList()

    @Volatile
    private var profileCount: Int = 0

    @Volatile
    private var ready: Boolean = false

    @Volatile
    private var closed: Boolean = false

    @Volatile
    private var frameWidthForAlerts: Int = 0

    private var embedder: FaceEmbedder? = null
    private var peoplePeriodLastSeenAtMs: Long = 0L
    private var genericAlertScheduled: Boolean = false
    private var genericAlertAnnounced: Boolean = false
    private var genericFlushJob: Job? = null
    private var rearmGenericAlertJob: Job? = null

    init {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .enableTracking()
            .setMinFaceSize(0.06f)
            .build()
        faceDetector = FaceDetection.getClient(options)
    }

    fun hasProfiles(): Boolean = profileCount > 0

    fun isReady(): Boolean = ready

    fun hasRecentPersonTrack(): Boolean {
        if (closed || !hasProfiles()) return false
        val now = SystemClock.elapsedRealtime()
        return tracker.snapshot().any { !PersonAppearanceTracker.isRearmed(it.lastSeenAtMs, now) }
    }

    fun canAcceptSampledFrame(): Boolean =
        !closed && ready && !faceTaskInFlight.get() &&
            SystemClock.elapsedRealtime() - lastFaceSampleAtMs.get() >= MIN_FACE_SAMPLE_INTERVAL_MS

    fun refreshProfiles() {
        if (closed) return
        ready = false
        profileCount = 0
        profiles = emptyList()
        resetAppearances()
        scope.launch(workerDispatcher) {
            if (closed) return@launch
            try {
                val loaded = profileStore.load()
                if (closed) return@launch
                profiles = loaded.toList()
                profileCount = loaded.size
                if (loaded.isNotEmpty() && embedder == null) {
                    embedder = FaceEmbedder(appContext)
                }
                ready = loaded.isNotEmpty() && embedder != null
                tracker.clear()
                Log.i(TAG, "Loaded ${loaded.size} local face profiles")
            } catch (e: Exception) {
                ready = false
                profileCount = 0
                Log.e(TAG, "Face profiles or model could not be loaded", e)
            }
        }
    }

    fun resetAppearances() {
        tracker.clear()
        synchronized(peoplePeriodLock) {
            peoplePeriodLastSeenAtMs = 0L
            genericAlertScheduled = false
            genericAlertAnnounced = false
        }
        genericFlushJob?.cancel()
        genericFlushJob = null
        rearmGenericAlertJob?.cancel()
        rearmGenericAlertJob = null
        speaker.clearPendingPersonAlert()
    }

    /** Track YOLO person boxes on every analyzer result, without blocking the camera thread. */
    fun onPersonDetections(detections: List<Detection>, frameWidth: Int) {
        if (closed || !hasProfiles() || frameWidth <= 0) return
        val now = SystemClock.elapsedRealtime()
        val oldIds = HashSet<Long>()
        val current: List<PersonAppearanceTracker.PersonTrack>
        var peopleVisible = false
        synchronized(tracker) {
            for (track in tracker.snapshot()) oldIds.add(track.id)
            current = tracker.update(detections, now)
            for (track in current) {
                if (track.lastSeenAtMs == now && track.confidence >= MIN_GENERIC_PERSON_CONFIDENCE) {
                    peopleVisible = true
                }
            }
        }
        frameWidthForAlerts = frameWidth
        if (!peopleVisible) return

        val newTrack = current.any { it.lastSeenAtMs == now && it.id !in oldIds }
        var resetPeriod = false
        var startPeriod: Boolean
        var scheduleFlush = false
        synchronized(peoplePeriodLock) {
            startPeriod = peoplePeriodLastSeenAtMs == 0L ||
                PersonAppearanceTracker.isRearmed(peoplePeriodLastSeenAtMs, now)
            if (peoplePeriodLastSeenAtMs > 0L && startPeriod) {
                genericAlertAnnounced = false
                genericAlertScheduled = false
                resetPeriod = true
            }
            peoplePeriodLastSeenAtMs = now
            if ((newTrack || startPeriod) && !genericAlertAnnounced && !genericAlertScheduled) {
                genericAlertScheduled = true
                scheduleFlush = true
            }
        }
        scheduleRearmCheck(PersonAppearanceTracker.REARM_AFTER_ABSENT_MS)
        if (resetPeriod) {
            scope.launch {
                genericFlushJob?.cancel()
                genericFlushJob = null
            }
            speaker.clearPendingPersonAlert()
        }
        if (scheduleFlush) {
            scheduleGenericFlush(GENERIC_DELAY_MS)
        }
    }

    /** Takes ownership of the bitmap; busy frames are discarded instead of queued. */
    fun onSampledFrame(frame: CameraBitmapUtils.FrameBitmap?, originalFrameWidth: Int) {
        if (frame == null) return
        val bitmap = frame.bitmap
        val now = SystemClock.elapsedRealtime()
        val previousSampleAtMs = lastFaceSampleAtMs.get()
        if (closed || !ready || now - previousSampleAtMs < MIN_FACE_SAMPLE_INTERVAL_MS ||
            !lastFaceSampleAtMs.compareAndSet(previousSampleAtMs, now) ||
            !faceTaskInFlight.compareAndSet(false, true)
        ) {
            bitmap.recycle()
            return
        }
        try {
            val image = InputImage.fromBitmap(bitmap, 0)
            faceDetector.process(image)
                .addOnSuccessListener { faces ->
                    if (closed) {
                        recycleAndRelease(bitmap)
                        return@addOnSuccessListener
                    }
                    scope.launch(workerDispatcher) {
                        try {
                            if (!closed) {
                                analyzeFaces(bitmap, frame.scaleX, frame.scaleY, originalFrameWidth, faces)
                            }
                        } catch (e: Exception) {
                            Log.w(TAG, "Could not process a sampled face frame", e)
                        } finally {
                            recycleAndRelease(bitmap)
                        }
                    }
                }
                .addOnFailureListener { error ->
                    Log.w(TAG, "Face detection failed", error)
                    recycleAndRelease(bitmap)
                }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not submit a face frame", e)
            recycleAndRelease(bitmap)
        }
    }

    private fun recycleAndRelease(bitmap: Bitmap) {
        if (!bitmap.isRecycled) bitmap.recycle()
        faceTaskInFlight.set(false)
    }

    private fun analyzeFaces(
        bitmap: Bitmap,
        scaleX: Float,
        scaleY: Float,
        frameWidth: Int,
        faces: List<Face>
    ) {
        val currentEmbedder = embedder ?: return
        val namedAlerts = ArrayList<SpeechLocalizer.NamedPerson>()
        val processedTracks = HashSet<Long>()
        synchronized(tracker) {
            for (face in faces) {
                val bounds = face.boundingBox
                if (bounds.width() < MIN_FACE_PIXELS || bounds.height() < MIN_FACE_PIXELS) continue
                val sourceBox = RectF(
                    bounds.left / scaleX,
                    bounds.top / scaleY,
                    bounds.right / scaleX,
                    bounds.bottom / scaleY
                )
                val track = tracker.findForFace(sourceBox)
                if (track == null || track.nameAnnounced || !processedTracks.add(track.id)) continue
                val aligned = FaceAligner.align(bitmap, face) ?: continue
                val embedding = try {
                    currentEmbedder.embed(aligned)
                } finally {
                    aligned.recycle()
                }
                if (embedding.isEmpty()) continue

                val match = FaceMath.bestMatch(embedding, profiles, MATCH_THRESHOLD)
                val resolved = track.consensus.addSample(match.name)
                if (resolved != null && !track.nameAnnounced) {
                    track.nameAnnounced = true
                    track.resolvedName = resolved
                    namedAlerts.add(
                        SpeechLocalizer.NamedPerson(resolved, locationFor(track.box, frameWidth))
                    )
                }
            }
        }
        if (namedAlerts.isNotEmpty()) {
            speaker.speakKnownPersonAlerts(namedAlerts)
        }
    }

    private fun scheduleGenericFlush(delayMs: Long) {
        scope.launch {
            if (closed) return@launch
            genericFlushJob?.cancel()
            genericFlushJob = scope.launch {
                delay(max(1L, delayMs))
                synchronized(peoplePeriodLock) {
                    genericAlertScheduled = false
                }
                flushGenericAlerts()
            }
        }
    }

    private fun scheduleRearmCheck(delayMs: Long) {
        scope.launch {
            if (closed) return@launch
            rearmGenericAlertJob?.cancel()
            rearmGenericAlertJob = scope.launch {
                delay(max(1L, delayMs))
                rearmGenericAlertIfAbsent()
            }
        }
    }

    private fun flushGenericAlerts() {
        if (closed || !hasProfiles()) return
        val now = SystemClock.elapsedRealtime()
        val pending = ArrayList<PersonAppearanceTracker.PersonTrack>()
        var nextEligibleAtMs = Long.MAX_VALUE
        synchronized(tracker) {
            for (track in tracker.snapshot()) {
                if (track.nameAnnounced || track.genericAnnounced ||
                    track.confidence < MIN_GENERIC_PERSON_CONFIDENCE ||
                    now - track.lastSeenAtMs > CONTINUOUS_VISIBILITY_MS
                ) {
                    continue
                }
                val eligibleAtMs = track.firstSeenAtMs + GENERIC_DELAY_MS
                if (now >= eligibleAtMs) {
                    track.genericAnnounced = true
                    pending.add(track)
                } else {
                    nextEligibleAtMs = min(nextEligibleAtMs, eligibleAtMs)
                }
            }
        }
        if (pending.isEmpty()) {
            if (nextEligibleAtMs != Long.MAX_VALUE) {
                var shouldSchedule = false
                synchronized(peoplePeriodLock) {
                    if (!genericAlertAnnounced && !genericAlertScheduled) {
                        genericAlertScheduled = true
                        shouldSchedule = true
                    }
                }
                if (shouldSchedule) scheduleGenericFlush(max(1L, nextEligibleAtMs - now))
            }
            return
        }
        synchronized(peoplePeriodLock) {
            if (genericAlertAnnounced) return
            genericAlertAnnounced = true
        }
        if (pending.size == 1) {
            val possible = pending[0].confidence < POSSIBLE_PERSON_CONFIDENCE
            speaker.speakPersonAlert(1, possible, locationFor(pending[0].box, frameWidthForAlerts))
        } else {
            speaker.speakPersonAlert(pending.size, false, SpeechLocalizer.Location.VIEW)
        }
    }

    private fun rearmGenericAlertIfAbsent() {
        if (closed) return
        val now = SystemClock.elapsedRealtime()
        synchronized(peoplePeriodLock) {
            if (peoplePeriodLastSeenAtMs == 0L) return
            val absentFor = now - peoplePeriodLastSeenAtMs
            if (absentFor < PersonAppearanceTracker.REARM_AFTER_ABSENT_MS) {
                scheduleRearmCheck(PersonAppearanceTracker.REARM_AFTER_ABSENT_MS - absentFor)
                return
            }
            peoplePeriodLastSeenAtMs = 0L
            genericAlertScheduled = false
            genericAlertAnnounced = false
        }
        genericFlushJob?.cancel()
        genericFlushJob = null
        speaker.clearPendingPersonAlert()
    }

    override fun close() {
        if (!closeStarted.compareAndSet(false, true)) return
        closed = true
        faceDetector.close()
        scope.cancel()
        try {
            workerExecutor.execute {
                embedder?.close()
                embedder = null
            }
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            embedder = null
        }
        workerExecutor.shutdown()
        tracker.clear()
        speaker.clearPendingPersonAlert()
    }

    companion object {
        private const val TAG = "FaceRecognition"
        private const val MATCH_THRESHOLD = 0.68f
        private const val GENERIC_DELAY_MS = 2500L
        private const val CONTINUOUS_VISIBILITY_MS = 250L
        private const val MIN_FACE_PIXELS = 48
        private const val POSSIBLE_PERSON_CONFIDENCE = 0.40f
        private const val MIN_GENERIC_PERSON_CONFIDENCE = 0.20f
        private const val MIN_FACE_SAMPLE_INTERVAL_MS = 1000L

        private fun locationFor(box: RectF, width: Int): SpeechLocalizer.Location {
            if (width <= 0) return SpeechLocalizer.Location.VIEW
            val centerX = box.centerX()
            return when {
                centerX < width / 3f -> SpeechLocalizer.Location.LEFT
                centerX > width * 2f / 3f -> SpeechLocalizer.Location.RIGHT
                else -> SpeechLocalizer.Location.CENTER
            }
        }
    }
}
