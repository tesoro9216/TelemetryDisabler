package io.tesoro.telemetrydisabler.data

import org.json.JSONArray
import org.json.JSONObject

data class LogEvent(
    val time: Long,
    val type: String,
    val message: String,
    val host: String?,
    val appPackage: String?
)

fun parseLogEvents(raw: String?): List<LogEvent> {
    if (raw.isNullOrBlank()) return emptyList()
    val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
    return buildList {
        for (i in array.length() - 1 downTo 0) {
            val item = array.optJSONObject(i) ?: continue
            add(
                LogEvent(
                    time = item.optLong("t", 0L),
                    type = item.optString("type", "EVENT"),
message = item.optString("msg", ""),
                    host = item.optString("host", "").takeIf { it.isNotBlank() },
                    appPackage = item.optString("app", "").takeIf { it.isNotBlank() }
                )
            )
        }
    }
}

data class TargetInfo(
    val installed: Boolean,
    val versionName: String?,
    val versionCode: Long?
)

object TargetInfoLoader {
    const val PACKAGE_NAME = "com.mobiletools.systemhelper"

    fun load(context: android.content.Context, packageName: String): TargetInfo {
        return try {
            val pm = context.packageManager
            val info = pm.getPackageInfo(packageName, 0)
            TargetInfo(true, info.versionName, info.longVersionCode)
        } catch (_: Exception) {
            TargetInfo(false, null, null)
        }
    }
}
