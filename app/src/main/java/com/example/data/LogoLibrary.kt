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

    private const val INDEX_FILE = "logo_index.json"
    private const val OVERRIDES_FILE = "logo_overrides.json"
    private const val REFRESH_AFTER_MS = 7L * 24L * 60L * 60L * 1000L
    private const val TIMEOUT_MS = 8000

    private val index = HashMap<String, String>(40_000)
    private val overrides = HashMap<String, String>()

    /** Bumped when the library becomes available so badges recompose. */
    var version by mutableIntStateOf(0)
        private set

    /** Hand correction first, then the library, then nothing. */
    fun lookup(rawName: String): String? {
        val key = rawName.trim()
        if (key.isEmpty()) return null
        overrides[key.lowercase()]?.let { return it }
        overrides[normalise(key)]?.let { return it }
        return index[normalise(key)]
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

    /** Same rules as the generator: strip decoration, not meaning. */
    fun normalise(raw: String): String {
        var s = raw.lowercase()
        s = s.replace(Regex("[（(\\[{].*?[)\\]}]"), " ")
        s = Regex("^[a-z]{2,4}\\s*\\|\\s*").replace(s, "")
        s = Regex("^4k\\s*\\|\\s*").replace(s, "")
        s = Regex("^[a-z]{2,4}\\s+").replace(s, "")
        s = s.replace(
            Regex("\\b(hd|fhd|uhd|4k|sd|hevc|h265|h264|1080p|720p|576p|backup|alt|raw|vip|plus)\\b"),
            " ",
        )
        s = s.replace(Regex("\\s*-\\s*(hd|fhd|uhd|4k|sd)\\s*$"), " ")
        return s.replace(Regex("[^a-z0-9\\u0600-\\u06ff]+"), "")
    }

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
