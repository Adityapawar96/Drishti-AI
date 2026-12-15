package com.example.drishtijava

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Lightweight accessibility haptics. All vibrator operations are dispatched on the main thread. */
@Suppress("DEPRECATION") // Keep API 29-32 compatibility for vibrator attributes.
class HapticAlertManager(context: Context) : AutoCloseable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val preferences: SharedPreferences
    private val vibrator: Vibrator?
    private val policy = HapticAlertPolicy()

    @Volatile
    var isEnabled: Boolean = false
        private set

    @Volatile
    private var urgentOnly: Boolean = false

    @Volatile
    private var intensity: String? = null

    private var closed: Boolean = false

    init {
        val appContext = context.applicationContext
        preferences = appContext.getSharedPreferences(AppSettings.PREFERENCES, Context.MODE_PRIVATE)
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        reloadPreferences()
    }

    fun reloadPreferences() {
        val wasEnabled = isEnabled
        isEnabled = preferences.getBoolean(AppSettings.HAPTICS_ENABLED, AppSettings.DEFAULT_HAPTICS_ENABLED)
        urgentOnly = preferences.getBoolean(
            AppSettings.HAPTICS_URGENT_ONLY,
            AppSettings.DEFAULT_HAPTICS_URGENT_ONLY
        )
        intensity = preferences.getString(
            AppSettings.HAPTICS_INTENSITY,
            AppSettings.DEFAULT_HAPTICS_INTENSITY
        )
        if (wasEnabled && !isEnabled) cancel()
    }

    /** Play an event haptic without waiting for the camera or inference thread. */
    @JvmOverloads
    fun play(pattern: HapticPattern?, proximityScale: Float = 1f): Boolean {
        if (pattern == null || !isEnabled ||
            (urgentOnly && isDetectionCue(pattern) && pattern.priority() < HapticPattern.POTHOLE.priority())
        ) {
            return false
        }
        return dispatch(pattern, proximityScale, test = false)
    }

    /** Explicit test action: honors the main on/off switch but bypasses urgent-only and cooldowns. */
    fun playForTest(pattern: HapticPattern?): Boolean {
        if (pattern == null || !isEnabled) return false
        return dispatch(pattern, 1f, test = true)
    }

    private fun dispatch(pattern: HapticPattern, proximityScale: Float, test: Boolean): Boolean {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return playOnMain(pattern, proximityScale, test)
        }
        scope.launch { playOnMain(pattern, proximityScale, test) }
        return true
    }

    private fun playOnMain(pattern: HapticPattern, proximityScale: Float, test: Boolean): Boolean {
        val activeVibrator = vibrator
        if (closed || !isEnabled || activeVibrator == null || !activeVibrator.hasVibrator()) {
            return false
        }
        if (!test) {
            val decision = policy.request(pattern, SystemClock.elapsedRealtime())
            if (!decision.accepted) return false
            if (decision.cancelExisting) activeVibrator.cancel()
        } else {
            // Test buttons always demonstrate the selected shape and do not enter alert arbitration.
            activeVibrator.cancel()
            policy.cancelActive()
        }

        val timings = pattern.timingsMs()
        val effect = if (activeVibrator.hasAmplitudeControl()) {
            val amplitudes = scaledAmplitudes(pattern, proximityScale)
            VibrationEffect.createWaveform(timings, amplitudes, -1)
        } else {
            // Devices without amplitude control still get the exact pulse and pause timings.
            VibrationEffect.createWaveform(timings, -1)
        }

        return try {
            if (Build.VERSION.SDK_INT >= 33) {
                val attributes = VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ACCESSIBILITY)
                    .build()
                activeVibrator.vibrate(effect, attributes)
            } else {
                val attributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                activeVibrator.vibrate(effect, attributes)
            }
            true
        } catch (error: RuntimeException) {
            Log.w(TAG, "Could not play vibration pattern $pattern", error)
            policy.cancelActive()
            false
        }
    }

    private fun scaledAmplitudes(pattern: HapticPattern, proximityScale: Float): IntArray {
        val intensityScale = when (intensity) {
            AppSettings.HAPTICS_INTENSITY_LOW -> 0.58f
            AppSettings.HAPTICS_INTENSITY_MEDIUM -> 0.78f
            else -> 1f
        }
        val proximity = if (pattern == HapticPattern.OBSTACLE_NEAR) {
            proximityScale.coerceIn(0.65f, 1f)
        } else {
            1f
        }
        val amplitudes = pattern.amplitudes()
        for (i in amplitudes.indices) {
            if (amplitudes[i] > 0) {
                amplitudes[i] = (amplitudes[i] * intensityScale * proximity).roundToInt().coerceIn(1, 255)
            }
        }
        return amplitudes
    }

    fun cancel() {
        val action = {
            try {
                if (vibrator != null && vibrator.hasVibrator()) vibrator.cancel()
            } catch (error: RuntimeException) {
                Log.w(TAG, "Could not cancel vibration", error)
            }
            policy.cancelActive()
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            action()
        } else {
            scope.launch { action() }
        }
    }

    override fun close() {
        closed = true
        cancel()
        scope.cancel()
    }

    companion object {
        private const val TAG = "DrishtiHaptics"

        private fun isDetectionCue(pattern: HapticPattern): Boolean =
            pattern == HapticPattern.URGENT_OBSTACLE ||
                pattern == HapticPattern.OBSTACLE_NEAR ||
                pattern == HapticPattern.POTHOLE ||
                pattern == HapticPattern.KNOWN_PERSON
    }
}
