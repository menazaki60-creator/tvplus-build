package com.example.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * The app's channel logo library: one file of normalised channel name -> logo URL,
 * plus a small overrides file for hand corrections.
 *
 * Both live in the build repo and are fetched once, then cached on disk, so adding or
 * fixing a logo needs no rebuild. Until the library has loaded, [lookup] returns null
 * and the badge falls back to the playlist's own tvg-logo and then to the initials.
 */
object LogoLibrary {

    private const val BASE =
        "https://raw.githubusercontent.com/menazaki60-creator/tvplus-build/main/docs/logos/"
    const val INDEX_URL = BASE + "index.json"
    const val OVERRIDES_URL = BASE + "overrides.json"

    private const val INDEX_FILE = "logo_index_v4.json"
    private const val OVERRIDES_FILE = "logo_overrides_v4.json"
    private const val REFRESH_AFTER_MS = 3L * 24L * 60L * 60L * 1000L
    private const val TIMEOUT_MS = 8000

    private val index = HashMap<String, String>(40_000)
    private val overrides = HashMap<String, String>()

    /** Bumped when the library becomes available so badges recompose. */
    var version by mutableIntStateOf(0)
        private set

    // Lead images resolved from Wikipedia at runtime, for channels no logo source lists.
    private val wiki = HashMap<String, String>()
    private val wikiMisses = HashSet<String>()
    private val wikiInFlight = java.util.concurrent.atomic.AtomicInteger(0)

    /** Bumped when a Wikipedia logo arrives so the badge recomposes. */
    var wikiRevision by mutableIntStateOf(0)
        private set

    fun peekWiki(channelName: String): String? = wiki[channelName]

    /**
     * Last resort for a channel no catalogue covers: the lead image of its Wikipedia
     * article, found the same way the information panel finds its description. Only a
     * plain article with a real image is accepted; anything else is remembered as a miss
     * so the app does not ask twice. At most two lookups run at once.
     */
    suspend fun ensureWikiLogo(context: Context, channelName: String) {
        if (wiki.containsKey(channelName) || wikiMisses.contains(channelName)) return
        if (wikiInFlight.get() >= 2) return
        wikiInFlight.incrementAndGet()
        try {
            val info = withContext(Dispatchers.IO) { WikipediaClient.lookup(context, channelName) }
            val url = info?.imageUrl
            if (url != null && url.startsWith("https://")) {
                wiki[channelName] = url
                wikiRevision++
            } else {
                wikiMisses.add(channelName)
            }
        } finally {
            wikiInFlight.decrementAndGet()
        }
    }

    /** Test seam: install a library without the network, exactly as a fetch would. */
    fun installForTest(logos: Map<String, String>) {
        index.clear()
        index.putAll(logos)
        version++
    }

    /** Hand correction first, then the library, then nothing. */
    fun lookup(rawName: String): String? {
        val key = rawName.trim()
        if (key.isEmpty()) return null
        overrides[key.lowercase()]?.let { return it }
        overrides[normalise(key)]?.let { return it }

        // Exact on the name as written, then on the cleaned name (group prefix, country
        // code, superscript marker and season suffix removed), then the leading words on
        // their own, which is how a channel listed once per programme still matches.
        for (candidate in candidates(key)) {
            index[normalise(candidate)]?.let { return it }
        }
        val cleaned = clean(key)
        val tokens = cleaned.split(" ").filter { it.isNotBlank() }
        for (n in minOf(5, tokens.size) downTo 1) {
            val k = normalise(tokens.take(n).joinToString(" "))
            if (k.length >= 6) index[k]?.let { return it }
        }
        return null
    }

    suspend fun ensureLoaded(context: Context) = withContext(Dispatchers.IO) {
        if (version > 0) return@withContext
        val dir = context.filesDir
        val indexFile = File(dir, INDEX_FILE)
        val overridesFile = File(dir, OVERRIDES_FILE)
        val stale = !indexFile.exists() ||
            System.currentTimeMillis() - indexFile.lastModified() > REFRESH_AFTER_MS

        if (stale) {
            fetch(INDEX_URL)?.let { body ->
                runCatching { indexFile.writeText(body) }
            }
            fetch(OVERRIDES_URL)?.let { body ->
                runCatching { overridesFile.writeText(body) }
            }
        }

        val loaded = runCatching {
            if (!indexFile.exists()) return@runCatching 0
            val root = JSONObject(indexFile.readText())
            val logos = root.optJSONObject("logos") ?: return@runCatching 0
            val keys = logos.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = logos.optString(k)
                if (v.startsWith("https://")) index[k] = v
            }
            index.size
        }.getOrDefault(0)

