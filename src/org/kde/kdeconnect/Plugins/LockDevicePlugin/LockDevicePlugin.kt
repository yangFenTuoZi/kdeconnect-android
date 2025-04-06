/*
 * SPDX-FileCopyrightText: 2014 Albert Vaca Cintora <albertvaka@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */
package org.kde.kdeconnect.Plugins.LockDevicePlugin

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.annotation.DrawableRes
import org.kde.kdeconnect.NetworkPacket
import org.kde.kdeconnect.Plugins.Plugin
import org.kde.kdeconnect.Plugins.PluginFactory.LoadablePlugin
import org.kde.kdeconnect_tp.R

@LoadablePlugin
class LockDevicePlugin : Plugin() {
    override val displayName: String
        get() = context.resources.getString(R.string.pref_plugin_lock_device)

    override val description: String
        get() = context.resources.getString(R.string.pref_plugin_lock_device_desc)

    @DrawableRes
    override var icon: Int = R.drawable.baseline_lock_24

    private var mIsRemoteLocked = false

    override fun onCreate(): Boolean {
        sendPacket("requestLocked", true)
        return true
    }

    override fun onPacketReceived(np: NetworkPacket): Boolean {
        if (np.has("isLocked")) {
            updateRemoteLockState(np.getBoolean("isLocked"))
            return true
        }

        if (np.has("lockResult")) {
            val lockSuccess = np.getBoolean("lockResult")
            val message = if (lockSuccess) {
                R.string.pref_plugin_lock_device_success
            } else {
                R.string.pref_plugin_lock_device_failure
            }

            Handler(Looper.getMainLooper()).post {
                Toast.makeText(
                    this.context,
                    message,
                    Toast.LENGTH_SHORT
                ).show()
            }

            return true
        }

        return true
    }

    private fun updateRemoteLockState(isLocked: Boolean) {
        mIsRemoteLocked = isLocked
        mutableActionName.value = context.getString(
            if (isLocked) {
                R.string.pref_plugin_lock_device_unlock
            } else {
                R.string.pref_plugin_lock_device
            }
        )
    }

    override fun displayAsButton(context: Context): Boolean = true

    override fun startMainActivity(parentActivity: Activity) {
        if (isDeviceInitialized) {
            sendPacket("setLocked", !mIsRemoteLocked)
        }
    }

    private fun sendPacket(request: String, value: Boolean) {
        val np = NetworkPacket(PACKET_TYPE_LOCK_REQUEST)
        np[request] = value
        device.sendPacket(np)
    }

    override val supportedPacketTypes: Array<String>
        get() = arrayOf(PACKET_TYPE_LOCK)

    override val outgoingPacketTypes: Array<String>
        get() = arrayOf(PACKET_TYPE_LOCK_REQUEST)

    companion object {
        private const val PACKET_TYPE_LOCK = "kdeconnect.lock"
        private const val PACKET_TYPE_LOCK_REQUEST = "kdeconnect.lock.request"
    }
}
