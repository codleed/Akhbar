package com.example.core.database

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.i18n.AppLanguage
import com.example.feature.epaper.model.ReadingPreset
import com.example.feature.reader.model.ReaderThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.qalamDataStore by preferencesDataStore(name = "qalam_preferences")

data class UserPreferences(
    val readingPreset: ReadingPreset = ReadingPreset.STANDARD,
    val darkMode: Boolean = false,
    val defaultReaderTheme: ReaderThemeMode = ReaderThemeMode.LIGHT,
    val autoPrefetch8AmPkt: Boolean = true,
    val retentionDays: Int = 14,
    val defaultRtlForEpaper: Boolean = true,
    val appLanguage: AppLanguage = AppLanguage.ENGLISH,
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val READING_PRESET = stringPreferencesKey("reading_preset")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val DEFAULT_READER_THEME = stringPreferencesKey("default_reader_theme")
        val AUTO_PREFETCH = booleanPreferencesKey("auto_prefetch_8am_pkt")
        val RETENTION_DAYS = intPreferencesKey("retention_days")
        val DEFAULT_RTL_EPAPER = booleanPreferencesKey("default_rtl_epaper")
        val EPAPER_PARSER_VERSION = intPreferencesKey("epaper_parser_version")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
    }

    val preferencesFlow: Flow<UserPreferences> = context.qalamDataStore.data.map { prefs ->
        UserPreferences(
            readingPreset = prefs[Keys.READING_PRESET]
                ?.let { runCatching { ReadingPreset.valueOf(it) }.getOrNull() }
                ?: ReadingPreset.STANDARD,
            darkMode = prefs[Keys.DARK_MODE] ?: false,
            defaultReaderTheme = prefs[Keys.DEFAULT_READER_THEME]
                ?.let { runCatching { ReaderThemeMode.valueOf(it) }.getOrNull() }
                ?: ReaderThemeMode.LIGHT,
            autoPrefetch8AmPkt = prefs[Keys.AUTO_PREFETCH] ?: true,
            retentionDays = prefs[Keys.RETENTION_DAYS] ?: 14,
            defaultRtlForEpaper = prefs[Keys.DEFAULT_RTL_EPAPER] ?: true,
            appLanguage = prefs[Keys.APP_LANGUAGE]
                ?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.ENGLISH,
        )
    }

    suspend fun isAutoPrefetchEnabledOnce(): Boolean =
        context.qalamDataStore.data.first()[Keys.AUTO_PREFETCH] ?: true

    suspend fun getEpaperParserVersion(): Int =
        context.qalamDataStore.data.first()[Keys.EPAPER_PARSER_VERSION] ?: 1

    suspend fun setEpaperParserVersion(version: Int) {
        context.qalamDataStore.edit { it[Keys.EPAPER_PARSER_VERSION] = version }
    }

    suspend fun setReadingPreset(preset: ReadingPreset) {
        context.qalamDataStore.edit { it[Keys.READING_PRESET] = preset.name }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.qalamDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setDefaultReaderTheme(theme: ReaderThemeMode) {
        context.qalamDataStore.edit { it[Keys.DEFAULT_READER_THEME] = theme.name }
    }

    suspend fun setAutoPrefetch(enabled: Boolean) {
        context.qalamDataStore.edit { it[Keys.AUTO_PREFETCH] = enabled }
    }

    suspend fun setRetentionDays(days: Int) {
        context.qalamDataStore.edit { it[Keys.RETENTION_DAYS] = days.coerceIn(3, 30) }
    }

    suspend fun setDefaultRtlForEpaper(enabled: Boolean) {
        context.qalamDataStore.edit { it[Keys.DEFAULT_RTL_EPAPER] = enabled }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.qalamDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }
}
