/*
 * SPDX-FileCopyrightText: 2026 Saul Cintero Chocarro <scintero@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.ui.compose.screen.connections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.kde.kdeconnect.DeviceHost
import org.kde.kdeconnect.ui.compose.KdeButton
import org.kde.kdeconnect.ui.compose.KdeTheme
import org.kde.kdeconnect.ui.compose.KdeTopAppBar
import org.kde.kdeconnect.ui.compose.components.KdeThemePreviews
import org.kde.kdeconnect.ui.compose.components.SectionHeader
import org.kde.kdeconnect_tp.R

@Composable
fun ConnectionsScreen(
    viewModel: ConnectionsViewModel,
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    ConnectionsScreenContent(
        uiState = uiState,
        onBackClick = onBackClick,
        onWhitelistToggle = viewModel::onWhitelistToggle,
        onSsidInputChange = viewModel::onSsidInputChange,
        onAddSsid = viewModel::addSsid,
        onRemoveSsid = viewModel::removeSsid,
        onDeviceInputChange = viewModel::onDeviceInputChange,
        onAddDevice = viewModel::addCustomDevice,
        onRemoveDevice = viewModel::removeCustomDevice
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ConnectionsScreenContent(
    uiState: ConnectionsUiState,
    onBackClick: () -> Unit,
    onWhitelistToggle: (Boolean) -> Unit,
    onSsidInputChange: (String) -> Unit,
    onAddSsid: () -> Unit,
    onRemoveSsid: (String) -> Unit,
    onDeviceInputChange: (String) -> Unit,
    onAddDevice: () -> Unit,
    onRemoveDevice: (DeviceHost) -> Unit
) {
    Scaffold(
        modifier = Modifier.safeDrawingPadding(),
        topBar = {
            KdeTopAppBar(
                title = stringResource(R.string.connections_screen_title),
                navIconOnClick = onBackClick,
                navIconDescription = ""
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column {
                SectionHeader(title = stringResource(R.string.connections_networks_header))

                ElevatedCard(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    shape = MaterialTheme.shapes.large
                ) {
                    ListItem(
                        leadingContent = {
                            Box(
                                modifier = Modifier.fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        headlineContent = { Text(stringResource(R.string.connections_network_whitelist_title)) },
                        supportingContent = { Text(stringResource(R.string.connections_network_whitelist_subtitle)) },
                        trailingContent = {
                            Switch(
                                checked = uiState.networkWhitelistEnabled,
                                onCheckedChange = onWhitelistToggle
                            )
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                    )
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = uiState.ssidInput,
                        onValueChange = onSsidInputChange,
                        placeholder = { Text(stringResource(R.string.connections_enter_ssid_placeholder)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium
                    )
                    KdeButton(
                        onClick = onAddSsid,
                        text = stringResource(R.string.connections_add_button_label),
                        icon = Icons.Default.Add
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.trustedNetworks.forEach { ssid ->
                        InputChip(
                            selected = false,
                            onClick = { },
                            label = { Text(ssid) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { onRemoveSsid(ssid) },
                                    modifier = Modifier.size(18.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = null,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            },
                            border = InputChipDefaults.inputChipBorder(
                                selected = false,
                                enabled = true,
                                borderColor = MaterialTheme.colorScheme.outlineVariant,
                                borderWidth = 1.dp
                            )
                        )
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(title = stringResource(R.string.connections_manually_added_devices_header))

                OutlinedTextField(
                    value = uiState.deviceInput,
                    onValueChange = onDeviceInputChange,
                    placeholder = { Text(stringResource(R.string.connections_enter_hostname_ip_placeholder)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    trailingIcon = {
                        IconButton(
                            onClick = onAddDevice,
                            modifier = Modifier.padding(end = 8.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null
                            )
                        }
                    }
                )

                uiState.customDevices.forEach { device ->
                    OutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = device.toString(),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            },
                            supportingContent = {
                                val ping = device.ping?.latency
                                val text = when {
                                    ping != null -> stringResource(R.string.ping_result, ping)
                                    device.ping != null -> stringResource(R.string.ping_failed)
                                    else -> stringResource(R.string.ping_in_progress)
                                }
                                Text(
                                    text = text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (ping == null && device.ping != null) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            },
                            trailingContent = {
                                Surface(
                                    onClick = { onRemoveDevice(device) },
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                    shape = CircleShape,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
                        )
                    }
                }
            }
        }
    }
}

@KdeThemePreviews
@Composable
private fun ConnectionsScreenPreview() {
    KdeTheme(context = LocalContext.current) {
        ConnectionsScreenContent(
            uiState = ConnectionsUiState(
                networkWhitelistEnabled = true,
                trustedNetworks = listOf("SomeRandomNetwork", "CafeWifi2026", "Public network you shouldn't trust", "meow"),
                customDevices = listOf(
                    DeviceHost.toDeviceHostOrNull("192.168.78.5")!!,
                    DeviceHost.toDeviceHostOrNull("131.155.195.165")!!
                ),
                deviceInput = "192.168.78.5"
            ),
            onBackClick = {},
            onWhitelistToggle = {},
            onSsidInputChange = {},
            onAddSsid = {},
            onRemoveSsid = {},
            onDeviceInputChange = {},
            onAddDevice = {},
            onRemoveDevice = {}
        )
    }
}
