package com.example.data

/**
 * Resolves channel logos at runtime. Nothing is bundled in the APK.
 *
 * Order, as specified:
 *   1. the app's own logo library (docs/logos/index.json in the build repo)
 *   2. the playlist's tvg-logo URL
 *   3. no logo -> the channel's initial block (see ChannelLogoBadge)
 */
object LogoResolver {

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
            val key = NameCleaner.epgMatchKey(channel.rawName)
            libraryFiles.entries
                .firstOrNull { key.contains(it.key) }
                ?.let { return LIBRARY_BASE + it.value }
        }
        if (channel.logoUrl.startsWith("http://") || channel.logoUrl.startsWith("https://")) {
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
