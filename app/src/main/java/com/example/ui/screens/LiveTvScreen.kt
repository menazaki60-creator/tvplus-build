package com.example.ui.screens

import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppSettings
import com.example.data.Channel
import com.example.data.NameCleaner
import com.example.data.PlaybackUiState
import com.example.data.Programme
import com.example.data.TrackOption
import com.example.ui.components.TvMarkCrimson
import com.example.ui.components.ChannelLogoBadge
import com.example.ui.components.OptionMenuItem
import com.example.ui.components.OptionsMenuPanel
import com.example.ui.components.PlaybackControlBar
import com.example.ui.components.categoryAccentColor
import com.example.ui.components.rememberChannelOptionsItems
import com.example.ui.components.tvInteractive
import com.example.ui.components.tvPanelCanvas
import com.example.ui.i18n.localizedCategoryLabel
import com.example.ui.i18n.tr
import com.example.ui.theme.TvAccentFillSubtle
import com.example.ui.theme.TvBackground
import com.example.ui.theme.TvBackgroundDeep
import com.example.ui.theme.TvBorderMuted
import com.example.ui.theme.TvBorderSubtle
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvDotInactive
import com.example.ui.theme.TvGold
import com.example.ui.theme.TvLiveRed
import com.example.ui.theme.TvPanelDark
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import com.example.ui.theme.TvThemeController
import kotlinx.coroutines.delay

private val MOVE_TARGET_GROUPS = listOf(
    "Sports",
    "Movies",
    "Entertainment",
    "News",
    "Kids",
)

