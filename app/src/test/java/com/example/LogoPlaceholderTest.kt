package com.example

import com.example.data.Channel
import com.example.data.LogoResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * His playlist pastes one generic picture onto 1,503 rows and blocks hotlinks on others.
 * The rule that decides "this URL is a logo, not a placeholder" lives in the resolver, so it
 * is pinned here: it cannot be seen in the offline render harness.
 */
@RunWith(RobolectricTestRunner::class)
class LogoPlaceholderTest {

    private fun channel(i: Int, name: String, logo: String) = Channel(
        id = "c$i",
        number = i,
        rawName = name,
        group = "News",
        streamUrl = "https://stream.example/$i",
        logoUrl = logo,
    )

    @Test
    fun aLogoSharedByMoreThanFiveChannelsIsRefused() {
        val shared = "https://b1gchlogos.xyz/wp-content/uploads/2023/05/Adults-Only.png"
        val channels = (1..6).map { channel(it, "Channel $it", shared) }
        LogoResolver.registerPlaylist(channels)

        assertFalse(LogoResolver.usablePlaylistLogo(shared))
        assertNull(LogoResolver.resolveUrl(channels[0], useRuntimeLogoLibrary = true))
    }

    @Test
    fun aLogoSharedByAFewChannelsIsKept() {
        val url = "https://upload.wikimedia.org/wikipedia/commons/a/abc.png"
        val channels = (1..3).map { channel(it, "Feed $it", url) }
        LogoResolver.registerPlaylist(channels)

        assertTrue(LogoResolver.usablePlaylistLogo(url))
        assertEquals(url, LogoResolver.resolveUrl(channels[0], useRuntimeLogoLibrary = true))
    }

    @Test
    fun aBlockedHostIsRefusedEvenWhenOneChannelUsesIt() {
        val url = "https://i.imgur.com/abc.png"
        val channels = listOf(channel(1, "Only One", url))
        LogoResolver.registerPlaylist(channels)

        assertNull(LogoResolver.resolveUrl(channels[0], useRuntimeLogoLibrary = true))
    }

    @Test
    fun aChannelWithNoLogoFallsToItsInitials() {
        val channels = listOf(channel(1, "Nothing Here", ""))
        LogoResolver.registerPlaylist(channels)

        assertNull(LogoResolver.resolveUrl(channels[0], useRuntimeLogoLibrary = true))
    }
}
