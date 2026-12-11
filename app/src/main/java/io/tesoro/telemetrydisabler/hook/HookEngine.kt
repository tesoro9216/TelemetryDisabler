package io.tesoro.telemetrydisabler.hook

import android.app.usage.NetworkStats
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import io.github.libxposed.api.XposedInterface.Chain
import io.github.libxposed.api.XposedInterface.ExceptionMode
import io.github.libxposed.api.XposedModule
import io.tesoro.telemetrydisabler.data.TargetMode
import io.tesoro.telemetrydisabler.data.TargetProfile
import io.tesoro.telemetrydisabler.data.TargetProfiles
import java.io.IOException
import java.lang.reflect.Method
import java.net.Proxy
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import org.json.JSONArray
import org.json.JSONObject

data class InstallReport(
    val state: String,
    val resolved: List<String>,
    val failed: List<String>,
    val versionName: String?,
    val versionCode: Long?,
    val primaryReady: Boolean,
    val hideReady: Boolean
) {
    fun toJson(appPackage: String): String = JSONObject()
        .put("app", appPackage)
        .put("state", state)
        .put("resolved", JSONArray(resolved))
        .put("failed", JSONArray(failed))
        .put("version_name", versionName ?: "")
        .put("version_code", versionCode ?: 0L)
        .put("primary_ready", primaryReady)
        .put("hide_ready", hideReady)
        .put("updated", System.currentTimeMillis())
        .toString()
}

