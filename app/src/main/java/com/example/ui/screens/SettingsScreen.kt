package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.LogoRefreshState
import com.example.R
import kotlinx.coroutines.launch
import com.example.data.AppLanguage
import com.example.data.AppSettings
import com.example.data.Channel
import com.example.data.CrashReport
import com.example.data.LocalizedMessage
import com.example.data.NameCleaner
import com.example.data.PlaylistSource
import com.example.data.UpdateCheckResult
import com.example.ui.components.GroupManager
import com.example.ui.components.TvPlusListLoader
import com.example.ui.components.TvPlusMarkBadge
import com.example.ui.components.tvFocusRing
import com.example.ui.components.tvInteractive
import com.example.ui.components.tvPanelCanvas
import com.example.ui.i18n.appLocale
import com.example.ui.i18n.localizedLanguageName
import com.example.ui.i18n.localizedUpdateMessage
import com.example.ui.i18n.tr
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.TvAccentFillSubtle
import com.example.ui.theme.TvBorderMuted
import com.example.ui.theme.TvBorderSubtle
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvIsLightTheme
import com.example.ui.theme.TvLiveRed
import com.example.ui.theme.TvMint
import com.example.ui.theme.TvPanelDark
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import com.example.ui.theme.TvToggleTrackOff
import com.example.ui.theme.TvViolet
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SettingsIconIdle: Color get() = TvTextSecondary
private val SettingsIconFocused: Color get() = TvCyan

