package com.xiaoxin.cike.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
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
    val roundSize: Int = 20,
    val fontScale: Float = 1.0f,
    val hapticsEnabled: Boolean = true,
    val soundEnabled: Boolean = true,
    val autoSpeak: Boolean = false,
    val accentUs: Boolean = true,
    val speechRate: Float = 1.0f,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val examDateEpochMs: Long = 0L
)

class ThemePreferences(private val context: Context) {
    private val cache = context.applicationContext.getSharedPreferences("cike_theme_cache", Context.MODE_PRIVATE)

    private object Keys {
        val PALETTE = stringPreferencesKey("palette")
        val MATERIAL = stringPreferencesKey("material")
        val MODE = stringPreferencesKey("mode")
        val DAILY_GOAL = intPreferencesKey("daily_goal")
        val ROUND_SIZE = intPreferencesKey("round_size")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val ACCENT_US = booleanPreferencesKey("accent_us")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val EXAM_DATE_MS = longPreferencesKey("exam_date_ms")
    }

    fun readCachedConfig(): StoredAppConfig {
        val pName = cache.getString("palette", null)
        val mName = cache.getString("material", null)
        val modeName = cache.getString("mode", null)
        return StoredAppConfig(
            palette = AppThemePalette.entries.firstOrNull { it.name == pName } ?: AppThemePalette.EMERALD,
            material = AppMaterialStyle.entries.firstOrNull { it.name == mName } ?: AppMaterialStyle.TONAL,
            mode = ThemeMode.entries.firstOrNull { it.name == modeName } ?: ThemeMode.SYSTEM,
            dailyGoal = cache.getInt("daily_goal", 40),
            roundSize = cache.getInt("round_size", 20),
            fontScale = cache.getFloat("font_scale", 1.0f),
            hapticsEnabled = cache.getBoolean("haptics_enabled", true),
            soundEnabled = cache.getBoolean("sound_enabled", true),
            autoSpeak = cache.getBoolean("auto_speak", false),
            accentUs = cache.getBoolean("accent_us", true),
            speechRate = cache.getFloat("speech_rate", 1.0f),
            reminderEnabled = cache.getBoolean("reminder_enabled", false),
            reminderHour = cache.getInt("reminder_hour", 20),
            examDateEpochMs = cache.getLong("exam_date_ms", 0L)
        )
    }

    val config: Flow<StoredAppConfig> = context.cikeDataStore.data.map { prefs ->
        StoredAppConfig(
            palette = prefs[Keys.PALETTE]?.let { n -> AppThemePalette.entries.firstOrNull { it.name == n } } ?: AppThemePalette.EMERALD,
            material = prefs[Keys.MATERIAL]?.let { n -> AppMaterialStyle.entries.firstOrNull { it.name == n } } ?: AppMaterialStyle.TONAL,
            mode = prefs[Keys.MODE]?.let { n -> ThemeMode.entries.firstOrNull { it.name == n } } ?: ThemeMode.SYSTEM,
            dailyGoal = prefs[Keys.DAILY_GOAL] ?: 40,
            roundSize = prefs[Keys.ROUND_SIZE] ?: 20,
            fontScale = prefs[Keys.FONT_SCALE] ?: 1.0f,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            autoSpeak = prefs[Keys.AUTO_SPEAK] ?: false,
            accentUs = prefs[Keys.ACCENT_US] ?: true,
            speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 20,
            examDateEpochMs = prefs[Keys.EXAM_DATE_MS] ?: 0L
        )
    }

    suspend fun setPalette(p: AppThemePalette) { cache.edit().putString("palette", p.name).apply(); context.cikeDataStore.edit { it[Keys.PALETTE] = p.name } }
    suspend fun setMaterial(m: AppMaterialStyle) { cache.edit().putString("material", m.name).apply(); context.cikeDataStore.edit { it[Keys.MATERIAL] = m.name } }
    suspend fun setMode(m: ThemeMode) { cache.edit().putString("mode", m.name).apply(); context.cikeDataStore.edit { it[Keys.MODE] = m.name } }
    suspend fun setDailyGoal(goal: Int) { cache.edit().putInt("daily_goal", goal).apply(); context.cikeDataStore.edit { it[Keys.DAILY_GOAL] = goal } }
    suspend fun setRoundSize(size: Int) { cache.edit().putInt("round_size", size).apply(); context.cikeDataStore.edit { it[Keys.ROUND_SIZE] = size } }
    suspend fun setFontScale(scale: Float) { cache.edit().putFloat("font_scale", scale).apply(); context.cikeDataStore.edit { it[Keys.FONT_SCALE] = scale } }
    suspend fun setHapticsEnabled(enabled: Boolean) { cache.edit().putBoolean("haptics_enabled", enabled).apply(); context.cikeDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled } }
    suspend fun setSoundEnabled(enabled: Boolean) { cache.edit().putBoolean("sound_enabled", enabled).apply(); context.cikeDataStore.edit { it[Keys.SOUND_ENABLED] = enabled } }
    suspend fun setAutoSpeak(enabled: Boolean) { cache.edit().putBoolean("auto_speak", enabled).apply(); context.cikeDataStore.edit { it[Keys.AUTO_SPEAK] = enabled } }
    suspend fun setAccentUs(isUs: Boolean) { cache.edit().putBoolean("accent_us", isUs).apply(); context.cikeDataStore.edit { it[Keys.ACCENT_US] = isUs } }
    suspend fun setSpeechRate(rate: Float) { cache.edit().putFloat("speech_rate", rate).apply(); context.cikeDataStore.edit { it[Keys.SPEECH_RATE] = rate } }
    suspend fun setReminderEnabled(enabled: Boolean) { cache.edit().putBoolean("reminder_enabled", enabled).apply(); context.cikeDataStore.edit { it[Keys.REMINDER_ENABLED] = enabled } }
    suspend fun setExamDateEpochMs(epochMs: Long) { cache.edit().putLong("exam_date_ms", epochMs).apply(); context.cikeDataStore.edit { it[Keys.EXAM_DATE_MS] = epochMs } }
    suspend fun setReminderHour(hour: Int) { cache.edit().putInt("reminder_hour", hour).apply(); context.cikeDataStore.edit { it[Keys.REMINDER_HOUR] = hour } }
}
