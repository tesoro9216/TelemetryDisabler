package io.tesoro.telemetrydisabler.data

import android.content.Context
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

fun loadRuntimeState(context: Context, packageName: String): RuntimeState =
    loadRuntimeState(context, packageName, RuntimeStore.counts(context))

fun loadRuntimeStates(context: Context): Map<String, RuntimeState> {
    val counts = RuntimeStore.counts(context)
    return TargetProfiles.ALL.associate {
        it.packageName to loadRuntimeState(context, it.packageName, counts)
    }
}

private fun loadRuntimeState(
    context: Context,
    packageName: String,
    counts: RuntimeCounts
): RuntimeState {
    val status = RuntimeStore.status(context, packageName)
    val json = runCatching { status?.let { JSONObject(it) } }.getOrNull()
    return RuntimeState(
        state = json?.optString("state")?.takeIf { it.isNotBlank() },
        updated = json?.optLong("updated", 0L) ?: 0L,
        primaryReady = json?.optBoolean("primary_ready", false) ?: false,
        hideReady = json?.optBoolean("hide_ready", false) ?: false,
        blockedCount = counts.blocked,
        spoofCount = counts.spoof,
        hiddenCount = counts.hidden
    )
}