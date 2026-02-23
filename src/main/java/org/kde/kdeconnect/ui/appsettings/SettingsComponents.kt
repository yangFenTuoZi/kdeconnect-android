package org.kde.kdeconnect.ui.appsettings

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.copy
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import org.kde.kdeconnect.ui.ThemeUtil
import org.kde.kdeconnect.ui.compose.getColorScheme
import org.kde.kdeconnect.ui.compose.px
import org.kde.kdeconnect.ui.compose.randomRectangularShape
import org.kde.kdeconnect.ui.compose.randomRoundedShape
import org.kde.kdeconnect_tp.R


@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RowScope.ThemePreference(theme: String, enabled: Boolean, onClick: () -> Unit) {
    val isDark = theme == "dark" || (theme == "default" && isSystemInDarkTheme())
    val themeValueIndex = stringArrayResource(R.array.theme_list_values).indexOf(theme)
    val themeName = stringArrayResource(R.array.theme_list_v28)[themeValueIndex]
    val scheme = getColorScheme(isDark)
    val radiusSmall = 12.dp.px
    val radiusBig = 38.dp.px
    val cornerRadius = remember { Animatable(radiusSmall) }
    val rotation = remember { Animatable(0f) }

    val shape1 = randomRoundedShape().toPath()
    val shape2 = randomRectangularShape().toPath()
    val iconScaleSmall = 42.dp.px
    val iconScaleBig = 48.dp.px
    val iconScale = remember { Animatable(iconScaleSmall) }

    val shape1Transformed = remember(iconScale.value, rotation.value) {
        val matrix = Matrix().apply {
            translate(-rotation.value, rotation.value)
            scale(iconScale.value, iconScale.value)
            translate(-0.5f, -0.5f)
        }
        shape1.copy().apply { transform(matrix) }
    }

    val shape2Transformed = remember(iconScale.value, rotation.value) {
        val matrix = Matrix().apply {
            translate(rotation.value, -rotation.value)
            scale(iconScale.value, iconScale.value)
            translate(-0.5f, -0.5f)
        }
        shape2.copy().apply { transform(matrix) }
    }

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(enabled) {
        if (enabled) {
            launch { cornerRadius.animateTo(radiusBig) }
            launch { rotation.animateTo(-10f) }
            launch { iconScale.animateTo(iconScaleBig) }
        } else {
            launch { cornerRadius.animateTo(radiusSmall) }
            launch { rotation.animateTo(0f) }
            launch { iconScale.animateTo(iconScaleSmall) }
        }
    }
    Column (
        Modifier
            .weight(1f)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = {
                scope.launch { haptic.performHapticFeedback(HapticFeedbackType.ToggleOn) }
                ThemeUtil.applyTheme(theme)
                onClick()
            })
            .background(if (enabled) colorScheme.surfaceVariant else colorScheme.surfaceContainer)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .padding(4.dp)
                .size(120.dp, 70.dp)
                .drawBehind {
                    rotate(-rotation.value) {
                        drawRoundRect(
                            color = scheme.background,
                            cornerRadius = CornerRadius(cornerRadius.value)
                        )
                    }
                    val x = size.width / 7f
                    val y = size.height / 2f
                    translate(x * 2, y) {
                        rotate(rotation.value * 2f) {
                            drawPath(shape1Transformed, scheme.primary)
                        }
                    }
                    translate(x * 5, y) {
                        rotate(-rotation.value * 2f) {
                            drawPath(shape2Transformed, scheme.tertiary)
                        }
                    }
                }
                .padding(12.dp)
                .fillMaxWidth(),
        )
        Row (
            Modifier.padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            /*Icon(
                painter = painterResource(if (isDark) R.drawable.dark else R.drawable.light),
                contentDescription = null
            )*/
            Text(
                text = themeName,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
fun Preference(
    title: String,
    summary: String? = null,
    icon: Painter? = null,
    onClick: () -> Unit = {},
    controls: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(MaterialTheme.shapes.large)
            .background(colorScheme.surfaceContainer)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(
                start = if (icon != null) 8.dp else 16.dp,
                end = 16.dp,
            )
            .alpha(if (enabled) 1f else 0.38f),
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .padding(end = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = icon,
                    contentDescription = null,
                )
            }
        } else {
            Box(modifier = Modifier.size(0.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 16.dp),
        ) {
            ProvideTextStyle(value = MaterialTheme.typography.titleMedium) {
                Text(text = title)
            }
            if (summary != null) {
                CompositionLocalProvider(
                    LocalTextStyle provides MaterialTheme.typography.bodyMedium,
                    LocalContentColor provides colorScheme.onSurface,
                ) {
                    Text(text = summary)
                }
            }
        }
        if (controls != null) {
            Box(
                modifier = Modifier.padding(start = 24.dp)
            ) {
                controls()
            }
        }
    }
}

@Composable
fun SwitchPreference(
    title: String,
    icon: Painter? = null,
    summary: String? = null,
    value: Boolean,
    enabled: Boolean = true,
    onValueChanged: (Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current

    fun onClick(state: Boolean) {
        val feedback = if (state) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff
        haptic.performHapticFeedback(feedback)
        onValueChanged(state)
    }
    Preference(
        title = title,
        icon = icon,
        summary = summary,
        enabled = enabled,
        onClick = {
            onClick(!value)
        },
        controls = {
            Switch(
                enabled = enabled, checked = value, onCheckedChange = {
                    onClick(it)
                },
            )
        },
    )
}
