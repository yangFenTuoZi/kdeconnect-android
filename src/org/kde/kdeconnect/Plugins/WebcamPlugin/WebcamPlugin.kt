/*
 * SPDX-FileCopyrightText: 2025 Adam Fallon <adam.eric.fallon@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */
package org.kde.kdeconnect.Plugins.WebcamPlugin

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import org.kde.kdeconnect.NetworkPacket
import org.kde.kdeconnect.Plugins.Plugin
import org.kde.kdeconnect.Plugins.PluginFactory.LoadablePlugin
import org.kde.kdeconnect_tp.R

@LoadablePlugin
class WebcamPlugin : Plugin() {
    override val displayName: String
        get() = context.resources.getString(R.string.pref_plugin_webcam)

    override val description: String
        get() = context.resources.getString(R.string.pref_plugin_webcam_desc)

    @DrawableRes
    override val icon: Int = R.drawable.mpris_plugin_action_24dp

    override val permissionExplanation: Int
        get() = R.string.webcam_permission_explanation

    override fun checkRequiredPermissions(): Boolean {
        val camera = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
        val microphone = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
        return camera == PackageManager.PERMISSION_GRANTED &&
                microphone == PackageManager.PERMISSION_GRANTED
    }

    override val requiredPermissions: Array<String>
        get() = arrayOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
        )

    override fun onPacketReceived(np: NetworkPacket): Boolean {
        if (np.type != PACKET_TYPE_WEBCAM) {
            Log.e(LOG_TAG, "Webcam plugin should not receive packets other than webcam packets!")
            return false
        }

        if (!checkRequiredPermissions()) {
            Log.e(LOG_TAG, "Camera/microphone permission not granted!")
            return false
        }

        val _addresses = np.getJSONArray("addresses")
        if (_addresses == null) {
            Log.e(LOG_TAG, "No provided IP addresses!")
            return false
        }

        val addresses = Array(_addresses.length()) { index ->
            _addresses.getString(index)
        }

        val port = np.getInt("port")
        if (port == -1) {
            Log.e(LOG_TAG, "Invalid port number from webcam packet!")
            return false
        }

        Intent(context, WebcamService::class.java).also {
            it.action = WebcamService.Actions.START.toString()
            it.putExtra("port", port)
            it.putExtra("addresses", addresses)
            it.putExtra("width", np.getInt("width", 640))
            it.putExtra("height", np.getInt("height", 480))
            it.putExtra("fps", np.getInt("fps", 30))
            it.putExtra("rotation", np.getInt("rotation", 0))
            it.putExtra("bitrate", np.getInt("bitrate", -1))
            context.startService(it)
        }

        return true
    }

    override val supportedPacketTypes: Array<String>
        get() = arrayOf(PACKET_TYPE_WEBCAM)

    override val outgoingPacketTypes: Array<String>
        get() = arrayOf(PACKET_TYPE_WEBCAM)

    companion object {
        private const val PACKET_TYPE_WEBCAM = "kdeconnect.webcam.request_stream"
        private const val LOG_TAG = "WebcamPlugin"
    }
}
