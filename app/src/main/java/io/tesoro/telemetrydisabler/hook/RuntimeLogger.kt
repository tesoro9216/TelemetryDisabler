package io.tesoro.telemetrydisabler.hook

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.net.toUri
import io.github.libxposed.api.XposedModule
import java.util.UUID
import org.json.JSONObject

class RuntimeLogger(
    private val module: XposedModule,
    private val contextProvider: () -> Context?,
    private val authority: String,
    private val targetPackage: String
) {
    private val retryHandler = Handler(Looper.getMainLooper())

    fun status(statusJson: String) {
        send("status", statusJson)
    }

    fun debug(message: String) {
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
        val json = JSONObject()
            .put("id", UUID.randomUUID().toString())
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

        fun attempt(remaining: Int) {
            val failure = runCatching {
                val result = context.contentResolver.call(
                    "content://$authority".toUri(),
                    method,
                    null,
                    extras
                )
                if (result == null) throw IllegalStateException("runtime provider returned null")
            }.exceptionOrNull()
            if (failure == null) return

            if (remaining > 0 && failure !is SecurityException) {
                retryHandler.postDelayed({ attempt(remaining - 1) }, RETRY_DELAY_MS)
            } else {
                module.log(Log.ERROR, TAG, "runtime provider call failed: $method", failure)
            }
        }

        attempt(MAX_RETRIES)
    }

    companion object {
        private const val TAG = "TelemetryDisabler"
        private const val MAX_RETRIES = 15
        private const val RETRY_DELAY_MS = 1000L
    }
}