@Composable
fun SettingsScreen(
    settings: AppSettings,
    playlists: List<PlaylistSource>,
    allChannels: List<Channel>,
    crashReports: List<CrashReport>,
    updateStatus: UpdateCheckResult,
    syncStatus: LocalizedMessage? = null,
    syncStatusMessage: String?,
    onToggleRuntimeLogos: (Boolean) -> Unit,
    onToggleCleanNames: (Boolean) -> Unit,
    onToggleEpg: (Boolean) -> Unit,
    onToggleResume: (Boolean) -> Unit = {},
    onCycleBanner: () -> Unit = {},
    onToggleCrashReporting: (Boolean) -> Unit,
    onAddM3uPlaylist: (name: String, url: String, guides: List<String>) -> Unit,
    epgSummary: String = "",
    onAddXtreamPlaylist: (name: String, serverUrl: String, username: String, password: String, guides: List<String>) -> Unit,
    onTogglePlaylistEnabled: (String, Boolean) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onRefreshPlaylists: () -> Unit,
    onUnhideGroup: (String) -> Unit,
    onRenameGroup: (String, String) -> Unit = { _, _ -> },
    onMoveGroup: (String, Int) -> Unit = { _, _ -> },
    onHideGroup: (String) -> Unit = {},
    onUnhideChannel: (String) -> Unit,
    onCheckForUpdates: () -> Unit,
    onInstallUpdate: () -> Unit = {},
    onClearCrashReports: () -> Unit,
    onOpenIntro: () -> Unit,
    onOpenThemeSettings: () -> Unit = {},
    logoRefresh: LogoRefreshState = LogoRefreshState(),
    onRefreshLogos: () -> Unit = {},
    initialPage: String? = null,
    // The card asks the screen first, so Back closes an open page before it closes the card.
    backInterceptor: androidx.compose.runtime.MutableState<(() -> Boolean)?>? = null,
    onCycleBuffer: () -> Unit = {},
    onCycleVideoDecode: () -> Unit = {},
    onCycleAudioDecode: () -> Unit = {},
    onCycleAudioOutput: () -> Unit = {},
    onCycleStreamAgent: () -> Unit = {},
    onSelectLanguage: (String) -> Unit = {},
    openPlaylistsOnEnter: Boolean = false,
    onConsumedOpenPlaylists: () -> Unit = {},
    isLoading: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var selectedRowId by remember { mutableStateOf("playlists") }
    val settingsPageState = remember { mutableStateOf<String?>(initialPage) }
    var settingsPage by settingsPageState
    // Back from a row's own page returns to the list, exactly like the page's own Back row.
    androidx.compose.runtime.SideEffect {
        backInterceptor?.value = {
            if (settingsPageState.value != null) {
                settingsPageState.value = null
                true
            } else {
                false
            }
        }
    }
    val groupEntries = remember(allChannels, settings.groupOrder, settings.groupRenames) {
        com.example.data.groupEntries(allChannels, settings)
    }
    var showPlaylistsDialog by remember { mutableStateOf(openPlaylistsOnEnter) }
    var settingsFocusRestore by remember { mutableIntStateOf(0) }
    var showHiddenDialog by remember { mutableStateOf(false) }
    var showCrashDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    // The result of a check has to be visible whatever the row can draw. On a 630dp-tall screen the
    // row subtitles are suppressed, so an outcome that only lived in the subtitle never appeared: he
    // pressed Check for Updates and the screen did not change. The dialog carries the outcome at
    // reading size instead, and the row keeps its own label and behaviour.
    var showUpdateDialog by remember { mutableStateOf(false) }
    var updateWasChecking by remember { mutableStateOf(false) }
    LaunchedEffect(updateStatus.checking) {
        if (updateWasChecking && !updateStatus.checking) showUpdateDialog = true
        updateWasChecking = updateStatus.checking
    }
    // The download and the install are part of the same promise as the check: the screen has to
    // say what is happening while it happens, not only when it is over.
    LaunchedEffect(updateStatus.statusKey) {
        if (updateStatus.statusKey in setOf("downloading", "ready", "error", "permission")) {
            showUpdateDialog = true
        }
    }
    // The panel is a sibling of the rail. Geometry-based focus search does not reliably
    // enter it (RIGHT from the rail's Settings item lands on the rail's search button),
    // so the first row takes focus explicitly when Settings opens.
    val bufferProfile = com.example.player.PlayerBufferProfiles.of(settings.bufferProfile)
    fun decodeLabel(value: String) = when (value) {
        "hardware" -> "Hardware"
        "software" -> "Software"
        else -> "Auto"
    }
    val firstRowFocus = remember { FocusRequester() }
    LaunchedEffect(settingsFocusRestore) {
        if (settingsFocusRestore > 0) {
            withFrameNanos { }
            withFrameNanos { }
            runCatching { firstRowFocus.requestFocus() }
        }
    }

    LaunchedEffect(settingsPage) {
        withFrameNanos { }
        withFrameNanos { }
        runCatching { firstRowFocus.requestFocus() }
    }

    LaunchedEffect(openPlaylistsOnEnter) {
        if (openPlaylistsOnEnter) {
            selectedRowId = "playlists"
            showPlaylistsDialog = true
            onConsumedOpenPlaylists()
        }
    }

    // No scrolling container: card sizes to its content and fits EVERY row at once
    // on both the tighter ~2.22:1 preview frame and full 16:9 TV screens.
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val isUltraShortH = maxHeight < 390.dp
        val isCompactH = maxHeight < 480.dp
        val isMediumH = maxHeight < 630.dp

        val cardPadH: Dp = if (isCompactH) 14.dp else 20.dp
        val cardPadV: Dp = when {
            isUltraShortH -> 5.dp
            isCompactH -> 7.dp
            isMediumH -> 9.dp
            else -> 12.dp
        }
        val headerGap: Dp = when {
            isUltraShortH -> 3.dp
            isCompactH -> 4.dp
            else -> 6.dp
        }
        val rowGap: Dp = when {
            isUltraShortH -> 1.5.dp
            isCompactH -> 2.5.dp
            isMediumH -> 3.5.dp
            else -> 5.dp
        }
        val rowPadV: Dp = when {
            isUltraShortH -> 2.dp
            isCompactH -> 3.dp
            isMediumH -> 4.5.dp
            else -> 6.dp
        }
        val rowIconBox: Dp = when {
            isUltraShortH -> 20.dp
            isCompactH -> 26.dp
            isMediumH -> 32.dp
            else -> 38.dp
        }
        val rowIconSize: Dp = when {
            isUltraShortH -> 13.dp
            isCompactH -> 17.dp
            else -> 23.dp
        }
        val titleFontSize: TextUnit = when {
            isUltraShortH -> 10.5.sp
            isCompactH -> 11.5.sp
            isMediumH -> 12.sp
            else -> 13.sp
        }
        val showSubtitles = !isMediumH
        val headerLogoHeight: Dp = when {
            isUltraShortH -> 20.dp
            isCompactH -> 22.dp
            else -> 28.dp
        }
        val headerLogoWidth: Dp = headerLogoHeight * (560f / 260f)
        val headerTitleSize: TextUnit = when {
            isUltraShortH -> 13.5.sp
            isCompactH -> 15.sp
            else -> 19.sp
        }
        val headerVersionSize: TextUnit = when {
            isUltraShortH -> 9.5.sp
            isCompactH -> 10.sp
            else -> 11.5.sp
        }
        val toggleW: Dp = if (isCompactH) 30.dp else 42.dp
        val toggleH: Dp = if (isCompactH) 16.dp else 22.dp

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .testTag("settings_card")
                .tvPanelCanvas(
                    cornerRadius = 18.dp,
                    fillColor = TvPanelDark,
                    borderColor = TvBorderSubtle,
                )
                .padding(horizontal = cardPadH, vertical = cardPadV),
        ) {
            // Heading: fixed-width TV+ mark on left, "Settings" + version stacked cleanly beside it with zero overlap
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (isCompactH) 10.dp else 14.dp),
            ) {
                TvPlusMarkBadge(
                    modifier = Modifier
                        .size(width = headerLogoWidth, height = headerLogoHeight)
                        .testTag("settings_brand_mark"),
                    cornerRadius = if (isCompactH) 5.dp else 7.dp,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = tr(R.string.settings_title),
                        modifier = Modifier.testTag("settings_header_title"),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = OutfitFontFamily,
                            fontSize = headerTitleSize,
                            lineHeight = (headerTitleSize.value + 3f).sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = TvTextPrimary,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val statusText = syncStatus?.let { tr(it.resId, *it.args.toTypedArray()) } ?: syncStatusMessage
                if (!statusText.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50.dp))
                            .background(TvCyan.copy(alpha = 0.16f))
                            .border(1.dp, TvCyan.copy(alpha = 0.45f), RoundedCornerShape(50.dp))
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = TvTextPrimary,
                                fontSize = if (isCompactH) 9.5.sp else 11.sp,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(headerGap))
            HorizontalDivider(color = TvBorderMuted, thickness = 1.dp)
            Spacer(modifier = Modifier.height(headerGap))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_content_region"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_rows_container"),
                    verticalArrangement = Arrangement.spacedBy(rowGap),
                ) {
                when (settingsPage) {
                    null -> {
                        SettingsRowChevron(
                            sharedFocusRequester = firstRowFocus,
                            id = "page_playlists",
                            icon = Icons.Rounded.Link,
                            title = tr(R.string.settings_playlists_title),
                            subtitle = tr(R.string.settings_playlists_sub, playlists.size),
                            showSubtitle = showSubtitles,
                            rowPadV = rowPadV,
                            iconBoxSize = rowIconBox,
                            iconSize = rowIconSize,
                            titleSize = titleFontSize,
                            isFocusedOrSelected = settingsPage == "playlists",
                            onFocus = {},
                            onClick = { settingsPage = "playlists" },
                        )
                        SettingsRowChevron(
                            id = "page_groups",
                            icon = Icons.Rounded.GridView,
                            title = tr(R.string.settings_groups_title),
                            subtitle = tr(R.string.settings_groups_sub, groupEntries.size),
                            showSubtitle = showSubtitles,
                            rowPadV = rowPadV,
                            iconBoxSize = rowIconBox,
                            iconSize = rowIconSize,
                            titleSize = titleFontSize,
                            isFocusedOrSelected = selectedRowId == "page_groups",
                            onFocus = { selectedRowId = "page_groups" },
                            onClick = { settingsPage = "groups" },
                        )
                        SettingsRowChevron(
                            id = "page_playback",
                            icon = Icons.Rounded.PlayArrow,
                            title = tr(R.string.settings_playback_title),
                            subtitle = tr(R.string.settings_playback_sub),
                            showSubtitle = showSubtitles,
                            rowPadV = rowPadV,
                            iconBoxSize = rowIconBox,
                            iconSize = rowIconSize,
                            titleSize = titleFontSize,
                            isFocusedOrSelected = settingsPage == "playback",
                            onFocus = {},
                            onClick = { settingsPage = "playback" },
                        )
                        SettingsRowChevron(
                            id = "page_appearance",
                            icon = Icons.Rounded.Palette,
                            title = tr(R.string.settings_appearance_title),
                            subtitle = tr(R.string.settings_appearance_sub),
                            showSubtitle = showSubtitles,
                            rowPadV = rowPadV,
                            iconBoxSize = rowIconBox,
                            iconSize = rowIconSize,
                            titleSize = titleFontSize,
                            isFocusedOrSelected = settingsPage == "appearance",
                            onFocus = {},
                            onClick = { settingsPage = "appearance" },
                        )
                        SettingsRowChevron(
                            id = "page_parental",
                            icon = Icons.Rounded.Lock,
                            title = tr(R.string.settings_parental_title),
                            subtitle = tr(R.string.settings_parental_sub),
                            showSubtitle = showSubtitles,
                            rowPadV = rowPadV,
                            iconBoxSize = rowIconBox,
                            iconSize = rowIconSize,
                            titleSize = titleFontSize,
                            isFocusedOrSelected = settingsPage == "parental",
                            onFocus = {},
                            onClick = { settingsPage = "parental" },
                        )
                        SettingsRowChevron(
                            id = "page_updates",
                            icon = Icons.Rounded.Autorenew,
                            title = tr(R.string.settings_updates_title),
                            subtitle = tr(R.string.settings_updates_sub),
                            showSubtitle = showSubtitles,
                            rowPadV = rowPadV,
                            iconBoxSize = rowIconBox,
                            iconSize = rowIconSize,
                            titleSize = titleFontSize,
                            isFocusedOrSelected = settingsPage == "updates",
                            onFocus = {},
                            onClick = { settingsPage = "updates" },
                        )
                        SettingsRowChevron(
                            id = "page_about",
                            icon = Icons.Rounded.Info,
                            title = tr(R.string.settings_about_title),
                            subtitle = tr(R.string.settings_about_sub),
                            showSubtitle = showSubtitles,
                            rowPadV = rowPadV,
                            iconBoxSize = rowIconBox,
                            iconSize = rowIconSize,
                            titleSize = titleFontSize,
                            isFocusedOrSelected = settingsPage == "about",
                            onFocus = {},
                            onClick = { settingsPage = "about" },
                        )
                    }
                    "groups" -> {
                        SettingsRowChevron(
                            sharedFocusRequester = firstRowFocus,
                            id = "page_back",
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            title = tr(R.string.settings_back),
                            subtitle = "",
                            showSubtitle = false,
                            rowPadV = rowPadV,
                            iconBoxSize = rowIconBox,
                            iconSize = rowIconSize,
                            titleSize = titleFontSize,
                            isFocusedOrSelected = false,
                            onFocus = {},
                            onClick = { settingsPage = null },
                        )
                        Box(modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp)) {
                            GroupManager(
                                entries = groupEntries,
                                hiddenGroups = settings.hiddenGroups,
                                onRename = onRenameGroup,
                                onMove = onMoveGroup,
                                onHide = onHideGroup,
                                onUnhide = onUnhideGroup,
                                onClose = { settingsPage = null },
                                scrim = false,
                            )
                        }
                    }
                    "playlists" -> {
                        if (epgSummary.isNotBlank()) {
                            // Read-only, so he can see whether the guide is the reason the column
                            // is empty without typing anything with a remote.
                            Text(
                                text = epgSummary,
                                color = TvTextMuted,
                                fontSize = 11.5.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                        SettingsRowChevron(
                            sharedFocusRequester = firstRowFocus,
                            id = "page_back",
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            title = tr(R.string.settings_back),
                            subtitle = "",
                            showSubtitle = false,
                            rowPadV = rowPadV,
                            iconBoxSize = rowIconBox,
                            iconSize = rowIconSize,
                            titleSize = titleFontSize,
                            isFocusedOrSelected = false,
                            onFocus = {},
                            onClick = { settingsPage = null },
                        )
SettingsRowChevron(
                    id = "playlists",
                    icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                    title = tr(R.string.settings_playlists_title),
                    subtitle = tr(R.string.settings_playlists_sub, playlists.size),
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    isFocusedOrSelected = selectedRowId == "playlists",
                    onFocus = { selectedRowId = "playlists" },
                    onClick = { showPlaylistsDialog = true },
                )
                    }
                    "playback" -> {
                        SettingsRowChevron(
                            sharedFocusRequester = firstRowFocus,
                            id = "page_back",
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            title = tr(R.string.settings_back),
                            subtitle = "",
                            showSubtitle = false,
                            rowPadV = rowPadV,
                            iconBoxSize = rowIconBox,
                            iconSize = rowIconSize,
                            titleSize = titleFontSize,
                            isFocusedOrSelected = false,
                            onFocus = {},
                            onClick = { settingsPage = null },
                        )
SettingsRowToggle(
                    id = "epg",
                    icon = Icons.Rounded.Schedule,
                    title = tr(R.string.settings_epg_title),
                    subtitle = tr(R.string.settings_epg_sub),
                    checked = settings.epgEnabled,
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    toggleWidth = toggleW,
                    toggleHeight = toggleH,
                    isFocusedOrSelected = selectedRowId == "epg",
                    onFocus = { selectedRowId = "epg" },
                    onCheckedChange = onToggleEpg,
                )
SettingsRowToggle(
                    id = "resume",
                    icon = Icons.Rounded.SkipNext,
                    title = "Start on last channel",
                    subtitle = "Open the app on the channel you watched last",
                    checked = settings.resumeLastChannel,
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    toggleWidth = toggleW,
                    toggleHeight = toggleH,
                    isFocusedOrSelected = selectedRowId == "resume",
                    onFocus = { selectedRowId = "resume" },
                    onCheckedChange = onToggleResume,
                )
SettingsRowChevron(
                    id = "banner",
                    icon = Icons.Rounded.SkipNext,
                    // The value has to be readable with subtitles off, which is how his screen
                    // draws these rows, so it sits in the title and not only in the subtitle.
                    title = "Channel banner time (${settings.bannerSeconds}s)",
                    subtitle = "Press OK to change",
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    isFocusedOrSelected = selectedRowId == "banner",
                    onFocus = { selectedRowId = "banner" },
                    onClick = onCycleBanner,
                )
SettingsRowChevron(
                    id = "buffer",
                    icon = Icons.Rounded.Memory,
                    title = "Buffer size",
                    subtitle = "How much the player holds before it starts",
                    trailingValue = "${bufferProfile.label} (${bufferProfile.megabytes} MB)",
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    isFocusedOrSelected = selectedRowId == "buffer",
                    onFocus = { selectedRowId = "buffer" },
                    onClick = onCycleBuffer,
                )
SettingsRowChevron(
                    id = "video_decode",
                    icon = Icons.Rounded.Movie,
                    title = "Video decode",
                    subtitle = "Auto lets the box decide, Software forces the software decoder",
                    trailingValue = decodeLabel(settings.videoDecode),
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    isFocusedOrSelected = selectedRowId == "video_decode",
                    onFocus = { selectedRowId = "video_decode" },
                    onClick = onCycleVideoDecode,
                )
SettingsRowChevron(
                    id = "audio_decode",
                    icon = Icons.Rounded.GraphicEq,
                    title = "Audio decode",
                    subtitle = "Auto lets the box decide, Software forces the software decoder",
                    trailingValue = decodeLabel(settings.audioDecode),
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    isFocusedOrSelected = selectedRowId == "audio_decode",
                    onFocus = { selectedRowId = "audio_decode" },
                    onClick = onCycleAudioDecode,
                )
SettingsRowChevron(
                    id = "audio_output",
                    icon = Icons.Rounded.VolumeUp,
                    title = "Audio output",
                    subtitle = "Passthrough sends the stream undecoded, Stereo downmixes to two channels",
                    trailingValue = when (settings.audioOutput) {
                        "passthrough" -> "Passthrough"
                        "stereo" -> "Stereo"
                        else -> "Auto"
                    },
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    isFocusedOrSelected = selectedRowId == "audio_output",
                    onFocus = { selectedRowId = "audio_output" },
                    onClick = onCycleAudioOutput,
                )
                SettingsRowChevron(
                    id = "stream_agent",
                    icon = Icons.Rounded.Language,
                    title = "Stream agent",
                    subtitle = "What the player says it is on a stream request; some lines refuse the default",
                    trailingValue = when (settings.streamAgent) {
                        "smarters" -> "IPTV Smarters"
                        "browser" -> "Browser"
                        "player" -> "Player default"
                        else -> "VLC"
                    },
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    isFocusedOrSelected = selectedRowId == "stream_agent",
                    onFocus = { selectedRowId = "stream_agent" },
                    onClick = onCycleStreamAgent,
                )
                    }
                    "appearance" -> {
                        SettingsRowChevron(
                            sharedFocusRequester = firstRowFocus,
                            id = "page_back",
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            title = tr(R.string.settings_back),
                            subtitle = "",
                            showSubtitle = false,
                            rowPadV = rowPadV,
                            iconBoxSize = rowIconBox,
                            iconSize = rowIconSize,
                            titleSize = titleFontSize,
                            isFocusedOrSelected = false,
                            onFocus = {},
                            onClick = { settingsPage = null },
                        )
SettingsRowChevron(
                    id = "theme",
                    icon = Icons.Rounded.Palette,
                    title = tr(R.string.settings_theme_title),
                    subtitle = tr(R.string.settings_theme_sub),
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    isFocusedOrSelected = selectedRowId == "theme",
                    onFocus = { selectedRowId = "theme" },
                    onClick = onOpenThemeSettings,
                )
SettingsRowChevron(
                    id = "language",
                    icon = Icons.Rounded.Language,
                    title = tr(R.string.settings_language_title),
                    subtitle = tr(R.string.settings_language_sub, localizedLanguageName(settings.languageCode)),
                    trailingValue = localizedLanguageName(settings.languageCode),
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    isFocusedOrSelected = selectedRowId == "language",
                    onFocus = { selectedRowId = "language" },
                    onClick = { showLanguageDialog = true },
                )
SettingsRowToggle(
                    id = "logos",
                    icon = Icons.Rounded.Image,
                    title = tr(R.string.settings_logos_title),
                    subtitle = tr(R.string.settings_logos_sub),
                    checked = settings.useRuntimeLogoLibrary,
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    toggleWidth = toggleW,
                    toggleHeight = toggleH,
                    isFocusedOrSelected = selectedRowId == "logos",
                    onFocus = { selectedRowId = "logos" },
                    onCheckedChange = onToggleRuntimeLogos,
                )
SettingsRowToggle(
                    id = "clean_names",
                    icon = Icons.Rounded.AutoAwesome,
                    title = tr(R.string.settings_clean_names_title),
                    subtitle = tr(R.string.settings_clean_names_sub),
                    checked = settings.cleanChannelNames,
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    toggleWidth = toggleW,
                    toggleHeight = toggleH,
                    isFocusedOrSelected = selectedRowId == "clean_names",
                    onFocus = { selectedRowId = "clean_names" },
                    onCheckedChange = onToggleCleanNames,
                )
                    }
                    "parental" -> {
                        SettingsRowChevron(
                            sharedFocusRequester = firstRowFocus,
                            id = "page_back",
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            title = tr(R.string.settings_back),
                            subtitle = "",
                            showSubtitle = false,
                            rowPadV = rowPadV,
                            iconBoxSize = rowIconBox,
                            iconSize = rowIconSize,
                            titleSize = titleFontSize,
                            isFocusedOrSelected = false,
                            onFocus = {},
                            onClick = { settingsPage = null },
                        )
SettingsRowChevron(
                    id = "hidden",
                    icon = Icons.Rounded.VisibilityOff,
                    title = tr(R.string.settings_hidden_title),
                    subtitle = tr(R.string.settings_hidden_sub, settings.hiddenGroups.size, settings.hiddenChannelIds.size),
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    isFocusedOrSelected = selectedRowId == "hidden",
                    onFocus = { selectedRowId = "hidden" },
                    onClick = { showHiddenDialog = true },
                )
                    }
                    "updates" -> {
                        SettingsRowChevron(
                            sharedFocusRequester = firstRowFocus,
                            id = "page_back",
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            title = tr(R.string.settings_back),
                            subtitle = "",
                            showSubtitle = false,
                            rowPadV = rowPadV,
                            iconBoxSize = rowIconBox,
                            iconSize = rowIconSize,
                            titleSize = titleFontSize,
                            isFocusedOrSelected = false,
                            onFocus = {},
                            onClick = { settingsPage = null },
                        )
SettingsRowChevron(
                    id = "update",
                    icon = Icons.Rounded.SystemUpdate,
                    title = tr(R.string.settings_update_title),
                    subtitle = localizedUpdateMessage(updateStatus),
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    isFocusedOrSelected = selectedRowId == "update",
                    onFocus = { selectedRowId = "update" },
                    onClick = {
                        // A known update opens the result dialog first, so the outcome is visible
                        // before anything installs. Everything else starts a fresh check.
                        when {
                            updateStatus.checking -> Unit
                            updateStatus.apkUrl.isNotBlank() -> showUpdateDialog = true
                            else -> onCheckForUpdates()
                        }
                    },
                )
SettingsRowChevron(
                    id = "logo_refresh",
                    icon = Icons.Rounded.Refresh,
                    title = tr(R.string.settings_logo_refresh_title),
                    subtitle = logoSubtitle(logoRefresh),
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    isFocusedOrSelected = selectedRowId == "logo_refresh",
                    onFocus = { selectedRowId = "logo_refresh" },
                    onClick = { if (!logoRefresh.running) onRefreshLogos() },
                )
SettingsRowToggle(
                    id = "crash",
                    icon = Icons.Rounded.BugReport,
                    title = tr(R.string.settings_crash_title),
                    subtitle = tr(R.string.settings_crash_sub, crashReports.size),
                    checked = settings.crashReportingEnabled,
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    toggleWidth = toggleW,
                    toggleHeight = toggleH,
                    isFocusedOrSelected = selectedRowId == "crash",
                    onFocus = { selectedRowId = "crash" },
                    onCheckedChange = onToggleCrashReporting,
                    onRowClick = { showCrashDialog = true },
                )
                    }
                    "about" -> {
                        SettingsRowChevron(
                            sharedFocusRequester = firstRowFocus,
                            id = "page_back",
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            title = tr(R.string.settings_back),
                            subtitle = "",
                            showSubtitle = false,
                            rowPadV = rowPadV,
                            iconBoxSize = rowIconBox,
                            iconSize = rowIconSize,
                            titleSize = titleFontSize,
                            isFocusedOrSelected = false,
                            onFocus = {},
                            onClick = { settingsPage = null },
                        )
                        // The version and the playlist count used to sit in the header; they live
                        // here now, where they are looked for rather than in the way.
                        Text(
                            text = tr(R.string.settings_version_playlists, updateStatus.currentVersion, playlists.count { it.enabled }),
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                                .testTag("about_version"),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = titleFontSize,
                                color = TvTextSecondary,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
SettingsRowChevron(
                    id = "intro",
                    icon = Icons.Rounded.LiveTv,
                    title = tr(R.string.settings_intro_title),
                    subtitle = tr(R.string.settings_intro_sub),
                    showSubtitle = showSubtitles,
                    rowPadV = rowPadV,
                    iconBoxSize = rowIconBox,
                    iconSize = rowIconSize,
                    titleSize = titleFontSize,
                    isFocusedOrSelected = selectedRowId == "intro",
                    onFocus = { selectedRowId = "intro" },
                    onClick = onOpenIntro,
                )
                    }
                }
            }
            }
        }

        if (isLoading) {
            TvPlusListLoader(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        end = 0.dp,
                        bottom = if (maxHeight >= 650.dp) 102.dp else 46.dp,
                    ),
            )
        }
    }

    if (showPlaylistsDialog) {
        PlaylistsManagerDialog(
            playlists = playlists,
            onAddM3u = onAddM3uPlaylist,
            onAddXtream = onAddXtreamPlaylist,
            onToggleEnabled = onTogglePlaylistEnabled,
            onDelete = onDeletePlaylist,
            onRefresh = onRefreshPlaylists,
            onDismiss = {
                showPlaylistsDialog = false
                // BACK must put the ring back where it came from, not on the rail's search button.
                settingsFocusRestore += 1
            },
        )
    }

    if (showHiddenDialog) {
        HiddenItemsDialog(
            hiddenGroups = settings.hiddenGroups,
            hiddenChannelIds = settings.hiddenChannelIds,
            allChannels = allChannels,
            cleanChannelNames = settings.cleanChannelNames,
            onUnhideGroup = onUnhideGroup,
            onUnhideChannel = onUnhideChannel,
            onDismiss = { showHiddenDialog = false },
        )
    }

    if (showCrashDialog) {
        CrashReportsDialog(
            reports = crashReports,
            onClear = onClearCrashReports,
            onDismiss = { showCrashDialog = false },
        )
    }

    if (showLanguageDialog) {
        LanguagePickerDialog(
            selectedCode = settings.languageCode,
            onSelect = { code ->
                onSelectLanguage(code)
                showLanguageDialog = false
            },
            onDismiss = { showLanguageDialog = false },
        )
    }

    if (showUpdateDialog) {
        UpdateResultDialog(
            status = updateStatus,
            onInstall = {
                showUpdateDialog = false
                onInstallUpdate()
            },
            onCheckAgain = {
                showUpdateDialog = false
                onCheckForUpdates()
            },
            onDismiss = { showUpdateDialog = false },
        )
    }
}

