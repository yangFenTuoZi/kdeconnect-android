/*
 * SPDX-FileCopyrightText: 2024 Albert Vaca Cintora <albertvaka@gmail.com>
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.ui.compose

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

@Composable
fun KdeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = getColorScheme(isSystemInDarkTheme()),
        content = content,
    )
}

@Composable
fun getColorScheme(isDark: Boolean): ColorScheme =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        when (isDark) {
            true -> dynamicDarkColorScheme(LocalContext.current)
            false -> dynamicLightColorScheme(LocalContext.current)
        }
    } else {
        when (isDark) {
            true -> darkColorScheme()
            false -> lightColorScheme()
        }
    }
