package io.tesoro.telemetrydisabler.hook

import android.app.Application
import android.util.Log
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam
import io.tesoro.telemetrydisabler.data.TargetProfile
import io.tesoro.telemetrydisabler.data.TargetProfiles
import java.util.Collections
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

class HookEntry : XposedModule() {

    private val installedPackages = Collections.synchronizedSet(mutableSetOf<String>())
    private val appRef = AtomicReference<Application?>(null)
    private val statusReported = AtomicBoolean(false)

    override fun onModuleLoaded(param: ModuleLoadedParam) {
        log(Log.INFO, TAG, "module loaded in ${param.processName}")
    }

    override fun onPackageReady(param: PackageReadyParam) {
        val profile = TargetProfiles.byPackage(param.packageName) ?: return
        if (!installedPackages.add(param.packageName)) return

        try {
            val configPrefs = getRemotePreferences(CONFIG_GROUP)
            val authority = getModuleApplicationInfo().packageName + AUTHORITY_SUFFIX
            val logger = RuntimeLogger(
                module = this,
                contextProvider = { appRef.get() ?: findApplication() },
                authority = authority,
                targetPackage = profile.packageName
            )
            val config = HookConfig.fromJson(configPrefs.getString(CONFIG_KEY, null))
            logger.updateCompactLogs(config.compactLogs)
            val engine = HookEngine(this, param.classLoader, logger, profile)
            val report = engine.install(config)

            registerConfigListener(configPrefs, engine, logger)
            installApplicationHook(param) { app ->
                appRef.set(app)
                reportStatus(app, profile, report, logger)
            }

            val app = findApplication()
            if (app != null) {
                appRef.set(app)
                reportStatus(app, profile, report, logger)
            }
        } catch (t: Throwable) {
            log(Log.ERROR, TAG, "failed to install hooks", t)
        }
    }

    private fun reportStatus(
        app: Application,
        profile: TargetProfile,
        report: InstallReport,
        logger: RuntimeLogger
    ) {
        if (!statusReported.compareAndSet(false, true)) return
        val version = readTargetVersion(app, profile.packageName)
        val finalReport = report.copy(versionName = version.first, versionCode = version.second)
        logger.status(finalReport.toJson(profile.packageName))
        logger.install(
            "hooks=${finalReport.resolved.size} state=${finalReport.state} " +
                "version=${version.first ?: "?"}"
        )
        log(Log.INFO, TAG, "installed state=${finalReport.state} resolved=${finalReport.resolved}")
    }

    private fun registerConfigListener(
        configPrefs: android.content.SharedPreferences,
        engine: HookEngine,
        logger: RuntimeLogger
    ) {
        configPrefs.registerOnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == CONFIG_KEY) {
                val updated = HookConfig.fromJson(configPrefs.getString(CONFIG_KEY, null))
                engine.updateConfig(updated)
                logger.updateCompactLogs(updated.compactLogs)
                logger.debug("module settings changed: modes=${updated.modes}")
            }
        }
    }

    private fun installApplicationHook(
        param: PackageReadyParam,
        onReady: (Application) -> Unit
    ) {
        runCatching {
            val applicationClass = Class.forName(
                "android.app.Application",
                false,
                param.classLoader
            )
            val onCreate = applicationClass.getDeclaredMethod("onCreate")
            hook(onCreate).intercept { chain ->
                val result = chain.proceed()
                val application = chain.thisObject as? Application
                if (application != null) onReady(application)
                result
            }
        }.onFailure {
            log(Log.ERROR, TAG, "failed to install Application.onCreate hook", it)
        }
    }

    private fun findApplication(): Application? {
        return runCatching {
            val activityThread = Class.forName("android.app.ActivityThread")
            runCatching {
                activityThread.getDeclaredMethod("currentApplication").invoke(null) as? Application
            }.getOrNull() ?: runCatching {
                val thread = activityThread.getDeclaredMethod("currentActivityThread").invoke(null)
                runCatching {
                    activityThread.getDeclaredMethod("getApplication").invoke(thread) as? Application
                }.getOrNull() ?: runCatching {
                    val field = activityThread.getDeclaredField("mInitialApplication")
                    field.isAccessible = true
                    field.get(thread) as? Application
                }.getOrNull()
            }.getOrNull()
        }.getOrNull()
    }

    private fun readTargetVersion(app: Application, packageName: String): Pair<String?, Long?> {
        return runCatching {
            val info = app.packageManager.getPackageInfo(packageName, 0)
            info.versionName to info.longVersionCode
        }.getOrDefault(null to null)
    }

    companion object {
        private const val TAG = "TelemetryDisabler"
        private const val CONFIG_GROUP = "td_config"
        private const val CONFIG_KEY = "config_json"
        private const val AUTHORITY_SUFFIX = ".runtime"
    }
}