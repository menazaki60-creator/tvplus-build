package com.example.data

/**
 * Resolves channel logos at runtime. Nothing is bundled in the APK.
 *
 * Order, as specified:
 *   1. the app's own logo library (docs/logos/index.json in the build repo)
 *   2. the playlist's tvg-logo URL, unless that URL is a placeholder or on a blocked host
 *   3. no logo -> the channel's initial block (see ChannelLogoBadge)
 */
object LogoResolver {

    /**
     * A URL that more channels than this share is the provider's placeholder, not a logo.
     * His playlist carries one such image on 395 rows; drawing it on every one of them looks
     * like a broken app, which is worse than the channel's initials.
     */
    const val SHARED_LOGO_LIMIT = 5

    /**
     * Hosts that hand back a search thumbnail or nothing at all rather than the logo.
     *
     * imgur and ibb used to be here, and that was the reason almost no channel had a logo: his
     * playlist carries 6,921 logos on i.imgur.com and 220 on i.ibb.co, and the resolver refused
     * the whole host before it ever asked for one. Both serve the image to any user agent,
     * including the app's image loader, so the share limit above is the right guard against a
     * provider placeholder: it rejects a URL many channels share, not a host.
     */
    private val BLOCKED_HOSTS = setOf(
        "encrypted-tbn0.gstatic.com", "lh3.googleusercontent.com", "yt3.googleusercontent.com",
        "blogger.googleusercontent.com", "b1gchlogos.xyz", "www.tvchinese.net",
    )

    @Volatile
    private var logoShares: Map<String, Int> = emptyMap()

    /** Counts once per playlist change how many channels carry each logo URL. */
    fun registerPlaylist(channels: List<Channel>) {
        val counts = HashMap<String, Int>()
        for (channel in channels) {
            val url = channel.logoUrl
            if (url.isNotEmpty()) counts[url] = (counts[url] ?: 0) + 1
        }
        logoShares = counts
    }

    /** True when the playlist's own logo says something about this channel. */
    fun usablePlaylistLogo(url: String): Boolean {
        if (!url.startsWith("http://") && !url.startsWith("https://")) return false
        val host = runCatching { java.net.URI(url).host?.lowercase() }.getOrNull()
        if (host != null && host in BLOCKED_HOSTS) return false
        return (logoShares[url] ?: 0) <= SHARED_LOGO_LIMIT
    }

    /** Where the library lives. Same folder the repo serves for the render set. */
    const val LIBRARY_BASE =
        "https://raw.githubusercontent.com/menazaki60-creator/tvplus-build/main/docs/logos/"

    /** The index itself; kept in step with docs/logos/index.json. */
    const val LIBRARY_INDEX_URL = LIBRARY_BASE + "index.json"

    /**
     * key -> file, mirroring docs/logos/index.json so the ten bundled channels
     * resolve without waiting for a network round trip. Unknown channels fall
     * through to their playlist tvg-logo.
     */
    private val libraryFiles = mapOf(
        "aljazeera" to "aljazeera.png",
        "abcnewslive" to "abcnewslive.png",
        "dw" to "dw.png",
        "france24" to "france24.png",
        "redbull" to "redbull.png",
        "beinsportsxtra" to "beinsportsxtra.png",
        "pbskids" to "pbskids.png",
        "tastemade" to "tastemade.png",
        "arirang" to "arirang.png",
        "classicmovies" to "classicmovies.png",
    )

    fun resolveUrl(channel: Channel, useRuntimeLogoLibrary: Boolean): String? {
        if (useRuntimeLogoLibrary) {
            // The library file first: thousands of channels, corrected by hand when wrong.
            // A miss falls through to the playlist's own tvg-logo, never to nothing.
            LogoLibrary.lookup(channel.rawName)?.let { return it }
            // Whole leading words only. A substring test put DW on anything whose key
            // happened to contain "dw", and a wrong logo is worse than initials.
            val words = NameCleaner.displayName(channel.rawName, cleanEnabled = true)
                .split(" ")
                .map { w -> w.lowercase().filter { it.isLetterOrDigit() } }
                .filter { it.isNotEmpty() }
            var prefix = ""
            for (word in words) {
                prefix += word
                libraryFiles[prefix]?.let { return LIBRARY_BASE + it }
            }
        }
        if (usablePlaylistLogo(channel.logoUrl)) {
            return channel.logoUrl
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
