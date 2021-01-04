package org.kde.kdeconnect.Plugins.RunCommandPlugin

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import org.kde.kdeconnect.BackgroundService
import org.kde.kdeconnect.Device
import org.kde.kdeconnect.UserInterface.List.ListAdapter
import org.kde.kdeconnect_tp.databinding.WidgetRemoteCommandPluginDialogBinding
import java.util.stream.Collectors

class RunSingleCommandWidgetConfigureActivity : Activity() {
    private val GET_IMAGE_CODE: Int = 1
    private lateinit var binding: WidgetRemoteCommandPluginDialogBinding
    private lateinit var deviceId: String
    private lateinit var command: String
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED);
        binding = WidgetRemoteCommandPluginDialogBinding.inflate(layoutInflater)
        setContentView(binding.root)
        BackgroundService.RunCommand(this) { service: BackgroundService ->
            runOnUiThread {
                val deviceItems = service.devices.values
                        .stream()
                        .filter { obj: Device -> obj.isPaired }.filter { obj: Device -> obj.isReachable }
                        .map { device: Device -> CommandEntry(device.name, null, device.deviceId) }
                        .sorted(Comparator.comparing { obj: CommandEntry -> obj.name })
                        .collect(Collectors.toList())
                if (deviceItems.size == 0) binding.notReachableMessage.visibility = View.VISIBLE;
                val adapter = ListAdapter(this@RunSingleCommandWidgetConfigureActivity, deviceItems)
                binding.runCommandsDeviceList.adapter = adapter
                binding.runCommandsDeviceList.setOnItemClickListener { _, _, i:Int, _ ->
                    val entry = deviceItems[i]
                    deviceId = entry.key
                    replaceEntriesWithCommands()
                }
            }
        }
    }

    private fun replaceEntriesWithCommands() {
        val commands = BackgroundService
                .getInstance()
                .getDevice(deviceId)
                .getPlugin(RunCommandPlugin::class.java)
                ?.commandItems!!
        val adapter = ListAdapter(this, commands)
        binding.runCommandsDeviceList.adapter = adapter
        binding.runCommandsDeviceList.setOnItemClickListener{ _, _, i:Int, _ ->
            command = commands[i].key
            val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                type = "image/*"
                addCategory(Intent.CATEGORY_OPENABLE)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                    action = Intent.ACTION_OPEN_DOCUMENT
                    addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                }
            }

            if(intent.resolveActivity(packageManager) != null) {
                startActivityForResult(intent, GET_IMAGE_CODE)
            }

        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent) {
        if(requestCode == GET_IMAGE_CODE && resultCode == RESULT_OK) {
            val imgUri: Uri = data.data!!
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                contentResolver.takePersistableUriPermission(imgUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val widgetId = intent?.extras?.getInt(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID

            saveWidget(this, widgetId, command, deviceId, imgUri.toString())
            val initializeIntent = Intent().apply {
                setClass(this@RunSingleCommandWidgetConfigureActivity, SingleCommandWidget::class.java)
                action = ACTION_INITIALIZE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                setData(Uri.parse(this.toUri(Intent.URI_INTENT_SCHEME)))
            }
            PendingIntent.getBroadcast(this, 0, initializeIntent, PendingIntent.FLAG_ONE_SHOT)
                    .send()
            val resultValue = Intent().apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
            setResult(RESULT_OK, resultValue)
            finish()

        }
    }
}