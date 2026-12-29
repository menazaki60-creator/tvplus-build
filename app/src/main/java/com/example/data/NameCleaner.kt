package com.example.data

/**
 * Cleans noisy IPTV channel names (prefixes, codecs, resolution tags, brackets,
 * and trailing provider IDs/numbers) and builds normalized keys for automatic
 * zero-config EPG matching.
 */
object NameCleaner {

    private val bracketBlockRegex = Regex("""(\[[^\]]*\]|\([^)]*\)|\{[^}]*\})""")
    private val prefixRegex = Regex(
        """^\s*((?:[A-Z]{2,3}|ENG|SPA|FRA|ARA|DEU|ITA|POR|VIP|RAW)\s*[:|\-–—]\s*)+""",
        RegexOption.IGNORE_CASE,
    )
    private val qualityTagRegex = Regex(
        """\b(4K|8K|UHD|FHD|HD|SD|HQ|LQ|HEVC|H\.?265|H\.?264|60FPS|50FPS|MULTI|BACKUP|ALT|VIP|RAW|2160P|1080P|720P|480P)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val trailingSeparatedIdRegex = Regex(
        """(\s*[-|_:]\s*(?:id\s*[:#]?\s*)?\d+\s*)+$""",
        RegexOption.IGNORE_CASE,
    )
    private val trailingLabeledIdRegex = Regex(
        """(\s+(?:#|id\s*[:#]?)\s*\d+\s*)+$""",
        RegexOption.IGNORE_CASE,
    )
    private val trailingNumericIdRegex = Regex(
        """\s+(?:0\d+|\d{3,})\s*$""",
    )
    private val emptySeparatorRegex = Regex("""(\s*[-|–—:]\s*){2,}""")
    private val multiSpaceRegex = Regex("""\s{2,}""")
    private val matchStripRegex = Regex("""[^a-z0-9]""")

    fun displayName(rawName: String, cleanEnabled: Boolean): String {
        if (!cleanEnabled) return rawName.trim()
        var current = rawName.trim()
        // Run up to 3 passes so removing a trailing ID or bracket exposes tags cleanly
        repeat(3) {
            val next = current
                .replace(bracketBlockRegex, " ")
                .replace(prefixRegex, "")
                .replace(qualityTagRegex, " ")
                .replace(trailingSeparatedIdRegex, "")
                .replace(trailingLabeledIdRegex, "")
                .replace(trailingNumericIdRegex, "")
                .replace(emptySeparatorRegex, " ")
                .replace(multiSpaceRegex, " ")
                .trim()
                .trim('-', '|', ':', '.', '–', '—', '_')
                .trim()
            if (next == current) return@repeat
            current = next
        }
        return current.ifEmpty { rawName.trim() }
    }

    /**
     * Generates a canonical EPG match key from either a channel name or an XMLTV display-name.
     * Strips country tags, quality suffixes, punctuation, and whitespace so channels match automatically.
     */
    fun epgMatchKey(name: String): String {
        val base = displayName(name, cleanEnabled = true).lowercase()
        val withoutQuality = base
            .replace("international", "intl")
            .replace("television", "tv")
            .replace("channel", "")
            .replace("network", "")
            .replace("plus", "")
            .replace("+", "")
        return matchStripRegex.replace(withoutQuality, "")
    }

    /** Key for programmes indexed by the XMLTV channel id, which is what a tvg-id points at. */
    fun epgIdKey(id: String): String = "id:" + id.trim().lowercase()

    /** The best key for a channel: its tvg-id when it has one, otherwise its cleaned name. */
    fun epgKeyFor(channel: Channel): String =
        if (channel.tvgId.isNotBlank()) epgIdKey(channel.tvgId) else epgMatchKey(channel.rawName)
}
