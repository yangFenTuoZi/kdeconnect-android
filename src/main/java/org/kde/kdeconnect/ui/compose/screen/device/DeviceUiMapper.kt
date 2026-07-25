/*
 * SPDX-FileCopyrightText: 2026 Saul Cintero Chocarro <scintero@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.ui.compose.screen.device

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import org.kde.kdeconnect.Device
import org.kde.kdeconnect.DeviceType
import org.kde.kdeconnect.NetworkPacket
import org.kde.kdeconnect.plugins.Plugin
import org.kde.kdeconnect.plugins.clipboard.ClipboardPlugin
import org.kde.kdeconnect.plugins.digitizer.DigitizerActivity
import org.kde.kdeconnect.plugins.mousepad.BigscreenActivity
import org.kde.kdeconnect.plugins.mousepad.MousePadActivity
import org.kde.kdeconnect.plugins.mpris.MprisActivity
import org.kde.kdeconnect.plugins.presenter.PresenterActivity
import org.kde.kdeconnect.plugins.runcommand.RunCommandActivity
import org.kde.kdeconnect_tp.R

/**
 * Helper class to map plugins to UI buttons without modifying the plugin classes.
 */
object DeviceUiMapper {

    fun getPluginButtons(context: Context, device: Device): List<Plugin.PluginUiButton> {
        val buttons = mutableListOf<Plugin.PluginUiButton>()

        // Mpris
        if (device.isPluginEnabled(pluginKey = "MprisPlugin")) {
            buttons.add(
                Plugin.PluginUiButton(
                    name = context.getString(R.string.open_mpris_controls),
                    iconRes = R.drawable.mpris_plugin_action_24dp
                ) { parentActivity ->
                    val intent = Intent(
                        parentActivity,
                        MprisActivity::class.java
                    )
                    intent.putExtra(
                        "deviceId",
                        device.deviceId
                    )
                    parentActivity.startActivity(intent)
                })
        }

        // RunCommand
        if (device.isPluginEnabled(pluginKey = "RunCommandPlugin")) {
            buttons.add(
                Plugin.PluginUiButton(
                    name = context.getString(R.string.pref_plugin_runcommand),
                    iconRes = R.drawable.run_command_plugin_icon_24dp
                ) { parentActivity ->
                    val intent = Intent(
                        parentActivity,
                        RunCommandActivity::class.java
                    )
                    intent.putExtra(
                        "deviceId",
                        device.deviceId
                    )
                    parentActivity.startActivity(intent)
                })
        }

        // Presenter
        if (device.isPluginEnabled(pluginKey = "PresenterPlugin")) {
            buttons.add(
                Plugin.PluginUiButton(
                    name = context.getString(R.string.pref_plugin_presenter),
                    iconRes = R.drawable.ic_presenter_24dp
                ) { parentActivity ->
                    val intent = Intent(
                        parentActivity,
                        PresenterActivity::class.java
                    )
                    intent.putExtra(
                        "deviceId",
                        device.deviceId
                    )
                    parentActivity.startActivity(intent)
                })
        }

        // Digitizer
        if (device.isPluginEnabled(pluginKey = "DigitizerPlugin")) {
            buttons.add(
                Plugin.PluginUiButton(
                    name = context.getString(R.string.use_digitizer),
                    iconRes = R.drawable.ic_draw_24dp
                ) { parentActivity ->
                    val intent = Intent(
                        parentActivity,
                        DigitizerActivity::class.java
                    )
                    intent.putExtra(
                        "deviceId",
                        device.deviceId
                    )
                    parentActivity.startActivity(intent)
                })
        }

        // Mousepad
        if (device.isPluginEnabled(pluginKey = "MousePadPlugin")) {
            val mouseAndKeyboardInput = Plugin.PluginUiButton(
                name = context.getString(R.string.open_mousepad),
                iconRes = R.drawable.touchpad_plugin_action_24dp
            ) { parentActivity ->
                val intent = Intent(
                    parentActivity,
                    MousePadActivity::class.java
                )
                intent.putExtra(
                    "deviceId",
                    device.deviceId
                )
                parentActivity.startActivity(intent)
            }

            if (device.deviceType == DeviceType.TV) {
                val tvInput = Plugin.PluginUiButton(
                    name = context.getString(R.string.open_mousepad_tv),
                    iconRes = R.drawable.tv_remote_24px
                ) { parentActivity ->
                    val intent = Intent(
                        parentActivity,
                        BigscreenActivity::class.java
                    )
                    intent.putExtra(
                        "deviceId",
                        device.deviceId
                    )
                    parentActivity.startActivity(intent)
                }
                val prefs = PreferenceManager.getDefaultSharedPreferences(context)
                if (prefs.getBoolean(
                        context.getString(R.string.pref_bigscreen_hide_mouse_input),
                        false
                    )
                ) {
                    buttons.add(tvInput)
                } else {
                    buttons.add(mouseAndKeyboardInput)
                    buttons.add(tvInput)
                }
            } else {
                buttons.add(mouseAndKeyboardInput)
            }
        }

        // Clipboard (Manual sync button)
        if (device.isPluginEnabled(pluginKey = "ClipboardPlugin")) {
            if (!ClipboardPlugin.canSyncAutomatically(context)) {
                buttons.add(
                    Plugin.PluginUiButton(
                        name = context.getString(R.string.send_clipboard),
                        iconRes = R.drawable.ic_baseline_content_paste_24
                    ) { _ ->
                        sendClipboardManual(
                            context = context,
                            device = device
                        )
                    })
            }
        }

        return buttons
    }

    private fun sendClipboardManual(
        context: Context,
        device: Device
    ) {
        val clipboardManager = ContextCompat.getSystemService(
            context,
            ClipboardManager::class.java
        )
        if (clipboardManager?.hasPrimaryClip() == true) {
            val item = clipboardManager.primaryClip!!.getItemAt(0)
            val content = item
                .coerceToText(context)
                .toString()
            val np = NetworkPacket(type = "kdeconnect.clipboard")
            np["content"] = content
            device.sendPacket(np)
            Toast.makeText(context, R.string.pref_plugin_clipboard_sent, Toast.LENGTH_SHORT).show()
        }
    }
}