@Composable
private fun UpdateResultDialog(
    status: UpdateCheckResult,
    onInstall: () -> Unit,
    onCheckAgain: () -> Unit,
    onDismiss: () -> Unit,
) {
    val hasUpdate = status.apkUrl.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TvSurface,
        titleContentColor = TvTextPrimary,
        title = { Text(tr(R.string.settings_update_title), fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Text(
                text = localizedUpdateMessage(status),
                color = if (hasUpdate) TvCyan else TvTextPrimary,
                fontSize = 15.sp,
                lineHeight = 21.sp,
            )
        },
        confirmButton = {
            val primaryFocus = com.example.ui.components.rememberOpenFocus()
            val busy = status.statusKey == "downloading"
            if (busy) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(primaryFocus).tvFocusRing(RoundedCornerShape(12.dp)),
                ) { Text(tr(R.string.close), color = TvTextMuted, fontSize = 14.sp) }
            } else if (hasUpdate) {
                TextButton(
                    onClick = onInstall,
                    modifier = Modifier.focusRequester(primaryFocus).tvFocusRing(RoundedCornerShape(12.dp)),
                ) { Text(tr(R.string.settings_update_install), color = TvCyan, fontSize = 14.sp) }
            } else {
                TextButton(
                    onClick = onCheckAgain,
                    modifier = Modifier.focusRequester(primaryFocus).tvFocusRing(RoundedCornerShape(12.dp)),
                ) { Text(tr(R.string.settings_update_retry), color = TvCyan, fontSize = 14.sp) }
            }
        },
        dismissButton = {
            if (status.statusKey != "downloading") {
                TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing(RoundedCornerShape(12.dp))) {
                    Text(tr(R.string.close), color = TvTextMuted, fontSize = 14.sp)
                }
            }
        },
    )
}

