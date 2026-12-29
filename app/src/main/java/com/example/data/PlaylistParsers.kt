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
        val n = content.length
        val channels = ArrayList<Channel>(4096)
        var number = startChannelNumber
        var metaStart = -1
        var metaEnd = -1
        var i = 0
        while (i < n) {
            var j = content.indexOf('\n', i)
            if (j < 0) j = n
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
            if (rawName.isEmpty()) rawName = tvgName.ifEmpty { "Channel $number" }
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
        val loopMs = System.currentTimeMillis() - started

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
            "parseM3u rows=${channels.size} loopMs=$loopMs placeholderMs=${System.currentTimeMillis() - started - loopMs}",
        )
        return channels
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

    fun fetchText(url: String): Result<String> = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "TVPlus/1.0 (Android TV)")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
    }

    /**
     * Fetches live streams from an Xtream Codes server (`player_api.php`).
     */
    fun fetchXtreamChannels(source: PlaylistSource): Result<List<Channel>> = runCatching {
        val base = source.url.trimEnd('/')
        val apiUrl = "$base/player_api.php?username=${source.username}&password=${source.password}&action=get_live_streams"
        val body = fetchText(apiUrl).getOrThrow()
        val array = JSONArray(body)
        val result = ArrayList<Channel>(array.length())
        for (i in 0 until array.length()) {
            val obj: JSONObject = array.getJSONObject(i)
            val streamId = obj.optString("stream_id", obj.optInt("stream_id").toString())
            val name = obj.optString("name", "Channel ${i + 1}")
            val icon = obj.optString("stream_icon", "")
            val epgChannelId = obj.optString("epg_channel_id", "")
            val ext = obj.optString("container_extension", "m3u8").ifEmpty { "m3u8" }
            val streamUrl = "$base/live/${source.username}/${source.password}/$streamId.$ext"
            val category = normalizeGroup(obj.optString("category_name", "Entertainment"))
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
    fun parseXmltv(xml: String): List<Programme> {
        val channelNames = HashMap<String, String>()
        val programmes = ArrayList<Programme>()
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))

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
                            if (insideProgramme && progTitle.isNotEmpty() && progEnd > progStart) {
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
}
