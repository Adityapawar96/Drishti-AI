package com.example.drishtijava.face

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PointF
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceLandmark

/** Five-landmark similarity alignment to the model's 112 by 112 ArcFace-style template. */
object FaceAligner {
    const val INPUT_SIZE = 112

    private val TARGET = arrayOf(
        PointF(38.2946f, 51.6963f),
        PointF(73.5318f, 51.5014f),
        PointF(56.0252f, 71.7366f),
        PointF(41.5493f, 92.3655f),
        PointF(70.7299f, 92.2041f)
    )

    @JvmStatic
    fun align(source: Bitmap, face: Face): Bitmap? {
        val leftEye = point(face, FaceLandmark.LEFT_EYE) ?: return null
        val rightEye = point(face, FaceLandmark.RIGHT_EYE) ?: return null
        val nose = point(face, FaceLandmark.NOSE_BASE) ?: return null
        val leftMouth = point(face, FaceLandmark.MOUTH_LEFT) ?: return null
        val rightMouth = point(face, FaceLandmark.MOUTH_RIGHT) ?: return null
        val eyes = ordered(leftEye, rightEye)
        val mouth = ordered(leftMouth, rightMouth)
        val sourcePoints = arrayOf(eyes[0], eyes[1], nose, mouth[0], mouth[1])
        val transform = fitSimilarity(sourcePoints, TARGET) ?: return null
        val aligned = Bitmap.createBitmap(INPUT_SIZE, INPUT_SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(aligned)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        val matrix = Matrix().apply { setValues(transform) }
        canvas.drawBitmap(source, matrix, paint)
        return aligned
    }

    private fun point(face: Face, landmarkType: Int): PointF? {
        val landmark = face.getLandmark(landmarkType) ?: return null
        return PointF(landmark.position.x, landmark.position.y)
    }

    private fun ordered(first: PointF, second: PointF): Array<PointF> =
        if (first.x <= second.x) arrayOf(first, second) else arrayOf(second, first)

    private fun fitSimilarity(source: Array<PointF>, target: Array<PointF>): FloatArray? {
        var sourceX = 0f
        var sourceY = 0f
        var targetX = 0f
        var targetY = 0f
        for (i in source.indices) {
            sourceX += source[i].x
            sourceY += source[i].y
            targetX += target[i].x
            targetY += target[i].y
        }
        sourceX /= source.size
        sourceY /= source.size
        targetX /= source.size
        targetY /= source.size

        var dot = 0.0
        var cross = 0.0
        var energy = 0.0
        for (i in source.indices) {
            val sx = (source[i].x - sourceX).toDouble()
            val sy = (source[i].y - sourceY).toDouble()
            val tx = (target[i].x - targetX).toDouble()
            val ty = (target[i].y - targetY).toDouble()
            dot += sx * tx + sy * ty
            cross += sx * ty - sy * tx
            energy += sx * sx + sy * sy
        }
        if (energy < 1e-5) return null
        val a = (dot / energy).toFloat()
        val b = (cross / energy).toFloat()
        val translateX = targetX - a * sourceX + b * sourceY
        val translateY = targetY - b * sourceX - a * sourceY
        return floatArrayOf(a, -b, translateX, b, a, translateY, 0f, 0f, 1f)
    }
}
