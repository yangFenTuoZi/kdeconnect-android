/*
 * SPDX-FileCopyrightText: 2026 Saul Cintero Chocarro <scintero@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.ui.compose.screen.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerState
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.kde.kdeconnect.PairingHandler
import org.kde.kdeconnect.ui.compose.KdeTheme
import org.kde.kdeconnect.ui.compose.components.KdeBodyMediumText
import org.kde.kdeconnect.ui.compose.components.KdeThemePreviews
import org.kde.kdeconnect.ui.compose.components.KdeTitleMediumText
import org.kde.kdeconnect.ui.compose.model.device.DeviceUiModel
import org.kde.kdeconnect.ui.compose.navigation.Destination
import org.kde.kdeconnect_tp.R

@Composable
fun MainScreen(
    drawerDevices: List<DeviceUiModel>,
    allDevices: List<DeviceUiModel>,
    currentDestination: Destination,
    localDeviceName: String,
    localDeviceIconRes: Int,
    onNavigate: (Destination) -> Unit,
    onRefresh: () -> Unit = {},
    onUnpair: (String) -> Unit = {},
    onRing: (String) -> Unit = {},
    onPing: (String) -> Unit = {},
    onSendClipboard: (String) -> Unit = {},
    onOpenPluginSettings: (String) -> Unit = {},
    onOpenEncryptionInfo: (String) -> Unit = {},
    onOpenCustomDevices: () -> Unit = {},
    onOpenTrustedNetworks: () -> Unit = {},
    content: @Composable () -> Unit
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    MainScreenContent(
        drawerState = drawerState,
        drawerDevices = drawerDevices,
        allDevices = allDevices,
        scope = scope,
        currentDestination = currentDestination,
        localDeviceName = localDeviceName,
        localDeviceIconRes = localDeviceIconRes,
        onNavigate = onNavigate,
        onRefresh = onRefresh,
        onUnpair = onUnpair,
        onRing = onRing,
        onPing = onPing,
        onSendClipboard = onSendClipboard,
        onOpenPluginSettings = onOpenPluginSettings,
        onOpenEncryptionInfo = onOpenEncryptionInfo,
        onOpenCustomDevices = onOpenCustomDevices,
        onOpenTrustedNetworks = onOpenTrustedNetworks,
        content = content
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreenContent(
    drawerState: DrawerState,
    drawerDevices: List<DeviceUiModel>,
    allDevices: List<DeviceUiModel>,
    scope: CoroutineScope,
    currentDestination: Destination,
    localDeviceName: String,
    localDeviceIconRes: Int,
    onNavigate: (Destination) -> Unit,
    onRefresh: () -> Unit,
    onUnpair: (String) -> Unit,
    onRing: (String) -> Unit,
    onPing: (String) -> Unit,
    onSendClipboard: (String) -> Unit,
    onOpenPluginSettings: (String) -> Unit,
    onOpenEncryptionInfo: (String) -> Unit,
    onOpenCustomDevices: () -> Unit,
    onOpenTrustedNetworks: () -> Unit,
    content: @Composable () -> Unit
) {
    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.fillMaxWidth(fraction = 0.85f)
            ) {
                MainDrawerHeader(
                    deviceName = localDeviceName,
                    deviceIconRes = localDeviceIconRes
                )
                KdeBodyMediumText(
                    text = stringResource(id = R.string.devices),
                    modifier = Modifier.padding(
                        vertical = 16.dp,
                        horizontal = 32.dp
                    )
                )
                drawerDevices.forEach { device ->
                    val isSelected =
                        currentDestination is Destination.Device && currentDestination.deviceId == device.id
                    NavigationDrawerItem(
                        label = {
                            Text(
                                text = device.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        selected = isSelected,
                        onClick = {
                            onNavigate(Destination.Device(deviceId = device.id))
                            scope.launch { drawerState.close() }
                        },
                        modifier = Modifier.padding(horizontal = 16.dp),
                        icon = {
                            Icon(
                                painter = painterResource(id = device.icon),
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    )
                }
                NavigationDrawerItem(
                    label = {
                        Text(
                            text = stringResource(id = R.string.pair_new_device),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = if (currentDestination is Destination.Pairing) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    selected = currentDestination is Destination.Pairing,
                    onClick = {
                        onNavigate(Destination.Pairing)
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp),
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null
                        )
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(
                        top = 8.dp,
                        start = 32.dp,
                        end = 32.dp
                    ),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                NavigationDrawerItem(
                    label = {
                        Text(
                            text = stringResource(id = R.string.settings),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = if (currentDestination is Destination.Settings) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    selected = currentDestination is Destination.Settings,
                    onClick = {
                        onNavigate(Destination.Settings)
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp),
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null
                        )
                    }
                )
                NavigationDrawerItem(
                    label = {
                        Text(
                            text = stringResource(id = R.string.about),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = if (currentDestination is Destination.About) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    selected = currentDestination is Destination.About,
                    onClick = {
                        onNavigate(Destination.About)
                        scope.launch { drawerState.close() }
                    },
                    modifier = Modifier.padding(horizontal = 16.dp),
                    icon = {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null
                        )
                    }
                )
            }
        }
    ) {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Column(horizontalAlignment = Alignment.Start) {
                            Text(
                                text = when (currentDestination) {
                                    is Destination.Pairing -> stringResource(id = R.string.pairing_title)
                                    is Destination.Device -> allDevices
                                        .find { device -> device.id == currentDestination.deviceId }
                                        ?.name
                                        ?: ""

                                    is Destination.Settings -> stringResource(id = R.string.settings)
                                    is Destination.About -> stringResource(id = R.string.about)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )

                            val subtitleText = when (currentDestination) {
                                is Destination.Device -> {
                                    val device =
                                        allDevices.find { device -> device.id == currentDestination.deviceId }
                                    if (device != null && device.batteryLevel >= 0) {
                                        if (device.isCharging) {
                                            stringResource(
                                                id = R.string.battery_status_charging_format,
                                                device.batteryLevel
                                            )
                                        } else {
                                            stringResource(
                                                id = R.string.battery_status_format,
                                                device.batteryLevel
                                            )
                                        }
                                    } else null
                                }

                                else -> null
                            }

                            if (subtitleText != null) {
                                Text(
                                    text = subtitleText,
                                    modifier = Modifier.fillMaxWidth(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            colors = IconButtonDefaults.iconButtonColors(
                                containerColor = MaterialTheme.colorScheme.background
                            )
                        ) {
                            Icon(imageVector = Icons.Default.Menu, contentDescription = null)
                        }
                    },
                    actions = {
                        TopBarActions(
                            destination = currentDestination,
                            allDevices = allDevices,
                            onRefresh = onRefresh,
                            onUnpair = onUnpair,
                            onRing = onRing,
                            onPing = onPing,
                            onSendClipboard = onSendClipboard,
                            onOpenPluginSettings = onOpenPluginSettings,
                            onOpenEncryptionInfo = onOpenEncryptionInfo,
                            onOpenCustomDevices = onOpenCustomDevices,
                            onOpenTrustedNetworks = onOpenTrustedNetworks
                        )
                    }
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues = padding)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun MainDrawerHeader(
    deviceName: String,
    deviceIconRes: Int
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(all = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (deviceIconRes > 0) {
                Image(
                    painter = painterResource(id = deviceIconRes),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(color = MaterialTheme.colorScheme.onSurfaceVariant),
                    modifier = Modifier.size(48.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = stringResource(id = R.string.kde_connect),
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = deviceName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TopBarActions(
    destination: Destination,
    allDevices: List<DeviceUiModel>,
    onRefresh: () -> Unit,
    onUnpair: (String) -> Unit,
    onRing: (String) -> Unit,
    onPing: (String) -> Unit,
    onSendClipboard: (String) -> Unit,
    onOpenPluginSettings: (String) -> Unit,
    onOpenEncryptionInfo: (String) -> Unit,
    onOpenCustomDevices: () -> Unit,
    onOpenTrustedNetworks: () -> Unit,
) {
    when (destination) {
        Destination.Pairing -> PairingActions(
            onRefresh = onRefresh,
            onOpenCustomDevices = onOpenCustomDevices,
            onOpenTrustedNetworks = onOpenTrustedNetworks
        )

        is Destination.Device -> {
            val device = allDevices.find { device -> device.id == destination.deviceId }
            DeviceActions(
                deviceId = destination.deviceId,
                isPaired = device?.isPaired == true,
                isReachable = device?.isReachable == true,
                onRing = onRing,
                onPing = onPing,
                onSendClipboard = onSendClipboard,
                onOpenPluginSettings = onOpenPluginSettings,
                onOpenEncryptionInfo = onOpenEncryptionInfo,
                onUnpair = onUnpair
            )
        }

        Destination.Settings,
        Destination.About -> Unit
    }
}

@Composable
private fun PairingActions(
    onRefresh: () -> Unit,
    onOpenCustomDevices: () -> Unit,
    onOpenTrustedNetworks: () -> Unit,
) {
    KdeOverflowMenu { dismiss ->
        DropdownMenuItem(
            text = { KdeTitleMediumText(text = stringResource(id = R.string.refresh)) },
            onClick = {
                onRefresh()
                dismiss()
            }
        )

        DropdownMenuItem(
            text = { KdeTitleMediumText(text = stringResource(id = R.string.custom_device_list)) },
            onClick = {
                onOpenCustomDevices()
                dismiss()
            }
        )

        DropdownMenuItem(
            text = { KdeTitleMediumText(stringResource(id = R.string.trusted_networks)) },
            onClick = {
                onOpenTrustedNetworks()
                dismiss()
            }
        )
    }
}

@Composable
private fun DeviceActions(
    deviceId: String,
    isPaired: Boolean,
    isReachable: Boolean,
    onRing: (String) -> Unit,
    onPing: (String) -> Unit,
    onSendClipboard: (String) -> Unit,
    onOpenPluginSettings: (String) -> Unit,
    onOpenEncryptionInfo: (String) -> Unit,
    onUnpair: (String) -> Unit,
) {
    KdeOverflowMenu { dismiss ->
        if (isPaired && isReachable) {
            DropdownMenuItem(
                text = { KdeTitleMediumText(stringResource(id = R.string.ring)) },
                onClick = {
                    onRing(deviceId)
                    dismiss()
                }
            )
            DropdownMenuItem(
                text = { KdeTitleMediumText(stringResource(id = R.string.send_clipboard)) },
                onClick = {
                    onSendClipboard(deviceId)
                    dismiss()
                }
            )
            DropdownMenuItem(
                text = { KdeTitleMediumText(stringResource(id = R.string.send_ping)) },
                onClick = {
                    onPing(deviceId)
                    dismiss()
                }
            )
        }

        DropdownMenuItem(
            text = { KdeTitleMediumText(stringResource(id = R.string.device_menu_plugins)) },
            onClick = {
                onOpenPluginSettings(deviceId)
                dismiss()
            }
        )
        DropdownMenuItem(
            text = { KdeTitleMediumText(stringResource(id = R.string.encryption_info_title)) },
            onClick = {
                onOpenEncryptionInfo(deviceId)
                dismiss()
            }
        )

        if (isPaired) {
            DropdownMenuItem(
                text = { KdeTitleMediumText(stringResource(id = R.string.device_menu_unpair)) },
                onClick = {
                    onUnpair(deviceId)
                    dismiss()
                }
            )
        }
    }
}

@Composable
fun KdeOverflowMenu(content: @Composable ColumnScope.(() -> Unit) -> Unit) {
    var showMenu by remember { mutableStateOf(value = false) }
    val dismiss = { showMenu = false }

    Box {
        IconButton(onClick = { showMenu = !showMenu }) {
            Icon(imageVector = Icons.Default.MoreVert, contentDescription = null)
        }
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = dismiss
        ) {
            Column(modifier = Modifier.width(intrinsicSize = IntrinsicSize.Max)) {
                content(dismiss)
            }
        }
    }
}

@KdeThemePreviews
@Composable
private fun MainScreenPreview() {
    KdeTheme(context = LocalContext.current) {
        val drawerState = rememberDrawerState(initialValue = DrawerValue.Open)
        val scope = rememberCoroutineScope()

        val devices = listOf(
            DeviceUiModel(
                id = "1",
                name = "My Phone",
                icon = R.drawable.ic_device_phone_32dp,
                summaryRes = 0,
                isPaired = true,
                isReachable = true,
                pairStatus = PairingHandler.PairState.Paired,
                batteryLevel = 85,
                isCharging = false
            ),
            DeviceUiModel(
                id = "2",
                name = "My Laptop",
                icon = R.drawable.ic_device_laptop_32dp,
                summaryRes = 0,
                isPaired = true,
                isReachable = true,
                pairStatus = PairingHandler.PairState.Paired,
                batteryLevel = -1,
                isCharging = false
            )
        )

        MainScreenContent(
            drawerState = drawerState,
            drawerDevices = devices,
            allDevices = devices,
            scope = scope,
            currentDestination = Destination.Pairing,
            localDeviceName = "My Android",
            localDeviceIconRes = R.drawable.ic_device_phone_32dp,
            onNavigate = { /* Do nothing */ },
            onRefresh = { /* Do nothing */ },
            onUnpair = { /* Do nothing */ },
            onRing = { /* Do nothing */ },
            onPing = { /* Do nothing */ },
            onSendClipboard = { /* Do nothing */ },
            onOpenPluginSettings = { /* Do nothing */ },
            onOpenEncryptionInfo = { /* Do nothing */ },
            onOpenCustomDevices = { /* Do nothing */ },
            onOpenTrustedNetworks = { /* Do nothing */ },
            content = {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    KdeBodyMediumText(
                        text = "Pairing Content Preview",
                        textAlign = TextAlign.Center
                    )
                }
            }
        )
    }
}
