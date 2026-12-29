package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Looks a channel up on Wikipedia and returns a short description plus the
 * article's own lead image. Nothing here is invented: if the lookup finds no
 * suitable article the caller shows nothing.
 *
 * Rules this follows:
 *  - search first, then take the summary: a bare title lookup resolves
 *    "الجزيرة" to the article about an island, not the channel.
 *  - Arabic is tried first, English second.
 *  - only a plain article with a real extract is accepted; disambiguation pages
 *    are skipped.
 *  - the image URL is used exactly as the API returns it.
 *  - results are cached in memory and on disk per resolved title.
 */
object WikipediaClient {

    data class Info(
        val title: String,
        val extract: String,
        val imageUrl: String?,
    )

    private const val UA = "TVPlus/1.0 (Android TV; https://github.com/menazaki60-creator/tvplus-build)"
    private const val TIMEOUT_MS = 6000
    private const val MAX_EXTRACT = 320

    private val memory = HashMap<String, Info?>()

    /** Cached result for a channel name, or null when we have never looked it up. */
    @Synchronized
    fun peek(channelName: String): Info? = memory[channelName]

    @Synchronized
    private fun remember(channelName: String, info: Info?) {
        memory[channelName] = info
    }

    suspend fun lookup(context: Context, channelName: String): Info? = withContext(Dispatchers.IO) {
        peek(channelName)?.let { return@withContext it }
        if (memory.containsKey(channelName)) return@withContext null

        val diskKey = "wiki_" + channelName.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(60)
        readDisk(context, diskKey)?.let {
            remember(channelName, it)
            return@withContext it
        }

        val found = resolve(channelName)
        remember(channelName, found)
        found?.let { writeDisk(context, diskKey, it) }
        found
    }

    private fun resolve(channelName: String): Info? {
        val clean = NameCleaner.displayName(channelName, cleanEnabled = true).trim()
        if (clean.isEmpty()) return null

        val queries = listOf(
            "ar" to clean,
            "ar" to "$clean قناة",
            "en" to clean,
            "en" to "$clean television channel",
        )
        for ((lang, query) in queries) {
            val title = searchTitle(lang, query) ?: continue
            val info = summary(lang, title) ?: continue
            if (info.extract.isNotBlank()) return info
        }
        return null
    }

    /** Best matching article title for a query, or null. */
    private fun searchTitle(lang: String, query: String): String? {
        val url = "https://$lang.wikipedia.org/w/api.php?action=query&list=search" +
            "&srsearch=${enc(query)}&srlimit=3&format=json&srnamespace=0"
        val body = get(url) ?: return null
        return pickTitle(body, query)
    }

    /** Best matching article title from a search response, or null. */
    internal fun pickTitle(body: String, query: String): String? = runCatching {
        val arr = JSONObject(body).getJSONObject("query").getJSONArray("search")
        val wanted = normalise(query)
        var fallback: String? = null
        for (i in 0 until arr.length()) {
            val title = arr.getJSONObject(i).getString("title")
            val n = normalise(title)
            if (n == wanted) return title
            // Only a qualified version of the same name counts, e.g. "الجزيرة (قناة)"
            // for "الجزيرة". A shorter, different article (the island "جزيرة") must not win.
            if (fallback == null && n.startsWith(wanted) && wanted.length >= 4) fallback = title
        }
        fallback
    }.getOrNull()
    }

    /** Plain article with an extract, or null for a missing or ambiguous page. */
    private fun summary(lang: String, title: String): Info? {
        val body = get("https://$lang.wikipedia.org/api/rest_v1/page/summary/${enc(title)}") ?: return null
        return parseSummary(body, title)
    }

    /** Reads a summary response. Only a plain article with a real extract is accepted. */
    internal fun parseSummary(body: String, fallbackTitle: String): Info? = runCatching {
        val o = JSONObject(body)
        val type = o.optString("type", "standard")
        if (type != "standard") return null
        val extract = o.optString("extract", "").trim()
        if (extract.isEmpty()) return null
        val image = o.optJSONObject("thumbnail")?.optString("source")
            ?: o.optJSONObject("originalimage")?.optString("source")
        Info(
            title = o.optString("title", fallbackTitle),
            extract = extract.take(MAX_EXTRACT),
            imageUrl = image?.takeIf { it.startsWith("https://") },
        )
    }.getOrNull()
    }

    private fun get(url: String): String? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Accept", "application/json")
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
        }
        try {
            if (conn.responseCode != 200) return null
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun normalise(s: String): String =
        s.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), "")

    private fun dir(context: Context): File =
        File(context.cacheDir, "wiki_cache").apply { mkdirs() }

    private fun readDisk(context: Context, key: String): Info? = runCatching {
        val f = File(dir(context), "$key.json")
        if (!f.exists()) return null
        val o = JSONObject(f.readText())
        Info(
            title = o.getString("title"),
            extract = o.getString("extract"),
            imageUrl = o.optString("imageUrl").takeIf { it.isNotEmpty() },
        )
    }.getOrNull()

    private fun writeDisk(context: Context, key: String, info: Info) = runCatching {
        val o = JSONObject()
            .put("title", info.title)
            .put("extract", info.extract)
            .put("imageUrl", info.imageUrl ?: "")
        File(dir(context), "$key.json").writeText(o.toString())
    }
}
