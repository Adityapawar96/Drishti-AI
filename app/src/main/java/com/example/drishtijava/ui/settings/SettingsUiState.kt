package com.example.drishtijava.ui.settings

import androidx.compose.runtime.Immutable
import com.example.drishtijava.AppSettings
import com.example.drishtijava.SpeechLanguage

@Immutable
data class SettingsUiState(
    val themeMode: String = AppSettings.DEFAULT_APP_THEME,
    val dynamicColorEnabled: Boolean = AppSettings.DEFAULT_DYNAMIC_COLOR_ENABLED,
    val speechLanguage: SpeechLanguage = SpeechLanguage.ENGLISH,
    val voiceAlertsEnabled: Boolean = true,
    val hapticsEnabled: Boolean = AppSettings.DEFAULT_HAPTICS_ENABLED,
    val hapticsIntensity: String = AppSettings.DEFAULT_HAPTICS_INTENSITY,
    val hapticsUrgentOnly: Boolean = AppSettings.DEFAULT_HAPTICS_URGENT_ONLY,
    val autoTorchEnabled: Boolean = true,
    val pocketTouchLockEnabled: Boolean = AppSettings.DEFAULT_POCKET_TOUCH_LOCK_ENABLED,
    val pocketTouchLockAvailable: Boolean = true,
    val cameraBrightnessThreshold: Int = AppSettings.DEFAULT_CAMERA_DARKNESS_THRESHOLD,
    val showHelpDialog: Boolean = false,
    val showBackgroundGuidanceDialog: Boolean = false
)
