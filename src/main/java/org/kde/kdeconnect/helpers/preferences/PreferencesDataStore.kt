package org.kde.kdeconnect.helpers.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.kde.kdeconnect.BackgroundService
import org.kde.kdeconnect.ui.ThemeUtil
import org.koin.core.component.KoinComponent

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class PreferencesDataStore (private val context: Context): KoinComponent {
    val data get() = context.dataStore.data

    val notification: Flow<Boolean> = data.map { it[NOTIFICATION] ?: false }
    suspend fun setNotification(value: Boolean) = context.dataStore.edit { it[NOTIFICATION] = value }

    val deviceName: Flow<String> = data.map { it[DEVICE_NAME] ?: "My Phone"}
    suspend fun setDeviceName(value: String) {
        context.dataStore.edit { it[DEVICE_NAME] = value }
        BackgroundService.ForceRefreshConnections(context) //Re-send our identity packet
    }

    val bluetoothBackend: Flow<Boolean> = data.map { it[BLUETOOTH_BACKEND] ?: false }
    suspend fun setBluetoothBackend(value: Boolean) {
        context.dataStore.edit { it[BLUETOOTH_BACKEND] = value }
        BackgroundService.instance?.onNetworkChange(null)
    }

    val theme: Flow<String> = data.map { it[THEME] ?: "default" }
    suspend fun setTheme(value: String) {
        context.dataStore.edit { it[THEME] = value }
        ThemeUtil.applyTheme(value)
    }

    private companion object {
        val NOTIFICATION = booleanPreferencesKey("notification")
        val DEVICE_NAME = stringPreferencesKey("name")
        val THEME = stringPreferencesKey("theme_pref")
        val BLUETOOTH_BACKEND = booleanPreferencesKey("bluetooth")
    }
}