package com.example.ui.i18n

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.R
import com.example.data.AppLanguage
import com.example.data.NavTab
import com.example.data.UpdateCheckResult
import java.util.Locale

val LocalLocalizedContext = staticCompositionLocalOf<Context> {
    error("LocalLocalizedContext not provided")
}

val LocalAppLanguageCode = staticCompositionLocalOf { "en" }

@Composable
fun ProvideAppLocale(
    languageCode: String,
    content: @Composable () -> Unit,
) {
    val baseContext = LocalContext.current
    val language = remember(languageCode) { AppLanguage.fromCode(languageCode) }
    val localizedContext = remember(baseContext, language.code) {
        val locale = Locale.forLanguageTag(language.code)
        val config = Configuration(baseContext.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        baseContext.createConfigurationContext(config)
    }
    val layoutDirection = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(
        LocalLocalizedContext provides localizedContext,
        LocalAppLanguageCode provides language.code,
        LocalLayoutDirection provides layoutDirection,
        content = content,
    )
}

@Composable
fun tr(@StringRes id: Int): String {
    val ctx = LocalLocalizedContext.current
    return remember(ctx, id) { ctx.resources.getString(id) }
}

@Composable
fun tr(@StringRes id: Int, vararg formatArgs: Any): String {
    val ctx = LocalLocalizedContext.current
    return ctx.resources.getString(id, *formatArgs)
}

@Composable
fun appLocale(): Locale {
    val code = LocalAppLanguageCode.current
    return remember(code) { Locale.forLanguageTag(code) }
}

@Composable
fun localizedLanguageName(code: String): String = when (AppLanguage.fromCode(code)) {
    AppLanguage.EN -> tr(R.string.lang_en)
    AppLanguage.AR -> tr(R.string.lang_ar)
    AppLanguage.FR -> tr(R.string.lang_fr)
    AppLanguage.ES -> tr(R.string.lang_es)
}

@Composable
fun localizedNavLabel(tab: NavTab): String = when (tab) {
    NavTab.LIVE_TV -> tr(R.string.nav_live_tv)
    NavTab.GUIDE -> tr(R.string.nav_guide)
    NavTab.MOVIES -> tr(R.string.nav_movies)
    NavTab.SERIES -> tr(R.string.nav_series)
    NavTab.SETTINGS -> tr(R.string.nav_settings)
}

/**
 * Translates known UI filter labels only.
 * Any custom group name coming directly from a user playlist/provider is returned untouched.
 */
@Composable
fun localizedCategoryLabel(rawKey: String): String = when {
    rawKey.equals("All Channels", true) -> tr(R.string.cat_all_channels)
    rawKey.equals("All", true) -> tr(R.string.cat_all)
    rawKey.equals("Favourites", true) || rawKey.equals("Favorites", true) -> tr(R.string.cat_favourites)
    rawKey.equals("Sports", true) -> tr(R.string.cat_sports)
    rawKey.equals("Movies", true) -> tr(R.string.cat_movies)
    rawKey.equals("Entertainment", true) -> tr(R.string.cat_entertainment)
    rawKey.equals("News", true) -> tr(R.string.cat_news)
    rawKey.equals("Kids", true) -> tr(R.string.cat_kids)
    rawKey.equals("Trending", true) -> tr(R.string.cat_trending)
    rawKey.equals("Sci-Fi", true) -> tr(R.string.cat_scifi)
    rawKey.equals("Action", true) -> tr(R.string.cat_action)
    rawKey.equals("Drama", true) -> tr(R.string.cat_drama)
    rawKey.equals("Documentary", true) -> tr(R.string.cat_documentary)
    rawKey.equals("4K HDR", true) -> tr(R.string.cat_4k_hdr)
    else -> rawKey
}

@Composable
fun localizedUpdateMessage(result: UpdateCheckResult): String {
    if (result.checking) return tr(R.string.settings_update_checking)
    return when (result.statusKey) {
        "available" -> tr(R.string.settings_update_available, result.latestVersion)
        "current" -> tr(R.string.settings_update_current, result.currentVersion)
        "unreachable" -> tr(R.string.settings_update_unreachable, result.currentVersion)
        // The download and install steps carry their own words: a percentage while it runs, what
        // arrived when it is done, and the actual reason when it fails. None of them may be silent.
        "downloading", "ready", "error", "permission" -> result.statusMessage
        else -> tr(R.string.settings_update_tap)
    }
}
