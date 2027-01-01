package com.example

import android.app.Application
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.media3.common.C
import com.example.data.AppSettings
import com.example.data.BundledPlaylist
import com.example.data.Channel
import com.example.data.movedGroupOrder
import com.example.data.CrashReport
import com.example.data.LocalizedMessage
import com.example.data.NameCleaner
import com.example.ui.components.LogoImageLoader
import com.example.data.LogoLibrary
import com.example.data.NavTab
import com.example.data.PlaybackUiState
import com.example.data.PlaylistParsers
import com.example.data.PlaylistSource
import com.example.data.PlaylistType
import com.example.data.Programme
import com.example.data.ThemeConfig
import com.example.data.TrackOption
import com.example.data.TvRepository
import com.example.data.UpdateCheckResult
import com.example.data.VodItem
import com.example.data.WeatherSnapshot
import com.example.player.PlayerTuning
import com.example.player.TvPlayerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID

/** One press of "Refresh logos" in Settings: idle, running, then the count or the error. */
data class LogoRefreshState(
    val running: Boolean = false,
    val keys: Int = 0,
    val dateLabel: String = "",
    val message: String = "",
)

data class TvUiState(
    val activeTab: NavTab = NavTab.LIVE_TV,
    val showIntro: Boolean = false,
    val openPlaylistsOnEnter: Boolean = false,
    val showThemeSettings: Boolean = false,
    val showSettings: Boolean = false,
    val showSearch: Boolean = false,
    val logoRefresh: LogoRefreshState = LogoRefreshState(),
    val showGuideOptions: Boolean = false,
    val playlists: List<PlaylistSource> = emptyList(),
    val allChannels: List<Channel> = emptyList(),
    val epgByMatchKey: Map<String, List<Programme>> = emptyMap(),
    val movies: List<VodItem> = BundledPlaylist.movies,
    val series: List<VodItem> = BundledPlaylist.series,
    val selectedCategory: String = "All Channels",
    val selectedLiveGroup: String = "All",
    val isLivePlayerOpen: Boolean = false,
    val selectedMovieCategory: String = "Trending",
    val selectedSeriesCategory: String = "Trending",
    val focusedChannelId: String? = null,
    val currentChannelId: String? = null,
    val focusedMovieId: String? = null,
    val focusedSeriesId: String? = null,
    val recordingChannelIds: Set<String> = emptySet(),
    val settings: AppSettings = AppSettings(),
    val playback: PlaybackUiState = PlaybackUiState(),
    val weather: WeatherSnapshot = WeatherSnapshot(),
    val crashReports: List<CrashReport> = emptyList(),
    val updateStatus: UpdateCheckResult = UpdateCheckResult(),
    val syncStatusMessage: String? = null,
    val syncStatus: LocalizedMessage? = null,
    val isLoadingContent: Boolean = false,
    /** True while the guide is being fetched and parsed, so the column can say so. */
    val epgLoading: Boolean = false,
    /** One read-only line for Settings: which guide is in use and how much of the list it covers. */
    val epgSummary: String = "",
    val isStartupDataReady: Boolean = false,
    val nowMs: Long = System.currentTimeMillis(),
)

class TvPlusViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = TvRepository(application)

    private val _uiState = MutableStateFlow(buildInitialStateSkeleton())
    val uiState: StateFlow<TvUiState> = _uiState.asStateFlow()

    val playerController = TvPlayerController(
        context = application,
        maxDeadChannelHops = 3,
        onDeadChannelHop = { attempt, reason ->
            handleDeadChannelHop(attempt, reason)
        },
        onMaxHopsReached = { err ->
            _uiState.update {
                it.copy(
                    playback = it.playback.copy(
                        isBuffering = false,
                        errorMessage = "not available",
                        errorMsg = LocalizedMessage(R.string.player_not_available, emptyList()),
                        hopStatusMessage = null,
                        hopStatus = null,
                    )
                )
            }
        },
        onStateChanged = { isPlaying, isBuffering ->
            _uiState.update {
                it.copy(
                    playback = it.playback.copy(
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                    )
                )
            }
        },
        onTracksChanged = { audio, subs ->
            _uiState.update {
                it.copy(
                    playback = it.playback.copy(
                        audioTracks = audio,
                        subtitleTracks = subs,
                    )
                )
            }
        },
    )

    /** One bundled fetch per process, whichever of the intro or the start-up path gets there first. */
    private var bundledLoadStarted = false

    init {
        repo.installCrashReporter()

        // The logo row shows what this device already holds before anyone presses it.
        runCatching {
            val (keys, date) = LogoLibrary.cachedInfo(getApplication())
            if (keys > 0) {
                _uiState.update { it.copy(logoRefresh = it.logoRefresh.copy(keys = keys, dateLabel = date)) }
            }
        }

        // The cache is read here, before the first UI state is published, on a worker thread and
        // waited for. It used to be read from a coroutine started at this point, so the first frame
        // was drawn from the skeleton: an empty playlist list, an empty guide, and the Get Started
        // carousel sitting on top of both on every single launch. Reading it first means the app
        // opens with the 11,128 channels it already holds and there is no empty window at all.
        val warmStarted = System.currentTimeMillis()
        val warm = runCatching {
            runBlocking(Dispatchers.IO) {
                WarmStartState(
                    playlists = repo.loadCachedPlaylistsSync(),
                    channels = repo.loadCachedChannelsSync(),
                    epg = repo.loadCachedEpgSync(),
                    crashes = repo.loadCrashReports(),
                    settings = repo.settingsFlow.first(),
                )
            }
        }.getOrNull()
        val warmMs = System.currentTimeMillis() - warmStarted

        if (warm != null) {
            val epgMap = indexEpg(warm.epg)
            val firstChannel = warm.channels.firstOrNull()
            _uiState.update { state ->
                state.copy(
                    // The carousel is for a launch that has nothing to show and has never shown it.
                    showIntro = warm.playlists.isEmpty() && !warm.settings.hasCompletedIntro,
                    playlists = warm.playlists,
                    allChannels = warm.channels,
                    epgByMatchKey = epgMap,
                    settings = warm.settings,
                    focusedChannelId = state.focusedChannelId ?: firstChannel?.id,
                    currentChannelId = state.currentChannelId ?: firstChannel?.id,
                    crashReports = warm.crashes,
                    isStartupDataReady = true,
                    nowMs = System.currentTimeMillis(),
                )
            }
            val bundled = warm.playlists.firstOrNull { it.id == BundledPlaylist.PLAYLIST_ID }
            android.util.Log.i(
                "TVPERF",
                "warm start readMs=$warmMs playlists=${warm.playlists.size} channels=${warm.channels.size} " +
                    "epg=${warm.epg.size} bundledCount=${bundled?.channelCount ?: -1} " +
                    "bundledLastUpdatedMs=${bundled?.lastUpdatedMs ?: -1} " +
                    "hasCompletedIntro=${warm.settings.hasCompletedIntro} showIntro=${_uiState.value.showIntro}",
            )
            // An install that already has a list has seen the carousel. Record that, so it cannot
            // come back on a launch where the cache is empty for a moment.
            if (warm.playlists.isNotEmpty() && !warm.settings.hasCompletedIntro) {
                viewModelScope.launch { repo.saveSettings { it.copy(hasCompletedIntro = true) } }
            }
        } else {
            android.util.Log.i("TVPERF", "warm start readMs=$warmMs no cache")
        }

        // The fetch and parse run during the four-second opening, off the main thread, so the list
        // is ready when the opening hands over. With a warm cache under a day old this returns
        // without touching the network.
        loadBundledPlaylistIfNeeded()

        // Observe persisted settings without blocking startup
        viewModelScope.launch {
            repo.settingsFlow.collect { s ->
                // A buffer or decoder change is applied to the player that is on screen, not
                // saved for the next launch: applyTuning rebuilds it and keeps the channel.
                playerController.applyTuning(PlayerTuning.of(s))
                _uiState.update { state -> state.copy(settings = s) }
            }
        }

        // Tick clock & playback position gently every 1s when active
        viewModelScope.launch {
            while (true) {
                delay(1_000L)
                val pos = playerController.currentPositionMs()
                val dur = playerController.durationMs()
                _uiState.update {
                    it.copy(
                        nowMs = System.currentTimeMillis(),
                        playback = it.playback.copy(positionMs = pos, durationMs = dur),
                    )
                }
            }
        }
    }

    /**
     * Lightweight first-frame skeleton so UI renders immediately underneath the opening splash
     * without performing disk I/O on the main thread.
     */
    private fun buildInitialStateSkeleton(): TvUiState {
        return TvUiState(
            activeTab = NavTab.LIVE_TV,
            showIntro = false,
            focusedMovieId = BundledPlaylist.movies.firstOrNull()?.id,
            focusedSeriesId = BundledPlaylist.series.firstOrNull()?.id,
            isStartupDataReady = false,
            nowMs = System.currentTimeMillis(),
        )
    }

    fun visibleChannels(): List<Channel> {
        val state = _uiState.value
        val enabledIds = state.playlists.filter { it.enabled }.map { it.id }.toSet()
        return state.allChannels.filter { ch ->
            ch.playlistId in enabledIds &&
                ch.group !in state.settings.hiddenGroups &&
                ch.id !in state.settings.hiddenChannelIds &&
                (state.selectedCategory == "All Channels" ||
                    ch.group.equals(state.selectedCategory, true))
        }
    }

    fun selectTab(tab: NavTab) {
        _uiState.update {
            it.copy(
                activeTab = tab,
                showGuideOptions = false,
                showIntro = false,
                showThemeSettings = false,
                showSettings = false,
                isLivePlayerOpen = if (tab == NavTab.LIVE_TV) false else it.isLivePlayerOpen,
            )
        }
    }

    fun selectLiveGroup(group: String) {
        _uiState.update { it.copy(selectedLiveGroup = group) }
    }

    fun closeLivePlayer() {
        _uiState.update {
            it.copy(
                isLivePlayerOpen = false,
                playback = it.playback.copy(
                    isFullscreen = false,
                    isMultiView = false,
                ),
            )
        }
    }

    fun selectCategory(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun selectMovieCategory(category: String) {
        _uiState.update { it.copy(selectedMovieCategory = category) }
    }

    fun selectSeriesCategory(category: String) {
        _uiState.update { it.copy(selectedSeriesCategory = category) }
    }

    fun focusChannel(channel: Channel) {
        _uiState.update { it.copy(focusedChannelId = channel.id) }
    }

    fun focusMovie(item: VodItem) {
        _uiState.update { it.copy(focusedMovieId = item.id) }
    }

    fun focusSeries(item: VodItem) {
        _uiState.update { it.copy(focusedSeriesId = item.id) }
    }

    fun setShowSearch(show: Boolean) {
        _uiState.update { it.copy(showSearch = show) }
    }

    fun setShowGuideOptions(show: Boolean) {
        _uiState.update { it.copy(showGuideOptions = show) }
    }

    fun setShowIntro(show: Boolean) {
        _uiState.update { it.copy(showIntro = show) }
        viewModelScope.launch {
            repo.saveSettings { it.copy(hasCompletedIntro = !show) }
        }
    }

    fun openPlaylistsFromIntro() {
        _uiState.update {
            it.copy(
                showIntro = false,
                activeTab = NavTab.SETTINGS,
                openPlaylistsOnEnter = true,
            )
        }
        viewModelScope.launch {
            repo.saveSettings { it.copy(hasCompletedIntro = true) }
        }
    }

    fun consumeOpenPlaylists() {
        _uiState.update { it.copy(openPlaylistsOnEnter = false) }
    }

    fun playChannel(channel: Channel, resetHops: Boolean = true) {
        _uiState.value.currentChannelId?.takeIf { it != channel.id }?.let { previousChannelId = it }
        resumed = true
        prefs.edit().putString("last", channel.id).apply()
        _uiState.update {
            it.copy(
                activeTab = NavTab.LIVE_TV,
                isLivePlayerOpen = true,
                currentChannelId = channel.id,
                focusedChannelId = channel.id,
                showIntro = false,
                showGuideOptions = false,
                playback = it.playback.copy(
                    // His spec: choosing a channel takes the whole screen, no rail, no grid.
                    isFullscreen = true,
                    errorMessage = null,
                    errorMsg = null,
                    hopStatusMessage = if (resetHops) null else it.playback.hopStatusMessage,
                    hopStatus = if (resetHops) null else it.playback.hopStatus,
                    showZapBanner = true,
                    zapEventId = it.playback.zapEventId + 1L,
                ),
            )
        }
        playerController.playUrl(channel.streamUrl, resetHopCounter = resetHops)
    }

    private var vodSources: List<String> = emptyList()
    var vodLoading by androidx.compose.runtime.mutableStateOf(false)
        private set

    /** Episodes of the series being picked from; empty when no picker is open. */
    var episodes by androidx.compose.runtime.mutableStateOf<List<VodItem>>(emptyList())

    private val prefs get() = getApplication<Application>().getSharedPreferences("watch", 0)
    private var previousChannelId: String? = null
    private var resumed = false
    private var typed = ""
    private var typedJob: kotlinx.coroutines.Job? = null

    fun resumeLastChannel() {
        if (resumed || _uiState.value.showIntro || !_uiState.value.settings.resumeLastChannel) return
        val id = prefs.getString("last", null) ?: return
        val channel = _uiState.value.allChannels.firstOrNull { it.id == id } ?: return
        resumed = true
        // Land on the Live TV list with the last channel under the cursor. This used to call
        // playChannel, which opened the player fullscreen on launch, so he never saw the lists
        // unless he backed out of a channel he did not ask to watch. Nothing plays until he
        // presses OK.
        _uiState.update {
            it.copy(
                activeTab = NavTab.LIVE_TV,
                isLivePlayerOpen = false,
                focusedChannelId = channel.id,
                currentChannelId = channel.id,
                playback = it.playback.copy(isFullscreen = false),
            )
        }
    }

    fun playPreviousChannel() {
        _uiState.value.allChannels.firstOrNull { it.id == previousChannelId }?.let { playChannel(it) }
    }

    /** Number keys: digits collect for 1.5 s, then that channel opens. */
    fun typeDigit(digit: Int) {
        typed = (typed + digit).takeLast(5)
        typedJob?.cancel()
        typedJob = viewModelScope.launch {
            kotlinx.coroutines.delay(1_500)
            val number = typed.toIntOrNull()
            typed = ""
            visibleChannels().firstOrNull { it.number == number }?.let { playChannel(it) }
        }
    }

    fun loadVod() {
        val sources = _uiState.value.playlists.filter { it.enabled && it.type == PlaylistType.XTREAM }
        val ids = sources.map { it.id }
        if (ids.isEmpty() || ids == vodSources) return
        vodSources = ids
        vodLoading = true
        viewModelScope.launch(Dispatchers.IO) {
            val movies = sources.flatMap { PlaylistParsers.fetchXtreamVod(it, series = false).getOrDefault(emptyList()) }
            val series = sources.flatMap { PlaylistParsers.fetchXtreamVod(it, series = true).getOrDefault(emptyList()) }
            // Nothing came back: allow another try the next time the tab opens.
            if (movies.isEmpty() || series.isEmpty()) vodSources = emptyList()
            withContext(Dispatchers.Main) { vodLoading = false }
            _uiState.update {
                it.copy(movies = movies.ifEmpty { it.movies }, series = series.ifEmpty { it.series })
            }
        }
    }

    fun watchVod(item: VodItem) {
        if (item.streamUrl.startsWith("series:")) {
            val source = _uiState.value.playlists.firstOrNull { it.id == item.playlistId } ?: return
            viewModelScope.launch(Dispatchers.IO) {
                val list = PlaylistParsers.xtreamEpisodes(source, item.streamUrl.removePrefix("series:"))
                withContext(Dispatchers.Main) { episodes = list.map { item.copy(title = it.first, streamUrl = it.second) } }
            }
            return
        }
        episodes = emptyList()
        _uiState.update {
            it.copy(
                activeTab = NavTab.LIVE_TV,
                isLivePlayerOpen = true,
                playback = it.playback.copy(
                    isMultiView = false,
                    errorMessage = null,
                    errorMsg = null,
                    hopStatusMessage = "Now Playing: ${item.title}",
                    hopStatus = LocalizedMessage(R.string.msg_now_playing, listOf(item.title)),
                ),
            )
        }
        playerController.playUrl(item.streamUrl, resetHopCounter = true)
    }

    fun stepChannel(delta: Int) {
        val list = visibleChannels().ifEmpty { _uiState.value.allChannels }
        if (list.isEmpty()) return
        val curIdx = list.indexOfFirst { it.id == _uiState.value.currentChannelId }.coerceAtLeast(0)
        val nextIdx = (curIdx + delta + list.size) % list.size
        playChannel(list[nextIdx])
    }

    /**
     * A channel that fails stays on screen. It used to jump to the next channel, which reads as
     * the app changing the channel on him: he pressed a channel, so the failure belongs to that
     * channel and the error is shown there. Nothing moves.
     */
    private fun handleDeadChannelHop(attempt: Int, reason: String) {
        _uiState.update {
            it.copy(
                playback = it.playback.copy(
                    isBuffering = false,
                    errorMessage = "not available",
                    errorMsg = LocalizedMessage(R.string.player_not_available, emptyList()),
                    hopStatusMessage = null,
                    hopStatus = null,
                )
            )
        }
    }

    fun togglePlayPause() = playerController.togglePlayPause()

    fun seekFraction(fraction: Float) {
        val dur = playerController.durationMs()
        if (dur > 0L) playerController.seekTo((dur * fraction).toLong())
    }

    fun setVolume(vol: Float) {
        val clamped = vol.coerceIn(0f, 1f)
        playerController.setVolume(clamped)
        _uiState.update {
            it.copy(playback = it.playback.copy(volume = clamped, isMuted = clamped <= 0.01f))
        }
    }

    fun toggleMute() {
        val cur = _uiState.value.playback
        val newMuted = !cur.isMuted
        playerController.setVolume(if (newMuted) 0f else cur.volume.coerceAtLeast(0.5f))
        _uiState.update { it.copy(playback = it.playback.copy(isMuted = newMuted)) }
    }

    fun openMultiView() {
        _uiState.update {
            it.copy(
                activeTab = NavTab.LIVE_TV,
                isLivePlayerOpen = true,
                showGuideOptions = false,
                playback = it.playback.copy(
                    isMultiView = true,
                    focusedMultiViewSlot = it.playback.focusedMultiViewSlot.coerceIn(0, 3),
                ),
            )
        }
    }

    fun toggleMultiView() {
        _uiState.update {
            val next = !it.playback.isMultiView
            it.copy(
                activeTab = NavTab.LIVE_TV,
                isLivePlayerOpen = true,
                playback = it.playback.copy(
                    isMultiView = next,
                    focusedMultiViewSlot = it.playback.focusedMultiViewSlot.coerceIn(0, 3),
                ),
            )
        }
    }

    fun toggleRecordChannel(channelId: String) {
        _uiState.update { state ->
            val next = state.recordingChannelIds.toMutableSet()
            val added = next.add(channelId)
            if (!added) next.remove(channelId)
            val chName = state.allChannels.firstOrNull { it.id == channelId }
                ?.let { NameCleaner.displayName(it.rawName, state.settings.cleanChannelNames) }
                ?: "channel"
            state.copy(
                recordingChannelIds = next,
                syncStatusMessage = if (added) "Recording marked for $chName" else "Recording stopped for $chName",
                syncStatus = LocalizedMessage(
                    if (added) R.string.msg_rec_started else R.string.msg_rec_stopped,
                    listOf(chName),
                ),
            )
        }
    }

    fun restartPlayback() {
        val current = _uiState.value.allChannels.firstOrNull { it.id == _uiState.value.currentChannelId }
        val dur = playerController.durationMs()
        if (dur > 0L) {
            playerController.seekTo(0L)
        } else if (current != null) {
            playerController.playUrl(current.streamUrl, resetHopCounter = true)
        }
        _uiState.update {
            it.copy(
                playback = it.playback.copy(positionMs = 0L, isPlaying = true),
                syncStatusMessage = "Restarted from the beginning",
                syncStatus = LocalizedMessage(R.string.msg_restarted),
            )
        }
    }

    fun focusMultiViewSlot(slot: Int) {
        _uiState.update {
            it.copy(playback = it.playback.copy(focusedMultiViewSlot = slot.coerceIn(0, 3)))
        }
    }

    fun toggleFullscreen() {
        _uiState.update {
            it.copy(playback = it.playback.copy(isFullscreen = !it.playback.isFullscreen))
        }
    }

    fun selectAudioTrack(option: TrackOption) {
        playerController.selectTrack(option, C.TRACK_TYPE_AUDIO)
    }

    fun selectSubtitleTrack(option: TrackOption?) {
        if (option == null) playerController.disableSubtitles()
        else playerController.selectTrack(option, C.TRACK_TYPE_TEXT)
    }

    fun toggleFavorite(channelId: String) {
        viewModelScope.launch {
            repo.saveSettings { s ->
                val next = s.favoriteChannelIds.toMutableSet()
                if (!next.add(channelId)) next.remove(channelId)
                s.copy(favoriteChannelIds = next)
            }
        }
    }

    fun hideChannel(channelId: String) {
        viewModelScope.launch {
            repo.saveSettings { s -> s.copy(hiddenChannelIds = s.hiddenChannelIds + channelId) }
        }
    }

    fun unhideChannel(channelId: String) {
        viewModelScope.launch {
            repo.saveSettings { s -> s.copy(hiddenChannelIds = s.hiddenChannelIds - channelId) }
        }
    }

    /** Hidden groups leave the column and the list with their channels, so zapping cannot reach them. */
    fun hideGroup(group: String) {
        _uiState.update {
            it.copy(selectedCategory = if (it.selectedCategory == group) "All Channels" else it.selectedCategory)
        }
        viewModelScope.launch {
            repo.saveSettings { s -> s.copy(hiddenGroups = s.hiddenGroups + group) }
        }
    }

    fun unhideGroup(group: String) {
        viewModelScope.launch {
            repo.saveSettings { s -> s.copy(hiddenGroups = s.hiddenGroups - group) }
        }
    }

    /** His own name for a group. The channels keep the playlist's own name, so nothing breaks. */
    fun renameGroup(original: String, newName: String) {
        val clean = newName.trim()
        updateSetting { s ->
            val renames = s.groupRenames.toMutableMap()
            if (clean.isEmpty() || clean == original) renames.remove(original) else renames[original] = clean
            s.copy(groupRenames = renames)
        }
    }

    fun moveGroup(name: String, delta: Int) {
        val channels = _uiState.value.allChannels
        updateSetting { s -> s.copy(groupOrder = movedGroupOrder(channels, s, name, delta)) }
    }

    fun updateSetting(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repo.saveSettings(transform) }
    }

    fun setShowThemeSettings(show: Boolean) {
        _uiState.update { it.copy(showThemeSettings = show) }
    }

    // Settings is a card over the current screen, not a tab: opening it leaves whatever is
    // underneath where it was, and closing it puts focus back on that screen.
    fun setShowSettings(show: Boolean) {
        _uiState.update {
            it.copy(
                showSettings = show,
                showThemeSettings = if (show) it.showThemeSettings else false,
            )
        }
    }

    fun updateTheme(theme: ThemeConfig) {
        _uiState.update { it.copy(settings = it.settings.copy(theme = theme)) }
        viewModelScope.launch {
            repo.saveExplicitTheme(theme)
        }
    }

    fun setLanguage(code: String) {
        val normalized = com.example.data.AppLanguage.fromCode(code).code
        _uiState.update { it.copy(settings = it.settings.copy(languageCode = normalized)) }
        viewModelScope.launch {
            repo.saveSettings { s -> s.copy(languageCode = normalized) }
        }
    }

    fun moveChannelToGroup(channelId: String, newGroup: String) {
        val updated = _uiState.value.allChannels.map { ch ->
            if (ch.id == channelId) ch.copy(group = newGroup) else ch
        }
        val chName = _uiState.value.allChannels.firstOrNull { it.id == channelId }
            ?.let { NameCleaner.displayName(it.rawName, _uiState.value.settings.cleanChannelNames) }
            ?: "channel"
        _uiState.update {
            it.copy(
                allChannels = updated,
                syncStatusMessage = "Moved $chName to $newGroup",
                syncStatus = LocalizedMessage(R.string.msg_moved_group, listOf(chName, newGroup)),
            )
        }
        viewModelScope.launch { repo.saveCachedChannels(updated) }
    }

    fun addM3uPlaylist(name: String, url: String, guides: List<String>) {
        val src = PlaylistSource(
            id = "m3u_${UUID.randomUUID().toString().take(8)}",
            name = name,
            type = PlaylistType.M3U,
            url = url,
            epgUrls = guides.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            enabled = true,
            lastUpdatedMs = System.currentTimeMillis(),
        )
        val updated = _uiState.value.playlists + src
        _uiState.update {
            it.copy(
                playlists = updated,
                syncStatusMessage = "Fetching $name...",
                syncStatus = LocalizedMessage(R.string.msg_fetching, listOf(name)),
                isLoadingContent = true,
            )
        }
        runLockedRefresh(
            initialMessage = LocalizedMessage(R.string.msg_fetching, listOf(name)),
            legacyMessage = "Fetching $name...",
        ) {
            repo.savePlaylists(updated)
            refreshPlaylistChannels(src)
        }
    }

    fun addXtreamPlaylist(
        name: String,
        serverUrl: String,
        username: String,
        password: String,
        guides: List<String> = emptyList(),
    ) {
        val src = PlaylistSource(
            id = "xt_${UUID.randomUUID().toString().take(8)}",
            name = name,
            type = PlaylistType.XTREAM,
            url = serverUrl,
            username = username,
            password = password,
            // Per playlist, so his own playlist can carry his own guides.
            epgUrls = guides.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            enabled = true,
            lastUpdatedMs = System.currentTimeMillis(),
        )
        val updated = _uiState.value.playlists + src
        _uiState.update { it.copy(playlists = updated) }
        runLockedRefresh(
            initialMessage = LocalizedMessage(R.string.msg_connecting, listOf(name)),
            legacyMessage = "Connecting to $name...",
        ) {
            repo.savePlaylists(updated)
            refreshPlaylistChannels(src)
        }
    }

    fun togglePlaylistEnabled(playlistId: String, enabled: Boolean) {
        val updated = _uiState.value.playlists.map {
            if (it.id == playlistId) it.copy(enabled = enabled) else it
        }
        _uiState.update { it.copy(playlists = updated) }
        viewModelScope.launch { repo.savePlaylists(updated) }
    }

    fun deletePlaylist(playlistId: String) {
        val updatedPlaylists = _uiState.value.playlists.filterNot { it.id == playlistId }
        val updatedChannels = _uiState.value.allChannels.filterNot { it.playlistId == playlistId }
        _uiState.update {
            it.copy(
                playlists = updatedPlaylists,
                allChannels = updatedChannels,
                showIntro = updatedPlaylists.isEmpty() && !_uiState.value.settings.hasCompletedIntro,
            )
        }
        viewModelScope.launch {
            repo.savePlaylists(updatedPlaylists)
            repo.saveCachedChannels(updatedChannels)
        }
    }

    private fun runLockedRefresh(
        initialMessage: LocalizedMessage? = null,
        legacyMessage: String? = null,
        // A cold load on his line is a 15 s fetch plus a 14 s parse; the old 12 s cap
        // cancelled the refresh mid-parse and reported a timeout on work that would finish.
        timeoutMs: Long = 90_000L,
        block: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    syncStatusMessage = legacyMessage ?: it.syncStatusMessage,
                    syncStatus = initialMessage ?: it.syncStatus,
                    isLoadingContent = true,
                )
            }
            try {
                val completed = withTimeoutOrNull(timeoutMs) {
                    block()
                    true
                }
                if (completed != true) {
                    _uiState.update {
                        it.copy(
                            syncStatusMessage = "Load timed out — please try again",
                            syncStatus = LocalizedMessage(R.string.msg_load_timeout),
                        )
                    }
                }
            } catch (e: Exception) {
                val reason = e.message ?: "error"
                _uiState.update {
                    it.copy(
                        syncStatusMessage = "Load failed: $reason",
                        syncStatus = LocalizedMessage(R.string.msg_load_failed, listOf(reason)),
                    )
                }
            } finally {
                _uiState.update { it.copy(isLoadingContent = false) }
            }
        }
    }

    fun dismissSyncStatus() {
        _uiState.update { it.copy(syncStatus = null, syncStatusMessage = null) }
    }

    /** Set when the opening animation has handed over; the playlist load waits for it. */
    private var openingFinished = false

    /**
     * Called once the opening animation ends. The eleven-thousand-row fetch and parse run from
     * here rather than during the intro, so they do not compete with it for the CPU on a small
     * device and the intro is not starved of its first frames.
     */
    fun onOpeningAnimationFinished() {
        if (openingFinished) return
        openingFinished = true
        loadBundledPlaylistIfNeeded()
        // A cold start that finds the channel list in the cache never refetches the playlist, so
        // the guide has to be fetched on its own or it stays empty for ever.
        viewModelScope.launch(Dispatchers.IO) {
            delay(5_000)
            val state = _uiState.value
            val guides = state.playlists.filter { it.enabled }.flatMap { playlist ->
                if (playlist.type == PlaylistType.BUNDLED) BundledPlaylist.epgManifests else guideUrlsFor(playlist)
            }
            if (guides.any { it.startsWith("http") } && state.epgByMatchKey.isEmpty()) {
                runCatching { refreshEpgInternal() }
            }
        }
    }

    /**
     * The bundled free source is a real playlist on a real URL: eleven thousand channels, its own
     * groups, its own tvg-id and tvg-logo. Fetch it once on a cold or stale start so the guide
     * shows a line instead of the ten-channel offline demo.
     */
    private fun loadBundledPlaylistIfNeeded() {
        if (bundledLoadStarted) return
        val state = _uiState.value
        val source = state.playlists.firstOrNull { it.id == BundledPlaylist.PLAYLIST_ID && it.enabled }
            ?: return
        val hasRealChannels = state.allChannels.count { it.playlistId == source.id } > BundledPlaylist.channels.size
        val stale = System.currentTimeMillis() - source.lastUpdatedMs > 24L * 60L * 60L * 1000L
        if (hasRealChannels && !stale) return
        bundledLoadStarted = true
        // No loading lock: the guide already draws its skeleton, and the remote has to work while
        // the list is on its way instead of being swallowed by a full-screen blocker.
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { refreshPlaylistChannels(source) }
        }
    }


    fun refreshAllPlaylists() {
        runLockedRefresh(
            initialMessage = LocalizedMessage(R.string.msg_refreshing_all),
            legacyMessage = "Refreshing playlists & EPG...",
        ) {
            // The bundled free source is a real playlist on a real URL, not a hardcoded list,
            // so it is fetched like any other. Its ten-channel list is only the offline fallback.
            _uiState.value.playlists.filter { it.enabled }.forEach { src ->
                refreshPlaylistChannels(src)
            }
        }
        // The guide is its own job: a 39MB document takes a minute to walk, and holding the
        // refresh lock for that long would stall the playlist fetch behind it.
        viewModelScope.launch(Dispatchers.IO) { runCatching { refreshEpgInternal(force = true) } }
    }

    /**
     * The bundled source is a real playlist on a real URL. Fetch it, time the fetch and the parse
     * on the device's own clock so the numbers can be read out of logcat, and fall back to whatever
     * is cached (or the ten-channel offline demo) when the network is not there.
     */
    private fun fetchBundledChannels(
        source: PlaylistSource,
        onOfflineDemo: () -> Unit,
        onEpgUrl: (String) -> Unit = {},
    ): Result<List<Channel>> {
        var lastError: Throwable? = null
        // Two rounds over every mirror: a blocked host costs a few seconds, not the whole start.
        for (round in 0 until 2) {
            for (url in BundledPlaylist.mirrors) {
                val started = System.currentTimeMillis()
                val fetched = PlaylistParsers.fetchText(url, connectTimeoutSeconds = 4, readTimeoutSeconds = 20)
                val elapsed = System.currentTimeMillis() - started
                val body = fetched.getOrNull()
                if (body != null && body.contains("#EXTINF")) {
                    // Say out loud whether the playlist named a guide, so a run can prove it either way.
                    val headerEpg = PlaylistParsers.parseHeaderEpgUrl(body)
                    android.util.Log.i("TVPERF", "bundled epg header=${headerEpg ?: "none"}")
                    headerEpg?.let(onEpgUrl)
                    val parseStart = System.currentTimeMillis()
                    val parsed = PlaylistParsers.parseM3u(body, source.id, startChannelNumber = 1)
                    android.util.Log.i(
                        "TVPERF",
                        "bundled ok host=${url.substringAfter("//").substringBefore("/")} bytes=${body.length} " +
                            "fetchMs=$elapsed parseMs=${System.currentTimeMillis() - parseStart} channels=${parsed.size}",
                    )
                    if (parsed.isNotEmpty()) return Result.success(parsed)
                } else {
                    lastError = fetched.exceptionOrNull() ?: IllegalStateException("empty or not a playlist")
                    android.util.Log.i(
                        "TVPERF",
                        "bundled fail host=${url.substringAfter("//").substringBefore("/")} ms=$elapsed " +
                            "reason=${lastError?.javaClass?.simpleName}: ${lastError?.message}",
                    )
                }
            }
            if (round == 0) runCatching { Thread.sleep(1_500L) }
        }
        // Cached copy first, but only if it is a real list rather than the ten-channel demo.
        val cached = repo.loadCachedChannelsSync().filter { it.playlistId == source.id }
        if (cached.size > BundledPlaylist.channels.size) {
            android.util.Log.i("TVPERF", "bundled fallback=cache channels=${cached.size}")
            return Result.success(cached)
        }
        android.util.Log.i("TVPERF", "bundled fallback=demo channels=${BundledPlaylist.channels.size} last=${lastError?.javaClass?.simpleName}")
        onOfflineDemo()
        return Result.failure(lastError ?: IllegalStateException("no mirror served the free playlist"))
    }

    private suspend fun refreshPlaylistChannels(source: PlaylistSource) = withContext(Dispatchers.IO) {
        var offlineDemo = false
        // The playlist names its own guide in its #EXTM3U header (the free list does). Until now
        // nothing read that header, the bundled source had an empty epgUrl, the guide fetch
        // filtered it out, and every row in the guide read "No guide".
        var discoveredEpg: String? = null
        val fetched: Result<List<Channel>> = when (source.type) {
            PlaylistType.BUNDLED -> fetchBundledChannels(
                source,
                onOfflineDemo = { offlineDemo = true },
                onEpgUrl = { discoveredEpg = it },
            )
            // A block page or an empty body parses to zero rows; that is a failure, not a playlist,
            // and it must not replace the channels he already has.
            PlaylistType.M3U -> PlaylistParsers.fetchText(
                source.url,
                connectTimeoutSeconds = 8,
                readTimeoutSeconds = 45,
            ).mapCatching { text ->
                PlaylistParsers.parseHeaderEpgUrl(text)?.let { discoveredEpg = it }
                val parsed = PlaylistParsers.parseM3u(
                    text,
                    source.id,
                    startChannelNumber = _uiState.value.allChannels.size + 1,
                )
                if (parsed.isEmpty()) error("the playlist came back empty")
                parsed
            }
            PlaylistType.XTREAM -> PlaylistParsers.fetchXtreamChannels(source).mapCatching {
                if (it.isEmpty()) error("the Xtream source returned no channels") else it
            }
        }
        fetched.fold(
            onSuccess = { list ->
                val merged = _uiState.value.allChannels.filterNot { it.playlistId == source.id } + list
                android.util.Log.i(
                    "TVPERF",
                    "list applied playlist=${source.id} channels=${list.size} atMs=${System.currentTimeMillis()}",
                )
                val updatedPlaylists = _uiState.value.playlists.map { pl ->
                    val updated = when {
                        pl.id != source.id -> pl
                        offlineDemo -> pl.copy(
                            name = "TV+ Free Live (offline demo)",
                            channelCount = list.size,
                            lastUpdatedMs = System.currentTimeMillis(),
                        )
                        pl.type == PlaylistType.BUNDLED -> pl.copy(
                            name = "TV+ Free Live",
                            channelCount = list.size,
                            lastUpdatedMs = System.currentTimeMillis(),
                        )
                        else -> pl.copy(channelCount = list.size, lastUpdatedMs = System.currentTimeMillis())
                    }
                    // A guide he added wins; the playlist's own header only fills an empty list.
                    val guide = discoveredEpg
                    if (updated.epgUrls.isEmpty() && !guide.isNullOrBlank()) updated.copy(epgUrls = listOf(guide)) else updated
                }
                // A demo fallback is not the playlist: caching it would make the next start look
                // like a successful load and hide the failure.
                if (!offlineDemo) {
                    repo.saveCachedChannels(merged)
                    repo.savePlaylists(updatedPlaylists)
                } else {
                    repo.savePlaylists(updatedPlaylists)
                }
                _uiState.update {
                    it.copy(
                        allChannels = merged,
                        playlists = updatedPlaylists,
                        syncStatusMessage = if (offlineDemo) {
                            "Free playlist unavailable, showing the offline demo"
                        } else {
                            "Loaded ${list.size} channels from ${source.name}"
                        },
                        // The demo fallback says so out loud instead of looking like a load.
                        syncStatus = if (offlineDemo) {
                            LocalizedMessage(R.string.msg_free_playlist_offline)
                        } else {
                            LocalizedMessage(R.string.msg_loaded_channels, listOf(list.size, source.name))
                        },
                    )
                }
                // A guide URL that arrived with the playlist is only worth anything once the
                // programmes are fetched for it - and only after the new channel list is in state,
                // or the guide is filtered against the demo list and covers nothing.
                if (!offlineDemo && updatedPlaylists.any { it.id == source.id && guideUrlsFor(it).isNotEmpty() }) {
                    runCatching { refreshEpgInternal() }
                }
            },
            onFailure = { e ->
                _uiState.update {
                    val reason = e.message ?: "offline"
                    it.copy(
                        syncStatusMessage = "Failed ${source.name}: $reason",
                        syncStatus = LocalizedMessage(R.string.msg_failed_source, listOf(source.name, reason)),
                    )
                }
            },
        )
    }

    fun refreshEpg() {
        // Never behind a lock: the guide is fetched on its own so nothing waits on it.
        viewModelScope.launch(Dispatchers.IO) { runCatching { refreshEpgInternal(force = true) } }
    }

    /**
     * The guide carries a tvg-id on every row and the guide file keys its programmes by that same
     * id, so each programme is indexed under both its channel id and its display name: the id is
     * an exact match, the name is the fallback for a guide whose ids do not line up.
     */
    private fun indexEpg(programmes: List<Programme>): Map<String, List<Programme>> {
        val byKey = LinkedHashMap<String, MutableList<Programme>>()
        programmes.forEach { p ->
            byKey.getOrPut(p.channelMatchKey) { mutableListOf() }.add(p)
            if (p.epgChannelId.isNotBlank()) {
                val idKey = NameCleaner.epgMatchKey(p.epgChannelId)
                if (idKey != p.channelMatchKey) byKey.getOrPut(idKey) { mutableListOf() }.add(p)
            }
        }
        return byKey
    }

    /** The guide URLs whose programmes are already in state, so a guide is fetched once. */
    private var guideSourcesParsed: List<String> = emptyList()

    /**
     * One guide fetch at a time. Two can be started by the same cold start (the demo list, then
     * the real one), and the slower of the two used to finish last and overwrite the fuller result
     * with its own empty one: the coverage line read 11 of 11,126 while 21,465 programmes were
     * already in hand.
     */
    private val epgMutex = Mutex()

    // A plain filename that ends in .tsv.gz, which is what makes PlaylistParsers treat the guide as
    // the compact format. Anything else would be handed to the XMLTV parser and produce nothing.
    private val GUIDE_NAME = Regex("^[A-Za-z0-9][A-Za-z0-9._-]*\\.tsv\\.gz$")
    private val MANIFEST_CACHE_MS = 10 * 60 * 1000L
    private val FALLBACK_CACHE_MS = 60 * 1000L
    private val MANIFEST_CONNECT_TIMEOUT_MS = 1_500
    private val MANIFEST_READ_TIMEOUT_MS = 4_000

    /** The manifest last read, and when. A cold start costs one small request, not one per draw. */
    private var epgManifestCache: Pair<Long, List<String>>? = null

    /**
     * The last failed answer, and when. Without this every refresh re-paid up to sixteen seconds of
     * timeouts with no loading state on screen, and the guide sat empty for that long on a network
     * that simply could not reach the manifest. Short, because a manifest is cheap to re-read and
     * the cache-buster already guarantees the next attempt is fresh.
     */
    private var epgFallbackCache: Pair<Long, List<String>>? = null

    /**
     * The guide URLs named by our own manifest, in mirror order.
     *
     * The manifest names the current build of the guide by content hash; the guide itself sits
     * beside it in the same directory. A fixed file name is never used for it, because a CDN
     * caches files independently and a fixed name is what let a guide and an index from two
     * different builds be paired.
     *
     * If no manifest answers, or it names nothing usable, the provider's own guide is used
     * exactly as before and one log line says so. That is the behaviour of today, kept as the
     * floor rather than as the plan: the provider's guide covers the provider's channels, not his.
     */
    private fun bundledGuideUrls(force: Boolean = false): List<String> {
        val now = System.currentTimeMillis()
        val cached = epgManifestCache
        if (!force && cached != null && now - cached.first < MANIFEST_CACHE_MS && cached.second.isNotEmpty()) {
            return cached.second
        }
        val fallback = epgFallbackCache
        if (!force && fallback != null && now - fallback.first < FALLBACK_CACHE_MS) {
            return fallback.second
        }
        for (manifestUrl in BundledPlaylist.epgManifests) {
            val started = System.currentTimeMillis()
            // Cache-buster on the manifest only: the manifest must always be the current one, and
            // the guide it names is content-addressed so its URL must stay stable. See the note on
            // BundledPlaylist.epgManifests for the day this cost us.
            val manifestRequest = manifestUrl + "?t=" + System.currentTimeMillis()
            val resolved = runCatching {
                val connection = java.net.URL(manifestRequest).openConnection()
                // Short: two mirrors at four seconds each is sixteen seconds of nothing on screen.
                connection.connectTimeout = MANIFEST_CONNECT_TIMEOUT_MS
                connection.readTimeout = MANIFEST_READ_TIMEOUT_MS
                connection.setRequestProperty("Cache-Control", "no-cache")
                val text = connection.getInputStream().bufferedReader().use { it.readText() }
                val manifest = org.json.JSONObject(text)
                val name = manifest.optString("guide").trim()
                // The suffix is what selects the compact parser: a name that is not a plain
                // .tsv.gz is parsed as XMLTV and yields nothing at all, silently.
                when {
                    !GUIDE_NAME.matches(name) -> null
                    name.startsWith("http://") || name.startsWith("https://") -> name
                    else -> manifestUrl.substringBeforeLast('/') + "/" + name
                }
            }.getOrNull()
            if (resolved != null) {
                val host = manifestUrl.substringAfter("//").substringBefore('/')
                android.util.Log.i(
                    "TVPERF",
                    "epg manifest host=$host file=${resolved.substringAfterLast('/')} " +
                        "ms=${System.currentTimeMillis() - started}",
                )
                epgManifestCache = System.currentTimeMillis() to listOf(resolved)
                return listOf(resolved)
            }
        }
        android.util.Log.i("TVPERF", "epg manifest none answered, falling back to the provider guide")
        epgFallbackCache = System.currentTimeMillis() to BundledPlaylist.providerGuideMirrors
        return BundledPlaylist.providerGuideMirrors
    }

    private suspend fun refreshEpgInternal(force: Boolean = false) = epgMutex.withLock {
        refreshEpgLocked(force)
    }

    private suspend fun refreshEpgLocked(force: Boolean) = withContext(Dispatchers.IO) {
        // Every guide every enabled playlist carries, in the order he added them, once each.
        // The bundled playlist is ours, so its guide is the compact one built for its own
        // channels and served beside the playlist; its mirrors are tried in order and the first
        // that answers is the one used. His own guides keep their own URLs.
        val chains: List<List<String>> = _uiState.value.playlists
            .filter { it.enabled }
            .map { playlist ->
                if (playlist.type == PlaylistType.BUNDLED) bundledGuideUrls(force)
                else guideUrlsFor(playlist)
            }
            .map { urls -> urls.map { it.trim() }.filter { it.startsWith("http") }.distinct() }
            .filter { it.isNotEmpty() }
        val guides = chains.flatten().distinct()
        // Fetched once: a guide set already parsed in this session is not walked again just
        // because something else changed in the state. A manual refresh passes force.
        if (!force && guides == guideSourcesParsed && _uiState.value.epgByMatchKey.isNotEmpty()) {
            android.util.Log.i("TVPERF", "epg skip guides=${guides.size} already parsed")
            return@withContext
        }
        _uiState.update { it.copy(epgLoading = true) }
        // The hardcoded schedule only describes the ten demo names. Merging it into a real
        // playlist invents programmes for channels that happen to share a name.
        val showingDemo = _uiState.value.allChannels.size <= BundledPlaylist.channels.size
        val local = if (showingDemo) BundledPlaylist.generateLocalEpg() else emptyList()
        val remoteProgs = mutableListOf<Programme>()
        // Only the programmes for channels he actually has, and only up to a hard cap: one guide
        // can be 39MB of XML covering a whole country, most of which is not in his list.
        val wanted = _uiState.value.allChannels.mapNotNullTo(HashSet()) {
            it.tvgId.takeIf { id -> id.isNotBlank() }?.lowercase()
        }
        chains.forEach { chain ->
            for (guideUrl in chain) {
                val startedParse = System.currentTimeMillis()
                // Read the document as it arrives. Holding it as a String needs a 134MB allocation,
                // which is an OutOfMemoryError on the emulator and would be worse on his stick, so
                // the gzip is decompressed straight into the parser. A compact guide is read line by
                // line; the provider's XML is walked by the pull parser.
                val compact = PlaylistParsers.isCompactGuide(guideUrl)
                val parsed = PlaylistParsers.openGuideStream(guideUrl).mapCatching { stream ->
                    stream.use {
                        if (compact) PlaylistParsers.parseCompactGuideStreaming(it, allowedChannelIds = wanted)
                        else PlaylistParsers.parseXmltvStreaming(it, allowedChannelIds = wanted)
                    }
                }
                parsed.onSuccess { progs ->
                    android.util.Log.i(
                        "TVPERF",
                        "epg url=${guideUrl.substringBefore("?").substringAfter("//").take(40)} compact=$compact wanted=${wanted.size} " +
                            "programmes=${progs.size} parseMs=${System.currentTimeMillis() - startedParse}",
                    )
                    remoteProgs.addAll(progs)
                    if (progs.isNotEmpty()) break
                }.onFailure { e ->
                    android.util.Log.i("TVPERF", "epg fail url=${guideUrl.substringBefore("?").substringAfter("//").take(40)} ${e.javaClass.simpleName}: ${e.message}")
                }
            }
        }
        // Only a guide that actually produced programmes counts as parsed: a fetch that failed
        // leaves the list empty and is retried on the next trigger instead of being written off.
        if (remoteProgs.isNotEmpty()) guideSourcesParsed = guides
        val merged = local + remoteProgs
        repo.saveCachedEpg(merged)
        val byKey = indexEpg(merged)
        // He should be able to see at a glance whether his guide is the reason the column is empty,
        // so count how many channels in the list the guide actually has programmes for.
        val all = _uiState.value.allChannels
        val covered = all.count { ch ->
            (ch.tvgId.isNotBlank() && byKey.containsKey(NameCleaner.epgMatchKey(ch.tvgId))) ||
                byKey.containsKey(NameCleaner.epgMatchKey(ch.rawName))
        }
        val guideNames = guides.map { u ->
            val host = u.substringAfter("//").substringBefore("/")
            val file = u.substringBefore("?").substringAfterLast("/")
            "$host/$file"
        }
        val summary = when {
            guideNames.isEmpty() -> "No guide added. Add one in Settings, Playlists."
            guideNames.size == 1 -> "${guideNames.first()} covers $covered of ${all.size} channels"
            else -> "${guideNames.size} guides cover $covered of ${all.size} channels"
        }
        android.util.Log.i("TVPERF", "epg coverage covered=$covered total=${all.size} guides=${guideNames.size} guide=${guideNames.firstOrNull() ?: "none"}")
        _uiState.update {
            it.copy(
                epgLoading = false,
                epgSummary = summary,
                epgByMatchKey = byKey,
                syncStatusMessage = if (remoteProgs.isEmpty()) "Guide refreshed (local EPG ready)" else "EPG synced (${remoteProgs.size} programmes)",
                syncStatus = if (remoteProgs.isEmpty()) {
                    LocalizedMessage(R.string.msg_guide_refreshed_local)
                } else {
                    LocalizedMessage(R.string.msg_epg_synced, listOf(remoteProgs.size))
                },
            )
        }
    }

    /**
     * One press in Settings: fetch the logo index and the overrides again, swap them in only
     * if they parse and are not empty, drop the cached logo images, and report the new count
     * in the same row. Never leaves him with no library: on any failure the old files stay.
     */
    fun refreshLogos() {
        if (_uiState.value.logoRefresh.running) return
        viewModelScope.launch {
            _uiState.update { it.copy(logoRefresh = it.logoRefresh.copy(running = true, message = "")) }
            val ctx = getApplication<Application>()
            val outcome = LogoLibrary.refreshNow(ctx)
            if (outcome.ok) {
                runCatching { LogoImageLoader.get(ctx).memoryCache?.clear() }
                runCatching { LogoImageLoader.get(ctx).diskCache?.clear() }
            }
            val message = if (outcome.ok) {
                "${outcome.keys} logos loaded"
            } else {
                outcome.error
            }
            _uiState.update {
                it.copy(
                    logoRefresh = LogoRefreshState(
                        running = false,
                        keys = outcome.keys,
                        dateLabel = outcome.dateLabel,
                        message = message,
                    )
                )
            }
        }
    }

    fun checkForUpdates() {
        viewModelScope.launch {
            _uiState.update { it.copy(updateStatus = it.updateStatus.copy(checking = true)) }
            val result = repo.checkForUpdates()
            _uiState.update { it.copy(updateStatus = result) }
        }
    }

    /** Downloads the release APK and hands it to the system installer. */
    fun downloadAndInstallUpdate() {
        val status = _uiState.value.updateStatus
        if (status.apkUrl.isBlank() || status.statusKey == "downloading") return
        val ctx = getApplication<Application>()
        // Android 8 and later refuse an install from an app that has not been granted "install
        // unknown apps". Without this the installer intent is dropped and the screen does not
        // change at all, which is what he saw. Ask for the permission first, out loud, and send
        // him straight to this app's own switch rather than into the system settings maze.
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            _uiState.update {
                it.copy(updateStatus = it.updateStatus.copy(
                    statusKey = "permission",
                    statusMessage = "Allow TV+ to install apps on this device, then press Install update again",
                ))
            }
            val ask = Intent(
                android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                android.net.Uri.parse("package:${ctx.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { ctx.startActivity(ask) }.onFailure { err ->
                _uiState.update {
                    it.copy(updateStatus = it.updateStatus.copy(
                        statusKey = "error",
                        statusMessage = "This device will not open its install-permission screen: " +
                            (err.message ?: err.javaClass.simpleName),
                    ))
                }
            }
            return
        }
        viewModelScope.launch {
            _uiState.update {
                it.copy(updateStatus = it.updateStatus.copy(statusKey = "downloading", statusMessage = "Downloading 0%"))
            }
            repo.downloadUpdateApk(status.apkUrl, status.latestVersion) { pct, bytesRead, total ->
                val label = if (pct >= 0) {
                    "Downloading $pct%"
                } else {
                    // The server sent no length; show what has arrived instead of a stuck 0%.
                    "Downloading ${bytesRead / (1024 * 1024)} MB"
                }
                _uiState.update {
                    it.copy(updateStatus = it.updateStatus.copy(statusMessage = label))
                }
            }.fold(
                onSuccess = { file ->
                    // The installer is handed a real file or it is not opened at all. A zero-byte
                    // or missing download used to reach startActivity and die there with no message.
                    if (!file.exists() || file.length() == 0L) {
                        _uiState.update {
                            it.copy(updateStatus = it.updateStatus.copy(
                                statusKey = "error",
                                statusMessage = "The download finished but produced no file. Press Check again.",
                            ))
                        }
                        return@fold
                    }
                    _uiState.update {
                        it.copy(updateStatus = it.updateStatus.copy(
                            statusKey = "ready",
                            statusMessage = "Downloaded %.1f MB. Opening the installer".format(file.length() / 1048576f),
                        ))
                    }
                    installApk(file)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(updateStatus = it.updateStatus.copy(statusKey = "error", statusMessage = "Download failed: ${error.message ?: "unknown error"}"))
                    }
                },
            )
        }
    }

    private fun installApk(file: File) {
        val ctx = getApplication<Application>()
        runCatching {
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                // Some installers only take the grant from the clip data, and then refuse the URI
                // with no message of their own.
                clipData = android.content.ClipData.newRawUri("update", uri)
            }
            val resolved = ctx.packageManager.resolveActivity(intent, 0)
            if (resolved == null) {
                _uiState.update { state ->
                    state.copy(updateStatus = state.updateStatus.copy(
                        statusKey = "error",
                        statusMessage = "No app on this device will open an APK installer",
                    ))
                }
                return
            }
            ctx.startActivity(intent)
        }.onFailure { err ->
            _uiState.update { state ->
                state.copy(updateStatus = state.updateStatus.copy(
                    statusKey = "error",
                    statusMessage = "Could not open the installer: " + (err.message ?: err.javaClass.simpleName),
                ))
            }
        }
    }

    fun clearCrashReports() {
        repo.clearCrashReports()
        _uiState.update { it.copy(crashReports = emptyList()) }
    }

    override fun onCleared() {
        super.onCleared()
        playerController.release()
    }

    private fun programmesFor(channel: Channel?): List<Programme> {
        if (channel == null || !_uiState.value.settings.epgEnabled) return emptyList()
        val byKey = _uiState.value.epgByMatchKey
        // The provider's channel id is the reliable match; the name is only the fallback.
        val byId = channel.tvgId.takeIf { it.isNotBlank() }?.let { byKey[NameCleaner.epgMatchKey(it)] }
        return byId ?: byKey[NameCleaner.epgMatchKey(channel.rawName)].orEmpty()
    }

    fun activeProgrammeFor(channel: Channel?): Programme? {
        val now = _uiState.value.nowMs
        return programmesFor(channel).firstOrNull { now >= it.startMs && now < it.endMs }
    }

    fun nextProgrammeFor(channel: Channel?): Programme? {
        val now = _uiState.value.nowMs
        return programmesFor(channel).filter { it.startMs > now }.minByOrNull { it.startMs }
    }

    /** The programme after the next one, for the banner's Then row. */
    fun thenProgrammeFor(channel: Channel?): Programme? {
        val now = _uiState.value.nowMs
        val upcoming = programmesFor(channel).filter { it.startMs > now }.sortedBy { it.startMs }
        return upcoming.getOrNull(1)
    }

    /** The playlist's own guides, or for Xtream the server's xmltv.php when none was added. */
    private fun guideUrlsFor(playlist: PlaylistSource): List<String> {
        if (playlist.type != PlaylistType.XTREAM || playlist.epgUrls.isNotEmpty()) return playlist.epgUrls
        val user = java.net.URLEncoder.encode(playlist.username.orEmpty(), "UTF-8")
        val pass = java.net.URLEncoder.encode(playlist.password.orEmpty(), "UTF-8")
        return listOf("${playlist.url.trimEnd('/')}/xmltv.php?username=$user&password=$pass")
    }
}

/** What one blocking read of the on-device cache gives the first UI state. */
private data class WarmStartState(
    val playlists: List<PlaylistSource>,
    val channels: List<Channel>,
    val epg: List<Programme>,
    val crashes: List<CrashReport>,
    val settings: AppSettings,
)
