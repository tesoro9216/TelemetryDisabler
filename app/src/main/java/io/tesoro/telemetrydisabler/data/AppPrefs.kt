package io.tesoro.telemetrydisabler.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

class AppPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    var compactLogs: Boolean
        get() = prefs.getBoolean(KEY_COMPACT_LOGS, false)
        set(value) = prefs.edit().putBoolean(KEY_COMPACT_LOGS, value).apply()

    var hidePreinstalledApps: Boolean
        get() = prefs.getBoolean(KEY_HIDE_PREINSTALLED, false)
        set(value) = prefs.edit().putBoolean(KEY_HIDE_PREINSTALLED, value).apply()

    fun modeFor(profile: TargetProfile): TargetMode = modeFor(profile.packageName)

    fun modeFor(packageName: String): TargetMode {
        val value = prefs.getString(KEY_MODE_PREFIX + packageName, null)
        return TargetMode.fromWire(value)
    }

    fun setMode(profile: TargetProfile, mode: TargetMode) {
        prefs.edit().putString(KEY_MODE_PREFIX + profile.packageName, mode.wire).apply()
    }

    fun resetAllModesToOff() {
        val editor = prefs.edit()
        TargetProfiles.ALL.forEach {
            editor.putString(KEY_MODE_PREFIX + it.packageName, TargetMode.OFF.wire)
        }
        editor.putBoolean(KEY_MODES_RESET_V2, true)
        editor.remove(KEY_LEGACY_MODE)
        editor.apply()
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
            put("compact_logs", compactLogs)
            put("hide_preinstalled", hidePreinstalledApps)
        }.toString()
    }

    companion object {
        private const val FILE_NAME = "td_settings"
        private const val KEY_LEGACY_MODE = "mode"
        private const val KEY_MODE_PREFIX = "mode_"
        private const val KEY_MODES_RESET_V2 = "modes_reset_v2"
        private const val KEY_COMPACT_LOGS = "compact_logs"
        private const val KEY_HIDE_PREINSTALLED = "hide_preinstalled"
    }
}