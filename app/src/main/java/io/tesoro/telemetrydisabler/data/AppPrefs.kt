package io.tesoro.telemetrydisabler.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONObject

class AppPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    var hidePreinstalledApps: Boolean
        get() = prefs.getBoolean(KEY_HIDE_PREINSTALLED, false)
        set(value) = prefs.edit { putBoolean(KEY_HIDE_PREINSTALLED, value) }

    fun modeFor(profile: TargetProfile): TargetMode = modeFor(profile.packageName)

    fun modeFor(packageName: String): TargetMode {
        val value = prefs.getString(KEY_MODE_PREFIX + packageName, null)
        return TargetMode.fromWire(value)
    }

    fun setMode(profile: TargetProfile, mode: TargetMode) {
        prefs.edit { putString(KEY_MODE_PREFIX + profile.packageName, mode.wire) }
    }

    fun resetAllModesToOff() {
        prefs.edit {
            TargetProfiles.ALL.forEach {
                putString(KEY_MODE_PREFIX + it.packageName, TargetMode.OFF.wire)
            }
            putBoolean(KEY_MODES_RESET_V2, true)
            remove(KEY_LEGACY_MODE)
        }
    }

    fun initTargetModes() {
        if (prefs.getBoolean(KEY_MODES_RESET_V2, false)) return
        resetAllModesToOff()
    }

    fun register(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun configJson(): String {
        val modes = JSONObject()
        TargetProfiles.ALL.forEach { profile ->
            modes.put(profile.packageName, modeFor(profile).wire)
        }
        return JSONObject().apply {
            put("modes", modes)
            put("hide_preinstalled", hidePreinstalledApps)
        }.toString()
    }

    companion object {
        private const val FILE_NAME = "td_settings"
        private const val KEY_LEGACY_MODE = "mode"
        private const val KEY_MODE_PREFIX = "mode_"
        private const val KEY_MODES_RESET_V2 = "modes_reset_v2"
        private const val KEY_HIDE_PREINSTALLED = "hide_preinstalled"
    }
}
