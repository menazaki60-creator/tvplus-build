package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LogoResolver
import com.example.data.NavTab
import com.example.ui.components.IconRail
import com.example.ui.components.TvAmbientBackdrop
import com.example.ui.components.TvPlusSplashScreen
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.IntroScreen
import com.example.ui.screens.LiveChannelBrowserScreen
import com.example.ui.screens.LiveTvScreen
import com.example.ui.screens.SearchOverlay
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ThemeSettingsScreen
import com.example.ui.screens.VodRows
import com.example.ui.i18n.ProvideAppLocale
import com.example.ui.i18n.tr
import com.example.ui.theme.TvPlusTheme
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextPrimary
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {

    private val viewModel: TvPlusViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val appState by viewModel.uiState.collectAsStateWithLifecycle()
            TvPlusTheme(themeConfig = appState.settings.theme) {
                ProvideAppLocale(languageCode = appState.settings.languageCode) {
                    TvPlusApp(viewModel = viewModel)
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (viewModel.uiState.value.isLoadingContent) return true
        return when (keyCode) {
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
                if (!viewModel.uiState.value.isLivePlayerOpen) return super.onKeyDown(keyCode, event)
                viewModel.typeDigit(keyCode - KeyEvent.KEYCODE_0)
                true
            }
            KeyEvent.KEYCODE_LAST_CHANNEL -> {
                viewModel.playPreviousChannel()
                true
            }
            KeyEvent.KEYCODE_CHANNEL_UP -> {
                viewModel.stepChannel(1)
                true
            }
            KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                viewModel.stepChannel(-1)
                true
            }
            KeyEvent.KEYCODE_MENU -> {
                viewModel.setShowGuideOptions(!viewModel.uiState.value.showGuideOptions)
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }
}

@Composable
fun TvPlusApp(viewModel: TvPlusViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Saved, not remembered: a display-mode or HDR switch at launch recreates the Activity, and a
    // remembered flag comes back false, so the whole opening would replay - the logo drawn twice and
    // the jingle played twice over the live picture.
    var splashAnimationFinished by rememberSaveable { mutableStateOf(false) }

    // Every condition that decides whether the opening plays, logged whenever one changes, so a
    // cold launch can be read back from logcat instead of guessed at.
    LaunchedEffect(state.showIntro, splashAnimationFinished, state.isStartupDataReady, state.settings.hasCompletedIntro) {
        android.util.Log.i(
            "TVPERF",
            "intro state showIntro=${state.showIntro} splashDone=$splashAnimationFinished " +
                "startupReady=${state.isStartupDataReady} hasCompletedIntro=${state.settings.hasCompletedIntro} " +
                "channels=${state.allChannels.size} playlists=${state.playlists.size}",
        )
    }

    // One pass over the playlist so a logo shared by half the line is recognised as the
    // provider's placeholder instead of being drawn on every row.
    LaunchedEffect(state.allChannels) { LogoResolver.registerPlaylist(state.allChannels) }

    // Filter visible channels cleanly using remembered derivation
    val visibleChannels = remember(
        state.allChannels,
        state.playlists,
        state.settings.hiddenGroups,
        state.settings.hiddenChannelIds,
        state.selectedCategory,
    ) {
        val enabledIds = state.playlists.filter { it.enabled }.map { it.id }.toSet()
        state.allChannels.filter { ch ->
            ch.playlistId in enabledIds &&
                ch.group !in state.settings.hiddenGroups &&
                ch.id !in state.settings.hiddenChannelIds &&
                (state.selectedCategory == "All Channels" ||
                    ch.group.equals(state.selectedCategory, true))
        }
    }

    // Same visibility rules as the guide, minus the group filter: the group strip counts
    // every enabled channel in each group, whatever group is selected.
    val countChannels = remember(
        state.allChannels,
        state.playlists,
        state.settings.hiddenGroups,
        state.settings.hiddenChannelIds,
    ) {
        val enabledIds = state.playlists.filter { it.enabled }.map { it.id }.toSet()
        state.allChannels.filter { ch ->
            ch.playlistId in enabledIds &&
                ch.group !in state.settings.hiddenGroups &&
                ch.id !in state.settings.hiddenChannelIds
        }
    }

    LaunchedEffect(state.playlists, state.activeTab) {
        if (state.activeTab == NavTab.MOVIES || state.activeTab == NavTab.SERIES) viewModel.loadVod()
    }

    LaunchedEffect(state.allChannels, state.isLoadingContent) {
        if (!state.isLoadingContent) viewModel.resumeLastChannel()
    }

    if (viewModel.episodes.isNotEmpty()) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { viewModel.episodes = emptyList() },
            title = { androidx.compose.material3.Text("Episodes") },
            text = {
                androidx.compose.foundation.lazy.LazyColumn {
                    items(viewModel.episodes.size) { i ->
                        val episode = viewModel.episodes[i]
                        androidx.compose.material3.TextButton(onClick = { viewModel.watchVod(episode) }) {
                            androidx.compose.material3.Text(episode.title)
                        }
                    }
                }
            },
            confirmButton = {},
        )
    }

    val currentChannel = remember(state.allChannels, state.currentChannelId, visibleChannels) {
        state.allChannels.firstOrNull { it.id == state.currentChannelId } ?: visibleChannels.firstOrNull()
    }
    val currentProgramme = remember(currentChannel, state.epgByMatchKey, state.nowMs, state.settings.epgEnabled) {
        viewModel.activeProgrammeFor(currentChannel)
    }
    val nextProgramme = remember(currentChannel, state.epgByMatchKey, state.nowMs, state.settings.epgEnabled) {
        viewModel.nextProgrammeFor(currentChannel)
    }
    val thenProgramme = remember(currentChannel, state.epgByMatchKey, state.nowMs, state.settings.epgEnabled) {
        viewModel.thenProgrammeFor(currentChannel)
    }

    // Auto-clear transient status/error toast after a couple of seconds once unlocked
    LaunchedEffect(state.syncStatus, state.isLoadingContent) {
        if (!state.isLoadingContent && state.syncStatus != null) {
            delay(2_500L)
            viewModel.dismissSyncStatus()
        }
    }

    // Back handler for overlays / player / secondary tabs (disabled while locked loading)
    BackHandler(
        enabled = !state.isLoadingContent &&
            (state.showSearch || state.showGuideOptions || state.showThemeSettings || state.showSettings || state.isLivePlayerOpen || state.activeTab != NavTab.LIVE_TV),
    ) {
        when {
            state.showSearch -> viewModel.setShowSearch(false)
            state.showGuideOptions -> viewModel.setShowGuideOptions(false)
            state.showThemeSettings -> viewModel.setShowThemeSettings(false)
            state.showSettings -> viewModel.setShowSettings(false)
            state.playback.isFullscreen -> viewModel.toggleFullscreen()
            state.activeTab == NavTab.LIVE_TV && state.isLivePlayerOpen -> viewModel.closeLivePlayer()
            state.activeTab != NavTab.LIVE_TV -> viewModel.selectTab(NavTab.LIVE_TV)
        }
    }

    // Double Back to exit. Nothing else handles Back on the guide, so before this one press went
    // straight to the system and closed the app. One press now only arms, and a second within
    // 800 ms leaves. This handler is enabled only when nothing else is open, so a Back that closes
    // an overlay, the player or a secondary tab never reaches it.
    var lastBackAt by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
    // LocalContext is often a ContextThemeWrapper, not the Activity, so the cast has to unwrap.
    val hostActivity = generateSequence(LocalContext.current as android.content.Context?) {
        (it as? android.content.ContextWrapper)?.baseContext
    }.filterIsInstance<android.app.Activity>().firstOrNull()
    BackHandler(
        enabled = !state.isLoadingContent && !state.showSettings &&
            !(state.showSearch || state.showGuideOptions || state.showThemeSettings || state.isLivePlayerOpen || state.activeTab != NavTab.LIVE_TV),
    ) {
        val now = System.currentTimeMillis()
        if (now - lastBackAt <= 800L) hostActivity?.finish() else lastBackAt = now
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { state.isLoadingContent },
    ) {
        // Nothing of the app is composed until the intro finishes: the first frame is the
        // intro itself, so the system starting window hands over immediately instead of
        // sitting there while the guide builds underneath.
        if (splashAnimationFinished) {
            TvAmbientBackdrop()

            // Settings is a card over whatever is on screen rather than a tab of its own: the rail
            // entry, the player menu and the guide menu all show the same content this way.
            val settingsPageBack = remember { mutableStateOf<(() -> Boolean)?>(null) }
            val settingsContent: @Composable () -> Unit = {
                            if (state.showThemeSettings) {
                                ThemeSettingsScreen(
                                    theme = state.settings.theme,
                                    onUpdateTheme = viewModel::updateTheme,
                                    onBack = { viewModel.setShowThemeSettings(false) },
                                )
                            } else {
                                SettingsScreen(
                                    settings = state.settings,
                                    playlists = state.playlists,
                                    epgSummary = state.epgSummary,
                                    allChannels = state.allChannels,
                                    crashReports = state.crashReports,
                                    updateStatus = state.updateStatus,
                                    syncStatus = state.syncStatus,
                                    syncStatusMessage = state.syncStatusMessage,
                                    onToggleRuntimeLogos = { v -> viewModel.updateSetting { it.copy(useRuntimeLogoLibrary = v) } },
                                    onToggleCleanNames = { v -> viewModel.updateSetting { it.copy(cleanChannelNames = v) } },
                                    onToggleEpg = { v -> viewModel.updateSetting { it.copy(epgEnabled = v) } },
                                    onToggleResume = { v -> viewModel.updateSetting { it.copy(resumeLastChannel = v) } },
                                    onCycleBanner = {
                                        viewModel.updateSetting {
                                            it.copy(bannerSeconds = when (it.bannerSeconds) { 3 -> 5; 5 -> 8; else -> 3 })
                                        }
                                    },
                                    onToggleCrashReporting = { v -> viewModel.updateSetting { it.copy(crashReportingEnabled = v) } },
                                    onAddM3uPlaylist = viewModel::addM3uPlaylist,
                                    onAddXtreamPlaylist = { n, u, user, pass, epg ->
                                        viewModel.addXtreamPlaylist(n, u, user, pass, epg)
                                    },
                                    onTogglePlaylistEnabled = viewModel::togglePlaylistEnabled,
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onRefreshPlaylists = viewModel::refreshAllPlaylists,
                                    onUnhideGroup = viewModel::unhideGroup,
                                    onUnhideChannel = viewModel::unhideChannel,
                                    onRenameGroup = viewModel::renameGroup,
                                    onMoveGroup = viewModel::moveGroup,
                                    onHideGroup = viewModel::hideGroup,
                                    onCheckForUpdates = viewModel::checkForUpdates,
                                    logoRefresh = state.logoRefresh,
                                    onRefreshLogos = viewModel::refreshLogos,
                                onInstallUpdate = viewModel::downloadAndInstallUpdate,
                                    onClearCrashReports = viewModel::clearCrashReports,
                                    onOpenIntro = { viewModel.setShowIntro(true) },
                                    onOpenThemeSettings = { viewModel.setShowThemeSettings(true) },
                                    onSelectLanguage = viewModel::setLanguage,
                                    openPlaylistsOnEnter = state.openPlaylistsOnEnter,
                                    onConsumedOpenPlaylists = viewModel::consumeOpenPlaylists,
                                    isLoading = state.isLoadingContent,
                                    backInterceptor = settingsPageBack,
                                    onCycleBuffer = {
                                        viewModel.updateSetting {
                                            val order = listOf("small", "medium", "large")
                                            it.copy(bufferProfile = order[(order.indexOf(it.bufferProfile).coerceAtLeast(0) + 1) % order.size])
                                        }
                                    },
                                    onCycleVideoDecode = {
                                        viewModel.updateSetting {
                                            val order = listOf("auto", "hardware", "software")
                                            it.copy(videoDecode = order[(order.indexOf(it.videoDecode).coerceAtLeast(0) + 1) % order.size])
                                        }
                                    },
                                    onCycleAudioDecode = {
                                        viewModel.updateSetting {
                                            val order = listOf("auto", "hardware", "software")
                                            it.copy(audioDecode = order[(order.indexOf(it.audioDecode).coerceAtLeast(0) + 1) % order.size])
                                        }
                                    },
                                    onCycleAudioOutput = {
                                        viewModel.updateSetting {
                                            val order = listOf("auto", "passthrough", "stereo")
                                            it.copy(audioOutput = order[(order.indexOf(it.audioOutput).coerceAtLeast(0) + 1) % order.size])
                                        }
                                    },
                                    onCycleStreamAgent = {
                                        viewModel.updateSetting {
                                            val order = listOf("vlc", "smarters", "browser", "player")
                                            it.copy(streamAgent = order[(order.indexOf(it.streamAgent).coerceAtLeast(0) + 1) % order.size])
                                        }
                                    },
                                )
                            }
            }


            // A launch whose playlists have not loaded yet shows the normal loading state, not
            // the carousel: "nothing loaded" is not the same as "nothing to watch".
            if (state.showIntro && state.isStartupDataReady) {
                IntroScreen(
                    onGetStarted = viewModel::openPlaylistsFromIntro,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing),
                )
            } else {
                androidx.compose.foundation.layout.BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                ) {
                    val canvasWidth = maxWidth
                    val isTvCanvas = maxWidth >= 1320.dp && maxHeight >= 720.dp
                    // A playing channel takes the whole screen: no frame, no rail gutter. The
                    // padding is the design margin for the rail and the panels; leaving it on
                    // while the player is fullscreen put a border of backdrop round the picture.
                    val playerTakesScreen = state.playback.isFullscreen && state.activeTab == NavTab.LIVE_TV
                    val padH = when {
                        playerTakesScreen -> 0.dp
                        isTvCanvas -> 36.dp
                        else -> 10.dp
                    }
                    val padV = when {
                        playerTakesScreen -> 0.dp
                        isTvCanvas -> 20.dp
                        else -> 8.dp
                    }
                    val railGap = if (isTvCanvas) 16.dp else 10.dp
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = padH, vertical = padV),
                        horizontalArrangement = Arrangement.spacedBy(railGap),
                    ) {
                        if (!state.playback.isFullscreen || state.activeTab != NavTab.LIVE_TV) {
                            IconRail(
                                activeTab = if (state.showSettings) NavTab.SETTINGS else state.activeTab,
                                onSelectTab = { tab ->
                                    if (tab == NavTab.SETTINGS) viewModel.setShowSettings(true) else viewModel.selectTab(tab)
                                },
                                onOpenSearch = { viewModel.setShowSearch(true) },
                            )
                        }

                        Box(modifier = Modifier.weight(1f)) {
                        when (state.activeTab) {
                            NavTab.LIVE_TV -> if (!state.isLivePlayerOpen) {
                                val enabledIds = remember(state.playlists) {
                                    state.playlists.filter { it.enabled }.map { it.id }.toSet()
                                }
                                val liveAllChannels = remember(
                                    state.allChannels,
                                    enabledIds,
                                    state.settings.hiddenGroups,
                                    state.settings.hiddenChannelIds,
                                ) {
                                    state.allChannels.filter { ch ->
                                        ch.playlistId in enabledIds &&
                                            ch.group !in state.settings.hiddenGroups &&
                                            ch.id !in state.settings.hiddenChannelIds
                                    }
                                }
                                GuideScreen(
                                    channels = visibleChannels,
                                    countChannels = countChannels,
                                    epgByMatchKey = state.epgByMatchKey,
                                    selectedCategory = state.selectedCategory,
                                    focusedChannelId = state.focusedChannelId,
                                    settings = state.settings,
                                    weather = state.weather,
                                    nowMs = state.nowMs,
                                    showOptionsMenu = state.showGuideOptions,
                                    onSelectCategory = viewModel::selectCategory,
                                    onFocusChannel = viewModel::focusChannel,
                                    onWatchChannel = viewModel::playChannel,
                                    onToggleOptionsMenu = viewModel::setShowGuideOptions,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onToggleRecord = viewModel::toggleRecordChannel,
                                    onToggleMute = viewModel::toggleMute,
                                    onRestartChannel = { ch ->
                                        viewModel.playChannel(ch)
                                        viewModel.restartPlayback()
                                    },
                                    onOpenMultiView = viewModel::openMultiView,
                                    onOpenSettings = { viewModel.setShowSettings(true) },
                                    onRenameGroup = viewModel::renameGroup,
                                    onMoveGroup = viewModel::moveGroup,
                                    onHideGroup = viewModel::hideGroup,
                                    onUnhideGroup = viewModel::unhideGroup,
                                    isMuted = state.playback.isMuted,
                                    recordingChannelIds = state.recordingChannelIds,
                                    isLoading = state.isLoadingContent,
                                    showPlayerBand = true,
                                    showLivePreview = true,
                                )
                            } else {
                                val enabledIds = remember(state.playlists) {
                                    state.playlists.filter { it.enabled }.map { it.id }.toSet()
                                }
                                val liveOverlayChannels = remember(
                                    state.allChannels,
                                    enabledIds,
                                    state.settings.hiddenGroups,
                                    state.settings.hiddenChannelIds,
                                ) {
                                    state.allChannels.filter { ch ->
                                        ch.playlistId in enabledIds &&
                                            ch.group !in state.settings.hiddenGroups &&
                                            ch.id !in state.settings.hiddenChannelIds
                                    }
                                }
                                LiveTvScreen(
                                    exoPlayer = viewModel.playerController.exoPlayerOrNull,
                                    channels = liveOverlayChannels.ifEmpty { visibleChannels.ifEmpty { state.allChannels } },
                                    currentChannel = currentChannel,
                                    currentProgramme = currentProgramme,
                                    nextProgramme = nextProgramme,
                                    thenProgramme = thenProgramme,
                                    playback = state.playback,
                                    settings = state.settings,
                                    nowMs = state.nowMs,
                                    onSelectChannel = viewModel::playChannel,
                                    onPreviousChannel = { viewModel.stepChannel(-1) },
                                    onNextChannel = { viewModel.stepChannel(1) },
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onSeekFraction = viewModel::seekFraction,
                                    onVolumeChange = viewModel::setVolume,
                                    onToggleMute = viewModel::toggleMute,
                                    onToggleMultiView = viewModel::toggleMultiView,
                                    onFocusMultiViewSlot = viewModel::focusMultiViewSlot,
                                    onToggleFullscreen = viewModel::toggleFullscreen,
                                    onSelectAudioTrack = viewModel::selectAudioTrack,
                                    onSelectSubtitleTrack = viewModel::selectSubtitleTrack,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onHideChannel = viewModel::hideChannel,
                                    onMoveChannelToGroup = viewModel::moveChannelToGroup,
                                    onToggleRecord = viewModel::toggleRecordChannel,
                                    onRestartPlayback = viewModel::restartPlayback,
                                    onOpenSettings = { viewModel.setShowSettings(true) },
                                    onBackToChannels = viewModel::closeLivePlayer,
                                    onOpenSearch = {
                                        viewModel.closeLivePlayer()
                                        viewModel.setShowSearch(true)
                                    },
                                    onOpenTab = { tab ->
                                        viewModel.closeLivePlayer()
                                        viewModel.selectTab(tab)
                                    },
                                    recordingChannelIds = state.recordingChannelIds,
                                )
                            }

                            NavTab.MOVIES -> VodRows(
                                pageTitle = tr(R.string.nav_movies),
                                items = state.movies,
                                selectedCategory = state.selectedMovieCategory,
                                focusedItemId = state.focusedMovieId,
                                onSelectCategory = viewModel::selectMovieCategory,
                                onFocusItem = viewModel::focusMovie,
                                onWatchItem = viewModel::watchVod,
                                isLoading = state.isLoadingContent || viewModel.vodLoading,
                            )

                            NavTab.SERIES -> VodRows(
                                pageTitle = tr(R.string.nav_series),
                                items = state.series,
                                selectedCategory = state.selectedSeriesCategory,
                                focusedItemId = state.focusedSeriesId,
                                onSelectCategory = viewModel::selectSeriesCategory,
                                onFocusItem = viewModel::focusSeries,
                                onWatchItem = viewModel::watchVod,
                                isLoading = state.isLoadingContent || viewModel.vodLoading,
                            )

                            NavTab.SETTINGS -> settingsContent()
                        }
                    }
                }
            }
        }

            if (state.showSearch) {
                SearchOverlay(
                    channels = state.allChannels,
                    vodItems = state.movies + state.series,
                    cleanChannelNames = state.settings.cleanChannelNames,
                    useRuntimeLogoLibrary = state.settings.useRuntimeLogoLibrary,
                    onSelectChannel = viewModel::playChannel,
                    onSelectVod = viewModel::watchVod,
                    onDismiss = { viewModel.setShowSearch(false) },
                )
            }

            // Settings as a card over the current screen. A dialog window is what keeps the d-pad
            // inside the card: the screen behind is still composed and still visible, but Compose
            // searches for the next focusable only inside this window, so arrows cannot walk out
            // into the guide and Back dismisses the card instead of reaching the activity.
            if (state.showSettings) {
                Dialog(
                    // Back closes the page that is open inside the card first; only a second
                    // Back, or a Back on the row list, closes the card itself.
                    onDismissRequest = {
                        if (settingsPageBack.value?.invoke() != true) viewModel.setShowSettings(false)
                    },
                    properties = DialogProperties(usePlatformDefaultWidth = false),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("settings_card_scrim")
                            .background(Color.Black.copy(alpha = 0.62f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.88f)
                                .fillMaxHeight(0.94f)
                                .testTag("settings_card")
                                .clip(RoundedCornerShape(22.dp)),
                        ) {
                            settingsContent()
                        }
                    }
                }
            }

            // Transparent input lock while loading: nothing dims, remote stays locked until load finishes.
            if (state.isStartupDataReady && state.isLoadingContent) {
                val lockInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("remote_lock_layer")
                        .focusable()
                        .clickable(
                            interactionSource = lockInteraction,
                            indication = null,
                            onClick = {},
                        ),
                )
            }

            // Visible timeout / error / refresh status toast when unlocked
            val toastMsg = state.syncStatus?.let { tr(it.resId, *it.args.toTypedArray()) }
            if (state.isStartupDataReady && !state.isLoadingContent && !toastMsg.isNullOrBlank() && state.activeTab != NavTab.SETTINGS) {
                Box(
                    modifier = Modifier
                        // Top centre: the bottom-left corner is the Settings row, and a toast
                        // parked on top of it hid the way into Settings.
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(top = 64.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(TvSurface.copy(alpha = 0.94f))
                        .border(1.dp, Color(0x66E11D2E), RoundedCornerShape(10.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("load_status_toast"),
                ) {
                    Text(
                        text = toastMsg,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = TvTextPrimary,
                            fontSize = 12.sp,
                        ),
                    )
                }
            }
        }

        // His Compose opening, in as written: it draws itself over its three seconds and then
        // hands over exactly where the video did. The start and the hand-over are logged, so the
        // duration and the fact that a key cannot cut it short are read out of logcat rather
        // than assumed.
        if (!splashAnimationFinished) {
            val openingStartedAt = remember { System.currentTimeMillis() }
            LaunchedEffect(Unit) { android.util.Log.i("TVPERF", "opening composed") }
            com.example.OpeningScreen(
                onFinished = {
                    android.util.Log.i(
                        "TVPERF",
                        "opening finished dtMs=${System.currentTimeMillis() - openingStartedAt}",
                    )
                    splashAnimationFinished = true
                    viewModel.onOpeningAnimationFinished()
                },
            )
        }
    }
}
