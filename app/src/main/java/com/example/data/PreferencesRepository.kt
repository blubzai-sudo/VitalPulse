package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.sensor.StepSensitivity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.vitalPulseDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vitalpulse_preferences"
)

data class StepSensorBaseline(
    val dateKey: String,
    val baselineCount: Int
)

class PreferencesRepository(private val context: Context) {

    private val dataStore = context.applicationContext.vitalPulseDataStore

    val themeModeFlow: Flow<ThemeMode> = dataStore.data.map { prefs ->
        ThemeMode.fromRaw(prefs[KEY_THEME_MODE])
    }

    val stepSensitivityFlow: Flow<StepSensitivity> = dataStore.data.map { prefs ->
        StepSensitivity.fromRaw(prefs[KEY_STEP_SENSITIVITY])
    }

    val backgroundStepTrackingFlow: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_BACKGROUND_STEP_TRACKING] ?: false
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setStepSensitivity(sensitivity: StepSensitivity) {
        dataStore.edit { prefs ->
            prefs[KEY_STEP_SENSITIVITY] = sensitivity.name
        }
    }

    suspend fun getStepSensitivity(): StepSensitivity {
        val prefs = dataStore.data.first()
        return StepSensitivity.fromRaw(prefs[KEY_STEP_SENSITIVITY])
    }

    suspend fun setBackgroundStepTrackingEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_BACKGROUND_STEP_TRACKING] = enabled
        }
    }

    suspend fun getStepBaseline(): StepSensorBaseline? {
        val prefs = dataStore.data.first()
        val dateKey = prefs[KEY_STEP_BASELINE_DATE] ?: return null
        val count = prefs[KEY_STEP_BASELINE_COUNT] ?: return null
        return StepSensorBaseline(dateKey = dateKey, baselineCount = count)
    }

    suspend fun saveStepBaseline(dateKey: String, baselineCount: Int) {
        dataStore.edit { prefs ->
            prefs[KEY_STEP_BASELINE_DATE] = dateKey
            prefs[KEY_STEP_BASELINE_COUNT] = baselineCount
        }
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_STEP_SENSITIVITY = stringPreferencesKey("step_sensitivity")
        private val KEY_BACKGROUND_STEP_TRACKING = booleanPreferencesKey("background_step_tracking")
        private val KEY_STEP_BASELINE_DATE = stringPreferencesKey("step_baseline_date")
        private val KEY_STEP_BASELINE_COUNT = intPreferencesKey("step_baseline_count")
    }
}
