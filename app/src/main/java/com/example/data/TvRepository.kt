package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.PrintWriter
import java.io.StringWriter
import java.util.UUID

private val Context.tvDataStore: DataStore<Preferences> by preferencesDataStore(name = "tvplus_prefs")

/** One place for the release the in-app updater reads. */
/**
 * Every release, not the "latest" one: "latest" is a convenience link that a slower,
 * older build can overwrite, so it must never decide whether an update exists.
 */
const val UPDATE_MANIFEST_URL = "https://api.github.com/repos/menazaki60-creator/tvplus-build/releases?per_page=30"

class TvRepository(private val context: Context) {

    // Group order and renames are ordered and paired, so they cannot ride in a string set.
    // The separators are unit/record separators, which a channel name never carries.
    private val SEP = "\u001f"
    private val PAIR = "\u001e"

    private fun encodeList(items: List<String>): String = items.joinToString(SEP)

    private fun decodeList(raw: String?): List<String> =
        raw?.takeIf { it.isNotEmpty() }?.split(SEP) ?: emptyList()

    private fun encodePairs(pairs: Map<String, String>): String =
        pairs.entries.joinToString(SEP) { it.key + PAIR + it.value }

    private fun decodePairs(raw: String?): Map<String, String> {
        if (raw.isNullOrEmpty()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (entry in raw.split(SEP)) {
            val cut = entry.indexOf(PAIR)
            if (cut > 0) out[entry.substring(0, cut)] = entry.substring(cut + PAIR.length)
        }
        return out
    }

    private object Keys {
        val USE_LOGOS = booleanPreferencesKey("use_runtime_logos")
        val CLEAN_NAMES = booleanPreferencesKey("clean_channel_names")
        val EPG_ENABLED = booleanPreferencesKey("epg_enabled")
        val CRASH_REPORTING = booleanPreferencesKey("crash_reporting")
        val AUTOPLAY_NEXT = booleanPreferencesKey("autoplay_next")
        val PREFER_SURROUND = booleanPreferencesKey("prefer_surround")
        val BUFFER_PROFILE = stringPreferencesKey("buffer_profile")
        val VIDEO_DECODE = stringPreferencesKey("video_decode")
        val AUDIO_DECODE = stringPreferencesKey("audio_decode")
        val AUDIO_OUTPUT = stringPreferencesKey("audio_output")
        val SUBTITLES_ENABLED = booleanPreferencesKey("subtitles_enabled")
        val INTRO_DONE = booleanPreferencesKey("has_completed_intro")
        val HIDDEN_GROUPS = stringSetPreferencesKey("hidden_groups")
        val GROUP_ORDER = stringPreferencesKey("group_order")
        val GROUP_RENAMES = stringPreferencesKey("group_renames")
        val HIDDEN_CHANNELS = stringSetPreferencesKey("hidden_channels")
        val FAVORITE_CHANNELS = stringSetPreferencesKey("favorite_channels")
        val ACTIVE_PROFILE = stringPreferencesKey("active_profile")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val THEME_PRESET = stringPreferencesKey("theme_preset_id")
        val THEME_ACCENT = longPreferencesKey("theme_accent_argb")
        val THEME_SECONDARY_ACCENT = longPreferencesKey("theme_secondary_accent_argb")
        val THEME_BG = longPreferencesKey("theme_bg_argb")
        val THEME_PANEL = longPreferencesKey("theme_panel_argb")
        val THEME_PANEL_ALPHA = floatPreferencesKey("theme_panel_alpha")
        val THEME_FOCUS_GLOW = longPreferencesKey("theme_focus_glow_argb")
        val USER_EXPLICITLY_PICKED_THEME = booleanPreferencesKey("user_explicitly_picked_theme_v2")
    }

    private val playlistsFile = File(context.filesDir, "playlists_cache.json")
    private val channelsFile = File(context.filesDir, "channels_cache.json")
    private val epgFile = File(context.filesDir, "epg_cache.json")
    private val crashFile = File(context.filesDir, "crash_reports.json")

    val settingsFlow: Flow<AppSettings> = context.tvDataStore.data.map { prefs ->
        AppSettings(
            useRuntimeLogoLibrary = prefs[Keys.USE_LOGOS] ?: true,
            cleanChannelNames = prefs[Keys.CLEAN_NAMES] ?: true,
            epgEnabled = prefs[Keys.EPG_ENABLED] ?: true,
            crashReportingEnabled = prefs[Keys.CRASH_REPORTING] ?: true,
            autoplayNext = prefs[Keys.AUTOPLAY_NEXT] ?: true,
            resumeLastChannel = prefs[androidx.datastore.preferences.core.booleanPreferencesKey("resume_last")] ?: true,
            bannerSeconds = prefs[androidx.datastore.preferences.core.intPreferencesKey("banner_seconds")] ?: 5,
            preferSurroundAudio = prefs[Keys.PREFER_SURROUND] ?: true,
            bufferProfile = prefs[Keys.BUFFER_PROFILE] ?: "medium",
            videoDecode = prefs[Keys.VIDEO_DECODE] ?: "auto",
            audioDecode = prefs[Keys.AUDIO_DECODE] ?: "auto",
            audioOutput = prefs[Keys.AUDIO_OUTPUT] ?: "auto",
            subtitlesEnabled = prefs[Keys.SUBTITLES_ENABLED] ?: false,
            hasCompletedIntro = prefs[Keys.INTRO_DONE] ?: true,
            hiddenGroups = prefs[Keys.HIDDEN_GROUPS] ?: emptySet(),
            groupOrder = decodeList(prefs[Keys.GROUP_ORDER]),
            groupRenames = decodePairs(prefs[Keys.GROUP_RENAMES]),
            hiddenChannelIds = prefs[Keys.HIDDEN_CHANNELS] ?: emptySet(),
            favoriteChannelIds = prefs[Keys.FAVORITE_CHANNELS] ?: emptySet(),
            activeProfileName = prefs[Keys.ACTIVE_PROFILE] ?: "Living Room",
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
            theme = run {
                val persistedPreset = prefs[Keys.THEME_PRESET]
                if (prefs[Keys.USER_EXPLICITLY_PICKED_THEME] == true &&
                    !persistedPreset.equals("default_blue", ignoreCase = true)
                ) {
                    ThemeConfig(
                        presetId = persistedPreset ?: ThemePresets.CRIMSON_DARK.presetId,
                        accentArgb = prefs[Keys.THEME_ACCENT] ?: ThemePresets.CRIMSON_DARK.accentArgb,
                        secondaryAccentArgb = prefs[Keys.THEME_SECONDARY_ACCENT] ?: ThemePresets.CRIMSON_DARK.secondaryAccentArgb,
                        backgroundArgb = prefs[Keys.THEME_BG] ?: ThemePresets.CRIMSON_DARK.backgroundArgb,
                        panelArgb = prefs[Keys.THEME_PANEL] ?: ThemePresets.CRIMSON_DARK.panelArgb,
                        panelAlpha = prefs[Keys.THEME_PANEL_ALPHA] ?: ThemePresets.CRIMSON_DARK.panelAlpha,
                        focusGlowArgb = prefs[Keys.THEME_FOCUS_GLOW] ?: ThemePresets.CRIMSON_DARK.focusGlowArgb,
                    )
                } else {
                    ThemePresets.CRIMSON_DARK
                }
            },
        )
    }

    suspend fun saveSettings(transform: (AppSettings) -> AppSettings) {
        val current = settingsFlow.first()
        val next = transform(current)
        context.tvDataStore.edit { prefs ->
            prefs[Keys.USE_LOGOS] = next.useRuntimeLogoLibrary
            prefs[Keys.CLEAN_NAMES] = next.cleanChannelNames
            prefs[androidx.datastore.preferences.core.booleanPreferencesKey("resume_last")] = next.resumeLastChannel
            prefs[androidx.datastore.preferences.core.intPreferencesKey("banner_seconds")] = next.bannerSeconds
            prefs[Keys.EPG_ENABLED] = next.epgEnabled
            prefs[Keys.CRASH_REPORTING] = next.crashReportingEnabled
            prefs[Keys.AUTOPLAY_NEXT] = next.autoplayNext
            prefs[Keys.PREFER_SURROUND] = next.preferSurroundAudio
            prefs[Keys.BUFFER_PROFILE] = next.bufferProfile
            prefs[Keys.VIDEO_DECODE] = next.videoDecode
            prefs[Keys.AUDIO_DECODE] = next.audioDecode
            prefs[Keys.AUDIO_OUTPUT] = next.audioOutput
            prefs[Keys.SUBTITLES_ENABLED] = next.subtitlesEnabled
            prefs[Keys.INTRO_DONE] = next.hasCompletedIntro
            prefs[Keys.HIDDEN_GROUPS] = next.hiddenGroups
            prefs[Keys.GROUP_ORDER] = encodeList(next.groupOrder)
            prefs[Keys.GROUP_RENAMES] = encodePairs(next.groupRenames)
            prefs[Keys.HIDDEN_CHANNELS] = next.hiddenChannelIds
            prefs[Keys.FAVORITE_CHANNELS] = next.favoriteChannelIds
            prefs[Keys.ACTIVE_PROFILE] = next.activeProfileName
            prefs[Keys.LANGUAGE_CODE] = next.languageCode
        }
    }

    suspend fun saveExplicitTheme(theme: ThemeConfig) {
        context.tvDataStore.edit { prefs ->
            prefs[Keys.USER_EXPLICITLY_PICKED_THEME] = true
            prefs[Keys.THEME_PRESET] = theme.presetId
            prefs[Keys.THEME_ACCENT] = theme.accentArgb
            prefs[Keys.THEME_SECONDARY_ACCENT] = theme.secondaryAccentArgb
            prefs[Keys.THEME_BG] = theme.backgroundArgb
            prefs[Keys.THEME_PANEL] = theme.panelArgb
            prefs[Keys.THEME_PANEL_ALPHA] = theme.panelAlpha
            prefs[Keys.THEME_FOCUS_GLOW] = theme.focusGlowArgb
        }
    }

    @androidx.annotation.VisibleForTesting
    internal suspend fun seedLegacyThemeWithoutExplicitFlag(theme: ThemeConfig) {
        context.tvDataStore.edit { prefs ->
            prefs.remove(Keys.USER_EXPLICITLY_PICKED_THEME)
            prefs[Keys.THEME_PRESET] = theme.presetId
            prefs[Keys.THEME_ACCENT] = theme.accentArgb
            prefs[Keys.THEME_SECONDARY_ACCENT] = theme.secondaryAccentArgb
            prefs[Keys.THEME_BG] = theme.backgroundArgb
            prefs[Keys.THEME_PANEL] = theme.panelArgb
            prefs[Keys.THEME_PANEL_ALPHA] = theme.panelAlpha
            prefs[Keys.THEME_FOCUS_GLOW] = theme.focusGlowArgb
        }
    }

    @androidx.annotation.VisibleForTesting
    internal suspend fun clearThemePreferences() {
        context.tvDataStore.edit { prefs ->
            prefs.remove(Keys.USER_EXPLICITLY_PICKED_THEME)
            prefs.remove(Keys.THEME_PRESET)
            prefs.remove(Keys.THEME_ACCENT)
            prefs.remove(Keys.THEME_SECONDARY_ACCENT)
            prefs.remove(Keys.THEME_BG)
            prefs.remove(Keys.THEME_PANEL)
            prefs.remove(Keys.THEME_PANEL_ALPHA)
            prefs.remove(Keys.THEME_FOCUS_GLOW)
        }
    }

    /**
     * A playlist's guides, and the migration for the single guide the older builds saved under
     * "epgUrl". Duplicates are dropped here so the union is counted once.
     */
    private fun readGuideList(o: JSONObject): List<String> {
        val out = ArrayList<String>()
        val arr = o.optJSONArray("epgUrls")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val value = arr.optString(i, "").trim()
                if (value.isNotEmpty() && !out.contains(value)) out.add(value)
            }
        }
        if (out.isEmpty()) {
            val legacy = o.optString("epgUrl", "").trim()
            if (legacy.isNotEmpty()) out.add(legacy)
        }
        return out
    }

    /** Instant synchronous read of cached playlists (falls back to bundled free playlist). */
    fun loadCachedPlaylistsSync(): List<PlaylistSource> {
        if (!playlistsFile.exists()) return listOf(BundledPlaylist.defaultSource)
        return runCatching {
            val arr = JSONArray(playlistsFile.readText())
            val out = ArrayList<PlaylistSource>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    PlaylistSource(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        type = PlaylistType.valueOf(o.getString("type")),
                        url = o.optString("url", ""),
                        username = o.optString("username", ""),
                        password = o.optString("password", ""),
                        epgUrls = readGuideList(o),
                        enabled = o.optBoolean("enabled", true),
                        isDefault = o.optBoolean("isDefault", false),
                        channelCount = o.optInt("channelCount", 0),
                        lastUpdatedMs = o.optLong("lastUpdatedMs", 0L),
                    )
                )
            }
            out.ifEmpty { listOf(BundledPlaylist.defaultSource) }
        }.getOrElse { listOf(BundledPlaylist.defaultSource) }
    }

    suspend fun savePlaylists(playlists: List<PlaylistSource>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        playlists.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("type", p.type.name)
                    .put("url", p.url)
                    .put("username", p.username)
                    .put("password", p.password)
                    .put("epgUrls", org.json.JSONArray().apply { p.epgUrls.forEach { put(it) } })
                    .put("enabled", p.enabled)
                    .put("isDefault", p.isDefault)
                    .put("channelCount", p.channelCount)
                    .put("lastUpdatedMs", p.lastUpdatedMs)
            )
        }
        playlistsFile.writeText(arr.toString())
    }

    /** Instant local channels load: bundled playlist + cached remote channels. Zero network wait. */
    fun loadCachedChannelsSync(): List<Channel> {
        if (!channelsFile.exists()) return BundledPlaylist.channels
        return runCatching {
            val arr = JSONArray(channelsFile.readText())
            val out = ArrayList<Channel>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    Channel(
                        id = o.getString("id"),
                        number = o.getInt("number"),
                        rawName = o.getString("rawName"),
                        group = o.getString("group"),
                        streamUrl = o.getString("streamUrl"),
                        logoUrl = o.optString("logoUrl", ""),
                        playlistId = o.optString("playlistId", BundledPlaylist.PLAYLIST_ID),
                        resolution = o.optString("resolution", "1080p"),
                        frameRate = o.optString("frameRate", "60fps"),
                        audioSpec = o.optString("audioSpec", "Dolby 5.1"),
                        rating = o.optString("rating", "TV-PG"),
                        thumbnailRes = o.optInt("thumbnailRes", 0),
                        tvgId = o.optString("tvgId", ""),
                    )
                )
            }
            out.ifEmpty { BundledPlaylist.channels }
        }.getOrElse { BundledPlaylist.channels }
    }

    suspend fun saveCachedChannels(channels: List<Channel>) = withContext(Dispatchers.IO) {
        // Never replace a good cache with nothing: an empty or blocked response must not wipe it.
        if (channels.isEmpty()) return@withContext
        val arr = JSONArray()
        channels.forEach { c ->
            arr.put(
                JSONObject()
                    .put("id", c.id)
                    .put("number", c.number)
                    .put("rawName", c.rawName)
                    .put("group", c.group)
                    .put("streamUrl", c.streamUrl)
                    .put("logoUrl", c.logoUrl)
                    .put("playlistId", c.playlistId)
                    .put("resolution", c.resolution)
                    .put("frameRate", c.frameRate)
                    .put("audioSpec", c.audioSpec)
                    .put("rating", c.rating)
                    .put("thumbnailRes", c.thumbnailRes)
                    .put("tvgId", c.tvgId)
            )
        }
        // Written to a sibling and renamed, so a kill mid-write cannot leave a half file.
        val tmp = File(channelsFile.parentFile, channelsFile.name + ".tmp")
        tmp.writeText(arr.toString())
        if (!tmp.renameTo(channelsFile)) {
            channelsFile.writeText(arr.toString())
            tmp.delete()
        }
    }

    fun loadCachedEpgSync(): List<Programme> {
        // No hardcoded schedule here: the caller decides whether the list on screen is the demo.
        val local = emptyList<Programme>()
        if (!epgFile.exists()) return local
        return runCatching {
            val arr = JSONArray(epgFile.readText())
            val out = ArrayList<Programme>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(
                    Programme(
                        id = o.getString("id"),
                        channelMatchKey = o.getString("channelMatchKey"),
                        title = o.getString("title"),
                        description = o.optString("description", ""),
                        startMs = o.getLong("startMs"),
                        endMs = o.getLong("endMs"),
                        rating = o.optString("rating", "TV-PG"),
                        audioSpec = o.optString("audioSpec", "Dolby 5.1"),
                    )
                )
            }
            if (out.isEmpty()) local else out
        }.getOrElse { local }
    }

    suspend fun saveCachedEpg(programmes: List<Programme>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        programmes.forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("channelMatchKey", p.channelMatchKey)
                    .put("title", p.title)
                    .put("description", p.description)
                    .put("startMs", p.startMs)
                    .put("endMs", p.endMs)
                    .put("rating", p.rating)
                    .put("audioSpec", p.audioSpec)
            )
        }
        val tmp = File(epgFile.parentFile, epgFile.name + ".tmp")
        tmp.writeText(arr.toString())
        if (!tmp.renameTo(epgFile)) {
            epgFile.writeText(arr.toString())
            tmp.delete()
        }
    }

    /** Installs a real local uncaught exception crash reporter writing to crash_reports.json. */
    fun installCrashReporter() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val existing = if (crashFile.exists()) {
                    JSONArray(crashFile.readText())
                } else {
                    JSONArray()
                }
                existing.put(
                    JSONObject()
                        .put("id", UUID.randomUUID().toString())
                        .put("timestampMs", System.currentTimeMillis())
                        .put("threadName", thread.name)
                        .put("message", throwable.message ?: throwable.javaClass.simpleName)
                        .put("stackTrace", sw.toString().take(8000))
                )
                crashFile.writeText(existing.toString())
                // Also into logcat under our own tag, so a crash survives a trimmed crash buffer.
                android.util.Log.e("TVPERF", "uncaught on " + thread.name, throwable)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun loadCrashReports(): List<CrashReport> {
        if (!crashFile.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(crashFile.readText())
            buildList {
                for (i in arr.length() - 1 downTo 0) {
                    val o = arr.getJSONObject(i)
                    add(
                        CrashReport(
                            id = o.getString("id"),
                            timestampMs = o.getLong("timestampMs"),
                            threadName = o.optString("threadName", "main"),
                            message = o.optString("message", "Unknown error"),
                            stackTrace = o.optString("stackTrace", ""),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    /** Downloads the release APK into cache, reporting 0..100 as it goes. */
    /**
     * One client for update traffic: a call timeout, so a stalled server cannot leave the row
     * at "Downloading 0%" for ever, and one retry, because the first attempt on a TV is often
     * the one that trips over a sleeping network.
     */
    private val updateClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    suspend fun downloadUpdateApk(
        url: String,
        version: String,
        onProgress: (pct: Int, bytesRead: Long, totalBytes: Long) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        val target = File(dir, "tvplus-$version.apk")
        var lastError: Throwable? = null
        repeat(2) { attempt ->
            try {
                downloadUpdateApkOnce(url, target, onProgress)
                return@withContext Result.success(target)
            } catch (t: Throwable) {
                lastError = t
                // A half-written APK must never be handed to the installer.
                runCatching { if (target.exists()) target.delete() }
                if (attempt == 0) runCatching { onProgress(0, 0L, -1L) }
            }
        }
        Result.failure(lastError ?: IllegalStateException("update download failed"))
    }

    private fun downloadUpdateApkOnce(
        url: String,
        target: File,
        onProgress: (pct: Int, bytesRead: Long, totalBytes: Long) -> Unit,
    ) {
        val request = Request.Builder().url(url).build()
        updateClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body ?: error("empty response")
            val total = body.contentLength()
            var read = 0L
            var lastPct = -1
            body.byteStream().use { input ->
                target.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n <= 0) break
                        out.write(buffer, 0, n)
                        read += n
                        if (total > 0) {
                            val pct = ((read * 100) / total).toInt()
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(pct, read, total)
                            }
                        } else {
                            // No content length: report the bytes so far rather than a stuck 0%.
                            onProgress(-1, read, -1L)
                        }
                    }
                }
            }
        }
    }

    fun clearCrashReports() {
        if (crashFile.exists()) crashFile.delete()
    }

    /** Real in-app update check querying version metadata over OkHttp with offline fallback. */
    suspend fun checkForUpdates(
        manifestUrl: String = UPDATE_MANIFEST_URL,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val current = BuildConfig.VERSION_NAME
        val res = PlaylistParsers.fetchText(manifestUrl)
        res.fold(
            onSuccess = { body ->
                // Take the highest v1.0.N release that carries an APK and has been promoted. An
                // automated build is published as a pre-release and is never offered: a build
                // reaches him only after someone has driven it and cleared that flag by hand.
                // The "latest" release is ignored for version comparison, as before.
                var bestNum = -1
                var bestVersion = current
                var bestApk = ""
                runCatching {
                    val arr = JSONArray(body)
                    for (i in 0 until arr.length()) {
                        val rel = arr.optJSONObject(i) ?: continue
                        if (rel.optBoolean("prerelease", false)) continue
                        if (rel.optBoolean("draft", false)) continue
                        val num = Regex("^v1\\.0\\.(\\d+)$")
                            .find(rel.optString("tag_name", ""))
                            ?.groupValues?.get(1)
                            ?.toIntOrNull() ?: continue
                        if (num <= bestNum) continue
                        val assets = rel.optJSONArray("assets")
                        val apk = (0 until (assets?.length() ?: 0))
                            .mapNotNull { assets?.optJSONObject(it) }
                            .firstOrNull { it.optString("name").endsWith(".apk", ignoreCase = true) }
                            ?.optString("browser_download_url")
                            .orEmpty()
                        if (apk.isEmpty()) continue
                        bestNum = num
                        bestVersion = "1.0.$num"
                        bestApk = apk
                    }
                }
                val hasUpdate = bestNum >= 0 && compareSemver(bestVersion, current) > 0
                UpdateCheckResult(
                    checking = false,
                    currentVersion = APP_VERSION_LABEL,
                    latestVersion = if (bestNum >= 0) bestVersion else current,
                    hasUpdate = hasUpdate,
                    statusKey = if (hasUpdate) "available" else "current",
                    statusMessage = if (hasUpdate) {
                        "Update v$bestVersion available"
                    } else {
                        "TV+ v$current is up to date"
                    },
                    checkedAtMs = System.currentTimeMillis(),
                    apkUrl = if (hasUpdate) bestApk else "",
                )
            },
            onFailure = {
                UpdateCheckResult(
                    checking = false,
                    currentVersion = APP_VERSION_LABEL,
                    latestVersion = current,
                    hasUpdate = false,
                    statusKey = "unreachable",
                    statusMessage = "Running TV+ v$current (update server unreachable)",
                    checkedAtMs = System.currentTimeMillis(),
                )
            }
        )
    }

    private fun compareSemver(a: String, b: String): Int {
        val ap = a.split(".").map { it.toIntOrNull() ?: 0 }
        val bp = b.split(".").map { it.toIntOrNull() ?: 0 }
        val max = maxOf(ap.size, bp.size)
        for (i in 0 until max) {
            val av = ap.getOrElse(i) { 0 }
            val bv = bp.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }
}
