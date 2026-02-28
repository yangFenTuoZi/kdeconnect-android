package org.kde.kdeconnect.ui.appsettings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputFilter
import android.text.Spanned
import android.widget.EditText
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.preference.EditTextPreference
import androidx.preference.ListPreference
import androidx.preference.Preference
import kotlinx.coroutines.launch
import org.kde.kdeconnect.BackgroundService
import org.kde.kdeconnect.helpers.CreateFileParams
import org.kde.kdeconnect.helpers.CreateFileResultContract
import org.kde.kdeconnect.helpers.DeviceHelper
import org.kde.kdeconnect.helpers.NotificationHelper
import org.kde.kdeconnect.helpers.preferences.PreferencesDataStore
import org.kde.kdeconnect.ui.CustomDevicesActivity
import org.kde.kdeconnect.ui.ThemeUtil
import org.kde.kdeconnect.ui.TrustedNetworksActivity
import org.kde.kdeconnect.ui.compose.KdeTheme
import org.kde.kdeconnect.ui.compose.categoryTitle
import org.kde.kdeconnect.ui.compose.categoryTitleSmall
import org.kde.kdeconnect_tp.R
import org.koin.compose.koinInject

class SettingsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            KdeTheme {
                Content()
            }
        }
    }

    @Composable
    fun Content() {
        Scaffold {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val preferenceRepo: PreferencesDataStore = koinInject()

            val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
            val connectedDevicesDescription by remember(lifecycleState) {
                derivedStateOf {
                    getString(
                        R.string.custom_devices_settings_summary,
                        CustomDevicesActivity.getCustomDeviceList(context).size
                    )
                }
            }

            LazyColumn(
                modifier = Modifier.padding(vertical = 8.dp, horizontal = 16.dp),
                contentPadding = it
            ) {
                categoryTitle { stringResource(R.string.settings) }
                categoryTitleSmall { "App" }
                item {
                    Preference(
                        title = stringResource(R.string.settings_rename),
                        summary = "My Device",
                        icon = painterResource(R.drawable.name)
                    )
                }
                item {
                    Preference(
                        title = stringResource(R.string.theme_dialog_title),
                        summary = "Dark",
                        icon = painterResource(R.drawable.theme)
                    )
                }
                item {
                    val checked by remember { preferenceRepo.notification }.collectAsState(false)
                    SwitchPreference(
                        title = stringResource(R.string.setting_persistent_notification),
                        icon = painterResource(R.drawable.notification_settings),
                        value = checked,
                        onValueChanged = { new ->
                            scope.launch {
                                preferenceRepo.setNotification(new)
                                BackgroundService.instance?.changePersistentNotificationVisibility(checked)
                            }
                        }
                    )
                }
                categoryTitleSmall { "Connections" }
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
                categoryTitleSmall { "Advanced" }
                item {
                    SwitchPreference (
                        title = stringResource(R.string.enable_bluetooth),
                        icon = painterResource(R.drawable.bluetooth),
                        value = true,
                        onValueChanged = {}
                    )
                }
                item {
                    Preference(
                        title = stringResource(R.string.settings_export_logs),
                        summary = stringResource(R.string.settings_export_logs_text),
                        icon = painterResource(R.drawable.export_logs)
                    )
                }

            }
        }
    }


    /*override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val context = preferenceManager.context
        val screen = preferenceManager.createPreferenceScreen(context)

        listOf(
            deviceNamePref(context),
            themePref(context),
            persistentNotificationPref(context),
            trustedNetworkPref(context),
            devicesByIpPref(context),
            bluetoothSupportPref(context),
            exportLogsPref(context),
            moreSettingsPref(context),
        ).forEach(screen::addPreference)

        preferenceScreen = screen
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        listView.setupBottomPadding()
    }*/

    private fun deviceNamePref(context: Context) = EditTextPreference(context).apply {
        key = DeviceHelper.KEY_DEVICE_NAME_PREFERENCE
        isSelectable = true
        setOnBindEditTextListener(EditText::setSingleLine)
        setOnBindEditTextListener { editText: EditText ->
            editText.filters = arrayOf(
                InputFilter { source: CharSequence, start: Int, end: Int, _: Spanned?, _: Int, _: Int ->
                    DeviceHelper.filterInvalidCharactersFromDeviceName(
                        source.subSequence(
                            start,
                            end
                        ).toString()
                    )
                },
                InputFilter.LengthFilter(DeviceHelper.MAX_DEVICE_NAME_LENGTH),
            )
        }
        val deviceName = DeviceHelper.getDeviceName(context)
        setTitle(R.string.settings_rename)
        summary = deviceName
        setDialogTitle(R.string.device_rename_title)
        text = deviceName
        setPositiveButtonText(R.string.device_rename_confirm)
        setNegativeButtonText(R.string.cancel)
        onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _: Preference?, new: Any? ->
            /*val name = new as String?
            if (name.isNullOrBlank()) {
                if (view != null) {
                    val snackbar = Snackbar.make(requireView(), R.string.invalid_device_name, Snackbar.LENGTH_LONG)
                    val currentTheme = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                    if (currentTheme != Configuration.UI_MODE_NIGHT_YES) {
                        // white color is set to the background of snackbar if dark mode is off
                        snackbar.view.setBackgroundColor(Color.WHITE)
                    }
                    snackbar.show()
                }
                false
            }
            else {*/
                summary = new as CharSequence?
                true
            //}
        }
    }

    private fun themePref(context: Context) = ListPreference(context).apply {
        key = KEY_APP_THEME
        setTitle(R.string.theme_dialog_title)
        setDialogTitle(R.string.theme_dialog_title)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) setEntries(R.array.theme_list_v28) else setEntries(
            R.array.theme_list)
        setEntryValues(R.array.theme_list_values)
        setDefaultValue(ThemeUtil.DEFAULT_MODE)
        summaryProvider = ListPreference.SimpleSummaryProvider.getInstance()
        onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _: Preference?, new: Any? ->
            if (new is String) {
            }
            true
        }
    }

