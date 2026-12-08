package io.tesoro.telemetrydisabler

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.color.DynamicColors
import io.tesoro.telemetrydisabler.data.AppPrefs
import io.tesoro.telemetrydisabler.data.RemoteBridge

class TelemetryDisablerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        DynamicColors.applyToActivitiesIfAvailable(this)
        AppPrefs(this).initTargetModes()
        RemoteBridge.init(this)
    }
}