@Composable
private fun SettingsRowChevron(
    id: String,
    icon: ImageVector,
    title: String,
    subtitle: String,
    showSubtitle: Boolean,
    rowPadV: Dp,
    iconBoxSize: Dp,
    iconSize: Dp,
    titleSize: TextUnit,
    isFocusedOrSelected: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    trailingValue: String? = null,
    sharedFocusRequester: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    // Focus stays on the row the user activated. Without this, a setting change recomposes the
    // list, the row loses its focus node, and focus falls back to the first row.
    val ownFocus = remember { FocusRequester() }
    val rowFocus = sharedFocusRequester ?: ownFocus
    val scope = rememberCoroutineScope()
    val active = focused || isFocusedOrSelected
    val iconTint = if (active) SettingsIconFocused else SettingsIconIdle
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_row_$id")
            .focusRequester(rowFocus)
            .tvInteractive(
                focused = focused,
                focusScale = 1.008f,
                onFocusChange = {
                    focused = it
                    if (it) onFocus()
                },
                onClick = {
                    onFocus()
                    onClick()
                    scope.launch {
                        withFrameNanos { }
                        runCatching { rowFocus.requestFocus() }
                    }
                },
            )
            .tvPanelCanvas(
                cornerRadius = 11.dp,
                fillBrush = if (active) TvAccentFillSubtle else null,
                fillColor = TvSurface.copy(alpha = 0.55f),
                borderColor = TvBorderSubtle,
                useGradientBorder = active,
                showGlow = active,
                activeBorderWidth = 1.4.dp,
            )
            .padding(horizontal = 12.dp, vertical = rowPadV),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsRowIcon(icon = icon, tint = iconTint, boxSize = iconBoxSize, iconSize = iconSize)
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TvTextPrimary,
                    fontSize = titleSize,
                    lineHeight = (titleSize.value + 3f).sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showSubtitle) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = TvTextMuted,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!trailingValue.isNullOrBlank()) {
            Text(
                text = trailingValue,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (active) TvCyan else TvTextSecondary,
                    fontSize = if (showSubtitle) 11.5.sp else 10.sp,
                    fontWeight = FontWeight.Medium,
                ),
                maxLines = 1,
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        if (active) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .drawBehind { drawCircle(color = TvCyan) },
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.NavigateNext,
            contentDescription = null,
            tint = if (active) TvCyan else TvTextMuted,
            modifier = Modifier.size(if (showSubtitle) 20.dp else 16.dp),
        )
    }
}

