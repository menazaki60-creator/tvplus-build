package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.util.Log
import com.example.R
import com.example.data.AppSettings
import com.example.data.Channel
import com.example.data.NameCleaner
import com.example.data.Programme
import com.example.ui.components.GroupManager
import com.example.data.groupEntries
import com.example.data.groupDisplayName
import com.example.data.GroupEntry
import com.example.data.WeatherSnapshot
import com.example.ui.components.ChannelLogoBadge
import com.example.ui.components.FittedCategoryChipRow
import com.example.ui.components.categoryAccentColor
import com.example.ui.i18n.localizedCategoryLabel
import com.example.ui.components.OptionsMenuPanel
import com.example.ui.components.PreviewCard
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import com.example.ui.components.TopStatusBar
import com.example.ui.components.TvMarkCrimson
import com.example.ui.components.TvPlusListLoader
import com.example.ui.components.TvSkeletonCard
import com.example.ui.components.rememberChannelOptionsItems
import com.example.ui.components.rememberSkeletonPulseAlpha
import com.example.ui.components.tvInteractive
import com.example.ui.components.tvPanelCanvas
import com.example.ui.i18n.tr
import com.example.ui.theme.TvAccentFillSubtle
import com.example.ui.theme.TvBorderMuted
import com.example.ui.theme.TvBorderSubtle
import com.example.ui.theme.TvCardSubtle
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvIsLightTheme
import com.example.ui.theme.TvPanelDark
import com.example.ui.theme.TvScrimOverlay
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

private const val VISIBLE_GUIDE_ROWS = 7
private const val TIMELINE_SLOT_COUNT = 3 // 3 × 30-min columns = 1.5 hours, the ~199px per half hour in the reference
private const val TIMELINE_WINDOW_MINUTES = TIMELINE_SLOT_COUNT * 30L

