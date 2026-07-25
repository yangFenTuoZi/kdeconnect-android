/*
 * SPDX-FileCopyrightText: 2026 Saul Cintero Chocarro <scintero@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.ui.compose.navigation

import androidx.compose.runtime.Composable

class NavGraph<T>(private val content: @Composable (T) -> Unit) {
    @Composable
    fun Display(destination: T) {
        content(destination)
    }
}