@Composable
private fun SettingsRowToggle(
    id: String,
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    showSubtitle: Boolean,
    rowPadV: Dp,
    iconBoxSize: Dp,
    iconSize: Dp,
    titleSize: TextUnit,
    toggleWidth: Dp,
    toggleHeight: Dp,
    isFocusedOrSelected: Boolean,
    onFocus: () -> Unit,
    onCheckedChange: (Boolean) -> Unit,
    onRowClick: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val rowFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()
    val active = focused || isFocusedOrSelected
    val iconTint = if (active) SettingsIconFocused else SettingsIconIdle
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_row_$id")
            .focusRequester(rowFocus)
            .tvInteractive(
                focused = focused,
                focusScale = 1.008f,
                onFocusChange = {
                    focused = it
                    if (it) onFocus()
                },
                onClick = {
                    onFocus()
                    if (onRowClick != null) onRowClick() else onCheckedChange(!checked)
                    scope.launch {
                        withFrameNanos { }
                        runCatching { rowFocus.requestFocus() }
                    }
                },
            )
            .tvPanelCanvas(
                cornerRadius = 11.dp,
                fillBrush = if (active) TvAccentFillSubtle else null,
                fillColor = TvSurface.copy(alpha = 0.55f),
                borderColor = TvBorderSubtle,
                useGradientBorder = active,
                showGlow = active,
                activeBorderWidth = 1.4.dp,
            )
            .padding(horizontal = 12.dp, vertical = rowPadV),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingsRowIcon(icon = icon, tint = iconTint, boxSize = iconBoxSize, iconSize = iconSize)
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = TvTextPrimary,
                    fontSize = titleSize,
                    lineHeight = (titleSize.value + 3f).sp,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (showSubtitle) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = TvTextMuted,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (active) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .drawBehind { drawCircle(color = TvCyan) },
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        CompactTogglePill(
            checked = checked,
            width = toggleWidth,
            height = toggleHeight,
        )
    }
}