@Composable
fun LiveTvScreen(
    exoPlayer: ExoPlayer?,
    channels: List<Channel>,
    currentChannel: Channel?,
    currentProgramme: Programme?,
    nextProgramme: Programme? = null,
    thenProgramme: Programme? = null,
    playback: PlaybackUiState,
    settings: AppSettings,
    nowMs: Long,
    onSelectChannel: (Channel) -> Unit,
    onPreviousChannel: () -> Unit,
    onNextChannel: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleMultiView: () -> Unit,
    onFocusMultiViewSlot: (Int) -> Unit,
    onToggleFullscreen: () -> Unit,
    onSelectAudioTrack: (TrackOption) -> Unit,
    onSelectSubtitleTrack: (TrackOption?) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onHideChannel: (String) -> Unit = {},
    onMoveChannelToGroup: (String, String) -> Unit = { _, _ -> },
    onToggleRecord: (String) -> Unit = {},
    onRestartPlayback: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onBackToChannels: () -> Unit = {},
    onOpenTab: (com.example.data.NavTab) -> Unit = {},
    onOpenSearch: () -> Unit = {},
    recordingChannelIds: Set<String> = emptySet(),
    modifier: Modifier = Modifier,
) {
    var showChannelDrawer by remember { mutableStateOf(false) }
    var overlaySelectedGroup by remember { mutableStateOf("All") }
    var overlayFocusPane by remember { mutableIntStateOf(1) } // 0 = groups, 1 = channels
    var overlayGroupIndex by remember { mutableIntStateOf(0) }
    var overlayChannelIndex by remember { mutableIntStateOf(0) }

    var showSideOptions by remember { mutableStateOf(false) }
    var overlayActionChannel by remember { mutableStateOf<Channel?>(null) }
    var moveGroupChannel by remember { mutableStateOf<Channel?>(null) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    // Info bar over the picture: channel, programme and progress. It holds ten seconds, then
    // fades on its own; any key brings it back.
    var showZapBanner by remember { mutableStateOf(false) }
    var bannerShownAt by remember { mutableStateOf(0L) }
    LaunchedEffect(playback.zapEventId, currentChannel?.id) {
        if (currentChannel != null && !playback.isMultiView) {
            showZapBanner = true
            bannerShownAt = System.currentTimeMillis()
        }
    }
    LaunchedEffect(bannerShownAt) {
        if (bannerShownAt != 0L) {
            delay(settings.bannerSeconds * 1_000L)
            showZapBanner = false
        }
    }

    val overlayChannels = remember(channels, overlaySelectedGroup, settings.favoriteChannelIds) {
        when (overlaySelectedGroup) {
            "All" -> channels
            "Favourites" -> channels.filter { it.id in settings.favoriteChannelIds }
            else -> channels.filter { it.group.equals(overlaySelectedGroup, ignoreCase = true) }
        }
    }

    val overlayGroups = remember(channels) { listOf("All", "Favourites") + channels.map { it.group }.distinct() }
    val groupListState = rememberLazyListState()
    var menuIndex by remember { mutableStateOf(0) }
    val channelListState = rememberLazyListState()
    // The player consumes the arrow keys in its preview handler, so Compose never scrolls these
    // lists itself: the highlight moved while the list stayed put and the selection walked off the
    // bottom of the screen. Both columns now scroll whenever their own index changes.
    LaunchedEffect(overlayGroupIndex, showChannelDrawer) {
        if (showChannelDrawer) groupListState.keepItemVisible(overlayGroupIndex)
    }
    LaunchedEffect(overlayChannelIndex, overlaySelectedGroup, showChannelDrawer) {
        if (showChannelDrawer) channelListState.keepItemVisible(overlayChannelIndex)
    }
    val groupColumnFocus = remember { FocusRequester() }
    val channelColumnFocus = remember { FocusRequester() }
    val playerSurfaceFocus = remember { FocusRequester() }
    var okPressed by remember { mutableStateOf(false) }
    // Measured row heights; measured again when the font scale changes.
    val fontScale = LocalDensity.current.fontScale
    var groupRowPx by remember(fontScale) { mutableIntStateOf(0) }
    var channelRowPx by remember(fontScale) { mutableIntStateOf(0) }

    LaunchedEffect(showChannelDrawer) {
        if (showChannelDrawer) {
            // The drawer opens on the group column. The left/right pane switch was not reaching
            // the handler on his remote, so the groups were unreachable and every group looked
            // empty. OK on a group drops the focus into that group's channels.
            overlayFocusPane = 0
            overlayGroupIndex = overlayGroups.indexOf(overlaySelectedGroup).coerceAtLeast(0)
            val currentIdx = overlayChannels.indexOfFirst { it.id == currentChannel?.id }.coerceAtLeast(0)
            overlayChannelIndex = currentIdx
            if (overlayChannels.isNotEmpty()) {
                channelListState.scrollToItem(currentIdx.coerceIn(0, overlayChannels.lastIndex))
            }
            runCatching { groupColumnFocus.requestFocus() }
        } else {
            runCatching { playerSurfaceFocus.requestFocus() }
        }
    }

    LaunchedEffect(overlayFocusPane, showChannelDrawer) {
        if (showChannelDrawer && overlayActionChannel == null) {
            runCatching {
                when (overlayFocusPane) {
                    0 -> groupColumnFocus.requestFocus()
                    1 -> channelColumnFocus.requestFocus()
                    else -> playerSurfaceFocus.requestFocus()
                }
            }
        }
    }

    BackHandler(enabled = moveGroupChannel != null || overlayActionChannel != null || showSideOptions || showChannelDrawer || playback.isMultiView) {
        when {
            moveGroupChannel != null -> moveGroupChannel = null
            overlayActionChannel != null -> overlayActionChannel = null
            showSideOptions -> showSideOptions = false
            showChannelDrawer -> showChannelDrawer = false
            playback.isMultiView -> onBackToChannels()
        }
    }

    val progress = remember(currentProgramme, playback.positionMs, playback.durationMs, nowMs) {
        if (currentProgramme != null && currentProgramme.endMs > currentProgramme.startMs) {
            ((nowMs - currentProgramme.startMs).toFloat() / (currentProgramme.endMs - currentProgramme.startMs))
                .coerceIn(0f, 1f)
        } else if (playback.durationMs > 0L) {
            (playback.positionMs.toFloat() / playback.durationMs).coerceIn(0f, 1f)
        } else {
            0.35f
        }
    }

    // Translucent panel tint derived from active ThemeConfig so video always shows through
    val overlayPanelFill = remember(TvThemeController.current.config) {
        val base = TvThemeController.current.panelOpaque
        val alpha = (TvThemeController.current.config.panelAlpha * 0.78f).coerceIn(0.42f, 0.84f)
        base.copy(alpha = alpha)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .focusRequester(playerSurfaceFocus)
            // While the overlay is open this sees every key before any row can use it.
            // overlayFocusPane (0 groups, 1 channels, 2 menu card) is the only source of truth.
            .onPreviewKeyEvent { event ->
                if (!showChannelDrawer || overlayActionChannel != null || showSideOptions || moveGroupChannel != null) {
                    return@onPreviewKeyEvent false
                }
                val isOk = event.key == Key.DirectionCenter || event.key == Key.Enter || event.key == Key.NumPadEnter
                val isArrow = event.key == Key.DirectionLeft || event.key == Key.DirectionRight ||
                    event.key == Key.DirectionUp || event.key == Key.DirectionDown
                if (!isOk && !isArrow) return@onPreviewKeyEvent false
                val down = event.type == KeyEventType.KeyDown
                if (isOk) {
                    // Act on release, so a long press can be told apart from a click.
                    if (down) {
                        if (event.nativeKeyEvent.repeatCount == 0) {
                            okPressed = true
                        } else if (okPressed && overlayFocusPane == 1) {
                            okPressed = false
                            overlayChannels.getOrNull(overlayChannelIndex)?.let { overlayActionChannel = it }
                        }
                    } else if (okPressed) {
                        okPressed = false
                        when (overlayFocusPane) {
                            0 -> {
                                overlaySelectedGroup = overlayGroups[overlayGroupIndex.coerceIn(0, overlayGroups.lastIndex)]
                                overlayChannelIndex = 0
                                overlayFocusPane = 1
                            }
                            1 -> overlayChannels.getOrNull(overlayChannelIndex)?.let { onSelectChannel(it) }
                            else -> {
                                showChannelDrawer = false
                                if (menuIndex == 0) onOpenSearch()
                                else onOpenTab(com.example.data.NavTab.values()[menuIndex - 1])
                            }
                        }
                    }
                    return@onPreviewKeyEvent true
                }
                if (!down) return@onPreviewKeyEvent true
                // The layout is mirrored in right-to-left languages.
                val towardMenu = if (isRtl) Key.DirectionRight else Key.DirectionLeft
                when (event.key) {
                    Key.DirectionUp -> when (overlayFocusPane) {
                        0 -> overlayGroupIndex = (overlayGroupIndex - 1).coerceAtLeast(0)
                        1 -> overlayChannelIndex = (overlayChannelIndex - 1).coerceAtLeast(0)
                        else -> menuIndex = (menuIndex - 1).coerceAtLeast(0)
                    }
                    Key.DirectionDown -> when (overlayFocusPane) {
                        0 -> overlayGroupIndex = (overlayGroupIndex + 1).coerceAtMost(overlayGroups.lastIndex)
                        1 -> overlayChannelIndex = (overlayChannelIndex + 1).coerceAtMost(overlayChannels.lastIndex.coerceAtLeast(0))
                        else -> menuIndex = (menuIndex + 1).coerceAtMost(com.example.data.NavTab.values().size)
                    }
                    towardMenu -> when (overlayFocusPane) {
                        1 -> overlayFocusPane = 0
                        0 -> {
                            menuIndex = 0
                            overlayFocusPane = 2
                        }
                    }
                    else -> when (overlayFocusPane) {
                        2 -> overlayFocusPane = 0
                        0 -> if (overlayChannels.isNotEmpty()) overlayFocusPane = 1
                    }
                }
                true
            }
            .onKeyEvent { event ->
                val isOkKey = event.key == Key.DirectionCenter ||
                    event.key == Key.Enter ||
                    event.key == Key.NumPadEnter
                if (event.type == KeyEventType.KeyDown) {
                    // Any key brings the info bar back and restarts its five seconds, the same way
                    // a channel change does.
                    if (currentChannel != null && !playback.isMultiView) {
                        if (!showZapBanner) showZapBanner = true
                        bannerShownAt = System.currentTimeMillis()
                    }
                    when {
                        moveGroupChannel != null -> false
                        overlayActionChannel != null && (event.key == Key.Escape || event.key == Key.Back) -> {
                            overlayActionChannel = null
                            true
                        }
                        showSideOptions && (event.key == Key.Escape || event.key == Key.Back) -> {
                            showSideOptions = false
                            true
                        }
                        event.key == Key.Menu -> {
                            if (showChannelDrawer) {
                                val target = overlayChannels.getOrNull(overlayChannelIndex) ?: currentChannel
                                if (target != null) overlayActionChannel = target
                            } else {
                                showSideOptions = !showSideOptions
                            }
                            true
                        }
                        // Watching live fullscreen: long-press OK opens 7-row options; short OK opens translucent overlay;
                        // Up/Down change channel directly!
                        !showChannelDrawer && !showSideOptions && !playback.isMultiView -> {
                            when {
                                isOkKey && (event.nativeKeyEvent.isLongPress || event.nativeKeyEvent.repeatCount > 0) -> {
                                    showSideOptions = true
                                    true
                                }
                                isOkKey -> {
                                    showChannelDrawer = true
                                    true
                                }
                                // Down is the next channel in the list, the same direction the
                                // drawer moves. It was the other way round, so after a dead
                                // channel was skipped the next press walked straight back onto
                                // the channel it had just skipped away from.
                                event.key == Key.DirectionUp -> {
                                    onPreviousChannel()
                                    true
                                }
                                event.key == Key.DirectionDown -> {
                                    onNextChannel()
                                    true
                                }
                                // His spec: left opens the channel list, right opens options.
                                event.key == Key.DirectionLeft -> {
                                    showChannelDrawer = true
                                    true
                                }
                                event.key == Key.DirectionRight -> {
                                    showSideOptions = true
                                    true
                                }
                                else -> false
                            }
                        }
                        playback.isMultiView && !showSideOptions && !showChannelDrawer -> {
                            val cur = playback.focusedMultiViewSlot.coerceIn(0, 3)
                            when (event.key) {
                                Key.DirectionRight -> {
                                    onFocusMultiViewSlot(if (cur % 2 == 0) cur + 1 else cur)
                                    true
                                }
                                Key.DirectionLeft -> {
                                    onFocusMultiViewSlot(if (cur % 2 == 1) cur - 1 else cur)
                                    true
                                }
                                Key.DirectionDown -> {
                                    onFocusMultiViewSlot(if (cur < 2) cur + 2 else cur)
                                    true
                                }
                                Key.DirectionUp -> {
                                    onFocusMultiViewSlot(if (cur >= 2) cur - 2 else cur)
                                    true
                                }
                                Key.Escape, Key.Back -> {
                                    onBackToChannels()
                                    true
                                }
                                else -> false
                            }
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .focusable()
            .then(
                if (playback.isFullscreen) {
                    // Fullscreen: the picture is the screen, so no rounded card and no border.
                    Modifier.background(TvBackgroundDeep)
                } else {
                    Modifier
                        .tvPanelCanvas(
                            cornerRadius = 18.dp,
                            fillColor = TvBackgroundDeep,
                            borderColor = TvBorderSubtle,
                        )
                        .clip(RoundedCornerShape(18.dp))
                },
            ),
    ) {
        if (playback.isMultiView) {
            MultiViewGrid(
                channels = channels.take(4),
                focusedSlot = playback.focusedMultiViewSlot,
                cleanChannelNames = settings.cleanChannelNames,
                useRuntimeLogoLibrary = settings.useRuntimeLogoLibrary,
                exoPlayer = exoPlayer,
                onSelectSlot = { slot, ch ->
                    onFocusMultiViewSlot(slot)
                    if (ch != null) onSelectChannel(ch)
                },
                onFocusSlot = onFocusMultiViewSlot,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 60.dp, bottom = 8.dp),
            )
        } else {
            val thumbRes = currentChannel?.thumbnailRes?.takeIf { it != 0 } ?: R.drawable.img_hero_solaris
            val previewPainter = if (LocalInspectionMode.current) painterResource(thumbRes) else null

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("live_video_surface")
                    .tvInteractive(
                        focused = false,
                        focusScale = 1f,
                        onLongClick = { showSideOptions = true },
                        onClick = { showChannelDrawer = !showChannelDrawer },
                    ),
            ) {
                if (LocalInspectionMode.current) {
                    AsyncImage(
                        model = thumbRes,
                        contentDescription = currentChannel?.rawName,
                        placeholder = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                )
                                useController = false
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                player = exoPlayer
                            }
                        },
                        update = { view ->
                            if (view.player !== exoPlayer) view.player = exoPlayer
                            // A SurfaceView is its own layer: while it is connecting it would paint
                            // black over the brand plus. Hide it until the player has a picture.
                            view.visibility = if (playback.isBuffering) View.INVISIBLE else View.VISIBLE
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    DisposableEffect(Unit) {
                        onDispose { /* Lifecycle managed by ViewModel */ }
                    }
                }
            }

            // Flat translucent vignette for crisp controls readability
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TvBackground.copy(alpha = 0.28f)),
            )
        }

        // Top zap / status overlay bar. Same state as the card underneath: it comes up when the
        // channel changes or a key is pressed, and goes away five seconds later. It used to be
        // drawn unconditionally, so the back button, the number, the logo and the two icons sat
        // over the picture the whole time he was watching.
        AnimatedVisibility(
            visible = showZapBanner,
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("player_back_to_channels_button")
                        .tvPanelCanvas(
                            cornerRadius = 12.dp,
                            fillColor = TvPanelDark,
                            borderColor = TvBorderSubtle,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(onClick = onBackToChannels) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = tr(R.string.cd_back_to_channels),
                            tint = TvTextPrimary,
                        )
                    }
                }
                if (currentChannel != null) {
                    Row(
                        modifier = Modifier
                            .tvPanelCanvas(
                                cornerRadius = 14.dp,
                                fillColor = TvPanelDark,
                                borderColor = TvBorderSubtle,
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(TvLiveRed),
                        )
                        Text(
                            text = currentChannel.number.toString().padStart(3, '0'),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = TvCyan,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                        ChannelLogoBadge(
                            channel = currentChannel,
                            useRuntimeLogoLibrary = settings.useRuntimeLogoLibrary,
                            width = 40.dp,
                            height = 22.dp,
                        )
                        Column {
                            Text(
                                text = NameCleaner.displayName(currentChannel.rawName, settings.cleanChannelNames),
                                style = MaterialTheme.typography.titleMedium.copy(color = TvTextPrimary),
                                maxLines = 1,
                            )
                            Text(
                                text = currentProgramme?.title
                                    ?: "${currentChannel.resolution} ${currentChannel.frameRate} • ${currentChannel.audioSpec}",
                                style = MaterialTheme.typography.labelSmall.copy(color = TvTextSecondary),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        val hopDisplay = playback.hopStatus?.let { tr(it.resId, *it.args.toTypedArray()) }
                            ?: playback.hopStatusMessage
                        hopDisplay?.let { msg ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(TvLiveRed.copy(alpha = 0.28f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.labelSmall.copy(color = TvTextPrimary),
                                )
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                // Settings, reachable from the player without the long-press menu. Same size and
                // treatment as the two buttons beside it; nothing else in this row changes.
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("live_settings_button")
                        .tvPanelCanvas(
                            cornerRadius = 12.dp,
                            fillColor = TvPanelDark,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = tr(R.string.settings_title),
                            tint = TvTextPrimary,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("live_channels_drawer_button")
                        .tvPanelCanvas(
                            cornerRadius = 12.dp,
                            fillColor = TvPanelDark,
                            useGradientBorder = showChannelDrawer,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(onClick = {
                        showChannelDrawer = !showChannelDrawer
                        if (!showChannelDrawer) {
                            showSideOptions = false
                            overlayActionChannel = null
                        }
                    }) {
                        Icon(
                            imageVector = if (showChannelDrawer) Icons.Rounded.Close else Icons.Rounded.Menu,
                            contentDescription = tr(R.string.cd_channel_list),
                            tint = if (showChannelDrawer) TvCyan else TvTextPrimary,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("live_options_menu_button")
                        .tvPanelCanvas(
                            cornerRadius = 12.dp,
                            fillColor = TvPanelDark,
                            useGradientBorder = showSideOptions,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(onClick = { showSideOptions = !showSideOptions }) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = tr(R.string.cd_options_menu),
                            tint = if (showSideOptions) TvCyan else TvTextPrimary,
                        )
                    }
                }
            }
        }
        }

        // While a channel connects the screen shows whatever the player has. No spinning brand
        // mark over the picture: he does not want one.

        // Error pill if max 3 dead-channel hops exceeded
        val errDisplay = playback.errorMsg?.let { tr(it.resId, *it.args.toTypedArray()) }
            ?: playback.errorMessage
        errDisplay?.let { err ->
            // A dead stream names the channel that failed and offers the way back, instead of
            // a spinner that never ends or a bare line of text.
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .tvPanelCanvas(
                        cornerRadius = 14.dp,
                        fillColor = TvPanelDark,
                        borderColor = TvLiveRed.copy(alpha = 0.7f),
                    )
                    .padding(horizontal = 22.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                currentChannel?.let { ch ->
                    Text(
                        text = NameCleaner.displayName(ch.rawName, settings.cleanChannelNames),
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = TvTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall.copy(color = TvTextSecondary),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .testTag("player_retry_button")
                        .tvInteractive(
                            focused = false,
                            focusScale = 1.02f,
                            onClick = onRestartPlayback,
                        )
                        .tvPanelCanvas(
                            cornerRadius = 10.dp,
                            fillBrush = TvAccentFillSubtle,
                            borderColor = TvLiveRed.copy(alpha = 0.55f),
                        )
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = tr(R.string.action_retry),
                        style = MaterialTheme.typography.labelLarge.copy(color = TvTextPrimary),
                    )
                }
            }
        }

        // Translucent two-column overlay over STILL-PLAYING video (groups left, channels right)
        AnimatedVisibility(
            visible = showChannelDrawer && !playback.isMultiView,
            enter = fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.92f),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 14.dp, top = 72.dp, bottom = 108.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .testTag("fullscreen_live_overlay"),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // MENU CARD: floating icon pill; Left from the groups moves onto it
                Column(
                    modifier = Modifier.align(Alignment.CenterVertically)
                        .clip(RoundedCornerShape(28.dp)).background(Color(0xF2101014)).padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(50))
                            .background(if (overlayFocusPane == 2 && menuIndex == 0) TvMarkCrimson else Color.Transparent)
                            .padding(10.dp),
                    ) {
                        androidx.compose.material3.Icon(
                            imageVector = androidx.compose.material.icons.Icons.Rounded.Search,
                            contentDescription = "Search",
                            tint = Color.White,
                            modifier = Modifier.width(24.dp).height(24.dp),
                        )
                    }
                    com.example.data.NavTab.values().forEachIndexed { index, tab ->
                        val selected = overlayFocusPane == 2 && index + 1 == menuIndex
                        Box(
                            modifier = Modifier.clip(RoundedCornerShape(50))
                                .background(if (selected) TvMarkCrimson else Color.Transparent).padding(10.dp),
                        ) {
                            androidx.compose.material3.Icon(
                                imageVector = when (tab) {
                                    com.example.data.NavTab.LIVE_TV -> androidx.compose.material.icons.Icons.Rounded.LiveTv
                                    com.example.data.NavTab.MOVIES -> androidx.compose.material.icons.Icons.Rounded.Movie
                                    com.example.data.NavTab.SERIES -> androidx.compose.material.icons.Icons.Rounded.VideoLibrary
                                    com.example.data.NavTab.SETTINGS -> androidx.compose.material.icons.Icons.Rounded.Settings
                                },
                                contentDescription = tab.label,
                                tint = Color.White,
                                modifier = Modifier.width(24.dp).height(24.dp),
                            )
                        }
                    }
                }

                // LEFT COLUMN: Groups LazyColumn
                LazyColumn(
                    state = groupListState,
                    modifier = Modifier
                        .width(172.dp)
                        .wholeRows(groupRowPx, 4.dp, inset = 20.dp)
                        .testTag("overlay_groups_column")
                        .focusRequester(groupColumnFocus)
                        .tvPanelCanvas(
                            cornerRadius = 16.dp,
                            fillColor = overlayPanelFill,
                            borderColor = TvBorderSubtle,
                            useGradientBorder = overlayFocusPane == 0,
                        )
                        .scrollThumb(groupListState, TvTextSecondary.copy(alpha = 0.7f))
                        // No content padding: rows scrolled into it would show as slices.
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(overlayGroups, key = { _, grp -> grp }) { idx, grp ->
                        val active = grp == overlaySelectedGroup
                        val focused = overlayFocusPane == 0 && idx == overlayGroupIndex
                        val accent = when (grp) {
                            "All" -> TvCyan
                            "Favourites" -> TvGold
                            else -> categoryAccentColor(grp)
                        }
                        val count = when (grp) {
                            "All" -> channels.size
                            "Favourites" -> channels.count { it.id in settings.favoriteChannelIds }
                            else -> channels.count { it.group.equals(grp, ignoreCase = true) }
                        }
                        // Real focus follows the index, so a key press cannot move the highlight
                        // without the focus going with it, or the other way round.
                        val rowFocus = remember { FocusRequester() }
                        LaunchedEffect(focused) { if (focused) runCatching { rowFocus.requestFocus() } }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                // Every row takes the tallest row's height, so a whole number of them fits.
                                .heightIn(min = with(LocalDensity.current) { groupRowPx.toDp() })
                                .onSizeChanged { if (it.height > groupRowPx) groupRowPx = it.height }
                                .testTag("overlay_group_${grp.lowercase()}")
                                .focusRequester(rowFocus)
                                .tvInteractive(
                                    focused = focused,
                                    focusScale = 1.02f,
                                    onFocusChange = {
                                        if (it) {
                                            overlayFocusPane = 0
                                            overlayGroupIndex = idx
                                        }
                                    },
                                    onClick = {
                                        overlayFocusPane = 0
                                        overlayGroupIndex = idx
                                        overlaySelectedGroup = grp
                                        overlayChannelIndex = 0
                                    },
                                )
                                .then(
                                    if (active || focused) {
                                        Modifier.tvPanelCanvas(
                                            cornerRadius = 11.dp,
                                            fillBrush = TvAccentFillSubtle,
                                            useGradientBorder = true,
                                            showGlow = focused,
                                            activeBorderWidth = 1.3.dp,
                                        )
                                    } else {
                                        Modifier.tvPanelCanvas(
                                            cornerRadius = 11.dp,
                                            fillColor = TvSurface.copy(alpha = 0.25f),
                                            borderColor = TvBorderMuted,
                                            borderWidth = 0.75.dp,
                                        )
                                    },
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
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
                                        color = if (active || focused) TvTextPrimary else TvTextSecondary,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        fontSize = 12.sp,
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

                // RIGHT COLUMN: Channels LazyColumn (number, cached runtime logo, name)
                LazyColumn(
                    state = channelListState,
                    modifier = Modifier
                        .width(292.dp)
                        .wholeRows(channelRowPx, 5.dp, inset = 20.dp)
                        .testTag("overlay_channels_column")
                        .focusRequester(channelColumnFocus)
                        .tvPanelCanvas(
                            cornerRadius = 16.dp,
                            fillColor = overlayPanelFill,
                            borderColor = TvBorderSubtle,
                            useGradientBorder = overlayFocusPane == 1,
                        )
                        .scrollThumb(channelListState, TvTextSecondary.copy(alpha = 0.7f))
                        // No content padding: rows scrolled into it would show as slices.
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    itemsIndexed(overlayChannels, key = { _, ch -> ch.id }) { idx, ch ->
                        val active = ch.id == currentChannel?.id
                        val focused = overlayFocusPane == 1 && idx == overlayChannelIndex
                        val displayName = remember(ch.rawName, settings.cleanChannelNames) {
                            NameCleaner.displayName(ch.rawName, settings.cleanChannelNames)
                        }
                        val rowFocus = remember { FocusRequester() }
                        LaunchedEffect(focused) { if (focused) runCatching { rowFocus.requestFocus() } }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                // Every row takes the tallest row's height, so a whole number of them fits.
                                .heightIn(min = with(LocalDensity.current) { channelRowPx.toDp() })
                                .onSizeChanged { if (it.height > channelRowPx) channelRowPx = it.height }
                                .testTag("overlay_channel_row_${ch.number}")
                                .focusRequester(rowFocus)
                                .tvInteractive(
                                    focused = focused,
                                    focusScale = 1.015f,
                                    onFocusChange = {
                                        if (it) {
                                            overlayFocusPane = 1
                                            overlayChannelIndex = idx
                                        }
                                    },
                                    onLongClick = { overlayActionChannel = ch },
                                    onClick = {
                                        overlayFocusPane = 1
                                        overlayChannelIndex = idx
                                        onSelectChannel(ch)
                                    },
                                )
                                .tvPanelCanvas(
                                    cornerRadius = 11.dp,
                                    fillBrush = if (active || focused) TvAccentFillSubtle else null,
                                    fillColor = TvSurface.copy(alpha = 0.30f),
                                    useGradientBorder = active || focused,
                                    showGlow = focused,
                                    borderColor = TvBorderMuted,
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = ch.number.toString().padStart(3, '0'),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (active || focused) TvCyan else TvTextMuted,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                            ChannelLogoBadge(
                                channel = ch,
                                useRuntimeLogoLibrary = settings.useRuntimeLogoLibrary,
                                width = 38.dp,
                                height = 22.dp,
                            )
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (active || focused) TvTextPrimary else TvTextSecondary,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (ch.id in settings.favoriteChannelIds) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = tr(R.string.opt_favourite),
                                    tint = TvGold,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Long-press OK channel actions menu in overlay: Favourite, Hide, Move to group
        AnimatedVisibility(
            visible = overlayActionChannel != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            overlayActionChannel?.let { target ->
                val isFav = target.id in settings.favoriteChannelIds
                val favLabel = tr(if (isFav) R.string.opt_remove_favourite else R.string.opt_favourite)
                val pillLabel = tr(if (isFav) R.string.on else R.string.off)
                val hideLabel = tr(R.string.opt_hide)
                val moveLabel = tr(R.string.opt_move_to_group)
                val actionItems = remember(target, isFav, favLabel, pillLabel, hideLabel, moveLabel) {
                    listOf(
                        OptionMenuItem(
                            id = "fav",
                            label = favLabel,
                            icon = Icons.Rounded.Star,
                            trailingPill = pillLabel,
                            trailingPillAccent = if (isFav) TvCyan else null,
                        ),
                        OptionMenuItem(
                            id = "hide",
                            label = hideLabel,
                            icon = Icons.Rounded.VisibilityOff,
                        ),
                        OptionMenuItem(
                            id = "move_group",
                            label = moveLabel,
                            icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                            trailingPill = target.group,
                        ),
                    )
                }
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(TvBackgroundDeep.copy(alpha = 0.55f))
                            .tvInteractive(
                                focused = false,
                                focusScale = 1f,
                                onClick = { overlayActionChannel = null },
                            ),
                    )
                    OptionsMenuPanel(
                        items = actionItems,
                        onDismiss = { overlayActionChannel = null },
                        onSelect = { id ->
                            overlayActionChannel = null
                            when (id) {
                                "fav" -> onToggleFavorite(target.id)
                                "hide" -> onHideChannel(target.id)
                                "move_group" -> moveGroupChannel = target
                            }
                        },
                        modifier = Modifier
                            .testTag("overlay_channel_actions_panel")
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
            }
        }

        // Reference floating 7-row Channel Options Panel over dimmed player
        AnimatedVisibility(
            visible = showSideOptions && currentChannel != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            currentChannel?.let { ch ->
                val isFav = ch.id in settings.favoriteChannelIds
                val isRec = ch.id in recordingChannelIds
                val progTitle = currentProgramme?.title ?: tr(R.string.group_live_format, ch.group)
                val items = rememberChannelOptionsItems(
                    programmeTitle = progTitle,
                    isFavorite = isFav,
                    isRecording = isRec,
                    isMuted = playback.isMuted,
                    isMultiView = playback.isMultiView,
                )
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(TvBackgroundDeep.copy(alpha = 0.65f))
                            .tvInteractive(
                                focused = false,
                                focusScale = 1f,
                                onClick = { showSideOptions = false },
                            ),
                    )
                    OptionsMenuPanel(
                        items = items,
                        onDismiss = { showSideOptions = false },
                        onSelect = { id ->
                            showSideOptions = false
                            when (id) {
                                "info" -> Unit
                                "favorite" -> onToggleFavorite(ch.id)
                                "record" -> onToggleRecord(ch.id)
                                "multiview" -> onToggleMultiView()
                                "mute" -> onToggleMute()
                                "restart" -> onRestartPlayback()
                                "settings" -> onOpenSettings()
                            }
                        },
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
            }
        }

        if (playback.isBuffering && !playback.isMultiView) {
            com.example.ui.components.TvPlusListLoader(
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 36.dp, bottom = 46.dp),
            )
        }

        // Channel banner: logo tile, current programme with progress, then the next one. 5 seconds.
        AnimatedVisibility(
            visible = showZapBanner && !showChannelDrawer && currentChannel != null && !playback.isMultiView,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp),
        ) {
            currentChannel?.let { ch ->
                val name = remember(ch.rawName, settings.cleanChannelNames) {
                    NameCleaner.displayName(ch.rawName, settings.cleanChannelNames)
                }
                val clock = android.text.format.DateFormat.getTimeFormat(LocalContext.current)
                fun at(ms: Long) = clock.format(java.util.Date(ms))
                Column(
                    modifier = Modifier.widthIn(max = 620.dp).testTag("channel_change_banner"),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(116.dp)
                            .clip(RoundedCornerShape(18.dp)).background(Color(0xF2101014)),
                    ) {
                        Column(
                            modifier = Modifier.width(132.dp).fillMaxHeight().background(Color(0xFFF4F4F6)),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            ChannelLogoBadge(
                                channel = ch,
                                useRuntimeLogoLibrary = settings.useRuntimeLogoLibrary,
                                width = 96.dp,
                                height = 60.dp,
                            )
                            Text(
                                ch.number.toString().padStart(3, '0'),
                                style = MaterialTheme.typography.titleMedium.copy(color = Color(0xFF15151A)),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight().padding(start = 16.dp, end = 60.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(name, style = MaterialTheme.typography.labelLarge.copy(color = TvCyan), maxLines = 1)
                            // Three one-line rows inside the card's existing height: the current
                            // programme, the next one and the one after it, each labelled.
                            currentProgramme?.let { p ->
                                BannerProgrammeRow("Now", at(p.startMs), p.title, accent = true)
                            }
                            nextProgramme?.let { n ->
                                BannerProgrammeRow("Next", at(n.startMs), n.title)
                            }
                            thenProgramme?.let { t ->
                                BannerProgrammeRow("Then", at(t.startMs), t.title)
                            }
                            if (currentProgramme != null) {
                                Box(
                                    Modifier.padding(top = 8.dp).fillMaxWidth().height(4.dp)
                                        .background(Color(0xFF2E2E36)),
                                ) {
                                    Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(TvCyan))
                                }
                            }
                        }
                    }
                    // The plus from the TV+ mark, over the top right corner as if it holds the card.
                    Box(
                        modifier = Modifier.offset(x = 22.dp, y = (-22).dp).size(64.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.width(22.dp).fillMaxHeight().background(TvMarkCrimson))
                        Box(Modifier.fillMaxWidth().height(22.dp).background(TvMarkCrimson))
                    }
                    }
                }
            }
        }
    }

    // Move to group dialog triggered from overlay channel long-press actions
    moveGroupChannel?.let { target ->
        val displayName = NameCleaner.displayName(target.rawName, settings.cleanChannelNames)
        AlertDialog(
            onDismissRequest = { moveGroupChannel = null },
            containerColor = TvSurface,
            titleContentColor = TvTextPrimary,
            title = { Text(tr(R.string.move_dialog_title, displayName)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MOVE_TARGET_GROUPS.forEach { grp ->
                        val isCurrent = target.group.equals(grp, ignoreCase = true)
                        val grpLabel = localizedCategoryLabel(grp)
                        TextButton(
                            onClick = {
                                onMoveChannelToGroup(target.id, grp)
                                moveGroupChannel = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("move_group_option_${grp.lowercase()}"),
                        ) {
                            Text(
                                text = if (isCurrent) tr(R.string.current_group_format, grpLabel) else grpLabel,
                                color = if (isCurrent) TvCyan else TvTextPrimary,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveGroupChannel = null }) {
                    Text(tr(R.string.cancel), color = TvTextSecondary)
                }
            },
        )
    }

    if (showAudioDialog) {
        TrackPickerDialog(
            title = tr(R.string.audio_tracks_title),
            options = playback.audioTracks,
            includeOffOption = false,
            onSelect = { opt ->
                if (opt != null) onSelectAudioTrack(opt)
                showAudioDialog = false
            },
            onDismiss = { showAudioDialog = false },
        )
    }
    if (showSubtitleDialog) {
        TrackPickerDialog(
            title = tr(R.string.subtitles_title),
            options = playback.subtitleTracks,
            includeOffOption = true,
            onSelect = { opt ->
                onSelectSubtitleTrack(opt)
                showSubtitleDialog = false
            },
            onDismiss = { showSubtitleDialog = false },
        )
    }
}

/**
 * One line of the channel banner: label, start time, title. Sized to a fixed 22dp so the three
 * rows (Now, Next, Then) fit inside the card without making it taller than it is today.
 */
@Composable
private fun BannerProgrammeRow(label: String, time: String, title: String, accent: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth().height(22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                color = if (accent) TvCyan else Color(0xFFA8A8B2),
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
            modifier = Modifier.width(40.dp),
        )
        Text(
            text = time,
            style = MaterialTheme.typography.labelMedium.copy(
                color = Color(0xFFA8A8B2),
                fontFeatureSettings = "tnum",
            ),
            maxLines = 1,
            modifier = Modifier.width(58.dp),
        )
        Text(
            text = title,
            style = (if (accent) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium)
                .copy(color = Color.White),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun MultiViewGrid(
    channels: List<Channel>,
    focusedSlot: Int,
    cleanChannelNames: Boolean,
    useRuntimeLogoLibrary: Boolean,
    exoPlayer: ExoPlayer?,
    onSelectSlot: (Int, Channel?) -> Unit,
    onFocusSlot: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .padding(horizontal = 12.dp)
            .testTag("multiview_grid")
            .tvPanelCanvas(
                cornerRadius = 18.dp,
                fillColor = TvPanelDark,
                borderColor = TvBorderSubtle,
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (row in 0..1) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                for (col in 0..1) {
                    val slot = row * 2 + col
                    val ch = channels.getOrNull(slot)
                    val isFocusedSlot = slot == focusedSlot
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("multiview_tile_$slot")
                            .tvInteractive(
                                focused = isFocusedSlot,
                                focusScale = 1.012f,
                                onFocusChange = { if (it) onFocusSlot(slot) },
                                onClick = { onSelectSlot(slot, ch) },
                            )
                            .tvPanelCanvas(
                                cornerRadius = 14.dp,
                                fillColor = TvBackgroundDeep,
                                borderColor = Color(0x28E2E8F0),
                                useGradientBorder = isFocusedSlot,
                                showGlow = isFocusedSlot,
                                activeBorderWidth = 2.dp,
                            )
                            .clip(RoundedCornerShape(14.dp)),
                    ) {
                        if (ch != null) {
                            val thumbRes = ch.thumbnailRes.takeIf { it != 0 } ?: R.drawable.img_hero_solaris
                            val previewPainter = if (LocalInspectionMode.current) painterResource(thumbRes) else null
                            if (isFocusedSlot && !LocalInspectionMode.current && exoPlayer != null) {
                                AndroidView(
                                    factory = { ctx ->
                                        PlayerView(ctx).apply {
                                            useController = false
                                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                            player = exoPlayer
                                        }
                                    },
                                    update = { if (it.player !== exoPlayer) it.player = exoPlayer },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                AsyncImage(
                                    model = thumbRes,
                                    contentDescription = NameCleaner.displayName(ch.rawName, cleanChannelNames),
                                    placeholder = previewPainter,
                                    error = previewPainter,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0x330B0B0D)),
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                                    .clip(RoundedCornerShape(50.dp))
                                    .background(TvPanelDark)
                                    .border(0.75.dp, TvBorderSubtle, RoundedCornerShape(50.dp))
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = ch.number.toString().padStart(3, '0'),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (isFocusedSlot) TvCyan else TvTextSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                                ChannelLogoBadge(
                                    channel = ch,
                                    useRuntimeLogoLibrary = useRuntimeLogoLibrary,
                                    width = 28.dp,
                                    height = 16.dp,
                                )
                                Text(
                                    text = NameCleaner.displayName(ch.rawName, cleanChannelNames),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = TvTextPrimary,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Videocam,
                                contentDescription = tr(R.string.cd_empty_multiview_slot),
                                tint = Color(0x4D94A3B8),
                                modifier = Modifier
                                    .size(34.dp)
                                    .align(Alignment.Center)
                                    .testTag("multiview_empty_icon_$slot"),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (isFocusedSlot) TvLiveRed else TvDotInactive)
                                .testTag("multiview_dot_$slot"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackPickerDialog(
    title: String,
    options: List<TrackOption>,
    includeOffOption: Boolean,
    onSelect: (TrackOption?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TvSurface,
        titleContentColor = TvTextPrimary,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (includeOffOption) {
                    TextButton(onClick = { onSelect(null) }, modifier = Modifier.fillMaxWidth()) {
                        Text(tr(R.string.off), color = TvTextSecondary)
                    }
                }
                if (options.isEmpty()) {
                    Text(
                        text = tr(R.string.default_track_active),
                        style = MaterialTheme.typography.bodyMedium.copy(color = TvTextMuted),
                    )
                } else {
                    options.forEach { opt ->
                        TextButton(onClick = { onSelect(opt) }, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = if (opt.selected) "● ${opt.label}" else opt.label,
                                color = if (opt.selected) TvCyan else TvTextPrimary,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(tr(R.string.close), color = TvCyan) }
        },
    )
}

// Scroll a lazy column just enough to bring one row back inside the window. Scroll-to-index alone
// puts the row at the top, which loses the rows above it every time the highlight moves.
private suspend fun LazyListState.keepItemVisible(index: Int) {
    val visible = layoutInfo.visibleItemsInfo
    if (visible.isEmpty()) {
        scrollToItem(index.coerceAtLeast(0))
        return
    }
    val first = visible.first().index
    val last = visible.last().index
    when {
        index < first -> animateScrollToItem(index.coerceAtLeast(0))
        index > last -> animateScrollToItem((index - visible.size + 1).coerceAtLeast(0))
    }
}

/** Cuts the panel height down to padding plus a whole number of rows. */
private fun Modifier.wholeRows(rowPx: Int, gap: Dp, inset: Dp): Modifier = layout { measurable, constraints ->
    var height = constraints.maxHeight
    if (rowPx > 0) {
        val gapPx = gap.roundToPx()
        val rows = ((height - inset.roundToPx() + gapPx) / (rowPx + gapPx)).coerceAtLeast(1)
        height = (rows * rowPx + (rows - 1) * gapPx + inset.roundToPx()).coerceAtMost(height)
    }
    val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
    layout(placeable.width, height) { placeable.place(0, 0) }
}

/** Slim position indicator on the right edge, drawn only when the list overflows. */
private fun Modifier.scrollThumb(state: LazyListState, color: Color): Modifier = drawWithContent {
    drawContent()
    val info = state.layoutInfo
    val total = info.totalItemsCount
    val shown = info.visibleItemsInfo.count {
        it.offset >= info.viewportStartOffset && it.offset + it.size <= info.viewportEndOffset
    }
    if (shown in 1 until total) {
        val inset = 10.dp.toPx()
        val track = size.height - inset * 2
        val length = track * shown / total
        val first = state.firstVisibleItemIndex.coerceAtMost(total - shown)
        drawRoundRect(
            color = color,
            topLeft = Offset(size.width - 5.dp.toPx(), inset + (track - length) * first / (total - shown)),
            size = Size(3.dp.toPx(), length),
            cornerRadius = CornerRadius(2.dp.toPx()),
        )
    }
}
