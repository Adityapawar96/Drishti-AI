package com.example.drishtijava.face

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/** Reusable CPU embedder for the bundled float MobileFaceNet model. */
class FaceEmbedder(context: Context) : AutoCloseable {
    private val interpreter: Interpreter
    val embeddingSize: Int
    private val input = Array(1) {
        Array(FaceAligner.INPUT_SIZE) {
            Array(FaceAligner.INPUT_SIZE) { FloatArray(3) }
        }
    }
    private val output: Array<FloatArray>

    init {
        val loaded = Interpreter(
            mapAsset(context, MODEL_ASSET),
            Interpreter.Options().setNumThreads(2)
        )
        val inputTensor = loaded.getInputTensor(0)
        val outputTensor = loaded.getOutputTensor(0)
        val inputShape = inputTensor.shape()
        val outputShape = outputTensor.shape()
        if (inputTensor.dataType() != DataType.FLOAT32 || inputShape.size != 4 ||
            inputShape[0] != 1 || inputShape[1] != 112 || inputShape[2] != 112 || inputShape[3] != 3
        ) {
            loaded.close()
            throw IllegalArgumentException(
                "Expected face model input [1,112,112,3] float32; got ${inputShape.contentToString()} ${inputTensor.dataType()}"
            )
        }
        if (outputTensor.dataType() != DataType.FLOAT32 || outputShape.size != 2 ||
            outputShape[0] != 1 || outputShape[1] < 32
        ) {
            loaded.close()
            throw IllegalArgumentException(
                "Expected a float face embedding output; got ${outputShape.contentToString()} ${outputTensor.dataType()}"
            )
        }
        interpreter = loaded
        embeddingSize = outputShape[1]
        output = Array(1) { FloatArray(embeddingSize) }
        Log.i(TAG, "Loaded face embedding model with $embeddingSize output values")
    }

    @Synchronized
    fun embed(alignedFace: Bitmap?): FloatArray {
        require(alignedFace != null && alignedFace.width == 112 && alignedFace.height == 112) {
            "Face input must be 112 by 112 pixels"
        }
        val pixels = IntArray(112 * 112)
        alignedFace.getPixels(pixels, 0, 112, 0, 0, 112, 112)
        var index = 0
        for (y in 0 until 112) {
            for (x in 0 until 112) {
                val pixel = pixels[index++]
                input[0][y][x][0] = ((pixel shr 16) and 0xff) / 128.0f - 1.0f
                input[0][y][x][1] = ((pixel shr 8) and 0xff) / 128.0f - 1.0f
                input[0][y][x][2] = (pixel and 0xff) / 128.0f - 1.0f
            }
        }
        interpreter.run(input, output)
        return FaceMath.normalized(output[0])
    }

    override fun close() {
        interpreter.close()
    }

    companion object {
        const val MODEL_ASSET = "mobilefacenet.tflite"
        private const val TAG = "FaceEmbedder"

        private fun mapAsset(context: Context, asset: String): MappedByteBuffer {
            context.assets.openFd(asset).use { descriptor ->
                FileInputStream(descriptor.fileDescriptor).use { stream ->
                    stream.channel.use { channel ->
                        return channel.map(
                            FileChannel.MapMode.READ_ONLY,
                            descriptor.startOffset,
                            descriptor.declaredLength
                        )
                    }
                }
            }
        }
    }
}
