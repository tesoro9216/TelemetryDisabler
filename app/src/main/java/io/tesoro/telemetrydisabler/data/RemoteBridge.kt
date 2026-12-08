package io.tesoro.telemetrydisabler.data

import android.content.Context
import android.content.SharedPreferences
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper

object RemoteBridge : XposedServiceHelper.OnServiceListener {

    const val CONFIG_GROUP = "td_config"
    const val CONFIG_KEY = "config_json"

    @Volatile
    private var currentService: XposedService? = null
    private var initialized = false
    private lateinit var appPrefs: AppPrefs
    private lateinit var appContext: Context

    private val prefListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> syncConfig() }

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        appContext = context.applicationContext
        appPrefs = AppPrefs(appContext)
        if (appPrefs.compactLogs) {
            RuntimeStore.pruneForCompact(appContext)
        }
        appPrefs.register(prefListener)
        XposedServiceHelper.registerListener(this)
    }

    override fun onServiceBind(service: XposedService) {
        currentService = service
        syncConfig()
    }

    override fun onServiceDied(service: XposedService) {
        if (currentService === service) {
            currentService = null
        }
    }

    fun service(): XposedService? = currentService

    fun syncConfig() {
        val service = currentService ?: return
        runCatching {
            service.getRemotePreferences(CONFIG_GROUP)
                .edit()
                .putString(CONFIG_KEY, appPrefs.configJson())
                .apply()
        }
    }

    fun runtimePrefs(): SharedPreferences = RuntimeStore.prefs(appContext)

    fun statusJson(packageName: String): String? =
        runtimePrefs().getString(RuntimeStore.KEY_STATUS_PREFIX + packageName, null)

    fun eventsJson(): String? = runtimePrefs().getString(RuntimeStore.KEY_EVENTS, null)

    fun clearEvents() {
        RuntimeStore.clear(appContext)
    }

    fun frameworkLabel(): String? {
        val service = currentService ?: return null
        return runCatching {
            val name = service.frameworkName
            val version = service.frameworkVersion
            if (name.isNullOrBlank()) version else "$name $version"
        }.getOrNull()
    }

    fun scopeContains(packageName: String): Boolean {
        val service = currentService ?: return false
        return runCatching { service.scope.contains(packageName) }.getOrDefault(false)
    }
}