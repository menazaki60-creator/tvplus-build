package com.example.data

import android.util.Xml
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

object PlaylistParsers {

    val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /**
     * Parses standard M3U / M3U8 playlists supporting tvg-id, tvg-name, tvg-logo, and group-title.
     *
     * This runs over eleven thousand rows on every cold start, so it walks the text by index and
     * never builds a line list, a per-channel attribute map or a regex match per row: the only
     * strings allocated are the ones a Channel keeps. Timings are logged under TVPERF so the cost
     * can be read back from the device.
     */
    fun parseM3u(
        content: String,
        playlistId: String,
        startChannelNumber: Int = 1,
    ): List<Channel> {
        val started = System.currentTimeMillis()
        val cores = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)
        val ranges = if (content.length < 400_000 || cores == 1) {
            listOf(0 to content.length)
        } else {
            splitIntoRanges(content, cores)
        }
        // One cheap scan for the row count in each range, so every range can number its own
        // channels directly instead of building them and copying them again afterwards.
        val starts = ArrayList<Int>(ranges.size)
        var next = startChannelNumber
        for (range in ranges) {
            starts.add(next)
            next += countRows(content, range.first, range.second)
        }
        val parsed: List<List<Channel>> = if (ranges.size == 1) {
            listOf(parseRange(content, ranges[0].first, ranges[0].second, playlistId, starts[0]))
        } else {
            val pool = java.util.concurrent.Executors.newFixedThreadPool(ranges.size)
            try {
                val futures = ranges.mapIndexed { index, range ->
                    val from = range.first
                    val to = range.second
                    val first = starts[index]
                    pool.submit(java.util.concurrent.Callable { parseRange(content, from, to, playlistId, first) })
                }
                futures.map { it.get() }
            } finally {
                pool.shutdown()
            }
        }
        val loopMs = System.currentTimeMillis() - started
        val total = parsed.sumOf { it.size }
        val channels = ArrayList<Channel>(total)
        for (part in parsed) channels.addAll(part)

