package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "amar_bazar_preferences")

class UserPreferencesRepository(private val context: Context) {

    private val KEY_CURRENT_MONTH = stringPreferencesKey("current_month_key")

    fun getDefaultCurrentMonthKey(): String {
        return SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
    }

    val currentMonthKey: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_CURRENT_MONTH] ?: getDefaultCurrentMonthKey()
    }

    suspend fun setCurrentMonthKey(monthKey: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_CURRENT_MONTH] = monthKey
        }
    }
}
