package com.example.drishtijava.ui.haptics

import android.app.Application
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import com.example.drishtijava.AppSettings
import com.example.drishtijava.HapticAlertManager
import com.example.drishtijava.HapticPattern
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Immutable
data class HapticTestUiState(
    val lastPlayedPattern: HapticPattern? = null,
    val hapticsUnavailable: Boolean = false,
    val intensity: String = AppSettings.DEFAULT_HAPTICS_INTENSITY,
    val urgentOnly: Boolean = AppSettings.DEFAULT_HAPTICS_URGENT_ONLY
)

class HapticTestViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences(AppSettings.PREFERENCES, Context.MODE_PRIVATE)
    private val hapticManager = HapticAlertManager(application)
    private val _uiState = MutableStateFlow(readState())
    val uiState: StateFlow<HapticTestUiState> = _uiState.asStateFlow()

    private fun readState(): HapticTestUiState = HapticTestUiState(
        intensity = prefs.getString(
            AppSettings.HAPTICS_INTENSITY,
            AppSettings.DEFAULT_HAPTICS_INTENSITY
        ) ?: AppSettings.DEFAULT_HAPTICS_INTENSITY,
        urgentOnly = prefs.getBoolean(
            AppSettings.HAPTICS_URGENT_ONLY,
            AppSettings.DEFAULT_HAPTICS_URGENT_ONLY
        )
    )

    fun reloadPreferences() {
        hapticManager.reloadPreferences()
        _uiState.update {
            it.copy(
                intensity = prefs.getString(
                    AppSettings.HAPTICS_INTENSITY,
                    AppSettings.DEFAULT_HAPTICS_INTENSITY
                ) ?: AppSettings.DEFAULT_HAPTICS_INTENSITY,
                urgentOnly = prefs.getBoolean(
                    AppSettings.HAPTICS_URGENT_ONLY,
                    AppSettings.DEFAULT_HAPTICS_URGENT_ONLY
                )
            )
        }
    }

    fun playPattern(pattern: HapticPattern) {
        reloadPreferences()
        val played = hapticManager.playForTest(pattern)
        _uiState.update {
            it.copy(
                lastPlayedPattern = if (played) pattern else null,
                hapticsUnavailable = !played
            )
        }
    }

    fun cancelVibration() {
        hapticManager.cancel()
    }

    override fun onCleared() {
        hapticManager.close()
        super.onCleared()
    }
}
