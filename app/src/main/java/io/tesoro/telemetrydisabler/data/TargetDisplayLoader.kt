package io.tesoro.telemetrydisabler.data

import android.content.Context
import android.graphics.drawable.Drawable
import androidx.appcompat.content.res.AppCompatResources
import io.tesoro.telemetrydisabler.R

data class TargetDisplayInfo(
    val label: String,
    val icon: Drawable?,
    val isFallback: Boolean
)

object TargetDisplayLoader {
    fun load(context: Context, profile: TargetProfile): TargetDisplayInfo {
        val pm = context.packageManager
        val appInfo = runCatching {
            pm.getApplicationInfo(profile.packageName, 0)
        }.getOrNull()

        val fallbackIcon = AppCompatResources.getDrawable(context, R.drawable.ic_apps)
        if (appInfo == null) {
            return TargetDisplayInfo(profile.displayName, fallbackIcon, true)
        }

        val label = runCatching {
            pm.getApplicationLabel(appInfo).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: profile.displayName
        val icon = runCatching {
            pm.getApplicationIcon(appInfo)
        }.getOrNull() ?: fallbackIcon

        return TargetDisplayInfo(label, icon, false)
    }
}