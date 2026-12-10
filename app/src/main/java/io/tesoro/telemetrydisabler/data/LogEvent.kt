package io.tesoro.telemetrydisabler.data

data class LogEvent(
    val time: Long,
    val type: String,
    val message: String,
    val host: String?,
    val appPackage: String?
)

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
