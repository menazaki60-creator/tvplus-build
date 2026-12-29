package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.VodItem
import com.example.ui.components.CategoryPill
import com.example.ui.components.StatusBadgeRow
import com.example.ui.components.TvPlusListLoader
import com.example.ui.components.TvSkeletonCard
import com.example.ui.components.categoryAccentColor
import com.example.ui.components.rememberSkeletonPulseAlpha
import com.example.ui.components.tvInteractive
import com.example.ui.i18n.localizedCategoryLabel
import com.example.ui.theme.TvBorderSubtle
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextPrimary

private val VOD_CATEGORIES = listOf("Trending", "Sci-Fi", "Action", "Drama", "4K HDR")
private const val VOD_GRID_COLS = 5
private const val VOD_GRID_ROWS = 2
private val VOD_POSTER_WIDTH = 166.dp
private val VOD_POSTER_HEIGHT = 250.dp
private val VOD_POSTER_RADIUS = 12.dp
private val VOD_TV_HEADER_HEIGHT = 90.dp
private val VOD_TV_GAP_H = 16.dp
private val VOD_TV_GAP_V = 28.dp

@Composable
fun VodScreen(
    pageTitle: String,
    items: List<VodItem>,
    selectedCategory: String,
    focusedItemId: String?,
    onSelectCategory: (String) -> Unit,
    onFocusItem: (VodItem) -> Unit,
    onWatchItem: (VodItem) -> Unit,
    isLoading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val filtered = remember(items, selectedCategory) {
        when (selectedCategory) {
            "Trending" -> items
            "4K HDR" -> items.filter { it.qualityBadge.contains("4K", true) }
            else -> items.filter { it.genres.any { g -> g.equals(selectedCategory, true) } }
                .ifEmpty { items }
        }
    }
    val visibleItems = remember(filtered) {
        filtered.take(VOD_GRID_COLS * VOD_GRID_ROWS)
    }
    val activeItemId = remember(visibleItems, focusedItemId) {
        visibleItems.firstOrNull { it.id == focusedItemId }?.id ?: visibleItems.firstOrNull()?.id
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isCompactH = maxHeight < 460.dp
        val isNarrowW = maxWidth < 680.dp
        val isExactTvGrid = maxHeight >= 638.dp && maxWidth >= 1060.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = if (isExactTvGrid) Arrangement.Top else Arrangement.spacedBy(if (isCompactH) 6.dp else 10.dp),
        ) {
            // Header region: fixed 90dp height on TV layout so poster row 1 starts at y=110 on 1344x756 canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isExactTvGrid) Modifier.height(VOD_TV_HEADER_HEIGHT) else Modifier),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = pageTitle,
                            style = MaterialTheme.typography.headlineMedium.copy(
                                fontSize = if (isCompactH) 19.sp else 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = TvTextPrimary,
                                platformStyle = PlatformTextStyle(includeFontPadding = false),
                            ),
                        )
                        StatusBadgeRow(showLabel = !isCompactH && !isNarrowW)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (isCompactH || isNarrowW) 4.dp else 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        VOD_CATEGORIES.forEach { category ->
                            CategoryPill(
                                keyId = category,
                                label = localizedCategoryLabel(category),
                                accentColor = categoryAccentColor(category),
                                isActive = category == selectedCategory,
                                onClick = { onSelectCategory(category) },
                                minHeight = if (isCompactH) 28.dp else 32.dp,
                                padH = if (isNarrowW) 7.dp else if (isCompactH) 9.dp else 13.dp,
                                padV = if (isCompactH) 4.dp else 6.dp,
                                fontSize = if (isNarrowW) 9.5.sp else if (isCompactH) 10.sp else 11.5.sp,
                            )
                        }
                    }
                }
            }

            if (visibleItems.isEmpty()) {
                // While loading before any content exists: 2 rows of 6 pulsing #24242A skeleton blocks (166x250, radius 12)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("vod_skeleton_grid"),
                ) {
                    val pulseAlpha = rememberSkeletonPulseAlpha()
                    // 16dp gaps whenever the row still holds full-size 166 posters
                    val gapH = when {
                        maxWidth >= VOD_POSTER_WIDTH * VOD_GRID_COLS + VOD_TV_GAP_H * (VOD_GRID_COLS - 1) -> VOD_TV_GAP_H
                        maxWidth >= 1060.dp -> ((maxWidth - VOD_POSTER_WIDTH * VOD_GRID_COLS) / (VOD_GRID_COLS - 1)).coerceAtLeast(12.dp)
                        isCompactH -> 10.dp
                        else -> 12.dp
                    }
                    val gapV = when {
                        isExactTvGrid -> VOD_TV_GAP_V
                        isCompactH -> 8.dp
                        else -> 16.dp
                    }
                    val maxCardWFromWidth = (maxWidth - gapH * (VOD_GRID_COLS - 1)) / VOD_GRID_COLS.toFloat()
                    val maxCardHFromHeight = (maxHeight - gapV) / VOD_GRID_ROWS.toFloat()
                    val cardW = minOf(VOD_POSTER_WIDTH, maxCardWFromWidth, maxCardHFromHeight * (166f / 250f)).coerceAtLeast(48.dp)
                    val cardH = (cardW * (250f / 166f)).coerceAtMost(VOD_POSTER_HEIGHT)

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(gapV, Alignment.Top),
                    ) {
                        repeat(VOD_GRID_ROWS) { r ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(gapH),
                            ) {
                                repeat(VOD_GRID_COLS) { c ->
                                    val idx = r * VOD_GRID_COLS + c
                                    TvSkeletonCard(
                                        pulseAlpha = pulseAlpha,
                                        cornerRadius = VOD_POSTER_RADIUS,
                                        modifier = Modifier
                                            .size(width = cardW, height = cardH)
                                            .testTag("vod_skeleton_card_$idx"),
                                    )
                                }
                            }
                        }
                    }

                    if (isLoading) {
                        TvPlusListLoader(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 0.dp, bottom = 26.dp),
                        )
                    }
                }
            } else {
                // 2x6 non-scrolling poster grid: 166x250 cards, radius 12, 16dp horizontal gap, 28dp vertical gap
                val rows = remember(visibleItems) { visibleItems.chunked(VOD_GRID_COLS) }
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("vod_poster_list"),
                ) {
                    // 16dp gaps whenever the row still holds full-size 166 posters
                    val gapH = when {
                        maxWidth >= VOD_POSTER_WIDTH * VOD_GRID_COLS + VOD_TV_GAP_H * (VOD_GRID_COLS - 1) -> VOD_TV_GAP_H
                        maxWidth >= 1060.dp -> ((maxWidth - VOD_POSTER_WIDTH * VOD_GRID_COLS) / (VOD_GRID_COLS - 1)).coerceAtLeast(12.dp)
                        isCompactH -> 10.dp
                        else -> 12.dp
                    }
                    val gapV = when {
                        isExactTvGrid -> VOD_TV_GAP_V
                        isCompactH -> 8.dp
                        else -> 16.dp
                    }
                    val maxCardWFromWidth = (maxWidth - gapH * (VOD_GRID_COLS - 1)) / VOD_GRID_COLS.toFloat()
                    val maxCardHFromHeight = (maxHeight - gapV) / VOD_GRID_ROWS.toFloat()
                    val cardW = minOf(VOD_POSTER_WIDTH, maxCardWFromWidth, maxCardHFromHeight * (166f / 250f)).coerceAtLeast(48.dp)
                    val cardH = (cardW * (250f / 166f)).coerceAtMost(VOD_POSTER_HEIGHT)

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(gapV, Alignment.Top),
                    ) {
                        rows.forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(gapH),
                                verticalAlignment = Alignment.Top,
                            ) {
                                rowItems.forEach { item ->
                                    VodPosterCard(
                                        item = item,
                                        cardWidth = cardW,
                                        cardHeight = cardH,
                                        isSelected = item.id == activeItemId,
                                        compact = isCompactH,
                                        onFocus = { onFocusItem(item) },
                                        onClick = { onWatchItem(item) },
                                    )
                                }
                            }
                        }
                    }

                    if (isLoading) {
                        TvPlusListLoader(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 0.dp, bottom = 26.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VodPosterCard(
    item: VodItem,
    cardWidth: Dp,
    cardHeight: Dp,
    isSelected: Boolean,
    compact: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val active = isSelected || focused
    val posterRes = item.posterRes.takeIf { it != 0 } ?: R.drawable.img_card_neon_drift
    val previewPainter = if (LocalInspectionMode.current) painterResource(posterRes) else null
    val shape = RoundedCornerShape(VOD_POSTER_RADIUS)

    Box(
        modifier = Modifier
            .size(width = cardWidth, height = cardHeight)
            .testTag("vod_poster_${item.id}")
            .tvInteractive(
                focused = active,
                focusScale = 1.0f,
                onFocusChange = {
                    focused = it
                    if (it) onFocus()
                },
                onClick = {
                    onFocus()
                    onClick()
                },
            )
            .clip(shape)
            .background(TvSurface)
            .border(
                width = if (active) 2.dp else 1.dp,
                color = if (active) TvCyan else TvBorderSubtle,
                shape = shape,
            ),
    ) {
        AsyncImage(
            model = posterRes,
            contentDescription = item.title,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        val narrowCard = cardWidth < 120.dp
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(Color(0xDC0B0B0D))
                .testTag("vod_poster_meta_${item.id}")
                .padding(
                    horizontal = if (compact || narrowCard) 6.dp else 10.dp,
                    vertical = if (compact) 4.dp else 7.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (compact || narrowCard) 9.5.sp else 12.sp,
                    lineHeight = if (compact || narrowCard) 11.5.sp else 14.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${item.year} • ★ ${item.rating}",
                modifier = Modifier.testTag("vod_poster_year_${item.id}"),
                style = MaterialTheme.typography.labelSmall.copy(
                    color = Color(0xFFB3B3BB),
                    fontSize = if (compact || narrowCard) 8.5.sp else 10.sp,
                    lineHeight = if (compact || narrowCard) 10.5.sp else 12.sp,
                    fontFeatureSettings = "tnum",
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
