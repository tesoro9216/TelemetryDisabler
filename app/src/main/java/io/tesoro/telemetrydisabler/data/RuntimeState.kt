package io.tesoro.telemetrydisabler.data

import org.json.JSONObject

data class RuntimeState(
    val state: String?,
    val updated: Long,
    val primaryReady: Boolean,
    val hideReady: Boolean,
    val blockedCount: Int,
    val spoofCount: Int,
    val hiddenCount: Int
)

fun loadRuntimeState(packageName: String): RuntimeState {
    val status = RemoteBridge.statusJson(packageName)
    val prefs = RemoteBridge.runtimePrefs()
    val json = runCatching { status?.let { JSONObject(it) } }.getOrNull()
    return RuntimeState(
        state = json?.optString("state")?.takeIf { it.isNotBlank() },
        updated = json?.optLong("updated", 0L) ?: 0L,
        primaryReady = json?.optBoolean("primary_ready", false) ?: false,
        hideReady = json?.optBoolean("hide_ready", false) ?: false,
        blockedCount = prefs.getInt(RuntimeStore.KEY_BLOCKED_COUNT, 0),
        spoofCount = prefs.getInt(RuntimeStore.KEY_SPOOF_COUNT, 0),
        hiddenCount = prefs.getInt(RuntimeStore.KEY_HIDDEN_COUNT, 0)
    )
}

fun loadRuntimeStates(): Map<String, RuntimeState> =
    TargetProfiles.ALL.associate { it.packageName to loadRuntimeState(it.packageName) }