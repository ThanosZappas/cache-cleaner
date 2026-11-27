package com.cachecleaner.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.cachecleaner.clean.Category
import com.cachecleaner.schedule.Repeat
import com.cachecleaner.schedule.ScheduleConfig
import com.cachecleaner.schedule.ScheduleMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val enabled: Set<Category> = Category.defaults,
    val schedule: ScheduleConfig = ScheduleConfig(),
    val notifyOnScheduledClean: Boolean = true,
)

class SettingsRepository(context: Context) {
    private val store: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile("settings") },
    )

    val settings: Flow<AppSettings> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map(::read)

    suspend fun current(): AppSettings = settings.first()

    suspend fun setTheme(mode: ThemeMode) = store.edit { it[THEME] = mode.name }

    suspend fun setDynamicColor(on: Boolean) = store.edit { it[DYNAMIC] = on }

    suspend fun setNotify(on: Boolean) = store.edit { it[NOTIFY] = on }

    suspend fun setCategoryEnabled(category: Category, on: Boolean) = store.edit { prefs ->
        val current = readEnabled(prefs)
        prefs[ENABLED] = (if (on) current + category else current - category).map { it.name }.toSet()
    }

    /** Applies [transform] atomically and returns the stored result. */
    suspend fun updateSchedule(transform: (ScheduleConfig) -> ScheduleConfig): ScheduleConfig {
        var result = ScheduleConfig()
        store.edit { prefs ->
            result = transform(readSchedule(prefs))
            prefs[MODE] = result.mode.name
            prefs[DAILY_MINUTE] = result.dailyMinuteOfDay
            prefs[CUSTOM_AT] = result.customAt
            prefs[REPEAT] = result.repeat.name
        }
        return result
    }

    private fun read(prefs: Preferences) = AppSettings(
        theme = enumOr(prefs[THEME], ThemeMode.SYSTEM),
        dynamicColor = prefs[DYNAMIC] ?: false,
        enabled = readEnabled(prefs),
        schedule = readSchedule(prefs),
        notifyOnScheduledClean = prefs[NOTIFY] ?: true,
    )

    private fun readEnabled(prefs: Preferences): Set<Category> =
        prefs[ENABLED]?.mapNotNull { name -> Category.entries.find { it.name == name } }?.toSet()
            ?: Category.defaults

    private fun readSchedule(prefs: Preferences) = ScheduleConfig(
        mode = enumOr(prefs[MODE], ScheduleMode.OFF),
        dailyMinuteOfDay = prefs[DAILY_MINUTE] ?: ScheduleConfig.DEFAULT_MINUTE,
        customAt = prefs[CUSTOM_AT] ?: 0L,
        repeat = enumOr(prefs[REPEAT], Repeat.NONE),
    )

    private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
        enumValues<E>().find { it.name == name } ?: default

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val DYNAMIC = booleanPreferencesKey("dynamic_color")
        val NOTIFY = booleanPreferencesKey("notify_scheduled")
        val ENABLED = stringSetPreferencesKey("enabled_categories")
        val MODE = stringPreferencesKey("schedule_mode")
        val DAILY_MINUTE = intPreferencesKey("schedule_daily_minute")
        val CUSTOM_AT = longPreferencesKey("schedule_custom_at")
        val REPEAT = stringPreferencesKey("schedule_repeat")
    }
}
