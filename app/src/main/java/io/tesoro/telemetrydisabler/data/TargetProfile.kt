package io.tesoro.telemetrydisabler.data

data class TargetProfile(
    val packageName: String,
    val displayName: String,
    val supportsHide: Boolean,
    val supportsPreinstallToggle: Boolean,
    val uploadHosts: List<String>
)

object TargetProfiles {
    val SYSTEM_HELPER = TargetProfile(
        packageName = "com.mobiletools.systemhelper",
        displayName = "SystemHelper",
        supportsHide = true,
        supportsPreinstallToggle = false,
        uploadHosts = listOf("dm.wo.com.cn")
    )

    val DM_REG = TargetProfile(
        packageName = "com.miui.dmregservice",
        displayName = "RegService",
        supportsHide = true,
        supportsPreinstallToggle = true,
        uploadHosts = listOf("fxltsbl.com")
    )

    val REGISTRATION = TargetProfile(
        packageName = "com.xiaomi.registration",
        displayName = "运营商服务",
        supportsHide = false,
        supportsPreinstallToggle = false,
        uploadHosts = listOf("typdm.tydevice.com", "zzhc.vnet.cn")
    )

    val ALL = listOf(SYSTEM_HELPER, DM_REG, REGISTRATION)

    fun byPackage(packageName: String?): TargetProfile? =
        ALL.firstOrNull { it.packageName == packageName }

    fun isSupported(packageName: String?): Boolean = byPackage(packageName) != null
}