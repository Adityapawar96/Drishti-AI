package com.example.drishtijava

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate

/** Applies the saved app appearance using AppCompat's DayNight mode support. */
object AppTheme {
    @JvmStatic
    fun applySavedMode(context: Context) {
        val preferences = context.getSharedPreferences(AppSettings.PREFERENCES, Context.MODE_PRIVATE)
        val selected = preferences.getString(AppSettings.APP_THEME, AppSettings.DEFAULT_APP_THEME)
        val mode = when (selected) {
            AppSettings.APP_THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            AppSettings.APP_THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        AppCompatDelegate.setDefaultNightMode(mode)
    }
}
