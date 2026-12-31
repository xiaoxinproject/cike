package com.xiaoxin.cike.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.xiaoxin.cike.ui.theme.AppMaterialStyle
import com.xiaoxin.cike.ui.theme.AppThemePalette
import com.xiaoxin.cike.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore by preferencesDataStore(name = "cike_theme_prefs")

data class StoredThemeConfig(
    val palette: AppThemePalette = AppThemePalette.EMERALD,
    val material: AppMaterialStyle = AppMaterialStyle.TONAL,
    val mode: ThemeMode = ThemeMode.SYSTEM
)

class ThemePreferences(private val context: Context) {
    private object Keys {
        val PALETTE = stringPreferencesKey("palette")
        val MATERIAL = stringPreferencesKey("material")
        val MODE = stringPreferencesKey("mode")
    }

    val themeConfig: Flow<StoredThemeConfig> = context.themeDataStore.data.map { prefs ->
        StoredThemeConfig(
            palette = prefs[Keys.PALETTE]?.let { name ->
                AppThemePalette.entries.firstOrNull { it.name == name }
            } ?: AppThemePalette.EMERALD,
            material = prefs[Keys.MATERIAL]?.let { name ->
                AppMaterialStyle.entries.firstOrNull { it.name == name }
            } ?: AppMaterialStyle.TONAL,
            mode = prefs[Keys.MODE]?.let { name ->
                ThemeMode.entries.firstOrNull { it.name == name }
            } ?: ThemeMode.SYSTEM
        )
    }

    suspend fun setPalette(palette: AppThemePalette) {
        context.themeDataStore.edit { it[Keys.PALETTE] = palette.name }
    }

    suspend fun setMaterial(material: AppMaterialStyle) {
        context.themeDataStore.edit { it[Keys.MATERIAL] = material.name }
    }

    suspend fun setMode(mode: ThemeMode) {
        context.themeDataStore.edit { it[Keys.MODE] = mode.name }
    }
}
