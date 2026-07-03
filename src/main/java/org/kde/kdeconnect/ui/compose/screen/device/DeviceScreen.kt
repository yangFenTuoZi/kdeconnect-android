/*
 * SPDX-FileCopyrightText: 2026 Saul Cintero Chocarro <scintero@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.ui.compose.screen.device

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.kde.kdeconnect.DeviceMonitor
import org.kde.kdeconnect.PairingHandler
import org.kde.kdeconnect.plugins.Plugin
import org.kde.kdeconnect.ui.compose.KdeTheme
import org.kde.kdeconnect.ui.compose.components.KdeThemePreviews
import org.kde.kdeconnect.ui.compose.extensions.device.toUiModel
import org.kde.kdeconnect.ui.compose.model.device.DeviceUiModel
import org.kde.kdeconnect_tp.R

@Composable
fun DeviceScreen(
    deviceId: String,
    viewModel: DeviceViewModel,
    childFragmentManager: FragmentManager,
    onUnpair: () -> Unit
) {
    val deviceMonitor = remember { DeviceMonitor.getInstance() }
    val deviceList by deviceMonitor.devicesFlow.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val pairingErrorMessage by viewModel.pairingErrorMessage.collectAsStateWithLifecycle()
    val device = deviceList.find { device -> device.deviceId == deviceId } ?: return
    val deviceUiModel = device.toUiModel()
    val context = LocalContext.current
    val parentActivity = context as? FragmentActivity

    LaunchedEffect(key1 = deviceId) {
        viewModel.setPairingErrorMessage(message = null)
    }

    LaunchedEffect(key1 = deviceList) {
        if (deviceList.none { device -> device.deviceId == deviceId }) {
            onUnpair()
        }
    }

    val pluginsWithButtons = if (deviceUiModel.isPaired && deviceUiModel.isReachable) {
        DeviceUiMapper.getPluginButtons(context = context, device = device)
    } else emptyList()

    val pluginsNeedPermissions = if (deviceUiModel.isPaired && deviceUiModel.isReachable) {
        device.pluginsWithoutPermissions.values.filter { plugin ->
            device.isPluginEnabled(plugin.pluginKey)
        }
    } else emptyList()

    val pluginsNeedOptionalPermissions = if (deviceUiModel.isPaired && deviceUiModel.isReachable) {
        device.pluginsWithoutOptionalPermissions.values.filter { plugin ->
            device.isPluginEnabled(plugin.pluginKey)
        }
    } else emptyList()

    DeviceScreenContent(
        deviceUiModel = deviceUiModel,
        pluginsWithButtons = pluginsWithButtons,
        pluginsNeedPermissions = pluginsNeedPermissions,
        pluginsNeedOptionalPermissions = pluginsNeedOptionalPermissions,
        verificationKey = device.verificationKey ?: "",
        isRefreshing = isRefreshing,
        pairingErrorMessage = pairingErrorMessage,
        onPluginButtonClick = { button ->
            parentActivity?.let { activity -> button.onClick(activity) }
        },
        onPluginAction = { plugin ->
            plugin.optionalPermissionExplanationDialog.show(
                childFragmentManager,
                null
            )
        },
        onRefresh = { viewModel.onRefresh(context = context) },
        onRequestPairing = {
            viewModel.setPairingErrorMessage(message = null)
            viewModel.setRefreshing(refreshing = true)
            device.requestPairing()
        },
        onAcceptPairing = { device.acceptPairing() },
        onRejectPairing = {
            device.cancelPairing()
            onUnpair()
        }
    )
}

@Composable
private fun DeviceScreenContent(
    deviceUiModel: DeviceUiModel,
    pluginsWithButtons: List<Plugin.PluginUiButton>,
    pluginsNeedPermissions: List<Plugin>,
    pluginsNeedOptionalPermissions: List<Plugin>,
    verificationKey: String,
    isRefreshing: Boolean,
    pairingErrorMessage: String?,
    onPluginButtonClick: (button: Plugin.PluginUiButton) -> Unit,
    onPluginAction: (plugin: Plugin) -> Unit,
    onRefresh: () -> Unit,
    onRequestPairing: () -> Unit,
    onAcceptPairing: () -> Unit,
    onRejectPairing: () -> Unit
) {
    when {
        deviceUiModel.isPaired -> {
            if (deviceUiModel.isReachable) {
                PluginsScreen(
                    pluginsWithButtons = pluginsWithButtons,
                    pluginsNeedPermissions = pluginsNeedPermissions,
                    pluginsNeedOptionalPermissions = pluginsNeedOptionalPermissions,
                    onButtonClick = { button -> onPluginButtonClick(button) },
                    action = { plugin -> onPluginAction(plugin) }
                )
            } else {
                DeviceErrorScreen(
                    isRefreshing = isRefreshing,
                    onRefresh = onRefresh
                )
            }
        }

        else -> {
            DevicePairingScreen(
                pairStatus = deviceUiModel.pairStatus,
                verificationKey = verificationKey,
                pairMessage = pairingErrorMessage,
                isRefreshing = isRefreshing,
                onRequestPairing = onRequestPairing,
                onAcceptPairing = onAcceptPairing,
                onRejectPairing = onRejectPairing
            )
        }
    }
}

@KdeThemePreviews
@Composable
private fun DeviceScreenPairedPreview() {
    KdeTheme(context = LocalContext.current) {
        DeviceScreenContent(
            deviceUiModel = DeviceUiModel(
                id = "1",
                icon = R.drawable.ic_device_laptop_32dp,
                name = "My Laptop",
                summaryRes = 0,
                isReachable = true,
                isPaired = true,
                pairStatus = PairingHandler.PairState.Paired,
                batteryLevel = 75,
                isCharging = true
            ),
            pluginsWithButtons = listOf(
                Plugin.PluginUiButton("MPRIS", R.drawable.mpris_plugin_action_24dp) {},
                Plugin.PluginUiButton("Run Command", R.drawable.run_command_plugin_icon_24dp) {}
            ),
            pluginsNeedPermissions = emptyList(),
            pluginsNeedOptionalPermissions = emptyList(),
            verificationKey = "",
            isRefreshing = false,
            pairingErrorMessage = null,
            onPluginButtonClick = { /* Do nothing */ },
            onPluginAction = { /* Do nothing */ },
            onRefresh = { /* Do nothing */ },
            onRequestPairing = { /* Do nothing */ },
            onAcceptPairing = { /* Do nothing */ },
            onRejectPairing = { /* Do nothing */ }
        )
    }
}