@Composable
private fun CompactTogglePill(
    checked: Boolean,
    width: Dp,
    height: Dp,
) {
    val thumbSize = height - 4.dp
    val thumbOffset = if (checked) width - thumbSize - 2.dp else 2.dp
    Box(
        modifier = Modifier
            .size(width = width, height = height)
            .clip(RoundedCornerShape(50.dp))
            .background(if (checked) TvCyan else TvToggleTrackOff)
            .border(
                width = 0.75.dp,
                color = if (checked) TvCyan.copy(alpha = 0.8f) else TvBorderSubtle,
                shape = RoundedCornerShape(50.dp),
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(thumbSize)
                .clip(CircleShape)
                .background(if (checked || TvIsLightTheme) Color.White else TvTextSecondary),
        )
    }
}

@Composable
private fun SettingsRowIcon(
    icon: ImageVector,
    tint: Color,
    boxSize: Dp,
    iconSize: Dp,
) {
    Box(
        modifier = Modifier
            .size(boxSize)
            .clip(RoundedCornerShape(7.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.32f), RoundedCornerShape(7.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun PlaylistsManagerDialog(
    playlists: List<PlaylistSource>,
    onAddM3u: (name: String, url: String, guides: List<String>) -> Unit,
    onAddXtream: (name: String, serverUrl: String, username: String, password: String, guides: List<String>) -> Unit,
    onToggleEnabled: (String, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    var mode by remember { mutableStateOf("list") } // list | m3u | xtream
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var epgUrl by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }

    // The dialog takes focus on its first control when it opens (shared pattern, see TvFocus.kt).
    val dialogFocus = com.example.ui.components.rememberOpenFocus(mode)

    // A text field swallows a plain DOWN, so the remote could not leave Playlist Name for the
    // next field. Each field gets its own requester, and the form's preview key handler walks
    // them in order: Name -> URL -> (EPG / Username -> Password) -> Add. UP walks back.
    val fieldFocus = remember { List(4) { FocusRequester() } }
    val addFocus = remember { FocusRequester() }
    var focusedField by remember { mutableIntStateOf(0) }
    val fieldCount = if (mode == "xtream") 4 else 3

    // Phone hand-off: the TV serves a one-time page on the local network so the long URL and the
    // Xtream credentials never have to be typed with the remote. It stops on its own after five
    // minutes, or as soon as the values arrive, or when this dialog closes.
    val handoffContext = androidx.compose.ui.platform.LocalContext.current
    val handoffHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    var handoffUrl by remember { mutableStateOf<String?>(null) }
    var handoffCode by remember { mutableStateOf("") }
    var handoffNote by remember { mutableStateOf<String?>(null) }
    androidx.compose.runtime.DisposableEffect(mode) {
        if (mode == "m3u" || mode == "xtream") {
            val server = com.example.net.LanHandoffServer(
                context = handoffContext,
                onValues = { values ->
                    handoffHandler.post {
                        val m3uUrl = values["url"].orEmpty().trim()
                        val serverUrl = values["server"].orEmpty().trim()
                        val given = values["name"].orEmpty().trim()
                        // The phone can add any number of guides; each one is kept, and the
                        // union is what fills the programme column.
                        val guides = values["guides"].orEmpty()
                            .split('\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
                        if (m3uUrl.isNotEmpty()) {
                            onAddM3u(if (given.isEmpty()) "M3U" else given, m3uUrl, guides)
                            onDismiss()
                        } else if (serverUrl.isNotEmpty()) {
                            onAddXtream(
                                if (given.isEmpty()) "Xtream" else given,
                                serverUrl,
                                values["user"].orEmpty().trim(),
                                values["pass"].orEmpty(),
                                guides,
                            )
                            onDismiss()
                        }
                    }
                },
                onExpired = {
                    handoffHandler.post {
                        handoffNote = "The link expired. Scan the code again or type the details below."
                    }
                },
            )
            server.start()
            handoffCode = server.token
            handoffUrl = server.url
            handoffNote = if (server.url == null) {
                "This TV is not on Wi-Fi, so a phone cannot reach it. Type the details below with the remote."
            } else null
            onDispose { server.stop() }
        } else {
            onDispose { }
        }
    }

    AlertDialog(
        // BACK inside a form goes back to the playlist list, the way a remote expects. Only BACK
        // from the list closes the dialog; before this, one BACK inside a form threw the whole
        // dialog away and the next BACK left the app.
        onDismissRequest = { if (mode == "list") onDismiss() else mode = "list" },
        containerColor = TvSurface,
        titleContentColor = TvTextPrimary,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when (mode) {
                        "m3u" -> tr(R.string.playlists_add_m3u_title)
                        "xtream" -> tr(R.string.playlists_add_xtream_title)
                        else -> tr(R.string.playlists_dialog_title)
                    }
                )
                if (mode == "list") {
                    IconButton(onClick = onRefresh, modifier = Modifier.tvFocusRing(RoundedCornerShape(50))) {
                        Icon(Icons.Rounded.Refresh, contentDescription = tr(R.string.cd_refresh_playlists), tint = TvCyan)
                    }
                }
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // The QR and its code sit outside the scroll on purpose: they are what he looks at
                // while typing on his phone, so scrolling the fields must not carry them away.
                if (mode == "m3u" || mode == "xtream") {
                    HandoffPanel(url = handoffUrl, code = handoffCode, note = handoffNote)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            if (mode != "m3u" && mode != "xtream") return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.DirectionDown -> {
                                    if (focusedField + 1 < fieldCount) {
                                        runCatching { fieldFocus[focusedField + 1].requestFocus() }
                                    } else {
                                        runCatching { addFocus.requestFocus() }
                                    }
                                    true
                                }
                                Key.DirectionUp -> {
                                    if (focusedField > 0) {
                                        runCatching { fieldFocus[focusedField - 1].requestFocus() }
                                        true
                                    } else {
                                        false
                                    }
                                }
                                else -> false
                            }
                        },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                when (mode) {
                    "list" -> {
                        playlists.forEach { p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(TvPanelDark)
                                    .border(1.dp, TvBorderSubtle, RoundedCornerShape(10.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(p.name, color = TvTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(
                                        tr(R.string.playlist_meta_format, p.type.name, p.channelCount),
                                        color = TvTextMuted,
                                        fontSize = 11.sp,
                                    )
                                }
                                Switch(
                                    checked = p.enabled,
                                    onCheckedChange = { onToggleEnabled(p.id, it) },
                                    modifier = Modifier.tvFocusRing(RoundedCornerShape(50)),
                                )
                                if (!p.isDefault || playlists.size > 1) {
                                    IconButton(onClick = { onDelete(p.id) }, modifier = Modifier.tvFocusRing(RoundedCornerShape(50))) {
                                        Icon(Icons.Rounded.Delete, contentDescription = tr(R.string.delete), tint = TvLiveRed)
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    name = ""; url = ""; epgUrl = ""
                                    mode = "m3u"
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = TvCyan, contentColor = Color.White),
                                modifier = Modifier.weight(1f).focusRequester(dialogFocus).tvFocusRing(RoundedCornerShape(12.dp)),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(tr(R.string.btn_m3u_url))
                            }
                            Button(
                                onClick = {
                                    name = ""; url = ""; user = ""; pass = ""
                                    mode = "xtream"
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = TvViolet, contentColor = Color.White),
                                modifier = Modifier.weight(1f).tvFocusRing(RoundedCornerShape(12.dp)),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(tr(R.string.btn_xtream))
                            }
                        }
                    }
                    "m3u" -> {
                        val fieldColors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TvCyan,
                            unfocusedBorderColor = TvBorderSubtle,
                            focusedTextColor = TvTextPrimary,
                            unfocusedTextColor = TvTextPrimary,
                        )
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(tr(R.string.field_playlist_name)) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth().focusRequester(dialogFocus).focusRequester(fieldFocus[0]).onFocusChanged { if (it.isFocused) focusedField = 0 })
                        OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text(tr(R.string.field_m3u_url)) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth().focusRequester(fieldFocus[1]).onFocusChanged { if (it.isFocused) focusedField = 1 })
                        OutlinedTextField(value = epgUrl, onValueChange = { epgUrl = it }, label = { Text(tr(R.string.field_epg_url)) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth().focusRequester(fieldFocus[2]).onFocusChanged { if (it.isFocused) focusedField = 2 })
                    }
                    "xtream" -> {
                        val fieldColors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TvCyan,
                            unfocusedBorderColor = TvBorderSubtle,
                            focusedTextColor = TvTextPrimary,
                            unfocusedTextColor = TvTextPrimary,
                        )
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(tr(R.string.field_playlist_name)) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth().focusRequester(dialogFocus).focusRequester(fieldFocus[0]).onFocusChanged { if (it.isFocused) focusedField = 0 })
                        OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text(tr(R.string.field_server_url)) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth().focusRequester(fieldFocus[1]).onFocusChanged { if (it.isFocused) focusedField = 1 })
                        OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text(tr(R.string.field_username)) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth().focusRequester(fieldFocus[2]).onFocusChanged { if (it.isFocused) focusedField = 2 })
                        OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text(tr(R.string.field_password)) }, singleLine = true, colors = fieldColors, modifier = Modifier.fillMaxWidth().focusRequester(fieldFocus[3]).onFocusChanged { if (it.isFocused) focusedField = 3 })
                    }
                }
                }
            }
        },
        confirmButton = {
            when (mode) {
                "m3u" -> TextButton(
                    modifier = Modifier.focusRequester(addFocus),
                    onClick = {
                        if (name.isNotBlank() && url.isNotBlank()) {
                            onAddM3u(name.trim(), url.trim(), listOf(epgUrl.trim()).filter { it.isNotEmpty() })
                            mode = "list"
                        }
                    }
                ) { Text(tr(R.string.btn_add_m3u), color = TvCyan) }
                "xtream" -> TextButton(
                    modifier = Modifier.focusRequester(addFocus),
                    onClick = {
                        if (name.isNotBlank() && url.isNotBlank() && user.isNotBlank()) {
                            onAddXtream(name.trim(), url.trim(), user.trim(), pass.trim(), listOf(epgUrl.trim()).filter { it.isNotEmpty() })
                            mode = "list"
                        }
                    }
                ) { Text(tr(R.string.btn_add_xtream), color = TvCyan) }
                else -> TextButton(onClick = onDismiss, modifier = Modifier.tvFocusRing(RoundedCornerShape(12.dp))) { Text(tr(R.string.done), color = TvCyan) }
            }
        },
        dismissButton = {
            if (mode != "list") {
                TextButton(onClick = { mode = "list" }, modifier = Modifier.tvFocusRing(RoundedCornerShape(12.dp))) { Text(tr(R.string.back), color = TvTextSecondary) }
            }
        },
    )
}

