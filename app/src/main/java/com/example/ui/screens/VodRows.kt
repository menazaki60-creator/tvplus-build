package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.TvBackground
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.VodItem
import com.example.ui.components.tvInteractive
import com.example.ui.components.tvPanelCanvas
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

/** Netflix-style browsing: details of the focused title on top, one poster row per category. */
@Composable
fun VodRows(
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
    val rows = remember(items) {
        items.distinctBy { it.id }.groupBy { it.genres.firstOrNull() ?: pageTitle }.toList()
    }
    val hero = items.firstOrNull { it.id == focusedItemId } ?: items.firstOrNull()

    Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Box(modifier = Modifier.fillMaxWidth().height(250.dp)) {
        if (!hero?.posterUrl.isNullOrBlank()) {
            Box(modifier = Modifier.align(Alignment.CenterEnd).fillMaxWidth(0.6f).fillMaxHeight()) {
                AsyncImage(
                    model = hero?.posterUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                // Fade the art into the page so the text stays readable.
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(TvBackground, Color.Transparent))))
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, TvBackground))))
            }
        }
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            Text(
                hero?.title ?: pageTitle,
                style = MaterialTheme.typography.headlineMedium.copy(color = TvTextPrimary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val facts = listOfNotNull(
                hero?.year?.takeIf { it > 0 }?.toString(),
                hero?.rating?.takeIf { it > 0 }?.let { "★ $it" },
            ).joinToString("  •  ")
            Text(facts, style = MaterialTheme.typography.titleSmall.copy(color = TvTextSecondary))
            Text(
                hero?.description.orEmpty(),
                style = MaterialTheme.typography.bodyMedium.copy(color = TvTextSecondary),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 640.dp),
            )
        }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items(rows, key = { it.first }) { (category, titles) ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(category, style = MaterialTheme.typography.titleMedium.copy(color = TvTextPrimary))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(6.dp),
                    ) {
                        items(titles, key = { it.id }) { item ->
                            var focused by remember { mutableStateOf(false) }
                            Box(
                                modifier = Modifier
                                    .size(width = 150.dp, height = 225.dp)
                                    .tvInteractive(
                                        focused = focused,
                                        focusScale = 1.06f,
                                        onFocusChange = {
                                            focused = it
                                            if (it) onFocusItem(item)
                                        },
                                        onClick = { onWatchItem(item) },
                                    )
                                    .tvPanelCanvas(cornerRadius = 10.dp, fillColor = TvSurface, showGlow = focused),
                                contentAlignment = Alignment.BottomStart,
                            ) {
                                Text(
                                    item.title,
                                    style = MaterialTheme.typography.labelMedium.copy(color = TvTextPrimary),
                                    maxLines = 2,
                                    modifier = Modifier.padding(8.dp),
                                )
                                if (item.posterUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = item.posterUrl,
                                        contentDescription = item.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().padding(2.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (isLoading) {
        com.example.ui.components.TvPlusListLoader(
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 36.dp, bottom = 46.dp),
        )
    }
    }
}
