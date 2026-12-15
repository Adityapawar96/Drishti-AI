package com.example.drishtijava.face

import android.graphics.Bitmap
import androidx.camera.core.ImageProxy
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Copies a stride-aware RGBA CameraX frame into a smaller upright bitmap. */
object CameraBitmapUtils {
    const val FACE_FRAME_MAX_DIMENSION = 800

    @JvmStatic
    fun fromRgba(image: ImageProxy, maxDimension: Int): FrameBitmap {
        val plane = image.planes[0]
        val bytes = plane.buffer.duplicate()
        val sourceWidth = image.width
        val sourceHeight = image.height
        val rotation = ((image.imageInfo.rotationDegrees % 360) + 360) % 360
        val uprightWidth = if (rotation == 90 || rotation == 270) sourceHeight else sourceWidth
        val uprightHeight = if (rotation == 90 || rotation == 270) sourceWidth else sourceHeight
        val resize = min(1f, maxDimension / max(uprightWidth, uprightHeight).toFloat())
        val outWidth = max(1, (uprightWidth * resize).roundToInt())
        val outHeight = max(1, (uprightHeight * resize).roundToInt())
        val scaleX = outWidth / uprightWidth.toFloat()
        val scaleY = outHeight / uprightHeight.toFloat()
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val pixels = IntArray(outWidth * outHeight)
        for (y in 0 until outHeight) {
            val uy = min(uprightHeight - 1, ((y + 0.5f) / scaleY).roundToInt())
            for (x in 0 until outWidth) {
                val ux = min(uprightWidth - 1, ((x + 0.5f) / scaleX).roundToInt())
                var sx: Int
                var sy: Int
                when (rotation) {
                    90 -> {
                        sx = uy
                        sy = sourceHeight - 1 - ux
                    }
                    180 -> {
                        sx = sourceWidth - 1 - ux
                        sy = sourceHeight - 1 - uy
                    }
                    270 -> {
                        sx = sourceWidth - 1 - uy
                        sy = ux
                    }
                    else -> {
                        sx = ux
                        sy = uy
                    }
                }
                sx = sx.coerceIn(0, sourceWidth - 1)
                sy = sy.coerceIn(0, sourceHeight - 1)
                val offset = sy * rowStride + sx * pixelStride
                val red = bytes.get(offset).toInt() and 0xff
                val green = bytes.get(offset + 1).toInt() and 0xff
                val blue = bytes.get(offset + 2).toInt() and 0xff
                pixels[y * outWidth + x] = (0xff shl 24) or (red shl 16) or (green shl 8) or blue
            }
        }
        return FrameBitmap(
            Bitmap.createBitmap(pixels, outWidth, outHeight, Bitmap.Config.ARGB_8888),
            scaleX,
            scaleY
        )
    }

    data class FrameBitmap(
        @JvmField val bitmap: Bitmap,
        @JvmField val scaleX: Float,
        @JvmField val scaleY: Float
    )
}
