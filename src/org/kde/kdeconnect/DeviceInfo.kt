/*
 * SPDX-FileCopyrightText: 2023 Albert Vaca Cintora <albertvaka@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect

import android.content.Context
import android.content.SharedPreferences
import android.graphics.drawable.Drawable
import android.util.Base64
import androidx.core.content.ContextCompat
import org.kde.kdeconnect.Helpers.SecurityHelpers.SslHelper
import org.kde.kdeconnect_tp.R
import java.security.cert.Certificate
import java.security.cert.CertificateEncodingException

class DeviceInfo(
    @JvmField val id : String,
    @JvmField val certificate : Certificate,
    @JvmField var name : String,
    @JvmField var type : DeviceType,
    @JvmField var outgoingCapabilities : Set<String>? = null,
    @JvmField var incomingCapabilities : Set<String>? = null,
    @JvmField var protocolVersion : Int = 0
) {

    // Capabilities and protocol version are not persisted
    fun saveInSettings(settings: SharedPreferences) {
        val editor = settings.edit()
        try {
            val encodedCertificate = Base64.encodeToString(certificate.encoded, 0)
            editor.putString("certificate", encodedCertificate)
        } catch (e: CertificateEncodingException) {
            throw RuntimeException(e)
        }
        editor.putString("deviceName", name)
        editor.putString("deviceType", type.toString())
        editor.apply()
    }

    // Doesn't include the certificate
    fun toIdentityPacket(): NetworkPacket? {
        val np = NetworkPacket(NetworkPacket.PACKET_TYPE_IDENTITY)
        np.set("deviceId", id)
        np.set("deviceName", name)
        np.set("protocolVersion", protocolVersion)
        np.set("deviceType", type.toString())
        np.set("incomingCapabilities", incomingCapabilities)
        np.set("outgoingCapabilities", outgoingCapabilities)
        return np
    }

    companion object {
        @JvmStatic
        fun loadFromSettings(context : Context, deviceId: String, settings: SharedPreferences): DeviceInfo {
            val deviceName = settings.getString("deviceName", "unknown")!!
            val deviceType = DeviceType.fromString(settings.getString("deviceType", "desktop")!!)
            val certificate = SslHelper.getDeviceCertificate(context, deviceId)
            return DeviceInfo(id = deviceId, name = deviceName, type = deviceType, certificate = certificate)
        }
        @JvmStatic
        fun fromIdentityPacketAndCert(identityPacket : NetworkPacket, certificate : Certificate): DeviceInfo {
            val deviceId = identityPacket.getString("deviceId")
            val deviceName = identityPacket.getString("deviceName", "unknown")
            val protocolVersion = identityPacket.getInt("protocolVersion")
            val deviceType = DeviceType.fromString(identityPacket.getString("deviceType", "desktop"))
            val incomingCapabilities = identityPacket.getStringSet("incomingCapabilities")
            val outgoingCapabilities = identityPacket.getStringSet("outgoingCapabilities")
            return DeviceInfo(id = deviceId, name = deviceName, type = deviceType, certificate = certificate,
                protocolVersion = protocolVersion, incomingCapabilities = incomingCapabilities, outgoingCapabilities = outgoingCapabilities)
        }
    }

}


enum class DeviceType {
    Phone, Tablet, Computer, Tv;

    override fun toString(): String {
        return when (this) {
            Tablet -> "tablet"
            Phone -> "phone"
            Tv -> "tv"
            else -> "desktop"
        }
    }

    fun getIcon(context: Context?): Drawable? {
        val drawableId: Int = when (this) {
            Phone -> R.drawable.ic_device_phone_32dp
            Tablet -> R.drawable.ic_device_tablet_32dp
            Tv -> R.drawable.ic_device_tv_32dp
            else -> R.drawable.ic_device_laptop_32dp
        }
        return ContextCompat.getDrawable(context!!, drawableId)
    }

    companion object {
        @JvmStatic
        fun fromString(s: String): DeviceType {
            if ("tablet" == s) return Tablet
            if ("phone" == s) return Phone
            return if ("tv" == s) Tv else Computer
            //Default
        }
    }
}
