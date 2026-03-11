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

enum class SpecialKeys(val value: Int) {
    NO_KEY(0),
    DEL(1),
    TAB(2),
    DPAD_LEFT(4),
    DPAD_UP(5),
    DPAD_RIGHT(6),
    DPAD_DOWN(7),
    PAGE_UP(8),
    PAGE_DOWN(9),
    MOVE_HOME(10),
    MOVE_END(11),
    ENTER(12),
    FORWARD_DEL(13),
    ESCAPE(14),
    SYSRQ(15),
    SCROLL_LOCK(16);

    companion object {
        fun fromInt(value: Int): SpecialKeys {
            return try {
                entries.first { it.value == value }
            } catch (e: NoSuchElementException) {
                NO_KEY
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.O)
@LoadablePlugin
class RemoteKeyboardPlugin : Plugin() {
    override val displayName: String
        get() = context.resources.getString(R.string.remotekeyboard_service_name)

    override val description: String
        get() = context.resources.getString(R.string.remotekeyboard_service_name_description)


    override fun onCreate(): Boolean {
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
        val key = np.getString("key")
        val sKey = np.getInt("specialKey")

        if (key == "" && sKey == 0) {
            return false
        }
        Log.d(LOG_TAG, "Fine: $key or $sKey")

        if (np.getBoolean("shift") || np.getBoolean("ctrl") || np.getBoolean("alt")) {
            multiKey(
                key, sKey, np.getBoolean("shift"),
                np.getBoolean("ctrl"), np.getBoolean("alt")
            )
        } else if (sKey != 0) {
            specialKey(sKey)
        } else {
            keyInput(key)
        }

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

    private fun multiKey(
        key: String,
        sKey: Int,
        shift: Boolean,
        ctrl: Boolean,
        alt: Boolean
    ) {
        val specialKey = SpecialKeys.fromInt(sKey)
        when {
            ctrl -> {
                val focus = RemoteKeyboardInputService.window?.findFocus(FOCUS_INPUT)
                when (key) {
                    "c" -> focus?.performAction(AccessibilityNodeInfo.ACTION_COPY)
                    "v" -> focus?.performAction(AccessibilityNodeInfo.ACTION_PASTE)
                    "x" -> focus?.performAction(AccessibilityNodeInfo.ACTION_CUT)
                }
                when (specialKey) {
                    // ToDo: Handle deletion of entire words with ctrl
                    else -> {}
                }
                return
            }

            // ToDo: Handle selecting text with arrow keys

            else -> {
                // We already get the letters capitalized or as special characters.
                if (specialKey == SpecialKeys.NO_KEY) {
                    keyInput(key)
                }
                return
            }
        }
    }

    private fun specialKey(sKey: Int) {
        val focus = RemoteKeyboardInputService.window?.findFocus(FOCUS_INPUT)
        val specialKey = SpecialKeys.fromInt(sKey)
        Log.d(LOG_TAG, "SpecialKey number $specialKey")
        when (specialKey) {
            SpecialKeys.DEL -> {
                // I could also handle the backspace deletion here, but it would be mostly the same as a normal key input
                keyInput("backspace")
            }

            SpecialKeys.FORWARD_DEL -> {
                keyInput("delete")
            }

            SpecialKeys.MOVE_END -> {
                val text = focus?.text ?: ""
                moveCursorToPos(text.length, focus)
            }

            SpecialKeys.MOVE_HOME -> {
                moveCursorToPos(0, focus)
            }
            // ToDo: Add UP and Down for multiline forms, otherwise fallback to start and end
            SpecialKeys.DPAD_LEFT -> {
                val selectionStart = focus?.textSelectionStart
                val selectionEnd = focus?.textSelectionEnd
                if ((selectionStart == selectionEnd) && (selectionStart != null) && (selectionEnd != null)) {
                    moveCursorToPos(selectionStart - 1, focus)
                }
            }

            SpecialKeys.DPAD_RIGHT -> {
                val selectionStart = focus?.textSelectionStart
                val selectionEnd = focus?.textSelectionEnd
                if ((selectionStart == selectionEnd) && (selectionStart != null)) {
                    moveCursorToPos(selectionStart + 1, focus)
                }
            }

            SpecialKeys.ENTER -> {
                // ToDo: In multiline forms \n for multiline instead of IME_ACTION
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    focus?.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
                    return
                }
                keyInput("\n")
            }

            SpecialKeys.ESCAPE -> {
                focus?.performAction(AccessibilityNodeInfo.ACTION_CLEAR_FOCUS)
            }

            else -> {}
        }
    }

    fun keyInput(key: String) {
        val focus = RemoteKeyboardInputService.window?.findFocus(FOCUS_INPUT)
        val text = if (focus?.isShowingHintText == true) "" else focus?.text.toString()
        val arguments = Bundle()
        val selectionStart = focus?.textSelectionStart
        val selectionEnd = focus?.textSelectionEnd

        if (selectionEnd == null || selectionStart == null) {
            return
        }

        val newTextPartOne = text.substring(0, selectionStart.coerceIn(0, text.length))
        val newTextPartTwo = text.substring(selectionEnd.coerceIn(0, text.length))
        val newText =
            when (key) {
                "backspace" -> newTextPartOne.dropLast(1) + newTextPartTwo
                "delete" -> newTextPartOne + newTextPartTwo.drop(1)
                else -> newTextPartOne + key + newTextPartTwo
            }

        arguments.putCharSequence(
            AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
            newText
        )

        focus.performAction(
            AccessibilityNodeInfo.ACTION_SET_TEXT,
            arguments
        )

        if (text == "") {
            return
        }
        val moveCursorBy =
            when (key) {
                "backspace" -> -1
                "delete" -> 0
                else -> 1
            }
        if ((selectionStart == selectionEnd)) {
            moveCursorToPos(selectionStart + moveCursorBy, focus)
        }
    }

    private fun moveCursorToPos(
        pos: Int,
        focus: AccessibilityNodeInfo?
    ) {
        val args = Bundle().apply {
            putInt(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT,
                pos
            )
            putInt(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT,
                pos
            )
        }
        focus?.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, args)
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
