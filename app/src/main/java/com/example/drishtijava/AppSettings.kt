package com.example.drishtijava

/** Shared preference keys used by the camera and settings screens. */
object AppSettings {
    const val PREFERENCES = "camera_preferences"
    const val APP_THEME = "app_theme"
    const val APP_THEME_SYSTEM = "system"
    const val APP_THEME_LIGHT = "light"
    const val APP_THEME_DARK = "dark"
    const val DEFAULT_APP_THEME = APP_THEME_SYSTEM
    const val DYNAMIC_COLOR_ENABLED = "dynamic_color_enabled"
    const val DEFAULT_DYNAMIC_COLOR_ENABLED = false
    const val AUTO_TORCH_ENABLED = "auto_torch_enabled"
    const val POCKET_TOUCH_LOCK_ENABLED = "pocket_touch_lock_enabled"
    const val DEFAULT_POCKET_TOUCH_LOCK_ENABLED = true
    const val VOICE_ALERTS_ENABLED = "voice_alerts_enabled"
    const val SPEECH_LANGUAGE = "speech_language"
    const val DEFAULT_SPEECH_LANGUAGE = "en"
    const val BACKGROUND_PROMPT_SHOWN = "background_detection_prompt_shown"
    const val NOTIFICATION_PERMISSION_PROMPTED = "notification_permission_prompted"
    const val CAMERA_DARKNESS_THRESHOLD = "rear_camera_darkness_luminance"
    const val DEFAULT_CAMERA_DARKNESS_THRESHOLD = 15
    const val HAPTICS_ENABLED = "haptics_enabled"
    const val DEFAULT_HAPTICS_ENABLED = true
    const val HAPTICS_INTENSITY = "haptics_intensity"
    const val HAPTICS_INTENSITY_LOW = "low"
    const val HAPTICS_INTENSITY_MEDIUM = "medium"
    const val HAPTICS_INTENSITY_HIGH = "high"
    const val DEFAULT_HAPTICS_INTENSITY = HAPTICS_INTENSITY_HIGH
    const val HAPTICS_URGENT_ONLY = "haptics_urgent_only"
    const val DEFAULT_HAPTICS_URGENT_ONLY = false
}
