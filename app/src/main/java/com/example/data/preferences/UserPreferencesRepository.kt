package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "amar_bazar_preferences")

data class OfflineGeneratorSettings(
    val planType: String = "MONTH", // MONTH, WEEK, CUSTOM
    val monthKey: String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date()),
    val weekStartDate: String = LocalDate.now().withDayOfMonth(1).toString(),
    val customStartDate: String = LocalDate.now().withDayOfMonth(1).toString(),
    val customDays: Int = 14,
    val dalMin: Int = 2,
    val saladProb: Double = 0.4,
    val maxAttempts: Int = 500
)

class UserPreferencesRepository(private val context: Context) {

    private val KEY_CURRENT_MONTH = stringPreferencesKey("current_month_key")
    private val KEY_OFFLINE_PLAN_TYPE = stringPreferencesKey("offline_plan_type")
    private val KEY_OFFLINE_MONTH_KEY = stringPreferencesKey("offline_month_key")
    private val KEY_OFFLINE_WEEK_START = stringPreferencesKey("offline_week_start")
    private val KEY_OFFLINE_CUSTOM_START = stringPreferencesKey("offline_custom_start")
    private val KEY_OFFLINE_CUSTOM_DAYS = intPreferencesKey("offline_custom_days")
    private val KEY_OFFLINE_DAL_MIN = intPreferencesKey("offline_dal_min")
    private val KEY_OFFLINE_SALAD_PROB = doublePreferencesKey("offline_salad_prob")
    private val KEY_OFFLINE_MAX_ATTEMPTS = intPreferencesKey("offline_max_attempts")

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

    val offlineGeneratorSettings: Flow<OfflineGeneratorSettings> = context.dataStore.data.map { prefs ->
        val defaultMonth = getDefaultCurrentMonthKey()
        val defaultFirstOfMonth = "$defaultMonth-01"
        OfflineGeneratorSettings(
            planType = prefs[KEY_OFFLINE_PLAN_TYPE] ?: "MONTH",
            monthKey = prefs[KEY_OFFLINE_MONTH_KEY] ?: defaultMonth,
            weekStartDate = prefs[KEY_OFFLINE_WEEK_START] ?: defaultFirstOfMonth,
            customStartDate = prefs[KEY_OFFLINE_CUSTOM_START] ?: defaultFirstOfMonth,
            customDays = (prefs[KEY_OFFLINE_CUSTOM_DAYS] ?: 14).coerceIn(1, 90),
            dalMin = (prefs[KEY_OFFLINE_DAL_MIN] ?: 2).coerceIn(0, 3),
            saladProb = prefs[KEY_OFFLINE_SALAD_PROB] ?: 0.4,
            maxAttempts = prefs[KEY_OFFLINE_MAX_ATTEMPTS] ?: 500
        )
    }

    suspend fun saveOfflineGeneratorSettings(settings: OfflineGeneratorSettings) {
        context.dataStore.edit { prefs ->
            prefs[KEY_OFFLINE_PLAN_TYPE] = settings.planType
            prefs[KEY_OFFLINE_MONTH_KEY] = settings.monthKey
            prefs[KEY_OFFLINE_WEEK_START] = settings.weekStartDate
            prefs[KEY_OFFLINE_CUSTOM_START] = settings.customStartDate
            prefs[KEY_OFFLINE_CUSTOM_DAYS] = settings.customDays.coerceIn(1, 90)
            prefs[KEY_OFFLINE_DAL_MIN] = settings.dalMin.coerceIn(0, 3)
            prefs[KEY_OFFLINE_SALAD_PROB] = settings.saladProb
            prefs[KEY_OFFLINE_MAX_ATTEMPTS] = settings.maxAttempts
        }
    }
}
