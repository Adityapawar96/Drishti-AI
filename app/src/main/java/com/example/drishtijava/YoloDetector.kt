package com.example.drishtijava

import android.content.Context
import android.graphics.RectF
import android.util.Log
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.Tensor
import org.tensorflow.lite.gpu.CompatibilityList
import org.tensorflow.lite.gpu.GpuDelegate
import java.io.BufferedReader
import java.io.FileInputStream
import java.io.InputStreamReader
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

class YoloDetector @JvmOverloads constructor(
    context: Context,
    modelAssetName: String = "yolo26n.tflite",
    labelsAssetName: String = "labels.txt"
) : AutoCloseable {

    private val interpreter: Interpreter
    private val gpuDelegate: GpuDelegate?
    private val labels: List<String> = readLabels(context, labelsAssetName)
    private val inputTensor: Tensor
    private val outputTensor: Tensor
    private val inputShape: IntArray
    private val outputShape: IntArray
    private val inputNchw: Boolean
    private val outputRowsLast: Boolean
    private val endToEnd: Boolean
    private var normalizedCoordinates: Boolean = false
    private var coordinateFormatChecked: Boolean = false
    private val inputBuffer: ByteBuffer
    private val outputBuffer: ByteBuffer
    private val outputFloats: FloatBuffer?
    private val classScoreScratch: FloatArray?
    private val classIdScratch: IntArray?
    private val inputChannels: Int
    private val inputHeight: Int
    private val inputWidth: Int
    private val modelClassCount: Int
    private val outputElements: Int
    private val inputScale: Float
    private val inputZeroPoint: Int
    private val outputScale: Float
    private val outputZeroPoint: Int
    private var loggedRows: Boolean = false

    var preprocessMs: Long = 0L
        private set
    var inferenceMs: Long = 0L
        private set
    var postprocessMs: Long = 0L
        private set

    init {
        val model = mapAsset(context, modelAssetName)
        var createdInterpreter: Interpreter? = null
        var createdDelegate: GpuDelegate? = null
        try {
            val compatibility = CompatibilityList()
            if (compatibility.isDelegateSupportedOnThisDevice) {
                val gpuOptions = compatibility.bestOptionsForThisDevice
                val candidate = GpuDelegate(gpuOptions)
                try {
                    val interpreterOptions = Interpreter.Options()
                        .setNumThreads(4)
                        .addDelegate(candidate)
                    createdInterpreter = Interpreter(model, interpreterOptions)
                    createdDelegate = candidate
                    Log.d(TAG, "Execution delegate: GPU")
                } catch (gpuError: RuntimeException) {
                    candidate.close()
                    Log.w(TAG, "GPU delegate initialization failed; using CPU", gpuError)
                    createdInterpreter = Interpreter(model, Interpreter.Options().setNumThreads(4))
                } catch (gpuError: LinkageError) {
                    candidate.close()
                    Log.w(TAG, "GPU delegate initialization failed; using CPU", gpuError)
                    createdInterpreter = Interpreter(model, Interpreter.Options().setNumThreads(4))
                }
            } else {
                Log.d(TAG, "GPU delegate unsupported; using CPU")
                createdInterpreter = Interpreter(model, Interpreter.Options().setNumThreads(4))
            }
        } catch (gpuError: RuntimeException) {
            Log.w(TAG, "GPU delegate unavailable; using CPU", gpuError)
            createdInterpreter = Interpreter(model, Interpreter.Options().setNumThreads(4))
        } catch (gpuError: LinkageError) {
            Log.w(TAG, "GPU delegate unavailable; using CPU", gpuError)
            createdInterpreter = Interpreter(model, Interpreter.Options().setNumThreads(4))
        }

        interpreter = createdInterpreter!!
        gpuDelegate = createdDelegate
        inputTensor = interpreter.getInputTensor(0)
        outputTensor = interpreter.getOutputTensor(0)
        inputShape = inputTensor.shape()
        outputShape = outputTensor.shape()
        Log.d(TAG, "Input tensor shape=${inputShape.contentToString()} type=${inputTensor.dataType()}")
        Log.d(TAG, "Output tensor shape=${outputShape.contentToString()} type=${outputTensor.dataType()}")

        require(inputShape.size == 4 && inputShape[0] == 1) {
            "Expected a batch-one 4D image input"
        }
        inputNchw = inputShape[1] == 3
        inputChannels = if (inputNchw) inputShape[1] else inputShape[3]
        inputHeight = if (inputNchw) inputShape[2] else inputShape[1]
        inputWidth = if (inputNchw) inputShape[3] else inputShape[2]
        require(inputChannels == 3 && inputHeight == MODEL_SIZE && inputWidth == MODEL_SIZE) {
            "Expected RGB 640x640 input; received ${inputShape.contentToString()}"
        }
        require(outputShape.size == 3 && outputShape[0] == 1) {
            "Expected a batch-one 3D output tensor"
        }

        val parsedEndToEnd: Boolean
        val parsedRowsLast: Boolean
        val parsedClassCount: Int
        when {
            outputShape[2] == 6 -> {
                parsedEndToEnd = true
                parsedRowsLast = true
                parsedClassCount = labels.size
            }
            outputShape[1] == 6 -> {
                parsedEndToEnd = true
                parsedRowsLast = false
                parsedClassCount = labels.size
            }
            outputShape[2] > 4 && outputShape[2] < outputShape[1] -> {
                parsedEndToEnd = false
                parsedRowsLast = true
                parsedClassCount = outputShape[2] - 4
            }
            outputShape[1] > 4 && outputShape[1] < outputShape[2] -> {
                parsedEndToEnd = false
                parsedRowsLast = false
                parsedClassCount = outputShape[1] - 4
            }
            else -> throw IllegalArgumentException(
                "Unsupported detection output ${outputShape.contentToString()}"
            )
        }
        endToEnd = parsedEndToEnd
        outputRowsLast = parsedRowsLast
        modelClassCount = parsedClassCount
        require(endToEnd || modelClassCount == labels.size) {
            "Model outputs $modelClassCount classes but labels.txt contains ${labels.size}. " +
                "Install the matching model and labels together."
        }

        outputElements = outputShape[1] * outputShape[2]
        inputScale = inputTensor.quantizationParams().scale
        inputZeroPoint = inputTensor.quantizationParams().zeroPoint
        outputScale = outputTensor.quantizationParams().scale
        outputZeroPoint = outputTensor.quantizationParams().zeroPoint
        inputBuffer = ByteBuffer.allocateDirect(inputTensor.numBytes()).order(ByteOrder.nativeOrder())
        outputBuffer = ByteBuffer.allocateDirect(outputTensor.numBytes()).order(ByteOrder.nativeOrder())
        outputFloats = if (outputTensor.dataType() == DataType.FLOAT32) {
            outputBuffer.asFloatBuffer()
        } else {
            null
        }
        if (!endToEnd) {
            val rows = if (outputRowsLast) outputShape[1] else outputShape[2]
            classScoreScratch = FloatArray(rows)
            classIdScratch = IntArray(rows)
        } else {
            classScoreScratch = null
            classIdScratch = null
        }
        interpreter.allocateTensors()
        Log.d(
            TAG,
            "Output coordinate format will be checked on first confident prediction; parser=" +
                (if (endToEnd) "end-to-end" else "raw-${modelClassCount + 4}+NMS") +
                ", classes=$modelClassCount"
        )
    }

    fun detect(
        rgba: ByteBuffer,
        rowStride: Int,
        pixelStride: Int,
        sourceWidth: Int,
        sourceHeight: Int,
        rotationDegrees: Int
    ): List<Detection> {
        val rotation = ((rotationDegrees % 360) + 360) % 360
        val rotatedWidth = if (rotation == 90 || rotation == 270) sourceHeight else sourceWidth
        val rotatedHeight = if (rotation == 90 || rotation == 270) sourceWidth else sourceHeight
        val scale = min(MODEL_SIZE.toFloat() / rotatedWidth, MODEL_SIZE.toFloat() / rotatedHeight)
        val padX = (MODEL_SIZE - rotatedWidth * scale) * 0.5f
        val padY = (MODEL_SIZE - rotatedHeight * scale) * 0.5f

        val stageStart = System.nanoTime()
        preprocess(
            rgba, rowStride, pixelStride, sourceWidth, sourceHeight,
            rotatedWidth, rotatedHeight, rotation, scale, padX, padY
        )
        val afterPreprocess = System.nanoTime()
        outputBuffer.rewind()
        interpreter.run(inputBuffer, outputBuffer)
        val afterInference = System.nanoTime()
        detectCoordinateFormatFromOutput()
        val detections = if (endToEnd) {
            parseEndToEnd(rotatedWidth, rotatedHeight, scale, padX, padY)
        } else {
            parseRaw(rotatedWidth, rotatedHeight, scale, padX, padY)
        }
        val afterPostprocess = System.nanoTime()
        preprocessMs = TimeUnit.NANOSECONDS.toMillis(afterPreprocess - stageStart)
        inferenceMs = TimeUnit.NANOSECONDS.toMillis(afterInference - afterPreprocess)
        postprocessMs = TimeUnit.NANOSECONDS.toMillis(afterPostprocess - afterInference)
        return detections
    }

    private fun preprocess(
        rgba: ByteBuffer,
        rowStride: Int,
        pixelStride: Int,
        sourceWidth: Int,
        sourceHeight: Int,
        rotatedWidth: Int,
        rotatedHeight: Int,
        rotation: Int,
        scale: Float,
        padX: Float,
        padY: Float
    ) {
        inputBuffer.clear()
        val inputBytesPerElement = if (inputTensor.dataType() == DataType.FLOAT32) 4 else 1
        for (y in 0 until MODEL_SIZE) {
            for (x in 0 until MODEL_SIZE) {
                val rx = (x - padX) / scale
                val ry = (y - padY) / scale
                val inside = rx >= 0f && ry >= 0f && rx < rotatedWidth && ry < rotatedHeight
                var red = 114
                var green = 114
                var blue = 114
                if (inside) {
                    val ix = min(rotatedWidth - 1, max(0, rx.roundToInt()))
                    val iy = min(rotatedHeight - 1, max(0, ry.roundToInt()))
                    val sourceX: Int
                    val sourceY: Int
                    when (rotation) {
                        90 -> {
                            sourceX = iy
                            sourceY = sourceHeight - 1 - ix
                        }
                        180 -> {
                            sourceX = sourceWidth - 1 - ix
                            sourceY = sourceHeight - 1 - iy
                        }
                        270 -> {
                            sourceX = sourceWidth - 1 - iy
                            sourceY = ix
                        }
                        else -> {
                            sourceX = ix
                            sourceY = iy
                        }
                    }
                    val sourceOffset = sourceY * rowStride + sourceX * pixelStride
                    red = rgba.get(sourceOffset).toInt() and 0xff
                    green = rgba.get(sourceOffset + 1).toInt() and 0xff
                    blue = rgba.get(sourceOffset + 2).toInt() and 0xff
                }
                putInputValue(0, y, x, red / 255f, inputBytesPerElement)
                putInputValue(1, y, x, green / 255f, inputBytesPerElement)
                putInputValue(2, y, x, blue / 255f, inputBytesPerElement)
            }
        }
        inputBuffer.rewind()
    }

    private fun putInputValue(channel: Int, y: Int, x: Int, value: Float, bytesPerElement: Int) {
        val index = if (inputNchw) {
            channel * inputHeight * inputWidth + y * inputWidth + x
        } else {
            (y * inputWidth + x) * inputChannels + channel
        }
        val byteIndex = index * bytesPerElement
        when (inputTensor.dataType()) {
            DataType.FLOAT32 -> inputBuffer.putFloat(byteIndex, value)
            DataType.UINT8 -> {
                val quantized = (value / inputScale + inputZeroPoint).roundToInt().coerceIn(0, 255)
                inputBuffer.put(byteIndex, quantized.toByte())
            }
            DataType.INT8 -> {
                val quantized = (value / inputScale + inputZeroPoint).roundToInt().coerceIn(-128, 127)
                inputBuffer.put(byteIndex, quantized.toByte())
            }
            else -> throw IllegalArgumentException("Unsupported input type ${inputTensor.dataType()}")
        }
    }

    private fun detectCoordinateFormatFromOutput() {
        if (coordinateFormatChecked) return
        val rows = if (outputRowsLast) outputShape[1] else outputShape[2]
        for (row in 0 until rows) {
            var score = 0f
            var classId = -1
            if (endToEnd) {
                score = valueAt(row, 4, outputRowsLast)
                classId = valueAt(row, 5, outputRowsLast).roundToInt()
            } else {
                for (c in 0 until modelClassCount) {
                    val candidate = valueAt(row, 4 + c, outputRowsLast)
                    if (candidate > score) {
                        score = candidate
                        classId = c
                    }
                }
            }
            if (classId < 0 || classId >= labels.size || score < confidenceThresholdForClass(classId)) {
                continue
            }
            var maxCoordinate = 0f
            for (coordinate in 0 until 4) {
                maxCoordinate = max(maxCoordinate, abs(valueAt(row, coordinate, outputRowsLast)))
            }
            normalizedCoordinates = maxCoordinate <= 1.5f
            coordinateFormatChecked = true
            Log.d(
                TAG,
                "Output boxes use ${if (normalizedCoordinates) "normalized" else "640-pixel"} " +
                    "coordinates (sample max=$maxCoordinate)"
            )
            return
        }
    }

    private fun parseEndToEnd(
        width: Int,
        height: Int,
        scale: Float,
        padX: Float,
        padY: Float
    ): List<Detection> {
        val result = ArrayList<Detection>()
        val rows = if (outputRowsLast) outputShape[1] else outputShape[2]
        val coordMultiplier = if (normalizedCoordinates) MODEL_SIZE.toFloat() else 1f
        var row = 0
        while (row < rows && result.size < MAX_DETECTIONS) {
            logRowOnce(row, 6)
            val score = valueAt(row, 4, outputRowsLast)
            val classId = valueAt(row, 5, outputRowsLast).roundToInt()
            if (classId in labels.indices && score >= confidenceThresholdForClass(classId)) {
                val x1 = valueAt(row, 0, outputRowsLast) * coordMultiplier
                val y1 = valueAt(row, 1, outputRowsLast) * coordMultiplier
                val x2 = valueAt(row, 2, outputRowsLast) * coordMultiplier
                val y2 = valueAt(row, 3, outputRowsLast) * coordMultiplier
                addDetection(result, x1, y1, x2, y2, score, classId, width, height, scale, padX, padY)
            }
            row++
        }
        return result
    }

    private fun parseRaw(
        width: Int,
        height: Int,
        scale: Float,
        padX: Float,
        padY: Float
    ): List<Detection> {
        val candidates = ArrayList<Candidate>()
        val rows = if (outputRowsLast) outputShape[1] else outputShape[2]
        if (outputRowsLast) {
            for (row in 0 until rows) {
                logRowOnce(row, 5)
                var score = 0f
                var classId = -1
                for (c in 0 until modelClassCount) {
                    val candidate = valueAt(row, 4 + c, true)
                    if (candidate > score) {
                        score = candidate
                        classId = c
                    }
                }
                addRawCandidate(candidates, row, classId, score)
            }
        } else {
            val scores = classScoreScratch!!
            val ids = classIdScratch!!
            scores.fill(0f)
            ids.fill(-1)
            val floats = outputFloats
            val isFloat32 = outputTensor.dataType() == DataType.FLOAT32
            for (c in 0 until modelClassCount) {
                val baseIndex = (4 + c) * rows
                for (row in 0 until rows) {
                    val candidate = if (isFloat32 && floats != null) {
                        floats.get(baseIndex + row)
                    } else {
                        valueAt(row, 4 + c, false)
                    }
                    if (candidate > scores[row]) {
                        scores[row] = candidate
                        ids[row] = c
                    }
                }
            }
            for (row in 0 until rows) {
                logRowOnce(row, 5)
                addRawCandidate(candidates, row, ids[row], scores[row])
            }
        }

        candidates.sortWith { a, b -> b.score.compareTo(a.score) }
        val result = ArrayList<Detection>()
        val removed = BooleanArray(candidates.size)
        var i = 0
        while (i < candidates.size && result.size < MAX_DETECTIONS) {
            if (!removed[i]) {
                val a = candidates[i]
                addDetection(
                    result, a.x1, a.y1, a.x2, a.y2, a.score, a.classId,
                    width, height, scale, padX, padY
                )
                val nmsThreshold = if ("person".equals(labels[a.classId], ignoreCase = true)) {
                    PERSON_NMS_IOU_THRESHOLD
                } else {
                    NMS_IOU_THRESHOLD
                }
                for (j in (i + 1) until candidates.size) {
                    val b = candidates[j]
                    if (!removed[j] && a.classId == b.classId && iou(a, b) > nmsThreshold) {
                        removed[j] = true
                    }
                }
            }
            i++
        }
        return result
    }

    private fun addRawCandidate(
        candidates: MutableList<Candidate>,
        row: Int,
        classId: Int,
        score: Float
    ) {
        if (classId !in labels.indices || score < confidenceThresholdForClass(classId)) return
        val coordinateScale = if (normalizedCoordinates) MODEL_SIZE.toFloat() else 1f
        val cx = valueAt(row, 0, outputRowsLast) * coordinateScale
        val cy = valueAt(row, 1, outputRowsLast) * coordinateScale
        val w = valueAt(row, 2, outputRowsLast) * coordinateScale
        val h = valueAt(row, 3, outputRowsLast) * coordinateScale
        candidates.add(Candidate(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f, score, classId))
    }

    private fun addDetection(
        result: MutableList<Detection>,
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        score: Float,
        classId: Int,
        width: Int,
        height: Int,
        scale: Float,
        padX: Float,
        padY: Float
    ) {
        val left = clamp((x1 - padX) / scale, 0f, width.toFloat())
        val top = clamp((y1 - padY) / scale, 0f, height.toFloat())
        val right = clamp((x2 - padX) / scale, 0f, width.toFloat())
        val bottom = clamp((y2 - padY) / scale, 0f, height.toFloat())
        if (right > left && bottom > top) {
            result.add(Detection(RectF(left, top, right, bottom), classId, labels[classId], score))
        }
    }

    private fun valueAt(row: Int, column: Int, rowsLast: Boolean): Float {
        val index = if (rowsLast) row * outputShape[2] + column else column * outputShape[2] + row
        return when (outputTensor.dataType()) {
            DataType.FLOAT32 -> outputFloats!!.get(index)
            DataType.UINT8 -> ((outputBuffer.get(index).toInt() and 0xff) - outputZeroPoint) * outputScale
            DataType.INT8 -> (outputBuffer.get(index).toInt() - outputZeroPoint) * outputScale
            else -> throw IllegalArgumentException("Unsupported output type ${outputTensor.dataType()}")
        }
    }

    private fun confidenceThresholdForClass(classId: Int): Float =
        if ("person".equals(labels[classId], ignoreCase = true)) {
            PERSON_CONFIDENCE_THRESHOLD
        } else {
            CONFIDENCE_THRESHOLD
        }

    private fun logRowOnce(row: Int, fields: Int) {
        if (loggedRows || row >= 3) return
        val line = StringBuilder("Output row ").append(row).append(':')
        for (c in 0 until fields) line.append(' ').append(valueAt(row, c, outputRowsLast))
        Log.d(TAG, line.toString())
        val rows = if (outputRowsLast) outputShape[1] else outputShape[2]
        if (row == 2 || row == min(2, rows - 1)) loggedRows = true
    }

    override fun close() {
        interpreter.close()
        gpuDelegate?.close()
    }

    private class Candidate(
        val x1: Float,
        val y1: Float,
        val x2: Float,
        val y2: Float,
        val score: Float,
        val classId: Int
    )

    companion object {
        const val CONFIDENCE_THRESHOLD = 0.20f

        /** Lower cutoff to retain small, distant, angled, and partly occluded people. */
        const val PERSON_CONFIDENCE_THRESHOLD = 0.10f
        const val MAX_DETECTIONS = 30
        private const val TAG = "DrishtiDetector"
        private const val MODEL_SIZE = 640
        private const val NMS_IOU_THRESHOLD = 0.45f
        private const val PERSON_NMS_IOU_THRESHOLD = 0.55f

        private fun clamp(value: Float, low: Float, high: Float): Float =
            max(low, min(high, value))

        private fun iou(a: Candidate, b: Candidate): Float {
            val w = max(0f, min(a.x2, b.x2) - max(a.x1, b.x1))
            val h = max(0f, min(a.y2, b.y2) - max(a.y1, b.y1))
            val intersection = w * h
            val union = (a.x2 - a.x1) * (a.y2 - a.y1) + (b.x2 - b.x1) * (b.y2 - b.y1) - intersection
            return if (union <= 0f) 0f else intersection / union
        }

        private fun readLabels(context: Context, labelsAssetName: String): List<String> {
            val result = ArrayList<String>()
            BufferedReader(InputStreamReader(context.assets.open(labelsAssetName))).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (trimmed.isNotEmpty()) result.add(trimmed)
                }
            }
            require(result.isNotEmpty()) { "labels.txt must contain at least one class" }
            return result
        }

        private fun mapAsset(context: Context, name: String): MappedByteBuffer {
            context.assets.openFd(name).use { descriptor ->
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
