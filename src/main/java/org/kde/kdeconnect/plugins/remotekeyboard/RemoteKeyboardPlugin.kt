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
            } catch (_: NoSuchElementException) {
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

        if (np.getBoolean("shift") || np.getBoolean("ctrl") || np.getBoolean("alt")) {
            multiKey(
                key, sKey, np.getBoolean("shift"),
                np.getBoolean("ctrl"), np.getBoolean("alt")
            )
            return true
        } else if (sKey != 0) {
            specialKey(sKey)
            return true
        } else {
            keyInput(key)
            return true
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
        val focus = RemoteKeyboardInputService.window?.findFocus(FOCUS_INPUT)

        when {
            ctrl -> {
                when (key) {
                    "c" -> focus?.performAction(AccessibilityNodeInfo.ACTION_COPY)
                    "v" -> focus?.performAction(AccessibilityNodeInfo.ACTION_PASTE)
                    "x" -> focus?.performAction(AccessibilityNodeInfo.ACTION_CUT)
                    "a" -> {
                        val args = Bundle().apply {
                            putInt(
                                AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT,
                                0
                            )
                            putInt(
                                AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT,
                                focus?.text?.length ?: 0
                            )
                        }
                        focus?.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, args)
                    }
                }
                when (specialKey) {
                    SpecialKeys.DPAD_LEFT -> moveCursor(forward = false, skipWord = true)
                    SpecialKeys.DPAD_RIGHT -> moveCursor(forward = true, skipWord = true)
                    SpecialKeys.DEL -> delete(forward = false, words = true)
                    SpecialKeys.FORWARD_DEL -> delete(forward = true, words = true)
                    SpecialKeys.ENTER -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            focus?.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
                        }
                    }
                    else -> {}
                }
                return
            }

            // ToDo: Handle selecting text with arrow keys
            shift -> {
                when (specialKey) {

                    SpecialKeys.NO_KEY -> keyInput(key)

                    else -> {}
                }
                return
            }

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
            SpecialKeys.DEL -> delete(false)

            SpecialKeys.FORWARD_DEL -> delete(true)

            SpecialKeys.MOVE_END -> {
                val text = focus?.text ?: ""
                moveCursorToPos(text.length, focus)
            }

            SpecialKeys.MOVE_HOME -> {
                moveCursorToPos(0, focus)
            }
            // ToDo: Add UP and Down for multiline forms, otherwise fallback to start and end
            SpecialKeys.DPAD_UP -> {}
            SpecialKeys.DPAD_DOWN -> {}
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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !focus?.isMultiLine!!) {
                    focus.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
                    return
                }
                keyInput("\n")
            }

            SpecialKeys.ESCAPE, SpecialKeys.TAB -> {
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
        val newText = newTextPartOne + key + newTextPartTwo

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

        if ((selectionStart == selectionEnd)) {
            moveCursorToPos(selectionStart + 1, focus)
        }
    }

    fun delete(forward: Boolean, words: Boolean = false) {
        val focus = RemoteKeyboardInputService.window?.findFocus(FOCUS_INPUT)
        val text = if (focus?.isShowingHintText == true) "" else focus?.text.toString()
        val arguments = Bundle()
        val selectionStart = focus?.textSelectionStart
        val selectionEnd = focus?.textSelectionEnd

        if (selectionEnd == null || selectionStart == null || text == "") {
            return
        }

        var dropAmount = if (words && forward)
            text.indexOf(' ', selectionStart + 1, true) - selectionStart
        else if (words)
            selectionStart - text.substring(0, selectionStart - 1).indexOfLast { c -> c == ' ' } - 1
        else 1

        if (dropAmount < 0 && forward) {
            dropAmount = text.length - selectionStart

        }

        val newTextPartOne = text.substring(0, selectionStart)
        val newTextPartTwo = text.substring(selectionEnd, text.length)
        val newText =
            if (forward) {
                newTextPartOne + newTextPartTwo.drop(dropAmount)
            } else {
                newTextPartOne.dropLast(dropAmount) + newTextPartTwo
            }

        arguments.putCharSequence(
            AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
            newText
        )

        focus.performAction(
            AccessibilityNodeInfo.ACTION_SET_TEXT,
            arguments
        )

        val moveCursorBy =
            if (forward) {
                0
            } else {
                -dropAmount
            }

        if ((selectionStart == selectionEnd)) {
            moveCursorToPos(selectionStart + moveCursorBy, focus)
        }
    }

    private fun moveCursorToPos(
        pos: Int,
        focus: AccessibilityNodeInfo?
    ) {
        val position = if (pos < 0) 0 else pos
        val args = Bundle().apply {
            putInt(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT,
                position
            )
            putInt(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT,
                position
            )
        }
        focus?.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, args)
    }

    fun moveCursor(forward: Boolean, skipWord: Boolean = false) {
        val focus = RemoteKeyboardInputService.window?.findFocus(FOCUS_INPUT)
        var selectionStart = focus?.textSelectionStart
        val text = focus?.text ?: ""
        if (skipWord) {
            var nextWord = text.indexOf(' ', selectionStart!! + 1, true)
            var previousWord = text.reversed().indexOf(' ', text.length - selectionStart + 1, true)

            Log.d(LOG_TAG, "NextWord: $nextWord")

            if (nextWord == -1) {
                nextWord = text.length
            }
            if (previousWord == -1) {
                previousWord = text.length
            }
            if (forward) {
                moveCursorToPos(nextWord, focus)
            } else {
                moveCursorToPos(text.length - previousWord, focus)
            }
            return
        }

        selectionStart = selectionStart?.plus(
            if (forward) {
                1
            } else {
                -1
            }
        )

        moveCursorToPos(selectionStart!!, focus)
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
