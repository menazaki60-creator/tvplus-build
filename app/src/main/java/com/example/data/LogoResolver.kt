package com.example.data

/**
 * Resolves channel logos strictly at runtime from playlist tvg-logo URLs
 * or an online open logo library URL convention. Zero channel logos are bundled in the APK.
 */
object LogoResolver {

    private const val TV_LOGO_CDN_BASE =
        "https://raw.githubusercontent.com/tv-logo/tv-logos/main/countries/united-states/"

    private val knownSlugs = mapOf(
        "aljazeera" to "al-jazeera-english-qa.png",
        "abcnewslive" to "abc-news-live-us.png",
        "dw" to "dw-english-de.png",
        "france24" to "france-24-en-fr.png",
        "redbull" to "red-bull-tv-eu.png",
        "beinsportsxtra" to "bein-sports-xtra-us.png",
        "pbskids" to "pbs-kids-us.png",
        "tastemade" to "tastemade-us.png",
        "arirang" to "arirang-tv-kr.png",
        "classicmovies" to "classic-movies-us.png",
    )

    fun resolveUrl(channel: Channel, useRuntimeLogoLibrary: Boolean): String? {
        if (channel.logoUrl.startsWith("http://") || channel.logoUrl.startsWith("https://")) {
            return channel.logoUrl
        }
        if (!useRuntimeLogoLibrary) return null

        val key = NameCleaner.epgMatchKey(channel.rawName)
        knownSlugs.entries.firstOrNull { key.contains(it.key) }?.let { match ->
            return when {
                match.value.endsWith("-uk.png") ->
                    "https://raw.githubusercontent.com/tv-logo/tv-logos/main/countries/united-kingdom/${match.value}"
                match.value.endsWith("-de.png") ->
                    "https://raw.githubusercontent.com/tv-logo/tv-logos/main/countries/germany/${match.value}"
                match.value.endsWith("-fr.png") ->
                    "https://raw.githubusercontent.com/tv-logo/tv-logos/main/countries/france/${match.value}"
                match.value.endsWith("-qa.png") ->
                    "https://raw.githubusercontent.com/tv-logo/tv-logos/main/countries/qatar/${match.value}"
                match.value.endsWith("-eu.png") ->
                    "https://raw.githubusercontent.com/tv-logo/tv-logos/main/countries/international/${match.value}"
                else -> "$TV_LOGO_CDN_BASE${match.value}"
            }
        }
        return null
    }

    /** Short crisp monogram shown instantaneously while runtime logos load or when offline. */
    fun monogram(channel: Channel): String {
        val clean = NameCleaner.displayName(channel.rawName, cleanEnabled = true)
        val words = clean.split(" ").filter { it.isNotBlank() }
        return when {
            words.isEmpty() -> "TV"
            words.size == 1 -> words[0].take(4).uppercase()
            else -> words.take(3).joinToString("") { it.first().uppercaseChar().toString() }
        }
    }
}
