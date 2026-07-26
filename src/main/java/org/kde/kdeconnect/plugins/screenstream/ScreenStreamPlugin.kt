/*
 * SPDX-FileCopyrightText: 2026 KDE Connect Developers
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */
package org.kde.kdeconnect.plugins.screenstream

import android.app.Activity
import android.content.Intent
import android.util.Log
import org.json.JSONArray
import org.kde.kdeconnect.NetworkPacket
import org.kde.kdeconnect.helpers.ThreadHelper
import org.kde.kdeconnect.plugins.Plugin
import org.kde.kdeconnect.plugins.PluginFactory.LoadablePlugin
import org.kde.kdeconnect_tp.R
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets
import java.util.concurrent.atomic.AtomicInteger

@LoadablePlugin
class ScreenStreamPlugin : Plugin() {
    interface Listener {
        fun onScreenStreamStateChanged()
        fun onScreenStreamFrame(jpegFrame: ByteArray) = Unit
    }

    private val listeners = mutableSetOf<Listener>()
    private val streamGeneration = AtomicInteger(0)

    @Volatile
    private var currentPayload: NetworkPacket.Payload? = null

    var portalAvailable: Boolean? = null
        private set
    var active: Boolean = false
        private set
    var status: String? = null
        private set
    var message: String? = null
        private set
    var preferredWidth: Int = 1280
        private set
    var preferredHeight: Int = 720
        private set
    var preferredFps: Int = 30
        private set
    var sourceTypes: List<String> = emptyList()
        private set
    var codecs: List<String> = emptyList()
        private set
    var transports: List<String> = emptyList()
        private set
    var screens: List<String> = emptyList()
        private set

    override val displayName: String
        get() = context.resources.getString(R.string.pref_plugin_screenstream)

    override val description: String
        get() = context.resources.getString(R.string.pref_plugin_screenstream_desc)

    override fun getUiButtons(): List<PluginUiButton> = listOf(
        PluginUiButton(
            context.getString(R.string.open_screenstream),
            R.drawable.ic_open_in_full_24dp
        ) { parentActivity: Activity ->
            val intent = Intent(parentActivity, ScreenStreamActivity::class.java)
            intent.putExtra(DEVICE_ID_KEY, device.deviceId)
            parentActivity.startActivity(intent)
        }
    )

    override fun onCreate(): Boolean {
        requestCapabilities()
        return true
    }

    override fun onPacketReceived(np: NetworkPacket): Boolean {
        if (np.type != PACKET_TYPE_SCREENSTREAM) {
            Log.e(LOG_TAG, "Screen stream plugin received unexpected packet type: ${np.type}")
            return false
        }

        if (np.has("portalAvailable")) {
            portalAvailable = np.getBoolean("portalAvailable")
        }
        if (np.has("active")) {
            active = np.getBoolean("active")
        }
        if (np.has("status")) {
            status = np.getString("status")
        }
        if (np.has("message")) {
            message = np.getString("message")
        }
        if (np.has("preferredWidth")) {
            preferredWidth = np.getInt("preferredWidth", preferredWidth)
        }
        if (np.has("preferredHeight")) {
            preferredHeight = np.getInt("preferredHeight", preferredHeight)
        }
        if (np.has("preferredFps")) {
            preferredFps = np.getInt("preferredFps", preferredFps)
        }

        sourceTypes = np.getStringList("sourceTypes", sourceTypes) ?: sourceTypes
        codecs = np.getJSONArray("codecs")?.namesFromObjects("name") ?: codecs
        transports = np.getJSONArray("transports")?.namesFromObjects("name") ?: transports
        screens = np.getJSONArray("screens")?.screenNames() ?: screens

        val payload = np.payload
        if (payload != null && np.hasPayload()) {
            active = true
            status = "streaming"
            startPayloadReader(payload)
        } else if (status == "stopped" || status == "failed") {
            closeCurrentPayload()
        }

        notifyListeners()
        return true
    }

    override fun onDestroy() {
        closeCurrentPayload()
        super.onDestroy()
    }

    fun addListener(listener: Listener) {
        synchronized(listeners) {
            listeners.add(listener)
        }
    }

    fun removeListener(listener: Listener) {
        synchronized(listeners) {
            listeners.remove(listener)
        }
    }

    fun requestCapabilities() {
        if (!isDeviceInitialized) {
            return
        }

        val np = NetworkPacket(PACKET_TYPE_SCREENSTREAM_REQUEST).apply {
            this["action"] = "capabilities"
            this["requestCapabilities"] = true
        }
        device.sendPacket(np)
    }

    fun startStream() {
        val np = NetworkPacket(PACKET_TYPE_SCREENSTREAM_REQUEST).apply {
            this["action"] = "start"
            this["sourceType"] = sourceTypes.firstOrNull() ?: "screen"
            this["codec"] = codecs.firstOrNull() ?: "mjpeg"
            this["maxWidth"] = preferredWidth
            this["maxHeight"] = preferredHeight
            this["fps"] = preferredFps
        }
        device.sendPacket(np)
        status = "starting"
        message = null
        notifyListeners()
    }

