package io.tesoro.telemetrydisabler.hook

import io.tesoro.telemetrydisabler.data.TargetMode
import org.json.JSONObject

data class HookConfig(
    val modes: Map<String, TargetMode> = emptyMap(),
    val compactLogs: Boolean = false,
    val hidePreinstalled: Boolean = false
) {
    fun modeFor(packageName: String): TargetMode =
        modes[packageName] ?: TargetMode.OFF

    companion object {
        fun fromJson(raw: String?): HookConfig {
            if (raw.isNullOrBlank()) return HookConfig()
            return runCatching {
                val json = JSONObject(raw)
                val modesJson = json.optJSONObject("modes")
                val modes = buildMap {
                    if (modesJson != null) {
                        val keys = modesJson.keys()
                        while (keys.hasNext()) {
                            val key = keys.next()
                            put(key, TargetMode.fromWire(modesJson.optString(key, "")))
                        }
                    }
                }
                HookConfig(
                    modes = modes,
                    compactLogs = json.optBoolean("compact_logs", false),
                    hidePreinstalled = json.optBoolean("hide_preinstalled", false)
                )
            }.getOrDefault(HookConfig())
        }
    }
}