package com.example.drishtijava

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Base64
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.NoRouteToHostException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Result of a user-triggered Gemini scene analysis request. */
sealed interface SceneAnalysisResult {
    data class Success(val description: String) : SceneAnalysisResult
    data class Failure(val message: String) : SceneAnalysisResult
}

/** Sends a user-requested still image to the rate-limited backend proxy (no API key stored in APK). */
class GeminiSceneAnalyzer(
    context: Context,
    rawProxyUrl: String? = BuildConfig.GEMINI_PROXY_URL
) : AutoCloseable {
    fun interface Callback {
        fun onResult(result: SceneAnalysisResult)
    }

    private val appContext = context.applicationContext
    private val proxyUrl: String = rawProxyUrl?.trim().orEmpty()
    private val executor = Executors.newSingleThreadExecutor()
    private val dispatcher = executor.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    @Volatile
    private var activeConnection: HttpURLConnection? = null

    @Volatile
    private var closed: Boolean = false

    /** Copies the camera buffer briefly, then downscales, compresses, and uploads off the camera thread. */
    fun analyze(image: ImageProxy, language: SpeechLanguage, callback: Callback) {
        val frame = try {
            captureRgbaFrame(image)
        } catch (_: Exception) {
            callback.onResult(
                SceneAnalysisResult.Failure("Could not prepare the camera image. Please try again.")
            )
            return
        }
        if (closed) {
            callback.onResult(
                SceneAnalysisResult.Failure("Scene analysis is unavailable right now. Please try again.")
            )
            return
        }
        scope.launch {
            val result = analyzeFrame(frame, language)
            if (!closed) {
                callback.onResult(result)
            }
        }
    }

    suspend fun analyzeFrame(frame: RgbaFrame, language: SpeechLanguage): SceneAnalysisResult =
        withContext(dispatcher) {
            var bitmap: Bitmap? = null
            try {
                if (closed) {
                    return@withContext SceneAnalysisResult.Failure(
                        "Scene analysis is unavailable right now. Please try again."
                    )
                }
                val endpointUrl = validatedEndpointUrl()
                    ?: return@withContext SceneAnalysisResult.Failure(
                        if (proxyUrl.isEmpty()) {
                            "Gemini proxy is not configured yet. Set geminiProxyUrl in local.properties and rebuild."
                        } else {
                            "Gemini proxy URL must use HTTPS."
                        }
                    )
                if (!isNetworkAvailable()) {
                    return@withContext SceneAnalysisResult.Failure(
                        "No internet connection. Check Wi-Fi or mobile data and try again."
                    )
                }

                bitmap = frame.toBitmap(MAX_IMAGE_DIMENSION)
                val jpegBytes = encodeJpeg(bitmap).also {
                    bitmap.recycle()
                    bitmap = null
                }
                currentCoroutineContext().ensureActive()
                if (closed) {
                    return@withContext SceneAnalysisResult.Failure(
                        "Scene analysis was canceled. Please try again."
                    )
                }

                val description = withTimeout(REQUEST_TIMEOUT_MS) {
                    sendToProxy(endpointUrl, jpegBytes, language)
                }
                SceneAnalysisResult.Success(description)
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    activeConnection?.disconnect()
                    SceneAnalysisResult.Failure("Gemini timed out. Check your connection and try again.")
                } else {
                    throw e
                }
            } catch (_: SocketTimeoutException) {
                SceneAnalysisResult.Failure("Gemini timed out. Check your connection and try again.")
            } catch (e: ApiException) {
                SceneAnalysisResult.Failure(e.message ?: "Gemini request failed. Please try again.")
            } catch (e: Exception) {
                SceneAnalysisResult.Failure(
                    if (hasNetworkCause(e)) {
                        "No internet connection. Check Wi-Fi or mobile data and try again."
                    } else {
                        "Could not connect to Gemini. Check your internet connection and try again."
                    }
                )
            } finally {
                if (bitmap != null && !bitmap!!.isRecycled) {
                    bitmap!!.recycle()
                }
            }
        }

    private fun validatedEndpointUrl(): URL? {
        if (proxyUrl.isEmpty()) return null
        val url = try {
            URL(proxyUrl)
        } catch (_: Exception) {
            return null
        }
        if (url.protocol.equals("https", ignoreCase = true)) return url
        val localDebugHost = BuildConfig.DEBUG &&
            url.protocol.equals("http", ignoreCase = true) &&
            (url.host == "10.0.2.2" || url.host == "localhost" || url.host == "127.0.0.1")
        return if (localDebugHost) url else null
    }

    private fun encodeJpeg(bitmap: Bitmap): ByteArray {
        val stream = ByteArrayOutputStream()
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)) {
            throw IOException("Could not encode camera image")
        }
        return stream.toByteArray()
    }

    private suspend fun sendToProxy(
        endpointUrl: URL,
        jpegBytes: ByteArray,
        language: SpeechLanguage
    ): String {
        val payload = JSONObject()
            .put("mimeType", "image/jpeg")
            .put("language", languageCodeFor(language))
            .put("imageBase64", Base64.encodeToString(jpegBytes, Base64.NO_WRAP))

        val connection = endpointUrl.openConnection() as HttpURLConnection
        activeConnection = connection
        try {
            if (closed) throw IOException("Analysis canceled")
            currentCoroutineContext().ensureActive()
            connection.requestMethod = "POST"
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            val requestBytes = payload.toString().toByteArray(StandardCharsets.UTF_8)
            connection.setFixedLengthStreamingMode(requestBytes.size)
            connection.outputStream.use { output ->
                output.write(requestBytes)
            }

            val responseCode = connection.responseCode
            val responseStream = if (responseCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val responseText = responseStream?.let { readLimited(it) } ?: ""
            if (responseCode !in 200..299) {
                throw ApiException(errorForStatus(responseCode))
            }
            return try {
                extractDescription(responseText)
            } catch (_: JSONException) {
                throw ApiException("Gemini returned an unreadable response. Please try again.")
            }
        } finally {
            activeConnection = null
            connection.disconnect()
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val manager = appContext.getSystemService(ConnectivityManager::class.java) ?: return true
        val activeNetwork = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
    }

    private fun captureRgbaFrame(image: ImageProxy): RgbaFrame {
        val plane = image.planes[0]
        val width = image.width
        val height = image.height
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride
        val rotation = image.imageInfo.rotationDegrees
        val byteCount = Math.multiplyExact(rowStride, height)
        val source = plane.buffer.duplicate()
        source.clear()
        if (source.remaining() < byteCount) {
            throw IOException("Camera image buffer is incomplete")
        }
        val rgba = ByteArray(byteCount)
        source.get(rgba)
        return RgbaFrame(rgba, width, height, rowStride, pixelStride, rotation)
    }

    class RgbaFrame(
        private val rgba: ByteArray,
        private val sourceWidth: Int,
        private val sourceHeight: Int,
        private val rowStride: Int,
        private val pixelStride: Int,
        rawRotation: Int
    ) {
        private val rotation: Int = ((rawRotation % 360) + 360) % 360

        fun toBitmap(maxDimension: Int): Bitmap {
            val uprightWidth = if (rotation == 90 || rotation == 270) sourceHeight else sourceWidth
            val uprightHeight = if (rotation == 90 || rotation == 270) sourceWidth else sourceHeight
            val resize = min(1f, maxDimension / max(uprightWidth, uprightHeight).toFloat())
            val outputWidth = max(1, (uprightWidth * resize).roundToInt())
            val outputHeight = max(1, (uprightHeight * resize).roundToInt())
            val scaleX = outputWidth / uprightWidth.toFloat()
            val scaleY = outputHeight / uprightHeight.toFloat()
            val pixels = IntArray(outputWidth * outputHeight)
            for (y in 0 until outputHeight) {
                val uy = min(uprightHeight - 1, ((y + 0.5f) / scaleY).roundToInt())
                for (x in 0 until outputWidth) {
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
                    val red = rgba[offset].toInt() and 0xff
                    val green = rgba[offset + 1].toInt() and 0xff
                    val blue = rgba[offset + 2].toInt() and 0xff
                    pixels[y * outputWidth + x] = (0xff shl 24) or (red shl 16) or (green shl 8) or blue
                }
            }
            return Bitmap.createBitmap(pixels, outputWidth, outputHeight, Bitmap.Config.ARGB_8888)
        }
    }

    override fun close() {
        closed = true
        activeConnection?.disconnect()
        scope.cancel()
        executor.shutdownNow()
    }

    private class ApiException(message: String) : IOException(message)

    companion object {
        private const val MAX_IMAGE_DIMENSION = 1024
        private const val JPEG_QUALITY = 80
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 25_000
        private const val REQUEST_TIMEOUT_MS = 28_000L
        private const val MAX_RESPONSE_BYTES = 128 * 1024

        private fun languageCodeFor(language: SpeechLanguage): String = when (language) {
            SpeechLanguage.HINDI -> "hi"
            SpeechLanguage.MARATHI -> "mr"
            SpeechLanguage.ENGLISH -> "en"
        }

        private fun readLimited(stream: InputStream): String {
            stream.use { input ->
                ByteArrayOutputStream().use { output ->
                    val buffer = ByteArray(4096)
                    var total = 0
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        total += read
                        if (total > MAX_RESPONSE_BYTES) {
                            throw IOException("Gemini response was too large")
                        }
                        output.write(buffer, 0, read)
                    }
                    return output.toString(StandardCharsets.UTF_8.name())
                }
            }
        }

        private fun extractDescription(responseText: String): String {
            val response = JSONObject(responseText)
            var result = response.optString("description", "")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (result.isEmpty()) {
                throw ApiException("Gemini returned no scene description. Please try again.")
            }
            if (result.length > 600) {
                result = result.substring(0, 597).trim() + "…"
            }
            return result
        }

        private fun errorForStatus(status: Int): String = when {
            status == 413 -> "Camera image was too large. Please try again."
            status == 422 -> "Gemini could not describe this image due to safety filters. Try another view."
            status == 429 -> "Gemini's request limit was reached. Please try again later."
            status == 503 -> "Gemini proxy is not configured on the server yet."
            status == 504 -> "Gemini timed out. Check your connection and try again."
            status >= 500 -> "Gemini is temporarily unavailable. Please try again later."
            else -> "Gemini request failed (HTTP $status). Please try again."
        }

        private fun hasNetworkCause(error: Throwable): Boolean {
            var current: Throwable? = error
            var depth = 0
            while (current != null && depth < 8) {
                if (current is UnknownHostException ||
                    current is ConnectException ||
                    current is NoRouteToHostException ||
                    current is SocketException
                ) {
                    return true
                }
                val msg = current.message.orEmpty().lowercase()
                if (msg.contains("unable to resolve host") ||
                    msg.contains("failed to connect") ||
                    msg.contains("network is unreachable") ||
                    msg.contains("software caused connection abort")
                ) {
                    return true
                }
                current = current.cause
                depth++
            }
            return false
        }
    }
}
