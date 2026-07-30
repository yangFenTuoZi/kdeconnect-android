/*
 * SPDX-FileCopyrightText: 2015 Aleix Pol Gonzalez <aleixpol@kde.org>
 * SPDX-FileCopyrightText: 2015 Albert Vaca Cintora <albertvaka@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
*/
package org.kde.kdeconnect.plugins.runcommand

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.util.Log
import androidx.core.content.edit
import androidx.preference.PreferenceManager
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.kde.kdeconnect.NetworkPacket
import org.kde.kdeconnect.plugins.Plugin
import org.kde.kdeconnect.plugins.PluginFactory.LoadablePlugin
import org.kde.kdeconnect.ui.PluginSettingsFragment
import org.kde.kdeconnect.ui.PluginSettingsFragment.Companion.newInstance
import org.kde.kdeconnect_tp.R

@LoadablePlugin
class RunCommandPlugin : Plugin() {
    val commandList: MutableList<JSONObject> = mutableListOf()
    private val callbacks = mutableListOf<CommandsChangedCallback>()
    val commandItems: MutableList<CommandEntry> = mutableListOf()

    private lateinit var sharedPreferences: SharedPreferences

    private var canAddCommand = false

    fun addCommandsUpdatedCallback(cb: CommandsChangedCallback) {
        callbacks.add(cb)
    }

    fun removeCommandsUpdatedCallback(cb: CommandsChangedCallback) {
        callbacks.remove(cb)
    }

    fun interface CommandsChangedCallback {
        fun update()
    }

    override val displayName: String
        get() = context.resources.getString(R.string.pref_plugin_runcommand)

    override val description: String
        get() = context.resources.getString(R.string.pref_plugin_runcommand_desc)

    override fun hasSettings(): Boolean = true

    override fun getSettingsFragment(activity: Activity): PluginSettingsFragment {
        return newInstance(pluginKey, R.xml.runcommand_preferences)
    }

    override fun getUiButtons(): List<PluginUiButton> {
        return listOf(
            PluginUiButton(
                context.getString(R.string.pref_plugin_runcommand),
                R.drawable.run_command_plugin_icon_24dp
            ) { parentActivity: Activity? ->
                val intent = Intent(parentActivity, RunCommandActivity::class.java)
                intent.putExtra("deviceId", device.deviceId)
                parentActivity!!.startActivity(intent)
            }
        )
    }

    override fun onCreate(): Boolean {
        sharedPreferences = PreferenceManager.getDefaultSharedPreferences(this.context)
        requestCommandList()
        return true
    }

    override fun onPacketReceived(np: NetworkPacket): Boolean {
        if ("commandList" in np) {
            commandList.clear()
            try {
                commandItems.clear()
                val obj = JSONObject(np.getString("commandList"))
                for (s in obj.keys()) {
                    val o = obj.getJSONObject(s)
                    o.put("key", s)
                    commandList.add(o)

                    try {
                        commandItems.add(CommandEntry(o))
                    } catch (e: JSONException) {
                        Log.e("RunCommand", "Error parsing JSON", e)
                    }
                }

                commandItems.sortBy { it.name }

                // Used only by RunCommandControlsProviderService to display controls correctly even when device is not available
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val array = JSONArray()

                    for (command in commandList) {
                        array.put(command)
                    }

                    sharedPreferences.edit {
                        putString(KEY_COMMANDS_PREFERENCE + device.deviceId, array.toString())
                    }
                }

                forceRefreshWidgets(context)
            } catch (e: JSONException) {
                Log.e("RunCommand", "Error parsing JSON", e)
            }

            for (cb in callbacks) {
                cb.update()
            }

            device.onPluginsChanged()

            canAddCommand = np.getBoolean("canAddCommand", false)

            return true
        }
        return false
    }

    override val supportedPacketTypes: Array<String> = arrayOf(PACKET_TYPE_RUNCOMMAND)

    override val outgoingPacketTypes: Array<String> = arrayOf(PACKET_TYPE_RUNCOMMAND_REQUEST)

    fun runCommand(cmdKey: String) {
        val np = NetworkPacket(PACKET_TYPE_RUNCOMMAND_REQUEST)
        np["key"] = cmdKey
        device.sendPacket(np)
    }

    private fun requestCommandList() {
        val np = NetworkPacket(PACKET_TYPE_RUNCOMMAND_REQUEST)
        np["requestCommandList"] = true
        device.sendPacket(np)
    }

    fun canAddCommand(): Boolean {
        return canAddCommand
    }

    fun sendSetupPacket() {
        val np = NetworkPacket(PACKET_TYPE_RUNCOMMAND_REQUEST)
        np["setup"] = true
        device.sendPacket(np)
    }

    companion object {
        private const val PACKET_TYPE_RUNCOMMAND = "kdeconnect.runcommand"
        private const val PACKET_TYPE_RUNCOMMAND_REQUEST = "kdeconnect.runcommand.request"
        const val KEY_COMMANDS_PREFERENCE: String = "commands_preference_"
    }
}
