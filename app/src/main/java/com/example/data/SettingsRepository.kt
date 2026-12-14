package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "mercato_settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val DARK_THEME_OVERRIDE = booleanPreferencesKey("dark_theme_override")
    }

    val isDarkThemeOverride: Flow<Boolean?> = context.settingsDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> prefs[Keys.DARK_THEME_OVERRIDE] }

    suspend fun setDarkThemeOverride(isDark: Boolean?) {
        context.settingsDataStore.edit { prefs ->
            if (isDark == null) {
                prefs.remove(Keys.DARK_THEME_OVERRIDE)
            } else {
                prefs[Keys.DARK_THEME_OVERRIDE] = isDark
            }
        }
    }
}
