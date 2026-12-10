package io.tesoro.telemetrydisabler.data

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import org.json.JSONObject

class RuntimeProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val context = context ?: return null
        if (!isTrustedCaller()) return null
        when (method) {
            METHOD_STATUS -> {
                val status = extras?.getString(EXTRA_JSON) ?: return null
                if (status.length > MAX_STATUS_CHARS) return null
                val app = runCatching { JSONObject(status).optString("app") }.getOrNull()
                if (app.isNullOrBlank() || !TargetProfiles.isSupported(app)) return null
                RuntimeStore.putStatus(context, app, status)
                context.contentResolver.notifyChange(RuntimeStore.statusUri(context), null)
            }
            METHOD_EVENT -> {
                val raw = extras?.getString(EXTRA_JSON) ?: return null
                val item = runCatching { JSONObject(raw) }.getOrNull() ?: return null
                val app = item.optString("app")
                if (app.isBlank() || !TargetProfiles.isSupported(app)) return null
                val type = item.optString("type").takeIf { it.isNotBlank() } ?: return null
                val inserted = RuntimeStore.insertEvent(
                    context = context,
                    eventId = item.optString("id").takeIf { it.isNotBlank() },
                    time = item.optLong("t", System.currentTimeMillis()),
                    type = type,
                    appPackage = app,
                    host = item.optString("host").takeIf { it.isNotBlank() },
                    message = item.optString("msg")
                )
                if (inserted) {
                    context.contentResolver.notifyChange(RuntimeStore.eventsUri(context), null)
                }
            }
            METHOD_CLEAR -> RuntimeStore.clear(context)
        }
        return Bundle.EMPTY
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
        private const val MAX_STATUS_CHARS = 32 * 1024
    }
}