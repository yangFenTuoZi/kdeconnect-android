package org.kde.kdeconnect.ui.compose

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun LazyListScope.categoryTitle(text: @Composable (() -> String)) = item { CategoryTitleText(text()) }

@Composable
fun CategoryTitleText(text: String) {
    Text(
        modifier = Modifier.padding(vertical = 8.dp),
        fontSize = 24.sp,
        fontWeight = FontWeight.Bold,
        text = text
    )
}

fun LazyListScope.categoryTitleSmall(text: @Composable (() -> String)) = item { CategoryTitleSmallText(text()) }

@Composable
fun CategoryTitleSmallText(text: String) {
    Text(
        modifier = Modifier.padding(vertical = 8.dp),
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.tertiary
    )
}