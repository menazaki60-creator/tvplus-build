package com.example.data

import com.example.BuildConfig

import androidx.compose.runtime.Immutable

enum class NavTab(val label: String) {
    LIVE_TV("Live TV"),
    MOVIES("Movies"),
    SERIES("Series"),
    SETTINGS("Settings"),
}

enum class AppLanguage(val code: String, val isRtl: Boolean) {
    EN("en", false),
    AR("ar", true),
    FR("fr", false),
    ES("es", false);

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: EN
    }
}

@Immutable
data class LocalizedMessage(
    val resId: Int,
    val args: List<Any> = emptyList(),
)

enum class PlaylistType {
    BUNDLED,
    M3U,
    XTREAM,
}

@Immutable
data class PlaylistSource(
    val id: String,
    val name: String,
    val type: PlaylistType,
    val url: String = "",
    val username: String = "",
    val password: String = "",
    /** Every guide this playlist carries, unioned when matched. Empty means none. */
    val epgUrls: List<String> = emptyList(),
    val enabled: Boolean = true,
    val isDefault: Boolean = false,
    val channelCount: Int = 0,
    val lastUpdatedMs: Long = 0L,
)

@Immutable
data class Channel(
    val id: String,
    val number: Int,
    val rawName: String,
    val group: String,
    val streamUrl: String,
    val logoUrl: String = "",
    val playlistId: String = "bundled_free",
    val resolution: String = "1080p",
    val frameRate: String = "60fps",
    val audioSpec: String = "Dolby 5.1",
    val rating: String = "TV-PG",
    val thumbnailRes: Int = 0,
    val tvgId: String = "",
)

@Immutable
data class Programme(
    val id: String,
    val channelMatchKey: String,
    val title: String,
    val description: String,
    val startMs: Long,
    val endMs: Long,
    val rating: String = "TV-PG",
    val audioSpec: String = "Dolby 5.1",
    val category: String = "",
    /** The XMLTV channel id this programme came from, so a tvg-id can index it directly. */
    val epgChannelId: String = "",
)

@Immutable
data class VodItem(
    val id: String,
    val title: String,
    val isSeries: Boolean,
    val genres: List<String>,
    val runtime: String,
    val year: Int,
    val rating: Double,
    val audioSpec: String,
    val qualityBadge: String,
    val description: String,
    val streamUrl: String,
    val posterRes: Int = 0,
    val posterUrl: String = "",
    val heroRes: Int = 0,
    val isTrending: Boolean = false,
    val seasons: Int = 1,
    val episodeCount: Int = 1,
    val playlistId: String = "bundled_free",
)

@Immutable
data class ThemeConfig(
    val presetId: String = "crimson_dark",
    val accentArgb: Long = 0xFFE11D2EL,
    val secondaryAccentArgb: Long = 0xFFE11D2EL,
    val backgroundArgb: Long = 0xFF0B0B0DL,
    val panelArgb: Long = 0xFF1B1B20L,
    val panelAlpha: Float = 1.0f,
    val focusGlowArgb: Long = 0xFFE11D2EL,
)

object ThemePresets {
    val CRIMSON_DARK = ThemeConfig(
        presetId = "crimson_dark",
        accentArgb = 0xFFE11D2EL,
        secondaryAccentArgb = 0xFFE11D2EL,
        backgroundArgb = 0xFF0B0B0DL,
        panelArgb = 0xFF1B1B20L,
        panelAlpha = 1.0f,
        focusGlowArgb = 0xFFE11D2EL,
    )

    val CRIMSON_LIGHT = ThemeConfig(
        presetId = "crimson_light",
        accentArgb = 0xFFE11D2EL,
        secondaryAccentArgb = 0xFFE11D2EL,
        backgroundArgb = 0xFFF4F5F7L,
        panelArgb = 0xFFFFFFFFL,
        panelAlpha = 1.0f,
        focusGlowArgb = 0xFFE11D2EL,
    )

    val BLUE = ThemeConfig(
        presetId = "blue",
        accentArgb = 0xFF3B82F6L,
        secondaryAccentArgb = 0xFF3B82F6L,
        backgroundArgb = 0xFF0B0B0DL,
        panelArgb = 0xFF1B1B20L,
        panelAlpha = 1.0f,
        focusGlowArgb = 0xFF3B82F6L,
    )
}

@Immutable
data class AppSettings(
    val useRuntimeLogoLibrary: Boolean = true,
    val cleanChannelNames: Boolean = true,
    val epgEnabled: Boolean = true,
    val crashReportingEnabled: Boolean = true,
    val resumeLastChannel: Boolean = true,
    val bannerSeconds: Int = 5,
    val preferSurroundAudio: Boolean = true,
    // Playback: the buffer window, which decoders may be used, and how audio leaves the box.
    // Stored as words, so a value this build does not know falls back to auto instead of crashing.
    val bufferProfile: String = "medium",
    val videoDecode: String = "auto",
    val audioDecode: String = "auto",
    val audioOutput: String = "auto",
    // What the player announces itself as on a stream request. Many lines refuse the player's
    // own agent and answer nothing, which shows as not available.
    val streamAgent: String = "vlc",
    val subtitlesEnabled: Boolean = false,
    val maxDeadChannelHops: Int = 3,
    val hasCompletedIntro: Boolean = true,
    val hiddenGroups: Set<String> = emptySet(),
    // The user's own order for the group column, by the playlist's own group name.
    val groupOrder: List<String> = emptyList(),
    // His names for groups, keyed by the playlist's own group name. Channels keep the original,
    // so the banner, the guide and hiding all still match; only the label changes.
    val groupRenames: Map<String, String> = emptyMap(),
    val hiddenChannelIds: Set<String> = emptySet(),
    val favoriteChannelIds: Set<String> = emptySet(),
    val activeProfileName: String = "Living Room",
    val languageCode: String = "en",
    val theme: ThemeConfig = ThemePresets.CRIMSON_DARK,
)

@Immutable
data class CrashReport(
    val id: String,
    val timestampMs: Long,
    val threadName: String,
    val message: String,
    val stackTrace: String,
)

/**
 * What the Settings header shows: the build's own version and code, from BuildConfig. It used to
 * show a hardcoded "1.0.0" until an update check happened to overwrite it.
 */
val APP_VERSION_LABEL: String = BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")"

@Immutable
data class UpdateCheckResult(
    val checking: Boolean = false,
    val currentVersion: String = APP_VERSION_LABEL,
    val latestVersion: String = "1.0.0",
    val hasUpdate: Boolean = false,
    val statusKey: String = "tap",
    val statusMessage: String = "Tap to check for updates",
    val checkedAtMs: Long = 0L,
    // Direct download URL of the release APK, empty when the check found no update or no asset.
    val apkUrl: String = "",
)

@Immutable
data class WeatherSnapshot(
    val tempCelsius: Int = 14,
    val condition: String = "Partly Cloudy",
)

@Immutable
data class TrackOption(
    val id: String,
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val selected: Boolean,
)

@Immutable
data class PlaybackUiState(
    val isPlaying: Boolean = true,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 0.85f,
    val isMuted: Boolean = false,
    val isFullscreen: Boolean = false,
    val isMultiView: Boolean = false,
    val focusedMultiViewSlot: Int = 0,
    val showControls: Boolean = true,
    val showZapBanner: Boolean = false,
    val zapEventId: Long = 0L,
    val hopAttempt: Int = 0,
    val hopStatusMessage: String? = null,
    val hopStatus: LocalizedMessage? = null,
    val errorMessage: String? = null,
    val errorMsg: LocalizedMessage? = null,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList(),
    val resizeModeLabel: String = "Fit",
)
