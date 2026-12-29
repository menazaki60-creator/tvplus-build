package com.example

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.unit.dp
import com.example.data.Channel
import com.example.data.LogoLibrary
import com.example.ui.components.ChannelLogoBadge
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A badge drawn before the logo library arrives must pick the logo up when the library lands.
 * On a cold start every row is in that state, which is how one channel ended up on initials
 * while its neighbours showed logos.
 */
@RunWith(RobolectricTestRunner::class)
class LogoLibraryRecomposeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val channel = Channel(
        id = "c1",
        number = 1,
        rawName = "ABC News Live",
        group = "News",
        streamUrl = "https://stream.example/abc",
        logoUrl = "",
    )

    @Test
    fun aBadgeAlreadyOnScreenPicksUpTheLibraryWhenItArrives() {
        LogoLibrary.installForTest(emptyMap())

        composeRule.setContent {
            ChannelLogoBadge(channel = channel, useRuntimeLogoLibrary = true, modifier = Modifier.size(44.dp, 26.dp))
        }
        // Nothing to resolve yet: no image node, the badge is the monogram.
        assertEquals(
            0,
            composeRule.onAllNodesWithContentDescription("ABC News Live logo").fetchSemanticsNodes().size,
        )

        // The library arrives after the badge was drawn.
        composeRule.runOnIdle {
            LogoLibrary.installForTest(mapOf("abcnewslive" to "https://upload.wikimedia.org/abc.png"))
        }
        composeRule.waitForIdle()

        assertEquals(
            1,
            composeRule.onAllNodesWithContentDescription("ABC News Live logo").fetchSemanticsNodes().size,
        )
    }
}
