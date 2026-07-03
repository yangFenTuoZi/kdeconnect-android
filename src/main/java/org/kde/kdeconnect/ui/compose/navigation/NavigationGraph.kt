/*
 * SPDX-FileCopyrightText: 2026 Saul Cintero Chocarro <scintero@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.ui.compose.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.kde.kdeconnect.ui.about.getApplicationAboutData
import org.kde.kdeconnect.ui.compose.screen.about.AboutScreen
import org.kde.kdeconnect.ui.compose.screen.device.DeviceScreen
import org.kde.kdeconnect.ui.compose.screen.device.DeviceViewModel
import org.kde.kdeconnect.ui.compose.screen.main.AboutActions
import org.kde.kdeconnect.ui.compose.screen.pairing.PairingScreen
import org.kde.kdeconnect.ui.compose.screen.pairing.PairingViewModel
import org.kde.kdeconnect.ui.compose.screen.settings.SettingsScreen

/**
 * The Navigation Graph for the main application flow.
 */
@Composable
fun mainNavigationGraph(
    pairingViewModel: PairingViewModel,
    deviceViewModel: DeviceViewModel,
    fragmentManager: FragmentManager,
    aboutActions: AboutActions,
    onNavigate: (Destination) -> Unit
): NavGraph<Destination> = NavGraph { destination ->
    when (destination) {
        Destination.Pairing -> {
            val uiState by pairingViewModel.pairingUiState.collectAsStateWithLifecycle()
            val context = LocalContext.current

            PairingScreen(
                uiState = uiState,
                onClick = { deviceId -> onNavigate(Destination.Device(deviceId = deviceId)) },
                onWifiSettingsClick = {
                    context.startActivity(android.content.Intent(android.provider.Settings.ACTION_WIFI_SETTINGS))
                },
                onNotificationSettingsClick = {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                        androidx.core.app.ActivityCompat.requestPermissions(
                            context as android.app.Activity,
                            arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                            org.kde.kdeconnect.ui.MainActivity.RESULT_NOTIFICATIONS_ENABLED
                        )
                    } else {
                        val intent =
                            android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                .apply {
                                    data = android.net.Uri.fromParts(
                                        "package",
                                        context.packageName,
                                        null
                                    )
                                }
                        context.startActivity(intent)
                    }
                },
                onRefresh = pairingViewModel::onRefresh
            )
        }

        is Destination.Device -> {
            DeviceScreen(
                deviceId = destination.deviceId,
                viewModel = deviceViewModel,
                childFragmentManager = fragmentManager,
                onUnpair = { onNavigate(Destination.Pairing) }
            )
        }

        Destination.Settings -> SettingsScreen(fragmentManager = fragmentManager)

        Destination.About -> {
            val context = LocalContext.current
            val aboutData = getApplicationAboutData(context = context)

            AboutScreen(
                aboutData = aboutData,
                onEasterEggTriggered = aboutActions.onEasterEggTriggered,
                onReportBugClicked = aboutActions.onReportBugClicked,
                onDonateClicked = aboutActions.onDonateClicked,
                onSourceCodeClicked = aboutActions.onSourceCodeClicked,
                onLicensesClicked = aboutActions.onLicensesClicked,
                onAboutKdeClicked = aboutActions.onAboutKdeClicked,
                onWebsiteClicked = aboutActions.onWebsiteClicked
            )
        }
    }
}