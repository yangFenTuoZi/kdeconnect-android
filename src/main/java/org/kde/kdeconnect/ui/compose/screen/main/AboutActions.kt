/*
 * SPDX-FileCopyrightText: 2026 Saul Cintero Chocarro <scintero@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.ui.compose.screen.main

data class AboutActions(
    val onEasterEggTriggered: () -> Unit,
    val onReportBugClicked: () -> Unit,
    val onDonateClicked: () -> Unit,
    val onSourceCodeClicked: () -> Unit,
    val onLicensesClicked: () -> Unit,
    val onAboutKdeClicked: () -> Unit,
    val onWebsiteClicked: () -> Unit
)