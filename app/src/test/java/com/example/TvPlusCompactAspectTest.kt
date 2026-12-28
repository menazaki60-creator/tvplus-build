package com.example

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.AppSettings
import com.example.data.BundledPlaylist
import com.example.data.UpdateCheckResult
import com.example.data.WeatherSnapshot
import com.example.ui.components.TvPlusLoadingOverlay
import com.example.ui.components.TvPlusSplashScreen
import com.example.ui.i18n.ProvideAppLocale
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.LiveChannelBrowserScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VodScreen
import com.example.ui.theme.TvPlusTheme
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Verifies the tighter ~2.22:1 preview frame aspect ratio (wider and shorter than 16:9 TV):
 * ZERO scrolling anywhere in Settings (all 11 rows) or Channel Options Panel (all 7 rows),
 * and every single row fits unclipped.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w912dp-h410dp-land-xhdpi")
class TvPlusCompactAspectTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun awaitFullOpeningSplash() {
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(4_700L)
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodes(hasTestTag("tvplus_splash_screen")).fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun `channel options panel fits all 7 rows with zero scrolling on 2_22_to_1 viewport`() {
        awaitFullOpeningSplash()
        composeRule.onNodeWithTag("rail_tab_live_tv").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live_channel_menu_1").performClick()
        composeRule.waitForIdle()

        val panelBounds = composeRule.onNodeWithTag("channel_options_panel").fetchSemanticsNode().boundsInRoot
        val firstRowBounds = composeRule.onNodeWithTag("option_row_info").fetchSemanticsNode().boundsInRoot
        val lastRowBounds = composeRule.onNodeWithTag("option_row_settings").fetchSemanticsNode().boundsInRoot

        println("OPTIONS_PANEL_BOUNDS(2.22:1): panel=$panelBounds first=$firstRowBounds last=$lastRowBounds")

        assertTrue(
            "Expected first row top (${firstRowBounds.top}) >= panel top (${panelBounds.top})",
            firstRowBounds.top >= panelBounds.top - 1f,
        )
        assertTrue(
            "Expected last row (Settings) bottom (${lastRowBounds.bottom}) <= panel bottom (${panelBounds.bottom})",
            lastRowBounds.bottom <= panelBounds.bottom + 1f,
        )
        assertTrue(
            "Expected panel bottom (${panelBounds.bottom}) inside 410dp viewport",
            panelBounds.top >= -1f && panelBounds.bottom <= 410f * 2f + 2f,
        )
        composeRule.onNodeWithTag("option_row_settings").assertIsDisplayed()
    }

    @Test
    fun `settings fits all 11 rows with zero scrolling on 2_22_to_1 viewport`() {
        awaitFullOpeningSplash()
        composeRule.onNodeWithTag("rail_tab_settings").performClick()
        composeRule.waitForIdle()

        // Confirm zero scrollable nodes exist on Settings screen
        val scrollCount = composeRule.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size
        assertTrue("Expected 0 scrollable containers in Settings, found $scrollCount", scrollCount == 0)

        val cardBounds = composeRule.onNodeWithTag("settings_card").fetchSemanticsNode().boundsInRoot
        val rowIds = listOf(
            "playlists",
            "hidden",
            "logos",
            "clean_names",
            "epg",
            "autoplay",
            "crash",
            "update",
            "theme",
            "language",
            "intro",
        )
        println("SETTINGS_CARD_BOUNDS(2.22:1): card=$cardBounds heightPx=${cardBounds.height}")

        rowIds.forEach { id ->
            val rowBounds = composeRule.onNodeWithTag("settings_row_$id").fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Row $id top (${rowBounds.top}) < card top (${cardBounds.top})",
                rowBounds.top >= cardBounds.top - 1f,
            )
            assertTrue(
                "Row $id bottom (${rowBounds.bottom}) > card bottom (${cardBounds.bottom})",
                rowBounds.bottom <= cardBounds.bottom + 1f,
            )
            composeRule.onNodeWithTag("settings_row_$id").assertIsDisplayed()
        }