@KdeThemePreviews
@Composable
private fun DeviceScreenErrorPreview() {
    KdeTheme(context = LocalContext.current) {
        DeviceScreenContent(
            deviceUiModel = DeviceUiModel(
                id = "1",
                icon = R.drawable.ic_device_laptop_32dp,
                name = "My Laptop",
                summaryRes = 0,
                isReachable = false,
                isPaired = true,
                pairStatus = PairingHandler.PairState.Paired
            ),
            pluginsWithButtons = emptyList(),
            pluginsNeedPermissions = emptyList(),
            pluginsNeedOptionalPermissions = emptyList(),
            verificationKey = "",
            isRefreshing = false,
            pairingErrorMessage = null,
            onPluginButtonClick = { /* Do nothing */ },
            onPluginAction = { /* Do nothing */ },
            onRefresh = { /* Do nothing */ },
            onRequestPairing = { /* Do nothing */ },
            onAcceptPairing = { /* Do nothing */ },
            onRejectPairing = { /* Do nothing */ }
        )
    }
}

@KdeThemePreviews
@Composable
private fun DeviceScreenPairingPreview() {
    KdeTheme(context = LocalContext.current) {
        DeviceScreenContent(
            deviceUiModel = DeviceUiModel(
                id = "1",
                icon = R.drawable.ic_device_laptop_32dp,
                name = "My Laptop",
                summaryRes = 0,
                isReachable = true,
                isPaired = false,
                pairStatus = PairingHandler.PairState.NotPaired
            ),
            pluginsWithButtons = emptyList(),
            pluginsNeedPermissions = emptyList(),
            pluginsNeedOptionalPermissions = emptyList(),
            verificationKey = "123456",
            isRefreshing = false,
            pairingErrorMessage = null,
            onPluginButtonClick = { /* Do nothing */ },
            onPluginAction = { /* Do nothing */ },
            onRefresh = { /* Do nothing */ },
            onRequestPairing = { /* Do nothing */ },
            onAcceptPairing = { /* Do nothing */ },
            onRejectPairing = { /* Do nothing */ }
        )
    }
}