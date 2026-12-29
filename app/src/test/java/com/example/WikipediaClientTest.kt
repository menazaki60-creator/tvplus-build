package com.example

import com.example.data.WikipediaClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The Wikipedia panel cannot be seen in the offline render harness, so the
 * parsing and title selection are pinned here instead.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WikipediaClientTest {

    @Test
    fun plainArticleKeepsItsLeadImage() {
        val info = WikipediaClient.parseSummary(
            """
            {"type":"standard","title":"Al Jazeera English",
             "extract":"Al Jazeera English is a Qatari international news channel.",
             "thumbnail":{"source":"https://thumb.wikimedia.org/a/330px-x.png","width":330},
             "originalimage":{"source":"https://upload.wikimedia.org/a/x.png"}}
            """.trimIndent(),
            "Al Jazeera English",
        )
        assertNotNull(info)
        assertEquals("Al Jazeera English", info!!.title)
        assertEquals("https://thumb.wikimedia.org/a/330px-x.png", info.imageUrl)
        assertTrue(info.extract.startsWith("Al Jazeera English is"))
    }

    @Test
    fun articleWithoutImageGivesNoImage() {
        val info = WikipediaClient.parseSummary(
            """{"type":"standard","title":"ABC News Live","extract":"ABC News Live is a streaming news service."}""",
            "ABC News Live",
        )
        assertNotNull(info)
        assertNull(info!!.imageUrl)
    }

    @Test
    fun disambiguationIsRejected() {
        assertNull(
            WikipediaClient.parseSummary(
                """{"type":"disambiguation","title":"France 24","extract":"France 24 may refer to:"}""",
                "France 24",
            ),
        )
    }

    @Test
    fun emptyExtractIsRejected() {
        assertNull(
            WikipediaClient.parseSummary(
                """{"type":"standard","title":"Red Bull TV","extract":""}""",
                "Red Bull TV",
            ),
        )
    }

    @Test
    fun missingPageBodyIsRejected() {
        assertNull(WikipediaClient.parseSummary("""{"type":"https://mediawiki.org/wiki/HyperSwitch/errors/not_found","title":"Not found"}""", "Nope"))
        assertNull(WikipediaClient.parseSummary("not json at all", "Nope"))
    }

    @Test
    fun nonHttpsImageIsIgnored() {
        val info = WikipediaClient.parseSummary(
            """{"type":"standard","title":"DW English","extract":"DW is Germany's international broadcaster.","thumbnail":{"source":"http://insecure/x.png"}}""",
            "DW English",
        )
        assertNotNull(info)
        assertNull(info!!.imageUrl)
    }

    @Test
    fun exactTitleWinsOverPartialMatch() {
        val body = """
            {"query":{"search":[
              {"title":"Al Jazeera"},
              {"title":"Al Jazeera English"},
              {"title":"Al Jazeera Balkans"}
            ]}}
        """.trimIndent()
        assertEquals("Al Jazeera English", WikipediaClient.pickTitle(body, "Al Jazeera English"))
    }

    @Test
    fun arabicQueryFallsBackToTheChannelArticleNotTheIsland() {
        // Searching the bare Arabic name returns the island first; only a qualified
        // version of the same name is acceptable, so the channel wins.
        val body = """
            {"query":{"search":[
              {"title":"جزيرة"},
              {"title":"الجزيرة (قناة)"}
            ]}}
        """.trimIndent()
        assertEquals("الجزيرة (قناة)", WikipediaClient.pickTitle(body, "الجزيرة"))
    }

    @Test
    fun islandArticleIsNeverTakenForTheChannel() {
        val body = """
            {"query":{"search":[
              {"title":"جزيرة"},
              {"title":"جزيرة سقطرى"}
            ]}}
        """.trimIndent()
        assertNull(WikipediaClient.pickTitle(body, "الجزيرة"))
    }

    @Test
    fun emptySearchGivesNothing() {
        assertNull(WikipediaClient.pickTitle("""{"query":{"search":[]}}""", "Tastemade"))
    }
}
