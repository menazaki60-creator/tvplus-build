package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.Channel
import com.example.data.NameCleaner
import com.example.data.VodItem
import com.example.ui.components.ChannelLogoBadge
import com.example.ui.components.tvFocusRing
import com.example.ui.components.tvInteractive
import com.example.ui.components.tvPanelCanvas
import com.example.ui.i18n.tr
import com.example.ui.theme.TvBackgroundDeep
import com.example.ui.theme.TvBorderSubtle
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvMoviesPurple
import com.example.ui.theme.TvPanelDark
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

@Composable
fun SearchOverlay(
    channels: List<Channel>,
    vodItems: List<VodItem>,
    cleanChannelNames: Boolean,
    useRuntimeLogoLibrary: Boolean,
    onSelectChannel: (Channel) -> Unit,
    onSelectVod: (VodItem) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val matchingChannels = remember(query, channels, cleanChannelNames) {
        if (query.isBlank()) channels.take(6)
        else channels.filter {
            NameCleaner.displayName(it.rawName, cleanChannelNames).contains(query, true) ||
                it.rawName.contains(query, true) ||
                it.group.contains(query, true)
        }.take(12)
    }
    val matchingVod = remember(query, vodItems) {
        if (query.isBlank()) vodItems.take(4)
        else vodItems.filter {
            it.title.contains(query, true) || it.genres.any { g -> g.contains(query, true) }
        }.take(10)
    }

    // A card over whatever screen he is on, with its own key grid: a normal text field would
    // raise the system keyboard, which is a panel that covers the screen and is the thing he
    // photographed. Nothing here asks for the IME, so the card keeps its shape.
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TvBackgroundDeep.copy(alpha = 0.62f)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.74f)
                    .fillMaxHeight(0.76f)
                    .tvPanelCanvas(
                        cornerRadius = 20.dp,
                        fillColor = TvPanelDark,
                        useGradientBorder = true,
                        showGlow = true,
                    )
                    .padding(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = TvCyan, modifier = Modifier.size(20.dp))
                    Text(
                        text = tr(R.string.search_placeholder),
                        color = TvTextMuted,
                        fontSize = 13.sp,
                    )
                    Text(
                        text = if (query.isEmpty()) "_" else query,
                        color = TvTextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = tr(R.string.cd_close_search), tint = TvTextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                SearchKeyGrid(
                    onKey = { c -> query = query + c },
                    onBackspace = { query = query.dropLast(1) },
                    onClear = { query = "" },
                )
                Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (matchingChannels.isNotEmpty()) {
                    item(key = "hdr_ch") {
                        Text(
                            text = tr(R.string.search_live_channels),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TvCyan,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                    items(matchingChannels, key = { "ch_${it.id}" }) { ch ->
                        var focused by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvInteractive(
                                    focused = focused,
                                    focusScale = 1.015f,
                                    onFocusChange = { focused = it },
                                    onClick = {
                                        onSelectChannel(ch)
                                        onDismiss()
                                    },
                                )
                                .tvPanelCanvas(
                                    cornerRadius = 10.dp,
                                    fillColor = TvSurface.copy(alpha = 0.65f),
                                    useGradientBorder = focused,
                                    borderColor = TvBorderSubtle,
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            ChannelLogoBadge(ch, useRuntimeLogoLibrary, width = 38.dp, height = 22.dp)
                            Text(
                                text = NameCleaner.displayName(ch.rawName, cleanChannelNames),
                                color = TvTextPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(ch.group, color = TvTextMuted, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (matchingVod.isNotEmpty()) {
                    item(key = "hdr_vod") {
                        Text(
                            text = tr(R.string.search_movies_series),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TvMoviesPurple,
                                fontWeight = FontWeight.Bold,
                            ),
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    items(matchingVod, key = { "vod_${it.id}" }) { v ->
                        var focused by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvInteractive(
                                    focused = focused,
                                    focusScale = 1.015f,
                                    onFocusChange = { focused = it },
                                    onClick = {
                                        onSelectVod(v)
                                        onDismiss()
                                    },
                                )
                                .tvPanelCanvas(
                                    cornerRadius = 10.dp,
                                    fillColor = TvSurface.copy(alpha = 0.65f),
                                    useGradientBorder = focused,
                                    borderColor = TvBorderSubtle,
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(Icons.Rounded.Movie, contentDescription = null, tint = TvMoviesPurple, modifier = Modifier.size(20.dp))
                            Text(v.title, color = TvTextPrimary, modifier = Modifier.weight(1f))
                            Text(
                                text = tr(if (v.isSeries) R.string.vod_series else R.string.vod_movie),
                                color = TvTextSecondary,
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
                if (matchingChannels.isEmpty() && matchingVod.isEmpty()) {
                    item(key = "empty_search") {
                        Text(
                            text = tr(R.string.search_empty),
                            color = TvTextMuted,
                            modifier = Modifier.padding(vertical = 16.dp),
                        )
                    }
                }
            }
        }
    }
}
}

/** The card's own keys: no text field, so no system keyboard, and the d-pad walks them. */
@Composable
private fun SearchKeyGrid(
    onKey: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
) {
    val rows = listOf(
        "1234567890",
        "QWERTYUIOP",
        "ASDFGHJKL",
        "ZXCVBNM",
    )
    // Four rows instead of five: Space, Delete and Clear sit on the letters row, which keeps
    // the grid short enough that the results get the room under it.
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        rows.forEachIndexed { index, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                row.forEach { ch ->
                    SearchKey(label = ch.toString()) { onKey(ch.toString()) }
                }
                if (index == rows.lastIndex) {
                    SearchKey(label = "Space", width = 150.dp) { onKey(" ") }
                    SearchKey(label = "Delete", width = 90.dp) { onBackspace() }
                    SearchKey(label = "Clear", width = 80.dp) { onClear() }
                }
            }
        }
    }
}

@Composable
private fun SearchKey(
    label: String,
    width: androidx.compose.ui.unit.Dp = 40.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = width, height = 28.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(TvSurface.copy(alpha = 0.75f))
            .border(1.dp, TvBorderSubtle, RoundedCornerShape(7.dp))
            .focusable()
            .tvFocusRing(RoundedCornerShape(7.dp), color = TvCyan)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = label, color = TvTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
