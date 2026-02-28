package org.kde.kdeconnect.helpers.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.koin.core.component.KoinComponent

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class PreferencesDataStore (private val context: Context): KoinComponent {
    val data get() = context.dataStore.data

    val notification: Flow<Boolean> = data.map { it[NOTIFICATION] ?: false }
    suspend fun setNotification(value: Boolean) = context.dataStore.edit { it[NOTIFICATION] = value }

    private companion object {
        val NOTIFICATION = booleanPreferencesKey("notification")
    }
}