        runCatching {
            if (overridesFile.exists()) {
                val root = JSONObject(overridesFile.readText())
                val logos = root.optJSONObject("logos") ?: return@runCatching
                val keys = logos.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = logos.optString(k)
                    if (v.startsWith("https://")) overrides[normalise(k)] = v
                }
            }
        }

        if (loaded > 0) version++
        Unit
    }

    /** What one press of "Refresh logos" produced, so Settings can show it in place. */
    data class RefreshOutcome(
        val ok: Boolean,
        val keys: Int,
        val dateLabel: String,
        val error: String,
    )

    /** When the copy on this device was last written, as the row shows it. */
    fun cachedInfo(context: Context): Pair<Int, String> {
        val file = File(context.filesDir, INDEX_FILE)
        if (!file.exists()) return 0 to ""
        return index.size to dateLabel(file.lastModified())
    }

    private fun dateLabel(ms: Long): String {
        if (ms <= 0L) return ""
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = ms }
        val months = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        return "${cal.get(java.util.Calendar.DAY_OF_MONTH)} ${months[cal.get(java.util.Calendar.MONTH)]}"
    }

    /**
     * Fetches both files again, on demand, and only replaces the cached copies once the new
     * index parses and carries at least one key. A failure leaves the device exactly as it
     * was, so a press can never strip him of the logos he already has.
     */
    suspend fun refreshNow(context: Context): RefreshOutcome = withContext(Dispatchers.IO) {
        val indexBody = fetch(INDEX_URL)
            ?: return@withContext RefreshOutcome(false, index.size, "", "Could not reach the logo index")
        val overridesBody = fetch(OVERRIDES_URL)
            ?: return@withContext RefreshOutcome(false, index.size, "", "Could not reach the overrides file")
        val fresh = parseIndex(indexBody)
        if (fresh == null) {
            return@withContext RefreshOutcome(false, index.size, "", "The new logo index did not parse")
        }
        if (fresh.isEmpty()) {
            return@withContext RefreshOutcome(false, index.size, "", "The new logo index came back empty")
        }
        val dir = context.filesDir
        writeAtomically(File(dir, INDEX_FILE), indexBody)
        writeAtomically(File(dir, OVERRIDES_FILE), overridesBody)
        index.clear()
        index.putAll(fresh)
        overrides.clear()
        overrides.putAll(parseOverrides(overridesBody))
        version++
        RefreshOutcome(true, fresh.size, dateLabel(System.currentTimeMillis()), "")
    }

    private fun writeAtomically(target: File, body: String) {
        val temp = File(target.parentFile, target.name + ".new")
        runCatching {
            temp.writeText(body)
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) target.writeText(body)
        }.onFailure { temp.delete() }
    }

    private fun parseIndex(body: String): HashMap<String, String>? = runCatching {
        val logos = JSONObject(body).optJSONObject("logos") ?: return@runCatching null
        val map = HashMap<String, String>(40_000)
        val keys = logos.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = logos.optString(k)
            if (v.startsWith("https://")) map[k] = v
        }
        map
    }.getOrNull()

    private fun parseOverrides(body: String): Map<String, String> = runCatching {
        val logos = JSONObject(body).optJSONObject("logos") ?: return@runCatching emptyMap()
        val map = HashMap<String, String>()
        val keys = logos.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = logos.optString(k)
            if (v.startsWith("https://")) map[normalise(k)] = v
        }
        map
    }.getOrDefault(emptyMap())

    /** Same rules as the generator: strip decoration, not meaning. */
    fun normalise(raw: String): String {
        var s = raw.lowercase()
        s = Regex("[（(\\[{].*?[)\\]}]").replace(s, " ")
        s = s.replace(
            Regex("\\b(hd|fhd|uhd|4k|sd|hevc|h265|h264|1080p|720p|576p|backup|alt|raw|vip|plus)\\b"),
            " ",
        )
        return s.replace(Regex("[^a-z0-9\\u0600-\\u06ff]+"), "")
    }

    private fun candidates(raw: String): List<String> =
        listOf(raw, clean(raw)).distinct()

    /**
     * His line names channels as "<group or country> <separator> <channel> <marker> <programme>".
     * Removing those decorations is not a looser match, it is a cleaner name going into the
     * same strict comparison.
     */
    private fun clean(raw: String): String {
        var n = raw.trim()
        n = Regex("^[A-Za-z0-9]{2,4}\\s*\\|\\s*").replace(n, "")
        var previous = ""
        while (previous != n) {
            previous = n
            Regex("^([A-Za-z]{2,4})\\s*[-|:]\\s*").find(n)?.let { m ->
                if (m.groupValues[1].lowercase() in COUNTRY_CODES) n = n.substring(m.range.last + 1)
            }
            Regex("^([A-Za-z]{2,4})\\s+").find(n)?.let { m ->
                if (m.groupValues[1].lowercase() in COUNTRY_CODES) n = n.substring(m.range.last + 1)
            }
        }
        n = Regex("[\u00b2\u00b3\u2074-\u2079\u2070\u00b9]").replace(n, "")
        n = Regex("\\s*[Ss]\\d{1,2}\\s*$").replace(n, "")
        n = Regex("[（(\\[{].*?[)\\]}]").replace(n, " ")
        return n.trim()
    }

    private val COUNTRY_CODES = setOf(
        "lbn", "lb", "uk", "gb", "usa", "us", "ar", "fr", "de", "hk", "kr", "jp", "eg",
        "sa", "ae", "qa", "kw", "bh", "om", "jo", "iq", "sy", "ps", "ye", "ma", "dz", "tn",
        "ly", "sd", "tr", "in", "pk", "ca", "au", "br", "mx", "it", "es", "nl", "be", "se",
        "no", "dk", "fi", "pl", "ru", "ua", "gr", "pt", "ch", "at", "ie", "nz", "za", "ng",
        "ke", "ph", "id", "my", "sg", "th", "vn", "cn", "tw",
    )

    private fun fetch(url: String): String? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("User-Agent", "TVPlus/1.0 (Android TV)")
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
}
