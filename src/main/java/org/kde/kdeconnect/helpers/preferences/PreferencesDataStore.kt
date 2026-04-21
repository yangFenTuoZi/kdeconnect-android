package org.kde.kdeconnect.helpers.preferences

import android.content.Context
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.kde.kdeconnect.BackgroundService
import org.kde.kdeconnect.ui.ThemeUtil
import org.kde.kdeconnect.ui.ThemeUtil.DEFAULT_MODE

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    produceMigrations = { context ->
        listOf(SharedPreferencesMigration(
            context = context,
            sharedPreferencesName = "${context.packageName}_preferences",
            keysToMigrate = setOf("persistentNotification", "device_name_preference", "device_id_preference",
                "theme_pref", "bluetooth_enabled")
            )
        )
    }
)

class PreferencesDataStore (private val context: Context) {
    val data get() = context.dataStore.data

    val notification: Flow<Boolean> = data.map { it[KEY_NOTIFICATION_PREFERENCE] ?: false }
    suspend fun setNotification(value: Boolean) = context.dataStore.edit {
        it[KEY_NOTIFICATION_PREFERENCE] = value
        BackgroundService.instance?.changePersistentNotificationVisibility(value)
    }

    val deviceName: Flow<String> = data.map {
        it[KEY_DEVICE_NAME_PREFERENCE] ?: Build.MODEL
    }
    suspend fun setDeviceName(value: String) {
        context.dataStore.edit { it[KEY_DEVICE_NAME_PREFERENCE] = value }
        BackgroundService.ForceRefreshConnections(context) //Re-send our identity packet
    }

    val deviceNameFetchedFromInternet: Flow<Boolean> = data.map { it[KEY_DEVICE_NAME_FETCHED_FROM_THE_INTERNET] ?: false}
    suspend fun setDeviceNameFetchedFromInternet(value: Boolean) = context.dataStore.edit { it[KEY_DEVICE_NAME_FETCHED_FROM_THE_INTERNET] = value }

    val deviceId: Flow<String?> = data.map { it[KEY_DEVICE_ID_PREFERENCE] }
    suspend fun setDeviceId(value: String) = context.dataStore.edit { it[KEY_DEVICE_ID_PREFERENCE] = value }

    val bluetoothBackend: Flow<Boolean> = data.map { it[KEY_BLUETOOTH_ENABLED] ?: false }
    suspend fun setBluetoothBackend(value: Boolean) {
        context.dataStore.edit { it[KEY_BLUETOOTH_ENABLED] = value }
        BackgroundService.instance?.onNetworkChange(null)
    }

    val theme: Flow<String> = data.map { it[KEY_APP_THEME] ?: DEFAULT_MODE }
    suspend fun setTheme(value: String) {
        context.dataStore.edit { it[KEY_APP_THEME] = value }
        ThemeUtil.applyTheme(value)
    }

    private companion object {
        val KEY_NOTIFICATION_PREFERENCE = booleanPreferencesKey("persistentNotification")
        val KEY_DEVICE_NAME_PREFERENCE = stringPreferencesKey("device_name_preference")
        val KEY_DEVICE_NAME_FETCHED_FROM_THE_INTERNET = booleanPreferencesKey("device_name_downloaded_preference")
        val KEY_DEVICE_ID_PREFERENCE = stringPreferencesKey("device_id_preference")
        val KEY_APP_THEME = stringPreferencesKey("theme_pref")
        val KEY_BLUETOOTH_ENABLED = booleanPreferencesKey("bluetooth_enabled")
    }
}