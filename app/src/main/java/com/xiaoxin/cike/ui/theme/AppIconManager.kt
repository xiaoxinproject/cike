package com.xiaoxin.cike.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * Crash-safe dynamic launcher icon switcher.
 *
 * IMPORTANT: Only invoke this when the app is leaving the foreground (e.g. MainActivity.onStop()
 * with !isChangingConfigurations). Disabling the active launcher <activity-alias> while the user
 * is interacting in the foreground causes Android AMS / OEM ROMs to kill the app process.
 */
object AppIconManager {
    private const val PREFS_NAME = "cike_icon_state"
    private const val KEY_APPLIED_PALETTE = "applied_palette"

    private val aliasMap = mapOf(
        AppThemePalette.EMERALD to "com.xiaoxin.cike.LauncherEmerald",
        AppThemePalette.COBALT to "com.xiaoxin.cike.LauncherCobalt",
        AppThemePalette.MONOCHROME to "com.xiaoxin.cike.LauncherMonochrome",
        AppThemePalette.AMBER to "com.xiaoxin.cike.LauncherAmber",
        AppThemePalette.VIOLET to "com.xiaoxin.cike.LauncherViolet",
        AppThemePalette.ROSE to "com.xiaoxin.cike.LauncherRose"
    )

    @Synchronized
    fun switchIconIfNeeded(context: Context, target: AppThemePalette) {
        val appCtx = context.applicationContext
        val sp = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastApplied = sp.getString(KEY_APPLIED_PALETTE, null)
        if (lastApplied == target.name) return

        val pm = appCtx.packageManager
        val pkg = appCtx.packageName
        val targetClass = aliasMap[target] ?: return

        // Step 1: Enable the target alias BEFORE touching any other alias.
        val enabledTarget = runCatching {
            val targetComp = ComponentName(pkg, targetClass)
            if (pm.getComponentEnabledSetting(targetComp) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                    targetComp,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
            true
        }.getOrDefault(false)

        if (!enabledTarget) return

        // Step 2: Disable all other aliases only after target is safely enabled.
        aliasMap.forEach { (palette, className) ->
            if (palette != target) {
                runCatching {
                    val comp = ComponentName(pkg, className)
                    val state = pm.getComponentEnabledSetting(comp)
                    if (state != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                        pm.setComponentEnabledSetting(
                            comp,
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP
                        )
                    }
                }
            }
        }

        sp.edit().putString(KEY_APPLIED_PALETTE, target.name).apply()
    }
}