@Composable
fun GuideScreen(
    channels: List<Channel>,
    // Unfiltered list, so the group strip keeps showing each group's real size while a
    // group is selected. Falls back to the visible list when a caller has only that.
    countChannels: List<Channel> = channels,
    epgByMatchKey: Map<String, List<Programme>>,
    selectedCategory: String,
    focusedChannelId: String?,
    settings: AppSettings,
    weather: WeatherSnapshot,
    nowMs: Long,
    showOptionsMenu: Boolean,
    onSelectCategory: (String) -> Unit,
    onFocusChannel: (Channel) -> Unit,
    onWatchChannel: (Channel) -> Unit,
    onToggleOptionsMenu: (Boolean) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleRecord: (String) -> Unit = {},
    onToggleMute: () -> Unit = {},
    onRestartChannel: (Channel) -> Unit = {},
    onOpenMultiView: () -> Unit,
    onOpenSettings: () -> Unit,
    onRenameGroup: (String, String) -> Unit = { _, _ -> },
    onMoveGroup: (String, Int) -> Unit = { _, _ -> },
    onHideGroup: (String) -> Unit = {},
    onUnhideGroup: (String) -> Unit = {},
    hiddenChannels: List<Pair<String, String>> = emptyList(),
    onUnhideChannel: (String) -> Unit = {},
    isMuted: Boolean = false,
    recordingChannelIds: Set<String> = emptySet(),
    isLoading: Boolean = false,
    // Live TV shows the player band; Guide is browse-ahead and keeps the EPG without it.
    showPlayerBand: Boolean = true,
    // Play the focused channel live in the band. Off by default so tests and previews stay inert.
    showLivePreview: Boolean = false,
    modifier: Modifier = Modifier,
) {
    // The chips are his groups, in playlist order, with their real counts — not a fixed list of
    // channel types. Same shape the player drawer uses: real group names, "All Channels" first.
    // His groups, in the order he put them in, with the names he gave them. The list itself
    // still carries the playlist's own group name, which is what the channels are filtered on.
    val groupRows = remember(channels, settings.groupOrder, settings.groupRenames) {
        groupEntries(channels, settings)
    }
    val guideCategories = remember(groupRows) {
        listOf("All Channels") + groupRows.map { it.original }
    }
    val allChannelsLabel = localizedCategoryLabel("All Channels")
    val groupLabels = remember(groupRows) { groupRows.associate { it.original to it.label } }
    fun groupLabel(category: String): String =
        if (category == "All Channels") allChannelsLabel else groupLabels[category] ?: category
    // Without the player band the guide has the whole height, so it shows more channels
    // at the ~50px row pitch instead of stretching seven rows.
    val baseRowCount = if (showPlayerBand) VISIBLE_GUIDE_ROWS else VISIBLE_GUIDE_ROWS + 5
    // The EPG cell holds two lines: the programme title and its time. The row count has to
    // follow from the height those lines need at the user's own font scale, not the other way
    // round, or the time line gets cut by the bottom of the row. It starts at the reference
    // count and settles to what fits on the first layout pass.
    // Decision (30 Dec 2026): the grid shows the rows that fit with both lines readable, decided
    // from the measured text height and the user's font scale, never from a fixed count. Twelve
    // rows that cut a line lost to nine that fit, and a larger system font shows fewer rows.
    var guideRowCount by remember(baseRowCount) { mutableIntStateOf(baseRowCount) }

    // The grid is a fixed set of rows, so the window follows the focused channel instead of
    // the list being cut at the seventh entry. Without this the remote could never reach
    // channel eight, let alone channel eleven thousand.
    var windowStart by remember(channels.size, guideRowCount) { mutableIntStateOf(0) }
    val visibleChannels = remember(channels, guideRowCount, windowStart) {
        if (channels.size <= guideRowCount) channels
        else channels.subList(windowStart, (windowStart + guideRowCount).coerceAtMost(channels.size))
    }
    val rowFocusRequesters = remember { mutableMapOf<String, FocusRequester>() }
    var moveFocusOnPurpose by remember { mutableStateOf(false) }

    LaunchedEffect(channels, focusedChannelId, guideRowCount) {
        val idx = channels.indexOfFirst { it.id == focusedChannelId }
        if (idx >= 0) {
            val lastStart = (channels.size - guideRowCount).coerceAtLeast(0)
            val next = when {
                idx < windowStart -> idx
                idx >= windowStart + guideRowCount -> idx - guideRowCount + 1
                else -> windowStart
            }.coerceIn(0, lastStart)
            if (next != windowStart) {
                windowStart = next
                Log.i(
                    "TVPERF",
                    "guide page start=$next first=${channels.getOrNull(next)?.number} " +
                        "last=${channels.getOrNull(next + guideRowCount - 1)?.number} of ${channels.size}",
                )
            }
        }
    }

    // Focus only moves here after a key press, so the initial composition does not steal it.
    LaunchedEffect(focusedChannelId, windowStart, moveFocusOnPurpose) {
        if (!moveFocusOnPurpose) return@LaunchedEffect
        // The new row is composed a frame or two after the window moves, so give it a few
        // frames before giving up on placing focus.
        repeat(5) {
            val target = focusedChannelId?.let { rowFocusRequesters[it] }
            if (target != null && runCatching { target.requestFocus() }.isSuccess) {
                moveFocusOnPurpose = false
                return@LaunchedEffect
            }
            withFrameNanos { }
        }
        moveFocusOnPurpose = false
    }

    fun stepChannel(delta: Int): Boolean {
        val idx = channels.indexOfFirst { it.id == focusedChannelId }
        if (idx < 0) return false
        val next = idx + delta
        if (next < 0 || next >= channels.size) return false
        moveFocusOnPurpose = true
        onFocusChannel(channels[next])
        return true
    }

    // Live preview player for the band. One stream only: released as soon as this screen leaves
    // composition, so opening a channel fullscreen can never leave two streams audible.
    val previewContext = LocalContext.current
    val previewPlayer = remember(showLivePreview) {
        if (!showLivePreview) null else runCatching { ExoPlayer.Builder(previewContext).build() }.getOrNull()
    }
    DisposableEffect(previewPlayer) {
        onDispose {
            runCatching {
                previewPlayer?.stop()
                previewPlayer?.release()
            }
        }
    }
    val activeChannel = remember(visibleChannels, focusedChannelId) {
        visibleChannels.firstOrNull { it.id == focusedChannelId } ?: visibleChannels.firstOrNull()
    }
    // The playlist carries a tvg-id on every row and the guide file keys its programmes by that
    // same id, so the id is the first match and the channel name is the fallback.
    fun programmesFor(ch: Channel): List<Programme> {
        if (!settings.epgEnabled) return emptyList()
        if (ch.tvgId.isNotBlank()) {
            val byId = epgByMatchKey[NameCleaner.epgMatchKey(ch.tvgId)].orEmpty()
            if (byId.isNotEmpty()) return byId
        }
        return epgByMatchKey[NameCleaner.epgMatchKey(ch.rawName)].orEmpty()
    }
    val activeChannelProgs = remember(activeChannel, epgByMatchKey, settings.epgEnabled) {
        if (!settings.epgEnabled || activeChannel == null) emptyList()
        else programmesFor(activeChannel)
    }
    // Strictly select the programme airing AT the playhead right now
    val activeProgramme = remember(activeChannelProgs, nowMs) {
        activeChannelProgs.firstOrNull { nowMs >= it.startMs && nowMs < it.endMs }
            ?: activeChannelProgs.lastOrNull { it.startMs <= nowMs }
            ?: activeChannelProgs.firstOrNull()
    }

    val previewChannel = remember(channels, focusedChannelId, showPlayerBand) {
        if (!showPlayerBand) null
        else channels.firstOrNull { it.id == focusedChannelId } ?: channels.firstOrNull()
    }
    LaunchedEffect(previewPlayer, previewChannel?.id, previewChannel?.streamUrl) {
        val player = previewPlayer ?: return@LaunchedEffect
        val url = previewChannel?.streamUrl.orEmpty()
        if (url.isBlank()) {
            runCatching {
                player.stop()
                player.clearMediaItems()
            }
            return@LaunchedEffect
        }
        runCatching {
            player.volume = 1f
            player.playWhenReady = true
            player.setMediaItem(MediaItem.fromUri(url))
            player.prepare()
        }
    }

    // Group management, opened from the group column's own row.
    var showGroupManager by remember { mutableStateOf(false) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp
        val isCompactHeight = maxHeight < 460.dp
        val previewCardHeight: Dp = when {
            isCompactHeight -> 124.dp
            maxHeight < 600.dp -> 144.dp
            // TiviMate target: the player band is 420x259 on a 1344x756 canvas
            maxHeight >= 700.dp -> 259.dp
            else -> 162.dp
        }
        val topGap = if (isCompactHeight) 4.dp else 8.dp

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(if (isCompactHeight) 6.dp else 10.dp),
        ) {
            // TiviMate groups strip: narrow vertical column of groups with counts, right of the rail
            GuideGroupsStrip(
                channels = countChannels,
                categories = guideCategories,
                selectedCategory = selectedCategory,
                onSelect = onSelectCategory,
                labelFor = { groupLabel(it) },
                onOpenManager = { showGroupManager = true },
                modifier = Modifier.fillMaxHeight(),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(topGap),
            ) {
            // Header area (full brightness always — nothing dims during loading)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(topGap),
            ) {
                if (isWide) {
                    TopStatusBar(weather = weather, compactMode = isCompactHeight)
                    // TiviMate shape: the player band and its info panel span the content width,
                    // with the EPG and its ruler underneath.
                    if (activeChannel != null && showPlayerBand) {
                        PreviewCard(
                            channel = activeChannel,
                            programme = activeProgramme,
                            nowMs = nowMs,
                            cleanChannelNames = settings.cleanChannelNames,
                            useRuntimeLogoLibrary = settings.useRuntimeLogoLibrary,
                            onWatchClick = { onWatchChannel(activeChannel) },
                            cardHeight = previewCardHeight,
                            previewPlayer = previewPlayer,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    TopStatusBar(weather = weather, compactMode = true)
                    FittedCategoryChipRow(
                        categories = guideCategories,
                        selectedCategory = selectedCategory,
                        onSelect = onSelectCategory,
                        compact = true,
                        modifier = Modifier.fillMaxWidth(),
                        labelFor = { groupLabel(it) },
                    )
                    if (activeChannel != null && showPlayerBand) {
                        PreviewCard(
                            channel = activeChannel,
                            programme = activeProgramme,
                            nowMs = nowMs,
                            cleanChannelNames = settings.cleanChannelNames,
                            useRuntimeLogoLibrary = settings.useRuntimeLogoLibrary,
                            onWatchClick = { onWatchChannel(activeChannel) },
                            cardHeight = 124.dp,
                            previewPlayer = previewPlayer,
                        )
                    }
                }
            }

            // EPG Grid: content region under preview card; 48×48 crimson plus anchored 46dp up & flush right
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("guide_epg_grid")
                    .tvPanelCanvas(
                        cornerRadius = 14.dp,
                        fillColor = if (TvIsLightTheme) TvPanelDark else TvPanelDark.copy(alpha = 0.72f),
                        borderColor = TvBorderMuted,
                    )
                    .clip(RoundedCornerShape(14.dp)),
            ) {
                val gridInnerPadH = 8.dp
                val gridInnerPadV = if (isCompactHeight) 4.dp else 6.dp
                val innerMaxW = (maxWidth - gridInnerPadH * 2).coerceAtLeast(100.dp)
                val innerMaxH = (maxHeight - gridInnerPadV * 2).coerceAtLeast(100.dp)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = gridInnerPadH, vertical = gridInnerPadV),
                ) {
                    val rowGap: Dp = if (isCompactHeight) 2.dp else 4.dp
                    // One line per row (number, logo, name), so the row height comes from the
                    // panel height and the row count rather than from measuring two text lines.
                    val availRowsHeight = (innerMaxH - (rowGap * guideRowCount) - 2.dp)
                    val gridRowHeight: Dp = availRowsHeight / guideRowCount.toFloat()

                    if (visibleChannels.isEmpty()) {
                        val pulseAlpha = rememberSkeletonPulseAlpha()
                        val skelGap = if (isCompactHeight) 3.dp else 5.dp
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("guide_skeleton_grid"),
                            verticalArrangement = Arrangement.spacedBy(skelGap),
                        ) {
                            repeat(guideRowCount) { rowIdx ->
                                TvSkeletonCard(
                                    pulseAlpha = pulseAlpha,
                                    cornerRadius = 12.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .testTag("guide_skeleton_row_${rowIdx}_ch"),
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .onPreviewKeyEvent { event ->
                                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                    val idx = channels.indexOfFirst { it.id == focusedChannelId }
                                    val firstVisible = windowStart
                                    val lastVisible = windowStart + visibleChannels.size - 1
                                    when {
                                        // At the bottom row there is nothing below to focus, so the
                                        // window pages down and focus keeps its row.
                                        event.key == Key.DirectionDown && idx == lastVisible -> stepChannel(1)
                                        event.key == Key.DirectionUp && idx == firstVisible -> stepChannel(-1)
                                        // Channel up/down on the remote jumps a whole screen.
                                        event.key == Key.PageDown || event.key == Key.ChannelDown ->
                                            stepChannel(guideRowCount)
                                        event.key == Key.PageUp || event.key == Key.ChannelUp ->
                                            stepChannel(-guideRowCount)
                                        else -> false
                                    }
                                },
                            verticalArrangement = Arrangement.spacedBy(rowGap),
                        ) {
                            visibleChannels.forEach { ch ->
                                GuideChannelRow(
                                    channel = ch,
                                    focusRequester = rowFocusRequesters.getOrPut(ch.id) { FocusRequester() },
                                    isSelected = ch.id == activeChannel?.id,
                                    cleanChannelNames = settings.cleanChannelNames,
                                    useRuntimeLogoLibrary = settings.useRuntimeLogoLibrary,
                                    rowHeight = gridRowHeight,
                                    isCompact = isCompactHeight,
                                    onFocus = { onFocusChannel(ch) },
                                    onWatch = { onWatchChannel(ch) },
                                )
                            }
                        }
                    }

                }

                // Only while the guide has nothing to show. A spinning mark over a populated
                // grid reads as a glitch, and the grid already carries its own progress cues.
                if (isLoading && channels.isEmpty()) {
                    TvPlusListLoader(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 0.dp, bottom = 46.dp),
                    )
                }
            }
        }

        if (showGroupManager) {
            GroupManager(
                entries = groupRows,
                hiddenGroups = settings.hiddenGroups,
                hiddenChannels = hiddenChannels,
                onUnhideChannel = onUnhideChannel,
                onRename = onRenameGroup,
                onMove = onMoveGroup,
                onHide = onHideGroup,
                onUnhide = onUnhideGroup,
                onClose = { showGroupManager = false },
            )
        }

        // Reference floating Channel Options Panel overlay
        if (showOptionsMenu && activeChannel != null) {
            val isFav = activeChannel.id in settings.favoriteChannelIds
            val isRec = activeChannel.id in recordingChannelIds
            val progTitle = activeProgramme?.title ?: tr(R.string.group_live_format, activeChannel.group)
            val menuItems = rememberChannelOptionsItems(
                programmeTitle = progTitle,
                isFavorite = isFav,
                isRecording = isRec,
                isMuted = isMuted,
                isMultiView = false,
            )
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(TvScrimOverlay)
                        .tvInteractive(
                            focused = false,
                            focusScale = 1f,
                            onClick = { onToggleOptionsMenu(false) },
                        ),
                )
                OptionsMenuPanel(
                    items = menuItems,
                    onDismiss = { onToggleOptionsMenu(false) },
                    onSelect = { id ->
                        onToggleOptionsMenu(false)
                        when (id) {
                            "info" -> onWatchChannel(activeChannel)
                            "favorite" -> onToggleFavorite(activeChannel.id)
                            "record" -> onToggleRecord(activeChannel.id)
                            "multiview" -> onOpenMultiView()
                            "mute" -> onToggleMute()
                            "restart" -> onRestartChannel(activeChannel)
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

@Composable
private fun GuideGroupsStrip(
    channels: List<Channel>,
    categories: List<String>,
    selectedCategory: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    labelFor: ((String) -> String)? = null,
    onOpenManager: () -> Unit = {},
) {
    Column(
        modifier = modifier
            .width(172.dp)
            .testTag("guide_groups_strip")
            .tvPanelCanvas(
                cornerRadius = 14.dp,
                fillColor = if (TvIsLightTheme) TvPanelDark else TvPanelDark.copy(alpha = 0.72f),
                borderColor = TvBorderMuted,
            )
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // The way into group management from the column itself, reachable with the d-pad.
        Spacer(modifier = Modifier.height(4.dp))
        var manageFocused by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .testTag("guide_groups_manage")
                .tvInteractive(
                    focused = manageFocused,
                    focusScale = 1.01f,
                    onFocusChange = { manageFocused = it },
                    onClick = onOpenManager,
                )
                .tvPanelCanvas(
                    cornerRadius = 10.dp,
                    fillColor = if (manageFocused) TvSurface else Color.Transparent,
                    borderColor = if (manageFocused) TvCyan else TvBorderSubtle,
                )
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = tr(R.string.settings_groups_title),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 10.sp,
                    color = if (manageFocused) TvTextPrimary else TvTextSecondary,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // The playlist can carry a dozen groups or more and the column has one fixed height, so
        // the rows live in a LazyColumn: focus walks past the visible window and scrolls it,
        // which a plain scrollable Column does not do (the walk parked on the last visible row).
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
        items(categories) { cat ->
            val count = if (cat == "All Channels") channels.size
            else channels.count { it.group.equals(cat, ignoreCase = true) }
            val active = cat == selectedCategory
            val accent = categoryAccentColor(cat)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .testTag("chip_" + cat.lowercase().replace(" ", "_"))
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) accent.copy(alpha = 0.22f) else Color.Transparent)
                    .clickable { onSelect(cat) }
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = labelFor?.invoke(cat) ?: localizedCategoryLabel(cat),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 10.sp,
                        color = if (active) TvTextPrimary else TvTextSecondary,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        color = if (active) accent else TvTextMuted,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                )
            }
        }

        }

    }
}

