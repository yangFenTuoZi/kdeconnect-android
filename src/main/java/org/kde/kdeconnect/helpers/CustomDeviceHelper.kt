/*
 * SPDX-FileCopyrightText: 2026 Saul Cintero Chocarro <scintero@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.helpers

import android.content.Context
import android.preference.PreferenceManager
import androidx.core.content.edit
import org.kde.kdeconnect.DeviceHost

object CustomDeviceHelper {
    private const val KEY_CUSTOM_DEVLIST_PREFERENCE = "device_list_preference"
    private const val IP_DELIM = ","

    @JvmStatic
    fun getCustomDeviceList(context: Context): List<DeviceHost> {
        val sharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)
        val deviceListPrefs = sharedPreferences.getString(KEY_CUSTOM_DEVLIST_PREFERENCE, "") ?: ""
        return deserializeIpList(deviceListPrefs).sortedBy { it.toString() }
    }

    @JvmStatic
    fun saveCustomDeviceList(context: Context, list: List<DeviceHost>) {
        val sharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)
        val serialized = list.joinToString(IP_DELIM)
        sharedPreferences.edit {
            putString(KEY_CUSTOM_DEVLIST_PREFERENCE, serialized)
        }
    }

    private fun deserializeIpList(serialized: String): List<DeviceHost> {
        if (serialized.isEmpty()) return emptyList()
        return serialized.split(IP_DELIM).mapNotNull { DeviceHost.toDeviceHostOrNull(it) }
    }
}