    fun stopStream() {
        val np = NetworkPacket(PACKET_TYPE_SCREENSTREAM_REQUEST).apply {
            this["action"] = "stop"
        }
        device.sendPacket(np)
        closeCurrentPayload()
        status = "stopping"
        notifyListeners()
    }

    override val supportedPacketTypes: Array<String> = arrayOf(PACKET_TYPE_SCREENSTREAM)
    override val outgoingPacketTypes: Array<String> = arrayOf(PACKET_TYPE_SCREENSTREAM_REQUEST)

    private fun notifyListeners() {
        val snapshot = synchronized(listeners) {
            listeners.toList()
        }
        snapshot.forEach { it.onScreenStreamStateChanged() }
    }

    private fun notifyFrameListeners(jpegFrame: ByteArray) {
        val snapshot = synchronized(listeners) {
            listeners.toList()
        }
        snapshot.forEach { it.onScreenStreamFrame(jpegFrame) }
    }

    private fun startPayloadReader(payload: NetworkPacket.Payload) {
        val generation = streamGeneration.incrementAndGet()
        currentPayload?.close()
        currentPayload = payload

        ThreadHelper.execute {
            try {
                val inputStream = payload.inputStream ?: throw IOException("Screen stream payload has no input stream")
                val header = ByteArray(STREAM_HEADER.size)
                readFullyAllowingTimeouts(inputStream, header, generation)
                if (!header.contentEquals(STREAM_HEADER)) {
                    throw IOException("Unexpected screen stream header")
                }

                val frameHeader = ByteArray(FRAME_HEADER_SIZE)
                while (streamGeneration.get() == generation) {
                    readFullyAllowingTimeouts(inputStream, frameHeader, generation)
                    val metadata = ByteBuffer.wrap(frameHeader).order(ByteOrder.BIG_ENDIAN)
                    val frameSize = metadata.int
                    metadata.long // presentation timestamp, reserved for latency metrics
                    if (frameSize <= 0 || frameSize > MAX_FRAME_SIZE) {
                        throw IOException("Invalid screen stream frame size: $frameSize")
                    }
                    val jpegFrame = ByteArray(frameSize)
                    readFullyAllowingTimeouts(inputStream, jpegFrame, generation)
                    notifyFrameListeners(jpegFrame)
                }
            } catch (e: EOFException) {
                Log.i(LOG_TAG, "Screen stream closed")
            } catch (e: IOException) {
                if (streamGeneration.get() == generation) {
                    Log.e(LOG_TAG, "Screen stream reader failed", e)
                    status = "failed"
                    message = e.localizedMessage
                }
            } finally {
                if (streamGeneration.get() == generation) {
                    currentPayload = null
                    active = false
                    if (status == "streaming" || status == "stopping") {
                        status = "stopped"
                    }
                    payload.close()
                    notifyListeners()
                }
            }
        }
    }

    private fun readFullyAllowingTimeouts(inputStream: InputStream, buffer: ByteArray, generation: Int) {
        var offset = 0
        while (offset < buffer.size && streamGeneration.get() == generation) {
            try {
                val read = inputStream.read(buffer, offset, buffer.size - offset)
                if (read < 0) {
                    throw EOFException()
                }
                offset += read
            } catch (e: SocketTimeoutException) {
                if (streamGeneration.get() != generation) {
                    return
                }
            }
        }
    }

    private fun closeCurrentPayload() {
        streamGeneration.incrementAndGet()
        currentPayload?.close()
        currentPayload = null
        active = false
    }

    private fun JSONArray.namesFromObjects(field: String): List<String> {
        return (0 until length()).mapNotNull { index ->
            optJSONObject(index)?.optString(field)?.takeIf { it.isNotBlank() }
        }
    }

    private fun JSONArray.screenNames(): List<String> {
        return (0 until length()).mapNotNull { index ->
            val screen = optJSONObject(index) ?: return@mapNotNull null
            val name = screen.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val width = screen.optInt("width", 0)
            val height = screen.optInt("height", 0)
            if (width > 0 && height > 0) {
                "$name (${width}x$height)"
            } else {
                name
            }
        }
    }

    companion object {
        const val DEVICE_ID_KEY: String = "deviceId"

        private const val PACKET_TYPE_SCREENSTREAM = "kdeconnect.screenstream"
        private const val PACKET_TYPE_SCREENSTREAM_REQUEST = "kdeconnect.screenstream.request"
        private const val LOG_TAG = "ScreenStreamPlugin"
        private const val MAX_FRAME_SIZE = 16 * 1024 * 1024
        private const val FRAME_HEADER_SIZE = 12
        private val STREAM_HEADER = "KDECONNECT_SCREENSTREAM_MJPEG_1\n".toByteArray(StandardCharsets.US_ASCII)
    }
}
