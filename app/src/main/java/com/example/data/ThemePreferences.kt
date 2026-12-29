package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kwanzaPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "kwanzamarket_prefs")

class ThemePreferences(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")

    val themeMode: Flow<ThemeMode> = context.applicationContext.kwanzaPrefsDataStore.data.map { prefs ->
        val raw = prefs[themeKey]
        enumValues<ThemeMode>().firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.applicationContext.kwanzaPrefsDataStore.edit { prefs ->
            prefs[themeKey] = mode.name
        }
    }
}
