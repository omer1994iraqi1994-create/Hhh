package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AlertPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.alertDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "asiacell_alert_prefs",
)

class AlertPreferencesDataStore(private val context: Context) {

    private object Keys {
        val WEAK_SIGNAL = booleanPreferencesKey("weak_signal_alert")
        val IMPROVED_SIGNAL = booleanPreferencesKey("improved_signal_alert")
        val CONNECTIVITY = booleanPreferencesKey("connectivity_alert")
        val REFRESH_SEC = intPreferencesKey("auto_refresh_sec")
    }

    val preferencesFlow: Flow<AlertPreferences> = context.alertDataStore.data.map { prefs ->
        AlertPreferences(
            weakSignalAlert = prefs[Keys.WEAK_SIGNAL] ?: true,
            improvedSignalAlert = prefs[Keys.IMPROVED_SIGNAL] ?: true,
            connectivityAlert = prefs[Keys.CONNECTIVITY] ?: true,
            autoRefreshSeconds = (prefs[Keys.REFRESH_SEC] ?: 4).coerceIn(3, 15),
        )
    }

    suspend fun setWeakSignalAlert(enabled: Boolean) {
        context.alertDataStore.edit { it[Keys.WEAK_SIGNAL] = enabled }
    }

    suspend fun setImprovedSignalAlert(enabled: Boolean) {
        context.alertDataStore.edit { it[Keys.IMPROVED_SIGNAL] = enabled }
    }

    suspend fun setConnectivityAlert(enabled: Boolean) {
        context.alertDataStore.edit { it[Keys.CONNECTIVITY] = enabled }
    }
}
