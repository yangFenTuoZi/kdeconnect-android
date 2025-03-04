/*
 * SPDX-FileCopyrightText: 2025 Daniels Šatcs <dev@dshatz.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */
package org.kde.kdeconnect.Plugins.GeolocationPlugin

import android.Manifest
import android.location.OnNmeaMessageListener
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.fragment.app.DialogFragment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.kde.kdeconnect.NetworkPacket
import org.kde.kdeconnect.Plugins.Plugin
import org.kde.kdeconnect.Plugins.PluginFactory.LoadablePlugin
import org.kde.kdeconnect.UserInterface.MainActivity
import org.kde.kdeconnect.UserInterface.StartActivityAlertDialogFragment
import org.kde.kdeconnect_tp.R

@RequiresApi(Build.VERSION_CODES.N)
@LoadablePlugin
class GeolocationPlugin : Plugin(), OnNmeaMessageListener {
    override val displayName: String
        get() = context.resources.getString(R.string.pref_plugin_geolocation)

    override val description: String
        get() = context.resources.getString(R.string.pref_plugin_geolocation_desc)

    override val requiredPermissions: Array<String> = arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    override val optionalPermissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    override val minSdk: Int = Build.VERSION_CODES.N

    private val _locationRequested: MutableStateFlow<Boolean> = MutableStateFlow(false)
    val locationRequested = _locationRequested.asStateFlow()

    override fun onPacketReceived(np: NetworkPacket): Boolean {
        if (np.type != PACKET_TYPE_LOCATION_REQUEST) {
            Log.e(LOG_TAG, "Geolocation plugin should not receive packets other than location requests!")
            return false
        }

        val shouldEnable = np.getBoolean(KEY_ENABLE_SENDING);
        Log.d(LOG_TAG, "Received enable! $shouldEnable")
        _locationRequested.tryEmit(shouldEnable)
        return true
    }

    override fun displayInContextMenu(): Boolean {
        return true
    }

    override val supportedPacketTypes: Array<String>
        get() = arrayOf(PACKET_TYPE_LOCATION_REQUEST)

    override val outgoingPacketTypes: Array<String>
        get() = arrayOf(PACKET_TYPE_LOCATION_NMEA)

    private val nmeaChannel = Channel<String>(Channel.UNLIMITED)


    override fun onCreate(): Boolean {
        super.onCreate()
        CoroutineScope(Dispatchers.IO).launch {
            for (nmea in nmeaChannel) {
                device.sendPacket(NetworkPacket(PACKET_TYPE_LOCATION_NMEA).also {
                    it.set(KEY_NMEA, nmea)
                })
            }
        }
        return true
    }

    companion object {
        private const val PACKET_TYPE_LOCATION_REQUEST = "kdeconnect.geolocation.request"
        private const val PACKET_TYPE_LOCATION_NMEA = "kdeconnect.geolocation.nmea"
        private const val LOG_TAG = "GeolocationPlugin"
        private const val KEY_NMEA = "nmea"
        private const val KEY_ENABLE_SENDING = "enable"
    }

    override fun onNmeaMessage(p0: String?, p1: Long) {
        if (p0 != null) nmeaChannel.trySend(p0)
    }
}
