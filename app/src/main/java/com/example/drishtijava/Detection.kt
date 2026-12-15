package com.example.drishtijava

import android.graphics.RectF

/** Immutable object or pothole detection produced by [YoloDetector]. */
data class Detection(
    @JvmField val box: RectF,
    @JvmField val classId: Int,
    @JvmField val label: String,
    @JvmField val confidence: Float
) {
    constructor(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        classId: Int,
        label: String,
        confidence: Float
    ) : this(RectF(left, top, right, bottom), classId, label, confidence)
}
