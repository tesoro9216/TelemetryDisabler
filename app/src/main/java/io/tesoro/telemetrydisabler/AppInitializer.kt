package io.tesoro.telemetrydisabler

import android.content.Context
import android.os.UserManager
import io.tesoro.telemetrydisabler.data.AppPrefs
import io.tesoro.telemetrydisabler.data.RemoteBridge
import io.tesoro.telemetrydisabler.data.RuntimeStore

object AppInitializer {
    @Volatile
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        val userManager = context.getSystemService(UserManager::class.java)
        if (userManager?.isUserUnlocked != true) return

        synchronized(this) {
            if (initialized) return
            val appContext = context.applicationContext
            AppPrefs(appContext).initTargetModes()
            RemoteBridge.init(appContext)
            RuntimeStore.trim(appContext)
            initialized = true
        }
    }
}