package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Channel
import com.example.data.NameCleaner
import com.example.data.Programme
import com.example.data.WikipediaClient
import com.example.ui.i18n.appLocale
import com.example.ui.i18n.tr
import com.example.ui.theme.TvAccentGradient
import com.example.ui.theme.TvBorderSubtle
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvLiveRed
import com.example.ui.theme.TvPillSurface
import com.example.ui.theme.TvSurfaceTranslucent
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PreviewCard(
    channel: Channel,
    programme: Programme?,
    nowMs: Long,
    cleanChannelNames: Boolean,
    useRuntimeLogoLibrary: Boolean,
    onWatchClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardHeight: Dp = 140.dp,
    // Live muted preview of the focused channel. Null keeps the bundled artwork.
    previewPlayer: ExoPlayer? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val isCompact = cardHeight <= 132.dp
    val progress = remember(programme, nowMs) {
        if (programme == null || programme.endMs <= programme.startMs) 0f
        else ((nowMs - programme.startMs).toFloat() / (programme.endMs - programme.startMs)).coerceIn(0f, 1f)
    }
    val percent = (progress * 100).toInt()
    val locale = appLocale()
    val fallbackBroadcast = tr(R.string.live_broadcast)
    val timeRange = remember(programme, locale, fallbackBroadcast) {
        if (programme == null) fallbackBroadcast
        else {
            val fmt = SimpleDateFormat("h:mm a", locale)
            "${fmt.format(Date(programme.startMs))} - ${fmt.format(Date(programme.endMs))}"
        }
    }
    val displayChannelName = remember(channel.rawName, cleanChannelNames) {
        NameCleaner.displayName(channel.rawName, cleanChannelNames)
    }
    val thumbRes = if (channel.thumbnailRes != 0) channel.thumbnailRes else R.drawable.img_card_highland_echo
    val previewPainter = if (LocalInspectionMode.current) painterResource(thumbRes) else null

    // Wikipedia description and lead image for this channel. Cached per title, fetched off
    // the main thread, and silent when the article has no image or no article exists.
    val context = LocalContext.current
    val inspecting = LocalInspectionMode.current
    var wiki by remember(channel.rawName) { mutableStateOf(WikipediaClient.peek(channel.rawName)) }
    LaunchedEffect(channel.rawName, inspecting) {
        if (!inspecting) wiki = WikipediaClient.lookup(context, channel.rawName)
    }
    val description = remember(programme, wiki) {
        programme?.description?.takeIf { it.isNotBlank() }
            ?: wiki?.extract?.takeIf { it.isNotBlank() }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(cardHeight)
            .testTag("guide_preview_card")
            .tvInteractive(
                focused = focused,
                focusScale = 1.015f,
                onFocusChange = { focused = it },
                onClick = onWatchClick,
            )
            .tvPanelCanvas(
                cornerRadius = 16.dp,
                fillColor = TvSurfaceTranslucent,
                borderColor = TvBorderSubtle,
                useGradientBorder = focused,
                showGlow = focused,
            )
            .padding(if (isCompact) 8.dp else 10.dp),
        horizontalArrangement = Arrangement.spacedBy(if (isCompact) 10.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Live video of the focused channel. No artwork, no placeholder picture:
        // when there is no stream the band is just the information panel.
        if (previewPlayer != null) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(if (isCompact) 1.55f else 16f / 9.4f)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, TvBorderSubtle, RoundedCornerShape(10.dp)),
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        player = previewPlayer
                        setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(50.dp))
                    .background(Color(0xC20F172A))
                    .border(1.dp, TvCyan.copy(alpha = 0.6f), RoundedCornerShape(50.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(TvLiveRed),
                )
                Text(
                    text = tr(R.string.live_badge_format, channel.resolution, channel.frameRate),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 8.5.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        }

        // Right metadata column — balanced vertical fit so TV-PG & Dolby 5.1 are never clipped
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 2.dp else 3.dp, Alignment.CenterVertically),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ChannelLogoBadge(
                    channel = channel,
                    useRuntimeLogoLibrary = useRuntimeLogoLibrary,
                    width = if (isCompact) 34.dp else 42.dp,
                    height = if (isCompact) 16.dp else 18.dp,
                    // Only the focused channel may ask Wikipedia, so the panel costs one
                    // lookup per channel, not one per row.
                    allowWikiLookup = true,
                )
                Text(
                    text = displayChannelName,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = TvTextSecondary,
                        fontSize = if (isCompact) 10.sp else 11.5.sp,
                        lineHeight = 13.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            Text(
                // No programme data means no title. The channel name is a fact; a made-up
                // "Live Stream Broadcast" standing in for a programme is not.
                text = programme?.title ?: NameCleaner.displayName(channel.rawName, cleanChannelNames),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isCompact) 12.sp else 14.sp,
                    lineHeight = if (isCompact) 14.sp else 16.sp,
                    color = TvTextPrimary,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )

            // Gradient progress bar + real percentage
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.5.dp)
                        .drawBehind {
                            val r = CornerRadius(size.height / 2f, size.height / 2f)
                            drawRoundRect(
                                color = Color(0x4094A3B8),
                                cornerRadius = r,
                            )
                            drawRoundRect(
                                brush = TvAccentGradient,
                                size = Size(size.width * progress, size.height),
                                cornerRadius = r,
                            )
                        },
                )
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TvTextSecondary,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 9.5.sp,
                        lineHeight = 11.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Text(
                text = timeRange,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TvTextMuted,
                    fontFeatureSettings = "tnum",
                    fontSize = 9.5.sp,
                    lineHeight = 11.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )

            // The description is only drawn when the EPG actually has one. Filler copy that
            // pretends to know what is on is worse than an empty space.
            if (!description.isNullOrBlank()) Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = TvTextSecondary,
                    fontSize = if (isCompact) 9.5.sp else 10.5.sp,
                    lineHeight = if (isCompact) 11.5.sp else 13.sp,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = if (isCompact) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                SmallBadgePill(
                    text = programme?.rating ?: channel.rating,
                    modifier = Modifier.testTag("preview_badge_rating"),
                )
                SmallBadgePill(
                    text = programme?.audioSpec ?: channel.audioSpec,
                    modifier = Modifier.testTag("preview_badge_audio"),
                )
            }
        }

        // Lead image of the channel's Wikipedia article, when it has one.
        // Never a stand-in picture: no article or no image means no frame at all.
        val imageUrl = wiki?.imageUrl
        if (imageUrl != null) {
            AsyncImage(
                model = imageUrl,
                contentDescription = wiki?.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxHeight()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.dp, TvBorderSubtle, RoundedCornerShape(10.dp))
                    .testTag("preview_wiki_image"),
            )
        }
    }
}

@Composable
fun SmallBadgePill(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(TvPillSurface)
            .border(0.75.dp, TvBorderSubtle, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 1.5.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                color = TvTextSecondary,
                fontSize = 8.5.sp,
                lineHeight = 10.5.sp,
                fontWeight = FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
            softWrap = false,
        )
    }
}
