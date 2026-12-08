package io.tesoro.telemetrydisabler.data

import android.content.Context
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object LogExporter {
    const val MIME_TYPE = "application/json"

    private const val SCHEMA_VERSION = 1
    private val EVENT_FIELDS = listOf("t", "type", "app", "host", "msg")

    fun fileName(now: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date(now))
        return "TelemetryDisabler-logs-$stamp.json"
    }

    fun buildJson(
        context: Context,
        events: List<LogEvent>,
        compactLogs: Boolean
    ): String {
        val now = System.currentTimeMillis()
        val prefs = AppPrefs(context)
        return JSONObject()
            .put("schema", SCHEMA_VERSION)
            .put("exported_at", now)
            .put("exported_at_iso", isoTime(now))
            .put("source", "logs_page_visible")
            .put("order", "newest_first")
            .put("compact_logs", compactLogs)
            .put("hide_preinstalled", prefs.hidePreinstalledApps)
            .put("visible_event_count", events.size)
            .put("app", appInfo(context))
            .put("device", deviceInfo())
            .put("lsposed", lsposedInfo())
            .put("targets", targetInfos(context, prefs))
            .put("event_fields", JSONArray(EVENT_FIELDS))
            .put("events", eventRows(events))
            .toString()
    }

    private fun appInfo(context: Context): JSONObject {
        val info = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0)
        }.getOrNull()
        return JSONObject()
            .put("package", context.packageName)
            .put("version_name", info?.versionName ?: "")
            .put("version_code", info?.longVersionCode ?: 0L)
    }

    private fun deviceInfo(): JSONObject = JSONObject()
        .put("manufacturer", Build.MANUFACTURER ?: "")
        .put("brand", Build.BRAND ?: "")
        .put("model", Build.MODEL ?: "")
        .put("device", Build.DEVICE ?: "")
        .put("product", Build.PRODUCT ?: "")
        .put("android", Build.VERSION.RELEASE ?: "")
        .put("sdk", Build.VERSION.SDK_INT)
        .put("build_id", Build.ID ?: "")
        .put("display", Build.DISPLAY ?: "")

    private fun lsposedInfo(): JSONObject {
        val scope = JSONObject()
        TargetProfiles.ALL.forEach { profile ->
            scope.put(profile.packageName, RemoteBridge.scopeContains(profile.packageName))
        }
        return JSONObject()
            .put("connected", RemoteBridge.service() != null)
            .put("framework", RemoteBridge.frameworkLabel() ?: "")
            .put("scope", scope)
    }

    private fun targetInfos(context: Context, prefs: AppPrefs): JSONArray {
        val targets = JSONArray()
        TargetProfiles.ALL.forEach { profile ->
            targets.put(targetInfo(context, prefs, profile))
        }
        return targets
    }

    private fun targetInfo(
        context: Context,
        prefs: AppPrefs,
        profile: TargetProfile
    ): JSONObject {
        val info = TargetInfoLoader.load(context, profile.packageName)
        val runtime = loadRuntimeState(profile.packageName)
        val status = runCatching {
            RemoteBridge.statusJson(profile.packageName)?.let { JSONObject(it) }
        }.getOrNull()
        return JSONObject()
            .put("package", profile.packageName)
            .put("name", profile.displayName)
            .put("mode", prefs.modeFor(profile).wire)
            .put("installed", info.installed)
            .put("version_name", info.versionName ?: "")
            .put("version_code", info.versionCode ?: 0L)
            .put("hook_state", runtime.state ?: "")
            .put("hook_updated", runtime.updated)
            .put("primary_ready", runtime.primaryReady)
            .put("hide_ready", runtime.hideReady)
            .put("blocked_count", runtime.blockedCount)
            .put("spoof_count", runtime.spoofCount)
            .put("hidden_count", runtime.hiddenCount)
            .put("resolved", status?.optJSONArray("resolved") ?: JSONArray())
            .put("failed", status?.optJSONArray("failed") ?: JSONArray())
    }

    private fun eventRows(events: List<LogEvent>): JSONArray {
        val rows = JSONArray()
        events.forEach { event ->
            rows.put(
                JSONArray()
                    .put(event.time)
                    .put(event.type)
                    .put(event.appPackage ?: "")
                    .put(event.host ?: "")
                    .put(event.message)
            )
        }
        return rows
    }

    private fun isoTime(epochMillis: Long): String {
        val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US)
        format.timeZone = TimeZone.getDefault()
        return format.format(Date(epochMillis))
    }
}