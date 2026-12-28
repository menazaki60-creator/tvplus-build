package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AppSettings
import com.example.data.Channel
import com.example.data.NameCleaner
import com.example.data.Programme
import com.example.data.WeatherSnapshot
import com.example.ui.components.ChannelLogoBadge
import com.example.ui.components.OptionsMenuPanel
import com.example.ui.components.TopStatusBar
import com.example.ui.components.TvPlusListLoader
import com.example.ui.components.TvSkeletonCard
import com.example.ui.components.categoryAccentColor
import com.example.ui.components.rememberChannelOptionsItems
import com.example.ui.components.rememberSkeletonPulseAlpha
import com.example.ui.components.tvInteractive
import com.example.ui.components.tvPanelCanvas
import com.example.ui.i18n.localizedCategoryLabel
import com.example.ui.i18n.tr
import com.example.ui.theme.TvAccentFillSubtle
import com.example.ui.theme.TvAccentGradient
import com.example.ui.theme.TvBorderMuted
import com.example.ui.theme.TvBorderSubtle
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvGold
import com.example.ui.theme.TvLiveRed
import com.example.ui.theme.TvMint
import com.example.ui.theme.TvPanelDark
import com.example.ui.theme.TvPillSurface
import com.example.ui.theme.TvScrimOverlay
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

private val LIVE_GROUPS = listOf(
    "All",
    "Favourites",
    "Sports",
    "Movies",
    "Entertainment",
    "News",
    "Kids",
)

