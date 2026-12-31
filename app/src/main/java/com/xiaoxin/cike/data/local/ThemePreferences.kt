package com.xiaoxin.cike.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.xiaoxin.cike.ui.theme.AppMaterialStyle
import com.xiaoxin.cike.ui.theme.AppThemePalette
import com.xiaoxin.cike.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cikeDataStore by preferencesDataStore(name = "cike_settings_prefs")

data class StoredAppConfig(
    val palette: AppThemePalette = AppThemePalette.EMERALD,
    val material: AppMaterialStyle = AppMaterialStyle.TONAL,
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val dailyGoal: Int = 40,
    val autoSpeak: Boolean = false
)

class ThemePreferences(private val context: Context) {
    private object Keys {
        val PALETTE = stringPreferencesKey("palette")
        val MATERIAL = stringPreferencesKey("material")
        val MODE = stringPreferencesKey("mode")
        val DAILY_GOAL = intPreferencesKey("daily_goal")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
    }

    val config: Flow<StoredAppConfig> = context.cikeDataStore.data.map { prefs ->
        StoredAppConfig(
            palette = prefs[Keys.PALETTE]?.let { n -> AppThemePalette.entries.firstOrNull { it.name == n } }
                ?: AppThemePalette.EMERALD,
            material = prefs[Keys.MATERIAL]?.let { n -> AppMaterialStyle.entries.firstOrNull { it.name == n } }
                ?: AppMaterialStyle.TONAL,
            mode = prefs[Keys.MODE]?.let { n -> ThemeMode.entries.firstOrNull { it.name == n } }
                ?: ThemeMode.SYSTEM,
            dailyGoal = prefs[Keys.DAILY_GOAL] ?: 40,
            autoSpeak = prefs[Keys.AUTO_SPEAK] ?: false
        )
    }

    suspend fun setPalette(p: AppThemePalette) { context.cikeDataStore.edit { it[Keys.PALETTE] = p.name } }
    suspend fun setMaterial(m: AppMaterialStyle) { context.cikeDataStore.edit { it[Keys.MATERIAL] = m.name } }
    suspend fun setMode(m: ThemeMode) { context.cikeDataStore.edit { it[Keys.MODE] = m.name } }
    suspend fun setDailyGoal(goal: Int) { context.cikeDataStore.edit { it[Keys.DAILY_GOAL] = goal } }
    suspend fun setAutoSpeak(enabled: Boolean) { context.cikeDataStore.edit { it[Keys.AUTO_SPEAK] = enabled } }
}