@Composable
private fun HandoffPanel(url: String?, code: String, note: String?) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (url != null) {
            com.example.ui.components.QrCode(
                payload = url,
                modifier = Modifier.size(168.dp),
            )
            Text(
                text = "Scan with your phone, or open this on it:",
                color = TvTextSecondary,
                fontSize = 11.5.sp,
            )
            Text(text = url, color = TvCyan, fontSize = 12.sp)
            Text(text = "Code " + code, color = TvTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        if (note != null) {
            Text(text = note, color = TvLiveRed, fontSize = 11.5.sp)
        }
    }
}

@Composable
private fun HiddenItemsDialog(
    hiddenGroups: Set<String>,
    hiddenChannelIds: Set<String>,
    allChannels: List<Channel>,
    cleanChannelNames: Boolean,
    onUnhideGroup: (String) -> Unit,
    onUnhideChannel: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TvSurface,
        titleContentColor = TvTextPrimary,
        title = { Text(tr(R.string.settings_hidden_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hiddenGroups.isEmpty() && hiddenChannelIds.isEmpty()) {
                    Text(tr(R.string.hidden_empty), color = TvTextMuted)
                } else {
                    hiddenGroups.forEach { g ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(tr(R.string.hidden_group_prefix, g), color = TvTextPrimary)
                            TextButton(onClick = { onUnhideGroup(g) }) { Text(tr(R.string.unhide), color = TvCyan) }
                        }
                    }
                    hiddenChannelIds.forEach { id ->
                        val ch = allChannels.firstOrNull { it.id == id }
                        val label = ch?.let { NameCleaner.displayName(it.rawName, cleanChannelNames) } ?: id
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                tr(R.string.hidden_channel_prefix, label),
                                color = TvTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { onUnhideChannel(id) }) { Text(tr(R.string.unhide), color = TvCyan) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.focusRequester(com.example.ui.components.rememberOpenFocus()).tvFocusRing(RoundedCornerShape(12.dp))) { Text(tr(R.string.close), color = TvCyan) }
        },
    )
}