@Composable
private fun GuideChannelRow(
    channel: Channel,
    focusRequester: FocusRequester? = null,
    isSelected: Boolean,
    cleanChannelNames: Boolean,
    useRuntimeLogoLibrary: Boolean,
    rowHeight: Dp,
    isCompact: Boolean,
    onFocus: () -> Unit,
    onWatch: () -> Unit,
) {
    var rowFocused by remember { mutableStateOf(false) }
    val highlight = isSelected || rowFocused
    val displayTitle = remember(channel.rawName, cleanChannelNames) {
        NameCleaner.displayName(channel.rawName, cleanChannelNames)
    }

    // A row is the channel and nothing else: number, logo, name. No programme column, no
    // second line of programme text, no empty "no programme data" cell.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .testTag("guide_channel_${channel.number}")
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .tvInteractive(
                focused = rowFocused,
                focusScale = 1.015f,
                onFocusChange = { focused ->
                    rowFocused = focused
                    if (focused) onFocus()
                },
                onClick = {
                    onFocus()
                    onWatch()
                },
            )
            .tvPanelCanvas(
                cornerRadius = 8.dp,
                fillColor = if (highlight) TvSurface else TvCardSubtle,
                borderColor = if (highlight) TvCyan.copy(alpha = 0.45f) else TvBorderSubtle,
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 8.dp else 10.dp),
    ) {
        Text(
            text = channel.number.toString().padStart(3, '0'),
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (highlight) TvTextPrimary else TvTextMuted,
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.Medium,
                fontSize = if (isCompact) 9.5.sp else 11.sp,
            ),
        )
        ChannelLogoBadge(
            channel = channel,
            useRuntimeLogoLibrary = useRuntimeLogoLibrary,
            width = if (isCompact) 30.dp else 38.dp,
            height = if (isCompact) 16.dp else 21.dp,
        )
        Text(
            text = displayTitle,
            style = MaterialTheme.typography.labelMedium.copy(
                color = if (highlight) TvTextPrimary else TvTextSecondary,
                fontSize = if (isCompact) 10.sp else 11.5.sp,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
