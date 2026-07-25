/*
 * SPDX-FileCopyrightText: 2026 Saul Cintero Chocarro <scintero@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.ui.compose.navigation

sealed interface Destination {

    data object Pairing : Destination
    data class Device(val deviceId: String) : Destination
    data object Settings : Destination
    data object About : Destination

    companion object {

        const val STATE_SELECTED_DEVICE = "selected_device"
    }
}
