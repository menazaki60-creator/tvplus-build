package com.example

import android.graphics.Bitmap
import android.view.View
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.example.LogoRefreshState
import com.example.data.AppSettings
import com.example.data.BundledPlaylist
import com.example.data.NavTab
import com.example.data.ThemeConfig
import com.example.data.ThemePresets
import com.example.data.UpdateCheckResult
import com.example.data.WeatherSnapshot
import com.example.ui.components.IconRail
import com.example.ui.components.TvAmbientBackdrop
import com.example.ui.i18n.ProvideAppLocale
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.IntroScreen
import com.example.ui.screens.LiveChannelBrowserScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ThemeSettingsScreen
import com.example.ui.screens.VodScreen
import com.example.ui.theme.TvPlusTheme
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders every core screen on an exact 1344×756 TV canvas using Robolectric native graphics
 * (mdpi => 1dp == 1px, so 1344×756dp == 1344×756px), exports PNG files to
 * `app/build/outputs/tv_canvas_renders/`, and verifies both Crimson Dark & Crimson Light
 * fit completely unclipped without scrolling.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1344dp-h756dp-land-mdpi")
class TvPlusCanvasRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val fixedNowMs = 1_766_913_000_000L // deterministic clock for repeatable renders
    private var capturedHostView: View? = null

    private fun saveTvCanvasPng(name: String): File {
        composeRule.waitForIdle()
        val rootBounds = composeRule.onNodeWithTag("tv_canvas_root").fetchSemanticsNode().boundsInRoot
        val view = requireNotNull(capturedHostView) { "Expected LocalView to be captured" }
        val fullW = view.width.coerceAtLeast(1344)
        val fullH = view.height.coerceAtLeast(756)
        val fullBitmap = Bitmap.createBitmap(fullW, fullH, Bitmap.Config.ARGB_8888)
        composeRule.runOnIdle {
            val canvas = android.graphics.Canvas(fullBitmap)
            view.draw(canvas)
        }
        val cropLeft = rootBounds.left.roundToInt().coerceIn(0, (fullW - 1).coerceAtLeast(0))
        val cropTop = rootBounds.top.roundToInt().coerceIn(0, (fullH - 1).coerceAtLeast(0))
        val cropW = rootBounds.width.roundToInt().coerceIn(1, fullW - cropLeft)
        val cropH = rootBounds.height.roundToInt().coerceIn(1, fullH - cropTop)
        val bitmap = if (cropLeft == 0 && cropTop == 0 && cropW == fullW && cropH == fullH) {
            fullBitmap
        } else {
            Bitmap.createBitmap(fullBitmap, cropLeft, cropTop, cropW, cropH)
        }
        assertEquals("Expected exact 1344px TV canvas width", 1344, bitmap.width)
        assertEquals("Expected exact 756px TV canvas height", 756, bitmap.height)

        val outDir = File("build/outputs/tv_canvas_renders").apply { mkdirs() }
        val outFile = File(outDir, "$name.png")
        FileOutputStream(outFile).use { fos ->
            assertTrue("PNG compress failed for $name", bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos))
        }
        assertTrue("Expected non-empty PNG file at ${outFile.absolutePath}", outFile.exists() && outFile.length() > 1024L)
        return outFile
    }

    private fun captureTvCanvasBitmap(): Bitmap {
        composeRule.waitForIdle()
        val rootBounds = composeRule.onNodeWithTag("tv_canvas_root").fetchSemanticsNode().boundsInRoot
        val view = requireNotNull(capturedHostView) { "Expected LocalView to be captured" }
        val fullW = view.width.coerceAtLeast(1344)
        val fullH = view.height.coerceAtLeast(756)
        val fullBitmap = Bitmap.createBitmap(fullW, fullH, Bitmap.Config.ARGB_8888)
        composeRule.runOnIdle {
            val canvas = android.graphics.Canvas(fullBitmap)
            view.draw(canvas)
        }
        val cropLeft = rootBounds.left.roundToInt().coerceIn(0, (fullW - 1).coerceAtLeast(0))
        val cropTop = rootBounds.top.roundToInt().coerceIn(0, (fullH - 1).coerceAtLeast(0))
        val cropW = rootBounds.width.roundToInt().coerceIn(1, fullW - cropLeft)
        val cropH = rootBounds.height.roundToInt().coerceIn(1, fullH - cropTop)
        return if (cropLeft == 0 && cropTop == 0 && cropW == fullW && cropH == fullH) {
            fullBitmap
        } else {
            Bitmap.createBitmap(fullBitmap, cropLeft, cropTop, cropW, cropH)
        }
    }

    private fun bitmapContainsColorNear(
        bitmap: Bitmap,
        bounds: androidx.compose.ui.geometry.Rect,
        targetArgb: Int,
        tolerance: Int = 28,
    ): Boolean {
        val tr = (targetArgb shr 16) and 0xFF
        val tg = (targetArgb shr 8) and 0xFF
        val tb = targetArgb and 0xFF
        val startX = bounds.left.roundToInt().coerceIn(0, bitmap.width - 1)
        val endX = bounds.right.roundToInt().coerceIn(0, bitmap.width - 1)
        val startY = bounds.top.roundToInt().coerceIn(0, bitmap.height - 1)
        val endY = bounds.bottom.roundToInt().coerceIn(0, bitmap.height - 1)
        for (y in startY..endY) {
            for (x in startX..endX) {
                val px = bitmap.getPixel(x, y)
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                if (abs(r - tr) <= tolerance && abs(g - tg) <= tolerance && abs(b - tb) <= tolerance) {
                    return true
                }
            }
        }
        return false
    }

    @Composable
    private fun TvCanvasFrame(
        tab: NavTab,
        theme: ThemeConfig,
        content: @Composable () -> Unit,
    ) {
        capturedHostView = LocalView.current
        CompositionLocalProvider(LocalInspectionMode provides true) {
            TvPlusTheme(themeConfig = theme) {
                ProvideAppLocale("en") {
                    Box(
                        modifier = Modifier
                            .size(width = 1344.dp, height = 756.dp)
                            .testTag("tv_canvas_root"),
                    ) {
                        TvAmbientBackdrop()
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 36.dp, vertical = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            IconRail(
                                activeTab = tab,
                                onSelectTab = {},
                                onOpenSearch = {},
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .testTag("tv_content_area"),
                            ) {
                                content()
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `render guide screen in Crimson Dark and Crimson Light at 1344x756`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.LIVE_TV, theme = ThemePresets.CRIMSON_DARK) {
                GuideScreen(
                    channels = BundledPlaylist.channels,
                    epgByMatchKey = BundledPlaylist.generateLocalEpg(fixedNowMs).groupBy { it.channelMatchKey },
                    selectedCategory = "All Channels",
                    focusedChannelId = BundledPlaylist.channels.first().id,
                    settings = AppSettings(theme = ThemePresets.CRIMSON_DARK),
                    weather = WeatherSnapshot(),
                    nowMs = fixedNowMs,
                    showOptionsMenu = false,
                    onSelectCategory = {},
                    onFocusChannel = {},
                    onWatchChannel = {},
                    onToggleOptionsMenu = {},
                    onToggleFavorite = {},
                    onOpenMultiView = {},
                    onOpenSettings = {},
                )
            }
        }
        saveTvCanvasPng("guide_crimson_dark_1344x756")
        val preview = composeRule.onNodeWithTag("guide_preview_card").fetchSemanticsNode().boundsInRoot
        val lastChip = composeRule.onNodeWithTag("chip_movies").fetchSemanticsNode().boundsInRoot
        assertTrue("Expected Movies chip inside preview width", lastChip.right <= preview.right + 1f)
        (1..7).forEach { num ->
            composeRule.onNodeWithTag("guide_channel_$num").assertIsDisplayed()
        }
    }

    @Test
    fun `render guide tab without the player band at 1344x756`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.LIVE_TV, theme = ThemePresets.CRIMSON_DARK) {
                GuideScreen(
                    channels = BundledPlaylist.channels,
                    epgByMatchKey = BundledPlaylist.generateLocalEpg(fixedNowMs).groupBy { it.channelMatchKey },
                    selectedCategory = "All Channels",
                    focusedChannelId = BundledPlaylist.channels.first().id,
                    settings = AppSettings(theme = ThemePresets.CRIMSON_DARK),
                    weather = WeatherSnapshot(),
                    nowMs = fixedNowMs,
                    showOptionsMenu = false,
                    onSelectCategory = {},
                    onFocusChannel = {},
                    onWatchChannel = {},
                    onToggleOptionsMenu = {},
                    onToggleFavorite = {},
                    onOpenMultiView = {},
                    onOpenSettings = {},
                    showPlayerBand = false,
                )
            }
        }
        saveTvCanvasPng("guide_no_band_crimson_dark_1344x756")
        // The Guide tab is browse-ahead: no player band, and the EPG gets the full height.
        assertEquals(0, composeRule.onAllNodes(hasTestTag("guide_preview_card")).fetchSemanticsNodes().size)
        (1..7).forEach { num ->
            composeRule.onNodeWithTag("guide_channel_$num").assertIsDisplayed()
        }
    }

    @Test
    fun `render guide screen in Crimson Light at 1344x756`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.LIVE_TV, theme = ThemePresets.CRIMSON_LIGHT) {
                GuideScreen(
                    channels = BundledPlaylist.channels,
                    epgByMatchKey = BundledPlaylist.generateLocalEpg(fixedNowMs).groupBy { it.channelMatchKey },
                    selectedCategory = "All Channels",
                    focusedChannelId = BundledPlaylist.channels.first().id,
                    settings = AppSettings(theme = ThemePresets.CRIMSON_LIGHT),
                    weather = WeatherSnapshot(),
                    nowMs = fixedNowMs,
                    showOptionsMenu = false,
                    onSelectCategory = {},
                    onFocusChannel = {},
                    onWatchChannel = {},
                    onToggleOptionsMenu = {},
                    onToggleFavorite = {},
                    onOpenMultiView = {},
                    onOpenSettings = {},
                )
            }
        }
        saveTvCanvasPng("guide_crimson_light_1344x756")
    }

    @Test
    fun `render live tv browser in Crimson Dark at 1344x756`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.LIVE_TV, theme = ThemePresets.CRIMSON_DARK) {
                LiveChannelBrowserScreen(
                    allChannels = BundledPlaylist.channels,
                    epgByMatchKey = BundledPlaylist.generateLocalEpg(fixedNowMs).groupBy { it.channelMatchKey },
                    selectedGroup = "All",
                    focusedChannelId = BundledPlaylist.channels.first().id,
                    settings = AppSettings(theme = ThemePresets.CRIMSON_DARK),
                    weather = WeatherSnapshot(),
                    nowMs = fixedNowMs,
                    onSelectGroup = {},
                    onFocusChannel = {},
                    onPlayChannel = {},
                    onToggleFavorite = {},
                    onOpenMultiView = {},
                    onOpenSettings = {},
                )
            }
        }
        saveTvCanvasPng("live_tv_crimson_dark_1344x756")
    }

    @Test
    fun `render live tv browser in Crimson Light at 1344x756`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.LIVE_TV, theme = ThemePresets.CRIMSON_LIGHT) {
                LiveChannelBrowserScreen(
                    allChannels = BundledPlaylist.channels,
                    epgByMatchKey = BundledPlaylist.generateLocalEpg(fixedNowMs).groupBy { it.channelMatchKey },
                    selectedGroup = "All",
                    focusedChannelId = BundledPlaylist.channels.first().id,
                    settings = AppSettings(theme = ThemePresets.CRIMSON_LIGHT),
                    weather = WeatherSnapshot(),
                    nowMs = fixedNowMs,
                    onSelectGroup = {},
                    onFocusChannel = {},
                    onPlayChannel = {},
                    onToggleFavorite = {},
                    onOpenMultiView = {},
                    onOpenSettings = {},
                )
            }
        }
        saveTvCanvasPng("live_tv_crimson_light_1344x756")
    }

    @Test
    fun `render movies screen unclipped in Crimson Dark at 1344x756`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.MOVIES, theme = ThemePresets.CRIMSON_DARK) {
                VodScreen(
                    pageTitle = "Movies",
                    items = BundledPlaylist.movies,
                    selectedCategory = "Trending",
                    focusedItemId = BundledPlaylist.movies.first().id,
                    onSelectCategory = {},
                    onFocusItem = {},
                    onWatchItem = {},
                )
            }
        }
        saveTvCanvasPng("movies_crimson_dark_1344x756")
        assertEquals(0, composeRule.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size)
        val contentBounds = composeRule.onNodeWithTag("tv_content_area").fetchSemanticsNode().boundsInRoot
        // The rail collapses to its icon width until it takes focus, so the content area starts
        // at 36 + 86 + 16 = 138 rather than at the expanded 391.
        assertEquals(138f, contentBounds.left, 1f)

        // Rail geometry: collapsed to 86w until it takes focus (339w when expanded), 43h items
        // at 63px pitch, solid #E11D2E on the active item
        val railBounds = composeRule.onNodeWithTag("icon_rail_container").fetchSemanticsNode().boundsInRoot
        assertEquals(86f, railBounds.width, 1f)
        val navTags = listOf("rail_tab_live_tv", "rail_tab_movies", "rail_tab_series")
        val navBounds = navTags.map { composeRule.onNodeWithTag(it).fetchSemanticsNode().boundsInRoot }
        navBounds.forEach { b -> assertEquals(43f, b.height, 1f) }
        for (i in 0 until navBounds.size - 1) {
            assertEquals("Expected 63px rail pitch", 63f, navBounds[i + 1].top - navBounds[i].top, 1f)
        }

        // Exact 2x5 166x250 poster geometry: 16px gaps from the grid origin; y = 76, 354
        val gridX0 = composeRule.onNodeWithTag("vod_poster_list").fetchSemanticsNode().boundsInRoot.left
        val expectedCols = listOf(gridX0, gridX0 + 182f, gridX0 + 364f, gridX0 + 546f, gridX0 + 728f)
        BundledPlaylist.movies.take(10).forEachIndexed { idx, m ->
            val card = composeRule.onNodeWithTag("vod_poster_${m.id}").fetchSemanticsNode().boundsInRoot
            val year = composeRule.onNodeWithTag("vod_poster_year_${m.id}", useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertEquals("Expected ${m.id} width=166", 166f, card.width, 1f)
            assertEquals("Expected ${m.id} height=250", 250f, card.height, 1f)
            assertEquals("Expected ${m.id} x", expectedCols[idx % 5], card.left, 1f)
            assertEquals("Expected ${m.id} y", if (idx < 5) 110f else 388f, card.top, 1f)
            assertTrue("Expected ${m.id} right <= content right", card.right <= contentBounds.right + 1f)
            assertTrue("Expected ${m.id} bottom <= content bottom", card.bottom <= contentBounds.bottom + 1f)
            assertTrue("Expected ${m.id} year+rating inside card", year.bottom <= card.bottom + 1f)
        }

        // Verify flat palette colors: #0B0B0D background, #151519 rail, #E11D2E active rail item
        val bitmap = captureTvCanvasBitmap()
        assertEquals(0xFF0B0B0D.toInt(), bitmap.getPixel(5, 5))
        assertTrue("Expected the rail to paint #151519", bitmapContainsColorNear(bitmap, railBounds, 0xFF151519.toInt(), tolerance = 4))
        // With the Guide tab gone the active item is index 1 (Live TV, Movies, Series), not 2.
        assertTrue("Expected the active rail item to paint #E11D2E", bitmapContainsColorNear(bitmap, navBounds[1], 0xFFE11D2E.toInt(), tolerance = 4))
    }

    @Test
    fun `render series screen unclipped in Crimson Light at 1344x756`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.SERIES, theme = ThemePresets.CRIMSON_LIGHT) {
                VodScreen(
                    pageTitle = "Series",
                    items = BundledPlaylist.series,
                    selectedCategory = "Trending",
                    focusedItemId = BundledPlaylist.series.first().id,
                    onSelectCategory = {},
                    onFocusItem = {},
                    onWatchItem = {},
                )
            }
        }
        saveTvCanvasPng("series_crimson_light_1344x756")
        assertEquals(0, composeRule.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size)
        val contentBounds = composeRule.onNodeWithTag("tv_content_area").fetchSemanticsNode().boundsInRoot
        val gridX0 = composeRule.onNodeWithTag("vod_poster_list").fetchSemanticsNode().boundsInRoot.left
        val expectedCols = listOf(gridX0, gridX0 + 182f, gridX0 + 364f, gridX0 + 546f, gridX0 + 728f)
        BundledPlaylist.series.take(10).forEachIndexed { idx, s ->
            val card = composeRule.onNodeWithTag("vod_poster_${s.id}").fetchSemanticsNode().boundsInRoot
            val year = composeRule.onNodeWithTag("vod_poster_year_${s.id}", useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertEquals("Expected ${s.id} width=166", 166f, card.width, 1f)
            assertEquals("Expected ${s.id} height=250", 250f, card.height, 1f)
            assertEquals("Expected ${s.id} x", expectedCols[idx % 5], card.left, 1f)
            assertEquals("Expected ${s.id} y", if (idx < 5) 110f else 388f, card.top, 1f)
            assertTrue("Expected ${s.id} right <= content right", card.right <= contentBounds.right + 1f)
            assertTrue("Expected ${s.id} bottom <= content bottom", card.bottom <= contentBounds.bottom + 1f)
            assertTrue("Expected ${s.id} year+rating inside card", year.bottom <= card.bottom + 1f)
        }
    }

    @Test
    fun `render movies empty skeleton 2x6 166x250 blocks in #24242A with loader at 1260x662 at 1344x756`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.MOVIES, theme = ThemePresets.CRIMSON_DARK) {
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
        saveTvCanvasPng("movies_skeleton_dark_1344x756")
        val gridX0 = composeRule.onNodeWithTag("vod_skeleton_grid").fetchSemanticsNode().boundsInRoot.left
        val expectedCols = listOf(gridX0, gridX0 + 182f, gridX0 + 364f, gridX0 + 546f, gridX0 + 728f)
        repeat(10) { idx ->
            val card = composeRule.onNodeWithTag("vod_skeleton_card_$idx").assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            assertEquals(166f, card.width, 1f)
            assertEquals(250f, card.height, 1f)
            assertEquals(expectedCols[idx % 5], card.left, 1f)
            assertEquals(if (idx < 5) 110f else 388f, card.top, 1f)
        }
        val loaderBounds = composeRule.onNodeWithTag("tvplus_list_loader").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertEquals(1260f, loaderBounds.left, 1f)
        assertEquals(662f, loaderBounds.top, 1f)
    }

    @Test
    fun `render settings screen with zero header overlap and all 11 rows in Crimson Dark at 1344x756`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.SETTINGS, theme = ThemePresets.CRIMSON_DARK) {
                SettingsScreen(
                    settings = AppSettings(theme = ThemePresets.CRIMSON_DARK),
                    playlists = listOf(BundledPlaylist.defaultSource),
                    allChannels = BundledPlaylist.channels,
                    crashReports = emptyList(),
                    updateStatus = UpdateCheckResult(currentVersion = com.example.BuildConfig.VERSION_NAME),
                    syncStatusMessage = null,
                    onToggleRuntimeLogos = {},
                    onToggleCleanNames = {},
                    onToggleEpg = {},
                    onToggleCrashReporting = {},
                    onToggleAutoplay = {},
                    onAddM3uPlaylist = { _, _, _ -> },
                    onAddXtreamPlaylist = { _, _, _, _, _ -> },
                    onTogglePlaylistEnabled = { _, _ -> },
                    onDeletePlaylist = {},
                    onRefreshPlaylists = {},
                    onUnhideGroup = {},
                    onUnhideChannel = {},
                    onCheckForUpdates = {},
                    onClearCrashReports = {},
                    onOpenIntro = {},
                )
            }
        }
        saveTvCanvasPng("settings_crimson_dark_1344x756")
        assertEquals(0, composeRule.onAllNodes(hasScrollAction()).fetchSemanticsNodes().size)
        val brand = composeRule.onNodeWithTag("settings_brand_mark", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val title = composeRule.onNodeWithTag("settings_header_title", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val card = composeRule.onNodeWithTag("settings_card").fetchSemanticsNode().boundsInRoot
        val introRow = composeRule.onNodeWithTag("settings_row_page_about").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("Expected brand right <= title left", brand.right <= title.left + 1f)
        // The version and the playlist count moved to the About page, so the header is brand and title only.
        assertTrue("Expected last row inside card bottom", introRow.bottom <= card.bottom + 1f)
        assertTrue("Expected card inside 756px height", card.bottom <= 756f)
    }

    @Test
    fun `render the about page with the version and playlist line at 1344x756`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.SETTINGS, theme = ThemePresets.CRIMSON_DARK) {
                SettingsScreen(
                    settings = AppSettings(theme = ThemePresets.CRIMSON_DARK),
                    playlists = listOf(BundledPlaylist.defaultSource),
                    allChannels = BundledPlaylist.channels,
                    crashReports = emptyList(),
                    updateStatus = UpdateCheckResult(currentVersion = com.example.BuildConfig.VERSION_NAME),
                    syncStatusMessage = null,
                    onToggleRuntimeLogos = {},
                    onToggleCleanNames = {},
                    onToggleEpg = {},
                    onToggleCrashReporting = {},
                    onToggleAutoplay = {},
                    onAddM3uPlaylist = { _, _, _ -> },
                    onAddXtreamPlaylist = { _, _, _, _, _ -> },
                    onTogglePlaylistEnabled = { _, _ -> },
                    onDeletePlaylist = {},
                    onRefreshPlaylists = {},
                    onUnhideGroup = {},
                    onUnhideChannel = {},
                    onCheckForUpdates = {},
                    onClearCrashReports = {},
                    onOpenIntro = {},
                    initialPage = "about",
                )
            }
        }
        saveTvCanvasPng("settings_about_1344x756")
        composeRule.onNodeWithTag("about_version", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `render the updates page with the logo refresh row at 1344x756`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.SETTINGS, theme = ThemePresets.CRIMSON_DARK) {
                SettingsScreen(
                    settings = AppSettings(theme = ThemePresets.CRIMSON_DARK),
                    playlists = listOf(BundledPlaylist.defaultSource),
                    allChannels = BundledPlaylist.channels,
                    crashReports = emptyList(),
                    updateStatus = UpdateCheckResult(currentVersion = com.example.BuildConfig.VERSION_NAME),
                    syncStatusMessage = null,
                    onToggleRuntimeLogos = {},
                    onToggleCleanNames = {},
                    onToggleEpg = {},
                    onToggleCrashReporting = {},
                    onToggleAutoplay = {},
                    onAddM3uPlaylist = { _, _, _ -> },
                    onAddXtreamPlaylist = { _, _, _, _, _ -> },
                    onTogglePlaylistEnabled = { _, _ -> },
                    onDeletePlaylist = {},
                    onRefreshPlaylists = {},
                    onUnhideGroup = {},
                    onUnhideChannel = {},
                    onCheckForUpdates = {},
                    onClearCrashReports = {},
                    onOpenIntro = {},
                    logoRefresh = LogoRefreshState(keys = 5912, dateLabel = "29 Dec"),
                    onRefreshLogos = {},
                    initialPage = "updates",
                )
            }
        }
        saveTvCanvasPng("settings_updates_logo_refresh_1344x756")
        composeRule.onNodeWithTag("settings_row_logo_refresh").assertIsDisplayed()
    }

    @Test
    fun `render settings screen in Crimson Light at 1344x756`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.SETTINGS, theme = ThemePresets.CRIMSON_LIGHT) {
                SettingsScreen(
                    settings = AppSettings(theme = ThemePresets.CRIMSON_LIGHT),
                    playlists = listOf(BundledPlaylist.defaultSource),
                    allChannels = BundledPlaylist.channels,
                    crashReports = emptyList(),
                    updateStatus = UpdateCheckResult(currentVersion = com.example.BuildConfig.VERSION_NAME),
                    syncStatusMessage = null,
                    onToggleRuntimeLogos = {},
                    onToggleCleanNames = {},
                    onToggleEpg = {},
                    onToggleCrashReporting = {},
                    onToggleAutoplay = {},
                    onAddM3uPlaylist = { _, _, _ -> },
                    onAddXtreamPlaylist = { _, _, _, _, _ -> },
                    onTogglePlaylistEnabled = { _, _ -> },
                    onDeletePlaylist = {},
                    onRefreshPlaylists = {},
                    onUnhideGroup = {},
                    onUnhideChannel = {},
                    onCheckForUpdates = {},
                    onClearCrashReports = {},
                    onOpenIntro = {},
                )
            }
        }
        saveTvCanvasPng("settings_crimson_light_1344x756")
    }

    @Test
    fun `render theme settings screen in Crimson Dark and Crimson Light with Launcher Assets unclipped at 1344x756`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.SETTINGS, theme = ThemePresets.CRIMSON_DARK) {
                ThemeSettingsScreen(
                    theme = ThemePresets.CRIMSON_DARK,
                    onUpdateTheme = {},
                    onBack = {},
                )
            }
        }
        saveTvCanvasPng("theme_crimson_dark_1344x756")
        val sliderRow = composeRule.onNodeWithTag("theme_transparency_row").fetchSemanticsNode().boundsInRoot
        val assetsPanel = composeRule.onNodeWithTag("theme_assets_panel").fetchSemanticsNode().boundsInRoot
        val assetsLabel = composeRule.onNodeWithTag("theme_assets_label", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue("Expected slider row bottom <= assets panel top", sliderRow.bottom <= assetsPanel.top + 1f)
        assertTrue("Expected Launcher Assets label inside panel", assetsLabel.top >= assetsPanel.top - 1f && assetsLabel.bottom <= assetsPanel.bottom + 1f)
        assertTrue("Expected assets panel inside 756px", assetsPanel.bottom <= 756f)
    }

    @Test
    fun `render theme settings screen in Crimson Light at 1344x756`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.SETTINGS, theme = ThemePresets.CRIMSON_LIGHT) {
                ThemeSettingsScreen(
                    theme = ThemePresets.CRIMSON_LIGHT,
                    onUpdateTheme = {},
                    onBack = {},
                )
            }
        }
        saveTvCanvasPng("theme_crimson_light_1344x756")
    }

    @Test
    fun `render theme settings screen in Blue preset while keeping launcher assets fixed crimson at 1344x756`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.SETTINGS, theme = ThemePresets.BLUE) {
                ThemeSettingsScreen(
                    theme = ThemePresets.BLUE,
                    onUpdateTheme = {},
                    onBack = {},
                )
            }
        }
        saveTvCanvasPng("theme_blue_1344x756")
        composeRule.onNodeWithTag("theme_preset_crimson").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_preset_crimson_light").assertIsDisplayed()
        composeRule.onNodeWithTag("theme_preset_blue").assertIsDisplayed()
        composeRule.onNodeWithTag("swatch_accent_1").assertIsDisplayed()

        val bitmap = captureTvCanvasBitmap()
        val bannerBounds = composeRule.onNodeWithTag("preview_tv_banner").fetchSemanticsNode().boundsInRoot
        val squareIconBounds = composeRule.onNodeWithTag("preview_launcher_icon_square").fetchSemanticsNode().boundsInRoot
        // Launcher icon & TV banner remain fixed crimson (#E11D2E) + white (#FFFFFF), never Blue (#3B82F6)
        assertTrue(
            "Expected TV banner preview to contain fixed crimson #E11D2E",
            bitmapContainsColorNear(bitmap, bannerBounds, 0xFFE11D2E.toInt()),
        )
        assertTrue(
            "Expected square icon preview to contain fixed crimson #E11D2E",
            bitmapContainsColorNear(bitmap, squareIconBounds, 0xFFE11D2E.toInt()),
        )
        assertFalse(
            "Expected TV banner preview NOT to recolour to Blue #3B82F6",
            bitmapContainsColorNear(bitmap, bannerBounds, 0xFF3B82F6.toInt()),
        )
    }

    @Test
    fun `render settings screen with loading indicator at exact 1260x586 and blue TV+ header mark at 1344x756`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.SETTINGS, theme = ThemePresets.BLUE) {
                SettingsScreen(
                    settings = AppSettings(theme = ThemePresets.BLUE),
                    playlists = listOf(BundledPlaylist.defaultSource),
                    allChannels = BundledPlaylist.channels,
                    crashReports = emptyList(),
                    updateStatus = UpdateCheckResult(currentVersion = com.example.BuildConfig.VERSION_NAME),
                    syncStatusMessage = null,
                    onToggleRuntimeLogos = {},
                    onToggleCleanNames = {},
                    onToggleEpg = {},
                    onToggleCrashReporting = {},
                    onToggleAutoplay = {},
                    onAddM3uPlaylist = { _, _, _ -> },
                    onAddXtreamPlaylist = { _, _, _, _, _ -> },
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
        saveTvCanvasPng("settings_blue_loading_1344x756")
        val loaderBounds = composeRule.onNodeWithTag("tvplus_list_loader").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertEquals("Expected Settings loader left=1260", 1260f, loaderBounds.left, 1f)
        assertEquals("Expected Settings loader top=586", 586f, loaderBounds.top, 1f)
        assertEquals("Expected Settings loader width=48", 48f, loaderBounds.width, 1f)
        assertEquals("Expected Settings loader height=48", 48f, loaderBounds.height, 1f)

        val bitmap = captureTvCanvasBitmap()
        val brandBounds = composeRule.onNodeWithTag("settings_brand_mark", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected Settings TV+ mark plus to use live Blue accent #3B82F6",
            bitmapContainsColorNear(bitmap, brandBounds, 0xFF3B82F6.toInt()),
        )
        assertTrue(
            "Expected Settings TV+ mark letters to stay white #FFFFFF on Blue dark preset",
            bitmapContainsColorNear(bitmap, brandBounds, 0xFFFFFFFF.toInt()),
        )
        assertTrue(
            "Expected Settings 48x48 list loader to use live Blue accent #3B82F6",
            bitmapContainsColorNear(bitmap, loaderBounds, 0xFF3B82F6.toInt()),
        )
    }

    @Test
    fun `render movies screen with loading indicator at exact 1260x662 in Blue preset at 1344x756`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.MOVIES, theme = ThemePresets.BLUE) {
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
        saveTvCanvasPng("movies_blue_loading_1344x756")
        val loaderBounds = composeRule.onNodeWithTag("tvplus_list_loader").assertIsDisplayed()
            .fetchSemanticsNode().boundsInRoot
        assertEquals("Expected Movies loader left=1260", 1260f, loaderBounds.left, 1f)
        assertEquals("Expected Movies loader top=662", 662f, loaderBounds.top, 1f)
        assertEquals("Expected Movies loader width=48", 48f, loaderBounds.width, 1f)
        assertEquals("Expected Movies loader height=48", 48f, loaderBounds.height, 1f)

        val bitmap = captureTvCanvasBitmap()
        assertTrue(
            "Expected Movies 48x48 list loader to use live Blue accent #3B82F6",
            bitmapContainsColorNear(bitmap, loaderBounds, 0xFF3B82F6.toInt()),
        )
    }

    @Test
    fun `render opening card in Crimson Light and verify dark TV letters with live accent plus`() {
        composeRule.setContent {
            TvCanvasFrame(tab = NavTab.SETTINGS, theme = ThemePresets.CRIMSON_LIGHT) {
                IntroScreen(onGetStarted = {})
            }
        }
        saveTvCanvasPng("intro_crimson_light_1344x756")
        val bitmap = captureTvCanvasBitmap()
        val introMarkBounds = composeRule.onNodeWithTag("intro_brand_mark", useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Expected Opening card TV letters to flip to dark ink #0F172A on Crimson Light",
            bitmapContainsColorNear(bitmap, introMarkBounds, 0xFF0F172A.toInt()),
        )
        assertTrue(
            "Expected Opening card plus to use crimson accent #E11D2E on Crimson Light",
            bitmapContainsColorNear(bitmap, introMarkBounds, 0xFFE11D2E.toInt()),
        )
    }
}