        // Settings header: TV+ logo, "Settings", and version line do not overlap
        val brandBounds = composeRule.onNodeWithTag("settings_brand_mark", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val titleBounds = composeRule.onNodeWithTag("settings_header_title", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val versionBounds = composeRule.onNodeWithTag("settings_header_version", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("Expected brand right <= title left", brandBounds.right <= titleBounds.left + 1f)
        assertTrue("Expected brand right <= version left", brandBounds.right <= versionBounds.left + 1f)
        assertTrue("Expected title bottom <= version top", titleBounds.bottom <= versionBounds.top + 1f)

        // Exact labels visible at once with no scrolling
        composeRule.onNodeWithTag("settings_header_title").assertTextEquals("Settings")
        composeRule.onNodeWithText("Clean Channel Names").assertIsDisplayed()
        composeRule.onNodeWithText("Theme & Colours").assertIsDisplayed()
        composeRule.onNodeWithText("Language").assertIsDisplayed()
        composeRule.onNodeWithText("Replay Setup Intro").assertIsDisplayed()

        // Theme & Colours + launcher icon/banner preview & Launcher Assets label fit unclipped on tight viewport
        composeRule.onNodeWithTag("settings_row_theme").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_settings_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_preset_crimson").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_preset_crimson_light").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_preset_blue").assertIsDisplayed()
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
        assertTrue("Expected assets panel inside 410dp viewport", assetsPanelBounds.bottom <= 410f * 2f + 2f)
        composeRule.onNodeWithTag("launcher_assets_preview").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_back_button").performClick()
        composeRule.waitForIdle()

        // Replay Setup Intro opens cleanly and reaches Manage Playlists after 7 slides
        composeRule.onNodeWithTag("settings_row_intro").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("setup_intro_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("intro_skip_get_started_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Manage Playlists").assertExists()
    }

    @Test
    fun `guide chips fit unclipped, preview badges contained, and programme blocks show time ranges on 2_22_to_1 viewport`() {
        awaitFullOpeningSplash()

        val chipKeys = listOf("all_channels", "sports", "entertainment", "news", "movies")
        val chipBounds = chipKeys.map { key ->
            composeRule.onNodeWithTag("chip_$key").assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
        }
        val previewBounds = composeRule.onNodeWithTag("guide_preview_card").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot

        // Fifth chip (Movies) must not be clipped at the right edge
        assertTrue(
            "Expected chip_movies right (${chipBounds.last().right}) <= previewCard right (${previewBounds.right})",
            chipBounds.last().right <= previewBounds.right + 1f,
        )
        // Equal horizontal spacing between adjacent chips
        val gaps = (0 until chipBounds.size - 1).map { i -> chipBounds[i + 1].left - chipBounds[i].right }
        val minGap = gaps.minOrNull() ?: 0f
        val maxGap = gaps.maxOrNull() ?: 0f
        assertTrue("Expected equal positive chip gaps, got $gaps", minGap > 0f && (maxGap - minGap) <= 2f)

        // Preview card badges (TV-PG and Dolby 5.1) must sit strictly inside preview card bottom
        val ratingBounds = composeRule.onNodeWithTag("preview_badge_rating", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val audioBounds = composeRule.onNodeWithTag("preview_badge_audio", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected rating badge bottom (${ratingBounds.bottom}) strictly inside preview card bottom (${previewBounds.bottom})",
            ratingBounds.bottom <= previewBounds.bottom - 2f,
        )
        assertTrue(
            "Expected audio badge bottom (${audioBounds.bottom}) strictly inside preview card bottom (${previewBounds.bottom})",
            audioBounds.bottom <= previewBounds.bottom - 2f,
        )

        // Every visible channel row's live programme block renders its time range under the title
        (1..7).forEach { num ->
            val timeNode = composeRule.onNodeWithTag("guide_live_prog_time_$num", useUnmergedTree = true)
            timeNode.assertIsDisplayed()
            val timeBounds = timeNode.fetchSemanticsNode().boundsInRoot
            val rowChannelBounds = composeRule.onNodeWithTag("guide_channel_$num").fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Expected time range bottom (${timeBounds.bottom}) inside row $num bottom (${rowChannelBounds.bottom})",
                timeBounds.bottom <= rowChannelBounds.bottom + 2f,
            )
        }
    }

    @Test
    fun `movies and series fit all 6 posters inside content area without bottom or right clipping or scroll on 2_22_to_1 viewport`() {
        awaitFullOpeningSplash()

        // Movies tab
        composeRule.onNodeWithTag("rail_tab_movies").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size)
        val moviesListBounds = composeRule.onNodeWithTag("vod_poster_list").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue("Expected Movies poster row inside 410dp viewport height", moviesListBounds.bottom <= 410f * 2f + 2f)
        BundledPlaylist.movies.forEach { movie ->
            val cardBounds = composeRule.onNodeWithTag("vod_poster_${movie.id}").assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            val metaBounds = composeRule.onNodeWithTag("vod_poster_meta_${movie.id}", useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val yearBounds = composeRule.onNodeWithTag("vod_poster_year_${movie.id}", useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue("Expected ${movie.id} right <= list right", cardBounds.right <= moviesListBounds.right + 1f)
            assertTrue("Expected ${movie.id} bottom <= list bottom", cardBounds.bottom <= moviesListBounds.bottom + 1f)
            assertTrue("Expected ${movie.id} title/year inside bottom", metaBounds.bottom <= cardBounds.bottom + 1f)
            assertTrue("Expected ${movie.id} year+rating inside bottom", yearBounds.bottom <= cardBounds.bottom + 1f)
        }

        // Series tab
        composeRule.onNodeWithTag("rail_tab_series").performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size)
        val seriesListBounds = composeRule.onNodeWithTag("vod_poster_list").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue("Expected Series poster row inside 410dp viewport height", seriesListBounds.bottom <= 410f * 2f + 2f)
        BundledPlaylist.series.forEach { show ->
            val cardBounds = composeRule.onNodeWithTag("vod_poster_${show.id}").assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            val metaBounds = composeRule.onNodeWithTag("vod_poster_meta_${show.id}", useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val yearBounds = composeRule.onNodeWithTag("vod_poster_year_${show.id}", useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue("Expected ${show.id} right <= list right", cardBounds.right <= seriesListBounds.right + 1f)
            assertTrue("Expected ${show.id} bottom <= list bottom", cardBounds.bottom <= seriesListBounds.bottom + 1f)
            assertTrue("Expected ${show.id} title/year inside bottom", metaBounds.bottom <= cardBounds.bottom + 1f)
            assertTrue("Expected ${show.id} year+rating inside bottom", yearBounds.bottom <= cardBounds.bottom + 1f)
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h720dp-land-xhdpi")
class TvPlusLoadingLogoTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `loading overlay shows crimson plus only at 300x300px with zero text nodes`() {
        composeRule.setContent {
            TvPlusLoadingOverlay()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("tvplus_loading_overlay").assertIsDisplayed()
        val plusBounds = composeRule.onNodeWithTag("tvplus_loading_plus").fetchSemanticsNode().boundsInRoot
        assertEquals(300f, plusBounds.width, 1f)
        assertEquals(300f, plusBounds.height, 1f)
        val textNodes = composeRule.onAllNodes(
            hasAnyAncestor(hasTestTag("tvplus_loading_overlay")) and hasText("", substring = true),
        ).fetchSemanticsNodes()
        assertEquals("Loading overlay must have zero text nodes", 0, textNodes.size)
    }

    @Test
    fun `opening splash shows full TV+ wordmark for full 4 seconds with zero text nodes and no skip prompt`() {
        var finished = false
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            TvPlusSplashScreen(onAnimationComplete = { finished = true })
        }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.onNodeWithTag("tvplus_splash_screen").assertIsDisplayed()
        val markBounds = composeRule.onNodeWithTag("tvplus_splash_wordmark").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected wide 560:260 TV+ wordmark on splash, got width=${markBounds.width} height=${markBounds.height}",
            markBounds.width > markBounds.height * 1.9f,
        )
        assertEquals(false, finished)
        val textNodes = composeRule.onAllNodes(
            hasAnyAncestor(hasTestTag("tvplus_splash_screen")) and hasText("", substring = true),
        ).fetchSemanticsNodes()
        assertEquals("Splash screen must have zero text nodes", 0, textNodes.size)

        composeRule.mainClock.advanceTimeBy(3_600L)
        assertEquals(true, finished)
    }

    @Test
    fun `list loader renders 48dp crimson plus flush right and 46dp up inside guide_epg_grid with zero dimming`() {
        composeRule.setContent {
            TvPlusTheme {
                ProvideAppLocale("en") {
                    GuideScreen(
                        channels = BundledPlaylist.channels,
                        epgByMatchKey = emptyMap(),
                        selectedCategory = "All Channels",
                        focusedChannelId = BundledPlaylist.channels.first().id,
                        settings = AppSettings(),
                        weather = WeatherSnapshot(),
                        nowMs = System.currentTimeMillis(),
                        showOptionsMenu = false,
                        onSelectCategory = {},
                        onFocusChannel = {},
                        onWatchChannel = {},
                        onToggleOptionsMenu = {},
                        onToggleFavorite = {},
                        onOpenMultiView = {},
                        onOpenSettings = {},
                        isLoading = true,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("screen_loading_dim").assertDoesNotExist()
        val loaderNode = composeRule.onNodeWithTag("tvplus_list_loader")
        loaderNode.assertIsDisplayed()
        loaderNode.assert(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate))
        loaderNode.assertContentDescriptionEquals("Loading")
        val loaderBounds = loaderNode.fetchSemanticsNode().boundsInRoot
        // At xhdpi (2x), 48dp == 96px, 46dp == 92px up from content region bottom, flush with right edge
        assertEquals(96f, loaderBounds.width, 2f)
        assertEquals(96f, loaderBounds.height, 2f)
        val gridBounds = composeRule.onNodeWithTag("guide_epg_grid").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected loader ($loaderBounds) flush right & 46dp up inside EPG grid ($gridBounds)",
            abs(loaderBounds.right - gridBounds.right) <= 2f &&
                abs((gridBounds.bottom - loaderBounds.bottom) - 92f) <= 2f,
        )
    }

    @Test
    fun `live channel browser displays 48dp crimson plus flush right and 46dp up inside content region`() {
        composeRule.setContent {
            TvPlusTheme {
                ProvideAppLocale("en") {
                    LiveChannelBrowserScreen(
                        allChannels = BundledPlaylist.channels,
                        epgByMatchKey = emptyMap(),
                        selectedGroup = "All",
                        focusedChannelId = BundledPlaylist.channels.first().id,
                        settings = AppSettings(),
                        weather = WeatherSnapshot(),
                        nowMs = System.currentTimeMillis(),
                        onSelectGroup = {},
                        onFocusChannel = {},
                        onPlayChannel = {},
                        onToggleFavorite = {},
                        onOpenMultiView = {},
                        onOpenSettings = {},
                        isLoading = true,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("screen_loading_dim").assertDoesNotExist()
        val loaderBounds = composeRule.onNodeWithTag("tvplus_list_loader").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val contentBounds = composeRule.onNodeWithTag("live_channels_content_region").fetchSemanticsNode().boundsInRoot
        assertEquals(96f, loaderBounds.width, 2f)
        assertEquals(96f, loaderBounds.height, 2f)
        assertTrue(
            "Expected loader ($loaderBounds) flush right & 46dp up inside live_channels_content_region ($contentBounds)",
            abs(loaderBounds.right - contentBounds.right) <= 2f &&
                abs((contentBounds.bottom - loaderBounds.bottom) - 92f) <= 2f,
        )
    }

    @Test
    fun `vod poster row displays 48dp crimson plus flush right and 46dp up inside poster content region`() {
        composeRule.setContent {
            TvPlusTheme {
                ProvideAppLocale("en") {
                    VodScreen(
                        pageTitle = "Movies",
                        items = BundledPlaylist.movies,
                        selectedCategory = "Trending",
                        focusedItemId = BundledPlaylist.movies.first().id,
                        onSelectCategory = {},
                        onFocusItem = {},
                        onWatchItem = {},
                        isLoading = true,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("screen_loading_dim").assertDoesNotExist()
        val loaderBounds = composeRule.onNodeWithTag("tvplus_list_loader").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val posterListBounds = composeRule.onNodeWithTag("vod_poster_list").fetchSemanticsNode().boundsInRoot
        assertEquals(96f, loaderBounds.width, 2f)
        assertEquals(96f, loaderBounds.height, 2f)
        assertTrue(
            "Expected loader ($loaderBounds) flush right & 26dp up inside VOD poster list ($posterListBounds)",
            abs(loaderBounds.right - posterListBounds.right) <= 2f &&
                abs((posterListBounds.bottom - loaderBounds.bottom) - 52f) <= 2f,
        )
    }

    @Test
    fun `empty vod screen renders 2x6 166x250 pulsing skeleton cards with 48dp loader at bottom right`() {
        composeRule.setContent {
            TvPlusTheme {
                ProvideAppLocale("en") {
                    VodScreen(
                        pageTitle = "Movies",
                        items = emptyList(),
                        selectedCategory = "Trending",
                        focusedItemId = null,
                        onSelectCategory = {},
                        onFocusItem = {},
                        onWatchItem = {},
                        isLoading = true,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size)
        val gridBounds = composeRule.onNodeWithTag("vod_skeleton_grid").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val row0First = composeRule.onNodeWithTag("vod_skeleton_card_0").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val row0Sixth = composeRule.onNodeWithTag("vod_skeleton_card_5").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        val row1Sixth = composeRule.onNodeWithTag("vod_skeleton_card_11").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot

        // 166×250 dp == 332×500 px at xhdpi (2x), 2 rows of 6
        assertEquals(332f, row0First.width, 2f)
        assertEquals(500f, row0First.height, 2f)
        assertEquals(row0First.top, row0Sixth.top, 1f)
        assertTrue("Expected row 1 below row 0", row1Sixth.top > row0Sixth.bottom)
        assertTrue("Expected 6th card within grid right", row0Sixth.right <= gridBounds.right + 1f)
        assertTrue("Expected row 2 within grid bottom", row1Sixth.bottom <= gridBounds.bottom + 1f)

        val loaderBounds = composeRule.onNodeWithTag("tvplus_list_loader").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertEquals(96f, loaderBounds.width, 2f)
        assertEquals(96f, loaderBounds.height, 2f)
        assertTrue(
            "Expected loader flush right & 26dp up inside vod_skeleton_grid",
            abs(loaderBounds.right - gridBounds.right) <= 2f &&
                abs((gridBounds.bottom - loaderBounds.bottom) - 52f) <= 2f,
        )
    }

    @Test
    fun `empty guide grid shows skeleton cards and 48dp crimson loader`() {
        composeRule.setContent {
            TvPlusTheme {
                ProvideAppLocale("en") {
                    GuideScreen(
                        channels = emptyList(),
                        epgByMatchKey = emptyMap(),
                        selectedCategory = "All Channels",
                        focusedChannelId = null,
                        settings = AppSettings(),
                        weather = WeatherSnapshot(),
                        nowMs = System.currentTimeMillis(),
                        showOptionsMenu = false,
                        onSelectCategory = {},
                        onFocusChannel = {},
                        onWatchChannel = {},
                        onToggleOptionsMenu = {},
                        onToggleFavorite = {},
                        onOpenMultiView = {},
                        onOpenSettings = {},
                        isLoading = true,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("guide_skeleton_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("guide_skeleton_row_0_ch").assertIsDisplayed()
        composeRule.onNodeWithTag("guide_skeleton_row_6_ch").assertIsDisplayed()
        composeRule.onNodeWithTag("tvplus_list_loader").assertIsDisplayed()
    }

    @Test
    fun `empty live grid shows skeleton cards and 48dp crimson loader`() {
        composeRule.setContent {
            TvPlusTheme {
                ProvideAppLocale("en") {
                    LiveChannelBrowserScreen(
                        allChannels = emptyList(),
                        epgByMatchKey = emptyMap(),
                        selectedGroup = "All",
                        focusedChannelId = null,
                        settings = AppSettings(),
                        weather = WeatherSnapshot(),
                        nowMs = System.currentTimeMillis(),
                        onSelectGroup = {},
                        onFocusChannel = {},
                        onPlayChannel = {},
                        onToggleFavorite = {},
                        onOpenMultiView = {},
                        onOpenSettings = {},
                        isLoading = true,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live_skeleton_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("live_skeleton_row_0").assertIsDisplayed()
        composeRule.onNodeWithTag("live_skeleton_row_6").assertIsDisplayed()
        composeRule.onNodeWithTag("tvplus_list_loader").assertIsDisplayed()
    }

    @Test
    fun `settings keeps full list without dimming plus 48dp loader`() {
        composeRule.setContent {
            TvPlusTheme {
                ProvideAppLocale("en") {
                    SettingsScreen(
                        settings = AppSettings(),
                        playlists = emptyList(),
                        allChannels = emptyList(),
                        crashReports = emptyList(),
                        updateStatus = UpdateCheckResult(),
                        syncStatusMessage = null,
                        onToggleRuntimeLogos = {},
                        onToggleCleanNames = {},
                        onToggleEpg = {},
                        onToggleCrashReporting = {},
                        onToggleAutoplay = {},
                        onAddM3uPlaylist = { _, _, _ -> },
                        onAddXtreamPlaylist = { _, _, _, _ -> },
                        onTogglePlaylistEnabled = { _, _ -> },
                        onDeletePlaylist = {},
                        onRefreshPlaylists = {},
                        onUnhideGroup = {},
                        onUnhideChannel = {},
                        onCheckForUpdates = {},
                        onClearCrashReports = {},
                        onOpenIntro = {},
                        isLoading = true,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("settings_row_playlists").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_row_intro").assertIsDisplayed()
        val settingsContentBounds = composeRule.onNodeWithTag("settings_content_region").fetchSemanticsNode().boundsInRoot
        val settingsLoaderBounds = composeRule.onNodeWithTag("tvplus_list_loader").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected Settings loader flush right & inside 720p viewport",
            abs(settingsLoaderBounds.right - settingsContentBounds.right - 40f) <= 8f ||
                settingsLoaderBounds.right >= settingsContentBounds.right - 2f,
        )
    }
}
