package org.kde.kdeconnect.plugins.remotekeyboard

import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.FOCUS_INPUT
import androidx.annotation.RequiresApi
import org.kde.kdeconnect.NetworkPacket
import org.kde.kdeconnect.plugins.Plugin
import org.kde.kdeconnect.plugins.PluginFactory.LoadablePlugin
import org.kde.kdeconnect.plugins.remotekeyboard_old.RemoteKeyboardPluginOld
import org.kde.kdeconnect.plugins.remotekeyboard_old.RemoteKeyboardPluginOld.MousePadPacketType
import org.kde.kdeconnect_tp.R

@RequiresApi(Build.VERSION_CODES.O)
@LoadablePlugin
class RemoteKeyboardPlugin : Plugin() {
    override val displayName: String
        get() = context.resources.getString(R.string.remotekeyboard_service_name)

    override val description: String
        get() = context.resources.getString(R.string.remotekeyboard_service_name_description)

    override val minSdk: Int
        get() = Build.VERSION_CODES.O

    override fun onCreate(): Boolean {
//        Log.d(LOG_TAG, "Creating for device " + device.name)
        sendState()
        return super.onCreate()
    }

    override fun onDestroy() {
        val np = NetworkPacket(PACKET_TYPE_MOUSEPAD_KEYBOARDSTATE)
        np.set("state", value = false)
        device.sendPacket(np)
        super.onDestroy()
    }

    override fun onPacketReceived(np: NetworkPacket): Boolean {
        if (np.type != PACKET_TYPE_MOUSEPAD_REQUEST) {
            Log.e(
                LOG_TAG,
                "Invalid packet type for RemoteKeyboardPlugin: " + np.type
            )
            return false
        }

        if (RemoteKeyboardPluginOld.getMousePadPacketType(np) != MousePadPacketType.Keyboard) {
            return false // This packet will be handled by the MouseReceiverPlugin instead, silently ignore
        }

        if (!handleKey(np)) {
            Log.i("RemoteKeyboardPlugin", "Could not handle event!")
            return false
        }
        return true
    }

    private fun handleKey(np: NetworkPacket): Boolean {

        keyInput(np.getString("key"))

        return true
    }



    override val supportedPacketTypes: Array<String> =
        arrayOf(PACKET_TYPE_MOUSEPAD_REQUEST)

    override val outgoingPacketTypes: Array<String> = arrayOf(
        PACKET_TYPE_MOUSEPAD_ECHO,
        PACKET_TYPE_MOUSEPAD_KEYBOARDSTATE
    )

    companion object {
        const val PACKET_TYPE_MOUSEPAD_REQUEST: String = "kdeconnect.mousepad.request"
        const val PACKET_TYPE_MOUSEPAD_ECHO: String = "kdeconnect.mousepad.echo"
        const val PACKET_TYPE_MOUSEPAD_KEYBOARDSTATE: String = "kdeconnect.mousepad.keyboardstate"

        private const val LOG_TAG = "RemoteKeyboardPluginNew"
    }

    fun keyInput(key: String) {
        val focus = RemoteKeyboardInputService.window?.findFocus(FOCUS_INPUT)
        val text = if (focus?.isShowingHintText == true) "" else focus?.text.toString()

        val arguments = Bundle()

        when (key) {
            "esc" -> {
                focus?.performAction(AccessibilityNodeInfo.ACTION_CLEAR_FOCUS)
            }

            "return" -> {
                focus?.performAction(AccessibilityNodeInfo.ACTION_CLEAR_FOCUS)
            }

            else -> {
                Log.d(LOG_TAG, "Sending key $key")
                arguments.putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    if (key == "backspace") text.dropLast(1) else text + key
                )
                focus?.performAction(
                    AccessibilityNodeInfo.ACTION_SET_TEXT,
                    arguments
                )
            }
        }
    }

    fun sendState() {
        if (isDeviceInitialized) {
            val np = NetworkPacket(PACKET_TYPE_MOUSEPAD_KEYBOARDSTATE)
            np.set("state", value = true)
            device.sendPacket(np)
        } else {
            Log.d(LOG_TAG, "Not initialized")
        }
    }
}
