package com.kent1ukr.glucochart.phone.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

/** The app's light/dark choice. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

interface ThemeSettings {
    val themeMode: Flow<ThemeMode>
    suspend fun setThemeMode(mode: ThemeMode)
}

/**
 * Keeps the choice in its own DataStore file ("phone_settings"), apart from the shared
 * "credentials" store. Must be a singleton: DataStore allows one instance per file.
 */
class DataStoreThemeSettings(context: Context) : ThemeSettings {
    private val store: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        produceFile = { context.applicationContext.preferencesDataStoreFile(FILE_NAME) },
    )

    override val themeMode: Flow<ThemeMode> = store.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { prefs -> parse(prefs[KEY]) }

    override suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[KEY] = mode.name }
    }

    companion object {
        const val FILE_NAME = "phone_settings"
        private val KEY = stringPreferencesKey("theme_mode")

        /** Unknown or missing values fall back to following the system. */
        fun parse(value: String?): ThemeMode =
            ThemeMode.entries.firstOrNull { it.name == value } ?: ThemeMode.SYSTEM
    }
}