//    private fun persistentNotificationPref(context: Context): Preference =
//        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Preference(context).apply {
//            setTitle(R.string.setting_persistent_notification_oreo)
//            setSummary(R.string.setting_persistent_notification_description)
//            onPreferenceClickListener = Preference.OnPreferenceClickListener {
//                val intent = Intent()
//                intent.setAction("android.settings.APP_NOTIFICATION_SETTINGS")
//                intent.putExtra("android.provider.extra.APP_PACKAGE", context.packageName)
//                context.startActivity(intent)
//                true
//            }
//        }
//        // Persistent notification toggle for Android Versions below Oreo
//        else SwitchPreference(context).apply {
//            isPersistent = false
//            isChecked = NotificationHelper.isPersistentNotificationEnabled(context)
//            setTitle(R.string.setting_persistent_notification)
//            onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _: Preference?, new: Any ->
//                val isChecked = new as Boolean
//                NotificationHelper.setPersistentNotificationEnabled(context, isChecked)
//                BackgroundService.Companion.instance?.changePersistentNotificationVisibility(isChecked)
//                NotificationHelper.setPersistentNotificationEnabled(context, isChecked)
//                true
//            }
//        }

    val activityLauncherWithNetworkRefresh = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        BackgroundService.instance?.onNetworkChange(null)
    }

//    private fun bluetoothSupportPref(context: Context) = SwitchPreference(context).apply {
//        setDefaultValue(false)
//        key = KEY_BLUETOOTH_ENABLED
//        setTitle(R.string.enable_bluetooth)
//        onPreferenceChangeListener = Preference.OnPreferenceChangeListener { _: Preference?, newValue: Any ->
//            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && newValue as Boolean) {
//                val permissions = arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
//                val permissionsGranted = permissions.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
//                if (!permissionsGranted) {
//                    /*PermissionsAlertDialogFragment.Builder()
//                        .setTitle(R.string.location_permission_needed_title)
//                        .setMessage(R.string.bluetooth_permission_needed_desc)
//                        .setPermissions(permissions)
//                        .setRequestCode(2)
//                        .create().show(childFragmentManager, null)
//                    return@OnPreferenceChangeListener false*/
//                }
//            }
//            true
//        }
//    }

    private fun exportLogsPref(context: Context) = Preference(context).apply {
        isPersistent = false
        setTitle(R.string.settings_export_logs)
        setSummary(R.string.settings_export_logs_text)
        onPreferenceClickListener = Preference.OnPreferenceClickListener {
            exportLogs.launch(CreateFileParams("text/plain", "kdeconnect-log.txt"))
            true
        }
    }

    private val exportLogs: ActivityResultLauncher<CreateFileParams> = registerForActivityResult(
        CreateFileResultContract()
    ) { uri: Uri? ->
        /*val output = uri?.let { context?.contentResolver?.openOutputStream(uri) } ?: return@registerForActivityResult
        CoroutineScope(Dispatchers.IO).launch {
            val process = Runtime.getRuntime().exec(arrayOf("logcat", "-d"))
            val reader = InputStreamReader(process.inputStream)
            output.use {
                it.write("KDE Connect ${BuildConfig.VERSION_NAME}\n".toByteArray(Charsets.UTF_8))
                it.write("Android ${Build.VERSION.RELEASE} (${Build.MANUFACTURER} ${Build.MODEL})\n".toByteArray(Charsets.UTF_8))
                IOUtils.copy(reader, it, Charsets.UTF_8)
            }
        }*/
    }

    private fun moreSettingsPref(context: Context) = Preference(context).apply {
        isPersistent = false
        isSelectable = false
        setTitle(R.string.settings_more_settings_title)
        setSummary(R.string.settings_more_settings_text)
    }

    companion object {
        const val KEY_BLUETOOTH_ENABLED: String = "bluetooth_enabled"
        const val KEY_APP_THEME: String = "theme_pref"
    }
}