class HookEngine(
    private val module: XposedModule,
    private val classLoader: ClassLoader,
    private val logger: RuntimeLogger,
    private val profile: TargetProfile
) {
    private val modeRef = AtomicReference(TargetMode.OFF)
    private val hidePreinstalledRef = AtomicBoolean(false)
    private val lastRedactLog = AtomicLong(0L)

    fun updateConfig(config: HookConfig) {
        modeRef.set(config.modeFor(profile.packageName))
        hidePreinstalledRef.set(config.hidePreinstalled)
    }

    fun install(initialConfig: HookConfig): InstallReport {
        updateConfig(initialConfig)
        val resolved = mutableListOf<String>()
        val failed = mutableListOf<String>()

        val primaryReady = when (profile.packageName) {
            TargetProfiles.SYSTEM_HELPER.packageName ->
                installSystemHelperHooks(resolved, failed)
            TargetProfiles.DM_REG.packageName ->
                installDmRegHooks(resolved, failed)
            TargetProfiles.REGISTRATION.packageName ->
                installRegistrationHooks(resolved, failed)
            else -> false
        }

        val hideReady = if (profile.supportsHide) {
            installHideHooks(resolved, failed)
        } else {
            false
        }

        val urlGuardInstalled = installUrlGuard()
        val state = when {
            primaryReady || hideReady -> "READY"
            urlGuardInstalled -> "FALLBACK"
            else -> "UNSUPPORTED"
        }
        return InstallReport(
            state = state,
            resolved = resolved,
            failed = failed,
            versionName = null,
            versionCode = null,
            primaryReady = primaryReady,
            hideReady = hideReady
        )
    }

    private fun installSystemHelperHooks(
        resolved: MutableList<String>,
        failed: MutableList<String>
    ): Boolean {
        val candidates = listOf(
            HookCandidate(
                label = "SystemHelper 1.2 / f0.g.c",
                className = "f0.g",
                methodName = "c",
                parameterTypes = arrayOf(String::class.java, ByteArray::class.java, ByteArray::class.java)
            ),
            HookCandidate(
                label = "SystemHelper 3.x / g1.f.b",
                className = "g1.f",
                methodName = "b",
                parameterTypes = arrayOf(String::class.java, ByteArray::class.java, ByteArray::class.java)
            ),
            HookCandidate(
                label = "SystemHelper 4.0.0-20260910 / g1.f.g",
                className = "g1.f",
                methodName = "g",
                parameterTypes = arrayOf(String::class.java, ByteArray::class.java, ByteArray::class.java)
            ),
            HookCandidate(
                label = "SystemHelper 4.0.0-20260910 / g1.f.f",
                className = "g1.f",
                methodName = "f",
                parameterTypes = arrayOf(String::class.java, ByteArray::class.java)
            ),
            HookCandidate(
                label = "SystemHelper 4.0.0-20261025 / i1.f.g",
                className = "i1.f",
                methodName = "g",
                parameterTypes = arrayOf(String::class.java, ByteArray::class.java, ByteArray::class.java)
            ),
            HookCandidate(
                label = "SystemHelper 4.0.0-20261025 / i1.f.f",
                className = "i1.f",
                methodName = "f",
                parameterTypes = arrayOf(String::class.java, ByteArray::class.java)
            )
        )
        var ready = false
        for (candidate in candidates) {
            val method = findMethod(candidate) ?: run {
                failed += candidate.label
                continue
            }
            val installed = runCatching {
                module.hook(method).intercept { chain ->
                    handleBooleanSend(chain, candidate.label)
                }
                true
            }.getOrElse {
                logger.error("failed to install ${candidate.label}", it)
                false
            }
            if (installed) {
                resolved += candidate.label
                ready = true
            } else {
                failed += candidate.label
            }
        }
        return ready
    }

    private fun installDmRegHooks(
        resolved: MutableList<String>,
        failed: MutableList<String>
    ): Boolean {
        val candidate = HookCandidate(
            label = "DMReg 15.x-16.x / MTSDK.businessReport",
            className = "com.richinfo.mthttp.MTSDK",
            methodName = "businessReport",
            parameterTypes = emptyArray()
        )
        val method = findMethod(candidate) ?: run {
            failed += candidate.label
            return false
        }
        val installed = runCatching {
            module.hook(method).intercept { chain ->
                handleVoidReport(chain, candidate.label)
            }
            true
        }.getOrElse {
            logger.error("failed to install ${candidate.label}", it)
            false
        }
        if (installed) resolved += candidate.label else failed += candidate.label
        return installed
    }

    private fun installRegistrationHooks(
        resolved: MutableList<String>,
        failed: MutableList<String>
    ): Boolean {
        val candidates = listOf(
            HookCandidate(
                label = "Registration 15.x / i1.m.run",
                className = "i1.m",
                methodName = "run",
                parameterTypes = emptyArray()
            ),
            HookCandidate(
                label = "Registration 16.0.5 / i1.j.run",
                className = "i1.j",
                methodName = "run",
                parameterTypes = emptyArray()
            ),
            HookCandidate(
                label = "Registration 16.0.6 / i1.k.run",
                className = "i1.k",
                methodName = "run",
                parameterTypes = emptyArray()
            )
        )
        for (candidate in candidates) {
            val method = findMethod(candidate) ?: run {
                failed += candidate.label
                continue
            }
            val installed = runCatching {
                module.hook(method).intercept { chain ->
                    handleVoidReport(chain, candidate.label)
                }
                true
            }.getOrElse {
                logger.error("failed to install ${candidate.label}", it)
                false
            }
            if (installed) {
                resolved += candidate.label
                return true
            }
            failed += candidate.label
        }
        return false
    }

    private fun installHideHooks(
        resolved: MutableList<String>,
        failed: MutableList<String>
    ): Boolean {
        var ready = false
        val usageManagerClass = runCatching {
            Class.forName("android.app.usage.UsageStatsManager", false, classLoader)
        }.getOrNull()
        val usageMethod = usageManagerClass?.let {
            runCatching {
                it.getDeclaredMethod(
                    "queryAndAggregateUsageStats",
                    Long::class.javaPrimitiveType,
                    Long::class.javaPrimitiveType
                )
            }.getOrNull()
        }
        if (usageMethod != null) {
            val installed = runCatching {
                module.hook(usageMethod).intercept { chain ->
                    if (!hideMode()) {
                        chain.proceed()
                    } else {
                        logRedact()
                        emptyMap<String, UsageStats>()
                    }
                }
                true
            }.getOrElse {
                logger.error("failed to install app usage redaction", it)
                false
            }
            if (installed) {
                ready = true
                resolved += "APP数据隐藏 / UsageStats"
            } else {
                failed += "APP数据隐藏 / UsageStats"
            }
        } else {
            failed += "APP数据隐藏 / UsageStats"
        }

        runCatching {
            val usageStatsClass = Class.forName("android.app.usage.UsageStats", false, classLoader)
            val method = usageStatsClass.getDeclaredMethod("getTotalTimeInForeground")
            module.hook(method).intercept { chain ->
                if (hideMode()) 0L else chain.proceed()
            }
        }.onFailure { logger.error("failed to install foreground redaction", it) }

        installAppListRedaction()
        installNetworkRedaction()
        return ready
    }

    private fun installAppListRedaction() {
        val classes = listOf(
            "android.app.ApplicationPackageManager"
        ).mapNotNull { name ->
            runCatching { Class.forName(name, false, classLoader) }.getOrNull()
        }

        classes.forEach { pmClass ->
            runCatching {
                val method = pmClass.getDeclaredMethod(
                    "getInstalledPackages",
                    Int::class.javaPrimitiveType
                )
                module.hook(method).intercept { chain ->
                    val raw = chain.proceed()
                    val result = raw as? List<*> ?: return@intercept raw
                    if (!hideMode()) return@intercept result
                    filterPackages(result)
                }
            }.onFailure {
                logger.error("failed to install package list redaction", it)
            }

            runCatching {
                val method = pmClass.getDeclaredMethod(
                    "getInstalledApplications",
                    Int::class.javaPrimitiveType
                )
                module.hook(method).intercept { chain ->
                    val raw = chain.proceed()
                    val result = raw as? List<*> ?: return@intercept raw
                    if (!hideMode()) return@intercept result
                    filterApplications(result)
                }
            }.onFailure {
                logger.error("failed to install application list redaction", it)
            }
        }
    }

    private fun filterPackages(items: List<*>): List<*> {
        if (profile.packageName == TargetProfiles.SYSTEM_HELPER.packageName) return emptyList<Any>()
        if (hidePreinstalledRef.get()) return emptyList<Any>()
        return items.filter { item ->
            val info = (item as? PackageInfo)?.applicationInfo ?: return@filter false
            isPreinstalled(info)
        }
    }

    private fun filterApplications(items: List<*>): List<*> {
        if (profile.packageName == TargetProfiles.SYSTEM_HELPER.packageName) return emptyList<Any>()
        if (hidePreinstalledRef.get()) return emptyList<Any>()
        return items.filter { item ->
            val info = item as? ApplicationInfo ?: return@filter false
            isPreinstalled(info)
        }
    }

    private fun isPreinstalled(info: ApplicationInfo): Boolean =
        (info.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0

    private fun installNetworkRedaction() {
        val bucketClass = runCatching {
            Class.forName("android.app.usage.NetworkStats\$Bucket", false, classLoader)
        }.getOrNull() ?: return
        listOf("getRxBytes", "getTxBytes").forEach { name ->
            runCatching {
                val method = bucketClass.getDeclaredMethod(name)
                module.hook(method).intercept { chain ->
                    if (hideMode()) 0L else chain.proceed()
                }
            }.onFailure { logger.error("failed to install $name redaction", it) }
        }
    }

    private fun handleBooleanSend(chain: Chain, label: String): Any? {
        val mode = modeRef.get()
        if (mode == TargetMode.OFF || mode == TargetMode.HIDE) return chain.proceed()
        val url = chain.args.firstOrNull() as? String
        val host = UrlMatcher.hostOf(url)
        return when (mode) {
            TargetMode.SPOOF -> {
                logger.spoof(host, "$label blocked carrier upload")
                true
            }
            TargetMode.BLOCK -> {
                logger.blocked(host, "$label blocked carrier upload")
                false
            }
            else -> chain.proceed()
        }
    }

    private fun handleVoidReport(chain: Chain, label: String): Any? {
        val mode = modeRef.get()
        return when (mode) {
            TargetMode.SPOOF -> {
                logger.spoof(null, "$label blocked report")
                null
            }
            TargetMode.BLOCK -> {
                logger.blocked(null, "$label blocked report")
                throw IOException("blocked by TelemetryDisabler")
            }
            else -> chain.proceed()
        }
    }

    private fun installUrlGuard(): Boolean {
        var installed = false
        val methods = listOf(
            runCatching { URL::class.java.getDeclaredMethod("openConnection") }.getOrNull(),
            runCatching { URL::class.java.getDeclaredMethod("openConnection", Proxy::class.java) }.getOrNull()
        ).filterNotNull()

        for (method in methods) {
            val ok = runCatching {
                module.hook(method)
                    .setExceptionMode(ExceptionMode.PASSTHROUGH)
                    .intercept { chain ->
                        val mode = modeRef.get()
                        val url = chain.thisObject as? URL
                        val host = url?.host
                        if (host != null && mode != TargetMode.OFF && mode != TargetMode.HIDE) {
                            if (matchesUploadHost(host)) {
                                logger.networkBlocked(host, "target upload blocked by network guard")
                                throw IOException("blocked by TelemetryDisabler")
                            }
                        }
                        chain.proceed()
                    }
                true
            }.getOrElse {
                logger.error("failed to install URL guard", it)
                false
            }
            installed = installed || ok
        }
        return installed
    }

    private fun matchesUploadHost(host: String): Boolean =
        profile.uploadHosts.any { host.equals(it, ignoreCase = true) || host.endsWith(".$it", ignoreCase = true) }

    private fun hideMode(): Boolean =
        modeRef.get() == TargetMode.HIDE

    private fun logRedact() {
        val now = System.currentTimeMillis()
        val previous = lastRedactLog.get()
        if (now - previous < REDACT_LOG_INTERVAL_MS) return
        if (!lastRedactLog.compareAndSet(previous, now)) return
        logger.redact(null, "app data hidden")
    }

    private fun findMethod(candidate: HookCandidate): Method? = runCatching {
        val clazz = Class.forName(candidate.className, false, classLoader)
        clazz.getDeclaredMethod(candidate.methodName, *candidate.parameterTypes)
    }.getOrNull()

    private data class HookCandidate(
        val label: String,
        val className: String,
        val methodName: String,
        val parameterTypes: Array<Class<*>>
    )

    companion object {
        private const val REDACT_LOG_INTERVAL_MS = 5_000L
    }
}