        // A logo URL shared by many channels is a category placeholder, not a channel logo.
        // Blanking it lets the row show the real logo or honest initials instead of the same
        // picture repeated down the whole list.
        val logoUse = HashMap<String, Int>(1024)
        for (k in channels.indices) {
            val url = channels[k].logoUrl
            if (url.isNotEmpty()) logoUse[url] = (logoUse[url] ?: 0) + 1
        }
        for (k in channels.indices) {
            val url = channels[k].logoUrl
            if (url.isNotEmpty() && (logoUse[url] ?: 0) > PLACEHOLDER_LOGO_MAX_REUSE) {
                channels[k] = channels[k].copy(logoUrl = "")
            }
        }
        android.util.Log.i(
            "TVPERF",
            "parseM3u rows=$total chunks=${ranges.size} cores=$cores loopMs=$loopMs totalMs=${System.currentTimeMillis() - started}",
        )
        return channels
    }

    /**
     * Cut the text into [cores] ranges that start on a line boundary. A range never begins with a
     * stream URL whose #EXTINF line sits in the previous range: the boundary is pulled back over
     * that line so the row keeps its name, group and logo.
     */
    private fun splitIntoRanges(content: String, cores: Int): List<Pair<Int, Int>> {
        val n = content.length
        val cuts = ArrayList<Int>(cores + 1)
        cuts.add(0)
        for (k in 1 until cores) {
            var cut = (n.toLong() * k / cores).toInt()
            while (cut < n && content[cut - 1] != '\n') cut++
            if (cut >= n) break
            var lineStart = cut
            var prevStart = cut - 1
            while (prevStart > 0 && content[prevStart - 1] != '\n') prevStart--
            if (prevStart > 0 && content.regionMatches(prevStart, "#EXTINF", 0, 7, ignoreCase = true)) {
                lineStart = prevStart
            }
            cuts.add(lineStart)
        }
        cuts.add(n)
        val ranges = ArrayList<Pair<Int, Int>>(cuts.size - 1)
        for (k in 0 until cuts.size - 1) {
            if (cuts[k] < cuts[k + 1]) ranges.add(cuts[k] to cuts[k + 1])
        }
        return ranges
    }

    /** Parses one [from, to) range. Numbers and ids are placeholders; the caller renumbers. */
    private fun parseRange(
        content: String,
        from: Int,
        to: Int,
        playlistId: String,
        startNumber: Int,
    ): List<Channel> {
        val n = to
        val channels = ArrayList<Channel>(2048)
        var number = startNumber
        var metaStart = -1
        var metaEnd = -1
        var i = from
        while (i < n) {
            var j = content.indexOf('\n', i)
            if (j < 0 || j > n) j = n
            var a = i
            var b = j
            while (a < b && content[a] <= ' ') a++
            while (b > a && content[b - 1] <= ' ') b--
            i = j + 1
            if (a >= b) continue
            if (content[a] == '#') {
                if (b - a > 7 && content.regionMatches(a, "#EXTINF", 0, 7, ignoreCase = true)) {
                    metaStart = a
                    metaEnd = b
                }
                continue
            }
            if (!isStreamUrl(content, a, b)) continue

            var rawName = ""
            var group = ""
            var logo = ""
            var tvgId = ""
            var tvgName = ""
            if (metaStart >= 0) {
                var p = metaStart
                while (p < metaEnd) {
                    val q = content.indexOf('=', p)
                    if (q < 0 || q >= metaEnd) break
                    if (q + 1 >= metaEnd || content[q + 1] != '"') {
                        p = q + 1
                        continue
                    }
                    var ns = q
                    while (ns > p && isAttrNameChar(content[ns - 1])) ns--
                    var ve = content.indexOf('"', q + 2)
                    if (ve < 0 || ve > metaEnd) ve = metaEnd
                    val name = content.substring(ns, q)
                    when {
                        name.equals("tvg-id", true) -> tvgId = content.substring(q + 2, ve)
                        name.equals("tvg-logo", true) -> logo = content.substring(q + 2, ve)
                        name.equals("tvg-name", true) -> tvgName = content.substring(q + 2, ve)
                        name.equals("group-title", true) -> group = normalizeGroup(content.substring(q + 2, ve))
                    }
                    p = ve + 1
                }
                var comma = -1
                var k = metaEnd - 1
                while (k > metaStart) {
                    if (content[k] == ',') { comma = k; break }
                    k--
                }
                if (comma >= 0) rawName = content.substring(comma + 1, metaEnd).trim()
            }
            if (rawName.isEmpty()) rawName = tvgName.ifEmpty { "Channel " + number }
            if (group.isEmpty()) group = "Entertainment"
            val streamUrl = content.substring(a, b)
            val resolution = when {
                rawName.contains("4K", true) || rawName.contains("UHD", true) -> "4K"
                rawName.contains("FHD", true) || rawName.contains("1080", true) -> "1080p"
                rawName.contains("HD", true) || rawName.contains("720", true) -> "720p"
                else -> "1080p"
            }
            channels.add(
                Channel(
                    id = playlistId + "_" + number + "_" + streamUrl.hashCode(),
                    number = number,
                    rawName = rawName,
                    group = group,
                    streamUrl = streamUrl,
                    logoUrl = logo,
                    playlistId = playlistId,
                    resolution = resolution,
                    frameRate = if (rawName.contains("50fps", true)) "50fps" else "60fps",
                    tvgId = tvgId,
                )
            )
            number++
            metaStart = -1
            metaEnd = -1
        }
        return channels
    }

    /** Counts the stream rows in one range without building anything. */
    private fun countRows(content: String, from: Int, to: Int): Int {
        var count = 0
        var i = from
        while (i < to) {
            var j = content.indexOf('\n', i)
            if (j < 0 || j > to) j = to
            var a = i
            var b = j
            while (a < b && content[a] <= ' ') a++
            while (b > a && content[b - 1] <= ' ') b--
            if (a < b && content[a] != '#' && isStreamUrl(content, a, b)) count++
            i = j + 1
        }
        return count
    }

    private fun isAttrNameChar(c: Char): Boolean =
        c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '_' || c == '-'

    private fun isStreamUrl(content: String, a: Int, b: Int): Boolean =
        (b - a > 7 && content.regionMatches(a, "http://", 0, 7, ignoreCase = true)) ||
            (b - a > 8 && content.regionMatches(a, "https://", 0, 8, ignoreCase = true)) ||
            (b - a > 7 && content.regionMatches(a, "rtmp://", 0, 7, ignoreCase = true)) ||
            (b - a > 7 && content.regionMatches(a, "rtsp://", 0, 7, ignoreCase = true))

    /** More channels than this sharing one logo URL means it is a placeholder. */
    private const val PLACEHOLDER_LOGO_MAX_REUSE = 5

    private fun normalizeGroup(raw: String): String {
        val g = raw.trim()
        return when {
            g.isEmpty() -> "Entertainment"
            g.contains("sport", true) -> "Sports"
            g.contains("movie", true) || g.contains("cinema", true) || g.contains("film", true) -> "Movies"
            g.contains("news", true) || g.contains("info", true) -> "News"
            g.contains("kid", true) || g.contains("child", true) || g.contains("anim", true) -> "Kids"
            g.contains("doc", true) || g.contains("nature", true) || g.contains("entertain", true) -> "Entertainment"
            else -> g.take(20)
        }
    }

    fun fetchText(
        url: String,
        connectTimeoutSeconds: Long = 8,
        readTimeoutSeconds: Long = 15,
    ): Result<String> = runCatching {
        val client = if (connectTimeoutSeconds == 8L && readTimeoutSeconds == 15L) {
            httpClient
        } else {
            httpClient.newBuilder()
                .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
                .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
                .build()
        }
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "TVPlus/1.0 (Android TV)")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
    }

    private fun xtreamApi(source: PlaylistSource, action: String): String =
        "${source.url.trimEnd('/')}/player_api.php?username=${source.username}&password=${source.password}&action=$action"

    /** Movies (series = false) or series from an Xtream server, grouped by the provider's categories. */
    fun fetchXtreamVod(source: PlaylistSource, series: Boolean): Result<List<VodItem>> = runCatching {
        val kind = if (series) "series" else "vod"
        val cats = JSONArray(fetchText(xtreamApi(source, "get_${kind}_categories")).getOrThrow())
        val names = (0 until cats.length()).associate {
            val c = cats.getJSONObject(it)
            c.optString("category_id") to c.optString("category_name").trim()
        }
        val array = JSONArray(fetchText(xtreamApi(source, if (series) "get_series" else "get_vod_streams")).getOrThrow())
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            val id = o.optString(if (series) "series_id" else "stream_id")
            val ext = o.optString("container_extension").ifEmpty { "mp4" }
            VodItem(
                id = "${source.id}_${kind}_$id",
                title = o.optString("name"),
                isSeries = series,
                genres = listOf(names[o.optString("category_id")] ?: "Other"),
                runtime = "",
                year = o.optString("releaseDate").take(4).toIntOrNull() ?: 0,
                rating = o.optString("rating").toDoubleOrNull() ?: 0.0,
                audioSpec = "",
                qualityBadge = "",
                description = o.optString("plot").takeIf { it != "null" }.orEmpty(),
                streamUrl = if (series) "series:$id"
                    else "${source.url.trimEnd('/')}/movie/${source.username}/${source.password}/$id.$ext",
                posterUrl = o.optString(if (series) "cover" else "stream_icon"),
                playlistId = source.id,
            )
        }
    }

    /** Every episode as (label, stream URL), in season order. */
    fun xtreamEpisodes(source: PlaylistSource, seriesId: String): List<Pair<String, String>> = runCatching {
        val info = JSONObject(fetchText(xtreamApi(source, "get_series_info&series_id=$seriesId")).getOrThrow())
        val seasons = info.getJSONObject("episodes")
        seasons.keys().asSequence().sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }.flatMap { season ->
            val list = seasons.getJSONArray(season)
            (0 until list.length()).asSequence().map { i ->
                val e = list.getJSONObject(i)
                val ext = e.optString("container_extension").ifEmpty { "mp4" }
                "S$season E${e.optString("episode_num")}  ${e.optString("title")}" to
                    "${source.url.trimEnd('/')}/series/${source.username}/${source.password}/${e.getString("id")}.$ext"
            }
        }.toList()
    }.getOrDefault(emptyList())

    /**
     * Fetches live streams from an Xtream Codes server (`player_api.php`).
     */
    fun fetchXtreamChannels(source: PlaylistSource): Result<List<Channel>> = runCatching {
        val base = source.url.trimEnd('/')
        val apiUrl = "$base/player_api.php?username=${source.username}&password=${source.password}&action=get_live_streams"
        val body = fetchText(apiUrl).getOrThrow()
        val array = JSONArray(body)
        // Live streams carry only category_id, so the names have to be fetched separately.
        val categories = runCatching {
            val list = JSONArray(fetchText(apiUrl.replace("get_live_streams", "get_live_categories")).getOrThrow())
            (0 until list.length()).associate { i ->
                val c = list.getJSONObject(i)
                c.optString("category_id") to c.optString("category_name").trim()
            }
        }.getOrDefault(emptyMap())
        val result = ArrayList<Channel>(array.length())
        for (i in 0 until array.length()) {
            val obj: JSONObject = array.getJSONObject(i)
            val streamId = obj.optString("stream_id", obj.optInt("stream_id").toString())
            val name = obj.optString("name", "Channel ${i + 1}")
            val icon = obj.optString("stream_icon", "")
            val epgChannelId = obj.optString("epg_channel_id", "").takeIf { it != "null" }.orEmpty()
            val ext = obj.optString("container_extension", "m3u8").ifEmpty { "m3u8" }
            val streamUrl = "$base/live/${source.username}/${source.password}/$streamId.$ext"
            val category = categories[obj.optString("category_id")]?.takeIf { it.isNotEmpty() } ?: "Entertainment"
            result.add(
                Channel(
                    id = "${source.id}_xtream_$streamId",
                    number = obj.optInt("num", i + 1),
                    rawName = name,
                    group = category,
                    streamUrl = streamUrl,
                    logoUrl = icon,
                    playlistId = source.id,
                    tvgId = epgChannelId,
                )
            )
        }
        result
    }

    /**
     * Parses XMLTV EPG payloads and indexes programmes by normalized channel match key.
     */
    fun parseXmltv(
        xml: String,
        /**
         * The tvg-ids the loaded playlist actually has. A guide file covers far more channels
         * than one playlist does (the free guide is US-only, the playlist is worldwide), and
         * keeping every programme in it is what makes the parse slow and the memory spike.
         * Empty means keep everything, for a caller that has no playlist to filter against.
         */
        allowedChannelIds: Set<String> = emptySet(),
        /** Hard ceiling on what is kept, so one huge guide can never exhaust a 1GB stick. */
        maxProgrammes: Int = 40_000,
    ): List<Programme> {
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))
        return parseXmltvFrom(parser, allowedChannelIds, maxProgrammes)
    }

    /**
     * The same parse, but reading the document as it arrives instead of holding it. The free
     * guide is 4.7MB gzipped and 39MB of XML; reading that into a String needs a 134MB
     * allocation, which is an OutOfMemoryError on a device with a 200MB heap growth limit.
     * Nothing here keeps the document: the pull parser walks the stream and only the
     * programmes that survive the filter are kept.
     */
    fun parseXmltvStreaming(
        input: java.io.InputStream,
        allowedChannelIds: Set<String> = emptySet(),
        maxProgrammes: Int = 40_000,
    ): List<Programme> {
        val guide = input as? GuideStream
        val parser = Xml.newPullParser()
        parser.setInput(java.io.InputStreamReader(input, Charsets.UTF_8))
        val startedAt = System.currentTimeMillis()
        val programmes = parseXmltvFrom(parser, allowedChannelIds, maxProgrammes)
        if (guide != null) {
            val totalMs = System.currentTimeMillis() - startedAt
            val netMs = guide.rawNanos / 1_000_000
            val readMs = guide.outNanos / 1_000_000
            android.util.Log.i(
                "TVPERF",
                "epg stream totalMs=$totalMs rawBytes=${guide.rawBytes} netMs=$netMs " +
                    "xmlBytes=${guide.outBytes} inflateMs=${readMs - netMs} walkMs=${totalMs - readMs}",
            )
        }
        return programmes
    }

    /** True when the guide at this URL is the compact, line-based file this app also builds. */
    fun isCompactGuide(url: String): Boolean = url.endsWith(".tsv.gz", ignoreCase = true)

    /**
     * The compact guide: one programme per line, tab separated, gzipped, built by
     * tools/build_free_guide.py for the bundled playlist. Reading it is a split per line instead
     * of an XML walk, which is the whole point: the provider's document takes 75 seconds to walk
     * on a TV box and this takes a fraction of a second for the same programmes.
     *
     * Columns: channel id, start epoch ms, stop epoch ms, channel display name, title, description.
     */
    fun parseCompactGuideStreaming(
        input: java.io.InputStream,
        allowedChannelIds: Set<String> = emptySet(),
        maxProgrammes: Int = 40_000,
    ): List<Programme> {
        val guide = input as? GuideStream
        val startedAt = System.currentTimeMillis()
        val programmes = ArrayList<Programme>(4096)
        // One match key per distinct display name, not one per programme: the guide carries
        // twenty-one thousand programmes for four hundred channels, and the key is a regex.
        val keyCache = HashMap<String, String>(1024)
        var lines = 0
        var accepted = 0
        var readNanos = 0L
        var splitNanos = 0L
        var buildNanos = 0L
        // Per-chunk averages, so the log can say whether a row costs more as the list grows.
        val chunkNanos = ArrayList<Long>(8)
        var chunkStart = System.nanoTime()
        var chunkCount = 0
        val runtime = Runtime.getRuntime()
        val heapStart = runtime.totalMemory() - runtime.freeMemory()
        java.io.BufferedReader(java.io.InputStreamReader(input, Charsets.UTF_8), 1 shl 16).use { reader ->
            while (true) {
                val readStart = System.nanoTime()
                val line = reader.readLine() ?: break
                readNanos += System.nanoTime() - readStart
                if (line.isEmpty()) continue
                lines++
                val splitStart = System.nanoTime()
                val parts = line.split('\t', limit = 6)
                splitNanos += System.nanoTime() - splitStart
                if (parts.size < 5) continue
                val channelId = parts[0]
                if (allowedChannelIds.isNotEmpty() && !allowedChannelIds.contains(channelId.lowercase())) continue
                val start = parts[1].toLongOrNull() ?: continue
                val stop = parts[2].toLongOrNull() ?: continue
                if (stop <= start) continue
                val display = parts[3].ifEmpty { channelId }
                val buildStart = System.nanoTime()
                val matchKey = keyCache.getOrPut(display) { NameCleaner.epgMatchKey(display) }
                programmes.add(
                    Programme(
                        id = "epg_${channelId}_$start",
                        channelMatchKey = matchKey,
                        title = parts[4],
                        // Only what the guide actually says. Nothing is written in for it.
                        description = parts.getOrNull(5).orEmpty(),
                        startMs = start,
                        endMs = stop,
                        epgChannelId = channelId,
                    ),
                )
                buildNanos += System.nanoTime() - buildStart
                accepted++
                chunkCount++
                if (chunkCount == 2000) {
                    chunkNanos.add((System.nanoTime() - chunkStart) / 2000L / 1000L)
                    chunkStart = System.nanoTime()
                    chunkCount = 0
                }
                if (programmes.size >= maxProgrammes) break
            }
        }
        val totalMs = System.currentTimeMillis() - startedAt
        if (chunkCount > 0) chunkNanos.add((System.nanoTime() - chunkStart) / chunkCount / 1000L)
        val heapMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
        android.util.Log.i(
            "TVPERF",
            "epg rows lines=$lines accepted=$accepted readMs=${readNanos / 1_000_000} " +
                "splitMs=${splitNanos / 1_000_000} buildMs=${buildNanos / 1_000_000} " +
                "perRowUs=${if (accepted > 0) (splitNanos + buildNanos) / accepted / 1000 else 0} " +
                "chunkUs=$chunkNanos heapMb=${heapStart / (1024 * 1024)}->$heapMb names=${keyCache.size}",
        )
        if (guide != null) {
            android.util.Log.i(
                "TVPERF",
                "epg compact totalMs=$totalMs rawBytes=${guide.rawBytes} " +
                    "xmlBytes=${guide.outBytes} lines=$lines programmes=${programmes.size}",
            )
        }
        return programmes
    }

    /** Opens a guide URL and decompresses it on the fly when it is served as .gz. */
    fun openGuideStream(url: String, connectTimeoutSeconds: Long = 8, readTimeoutSeconds: Long = 60): Result<java.io.InputStream> = runCatching {
        val client = httpClient.newBuilder()
            .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .build()
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "TVPlus/1.0 (Android TV)")
            .build()
        val response = client.newCall(req).execute()
        if (!response.isSuccessful) error("HTTP ${response.code}")
        val body = response.body ?: error("empty guide response")
        val raw = body.byteStream()
        GuideStream(raw, url.endsWith(".gz", ignoreCase = true))
    }

    private fun parseXmltvFrom(
        parser: XmlPullParser,
        allowedChannelIds: Set<String>,
        maxProgrammes: Int,
    ): List<Programme> {
        val channelNames = HashMap<String, String>()
        val programmes = ArrayList<Programme>()

        var event = parser.eventType
        var currentTag = ""
        var currentChannelId = ""
        var currentDisplayName = ""
        var progChannelId = ""
        var progStart = 0L
        var progEnd = 0L
        var progTitle = ""
        var progDesc = ""
        var progCategory = ""
        var insideProgramme = false

        while (event != XmlPullParser.END_DOCUMENT) {
            // Stop reading the moment the cap is reached: the rest of the document is a guide
            // for channels this playlist does not have.
            if (programmes.size >= maxProgrammes) break
            when (event) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name
                    when (currentTag) {
                        "channel" -> {
                            currentChannelId = parser.getAttributeValue(null, "id").orEmpty()
                            currentDisplayName = ""
                        }
                        "programme" -> {
                            insideProgramme = true
                            progChannelId = parser.getAttributeValue(null, "channel").orEmpty()
                            progStart = parseXmltvTime(parser.getAttributeValue(null, "start").orEmpty())
                            progEnd = parseXmltvTime(parser.getAttributeValue(null, "stop").orEmpty())
                            progTitle = ""
                            progDesc = ""
                            progCategory = ""
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    val txt = parser.text?.trim().orEmpty()
                    if (txt.isNotEmpty()) {
                        if (insideProgramme) {
                            when (currentTag) {
                                "title" -> if (progTitle.isEmpty()) progTitle = txt
                                "desc" -> if (progDesc.isEmpty()) progDesc = txt
                                "category" -> if (progCategory.isEmpty()) progCategory = txt
                            }
                        } else if (currentTag == "display-name" && currentDisplayName.isEmpty()) {
                            currentDisplayName = txt
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "channel" -> {
                            if (currentChannelId.isNotEmpty() && currentDisplayName.isNotEmpty()) {
                                channelNames[currentChannelId] = currentDisplayName
                            }
                            currentChannelId = ""
                        }
                        "programme" -> {
                            val wanted = allowedChannelIds.isEmpty() ||
                                allowedChannelIds.contains(progChannelId.lowercase())
                            if (insideProgramme && progTitle.isNotEmpty() && progEnd > progStart && wanted) {
                                val display = channelNames[progChannelId] ?: progChannelId
                                programmes.add(
                                    Programme(
                                        id = "epg_${progChannelId}_${progStart}",
                                        channelMatchKey = NameCleaner.epgMatchKey(display),
                                        title = progTitle,
                                        description = progDesc.ifEmpty { "Live broadcast on $display." },
                                        startMs = progStart,
                                        endMs = progEnd,
                                        category = progCategory,
                                        epgChannelId = progChannelId,
                                    )
                                )
                            }
                            insideProgramme = false
                        }
                    }
                    currentTag = ""
                }
            }
            event = parser.next()
        }
        return programmes
    }

    private fun parseXmltvTime(raw: String): Long {
        if (raw.length < 14) return 0L
        return runCatching {
            val clean = raw.take(14)
            val fmt = SimpleDateFormat("yyyyMMddHHmmss", Locale.US)
            fmt.timeZone = TimeZone.getTimeZone("UTC")
            fmt.parse(clean)?.time ?: 0L
        }.getOrDefault(0L)
    }

    /**
     * Reads the x-tvg-url the playlist declares in its #EXTM3U header. The free playlist names its
     * own guide there, which is the difference between real programmes and an empty column.
     */
    fun parseHeaderEpgUrl(content: String): String? {
        val end = content.indexOf('\n').let { if (it < 0) content.length else it }
        if (!content.regionMatches(0, "#EXTM3U", 0, 7, ignoreCase = true)) return null
        var i = 0
        while (i < end) {
            val q = content.indexOf("x-tvg-url=", i, ignoreCase = true)
            if (q < 0 || q >= end) return null
            val v = q + "x-tvg-url=".length
            if (v < end && content[v] == '"') {
                val close = content.indexOf('"', v + 1)
                if (close > v && close <= end) return content.substring(v + 1, close).trim().ifEmpty { null }
            }
            i = q + 1
        }
        return null
    }

    /** Fetches a URL and gunzips it when the payload is gzip, which the guide usually is. */
    fun fetchGunzipped(url: String, connectTimeoutSeconds: Long = 5, readTimeoutSeconds: Long = 25): Result<String> = runCatching {
        val client = httpClient.newBuilder()
            .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSeconds, TimeUnit.SECONDS)
            .build()
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "TVPlus/1.0 (Android TV)")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val stream = resp.body?.byteStream() ?: error("empty body")
            val peek = java.io.PushbackInputStream(stream, 2)
            val two = ByteArray(2)
            val read = peek.read(two)
            if (read > 0) peek.unread(two, 0, read)
            val gz = read == 2 && two[0] == 0x1f.toByte() && two[1] == 0x8b.toByte()
            if (gz) {
                java.util.zip.GZIPInputStream(peek).bufferedReader().use { it.readText() }
            } else {
                peek.bufferedReader().use { it.readText() }
            }
        }
    }
}

