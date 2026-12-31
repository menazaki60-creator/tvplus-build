package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.util.Log
import com.example.R
import com.example.data.AppSettings
import com.example.data.Channel
import com.example.data.NameCleaner
import com.example.data.Programme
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
import com.example.ui.i18n.appLocale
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
import java.text.SimpleDateFormat
import java.util.Date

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
    epgLoading: Boolean = false,
    epgConfigured: Boolean = true,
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
    isMuted: Boolean = false,
    recordingChannelIds: Set<String> = emptySet(),
    isLoading: Boolean = false,
    // Live TV shows the player band; Guide is browse-ahead and keeps the EPG without it.
    showPlayerBand: Boolean = true,
    // Play the focused channel live in the band. Off by default so tests and previews stay inert.
    showLivePreview: Boolean = false,
    // The coverage line from Settings. Shown in the grid when no guide has a programme for
    // anything, so the empty column says what to do about it instead of just sitting empty.
    guideNotice: String = "",
    modifier: Modifier = Modifier,
) {
    // The chips are his groups, in playlist order, with their real counts — not a fixed list of
    // channel types. Same shape the player drawer uses: real group names, "All Channels" first.
    val guideCategories = remember(channels) {
        listOf("All Channels") +
            channels.map { it.group.trim() }.filter { it.isNotEmpty() }.distinct()
    }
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

    // Anchor timeline window starting 1 half-hour before current half-hour (matches reference 8:30 PM .. 11:00 PM)
    val timelineStartMs = remember(nowMs / 1_800_000L) {
        val halfHour = 30L * 60_000L
        (nowMs / halfHour) * halfHour - halfHour
    }
    val timelineScroll = rememberScrollState()
    val locale = appLocale()
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val timeFmt = remember(locale) { SimpleDateFormat("h:mm a", locale) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 600.dp
        val isCompactHeight = maxHeight < 460.dp
        // Reference proportion: channel column ~26% of width
        val channelColWidth: Dp = (maxWidth * 0.32f).coerceIn(136.dp, 344.dp)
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
                    val rulerHeight: Dp = if (isCompactHeight) 18.dp else 31.dp
                    val rowGap: Dp = if (isCompactHeight) 2.dp else 4.dp
                    val colGap: Dp = 8.dp
                    // Measure the cell's two lines in the user's own font scale. sp.toDp()
                    // applies fontScale, so a larger system font asks for taller rows
                    // instead of pushing the time line under the next row.
                    val density = LocalDensity.current
                    val cellTitleLine: Dp = with(density) {
                        (if (isCompactHeight) 10.5.sp else 12.5.sp).toDp()
                    }
                    val cellTimeLine: Dp = with(density) {
                        (if (isCompactHeight) 9.sp else 11.sp).toDp()
                    }
                    val cellPadV: Dp = if (isCompactHeight) 1.dp else 3.dp
                    val cellGap: Dp = if (isCompactHeight) 0.5.dp else 1.5.dp
                    val neededRowHeight: Dp = cellTitleLine + cellTimeLine + cellGap + cellPadV * 2 + 2.dp
                    val rowsThatFit = ((innerMaxH - rulerHeight - 2.dp) / (neededRowHeight + rowGap))
                        .toInt().coerceIn(1, baseRowCount)
                    if (rowsThatFit != guideRowCount) {
                        SideEffect { guideRowCount = rowsThatFit }
                    }
                    // Reserve one more gap than the rows need: the last row was being clipped by the panel edge
                    val availRowsHeight = (innerMaxH - rulerHeight - (rowGap * guideRowCount) - 2.dp)
                    val gridRowHeight: Dp = availRowsHeight / guideRowCount.toFloat()
                    LaunchedEffect(rowsThatFit, neededRowHeight, gridRowHeight) {
                        Log.i(
                            "TVPERF",
                            "guide rows=$rowsThatFit of $baseRowCount rowHeight=${gridRowHeight.value} " +
                                "needed=${neededRowHeight.value} inner=${innerMaxH.value} " +
                                "ruler=${rulerHeight.value} gap=${rowGap.value} " +
                                "fontScale=${density.fontScale}",
                        )
                    }

                    if (visibleChannels.isNotEmpty() && epgByMatchKey.isEmpty() && guideNotice.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("guide_empty_notice"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = guideNotice,
                                color = TvTextMuted,
                                fontSize = 14.sp,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp),
                            )
                        }
                    } else if (visibleChannels.isEmpty()) {
                        val pulseAlpha = rememberSkeletonPulseAlpha()
                        val skelGap = if (isCompactHeight) 3.dp else 5.dp
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("guide_skeleton_grid"),
                            verticalArrangement = Arrangement.spacedBy(skelGap),
                        ) {
                            repeat(guideRowCount) { rowIdx ->
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TvSkeletonCard(
                                        pulseAlpha = pulseAlpha,
                                        cornerRadius = 12.dp,
                                        modifier = Modifier
                                            .width(channelColWidth)
                                            .fillMaxHeight()
                                            .testTag("guide_skeleton_row_${rowIdx}_ch"),
                                    )
                                    TvSkeletonCard(
                                        pulseAlpha = pulseAlpha,
                                        cornerRadius = 12.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                    )
                                    TvSkeletonCard(
                                        pulseAlpha = pulseAlpha,
                                        cornerRadius = 12.dp,
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .fillMaxHeight(),
                                    )
                                }
                            }
                        }
                    } else {
                        val timelineViewportW = (innerMaxW - channelColWidth - colGap).coerceAtLeast(300.dp)
                    val slotWidthDp: Dp = timelineViewportW / TIMELINE_SLOT_COUNT.toFloat()
                    val minuteWidthDp: Float = slotWidthDp.value / 30f
                    val timelineWidthDp: Dp = slotWidthDp * TIMELINE_SLOT_COUNT
                    val nowOffsetMin = ((nowMs - timelineStartMs) / 60_000f)
                        .coerceIn(0f, TIMELINE_WINDOW_MINUTES.toFloat())
                    val nowOffsetDp = (nowOffsetMin * minuteWidthDp).dp

                    Column(modifier = Modifier.fillMaxSize()) {
                        // Time ruler row (each column = 30 minutes)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(rulerHeight),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(channelColWidth)
                                    .padding(start = 8.dp),
                            ) {
                                Text(
                                    text = tr(if (settings.epgEnabled) R.string.guide_channels_epg else R.string.guide_channels_epg_off),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TvTextMuted,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = if (isCompactHeight) 9.sp else 10.sp,
                                        letterSpacing = 0.5.sp,
                                    ),
                                    maxLines = 1,
                                )
                            }
                            Spacer(modifier = Modifier.width(colGap))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(timelineScroll),
                            ) {
                                Row(modifier = Modifier.width(timelineWidthDp)) {
                                    for (slot in 0 until TIMELINE_SLOT_COUNT) {
                                        val slotMs = timelineStartMs + slot * 30L * 60_000L
                                        Box(
                                            modifier = Modifier.width(slotWidthDp),
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            Text(
                                                text = timeFmt.format(Date(slotMs)),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = TvTextSecondary,
                                                    fontFeatureSettings = "tnum",
                                                    fontSize = if (isCompactHeight) 9.sp else 10.5.sp,
                                                ),
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 7 channel rows + thin crimson NOW line (no scrolling)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clipToBounds(),
                        ) {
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
                                    val isSelectedCh = ch.id == activeChannel?.id
                                    val chProgs = remember(ch.rawName, ch.tvgId, epgByMatchKey, settings.epgEnabled) {
                                        programmesFor(ch)
                                    }
                                    GuideChannelRow(
                                        channel = ch,
                                        focusRequester = rowFocusRequesters.getOrPut(ch.id) { FocusRequester() },
                                        programmes = chProgs,
                                        isSelected = isSelectedCh,
                                        cleanChannelNames = settings.cleanChannelNames,
                                        useRuntimeLogoLibrary = settings.useRuntimeLogoLibrary,
                                        channelColWidth = channelColWidth,
                                        rowHeight = gridRowHeight,
                                        timelineStartMs = timelineStartMs,
                                        timelineWidthDp = timelineWidthDp,
                                        minuteWidthDp = minuteWidthDp,
                                        nowMs = nowMs,
                                        timelineScroll = timelineScroll,
                                        isRtl = isRtl,
                                        isCompact = isCompactHeight,
                                        timeFmt = timeFmt,
                                        epgLoading = epgLoading,
                                        epgConfigured = epgConfigured,
                                        onFocus = { onFocusChannel(ch) },
                                        onWatch = { onWatchChannel(ch) },
                                    )
                                }
                            }

                            // Thin crimson (#E11D2E) vertical NOW line with small dot at ruler
                            if (settings.epgEnabled) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(start = channelColWidth + colGap)
                                        .clipToBounds(),
                                ) {
                                    Canvas(
                                        modifier = Modifier
                                            .width(timelineWidthDp)
                                            .fillMaxHeight()
                                            .testTag("guide_now_line")
                                            .graphicsLayer {
                                                translationX = if (isRtl) timelineScroll.value.toFloat() else -timelineScroll.value.toFloat()
                                            },
                                    ) {
                                        val x = if (isRtl) size.width - nowOffsetDp.toPx() else nowOffsetDp.toPx()
                                        val dotRadius = if (isCompactHeight) 3.dp.toPx() else 4.dp.toPx()
                                        drawLine(
                                            color = TvMarkCrimson,
                                            start = Offset(x, dotRadius),
                                            end = Offset(x, size.height),
                                            strokeWidth = 1.6.dp.toPx(),
                                        )
                                        drawCircle(
                                            color = TvMarkCrimson,
                                            radius = dotRadius,
                                            center = Offset(x, dotRadius),
                                        )
                                    }
                                }
                            }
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
        categories.forEach { cat ->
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
                    text = localizedCategoryLabel(cat),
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

@Composable
private fun GuideChannelRow(
    channel: Channel,
    focusRequester: FocusRequester? = null,
    programmes: List<Programme>,
    isSelected: Boolean,
    cleanChannelNames: Boolean,
    useRuntimeLogoLibrary: Boolean,
    channelColWidth: Dp,
    rowHeight: Dp,
    timelineStartMs: Long,
    timelineWidthDp: Dp,
    minuteWidthDp: Float,
    nowMs: Long,
    timelineScroll: androidx.compose.foundation.ScrollState,
    isRtl: Boolean,
    isCompact: Boolean,
    timeFmt: SimpleDateFormat,
    epgLoading: Boolean = false,
    epgConfigured: Boolean = true,
    onFocus: () -> Unit,
    onWatch: () -> Unit,
) {
    var rowFocused by remember { mutableStateOf(false) }
    val highlight = isSelected || rowFocused
    val displayTitle = remember(channel.rawName, cleanChannelNames) {
        NameCleaner.displayName(channel.rawName, cleanChannelNames)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Clean channel cell: [001] [Logo] [Channel Name] — NO per-row progress sliver
        Row(
            modifier = Modifier
                .width(channelColWidth)
                .fillMaxHeight()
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
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp),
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

        Spacer(modifier = Modifier.width(8.dp))

        // Programme blocks sized to exact duration, GPU-synced to top ruler scroll
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clipToBounds(),
        ) {
            Box(
                modifier = Modifier
                    .width(timelineWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = if (isRtl) timelineScroll.value.toFloat() else -timelineScroll.value.toFloat()
                    },
            ) {
                val visible = remember(programmes, timelineStartMs) {
                    val windowEnd = timelineStartMs + TIMELINE_WINDOW_MINUTES * 60_000L
                    programmes.filter { it.endMs > timelineStartMs && it.startMs < windowEnd }
                }
                if (visible.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .tvPanelCanvas(
                                cornerRadius = 8.dp,
                                fillColor = TvCardSubtle,
                                borderColor = TvBorderMuted,
                            )
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        // No programme data for this channel: say so plainly. A cell that reads
                        // "Live - <channel name>" looks like a programme and is not one.
                        Text(
                            text = when {
                                epgLoading -> tr(R.string.guide_loading)
                                !epgConfigured -> tr(R.string.guide_no_source)
                                else -> tr(R.string.guide_no_programme_data)
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TvTextMuted,
                                fontSize = if (isCompact) 9.5.sp else 11.sp,
                            ),
                            maxLines = 1,
                        )
                    }
                } else {
                    visible.forEach { prog ->
                        val clampedStart = maxOf(prog.startMs, timelineStartMs)
                        val windowEnd = timelineStartMs + TIMELINE_WINDOW_MINUTES * 60_000L
                        val clampedEnd = minOf(prog.endMs, windowEnd)
                        val offsetMin = (clampedStart - timelineStartMs) / 60_000f
                        val durMin = ((clampedEnd - clampedStart) / 60_000f).coerceAtLeast(18f)
                        val isLiveNow = nowMs >= prog.startMs && nowMs < prog.endMs
                        val progHighlight = highlight && isLiveNow
                        var progFocused by remember { mutableStateOf(false) }

                        Box(
                            modifier = Modifier
                                .padding(start = (offsetMin * minuteWidthDp).dp)
                                .width((durMin * minuteWidthDp - 4f).coerceAtLeast(52f).dp)
                                .fillMaxHeight()
                                .tvInteractive(
                                    focused = progFocused,
                                    focusScale = 1.01f,
                                    onFocusChange = {
                                        progFocused = it
                                        if (it) onFocus()
                                    },
                                    onClick = {
                                        onFocus()
                                        onWatch()
                                    },
                                )
                                .tvPanelCanvas(
                                    cornerRadius = 8.dp,
                                    fillBrush = if (progHighlight || progFocused) TvAccentFillSubtle else null,
                                    fillColor = TvCardSubtle,
                                    borderColor = TvBorderSubtle,
                                    useGradientBorder = progHighlight || progFocused,
                                    showGlow = progHighlight || progFocused,
                                    activeBorderWidth = 1.6.dp,
                                )
                                .padding(horizontal = 9.dp, vertical = if (isCompact) 1.dp else 3.dp)
                                .clipToBounds(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(if (isCompact) 0.5.dp else 1.5.dp, Alignment.CenterVertically),
                            ) {
                                Text(
                                    text = prog.title,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = if (progHighlight || progFocused) TvTextPrimary else TvTextSecondary,
                                        fontSize = if (isCompact) 9.sp else 11.sp,
                                        lineHeight = if (isCompact) 10.5.sp else 12.5.sp,
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${timeFmt.format(Date(prog.startMs))} - ${timeFmt.format(Date(prog.endMs))}",
                                    modifier = if (isLiveNow) {
                                        Modifier.testTag("guide_live_prog_time_${channel.number}")
                                    } else {
                                        Modifier
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TvTextMuted,
                                        fontSize = if (isCompact) 7.5.sp else 9.sp,
                                        lineHeight = if (isCompact) 9.sp else 11.sp,
                                        fontFeatureSettings = "tnum",
                                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
