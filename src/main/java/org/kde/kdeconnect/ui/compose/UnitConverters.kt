package org.kde.kdeconnect.ui.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp

inline val Dp.px: Float
    @Composable get() = with(LocalDensity.current) { this@px.toPx() }