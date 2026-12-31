package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.SubcomposeAsyncImage
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.data.Channel
import com.example.data.LogoLibrary
import com.example.data.LogoResolver
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvMoviesPurple
import com.example.ui.theme.TvNewsBlue
import com.example.ui.theme.TvPillSurface
import com.example.ui.theme.TvSeriesOrange
import com.example.ui.theme.TvSportsGreen
import java.io.File

/**
 * Process-wide cached Coil ImageLoader dedicated to runtime channel logos so
 * scrolling lists serve logos from memory/disk cache rather than re-fetching them.
 */
object LogoImageLoader {
    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        return instance ?: synchronized(this) {
            instance ?: ImageLoader.Builder(context.applicationContext)
                .memoryCache {
                    MemoryCache.Builder(context.applicationContext)
                        .maxSizePercent(0.20)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(File(context.applicationContext.cacheDir, "logo_cache"))
                        .maxSizeBytes(32L * 1024L * 1024L)
                        .build()
                }
                .respectCacheHeaders(false)
                .crossfade(false)
                .build()
                .also { instance = it }
        }
    }
}

/**
 * Runtime-only channel logo renderer. Never uses bundled logo assets.
 * Decodes images once at exact pixel dimensions drawn with persistent memory + disk caching,
 * falling back immediately to a clean colored typographic monogram when offline or while loading.
 */
@Composable
fun ChannelLogoBadge(
    channel: Channel,
    useRuntimeLogoLibrary: Boolean,
    modifier: Modifier = Modifier,
    // The logo assets are 512x256, so the slot is a 2:1 rectangle: a wide mark reads at its
    // own proportions instead of being squeezed into a square.
    width: Dp = 52.dp,
    height: Dp = 26.dp,
    allowWikiLookup: Boolean = false,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val imageLoader = remember(context) { LogoImageLoader.get(context) }
    // One fetch for the whole app; the library caches itself on disk for a week.
    LaunchedEffect(Unit) { LogoLibrary.ensureLoaded(context) }
    val logoUrl = remember(
        channel.logoUrl,
        channel.rawName,
        useRuntimeLogoLibrary,
        LogoLibrary.version,
        LogoLibrary.wikiRevision,
    ) {
        LogoResolver.resolveUrl(channel, useRuntimeLogoLibrary) ?: LogoLibrary.peekWiki(channel.rawName)
    }
    // A channel no source lists still gets a logo when its Wikipedia article has one.
    LaunchedEffect(allowWikiLookup, channel.rawName, logoUrl) {
        if (allowWikiLookup && logoUrl == null) {
            LogoLibrary.ensureWikiLogo(context, channel.rawName)
        }
    }
    val monogram = remember(channel.rawName) { LogoResolver.monogram(channel) }
    val tint = remember(channel.group) {
        when (channel.group) {
            "Sports" -> TvSportsGreen
            "Movies" -> TvMoviesPurple
            "News" -> TvNewsBlue
            "Kids" -> TvSeriesOrange
            else -> TvCyan
        }
    }

    val widthPx = with(density) { width.roundToPx().coerceAtLeast(1) }
    val heightPx = with(density) { height.roundToPx().coerceAtLeast(1) }

    Box(
        // No container: the mark sits alone on the row background, and the monogram is plain
        // letters. A box around a logo reads as a tile; the row already gives it a place.
        modifier = modifier.size(width = width, height = height),
        contentAlignment = Alignment.Center,
    ) {
        if (logoUrl != null) {
            val request = remember(logoUrl, widthPx, heightPx) {
                ImageRequest.Builder(context)
                    .data(logoUrl)
                    // Wikimedia answers 403 to OkHttp's own user agent and to an empty one, so
                    // every wikimedia logo failed to load while the file itself was fine. A real
                    // name on the request is what the host asks for.
                    .addHeader("User-Agent", "TVPlus/1.0 (Android TV)")
                    .size(widthPx, heightPx)
                    .memoryCacheKey("${logoUrl}_${widthPx}x${heightPx}")
                    .diskCacheKey(logoUrl)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .networkCachePolicy(CachePolicy.ENABLED)
                    .crossfade(100)
                    .build()
            }
            // A badge drawn before the logo library arrived fell back to its monogram. Keying the
            // image on the library version throws that instance away when the library lands, so the
            // channel re-resolves and a failed first attempt cannot pin it to initials for the session.
            androidx.compose.runtime.key(LogoLibrary.version, logoUrl) {
            SubcomposeAsyncImage(
                model = request,
                imageLoader = imageLoader,
                contentDescription = "${channel.rawName} logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
                loading = { MonogramText(monogram, tint) },
                error = { MonogramText(monogram, tint) },
            )
            }
        } else {
            MonogramText(monogram, tint)
        }
    }
}

@Composable
private fun MonogramText(text: String, tint: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = tint.copy(alpha = 0.95f),
            letterSpacing = 0.4.sp,
        ),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
    )
}
