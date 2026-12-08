package io.tesoro.telemetrydisabler.data

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import org.json.JSONArray
import org.json.JSONObject

class RuntimeProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        if (!isTrustedCaller()) return null
        val context = context ?: return null
        val prefs = RuntimeStore.prefs(context)
        when (method) {
            METHOD_STATUS -> {
                val status = extras?.getString(EXTRA_JSON) ?: return null
                val app = runCatching { JSONObject(status).optString("app") }.getOrNull()
                if (app.isNullOrBlank() || !TargetProfiles.isSupported(app)) return null
                prefs.edit().putString(RuntimeStore.KEY_STATUS_PREFIX + app, status).apply()
            }
            METHOD_EVENT -> {
                val event = extras?.getString(EXTRA_JSON) ?: return null
                appendEvent(prefs, event)
            }
            METHOD_CLEAR -> RuntimeStore.clear(context)
        }
        return Bundle.EMPTY
    }

    private fun appendEvent(prefs: android.content.SharedPreferences, raw: String) {
        val item = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val type = item.optString("type")
        val ctx = context ?: return
        if (AppPrefs(ctx).compactLogs && !LogPolicy.isEssential(type)) {
            return
        }
        val events = runCatching {
            JSONArray(prefs.getString(RuntimeStore.KEY_EVENTS, "[]"))
        }.getOrElse { JSONArray() }
        events.put(item)
        while (events.length() > MAX_EVENTS) {
            events.remove(0)
        }

        val editor = prefs.edit()
            .putString(RuntimeStore.KEY_EVENTS, events.toString())
        when (type) {
            "SPOOF" -> editor.putInt(
                RuntimeStore.KEY_SPOOF_COUNT,
                prefs.getInt(RuntimeStore.KEY_SPOOF_COUNT, 0) + 1
            )
            "BLOCK", "NETWORK" -> editor.putInt(
                RuntimeStore.KEY_BLOCKED_COUNT,
                prefs.getInt(RuntimeStore.KEY_BLOCKED_COUNT, 0) + 1
            )
            "REDACT" -> editor.putInt(
                RuntimeStore.KEY_HIDDEN_COUNT,
                prefs.getInt(RuntimeStore.KEY_HIDDEN_COUNT, 0) + 1
            )
        }
        editor.apply()
    }

    private fun isTrustedCaller(): Boolean {
        val ctx = context ?: return false
        val callerUid = Binder.getCallingUid()
        val packages = ctx.packageManager.getPackagesForUid(callerUid) ?: return false
        return packages.any { TargetProfiles.isSupported(it) }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    companion object {
        const val AUTHORITY_SUFFIX = ".runtime"
        private const val METHOD_STATUS = "status"
        private const val METHOD_EVENT = "event"
        private const val METHOD_CLEAR = "clear"
        private const val EXTRA_JSON = "json"
        private const val MAX_EVENTS = 200
    }
}