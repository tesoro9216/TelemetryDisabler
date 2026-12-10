package io.tesoro.telemetrydisabler

import android.app.Application
import android.os.UserManager
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.color.DynamicColors

class TelemetryDisablerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        DynamicColors.applyToActivitiesIfAvailable(this)
        if (getSystemService(UserManager::class.java)?.isUserUnlocked == true) {
            AppInitializer.init(this)
        }
    }
}