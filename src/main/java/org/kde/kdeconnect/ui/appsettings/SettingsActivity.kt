package org.kde.kdeconnect.ui.appsettings

import android.Manifest
import android.Manifest.permission.BLUETOOTH_CONNECT
import android.Manifest.permission.BLUETOOTH_SCAN
import android.Manifest.permission.POST_NOTIFICATIONS
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.apache.commons.io.IOUtils
import org.kde.kdeconnect.BackgroundService
import org.kde.kdeconnect.helpers.CreateFileParams
import org.kde.kdeconnect.helpers.CreateFileResultContract
import org.kde.kdeconnect.helpers.DeviceHelper
import org.kde.kdeconnect.helpers.preferences.PreferencesDataStore
import org.kde.kdeconnect.ui.CustomDevicesActivity
import org.kde.kdeconnect.ui.PermissionsAlertDialogFragment
import org.kde.kdeconnect.ui.TrustedNetworksActivity
import org.kde.kdeconnect.ui.compose.KdeTheme
import org.kde.kdeconnect.ui.compose.categoryTitle
import org.kde.kdeconnect.ui.compose.categoryTitleSmall
import org.kde.kdeconnect_tp.BuildConfig
import org.kde.kdeconnect_tp.R
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import java.io.InputStreamReader

class SettingsActivity : AppCompatActivity(), KoinComponent {
    private val preferenceRepo: PreferencesDataStore by inject()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            KdeTheme {
                Content(supportFragmentManager)
            }
        }
    }

    @OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalPermissionsApi::class)
    @Composable
    fun Content(supportFragmentManager: FragmentManager) {
        Scaffold (contentWindowInsets = ScaffoldDefaults.contentWindowInsets
                .union(WindowInsets(16.dp, 16.dp, 16.dp, 16.dp))
        ){
            val context = LocalContext.current
            val scope = rememberCoroutineScope()

            val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
            val connectedDevicesDescription by remember(lifecycleState) {
                derivedStateOf {
                    getString(
                        R.string.custom_devices_settings_summary,
                        CustomDevicesActivity.getCustomDeviceList(context).size
                    )
                }
            }

            LazyColumn(contentPadding = it) {
                categoryTitle(
                    text = { stringResource(R.string.settings) },
                    onBackPressed = { onBackPressedDispatcher.onBackPressed() }
                )
                categoryTitleSmall { stringResource(R.string.app) }
                item {
                    var editName by remember { mutableStateOf(false) }
                    val deviceName by remember { preferenceRepo.deviceName }.collectAsState("")

                    Preference(
                        title = stringResource(R.string.settings_rename),
                        summary = deviceName,
                        icon = painterResource(R.drawable.name),
                        onClick = {editName = true}
                    )

                    if (editName) {
                        val textFieldState = rememberTextFieldState(deviceName)

                        Dialog(onDismissRequest = {editName = false}) {
                            Column(
                                modifier = Modifier
                                    .card()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                OutlinedTextField(
                                    state = textFieldState,
                                    label = { Text(stringResource(R.string.settings_rename)) },
                                    inputTransformation = InputTransformation {
                                        DeviceHelper.filterInvalidCharactersFromDeviceName(this.toString())
                                    },
                                )
                                TextButton (
                                    onClick = {
                                        scope.launch { preferenceRepo.setDeviceName(textFieldState.text.toString()) }
                                        editName = false
                                    }
                                ) {
                                    Text(stringResource(R.string.device_rename_confirm))
                                }
                            }
                        }
                    }
                }
                item {
                    val theme by remember { preferenceRepo.theme }.collectAsState("default")
                    val themeValues = stringArrayResource(R.array.theme_list_values)
                    val themeNames = stringArrayResource(R.array.theme_list_v28)
                    val themeName = remember (theme) { themeNames[themeValues.indexOf(theme)] }
                    var editTheme by remember { mutableStateOf(false) }

                    Preference(
                        title = stringResource(R.string.theme_dialog_title),
                        summary = themeName,
                        icon = painterResource(R.drawable.theme),
                        onClick = { editTheme = true }
                    )
                    if (editTheme) {
                        Dialog(onDismissRequest = {editTheme = false}) {
                            Column(
                                modifier = Modifier
                                    .card()
                                    .padding(16.dp)
                                    .fillMaxWidth(),
                            ) {
                                for (themeIndex in 0..<themeValues.size) {
                                    Box (
                                        modifier = Modifier
                                            .clip(MaterialTheme.shapes.medium)
                                            .clickable {
                                                scope.launch { preferenceRepo.setTheme(themeValues[themeIndex]) }
                                                editTheme = false
                                            }
                                            .padding(8.dp)
                                            .fillMaxWidth()
                                    ){
                                        Text(themeNames[themeIndex])
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    val checked by remember { preferenceRepo.notification }.collectAsState(false)
                    val notificationPermission = rememberPermissionState(
                        permission = POST_NOTIFICATIONS,
                        onPermissionResult = { granted ->
                            if (granted) {
                                scope.launch { preferenceRepo.setNotification(granted) }
                            }
                        }
                    )
                    SwitchPreference(
                        title = stringResource(R.string.setting_persistent_notification),
                        icon = painterResource(R.drawable.notification_settings),
                        value = checked && notificationPermission.status.isGranted,
                        onValueChanged = { new ->
                            if (!notificationPermission.status.isGranted) {
                                notificationPermission.launchPermissionRequest()
                            } else {
                                scope.launch { preferenceRepo.setNotification(new) }
                            }
                        }
                    )
                }
                categoryTitleSmall { stringResource(R.string.connections) }
                item {
                    Preference(
                        title = stringResource(R.string.trusted_networks),
                        summary = stringResource(R.string.trusted_networks_desc),
                        icon = painterResource(R.drawable.trusted),
                        onClick = {
                            activityLauncherWithNetworkRefresh.launch(
                                Intent(
                                    context,
                                    TrustedNetworksActivity::class.java
                                )
                            )
                        }
                    )
                }
                item {
                    Preference(
                        title = stringResource(R.string.custom_device_list),
                        summary = connectedDevicesDescription,
                        icon = painterResource(R.drawable.add),
                        onClick = {
                            context.startActivity(
                                Intent(
                                    context,
                                    CustomDevicesActivity::class.java
                                )
                            )
                        }
                    )
                }
                categoryTitleSmall { stringResource(R.string.advanced) }
                item {
                    val checked by remember { preferenceRepo.bluetoothBackend }.collectAsState(false)
                    val bluetoothScan = rememberPermissionState(BLUETOOTH_SCAN)
                    val bluetoothConnect = rememberPermissionState(
                        permission = BLUETOOTH_CONNECT,
                        onPermissionResult = { granted ->
                            if (granted) {
                                scope.launch {
                                    bluetoothScan.launchPermissionRequest()
                                    preferenceRepo.setBluetoothBackend(granted)
                                }
                            }
                        }
                    )
                    val hasPermission by remember { derivedStateOf {
                        bluetoothConnect.status.isGranted && bluetoothScan.status.isGranted
                    } }

                    SwitchPreference (
                        title = stringResource(R.string.enable_bluetooth),
                        icon = painterResource(R.drawable.bluetooth),
                        value = checked && hasPermission,
                        onValueChanged = { newValue: Boolean ->
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && newValue && !hasPermission) {
                                val permissions = arrayOf(BLUETOOTH_CONNECT, BLUETOOTH_SCAN)
                                PermissionsAlertDialogFragment.Builder()
                                    .setTitle(R.string.location_permission_needed_title)
                                    .setMessage(R.string.bluetooth_permission_needed_desc)
                                    .setPermissions(permissions)
                                    .setRequestCode(2)
                                    .create().show(supportFragmentManager, null)
                            } else {
                                scope.launch { preferenceRepo.setBluetoothBackend(newValue) }
                            }
                        }
                    )
                }
                item {
                    Preference(
                        title = stringResource(R.string.settings_export_logs),
                        summary = stringResource(R.string.settings_export_logs_text),
                        icon = painterResource(R.drawable.export_logs),
                        onClick = {
                            exportLogs.launch(CreateFileParams("text/plain", "kdeconnect-log.txt"))
                        }
                    )
                }
            }
        }
    }

    val activityLauncherWithNetworkRefresh = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        BackgroundService.instance?.onNetworkChange(null)
    }

    private val exportLogs: ActivityResultLauncher<CreateFileParams> = registerForActivityResult(
        CreateFileResultContract()
    ) { uri: Uri? ->
        val output = uri?.let { this.contentResolver?.openOutputStream(uri) } ?: return@registerForActivityResult
        CoroutineScope(Dispatchers.IO).launch {
            val process = Runtime.getRuntime().exec(arrayOf("logcat", "-d"))
            val reader = InputStreamReader(process.inputStream)
            output.use {
                it.write("KDE Connect ${BuildConfig.VERSION_NAME}\n".toByteArray(Charsets.UTF_8))
                it.write("Android ${Build.VERSION.RELEASE} (${Build.MANUFACTURER} ${Build.MODEL})\n".toByteArray(Charsets.UTF_8))
                IOUtils.copy(reader, it, Charsets.UTF_8)
            }
        }
    }
}