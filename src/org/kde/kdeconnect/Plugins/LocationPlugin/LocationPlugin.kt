/*
 * SPDX-FileCopyrightText: 2014 Albert Vaca Cintora <albertvaka@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */
package org.kde.kdeconnect.Plugins.LocationPlugin

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.OnNmeaMessageListener
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.chunked
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import org.apache.commons.lang3.mutable.Mutable
import org.kde.kdeconnect.Helpers.NotificationHelper
import org.kde.kdeconnect.NetworkPacket
import org.kde.kdeconnect.Plugins.Plugin
import org.kde.kdeconnect.Plugins.PluginFactory.LoadablePlugin
import org.kde.kdeconnect.UserInterface.MainActivity
import org.kde.kdeconnect_tp.R

@RequiresApi(Build.VERSION_CODES.N)
@LoadablePlugin
class LocationPlugin : Plugin(), OnNmeaMessageListener {
    override val displayName: String
        get() = context.resources.getString(R.string.pref_plugin_location)

    override val description: String
        get() = context.resources.getString(R.string.pref_plugin_location_desc)

    override val requiredPermissions: Array<String> = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

    private val _locationRequested: MutableStateFlow<Boolean> = MutableStateFlow(false)
    val locationRequested = _locationRequested.asStateFlow()

    override fun onPacketReceived(np: NetworkPacket): Boolean {
        if (np.type != PACKET_TYPE_LOCATION) {
            Log.e(LOG_TAG, "Location plugin should not receive packets other than location requests!")
            return false
        }

        val shouldEnable = np.getBoolean(KEY_ENABLE_SENDING);
        Log.d(LOG_TAG, "Received enable! $shouldEnable")
        _locationRequested.tryEmit(shouldEnable)
        return true
    }

    override val actionName: String
        get() = context.getString(R.string.send_location)

    override fun startMainActivity(parentActivity: Activity) {
        if (isDeviceInitialized) {
            device.sendPacket(NetworkPacket(PACKET_TYPE_LOCATION))
        }
    }

    override fun displayInContextMenu(): Boolean {
        return true
    }

    override val supportedPacketTypes: Array<String>
        get() = arrayOf(PACKET_TYPE_LOCATION)

    override val outgoingPacketTypes: Array<String>
        get() = arrayOf(PACKET_TYPE_LOCATION)

    private val nmeaChannel = Channel<String>(Channel.UNLIMITED)


    override fun onCreate(): Boolean {
        super.onCreate()
        CoroutineScope(Dispatchers.IO).launch {
            for (nmea in nmeaChannel) {
                device.sendPacket(NetworkPacket(PACKET_TYPE_LOCATION).also {
                    it.set(KEY_NMEA, nmea)
                })
            }
        }
        return true
    }

    companion object {
        private const val PACKET_TYPE_LOCATION = "kdeconnect.location"
        private const val LOG_TAG = "LocationPlugin"
        private const val KEY_NMEA = "nmea"
        private const val KEY_ENABLE_SENDING = "enable"
    }

    override fun onNmeaMessage(p0: String?, p1: Long) {
        Log.d(LOG_TAG, "NMEA: $p0")
        if (p0 != null) nmeaChannel.trySend(p0)
    }
}
