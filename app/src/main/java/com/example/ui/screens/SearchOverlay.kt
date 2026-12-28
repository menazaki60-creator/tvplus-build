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
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.R
import com.example.data.Channel
import com.example.data.NameCleaner
import com.example.data.VodItem
import com.example.ui.components.ChannelLogoBadge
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvBackgroundDeep.copy(alpha = 0.72f))
            .padding(24.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .tvPanelCanvas(
                    cornerRadius = 20.dp,
                    fillColor = TvPanelDark,
                    useGradientBorder = true,
                    showGlow = true,
                )
                .padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(tr(R.string.search_placeholder), color = TvTextMuted) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TvCyan) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TvCyan,
                        unfocusedBorderColor = TvBorderSubtle,
                        focusedTextColor = TvTextPrimary,
                        unfocusedTextColor = TvTextPrimary,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = tr(R.string.cd_close_search), tint = TvTextPrimary)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.height(320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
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
                                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                .padding(horizontal = 12.dp, vertical = 10.dp),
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