@Composable
private fun CrashReportsDialog(
    reports: List<CrashReport>,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val locale = appLocale()
    val fmt = remember(locale) { SimpleDateFormat("MMM d, HH:mm", locale) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TvSurface,
        titleContentColor = TvTextPrimary,
        title = { Text(tr(R.string.crash_dialog_title, reports.size)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (reports.isEmpty()) {
                    Text(tr(R.string.crash_empty), color = TvMint)
                } else {
                    reports.forEach { r ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(TvPanelDark)
                                .padding(10.dp),
                        ) {
                            Text("${fmt.format(Date(r.timestampMs))} • ${r.threadName}", color = TvCyan, fontSize = 11.sp)
                            Text(r.message, color = TvTextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text(r.stackTrace.take(280), color = TvTextMuted, fontSize = 10.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.focusRequester(com.example.ui.components.rememberOpenFocus()).tvFocusRing(RoundedCornerShape(12.dp))) { Text(tr(R.string.close), color = TvCyan) }
        },
        dismissButton = {
            if (reports.isNotEmpty()) {
                TextButton(onClick = onClear, modifier = Modifier.tvFocusRing(RoundedCornerShape(12.dp))) { Text(tr(R.string.crash_clear_logs), color = TvLiveRed) }
            }
        },
    )
}

@Composable
private fun LanguagePickerDialog(
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TvSurface,
        titleContentColor = TvTextPrimary,
        title = { Text(tr(R.string.settings_language_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.testTag("language_picker_dialog"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AppLanguage.entries.forEach { lang ->
                    val selected = lang.code.equals(selectedCode, ignoreCase = true)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("language_option_${lang.code}")
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) TvCyan.copy(alpha = 0.16f) else TvPanelDark)
                            .border(
                                1.dp,
                                if (selected) TvCyan.copy(alpha = 0.7f) else TvBorderSubtle,
                                RoundedCornerShape(10.dp),
                            )
                            .tvInteractive(
                                focused = false,
                                focusScale = 1.015f,
                                onClick = { onSelect(lang.code) },
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = localizedLanguageName(lang.code),
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = if (selected) TvCyan else TvTextPrimary,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                        )
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = TvCyan,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.focusRequester(com.example.ui.components.rememberOpenFocus()).tvFocusRing(RoundedCornerShape(12.dp))) { Text(tr(R.string.close), color = TvCyan) }
        },
    )
}

/** What the logo row says under its title: the count it holds, progress, or the last result. */
private fun logoSubtitle(state: LogoRefreshState): String = when {
    state.running -> "Refreshing the logo file..."
    state.message.isNotEmpty() && state.dateLabel.isNotEmpty() -> "${state.message} - ${state.dateLabel}"
    state.message.isNotEmpty() -> state.message
    state.keys > 0 && state.dateLabel.isNotEmpty() -> "${state.keys} logos - ${state.dateLabel}"
    state.keys > 0 -> "${state.keys} logos"
    else -> "Fetch the latest logo file"
}
