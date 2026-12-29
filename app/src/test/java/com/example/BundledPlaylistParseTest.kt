package com.example

import com.example.data.PlaylistParsers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.net.HttpURLConnection
import java.net.URL

/**
 * The bundled source is the real free playlist, not a demo list, so the parser is pinned
 * against the real file: eleven thousand rows, its own groups, its own tvg-id and tvg-logo.
 * If the network is unavailable the test says so and skips rather than failing the build.
 */
@RunWith(RobolectricTestRunner::class)
class BundledPlaylistParseTest {

    private fun fetch(url: String): String? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 40_000
            setRequestProperty("User-Agent", "TVPlus/1.0 (Android TV)")
        }
        try {
            if (conn.responseCode != 200) return@runCatching null
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    @Test
    fun theRealFreePlaylistParsesWithItsGroupsIdsAndLogos() {
        val body = fetch("https://iptv-org.github.io/iptv/index.m3u")
        assumeTrue("no network for the live playlist fixture", body != null && body.length > 100_000)

        val channels = PlaylistParsers.parseM3u(body!!, "bundled_free")
        println("parsed ${channels.size} channels from ${body.length} bytes")

        assertTrue("expected thousands of channels, got ${channels.size}", channels.size > 5_000)

        val groups = channels.groupingBy { it.group }.eachCount()
        assertTrue("expected many groups, got ${groups.size}", groups.size > 50)
        // Undefined is a real group in that file, not a parse error, so it must survive.
        assertTrue("expected an Undefined group", groups.containsKey("Undefined"))

        val withId = channels.count { it.tvgId.isNotBlank() }
        val withLogo = channels.count { it.logoUrl.startsWith("https://") }
        println("with tvg-id=$withId with logo=$withLogo")
        assertTrue("expected most rows to carry a tvg-id", withId > channels.size * 0.8)
        assertTrue("expected most rows to carry a logo", withLogo > channels.size * 0.8)

        // A handful of real channels, by name, so this cannot pass on a hand-written stub.
        val names = channels.map { it.rawName }
        assertTrue("expected Al Jazeera in the free list", names.any { it.contains("Al Jazeera", true) })
        assertTrue("expected BBC in the free list", names.any { it.contains("BBC", true) })

        val numbered = channels.mapIndexed { i, ch -> ch.number == i + 1 }
        assertTrue("channel numbers must run from one", numbered.first())
        assertEquals("ids must be unique", channels.size, channels.map { it.id }.distinct().size)
    }
}
