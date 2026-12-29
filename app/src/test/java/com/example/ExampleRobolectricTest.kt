package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.compose.ui.graphics.Color
import com.example.data.BundledPlaylist
import com.example.data.NameCleaner
import com.example.data.ThemeConfig
import com.example.data.ThemePresets
import com.example.data.TvRepository
import com.example.ui.components.TvMarkDarkInk
import com.example.ui.components.TvMarkWhite
import com.example.ui.components.inAppMarkLetterColor
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvIsLightTheme
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvThemeController
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land-xhdpi")
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun awaitFullOpeningSplash() {
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(4_500L)
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodes(hasTestTag("tvplus_splash_screen")).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun `name cleaner strips quality tags prefixes brackets and trailing ids`() {
        assertEquals("Al Jazeera English", NameCleaner.displayName("QA: [VIP] Al Jazeera English FHD 1080p H265 #42", true))
        assertEquals("ABC News Live", NameCleaner.displayName("US | ABC News Live 4K UHD HEVC - 004", true))
        assertEquals("DW English", NameCleaner.displayName("DE - DW English (Backup) 4021", true))
        assertEquals("Classic Movies Channel", NameCleaner.displayName("UK: Classic Movies Channel SD 01", true))
        assertEquals("Red Bull TV", NameCleaner.displayName("AT | Red Bull TV HD", true))
        assertEquals("France 24 English", NameCleaner.displayName("FR - France 24 English 1080p", true))
        assertEquals("QA: Al Jazeera English HD", NameCleaner.displayName("QA: Al Jazeera English HD", false))
    }

    @Test
    fun `verify live browser, overlay, options panel, theme, launcher previews, languages RTL, 11-row no-scroll settings, and 7-slide intro`() {
        awaitFullOpeningSplash()

        // Crimson Dark is the default theme on fresh launch
        assertEquals(ThemePresets.CRIMSON_DARK.accentArgb, TvThemeController.current.config.accentArgb)
        assertEquals(ThemePresets.CRIMSON_DARK.panelArgb, TvThemeController.current.config.panelArgb)

        // All 5 rail items + profile/search visible on the LEFT (default English LTR)
        val initialRailBounds = composeRule.onNodeWithTag("rail_tab_settings").fetchSemanticsNode().boundsInRoot
        assertTrue("Expected rail on LEFT in default English LTR, got $initialRailBounds", initialRailBounds.left < 200f)
        composeRule.onNodeWithTag("rail_profile_button").assertIsDisplayed()
        composeRule.onNodeWithTag("rail_search_button").assertIsDisplayed()
        composeRule.onNodeWithTag("rail_tab_live_tv").assertIsDisplayed()
        composeRule.onNodeWithTag("rail_tab_guide").assertIsDisplayed()
        composeRule.onNodeWithTag("rail_tab_movies").assertIsDisplayed()
        composeRule.onNodeWithTag("rail_tab_series").assertIsDisplayed()
        composeRule.onNodeWithTag("rail_tab_settings").assertIsDisplayed()

        // Guide: 5 exact filter chips (no 3-dot overflow, equal gaps, unclipped right edge), Preview card badges contained, 7 rows + time ranges
        val guideChipKeys = listOf("all_channels", "sports", "entertainment", "news", "movies")
        val chipBounds = guideChipKeys.map { key ->
            composeRule.onNodeWithTag("chip_$key").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        }
        composeRule.onNodeWithTag("guide_options_button").assertDoesNotExist()
        val previewBounds = composeRule.onNodeWithTag("guide_preview_card").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected chip_movies right (${chipBounds.last().right}) <= previewCard right (${previewBounds.right})",
            chipBounds.last().right <= previewBounds.right + 1f,
        )
        val gaps = (0 until chipBounds.size - 1).map { i -> chipBounds[i + 1].left - chipBounds[i].right }
        assertTrue(
            "Expected equal positive chip gaps on 720p, got $gaps",
            gaps.min() > 0f && (gaps.max() - gaps.min()) <= 2f,
        )
        val ratingBounds = composeRule.onNodeWithTag("preview_badge_rating", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val audioBounds = composeRule.onNodeWithTag("preview_badge_audio", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected TV-PG badge bottom (${ratingBounds.bottom}) <= preview bottom (${previewBounds.bottom})",
            ratingBounds.bottom <= previewBounds.bottom - 2f,
        )
        assertTrue(
            "Expected Dolby 5.1 badge bottom (${audioBounds.bottom}) <= preview bottom (${previewBounds.bottom})",
            audioBounds.bottom <= previewBounds.bottom - 2f,
        )

        composeRule.onNodeWithTag("guide_now_line").assertIsDisplayed()
        (1..7).forEach { num ->
            composeRule.onNodeWithTag("guide_channel_$num").assertIsDisplayed()
            composeRule.onNodeWithTag("guide_live_prog_time_$num", useUnmergedTree = true).assertIsDisplayed()
        }

        // Live TV opens group + channel browser FIRST
        composeRule.onNodeWithTag("rail_tab_live_tv").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live_groups_header").assertIsDisplayed()
        composeRule.onNodeWithTag("live_groups_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("live_group_all").assertIsDisplayed()
        composeRule.onNodeWithTag("live_channels_list_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("live_channel_row_1").assertIsDisplayed()
        composeRule.onNodeWithText("All • 10 channels").assertIsDisplayed()
        assertEquals(10, BundledPlaylist.channels.size)
        val liveChannelsList = composeRule.onNode(
            hasScrollAction() and hasAnyAncestor(hasTestTag("live_channels_content_region")),
        )
        listOf(
            "Al Jazeera English",
            "ABC News Live",
            "DW English",
            "France 24 English",
            "Red Bull TV",
            "beIN SPORTS XTRA",
            "PBS Kids",
            "Tastemade",
            "Arirang TV",
            "Classic Movies Channel",
        ).forEachIndexed { idx, channelName ->
            liveChannelsList.performScrollToNode(hasTestTag("live_channel_row_${idx + 1}"))
            composeRule.onNodeWithTag("live_channel_row_${idx + 1}").assertIsDisplayed()
            composeRule.onNodeWithText(channelName).assertIsDisplayed()
        }
        liveChannelsList.performScrollToNode(hasTestTag("live_channel_row_1"))

        // Verify GROUPS header sits strictly ABOVE the All row with zero overlap
        val headerBounds = composeRule.onNodeWithTag("live_groups_header").fetchSemanticsNode().boundsInRoot
        val allRowBounds = composeRule.onNodeWithTag("live_group_all").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected GROUPS header (${headerBounds.bottom}) strictly above All row (${allRowBounds.top})",
            headerBounds.bottom <= allRowBounds.top,
        )

        // Open 7-row Channel Options Panel from channel menu button (no scrolling)
        composeRule.onNodeWithTag("live_channel_menu_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(
            hasTestTag("channel_options_panel") and hasScrollAction(),
        ).assertDoesNotExist()
        composeRule.onNode(
            hasAnyAncestor(hasTestTag("channel_options_panel")) and hasScrollAction(),
        ).assertDoesNotExist()
        composeRule.onNodeWithTag("channel_options_panel").assertIsDisplayed()
        listOf("info", "favorite", "record", "multiview", "mute", "restart", "settings").forEach { id ->
            composeRule.onNodeWithTag("option_row_$id").assertIsDisplayed()
        }
        composeRule.onNodeWithTag("option_pill_favorite", useUnmergedTree = true).assertIsDisplayed()

        // Launch Multi-View from Options Panel
        composeRule.onNodeWithTag("option_row_multiview").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("multiview_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("multiview_tile_0").assertIsDisplayed()
        composeRule.onNodeWithTag("multiview_tile_3").assertIsDisplayed()
        composeRule.onNodeWithTag("multiview_dot_0", useUnmergedTree = true).assertIsDisplayed()

        // Back button returns to channel list, then tune channel 1 to verify fullscreen overlay & zap banner
        composeRule.onNodeWithTag("player_back_to_channels_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live_channel_row_1").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live_video_surface").assertIsDisplayed()
        composeRule.onNodeWithTag("channel_change_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Inside Story").assertIsDisplayed()
        composeRule.onNodeWithText("1080p 50fps", useUnmergedTree = true).assertIsDisplayed()

        // Tapping video surface opens translucent two-column overlay over still-playing video
        composeRule.onNodeWithTag("live_video_surface").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fullscreen_live_overlay").assertIsDisplayed()
        composeRule.onNodeWithTag("overlay_groups_column").assertIsDisplayed()
        composeRule.onNodeWithTag("overlay_channels_column").assertIsDisplayed()

        // Movies & Series 2x6 poster grids fit all 12 posters without bottom/right clipping or scroll
        composeRule.onNodeWithTag("rail_tab_movies").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size)
        val moviesRowBounds = composeRule.onNodeWithTag("vod_poster_list").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        BundledPlaylist.movies.forEach { movie ->
            val card = composeRule.onNodeWithTag("vod_poster_${movie.id}").assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            val meta = composeRule.onNodeWithTag("vod_poster_meta_${movie.id}", useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val year = composeRule.onNodeWithTag("vod_poster_year_${movie.id}", useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue("Expected ${movie.id} right <= list right", card.right <= moviesRowBounds.right + 1f)
            assertTrue("Expected ${movie.id} bottom <= list bottom", card.bottom <= moviesRowBounds.bottom + 1f)
            assertTrue("Expected ${movie.id} meta bottom <= card bottom", meta.bottom <= card.bottom + 1f)
            assertTrue("Expected ${movie.id} year+rating bottom <= card bottom", year.bottom <= card.bottom + 1f)
        }

        composeRule.onNodeWithTag("rail_tab_series").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size)
        val seriesRowBounds = composeRule.onNodeWithTag("vod_poster_list").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        BundledPlaylist.series.forEach { show ->
            val card = composeRule.onNodeWithTag("vod_poster_${show.id}").assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            val meta = composeRule.onNodeWithTag("vod_poster_meta_${show.id}", useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val year = composeRule.onNodeWithTag("vod_poster_year_${show.id}", useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue("Expected ${show.id} right <= list right", card.right <= seriesRowBounds.right + 1f)
            assertTrue("Expected ${show.id} bottom <= list bottom", card.bottom <= seriesRowBounds.bottom + 1f)
            assertTrue("Expected ${show.id} meta bottom <= card bottom", meta.bottom <= card.bottom + 1f)
            assertTrue("Expected ${show.id} year+rating bottom <= card bottom", year.bottom <= card.bottom + 1f)
        }

        // Settings fits ALL 11 rows with ZERO scrolling, with TV+ vector mark
        composeRule.onNodeWithTag("rail_tab_settings").performClick()
        composeRule.waitForIdle()
        val brandBounds = composeRule.onNodeWithTag("settings_brand_mark", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val titleBounds = composeRule.onNodeWithTag("settings_header_title", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val versionBounds = composeRule.onNodeWithTag("settings_header_version", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected TV+ mark right (${brandBounds.right}) <= Settings title left (${titleBounds.left})",
            brandBounds.right <= titleBounds.left + 1f,
        )
        assertTrue(
            "Expected TV+ mark right (${brandBounds.right}) <= version left (${versionBounds.left})",
            brandBounds.right <= versionBounds.left + 1f,
        )
        assertTrue(
            "Expected Settings title bottom (${titleBounds.bottom}) <= version top (${versionBounds.top})",
            titleBounds.right <= versionBounds.left + 1f,
        )
        assertEquals(0, composeRule.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size)
        listOf(
            "page_playlists",
            "page_playback",
            "page_appearance",
            "page_parental",
            "page_updates",
            "page_about",
        ).forEach { id ->
            composeRule.onNodeWithTag("settings_row_$id").assertIsDisplayed()
        }
        composeRule.onNodeWithTag("settings_header_title").assertTextEquals("Settings")
        composeRule.onNodeWithText("Playback").assertIsDisplayed()
        composeRule.onNodeWithText("Appearance").assertIsDisplayed()

        // Language switching: Arabic -> RTL (rail moves to RIGHT edge, header is Arabic)
        try {
            composeRule.onNodeWithTag("settings_row_page_appearance").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_row_language").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("language_picker_dialog").assertIsDisplayed()
            composeRule.onNodeWithTag("language_option_ar").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_header_title").assertTextEquals("الإعدادات")
            val arRailBounds = composeRule.onNodeWithTag("rail_tab_settings").fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Expected rail mirrored to RIGHT in Arabic RTL (width=2560px), got $arRailBounds",
                arRailBounds.left > 1800f,
            )

            // Language switching: French -> LTR ("Réglages")
            composeRule.onNodeWithTag("settings_row_language").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("language_option_fr").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_header_title").assertTextEquals("Réglages")
            val frRailBounds = composeRule.onNodeWithTag("rail_tab_settings").fetchSemanticsNode().boundsInRoot
            assertTrue("Expected rail back on LEFT in French LTR, got $frRailBounds", frRailBounds.left < 200f)

            // Language switching: Spanish -> LTR ("Ajustes")
            composeRule.onNodeWithTag("settings_row_language").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("language_option_es").performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("settings_header_title").assertTextEquals("Ajustes")
            val esRailBounds = composeRule.onNodeWithTag("rail_tab_settings").fetchSemanticsNode().boundsInRoot
            assertTrue("Expected rail on LEFT in Spanish LTR, got $esRailBounds", esRailBounds.left < 200f)
        } finally {
            // Always restore English default so persisted DataStore never leaks into sibling tests
            if (composeRule.onAllNodes(hasTestTag("settings_row_language")).fetchSemanticsNodes().isNotEmpty()) {
                composeRule.onNodeWithTag("settings_row_language").performClick()
                composeRule.waitForIdle()
                composeRule.onNodeWithTag("language_option_en").performClick()
                composeRule.waitForIdle()
            }
        }
        composeRule.onNodeWithTag("settings_header_title").assertTextEquals("Settings")

        // Open Theme & Colours screen: 3 presets (Crimson Dark, Crimson Light, Blue), Blue accent swatch, Launcher Assets unclipped
        composeRule.onNodeWithTag("settings_row_theme").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_settings_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_preset_crimson").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_preset_crimson_light").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_preset_blue").assertIsDisplayed()
        composeRule.onNodeWithTag("swatch_accent_1").assertIsDisplayed()

        composeRule.onNodeWithTag("theme_preset_crimson_light").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) { TvIsLightTheme }
        assertEquals(ThemePresets.CRIMSON_LIGHT.accentArgb, TvThemeController.current.config.accentArgb)
        assertEquals(ThemePresets.CRIMSON_LIGHT.panelArgb, TvThemeController.current.config.panelArgb)
        assertTrue("Expected Crimson Light active", TvIsLightTheme)
        assertEquals(Color(0xFF0F172A), TvTextPrimary)
        assertEquals(TvMarkDarkInk, inAppMarkLetterColor())

        composeRule.onNodeWithTag("theme_preset_blue").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            !TvIsLightTheme && TvCyan == Color(ThemePresets.BLUE.accentArgb.toInt())
        }
        assertEquals(ThemePresets.BLUE.accentArgb, TvThemeController.current.config.accentArgb)
        assertEquals(ThemePresets.BLUE.panelArgb, TvThemeController.current.config.panelArgb)
        assertTrue("Expected Blue preset to be dark theme", !TvIsLightTheme)
        assertEquals(TvMarkWhite, inAppMarkLetterColor())
        assertEquals(Color(ThemePresets.BLUE.accentArgb.toInt()), TvCyan)

        composeRule.onNodeWithTag("theme_preset_crimson_light").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            TvIsLightTheme && TvCyan == Color(ThemePresets.CRIMSON_LIGHT.accentArgb.toInt())
        }
        composeRule.onNodeWithTag("swatch_accent_1").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) { TvCyan == Color(0xFF3B82F6) }
        assertEquals(Color(0xFF3B82F6), TvCyan)
        assertEquals(TvMarkDarkInk, inAppMarkLetterColor())

        val sliderRowBounds = composeRule.onNodeWithTag("theme_transparency_row").fetchSemanticsNode().boundsInRoot
        val assetsPanelBounds = composeRule.onNodeWithTag("theme_assets_panel").fetchSemanticsNode().boundsInRoot
        val assetsLabelBounds = composeRule.onNodeWithTag("theme_assets_label", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected slider row bottom (${sliderRowBounds.bottom}) <= assets panel top (${assetsPanelBounds.top})",
            sliderRowBounds.bottom <= assetsPanelBounds.top + 1f,
        )
        assertTrue(
            "Expected Launcher Assets label (${assetsLabelBounds}) inside panel (${assetsPanelBounds})",
            assetsLabelBounds.top >= assetsPanelBounds.top - 1f &&
                assetsLabelBounds.bottom <= assetsPanelBounds.bottom + 1f,
        )

        composeRule.onNodeWithTag("theme_preset_crimson").performClick()
        composeRule.waitUntil(timeoutMillis = 3_000L) {
            !TvIsLightTheme && TvCyan == Color(ThemePresets.CRIMSON_DARK.accentArgb.toInt())
        }
        assertEquals(ThemePresets.CRIMSON_DARK.accentArgb, TvThemeController.current.config.accentArgb)
        assertEquals(TvMarkWhite, inAppMarkLetterColor())
        assertTrue("Expected Crimson Dark restored", !TvIsLightTheme)
        composeRule.onNodeWithTag("theme_transparency_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("launcher_assets_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_launcher_icon_square").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_launcher_icon_round").assertIsDisplayed()
        composeRule.onNodeWithTag("preview_tv_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_back_button").performClick()
        composeRule.waitForIdle()

        // Replay Setup Intro -> step through all 7 slides -> verify zero bleed-through & multi-view thumbnails
        composeRule.onNodeWithTag("settings_row_page_back").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_row_page_about").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_row_intro").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("setup_intro_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("intro_slide_0").assertIsDisplayed()
        composeRule.onNodeWithTag("intro_brand_mark").assertIsDisplayed()
        composeRule.onNodeWithTag("intro_progress_dots").assertIsDisplayed()
        repeat(6) { step ->
            composeRule.onNodeWithTag("intro_next_button").performClick()
            composeRule.waitForIdle()
            if (step == 0) {
                composeRule.onNodeWithTag("intro_slide_0").assertDoesNotExist()
                composeRule.onNodeWithTag("intro_slide_1").assertIsDisplayed()
                composeRule.onAllNodes(hasText("TV+")).fetchSemanticsNodes().let {
                    assertEquals("Expected zero leftover slide-0 TV+ text on slide 1", 0, it.size)
                }
            }
            if (step == 3) {
                composeRule.onNodeWithTag("intro_slide_4").assertIsDisplayed()
                (0..3).forEach { cell ->
                    composeRule.onNodeWithTag("intro_mv_cell_$cell").assertIsDisplayed()
                }
            }
            if (step == 4) {
                composeRule.onNodeWithTag("intro_slide_5").assertIsDisplayed()
                composeRule.onNodeWithText("RAW PROVIDER LIST").assertIsDisplayed()
                composeRule.onNodeWithText("CLEANED BY TV+").assertIsDisplayed()
            }
        }
        composeRule.onNodeWithTag("intro_slide_6").assertIsDisplayed()
        composeRule.onNodeWithTag("intro_get_started_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Manage Playlists").assertExists()
    }

    @Test
    fun `legacy saved blue theme is rejected and Crimson Light persists only when explicitly selected`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = TvRepository(context)
        val legacyBlue = ThemeConfig(
            presetId = "default_blue",
            accentArgb = 0xFF38BDF8L,
            secondaryAccentArgb = 0xFF6366F1L,
            backgroundArgb = 0xFF0F172AL,
            panelArgb = 0xFF141E30L,
            panelAlpha = 0.90f,
            focusGlowArgb = 0xFF38BDF8L,
        )
        try {
            // Even if legacy preference or explicit flag holds "default_blue", fallback is ALWAYS Crimson Dark
            repo.seedLegacyThemeWithoutExplicitFlag(legacyBlue)
            assertEquals(ThemePresets.CRIMSON_DARK.presetId, repo.settingsFlow.first().theme.presetId)

            repo.saveExplicitTheme(legacyBlue)
            assertEquals(ThemePresets.CRIMSON_DARK.presetId, repo.settingsFlow.first().theme.presetId)

            // User explicitly picks Blue preset in Theme & Colours
            repo.saveExplicitTheme(ThemePresets.BLUE)
            val explicitBlue = repo.settingsFlow.first().theme
            assertEquals(ThemePresets.BLUE.presetId, explicitBlue.presetId)
            assertEquals(ThemePresets.BLUE.accentArgb, explicitBlue.accentArgb)

            // User explicitly picks Crimson Light in Theme & Colours
            repo.saveExplicitTheme(ThemePresets.CRIMSON_LIGHT)
            val explicitLight = repo.settingsFlow.first().theme
            assertEquals(ThemePresets.CRIMSON_LIGHT.presetId, explicitLight.presetId)
            assertEquals(ThemePresets.CRIMSON_LIGHT.panelArgb, explicitLight.panelArgb)

            // Unrelated setting save preserves explicit Crimson Light
            repo.saveSettings { it.copy(autoplayNext = false) }
            assertEquals(ThemePresets.CRIMSON_LIGHT.presetId, repo.settingsFlow.first().theme.presetId)

            // Cleared preferences revert to Crimson Dark default
            repo.clearThemePreferences()
            assertEquals(ThemePresets.CRIMSON_DARK.presetId, repo.settingsFlow.first().theme.presetId)
        } finally {
            repo.clearThemePreferences()
        }
    }
}
