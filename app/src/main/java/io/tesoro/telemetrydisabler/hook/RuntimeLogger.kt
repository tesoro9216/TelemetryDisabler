package io.tesoro.telemetrydisabler.hook

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.util.Log
import io.github.libxposed.api.XposedModule
import io.tesoro.telemetrydisabler.data.LogPolicy
import org.json.JSONObject

class RuntimeLogger(
    private val module: XposedModule,
    private val contextProvider: () -> Context?,
    private val authority: String,
    private val targetPackage: String
) {
    @Volatile
    private var compactLogs = false

    fun updateCompactLogs(value: Boolean) {
        compactLogs = value
    }

    fun status(statusJson: String) {
        send("status", statusJson)
    }

    fun debug(message: String) {
        if (compactLogs) return
        module.log(Log.INFO, TAG, message)
    }

    fun install(message: String) {
        event("INSTALL", null, message)
    }

    fun spoof(host: String?, message: String) {
        event("SPOOF", host, message)
    }

    fun blocked(host: String?, message: String) {
        event("BLOCK", host, message)
    }

    fun networkBlocked(host: String?, message: String) {
        event("NETWORK", host, message)
    }

fun redact(host: String?, message: String) {
        event("REDACT", host, message)
    }

    fun error(message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            module.log(Log.ERROR, TAG, message, throwable)
        } else {
            module.log(Log.ERROR, TAG, message)
        }
        event("ERROR", null, message)
    }

    private fun event(type: String, host: String?, message: String) {
        if (compactLogs && !LogPolicy.isEssential(type)) {
            return
        }
        module.log(Log.INFO, TAG, "$type $message${host?.let { " ($it)" } ?: ""}")
val json = JSONObject()
            .put("t", System.currentTimeMillis())
            .put("type", type)
            .put("msg", message)
            .put("host", host ?: "")
            .put("app", targetPackage)
            .toString()
        send("event", json)
    }

    private fun send(method: String, json: String) {
        val context = contextProvider() ?: return
        val extras = Bundle().apply { putString("json", json) }
        runCatching {
            context.contentResolver.call(
                Uri.parse("content://$authority"),
                method,
                null,
                extras
            )
        }.onFailure {
            module.log(Log.ERROR, TAG, "runtime provider call failed: $method", it)
        }
    }

    companion object {
        private const val TAG = "TelemetryDisabler"
    }
}
