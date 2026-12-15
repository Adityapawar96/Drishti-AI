package com.example.drishtijava.face

import android.graphics.RectF
import com.example.drishtijava.Detection
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Lightweight person-box tracks with a two-second absence window for re-arming alerts. */
class PersonAppearanceTracker {
    private val tracks = ArrayList<PersonTrack>()
    private var nextId = 1L

    @Synchronized
    fun update(detections: List<Detection>, nowMs: Long): List<PersonTrack> {
        tracks.removeAll { isRearmed(it.lastSeenAtMs, nowMs) }

        val used = HashSet<Long>()
        for (detection in detections) {
            if (!"person".equals(detection.label, ignoreCase = true) ||
                detection.confidence < MIN_PERSON_CONFIDENCE
            ) {
                continue
            }
            var best: PersonTrack? = null
            var bestIou = MIN_IOU
            for (track in tracks) {
                if (track.id in used) continue
                val overlap = iou(track.box, detection.box)
                if (overlap >= bestIou) {
                    bestIou = overlap
                    best = track
                }
            }
            if (best == null) {
                best = PersonTrack(nextId++, detection.box, detection.confidence, nowMs)
                tracks.add(best)
            } else {
                best.box = RectF(detection.box)
                best.confidence = detection.confidence
                best.lastSeenAtMs = nowMs
            }
            used.add(best.id)
        }
        return ArrayList(tracks)
    }

    @Synchronized
    fun snapshot(): List<PersonTrack> = ArrayList(tracks)

    @Synchronized
    fun findForFace(faceBox: RectF): PersonTrack? {
        val centerX = faceBox.centerX()
        val centerY = faceBox.centerY()
        var best: PersonTrack? = null
        var bestScore = Float.MAX_VALUE
        for (track in tracks) {
            val upperBody = RectF(
                track.box.left,
                track.box.top,
                track.box.right,
                track.box.top + track.box.height() * 0.72f
            )
            if (!upperBody.contains(centerX, centerY)) continue
            val score = abs(upperBody.centerX() - centerX) / max(1f, upperBody.width()) +
                abs(upperBody.centerY() - centerY) / max(1f, upperBody.height())
            if (score < bestScore) {
                bestScore = score
                best = track
            }
        }
        return best
    }

    @Synchronized
    fun clear() {
        tracks.clear()
    }

    class PersonTrack(
        @JvmField val id: Long,
        box: RectF,
        @JvmField var confidence: Float,
        nowMs: Long
    ) {
        @JvmField var box: RectF = RectF(box)
        @JvmField val firstSeenAtMs: Long = nowMs
        @JvmField var lastSeenAtMs: Long = nowMs
        @JvmField var nameAnnounced: Boolean = false
        @JvmField var genericAnnounced: Boolean = false
        @JvmField var resolvedName: String? = null
        @JvmField val consensus: IdentityConsensus = IdentityConsensus()
    }

    companion object {
        const val REARM_AFTER_ABSENT_MS = 2000L

        // Keep low-confidence YOLO person boxes available to face matching; generic speech uses a higher cutoff.
        private const val MIN_PERSON_CONFIDENCE = 0.15f
        private const val MIN_IOU = 0.20f

        @JvmStatic
        fun isRearmed(lastSeenAtMs: Long, nowMs: Long): Boolean =
            nowMs - lastSeenAtMs >= REARM_AFTER_ABSENT_MS

        private fun iou(a: RectF, b: RectF): Float {
            val left = max(a.left, b.left)
            val top = max(a.top, b.top)
            val right = min(a.right, b.right)
            val bottom = min(a.bottom, b.bottom)
            val intersection = max(0f, right - left) * max(0f, bottom - top)
            val union = a.width() * a.height() + b.width() * b.height() - intersection
            return if (union <= 0f) 0f else intersection / union
        }
    }
}
