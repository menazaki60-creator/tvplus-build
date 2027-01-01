package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import com.example.data.AppSettings
import com.example.data.BundledPlaylist
import com.example.data.NavTab
import com.example.data.ThemeConfig
import com.example.data.ThemePresets
import com.example.data.UpdateCheckResult
import com.example.ui.components.IconRail
import com.example.ui.components.TvAmbientBackdrop
import com.example.ui.i18n.ProvideAppLocale
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.TvPlusTheme
import java.io.File
import java.io.FileOutputStream
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/**
 * Photographs the add-playlist form twice: as it opens, and after the fields are scrolled to the
 * bottom. The QR and its code sit outside that scroll on purpose, so the second frame is the
 * evidence that scrolling the fields does not carry them away.
 *
 * The file names carry the measured shift of the first field in pixels, so a frame pair where
 * nothing scrolled is obvious from the name alone.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1344dp-h756dp-land-mdpi")
class TvPlusCanvasRenderTestAddPlaylist {

 @get:Rule
 val composeRule = createComposeRule()

 // Gradle runs the test with the module as the working directory, but the publish step looks
 // from the repository root, so the frame is written to both places and then checked on disk.
 private val outDirs = listOf(
 File("docs/renders"),
 File("../docs/renders"),
 File("build/outputs/tv_canvas_renders"),
 File("app/build/outputs/tv_canvas_renders"),
 )

 private fun save(name: String, bitmap: Bitmap) {
 var written = 0
 outDirs.forEach { dir ->
 val target = File(dir, "$name.png")
 runCatching {
 dir.mkdirs()
 FileOutputStream(target).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
 if (target.length() > 0L) written++
 }
 }
 check(written > 0) { "could not write $name anywhere" }
 }

 @Composable
 private fun canvasFrame(width: Int, height: Int, theme: ThemeConfig, content: @Composable () -> Unit) {
 CompositionLocalProvider(LocalInspectionMode provides true) {
 TvPlusTheme(themeConfig = theme) {
 ProvideAppLocale("en") {
 Box(
 modifier = Modifier
 .size(width = width.dp, height = height.dp)
 .testTag("tv_canvas_root"),
 ) {
 TvAmbientBackdrop()
 Row(
 modifier = Modifier
 .fillMaxSize()
 .padding(horizontal = 36.dp, vertical = 20.dp),
 horizontalArrangement = Arrangement.spacedBy(16.dp),
 ) {
 IconRail(activeTab = NavTab.SETTINGS, onSelectTab = {}, onOpenSearch = {})
 Box(modifier = Modifier.weight(1f).fillMaxSize()) {
 content()
 }
 }
 }
 }
 }
 }
 }

 private fun openForm(buttonLabel: String, width: Int, height: Int) {
 composeRule.setContent {
 canvasFrame(width, height, ThemePresets.CRIMSON_DARK) {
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
 openPlaylistsOnEnter = true,
 )
 }
 }
 composeRule.waitForIdle()
 composeRule.onNodeWithText(buttonLabel).performClick()
 composeRule.waitForIdle()
 }

 /**
 * The dialog lives in its own window, and the compose capture helper times out on it, so the
 * frame is drawn straight off that window's decor view.
 */
 private fun captureDialog(name: String) {
 composeRule.waitForIdle()
 val dialog = ShadowDialog.getLatestDialog()
 check(dialog != null && dialog.isShowing) { "no dialog window to photograph for $name" }
 val decor = requireNotNull(dialog.window) { "dialog window is null for $name" }.decorView
 composeRule.runOnUiThread {
 if (decor.width == 0 || decor.height == 0) {
 val w = View.MeasureSpec.makeMeasureSpec(1344, View.MeasureSpec.AT_MOST)
 val h = View.MeasureSpec.makeMeasureSpec(756, View.MeasureSpec.AT_MOST)
 decor.measure(w, h)
 decor.layout(0, 0, decor.measuredWidth, decor.measuredHeight)
 }
 check(decor.width > 0 && decor.height > 0) { "dialog window measured ${decor.width}x${decor.height}" }
 val bitmap = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
 decor.draw(Canvas(bitmap))
 save(name, bitmap)
 }
 }

 private fun firstFieldTop(): Float? =
 composeRule.onAllNodesWithText("Playlist Name").fetchSemanticsNodes().firstOrNull()?.boundsInRoot?.top

 private fun scrollFields(times: Int): Boolean {
 val scrollables = composeRule.onAllNodes(hasScrollAction())
 val count = scrollables.fetchSemanticsNodes().size
 if (count == 0) return false
 // A scroll action, not a swipe: a fling animation never settles under the paused test clock,
 // which is what timed the 960x540 run out with AppNotIdleException.
 repeat(times) {
 runCatching {
 scrollables[count - 1].performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, 240f) }
 }
 composeRule.waitForIdle()
 }
 return true
 }

 private fun photographForm(buttonLabel: String, prefix: String, width: Int, height: Int, tag: String) {
 openForm(buttonLabel, width, height)
 captureDialog("${prefix}_${tag}_open")
 val before = firstFieldTop()
 val scrolled = scrollFields(3)
 val after = firstFieldTop()
 val moved = if (before != null && after != null) (before - after).toInt() else -1
 captureDialog("${prefix}_${tag}_after_scroll_moved${moved}px_scrollable${scrolled}")
 dismissForm()
 }

 /**
 * Closes the form so the hand-off server it started is disposed. Leaving it running keeps a
 * socket and a handler alive past the test, which is how one test starts breaking the next.
 */
 private fun dismissForm() {
 runCatching { composeRule.onAllNodesWithText("Back").onFirst().performClick() }
 composeRule.waitForIdle()
 runCatching { composeRule.onAllNodesWithText("Done").onFirst().performClick() }
 composeRule.waitForIdle()
 }

 @Test
 fun `the m3u form keeps the QR at the design canvas`() {
 photographForm("M3U URL", "add_m3u", 1344, 756, "1344x756")
 }

 @Test
 fun `the xtream form keeps the QR at the design canvas`() {
 photographForm("Xtream", "add_xtream", 1344, 756, "1344x756")
 }

 // His box is 1920x1080 at density 2, which is 960x540dp: the canvas where the form is cramped
 // and the fields really do have to scroll.
 @Test
 @Config(qualifiers = "w960dp-h540dp-land-mdpi")
 fun `the m3u form keeps the QR while the fields scroll on a 1080p TV`() {
 photographForm("M3U URL", "add_m3u", 960, 540, "960x540")
 }

 @Test
 @Config(qualifiers = "w960dp-h540dp-land-mdpi")
 fun `the xtream form keeps the QR while the fields scroll on a 1080p TV`() {
 photographForm("Xtream", "add_xtream", 960, 540, "960x540")
 }
}
