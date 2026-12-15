package com.example.drishtijava

import java.util.Locale

/** Languages supported by offline speech alerts. */
enum class SpeechLanguage(
    val preferenceValue: String,
    val locale: Locale
) {
    ENGLISH("en", Locale.ENGLISH),
    HINDI("hi", Locale.forLanguageTag("hi-IN")),
    MARATHI("mr", Locale.forLanguageTag("mr-IN"));

    companion object {
        @JvmStatic
        fun fromPreference(value: String?): SpeechLanguage = when {
            HINDI.preferenceValue.equals(value, ignoreCase = true) -> HINDI
            MARATHI.preferenceValue.equals(value, ignoreCase = true) -> MARATHI
            else -> ENGLISH
        }
    }
}
