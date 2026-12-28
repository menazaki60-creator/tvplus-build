package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.data.AppSettings
import com.example.data.BundledPlaylist
import com.example.data.NavTab
import com.example.data.PlaybackUiState
import com.example.data.UpdateCheckResult
import com.example.data.WeatherSnapshot
import com.example.ui.components.IconRail
import com.example.ui.components.TvAmbientBackdrop
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.LiveTvScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VodScreen
import com.example.ui.theme.TvPlusTheme

@Preview(name = "TV+ Guide", device = "spec:width=1280dp,height=720dp,dpi=320", showBackground = true)
@Composable
fun TvPlusGuidePreview() {
    val now = remember { System.currentTimeMillis() }
    val epg = remember(now) { BundledPlaylist.generateLocalEpg(now).groupBy { it.channelMatchKey } }
    TvPlusTheme {
        Box(Modifier.fillMaxSize()) {
            TvAmbientBackdrop()
            Row(
                Modifier.fillMaxSize().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconRail(NavTab.GUIDE, {}, {}, {})
                GuideScreen(
                    channels = BundledPlaylist.channels,
                    epgByMatchKey = epg,
                    selectedCategory = "All Channels",
                    focusedChannelId = BundledPlaylist.channels.first().id,
                    settings = AppSettings(),
                    weather = WeatherSnapshot(),
                    nowMs = now,
                    showOptionsMenu = false,
                    onSelectCategory = {},
                    onFocusChannel = {},
                    onWatchChannel = {},
                    onToggleOptionsMenu = {},
                    onToggleFavorite = {},
                    onOpenMultiView = {},
                    onOpenSettings = {},
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Preview(name = "TV+ Live TV", device = "spec:width=1280dp,height=720dp,dpi=320", showBackground = true)
@Composable
fun TvPlusLiveTvPreview() {
    val now = remember { System.currentTimeMillis() }
    TvPlusTheme {
        Box(Modifier.fillMaxSize()) {
            TvAmbientBackdrop()
            Row(
                Modifier.fillMaxSize().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconRail(NavTab.LIVE_TV, {}, {}, {})
                LiveTvScreen(
                    exoPlayer = null,
                    channels = BundledPlaylist.channels,
                    currentChannel = BundledPlaylist.channels.first(),
                    currentProgramme = BundledPlaylist.generateLocalEpg(now).first(),
                    playback = PlaybackUiState(),
                    settings = AppSettings(),
                    nowMs = now,
                    onSelectChannel = {},
                    onPreviousChannel = {},
                    onNextChannel = {},
                    onTogglePlayPause = {},
                    onSeekFraction = {},
                    onVolumeChange = {},
                    onToggleMute = {},
                    onToggleMultiView = {},
                    onFocusMultiViewSlot = {},
                    onToggleFullscreen = {},
                    onSelectAudioTrack = {},
                    onSelectSubtitleTrack = {},
                    onToggleFavorite = {},
                    onOpenSettings = {},
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Preview(name = "TV+ Movies", device = "spec:width=1280dp,height=720dp,dpi=320", showBackground = true)
@Composable
fun TvPlusMoviesPreview() {
    TvPlusTheme {
        Box(Modifier.fillMaxSize()) {
            TvAmbientBackdrop()
            Row(
                Modifier.fillMaxSize().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconRail(NavTab.MOVIES, {}, {}, {})
                VodScreen(
                    pageTitle = "Movies",
                    items = BundledPlaylist.movies,
                    selectedCategory = "Trending",
                    focusedItemId = BundledPlaylist.movies.first().id,
                    onSelectCategory = {},
                    onFocusItem = {},
                    onWatchItem = {},
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Preview(name = "TV+ Series", device = "spec:width=1280dp,height=720dp,dpi=320", showBackground = true)
@Composable
fun TvPlusSeriesPreview() {
    TvPlusTheme {
        Box(Modifier.fillMaxSize()) {
            TvAmbientBackdrop()
            Row(
                Modifier.fillMaxSize().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconRail(NavTab.SERIES, {}, {}, {})
                VodScreen(
                    pageTitle = "Series",
                    items = BundledPlaylist.series,
                    selectedCategory = "Trending",
                    focusedItemId = BundledPlaylist.series.first().id,
                    onSelectCategory = {},
                    onFocusItem = {},
                    onWatchItem = {},
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Preview(name = "TV+ Settings", device = "spec:width=1280dp,height=720dp,dpi=320", showBackground = true)
@Composable
fun TvPlusSettingsPreview() {
    TvPlusTheme {
        Box(Modifier.fillMaxSize()) {
            TvAmbientBackdrop()
            Row(
                Modifier.fillMaxSize().padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconRail(NavTab.SETTINGS, {}, {}, {})
                SettingsScreen(
                    settings = AppSettings(),
                    playlists = listOf(BundledPlaylist.defaultSource),
                    allChannels = BundledPlaylist.channels,
                    crashReports = emptyList(),
                    updateStatus = UpdateCheckResult(),
                    syncStatusMessage = null,
                    onToggleRuntimeLogos = {},
                    onToggleCleanNames = {},
                    onToggleEpg = {},
                    onToggleCrashReporting = {},
                    onToggleAutoplay = {},
                    onAddM3uPlaylist = { _, _, _ -> },
                    onAddXtreamPlaylist = { _, _, _, _ -> },
                    onTogglePlaylistEnabled = { _, _ -> },
                    onDeletePlaylist = {},
                    onRefreshPlaylists = {},
                    onUnhideGroup = {},
                    onUnhideChannel = {},
                    onCheckForUpdates = {},
                    onClearCrashReports = {},
                    onOpenIntro = {},
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
