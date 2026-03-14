/*
 * SPDX-FileCopyrightText: 2026 Johann Specht <sajeg.dev@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.plugins.remotekeyboard

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeInfo.FOCUS_INPUT
import androidx.annotation.RequiresApi
import androidx.fragment.app.DialogFragment
import org.kde.kdeconnect.NetworkPacket
import org.kde.kdeconnect.plugins.Plugin
import org.kde.kdeconnect.plugins.PluginFactory.LoadablePlugin
import org.kde.kdeconnect.plugins.mousereceiver.MouseReceiverPlugin
import org.kde.kdeconnect.plugins.mousereceiver.MouseReceiverPlugin.getMousePadPacketType
import org.kde.kdeconnect.ui.MainActivity
import org.kde.kdeconnect.ui.StartActivityAlertDialogFragment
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

    override val permissionExplanationDialog: DialogFragment
        get() = StartActivityAlertDialogFragment.Builder()
            .setTitle(R.string.remotekeyboard_service_name_description)
            .setMessage(R.string.remotekeyboard_no_permissions)
            .setPositiveButton(R.string.open_settings)
            .setNegativeButton(R.string.cancel)
            .setIntentAction(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .setStartForResult(true)
            .setRequestCode(MainActivity.RESULT_NEEDS_RELOAD)
            .create()


    companion object {
        const val PACKET_TYPE_MOUSEPAD_REQUEST: String = "kdeconnect.mousepad.request"
        const val PACKET_TYPE_MOUSEPAD_ECHO: String = "kdeconnect.mousepad.echo"
        const val PACKET_TYPE_MOUSEPAD_KEYBOARDSTATE: String = "kdeconnect.mousepad.keyboardstate"

        private const val LOG_TAG = "RemoteKeyboardPlugin"
    }

    override fun checkRequiredPermissions(): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabledServices =
            am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)

        for (enabledService in enabledServices) {
            val enabledServiceInfo = enabledService.resolveInfo.serviceInfo
            if (enabledServiceInfo.packageName.equals(context.packageName) &&
                enabledServiceInfo.name.equals(RemoteKeyboardAccessibilityService::class.java.name)
            ) return true
        }

        return false
    }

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

        if (getMousePadPacketType(np) != MouseReceiverPlugin.MousePadPacketType.Keyboard) {
            return false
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
                np.getBoolean("ctrl")
            )
            return true
        } else if (sKey != 0) {
            specialKey(sKey)
            return true
        } else {
            keyInput(key)
            return true
        }
    }

    override val supportedPacketTypes: Array<String> =
        arrayOf(PACKET_TYPE_MOUSEPAD_REQUEST)

    override val outgoingPacketTypes: Array<String> = arrayOf(
        PACKET_TYPE_MOUSEPAD_ECHO,
        PACKET_TYPE_MOUSEPAD_KEYBOARDSTATE
    )

    private fun multiKey(
        key: String,
        sKey: Int,
        shift: Boolean,
        ctrl: Boolean
    ) {
        val specialKey = SpecialKeys.fromInt(sKey)
        val focus = RemoteKeyboardInputService.window?.findFocus(FOCUS_INPUT)

        when {
            shift -> {
                val movement = if (ctrl) Movement.WORD else Movement.CHARACTER
                when (specialKey) {
                    SpecialKeys.DPAD_LEFT -> moveCursor(
                        forward = false,
                        movement,
                        makeSelection = true
                    )

                    SpecialKeys.DPAD_RIGHT -> moveCursor(
                        forward = true,
                        movement,
                        makeSelection = true
                    )

                    SpecialKeys.DPAD_UP -> moveCursor(
                        forward = false,
                        Movement.LINE,
                        makeSelection = true
                    )

                    SpecialKeys.DPAD_DOWN -> moveCursor(
                        forward = true,
                        Movement.LINE,
                        makeSelection = true
                    )

                    // We already get the letters capitalized or as special characters.
                    SpecialKeys.NO_KEY -> keyInput(key)

                    else -> {}
                }
                return
            }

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
                    SpecialKeys.DPAD_LEFT -> moveCursor(forward = false, Movement.WORD)
                    SpecialKeys.DPAD_RIGHT -> moveCursor(forward = true, Movement.WORD)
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

            else -> {
                return
            }
        }
    }

    private fun specialKey(sKey: Int) {
        val focus = RemoteKeyboardInputService.window?.findFocus(FOCUS_INPUT)
        val specialKey = SpecialKeys.fromInt(sKey)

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

            SpecialKeys.DPAD_UP -> moveCursor(forward = false, Movement.LINE)

            SpecialKeys.DPAD_DOWN -> moveCursor(forward = true, Movement.LINE)

            SpecialKeys.DPAD_LEFT -> moveCursor(false)

            SpecialKeys.DPAD_RIGHT -> moveCursor(true)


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

    private fun keyInput(key: String) {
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

        moveCursor(true)
    }

    private fun delete(forward: Boolean, words: Boolean = false) {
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

    private fun moveCursor(
        forward: Boolean,
        movement: Movement = Movement.CHARACTER,
        makeSelection: Boolean = false
    ) {
        val focus = RemoteKeyboardInputService.window?.findFocus(FOCUS_INPUT)
        val args = Bundle().apply {
            putInt(
                AccessibilityNodeInfo.ACTION_ARGUMENT_MOVEMENT_GRANULARITY_INT,
                when (movement) {
                    Movement.WORD -> {
                        AccessibilityNodeInfo.MOVEMENT_GRANULARITY_WORD
                    }

                    Movement.LINE -> {
                        AccessibilityNodeInfo.MOVEMENT_GRANULARITY_LINE
                    }

                    else -> {
                        AccessibilityNodeInfo.MOVEMENT_GRANULARITY_CHARACTER
                    }
                }
            )
            putBoolean(
                AccessibilityNodeInfo.ACTION_ARGUMENT_EXTEND_SELECTION_BOOLEAN,
                makeSelection
            )
        }

        focus?.performAction(
            if (forward) {
                AccessibilityNodeInfo.AccessibilityAction.ACTION_NEXT_AT_MOVEMENT_GRANULARITY.id
            } else {
                AccessibilityNodeInfo.AccessibilityAction.ACTION_PREVIOUS_AT_MOVEMENT_GRANULARITY.id
            },
            args
        )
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
