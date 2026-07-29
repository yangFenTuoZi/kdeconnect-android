/*
 * SPDX-FileCopyrightText: 2026 Saul Cintero Chocarro <scintero@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.ui.compose.screen.connections

import org.kde.kdeconnect.DeviceHost

data class ConnectionsUiState(
    val networkWhitelistEnabled: Boolean = false,
    val trustedNetworks: List<String> = emptyList(),
    val customDevices: List<DeviceHost> = emptyList(),
    val ssidInput: String = "",
    val deviceInput: String = "",
    val isRefreshing: Boolean = false
)
