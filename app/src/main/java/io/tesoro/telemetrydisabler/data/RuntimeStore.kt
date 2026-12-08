package io.tesoro.telemetrydisabler.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray

object RuntimeStore {
    const val PREFERENCES_NAME = "td_runtime_store"
    const val KEY_STATUS_PREFIX = "status_json_"
    const val KEY_EVENTS = "events_json"
    const val KEY_BLOCKED_COUNT = "blocked_count"
    const val KEY_SPOOF_COUNT = "spoof_count"
    const val KEY_HIDDEN_COUNT = "hidden_count"

    fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun clear(context: Context) {
        prefs(context).edit()
            .putString(KEY_EVENTS, "[]")
            .putInt(KEY_BLOCKED_COUNT, 0)
            .putInt(KEY_SPOOF_COUNT, 0)
            .putInt(KEY_HIDDEN_COUNT, 0)
            .apply()
    }

    fun pruneForCompact(context: Context) {
        val store = prefs(context)
        val array = runCatching { JSONArray(store.getString(KEY_EVENTS, "[]")) }
            .getOrElse { JSONArray() }
        val kept = JSONArray()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            if (LogPolicy.isEssential(item.optString("type"))) {
                kept.put(item)
            }
        }
        store.edit().putString(KEY_EVENTS, kept.toString()).apply()
    }
}