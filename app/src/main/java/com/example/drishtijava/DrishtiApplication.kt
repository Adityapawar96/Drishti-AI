package com.example.drishtijava

import android.app.Application

/** Sets the saved theme before any activity is created. */
class DrishtiApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppTheme.applySavedMode(this)
    }
}
