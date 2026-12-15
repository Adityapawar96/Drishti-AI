package com.example.drishtijava.ui.settings

import android.app.Application
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.lifecycle.AndroidViewModel
import com.example.drishtijava.AppSettings
import com.example.drishtijava.AppTheme
import com.example.drishtijava.SpeechLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences(AppSettings.PREFERENCES, Context.MODE_PRIVATE)
    private val pocketLockAvailable: Boolean = run {
        val manager = application.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        manager?.getDefaultSensor(Sensor.TYPE_PROXIMITY) != null
    }

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private fun loadInitialState(): SettingsUiState = SettingsUiState(
        themeMode = prefs.getString(AppSettings.APP_THEME, AppSettings.DEFAULT_APP_THEME)
            ?: AppSettings.DEFAULT_APP_THEME,
        dynamicColorEnabled = prefs.getBoolean(
            AppSettings.DYNAMIC_COLOR_ENABLED,
            AppSettings.DEFAULT_DYNAMIC_COLOR_ENABLED
        ),
        speechLanguage = SpeechLanguage.fromPreference(
            prefs.getString(AppSettings.SPEECH_LANGUAGE, AppSettings.DEFAULT_SPEECH_LANGUAGE)
        ),
        voiceAlertsEnabled = prefs.getBoolean(AppSettings.VOICE_ALERTS_ENABLED, true),
        hapticsEnabled = prefs.getBoolean(
            AppSettings.HAPTICS_ENABLED,
            AppSettings.DEFAULT_HAPTICS_ENABLED
        ),
        hapticsIntensity = prefs.getString(
            AppSettings.HAPTICS_INTENSITY,
            AppSettings.DEFAULT_HAPTICS_INTENSITY
        ) ?: AppSettings.DEFAULT_HAPTICS_INTENSITY,
        hapticsUrgentOnly = prefs.getBoolean(
            AppSettings.HAPTICS_URGENT_ONLY,
            AppSettings.DEFAULT_HAPTICS_URGENT_ONLY
        ),
        autoTorchEnabled = prefs.getBoolean(AppSettings.AUTO_TORCH_ENABLED, true),
        pocketTouchLockEnabled = prefs.getBoolean(
            AppSettings.POCKET_TOUCH_LOCK_ENABLED,
            AppSettings.DEFAULT_POCKET_TOUCH_LOCK_ENABLED
        ),
        pocketTouchLockAvailable = pocketLockAvailable,
        cameraBrightnessThreshold = prefs.getInt(
            AppSettings.CAMERA_DARKNESS_THRESHOLD,
            AppSettings.DEFAULT_CAMERA_DARKNESS_THRESHOLD
        )
    )

    fun setThemeMode(mode: String) {
        prefs.edit().putString(AppSettings.APP_THEME, mode).apply()
        AppTheme.applySavedMode(getApplication())
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(AppSettings.DYNAMIC_COLOR_ENABLED, enabled).apply()
        _uiState.update { it.copy(dynamicColorEnabled = enabled) }
    }

    fun setSpeechLanguage(language: SpeechLanguage) {
        prefs.edit().putString(AppSettings.SPEECH_LANGUAGE, language.preferenceValue).apply()
        _uiState.update { it.copy(speechLanguage = language) }
    }

    fun setVoiceAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(AppSettings.VOICE_ALERTS_ENABLED, enabled).apply()
        _uiState.update { it.copy(voiceAlertsEnabled = enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(AppSettings.HAPTICS_ENABLED, enabled).apply()
        _uiState.update { it.copy(hapticsEnabled = enabled) }
    }

    fun setHapticsIntensity(intensity: String) {
        prefs.edit().putString(AppSettings.HAPTICS_INTENSITY, intensity).apply()
        _uiState.update { it.copy(hapticsIntensity = intensity) }
    }

    fun setHapticsUrgentOnly(urgentOnly: Boolean) {
        prefs.edit().putBoolean(AppSettings.HAPTICS_URGENT_ONLY, urgentOnly).apply()
        _uiState.update { it.copy(hapticsUrgentOnly = urgentOnly) }
    }

    fun setAutoTorchEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(AppSettings.AUTO_TORCH_ENABLED, enabled).apply()
        _uiState.update { it.copy(autoTorchEnabled = enabled) }
    }

    fun setPocketTouchLockEnabled(enabled: Boolean) {
        if (!pocketLockAvailable) return
        prefs.edit().putBoolean(AppSettings.POCKET_TOUCH_LOCK_ENABLED, enabled).apply()
        _uiState.update { it.copy(pocketTouchLockEnabled = enabled) }
    }

    fun updateCameraThresholdPreview(value: Int) {
        val clamped = value.coerceIn(0, 255)
        _uiState.update { it.copy(cameraBrightnessThreshold = clamped) }
    }

    fun commitCameraThreshold() {
        prefs.edit().putInt(
            AppSettings.CAMERA_DARKNESS_THRESHOLD,
            _uiState.value.cameraBrightnessThreshold
        ).apply()
    }

    fun resetCameraThreshold() {
        updateCameraThresholdPreview(AppSettings.DEFAULT_CAMERA_DARKNESS_THRESHOLD)
        commitCameraThreshold()
    }

    fun showHelpDialog() {
        _uiState.update { it.copy(showHelpDialog = true) }
    }

    fun dismissHelpDialog() {
        _uiState.update { it.copy(showHelpDialog = false) }
    }

    fun showBackgroundGuidanceDialog() {
        _uiState.update { it.copy(showBackgroundGuidanceDialog = true) }
    }

    fun dismissBackgroundGuidanceDialog() {
        _uiState.update { it.copy(showBackgroundGuidanceDialog = false) }
    }
}
