package com.example.drishtijava.ui.theme

import android.content.Context
import android.content.SharedPreferences
import com.example.drishtijava.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ThemeSettings(
    val themeMode: String = AppSettings.DEFAULT_APP_THEME,
    val dynamicColorEnabled: Boolean = AppSettings.DEFAULT_DYNAMIC_COLOR_ENABLED
)

/** Reactive wrapper around SharedPreferences theme keys for instant Compose theme updates. */
class ThemePreferencesStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(AppSettings.PREFERENCES, Context.MODE_PRIVATE)

    private val _themeSettings = MutableStateFlow(read())
    val themeSettings: StateFlow<ThemeSettings> = _themeSettings.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == AppSettings.APP_THEME || key == AppSettings.DYNAMIC_COLOR_ENABLED) {
            _themeSettings.value = read()
        }
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    private fun read(): ThemeSettings = ThemeSettings(
        themeMode = prefs.getString(AppSettings.APP_THEME, AppSettings.DEFAULT_APP_THEME)
            ?: AppSettings.DEFAULT_APP_THEME,
        dynamicColorEnabled = prefs.getBoolean(
            AppSettings.DYNAMIC_COLOR_ENABLED,
            AppSettings.DEFAULT_DYNAMIC_COLOR_ENABLED
        )
    )

    fun dispose() {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }
}
