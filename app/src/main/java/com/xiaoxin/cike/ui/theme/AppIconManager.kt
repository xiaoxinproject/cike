package com.xiaoxin.cike.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Synchronously switches the Android launcher icon to match the selected AppThemePalette
 * using <activity-alias> entries declared in AndroidManifest.xml.
 */
object AppIconManager {
    private val aliasMap = mapOf(
        AppThemePalette.EMERALD to "com.xiaoxin.cike.LauncherEmerald",
        AppThemePalette.COBALT to "com.xiaoxin.cike.LauncherCobalt",
        AppThemePalette.MONOCHROME to "com.xiaoxin.cike.LauncherMonochrome",
        AppThemePalette.AMBER to "com.xiaoxin.cike.LauncherAmber",
        AppThemePalette.VIOLET to "com.xiaoxin.cike.LauncherViolet",
        AppThemePalette.ROSE to "com.xiaoxin.cike.LauncherRose"
    )

    fun switchIcon(context: Context, target: AppThemePalette) {
        val pm = context.packageManager
        val pkg = context.packageName
        aliasMap.forEach { (palette, className) ->
            val component = ComponentName(pkg, className)
            val desiredState = if (palette == target) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            if (pm.getComponentEnabledSetting(component) != desiredState) {
                pm.setComponentEnabledSetting(
                    component,
                    desiredState,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }
}
