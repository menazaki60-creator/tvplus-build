package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.i18n.localizedCategoryLabel
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvEntertainmentPink
import com.example.ui.theme.TvMoviesPurple
import com.example.ui.theme.TvNewsBlue
import com.example.ui.theme.TvSeriesOrange
import com.example.ui.theme.TvSportsGreen
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

fun categoryAccentColor(category: String): Color = when {
    category.equals("All Channels", true) || category.equals("Trending", true) -> TvCyan
    category.equals("Sports", true) || category.equals("Action", true) -> TvSportsGreen
    category.equals("Movies", true) || category.equals("Sci-Fi", true) -> TvMoviesPurple
    category.equals("Entertainment", true) || category.equals("Drama", true) -> TvEntertainmentPink
    category.equals("News", true) || category.equals("Documentary", true) -> TvNewsBlue
    category.equals("Kids", true) || category.equals("4K HDR", true) -> TvSeriesOrange
    else -> TvCyan
}

@Composable
fun CategoryChipRow(
    categories: List<String>,
    selectedCategory: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
) {
    LazyRow(
        modifier = modifier,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(items = categories, key = { it }) { category ->
            CategoryPill(
                keyId = category,
                label = localizedCategoryLabel(category),
                accentColor = categoryAccentColor(category),
                isActive = category == selectedCategory,
                onClick = { onSelect(category) },
            )
        }
    }
}

@Composable
fun FittedCategoryChipRow(
    categories: List<String>,
    selectedCategory: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    // The user's own name for a group when he gave one; the playlist's name otherwise.
    labelFor: ((String) -> String)? = null,
) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val narrow = compact || maxWidth < 500.dp
        val spacing = if (narrow) 5.dp else 7.dp
        val padH = if (narrow) 8.dp else if (maxWidth < 600.dp) 10.dp else 13.dp
        val padV = if (compact) 4.dp else 6.dp
        val minH = if (compact) 28.dp else 32.dp
        val fontSize = if (narrow) 10.sp else if (maxWidth < 600.dp) 10.5.sp else 11.5.sp

        androidx.compose.foundation.layout.Row(
            // His groups are his playlist's own, and there can be a dozen or more of them. The row
            // scrolls sideways so every real group is reachable instead of the tail being cut off;
            // when they all fit, nothing moves. Focusable pills are scrolled into view by Compose.
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            categories.forEach { category ->
                CategoryPill(
                    keyId = category,
                    label = labelFor?.invoke(category) ?: localizedCategoryLabel(category),
                    accentColor = categoryAccentColor(category),
                    isActive = category == selectedCategory,
                    onClick = { onSelect(category) },
                    minHeight = minH,
                    padH = padH,
                    padV = padV,
                    fontSize = fontSize,
                )
            }
        }
    }
}

@Composable
fun CategoryPill(
    label: String,
    accentColor: Color,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    keyId: String = label,
    minHeight: androidx.compose.ui.unit.Dp = 36.dp,
    padH: androidx.compose.ui.unit.Dp = 16.dp,
    padV: androidx.compose.ui.unit.Dp = 7.dp,
    fontSize: androidx.compose.ui.unit.TextUnit = 12.sp,
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .heightIn(min = minHeight)
            .testTag("chip_${keyId.lowercase().replace(" ", "_")}")
            .tvInteractive(
                focused = focused,
                focusScale = 1.05f,
                onFocusChange = { focused = it },
                onClick = onClick,
            )
            .tvCategoryPillCanvas(
                accentColor = accentColor,
                isActive = isActive,
                isFocused = focused,
            )
            .padding(horizontal = padH, vertical = padV),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = fontSize,
                fontWeight = if (isActive || focused) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isActive || focused) TvTextPrimary else TvTextSecondary,
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}
