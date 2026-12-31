package com.xiaoxin.cike.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Crash-safe dynamic launcher icon switcher.
 * Always enables the target alias BEFORE disabling others so Android never sees 0 launcher entries.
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

    @Synchronized
    fun switchIcon(context: Context, target: AppThemePalette) {
        val pm = context.applicationContext.packageManager
        val pkg = context.applicationContext.packageName
        val targetClass = aliasMap[target] ?: return

        // Step 1: Enable target alias first
        runCatching {
            val targetComp = ComponentName(pkg, targetClass)
            if (pm.getComponentEnabledSetting(targetComp) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                    targetComp,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }.onFailure { return }

        // Step 2: Disable all other aliases
        aliasMap.forEach { (palette, className) ->
            if (palette != target) {
                runCatching {
                    val comp = ComponentName(pkg, className)
                    if (pm.getComponentEnabledSetting(comp) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                        pm.setComponentEnabledSetting(
                            comp,
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP
                        )
                    }
                }
            }
        }
    }
}