@Composable
fun LiveChannelBrowserScreen(
    allChannels: List<Channel>,
    epgByMatchKey: Map<String, List<Programme>>,
    selectedGroup: String,
    focusedChannelId: String?,
    settings: AppSettings,
    weather: WeatherSnapshot,
    nowMs: Long,
    onSelectGroup: (String) -> Unit,
    onFocusChannel: (Channel) -> Unit,
    onPlayChannel: (Channel) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleRecord: (String) -> Unit = {},
    onToggleMute: () -> Unit = {},
    onRestartChannel: (Channel) -> Unit = {},
    onOpenMultiView: () -> Unit,
    onOpenSettings: () -> Unit,
    isMuted: Boolean = false,
    recordingChannelIds: Set<String> = emptySet(),
    isLoading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var optionsTargetChannel by remember { mutableStateOf<Channel?>(null) }

    val filteredChannels = remember(allChannels, selectedGroup, settings.favoriteChannelIds) {
        when (selectedGroup) {
            "All" -> allChannels
            "Favourites" -> allChannels.filter { it.id in settings.favoriteChannelIds }
            else -> allChannels.filter { it.group.equals(selectedGroup, ignoreCase = true) }
        }
    }

    val groupCounts = remember(allChannels, settings.favoriteChannelIds) {
        LIVE_GROUPS.associateWith { grp ->
            when (grp) {
                "All" -> allChannels.size
                "Favourites" -> allChannels.count { it.id in settings.favoriteChannelIds }
                else -> allChannels.count { it.group.equals(grp, ignoreCase = true) }
            }
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isCompactH = maxHeight < 460.dp
        val groupColWidth = if (maxWidth >= 820.dp) 224.dp else 172.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (isCompactH) 8.dp else 10.dp),
        ) {
            // Compact frosted status bar matching rest of TV+ (full brightness)
            TopStatusBar(
                weather = weather,
                compactMode = true,
            )

            // Main two-pane Live TV browser: Groups on left, Channel list on right
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // LEFT: Group list (full brightness)
                Column(
                    modifier = Modifier
                        .width(groupColWidth)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_groups_header")
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(TvLiveRed),
                        )
                        Text(
                            text = tr(R.string.live_groups_header),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TvTextSecondary,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                            ),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("live_groups_panel")
                            .tvPanelCanvas(
                                cornerRadius = 16.dp,
                                fillColor = TvPanelDark,
                                borderColor = TvBorderSubtle,
                            )
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .clipToBounds(),
                            contentPadding = PaddingValues(vertical = 2.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                        items(LIVE_GROUPS, key = { it }) { grp ->
                            val active = grp == selectedGroup
                            val count = groupCounts[grp] ?: 0
                            val accent = when (grp) {
                                "All" -> TvCyan
                                "Favourites" -> TvGold
                                else -> categoryAccentColor(grp)
                            }
                            var focused by remember { mutableStateOf(false) }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("live_group_${grp.lowercase()}")
                                    .tvInteractive(
                                        focused = focused,
                                        focusScale = 1.02f,
                                        onFocusChange = { focused = it },
                                        onClick = { onSelectGroup(grp) },
                                    )
                                    .then(
                                        if (active || focused) {
                                            Modifier.tvPanelCanvas(
                                                cornerRadius = 11.dp,
                                                fillBrush = TvAccentFillSubtle,
                                                useGradientBorder = true,
                                                showGlow = active,
                                                activeBorderWidth = 1.4.dp,
                                            )
                                        } else {
                                            Modifier.tvPanelCanvas(
                                                cornerRadius = 11.dp,
                                                fillColor = TvSurface.copy(alpha = 0.35f),
                                                borderColor = TvBorderMuted,
                                                borderWidth = 0.75.dp,
                                            )
                                        }
                                    )
                                    .padding(horizontal = 10.dp, vertical = if (isCompactH) 7.dp else 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(accent),
                                    )
                                    Text(
                                        text = localizedCategoryLabel(grp),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 12.sp,
                                            color = if (active || focused) TvTextPrimary else TvTextSecondary,
                                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (active) TvCyan else TvTextMuted,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                            }
                        }
                    }

                    // Quick Multi-View launcher button at bottom of group rail
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("live_open_multiview_button")
                            .tvInteractive(
                                focused = false,
                                focusScale = 1.02f,
                                onClick = onOpenMultiView,
                            )
                            .tvPanelCanvas(
                                cornerRadius = 11.dp,
                                fillColor = TvSurface,
                                borderColor = TvBorderSubtle,
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GridView,
                            contentDescription = null,
                            tint = TvCyan,
                            modifier = Modifier.size(16.dp),
                        )
                            Text(
                                text = tr(R.string.live_multiview_button),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = TvTextPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }

                // RIGHT: Channel list with logo, number, name, live programme & side menu trigger
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("live_channels_list_panel")
                        .tvPanelCanvas(
                            cornerRadius = 16.dp,
                            fillColor = TvPanelDark,
                            borderColor = TvBorderSubtle,
                        )
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = tr(R.string.live_channel_count_format, localizedCategoryLabel(selectedGroup), filteredChannels.size),
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = TvTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                            ),
                        )
                        Text(
                            text = tr(R.string.live_select_prompt),
                            style = MaterialTheme.typography.labelSmall.copy(color = TvTextMuted),
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("live_channels_content_region"),
                    ) {
                        if (filteredChannels.isEmpty()) {
                            val pulseAlpha = rememberSkeletonPulseAlpha()
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("live_skeleton_grid"),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                repeat(7) { idx ->
                                    TvSkeletonCard(
                                        pulseAlpha = pulseAlpha,
                                        cornerRadius = 12.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .testTag("live_skeleton_row_$idx"),
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(vertical = 2.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                            items(filteredChannels, key = { it.id }) { ch ->
                                val isSelected = ch.id == focusedChannelId
                                val isFav = ch.id in settings.favoriteChannelIds
                                val displayName = remember(ch.rawName, settings.cleanChannelNames) {
                                    NameCleaner.displayName(ch.rawName, settings.cleanChannelNames)
                                }
                                val prog = remember(ch.rawName, epgByMatchKey, nowMs, settings.epgEnabled) {
                                    if (!settings.epgEnabled) null
                                    else {
                                        val list = epgByMatchKey[NameCleaner.epgMatchKey(ch.rawName)].orEmpty()
                                        list.firstOrNull { nowMs in it.startMs..it.endMs } ?: list.firstOrNull()
                                    }
                                }
                                val progress = remember(prog, nowMs) {
                                    if (prog == null || prog.endMs <= prog.startMs) 0f
                                    else ((nowMs - prog.startMs).toFloat() / (prog.endMs - prog.startMs)).coerceIn(0f, 1f)
                                }
                                var focused by remember { mutableStateOf(false) }
                                val active = isSelected || focused

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("live_channel_row_${ch.number}")
                                        .tvInteractive(
                                            focused = focused,
                                            focusScale = 1.01f,
                                            onFocusChange = {
                                                focused = it
                                                if (it) onFocusChannel(ch)
                                            },
                                            onClick = { onPlayChannel(ch) },
                                        )
                                        .tvPanelCanvas(
                                            cornerRadius = 12.dp,
                                            fillBrush = if (active) TvAccentFillSubtle else null,
                                            fillColor = TvSurface.copy(alpha = 0.55f),
                                            borderColor = TvBorderSubtle,
                                            useGradientBorder = active,
                                            showGlow = active,
                                            activeBorderWidth = 1.4.dp,
                                        )
                                        .padding(horizontal = 10.dp, vertical = if (isCompactH) 7.dp else 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (active) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 12.dp, height = 26.dp)
                                                .drawBehind {
                                                    val outer = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                                    drawRoundRect(color = TvMint.copy(alpha = 0.85f), cornerRadius = outer)
                                                    val inset = 2.5.dp.toPx()
                                                    drawRoundRect(
                                                        color = Color(0x33FFFFFF),
                                                        topLeft = Offset(inset, inset * 1.8f),
                                                        size = Size(size.width - inset * 2, size.height - inset * 3.6f),
                                                        cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
                                                        style = Stroke(width = 0.75.dp.toPx()),
                                                    )
                                                },
                                        )
                                    }
                                    Text(
                                        text = ch.number.toString().padStart(3, '0'),
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = if (active) TvCyan else TvTextMuted,
                                            fontFeatureSettings = "tnum",
                                        ),
                                    )
                                    ChannelLogoBadge(
                                        channel = ch,
                                        useRuntimeLogoLibrary = settings.useRuntimeLogoLibrary,
                                        width = 44.dp,
                                        height = 24.dp,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = displayName,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    color = TvTextPrimary,
                                                    fontSize = 13.5.sp,
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .background(TvPillSurface)
                                                    .border(0.5.dp, TvBorderSubtle, RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                                            ) {
                                                Text(
                                                    text = ch.resolution,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = TvTextSecondary,
                                                        fontSize = 8.5.sp,
                                                    ),
                                                )
                                            }
                                        }
                                        Text(
                                            text = prog?.title ?: tr(R.string.group_live_broadcast_format, ch.group),
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = TvTextMuted,
                                                fontSize = 11.sp,
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (progress > 0f) {
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(0.55f)
                                                    .height(2.5.dp)
                                                    .drawBehind {
                                                        val r = CornerRadius(size.height / 2f, size.height / 2f)
                                                        drawRoundRect(color = Color(0x3894A3B8), cornerRadius = r)
                                                        drawRoundRect(
                                                            brush = TvAccentGradient,
                                                            size = Size(size.width * progress, size.height),
                                                            cornerRadius = r,
                                                        )
                                                    },
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onToggleFavorite(ch.id) },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                            contentDescription = tr(R.string.cd_favorite_channel, displayName),
                                            tint = if (isFav) TvGold else TvTextMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { optionsTargetChannel = ch },
                                        modifier = Modifier
                                            .size(36.dp)
                                            .testTag("live_channel_menu_${ch.number}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = tr(R.string.cd_options_for_channel, displayName),
                                            tint = TvCyan,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = tr(R.string.cd_play_channel, displayName),
                                        tint = if (active) TvCyan else TvTextSecondary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                        }
                        if (isLoading) {
                            TvPlusListLoader(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 0.dp, bottom = 46.dp),
                            )
                        }
                    }
                }
            }
        }

        // Reference floating Options menu overlay for selected channel
        AnimatedVisibility(
            visible = optionsTargetChannel != null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            optionsTargetChannel?.let { ch ->
                val isFav = ch.id in settings.favoriteChannelIds
                val isRec = ch.id in recordingChannelIds
                val fallbackTitle = tr(R.string.group_live_format, ch.group)
                val progTitle = remember(ch.rawName, epgByMatchKey, nowMs, settings.epgEnabled, fallbackTitle) {
                    if (!settings.epgEnabled) fallbackTitle
                    else {
                        val list = epgByMatchKey[NameCleaner.epgMatchKey(ch.rawName)].orEmpty()
                        (list.firstOrNull { nowMs in it.startMs..it.endMs } ?: list.firstOrNull())?.title
                            ?: fallbackTitle
                    }
                }
                val items = rememberChannelOptionsItems(
                    programmeTitle = progTitle,
                    isFavorite = isFav,
                    isRecording = isRec,
                    isMuted = isMuted,
                    isMultiView = false,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(0.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(TvScrimOverlay)
                            .tvInteractive(
                                focused = false,
                                focusScale = 1f,
                                onClick = { optionsTargetChannel = null },
                            ),
                    )
                    OptionsMenuPanel(
                        items = items,
                        onDismiss = { optionsTargetChannel = null },
                        onSelect = { id ->
                            optionsTargetChannel = null
                            when (id) {
                                "info" -> onPlayChannel(ch)
                                "favorite" -> onToggleFavorite(ch.id)
                                "record" -> onToggleRecord(ch.id)
                                "multiview" -> onOpenMultiView()
                                "mute" -> onToggleMute()
                                "restart" -> onRestartChannel(ch)
                                "settings" -> onOpenSettings()
                            }
                        },
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}
