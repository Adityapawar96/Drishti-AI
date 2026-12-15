package com.example.drishtijava

import android.content.Context
import android.graphics.RectF
import android.media.AudioAttributes
import android.os.Looper
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Speaks stable object detections without queuing stale frame-by-frame announcements. */
class ObjectAlertSpeaker @JvmOverloads constructor(
    context: Context,
    private val hapticManager: HapticAlertManager? = null
) : AutoCloseable {

    fun interface SpeechLanguageCallback {
        fun onVoiceReady(ready: Boolean)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val textToSpeech: TextToSpeech

    private var speechLanguage: SpeechLanguage = SpeechLanguage.ENGLISH
    private var speechLocalizer: SpeechLocalizer = SpeechLocalizer(SpeechLanguage.ENGLISH)
    private var pendingLanguageCallback: SpeechLanguageCallback? = null

    private val tracks = ArrayList<AlertTrack>()
    private val lastAlertByClass = HashMap<String, Long>()

    @Volatile
    private var enabled: Boolean = true

    private var initialized: Boolean = false
    private var speechVoiceReady: Boolean = false
    private var closed: Boolean = false
    private var pendingOperationalRequired: Boolean = false
    private var speechDispatchJob: Job? = null

    private var frameNumber: Long = 0L
    private var lastSpeechAtMs: Long = 0L
    private var utteranceNumber: Int = 0
    private var nextTrackId: Long = 1L
    private var currentSpeechKind: SpeechAlertArbiter.Kind? = null

    private val pendingObjectGroups = LinkedHashMap<String, PendingObjectGroup>()
    private val pendingKnownPeople = LinkedHashMap<String, SpeechLocalizer.NamedPerson>()
    private var pendingUnknownPersonAlert: PendingPersonAlert? = null
    private var pendingSceneSummary: String? = null
    private var pendingOperationalStatus: String? = null
    private var currentUtteranceId: String? = null

    init {
        textToSpeech = TextToSpeech(context.applicationContext) { status ->
            onTtsInitialized(status)
        }
    }

    fun isEnabled(): Boolean = enabled

    fun setEnabled(enabled: Boolean) {
        runOnMain {
            if (closed || this.enabled == enabled) return@runOnMain
            this.enabled = enabled
            tracks.clear()
            lastAlertByClass.clear()
            lastSpeechAtMs = 0L
            if (!enabled) {
                clearPendingAlerts()
                if (initialized) textToSpeech.stop()
                currentUtteranceId = null
                currentSpeechKind = null
            } else {
                dispatchPendingSpeech()
            }
        }
    }

    @JvmOverloads
    fun onDetections(detections: List<Detection>, frameWidth: Int, frameHeight: Int = frameWidth) {
        val snapshot = ArrayList(detections)
        scope.launch {
            processDetections(snapshot, frameWidth, frameHeight)
        }
    }

    /** Lets newly enabled haptics announce currently visible tracks once. */
    fun resetHapticAnnouncements() {
        scope.launch {
            for (track in tracks) track.hapticallyAnnounced = false
        }
    }

    fun resetDetections() {
        scope.launch {
            tracks.clear()
            lastAlertByClass.clear()
            pendingObjectGroups.clear()
            frameNumber = 0L
        }
    }

    /** Changes the alert language, accepting only an installed voice that works offline. */
    fun setSpeechLanguage(language: SpeechLanguage?, callback: SpeechLanguageCallback?) {
        runOnMain {
            if (closed) {
                callback?.onVoiceReady(false)
                return@runOnMain
            }
            val selected = language ?: SpeechLanguage.ENGLISH
            val changed = selected != speechLanguage
            if (changed) {
                pendingSceneSummary = null
            }
            speechLanguage = selected
            speechLocalizer = SpeechLocalizer(speechLanguage)
            pendingLanguageCallback = callback
            if (initialized && !changed && speechVoiceReady) {
                val readyCallback = pendingLanguageCallback
                pendingLanguageCallback = null
                readyCallback?.onVoiceReady(true)
            } else if (initialized) {
                applySpeechLanguageOnMain()
            }
        }
    }

    /** Speaks an unrecognized person alert using localized, structured parts. */
    fun speakPersonAlert(count: Int, possible: Boolean, location: SpeechLocalizer.Location?) {
        scope.launch {
            if (closed || !enabled) return@launch
            pendingUnknownPersonAlert = PendingPersonAlert(count, possible, location)
            dispatchPendingSpeech()
        }
    }

    /** Drops an unknown-person alert that was waiting after its people-present period ended. */
    fun clearPendingPersonAlert() {
        scope.launch {
            pendingUnknownPersonAlert = null
        }
    }

    /** Speaks recognized names and localized positions with the dedicated person haptic cue. */
    fun speakKnownPersonAlerts(people: Iterable<SpeechLocalizer.NamedPerson>?) {
        scope.launch {
            if (closed) return@launch
            if (hapticManager != null && hapticManager.isEnabled) {
                hapticManager.play(HapticPattern.KNOWN_PERSON)
            }
            if (!enabled) return@launch
            if (people != null) {
                for (person in people) {
                    if (person.name.isEmpty()) continue
                    pendingKnownPeople[person.name.lowercase(Locale.ROOT)] = person
                }
            }
            dispatchPendingSpeech()
        }
    }

    /** Gives a user-requested scene summary exclusive use of speech until it finishes. */
    fun speakSceneSummary(message: String?) {
        if (message.isNullOrBlank()) return
        runOnMain {
            if (closed || !enabled) return@runOnMain
            if (initialized && !speechVoiceReady) return@runOnMain
            pendingSceneSummary = message
            dispatchPendingSpeech()
        }
    }

    /** Speaks a short operational state update without involving camera-frame alert policy. */
    @JvmOverloads
    fun speakOperationalStatus(message: String?, requiredNotice: Boolean = false) {
        if (message.isNullOrBlank()) return
        scope.launch {
            if (closed || (!enabled && !requiredNotice)) return@launch
            pendingOperationalStatus = message
            pendingOperationalRequired = requiredNotice
            if (initialized && speechVoiceReady) {
                dispatchPendingSpeech()
            }
        }
    }

    private fun onTtsInitialized(status: Int) {
        if (closed) return
        if (status != TextToSpeech.SUCCESS) {
            Log.e(TAG, "Text-to-speech initialization failed: $status")
            val callback = pendingLanguageCallback
            pendingLanguageCallback = null
            callback?.onVoiceReady(false)
            return
        }

        textToSpeech.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        textToSpeech.setSpeechRate(1.0f)
        textToSpeech.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}

            override fun onDone(utteranceId: String?) {
                scope.launch { onSpeechFinished(utteranceId) }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                scope.launch { onSpeechFinished(utteranceId) }
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                scope.launch { onSpeechFinished(utteranceId) }
            }
        })
        initialized = true
        Log.d(TAG, "Text-to-speech ready")
        applySpeechLanguageOnMain()
    }

    private fun applySpeechLanguageOnMain() {
        if (textToSpeech.isSpeaking) textToSpeech.stop()
        currentUtteranceId = null
        currentSpeechKind = null
        val voice = findOfflineVoice(speechLanguage.locale)
        speechVoiceReady = voice != null && textToSpeech.setVoice(voice) == TextToSpeech.SUCCESS
        if (!speechVoiceReady) {
            Log.w(TAG, "No offline text-to-speech voice installed for ${speechLanguage.preferenceValue}")
        }
        val callback = pendingLanguageCallback
        pendingLanguageCallback = null
        callback?.onVoiceReady(speechVoiceReady)
        dispatchPendingSpeech()
    }

    private fun findOfflineVoice(locale: Locale): Voice? {
        val voices = textToSpeech.voices ?: return null
        var best: Voice? = null
        for (voice in voices) {
            val voiceLocale = voice.locale ?: continue
            if (locale.language != voiceLocale.language || voice.isNetworkConnectionRequired) {
                continue
            }
            val voiceMatchesCountry = locale.country.equals(voiceLocale.country, ignoreCase = true)
            val bestMatchesCountry = best != null &&
                locale.country.equals(best.locale.country, ignoreCase = true)
            if (best == null || (voiceMatchesCountry && !bestMatchesCountry) ||
                (voiceMatchesCountry == bestMatchesCountry && voice.quality > best.quality)
            ) {
                best = voice
            }
        }
        return best
    }

    private fun dispatchPendingSpeech() {
        if (closed || !initialized || !speechVoiceReady) return

        val summary = pendingSceneSummary
        if (enabled && summary != null) {
            if (startSpeech(SpeechAlertArbiter.Kind.SCENE_SUMMARY, summary, null)) {
                pendingSceneSummary = null
            }
            return
        }

        if (enabled) {
            val now = SystemClock.elapsedRealtime()
            pruneStaleObjectGroups(now)

            val urgent = nextObjectBatch(urgentOnly = true)
            if (urgent != null) {
                if (startSpeech(SpeechAlertArbiter.Kind.URGENT_HAZARD, urgent.message, urgent.groups)) {
                    removeSpokenObjectGroups(urgent.groups)
                }
                return
            }

            if (pendingKnownPeople.isNotEmpty()) {
                val message = speechLocalizer.knownPersonAlerts(pendingKnownPeople.values)
                if (message.isEmpty()) {
                    pendingKnownPeople.clear()
                } else if (startSpeech(SpeechAlertArbiter.Kind.KNOWN_PERSON, message, null)) {
                    pendingKnownPeople.clear()
                }
                return
            }

            val unknown = pendingUnknownPersonAlert
            if (unknown != null) {
                val message = speechLocalizer.personAlert(unknown.count, unknown.possible, unknown.location)
                if (startSpeech(SpeechAlertArbiter.Kind.UNKNOWN_PERSON, message, null)) {
                    pendingUnknownPersonAlert = null
                }
                return
            }

            val routine = nextObjectBatch(urgentOnly = false)
            if (routine != null) {
                val elapsed = now - lastSpeechAtMs
                val rateLimitedClass = routine.groups[0].priority > 0
                if (currentSpeechKind == null && rateLimitedClass && elapsed < MIN_SPEECH_INTERVAL_MS) {
                    scheduleSpeechDispatch(MIN_SPEECH_INTERVAL_MS - elapsed)
                    return
                }
                if (startSpeech(SpeechAlertArbiter.Kind.ROUTINE_OBJECT, routine.message, routine.groups)) {
                    removeSpokenObjectGroups(routine.groups)
                }
                return
            }
        }

        val status = pendingOperationalStatus
        if (status != null && (enabled || pendingOperationalRequired)) {
            if (startSpeech(SpeechAlertArbiter.Kind.OPERATIONAL_STATUS, status, null)) {
                pendingOperationalStatus = null
                pendingOperationalRequired = false
            }
        }
    }

    private fun startSpeech(
        kind: SpeechAlertArbiter.Kind,
        message: String?,
        spokenGroups: List<AlertGroup>?
    ): Boolean {
        if (message.isNullOrBlank() || !initialized || !speechVoiceReady) return false
        val decision = SpeechAlertArbiter.decide(currentSpeechKind, kind)
        if (decision == SpeechAlertArbiter.Decision.WAIT) return false

        if (decision == SpeechAlertArbiter.Decision.PREEMPT) {
            if (textToSpeech.isSpeaking || currentSpeechKind != null) textToSpeech.stop()
            currentUtteranceId = null
            currentSpeechKind = null
        }

        val utteranceId = "${kind.name.lowercase(Locale.ROOT)}-${++utteranceNumber}"
        val result = textToSpeech.speak(message, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        if (result != TextToSpeech.SUCCESS) {
            Log.w(TAG, "Could not start $kind speech: $result")
            return false
        }

        val now = SystemClock.elapsedRealtime()
        currentSpeechKind = kind
        currentUtteranceId = utteranceId
        if (kind != SpeechAlertArbiter.Kind.SCENE_SUMMARY &&
            kind != SpeechAlertArbiter.Kind.OPERATIONAL_STATUS
        ) {
            lastSpeechAtMs = now
        }
        if (spokenGroups != null) {
            for (group in spokenGroups) {
                for (member in group.members) member.track.announced = true
                lastAlertByClass[group.classKey] = now
            }
        }
        Log.d(TAG, "Speaking $kind")
        return true
    }

    private fun onSpeechFinished(utteranceId: String?) {
        if (utteranceId == null || utteranceId != currentUtteranceId) return
        currentUtteranceId = null
        currentSpeechKind = null
        dispatchPendingSpeech()
    }

    private fun nextObjectBatch(urgentOnly: Boolean): SpeechBatch? {
        if (pendingObjectGroups.isEmpty()) return null
        val ordered = pendingObjectGroups.values
            .map { it.group }
            .filter { urgentOnly == isUrgentHazard(it) }
            .sortedWith(
                compareBy<AlertGroup> { it.priority }
                    .thenByDescending { it.confidence }
            )
        if (ordered.isEmpty()) return null

        val first = ordered[0]
        val selected = ArrayList<AlertGroup>()
        val message = StringBuilder()
        for (group in ordered) {
            if (group.priority != first.priority || selected.size >= MAX_OBJECTS_PER_UTTERANCE) break
            if (message.isNotEmpty()) message.append(' ')
            message.append(
                speechLocalizer.objectAlert(
                    group.label,
                    group.members.size,
                    group.lowConfidence,
                    group.location
                )
            )
            selected.add(group)
        }
        return if (selected.isEmpty()) null else SpeechBatch(message.toString(), selected)
    }

    private fun updatePendingObjectGroups(currentGroups: List<AlertGroup>, now: Long) {
        if (!enabled) {
            pendingObjectGroups.clear()
            return
        }
        val currentKeys = HashSet<String>()
        for (group in currentGroups) {
            currentKeys.add(group.classKey)
            pendingObjectGroups[group.classKey] = PendingObjectGroup(group, now)
        }
        pendingObjectGroups.keys.retainAll(currentKeys)
    }

    private fun pruneStaleObjectGroups(now: Long) {
        pendingObjectGroups.entries.removeIf { (_, value) ->
            now - value.updatedAtMs > MAX_PENDING_OBJECT_AGE_MS
        }
    }

    private fun removeSpokenObjectGroups(groups: List<AlertGroup>) {
        for (group in groups) pendingObjectGroups.remove(group.classKey)
    }

    private fun scheduleSpeechDispatch(delayMs: Long) {
        if (speechDispatchJob?.isActive == true || closed) return
        speechDispatchJob = scope.launch {
            delay(max(1L, delayMs))
            speechDispatchJob = null
            dispatchPendingSpeech()
        }
    }

    private fun clearPendingAlerts() {
        speechDispatchJob?.cancel()
        speechDispatchJob = null
        pendingObjectGroups.clear()
        pendingKnownPeople.clear()
        pendingUnknownPersonAlert = null
        pendingSceneSummary = null
    }

    private fun processDetections(detections: List<Detection>, frameWidth: Int, frameHeight: Int) {
        val hapticsEnabled = hapticManager?.isEnabled == true
        if (closed || (!enabled && !hapticsEnabled) || frameWidth <= 0 || frameHeight <= 0) return
        frameNumber++

        val accepted = detections.filter { detection ->
            val minConfidence = if ("person".equals(detection.label, ignoreCase = true)) {
                MIN_PERSON_ALERT_CONFIDENCE
            } else {
                MIN_ALERT_CONFIDENCE
            }
            detection.confidence >= minConfidence
        }.sortedByDescending { it.confidence }

        val matchedTrackIds = HashSet<Long>()
        val current = ArrayList<Candidate>()
        for (detection in accepted) {
            val classKey = detection.label.lowercase(Locale.ROOT)
            var bestTrack: AlertTrack? = null
            var bestIou = TRACK_MATCH_IOU
            for (track in tracks) {
                val missedFrames = (frameNumber - track.lastSeenFrame - 1).toInt()
                if (track.classKey != classKey || missedFrames > MAX_MISSED_FRAMES ||
                    track.id in matchedTrackIds
                ) {
                    continue
                }
                val overlap = intersectionOverUnion(track.box, detection.box)
                if (overlap >= bestIou) {
                    bestIou = overlap
                    bestTrack = track
                }
            }

            if (bestTrack == null) {
                bestTrack = AlertTrack(nextTrackId++, detection, classKey, frameNumber)
                tracks.add(bestTrack)
            } else {
                bestTrack.consecutiveFrames = if (bestTrack.lastSeenFrame == frameNumber - 1) {
                    bestTrack.consecutiveFrames + 1
                } else {
                    1
                }
                bestTrack.box = RectF(detection.box)
                bestTrack.lastSeenFrame = frameNumber
            }
            matchedTrackIds.add(bestTrack.id)
            current.add(
                Candidate(
                    bestTrack,
                    detection,
                    locationFor(detection, frameWidth),
                    priorityFor(detection.label),
                    boxSizeProxy(detection, frameWidth, frameHeight)
                )
            )
        }
        tracks.removeAll { frameNumber - it.lastSeenFrame > MAX_MISSED_FRAMES + 1 }

        val now = SystemClock.elapsedRealtime()
        val voiceReady = ArrayList<Candidate>()
        val hapticReady = ArrayList<Candidate>()
        for (candidate in current) {
            val requiredFrames = requiredFrames(candidate)
            if (candidate.track.consecutiveFrames < requiredFrames) continue
            if (enabled && !candidate.track.announced) voiceReady.add(candidate)
            if (hapticsEnabled && !candidate.track.hapticallyAnnounced) hapticReady.add(candidate)
        }
        val candidateOrder = compareBy<Candidate> { it.priority }
            .thenByDescending { it.detection.confidence }
        voiceReady.sortWith(candidateOrder)
        hapticReady.sortWith(candidateOrder)

        val hapticGroups = confirmedGroups(hapticReady, current, now)
        val voiceGroups = confirmedGroups(voiceReady, current, now)
        updatePendingObjectGroups(voiceGroups, now)

        // Haptics use the same confirmed and grouped detections as speech. The speaker's
        // normalized box-size proxy is only a rough on-screen proximity signal.
        if (hapticsEnabled) {
            val activeHaptics = hapticManager!!
            for (group in hapticGroups) {
                val pattern = hapticPatternFor(group)
                val pendingForGroup = group.members.any { !it.track.hapticallyAnnounced }
                if (!pendingForGroup) continue
                if (pattern != null) {
                    activeHaptics.play(pattern, group.proximityScale)
                }
                for (member in group.members) member.track.hapticallyAnnounced = true
            }
        }
        dispatchPendingSpeech()
    }

    private fun confirmedGroups(
        ready: List<Candidate>,
        current: List<Candidate>,
        now: Long
    ): List<AlertGroup> {
        val groups = ArrayList<AlertGroup>()
        val groupedClassKeys = HashSet<String>()
        for (candidate in ready) {
            val classKey = candidate.track.classKey
            val lastAlertAt = lastAlertByClass[classKey]
            if (lastAlertAt != null && now - lastAlertAt < SAME_CLASS_COOLDOWN_MS) continue
            if (!groupedClassKeys.add(classKey)) continue
            groups.add(groupFor(candidate, current))
        }
        groups.sortWith(
            compareBy<AlertGroup> { it.priority }
                .thenByDescending { it.confidence }
        )
        return groups
    }

    override fun close() {
        runOnMain {
            if (closed) return@runOnMain
            closed = true
            textToSpeech.stop()
            textToSpeech.shutdown()
            tracks.clear()
            lastAlertByClass.clear()
            clearPendingAlerts()
            pendingOperationalStatus = null
            currentUtteranceId = null
            currentSpeechKind = null
            scope.cancel()
        }
    }

    private fun runOnMain(action: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            scope.launch { action() }
        }
    }

    private class Candidate(
        val track: AlertTrack,
        val detection: Detection,
        val location: SpeechLocalizer.Location,
        val priority: Int,
        val boxSizeProxy: Float
    )

    private class AlertTrack(
        val id: Long,
        detection: Detection,
        val classKey: String,
        var lastSeenFrame: Long
    ) {
        var box: RectF = RectF(detection.box)
        var consecutiveFrames: Int = 1
        var announced: Boolean = false
        var hapticallyAnnounced: Boolean = false
    }

    private class AlertGroup(
        val classKey: String,
        val label: String,
        val priority: Int,
        val confidence: Float,
        val lowConfidence: Boolean,
        val location: SpeechLocalizer.Location?,
        val members: List<Candidate>
    ) {
        val boxSizeProxy: Float = members.maxOfOrNull { it.boxSizeProxy } ?: 0f
        val proximityScale: Float = (0.65f + max(0f, boxSizeProxy - NEAR_BOX_SIZE_PROXY) * 0.7f)
            .coerceIn(0.65f, 1f)
    }

    private class PendingObjectGroup(
        val group: AlertGroup,
        val updatedAtMs: Long
    )

    private class PendingPersonAlert(
        count: Int,
        val possible: Boolean,
        location: SpeechLocalizer.Location?
    ) {
        val count: Int = max(1, count)
        val location: SpeechLocalizer.Location = location ?: SpeechLocalizer.Location.VIEW
    }

    private class SpeechBatch(
        val message: String,
        val groups: List<AlertGroup>
    )

    companion object {
        private const val TAG = "DrishtiVoice"

        // These are alert-policy cutoffs over model scores, not calibrated probabilities.
        private const val FRAMES_TO_CONFIRM = 2
        private const val FRAMES_FOR_LOW_CONFIDENCE = 3
        private const val IMMEDIATE_ALERT_CONFIDENCE = 0.80f
        private const val IMMEDIATE_HAZARD_CONFIDENCE = 0.70f
        private const val LOW_CONFIDENCE_CUTOFF = 0.55f
        private const val MIN_ALERT_CONFIDENCE = 0.40f
        private const val MIN_PERSON_ALERT_CONFIDENCE = 0.30f
        private const val NEAR_BOX_SIZE_PROXY = 0.28f
        private const val TRACK_MATCH_IOU = 0.25f
        private const val MAX_MISSED_FRAMES = 4
        private const val MAX_OBJECTS_PER_UTTERANCE = 2
        private const val MAX_PENDING_OBJECT_AGE_MS = 1200L
        private const val MIN_SPEECH_INTERVAL_MS = 2800L
        private const val SAME_CLASS_COOLDOWN_MS = 3500L

        private fun isUrgentHazard(group: AlertGroup): Boolean =
            "pothole".equals(group.label, ignoreCase = true) ||
                (group.priority == 0 && !"person".equals(group.label, ignoreCase = true) &&
                    group.confidence >= IMMEDIATE_HAZARD_CONFIDENCE)

        private fun hapticPatternFor(group: AlertGroup): HapticPattern? {
            val label = group.label.lowercase(Locale.ROOT)
            if (label == "pothole") return HapticPattern.POTHOLE
            if (label == "person") return null
            if (group.priority == 0 && group.confidence >= IMMEDIATE_HAZARD_CONFIDENCE) {
                return HapticPattern.URGENT_OBSTACLE
            }
            if (group.boxSizeProxy >= NEAR_BOX_SIZE_PROXY) return HapticPattern.OBSTACLE_NEAR
            return null
        }

        private fun boxSizeProxy(detection: Detection, frameWidth: Int, frameHeight: Int): Float {
            val widthFraction = (detection.box.width() / frameWidth).coerceIn(0f, 1f)
            val heightFraction = (detection.box.height() / frameHeight).coerceIn(0f, 1f)
            return sqrt(widthFraction * heightFraction)
        }

        private fun requiredFrames(candidate: Candidate): Int {
            val urgentClass = candidate.priority == 0 ||
                "person".equals(candidate.detection.label, ignoreCase = true)
            if (urgentClass && candidate.detection.confidence >= IMMEDIATE_HAZARD_CONFIDENCE) return 1
            if (candidate.detection.confidence >= IMMEDIATE_ALERT_CONFIDENCE) return 1
            if (candidate.detection.confidence >= LOW_CONFIDENCE_CUTOFF) return FRAMES_TO_CONFIRM
            return FRAMES_FOR_LOW_CONFIDENCE
        }

        private fun priorityFor(label: String): Int = when (label.lowercase(Locale.ROOT)) {
            "car", "motorcycle", "bus", "train", "truck", "bicycle", "pothole" -> 0
            "traffic light", "stop sign", "chair", "bench", "suitcase",
            "fire hydrant", "potted plant" -> 1
            else -> 2
        }

        private fun locationFor(detection: Detection, frameWidth: Int): SpeechLocalizer.Location {
            val centerX = detection.box.centerX()
            return when {
                centerX < frameWidth / 3f -> SpeechLocalizer.Location.LEFT
                centerX > frameWidth * 2f / 3f -> SpeechLocalizer.Location.RIGHT
                else -> SpeechLocalizer.Location.CENTER
            }
        }

        private fun groupFor(seed: Candidate, current: List<Candidate>): AlertGroup {
            val members = ArrayList<Candidate>()
            var commonLocation: SpeechLocalizer.Location? = null
            var sameLocation = true
            var lowConfidence = false
            var confidence = 0f
            for (candidate in current) {
                if (candidate.track.classKey != seed.track.classKey ||
                    candidate.track.consecutiveFrames < requiredFrames(candidate)
                ) {
                    continue
                }
                members.add(candidate)
                if (commonLocation == null) {
                    commonLocation = candidate.location
                } else if (commonLocation != candidate.location) {
                    sameLocation = false
                }
                lowConfidence = lowConfidence || candidate.detection.confidence < LOW_CONFIDENCE_CUTOFF
                confidence = max(confidence, candidate.detection.confidence)
            }
            return AlertGroup(
                seed.track.classKey,
                seed.detection.label,
                seed.priority,
                confidence,
                lowConfidence,
                if (sameLocation) commonLocation else null,
                members
            )
        }

        private fun intersectionOverUnion(first: RectF, second: RectF): Float {
            val left = max(first.left, second.left)
            val top = max(first.top, second.top)
            val right = min(first.right, second.right)
            val bottom = min(first.bottom, second.bottom)
            val intersection = max(0f, right - left) * max(0f, bottom - top)
            val union = first.width() * first.height() + second.width() * second.height() - intersection
            return if (union <= 0f) 0f else intersection / union
        }
    }
}
