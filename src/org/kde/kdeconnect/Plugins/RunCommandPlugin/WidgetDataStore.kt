package org.kde.kdeconnect.Plugins.RunCommandPlugin;

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

data class WidgetData(val commandId: String, val deviceId: String, val img: String)

private val PREFERENCES_FILE_NAME = "org.kde.kdeconnect.Plugins.RunCommandPlugin.WidgetDataStore.preferences"
private val DEFAULT_FILE_MODE = 0
private val ITEM_PREFIX = "run_single_command_widget_"

private fun getPreferences(context: Context): SharedPreferences {
    return context.getSharedPreferences(PREFERENCES_FILE_NAME, DEFAULT_FILE_MODE)
}

fun readWidget(context: Context, id: Int): WidgetData? {
    val prefs = getPreferences(context)
    val item = ITEM_PREFIX +id.toString()
    if(!prefs.all.containsKey(item)) return null
    val parsed = prefs.getString(item, "")
    return JSONObject(parsed!!).let {
        WidgetData(
                it.getString("commandId"),
                it.getString("deviceId"),
                it.getString("imgUri")
        )
    }
}

fun saveWidget(context: Context, id: Int, commandId: String, deviceId: String, imgUri: String) {
    getPreferences(context).edit().runCatching {
        val name = ITEM_PREFIX + id.toString()
        val data = JSONObject(mapOf(
                        "commandId" to commandId,
                        "deviceId" to deviceId,
                        "imgUri" to imgUri
                )).toString()
        putString(name, data)
        apply()
    }
}

fun deleteWidget(context: Context, id:Int) {
    getPreferences(context).edit().runCatching {
        val name = ITEM_PREFIX + id.toString()
        remove(name)
        apply()
    }
}