/**
 * The guide read with its two halves timed apart. Bytes and blocked time are counted on the
 * socket side and on the decompressed side, so a guide that takes a minute can be attributed to
 * the download, the gunzip or the XML walk instead of guessed at. The counters cost one
 * nanoTime pair per buffer read, which is nothing next to the inflate itself.
 */
class GuideStream internal constructor(
    body: java.io.InputStream,
    gzipped: Boolean,
) : java.io.InputStream() {

    private val counter = Counted(body)
    private val decoded: java.io.InputStream =
        if (gzipped) java.util.zip.GZIPInputStream(counter, 64 * 1024) else counter

    /** Bytes taken off the socket (compressed when the guide is served as .gz). */
    val rawBytes: Long get() = counter.bytes

    /** Time blocked reading the socket. */
    val rawNanos: Long get() = counter.nanos

    /** Bytes handed to the parser, after decompression. */
    var outBytes = 0L
        private set

    /** Time blocked reading the decompressed stream, which includes [rawNanos]. */
    var outNanos = 0L
        private set

    override fun read(): Int {
        val startedAt = System.nanoTime()
        val value = decoded.read()
        outNanos += System.nanoTime() - startedAt
        if (value >= 0) outBytes++
        return value
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val startedAt = System.nanoTime()
        val count = decoded.read(b, off, len)
        outNanos += System.nanoTime() - startedAt
        if (count > 0) outBytes += count
        return count
    }

    override fun available(): Int = decoded.available()

    override fun close() = decoded.close()

    private class Counted(private val inner: java.io.InputStream) : java.io.InputStream() {
        var bytes = 0L
        var nanos = 0L

        override fun read(): Int {
            val startedAt = System.nanoTime()
            val value = inner.read()
            nanos += System.nanoTime() - startedAt
            if (value >= 0) bytes++
            return value
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val startedAt = System.nanoTime()
            val count = inner.read(b, off, len)
            nanos += System.nanoTime() - startedAt
            if (count > 0) bytes += count
            return count
        }

        override fun close() = inner.close()
    }
}
