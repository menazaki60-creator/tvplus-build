package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.NameCleaner
import com.example.ui.components.TvPlusMarkBadge
import com.example.ui.components.tvInteractive
import com.example.ui.components.tvPanelCanvas
import com.example.ui.i18n.tr
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.TvAccentFillSubtle
import com.example.ui.theme.TvAccentGradient
import com.example.ui.theme.TvBackgroundDeep
import com.example.ui.theme.TvBorderMuted
import com.example.ui.theme.TvBorderSubtle
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvDotInactive
import com.example.ui.theme.TvEntertainmentPink
import com.example.ui.theme.TvLiveRed
import com.example.ui.theme.TvMint
import com.example.ui.theme.TvMoviesPurple
import com.example.ui.theme.TvNewsBlue
import com.example.ui.theme.TvPanelDark
import com.example.ui.theme.TvSeriesOrange
import com.example.ui.theme.TvSportsGreen
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import com.example.ui.theme.TvViolet

private const val TOTAL_INTRO_SLIDES = 7

private val RAW_CLEAN_EXAMPLES = listOf(
    "QA: [VIP] Al Jazeera English FHD 1080p #42",
    "US | ABC News Live 4K UHD HEVC - 004",
    "DE - DW English (Backup) 4021",
    "UK: Classic Movies Channel SD 01",
)

@Composable
fun IntroScreen(
    onGetStarted: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var slideIndex by remember { mutableIntStateOf(0) }
    val containerFocus = remember { FocusRequester() }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    LaunchedEffect(Unit) {
        runCatching { containerFocus.requestFocus() }
    }

    BackHandler(enabled = slideIndex > 0) {
        slideIndex -= 1
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("setup_intro_screen")
            .focusRequester(containerFocus)
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.DirectionRight -> {
                            if (isRtl) {
                                if (slideIndex > 0) slideIndex -= 1
                            } else {
                                if (slideIndex < TOTAL_INTRO_SLIDES - 1) slideIndex += 1
                            }
                            true
                        }
                        Key.DirectionLeft -> {
                            if (isRtl) {
                                if (slideIndex < TOTAL_INTRO_SLIDES - 1) slideIndex += 1
                            } else {
                                if (slideIndex > 0) slideIndex -= 1
                            }
                            true
                        }
                        Key.Escape, Key.Back -> {
                            if (slideIndex > 0) {
                                slideIndex -= 1
                                true
                            } else {
                                false
                            }
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .focusable()
            .padding(horizontal = 24.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        val isCompactH = maxHeight < 480.dp
        val cardMaxW = if (isCompactH) 720.dp else 780.dp
        val cardPadH = if (isCompactH) 28.dp else 38.dp
        val cardPadV = if (isCompactH) 18.dp else 28.dp

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = cardMaxW)
                .wrapContentHeight()
                .tvPanelCanvas(
                    cornerRadius = 24.dp,
                    fillColor = TvPanelDark,
                    useGradientBorder = true,
                    showGlow = true,
                    activeBorderWidth = 1.5.dp,
                )
                .padding(horizontal = cardPadH, vertical = cardPadV),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (isCompactH) 12.dp else 18.dp),
        ) {
            if (slideIndex > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TvPlusMarkBadge(
                        modifier = Modifier
                            .height(if (isCompactH) 20.dp else 24.dp)
                            .testTag("intro_header_brand_mark"),
                        cornerRadius = 6.dp,
                    )
                }
            }

            // Slide body — strictly mount ONLY the active slide so zero ghost text or duplicate marks ever appear
            Box(modifier = Modifier.fillMaxWidth()) {
                when (slideIndex) {
                    0 -> IntroWelcomeSlide(compact = isCompactH)
                    1 -> IntroPlaylistsSlide(compact = isCompactH)
                    2 -> IntroGuideSlide(compact = isCompactH)
                    3 -> IntroVodSlide(compact = isCompactH)
                    4 -> IntroMultiViewSlide(compact = isCompactH)
                    5 -> IntroNameCleaningSlide(compact = isCompactH)
                    else -> IntroFinalSlide(compact = isCompactH)
                }
            }

            // Bottom navigation row: Back (optional) | Progress dots | Next / Get Started
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                // Left action: Back on slides > 0, Get Started (skip) on slide 0
                Box(modifier = Modifier.widthIn(min = 128.dp), contentAlignment = Alignment.CenterStart) {
                    when {
                        slideIndex == 0 -> {
                            IntroSecondaryButton(
                                label = tr(R.string.intro_get_started),
                                tag = "intro_skip_get_started_button",
                                compact = isCompactH,
                                onClick = onGetStarted,
                            )
                        }
                        slideIndex > 0 -> {
                            IntroSecondaryButton(
                                label = tr(R.string.back),
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                tag = "intro_back_button",
                                compact = isCompactH,
                                onClick = { slideIndex -= 1 },
                            )
                        }
                    }
                }

                // Progress dot row
                Row(
                    modifier = Modifier.testTag("intro_progress_dots"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeat(TOTAL_INTRO_SLIDES) { idx ->
                        val active = idx == slideIndex
                        Box(
                            modifier = Modifier
                                .testTag("intro_dot_$idx")
                                .size(width = if (active) 24.dp else 8.dp, height = 8.dp)
                                .clip(CircleShape)
                                .then(
                                    if (active) Modifier.background(TvAccentGradient)
                                    else Modifier.background(TvDotInactive.copy(alpha = 0.65f))
                                )
                                .tvInteractive(
                                    focused = false,
                                    focusScale = 1.15f,
                                    onClick = { slideIndex = idx },
                                ),
                        )
                    }
                }

                // Right action: Next on slides 0..5, Get Started on slide 6
                Box(modifier = Modifier.widthIn(min = 128.dp), contentAlignment = Alignment.CenterEnd) {
                    if (slideIndex < TOTAL_INTRO_SLIDES - 1) {
                        IntroPrimaryButton(
                            label = tr(R.string.intro_next),
                            tag = "intro_next_button",
                            compact = isCompactH,
                            onClick = { slideIndex += 1 },
                        )
                    } else {
                        IntroPrimaryButton(
                            label = tr(R.string.intro_get_started),
                            tag = "intro_get_started_button",
                            compact = isCompactH,
                            onClick = onGetStarted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IntroWelcomeSlide(compact: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("intro_slide_0"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
    ) {
        TvPlusMarkBadge(
            modifier = Modifier
                .height(if (compact) 58.dp else 78.dp)
                .testTag("intro_brand_mark"),
            cornerRadius = 16.dp,
        )
        Text(
            text = "TV+",
            style = MaterialTheme.typography.displayMedium.copy(
                fontFamily = OutfitFontFamily,
                fontSize = if (compact) 30.sp else 40.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.sp,
                color = TvTextPrimary,
            ),
            textAlign = TextAlign.Center,
        )
        Text(
            text = tr(R.string.intro_welcome_promise),
            style = MaterialTheme.typography.bodyLarge.copy(
                color = TvTextSecondary,
                fontSize = if (compact) 14.sp else 16.sp,
            ),
            textAlign = TextAlign.Center,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IntroBadgePill(tr(R.string.nav_live_tv), TvLiveRed)
            IntroBadgePill(tr(R.string.intro_pill_epg_guide), TvCyan)
            IntroBadgePill(tr(R.string.intro_pill_movies_series), TvMoviesPurple)
            IntroBadgePill(tr(R.string.intro_pill_multiview), TvMint)
        }
    }
}

@Composable
private fun IntroPlaylistsSlide(compact: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("intro_slide_1"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
    ) {
        IntroSlideHeader(
            badge = tr(R.string.intro_playlists_badge),
            badgeColor = TvCyan,
            title = tr(R.string.intro_playlists_title),
            subtitle = tr(R.string.intro_playlists_sub),
            compact = compact,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            IntroFeatureTile(
                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                tint = TvCyan,
                title = tr(R.string.intro_m3u_title),
                detail = tr(R.string.intro_m3u_detail),
                compact = compact,
                modifier = Modifier.weight(1f),
            )
            IntroFeatureTile(
                icon = Icons.Rounded.Key,
                tint = TvViolet,
                title = tr(R.string.intro_xtream_title),
                detail = tr(R.string.intro_xtream_detail),
                compact = compact,
                modifier = Modifier.weight(1f),
            )
            IntroFeatureTile(
                icon = Icons.Rounded.CloudSync,
                tint = TvMint,
                title = tr(R.string.intro_multi_title),
                detail = tr(R.string.intro_multi_detail),
                compact = compact,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun IntroGuideSlide(compact: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("intro_slide_2"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
    ) {
        IntroSlideHeader(
            badge = tr(R.string.intro_guide_badge),
            badgeColor = TvCyan,
            title = tr(R.string.intro_guide_title),
            subtitle = tr(R.string.intro_guide_sub),
            compact = compact,
        )
        // Mini visual preview of category pills + EPG grid with glowing now-line
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .tvPanelCanvas(
                    cornerRadius = 14.dp,
                    fillColor = TvBackgroundDeep,
                    borderColor = TvBorderSubtle,
                )
                .padding(horizontal = 14.dp, vertical = if (compact) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IntroBadgePill(tr(R.string.cat_all_channels), TvCyan)
                IntroBadgePill(tr(R.string.cat_sports), TvSportsGreen)
                IntroBadgePill(tr(R.string.cat_movies), TvMoviesPurple)
                IntroBadgePill(tr(R.string.cat_news), TvNewsBlue)
                IntroBadgePill(tr(R.string.cat_kids), TvSeriesOrange)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (compact) 74.dp else 96.dp)
                    .drawBehind {
                        val nowX = size.width * 0.56f
                        drawLine(
                            color = TvCyan,
                            start = Offset(nowX, 0f),
                            end = Offset(nowX, size.height),
                            strokeWidth = 2.dp.toPx(),
                        )
                        drawCircle(color = TvCyan, radius = 4.dp.toPx(), center = Offset(nowX, 4.dp.toPx()))
                    },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)) {
                    MiniGuideRow("001 Al Jazeera English", "Inside Story", "9:00 – 10:00 PM", focused = true)
                    MiniGuideRow("002 ABC News Live", "ABC News Live Prime", "8:30 – 11:00 PM", focused = false)
                    MiniGuideRow("003 DW English", "DW News", "9:00 – 9:30 PM", focused = false)
                }
            }
        }
    }
}

@Composable
private fun IntroVodSlide(compact: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("intro_slide_3"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
    ) {
        IntroSlideHeader(
            badge = tr(R.string.intro_vod_badge),
            badgeColor = TvMoviesPurple,
            title = tr(R.string.intro_vod_title),
            subtitle = tr(R.string.intro_vod_sub),
            compact = compact,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val posters = listOf(
                R.drawable.img_hero_solaris to tr(R.string.cat_trending),
                R.drawable.img_card_neon_drift to tr(R.string.cat_scifi),
                R.drawable.img_card_abyssal_deep to tr(R.string.cat_documentary),
                R.drawable.img_card_highland_echo to tr(R.string.cat_drama),
            )
            posters.forEachIndexed { idx, (res, label) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (compact) 86.dp else 112.dp)
                        .tvPanelCanvas(
                            cornerRadius = 12.dp,
                            fillColor = TvSurface,
                            borderColor = TvBorderSubtle,
                            useGradientBorder = idx == 0,
                            showGlow = idx == 0,
                        )
                        .clip(RoundedCornerShape(12.dp)),
                ) {
                    AsyncImage(
                        model = res,
                        contentDescription = label,
                        placeholder = if (LocalInspectionMode.current) painterResource(res) else null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .background(Color(0xCC0B0B0D)),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                            ),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(50.dp))
                .background(TvSurface.copy(alpha = 0.7f))
                .border(1.dp, TvBorderSubtle, RoundedCornerShape(50.dp))
                .padding(horizontal = 14.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = TvCyan, modifier = Modifier.size(14.dp))
            Text(
                text = tr(R.string.intro_vod_search_pill),
                style = MaterialTheme.typography.labelSmall.copy(color = TvTextSecondary),
            )
            Icon(Icons.Rounded.Movie, contentDescription = null, tint = TvMoviesPurple, modifier = Modifier.size(14.dp))
        }
    }
}

@Composable
private fun IntroMultiViewSlide(compact: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("intro_slide_4"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
    ) {
        IntroSlideHeader(
            badge = tr(R.string.intro_mv_badge),
            badgeColor = TvMint,
            title = tr(R.string.intro_mv_title),
            subtitle = tr(R.string.intro_mv_sub),
            compact = compact,
        )
        val previewCells = listOf(
            Triple(R.drawable.img_card_neon_drift, "001", "Al Jazeera English"),
            Triple(R.drawable.img_hero_solaris, "002", "ABC News Live"),
            Triple(R.drawable.img_card_highland_echo, "003", "DW English"),
            Triple(R.drawable.img_card_abyssal_deep, "004", "France 24 English"),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .height(if (compact) 114.dp else 156.dp)
                .tvPanelCanvas(
                    cornerRadius = 14.dp,
                    fillColor = TvBackgroundDeep,
                    borderColor = TvBorderSubtle,
                )
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (r in 0..1) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (c in 0..1) {
                        val slot = r * 2 + c
                        val focused = slot == 0
                        val (thumbRes, chNum, chName) = previewCells[slot]
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("intro_mv_cell_$slot")
                                .tvPanelCanvas(
                                    cornerRadius = 10.dp,
                                    fillColor = TvSurface,
                                    borderColor = TvBorderMuted,
                                    useGradientBorder = focused,
                                    showGlow = focused,
                                )
                                .clip(RoundedCornerShape(10.dp)),
                        ) {
                            AsyncImage(
                                model = thumbRes,
                                contentDescription = "$chNum $chName",
                                placeholder = if (LocalInspectionMode.current) painterResource(thumbRes) else null,
                                error = if (LocalInspectionMode.current) painterResource(thumbRes) else null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(Color(0xCC0B0B0D)),
                            ) {
                                Text(
                                    text = "$chNum  $chName",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = if (compact) 8.5.sp else 9.5.sp,
                                    ),
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (focused) TvLiveRed else TvMint),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IntroNameCleaningSlide(compact: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("intro_slide_5"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
    ) {
        IntroSlideHeader(
            badge = tr(R.string.intro_clean_badge),
            badgeColor = TvMint,
            title = tr(R.string.intro_clean_title),
            subtitle = tr(R.string.intro_clean_sub),
            compact = compact,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Raw column
            Column(
                modifier = Modifier
                    .weight(1f)
                    .tvPanelCanvas(
                        cornerRadius = 12.dp,
                        fillColor = TvBackgroundDeep,
                        borderColor = TvBorderMuted,
                    )
                    .padding(horizontal = 12.dp, vertical = if (compact) 7.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
            ) {
                Text(
                    text = tr(R.string.intro_raw_header),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TvTextMuted,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.7.sp,
                    ),
                )
                RAW_CLEAN_EXAMPLES.forEach { raw ->
                    Text(
                        text = raw,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TvTextSecondary,
                            fontSize = if (compact) 10.5.sp else 11.5.sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = TvCyan,
                modifier = Modifier.size(20.dp),
            )

            // Cleaned column
            Column(
                modifier = Modifier
                    .weight(0.85f)
                    .tvPanelCanvas(
                        cornerRadius = 12.dp,
                        fillBrush = TvAccentFillSubtle,
                        useGradientBorder = true,
                        showGlow = true,
                    )
                    .padding(horizontal = 12.dp, vertical = if (compact) 7.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = TvMint, modifier = Modifier.size(12.dp))
                    Text(
                        text = tr(R.string.intro_clean_header),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TvMint,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            letterSpacing = 0.7.sp,
                        ),
                    )
                }
                RAW_CLEAN_EXAMPLES.forEach { raw ->
                    val cleaned = remember(raw) { NameCleaner.displayName(raw, cleanEnabled = true) }
                    Text(
                        text = cleaned,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = TvTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = if (compact) 10.5.sp else 11.5.sp,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun IntroFinalSlide(compact: Boolean) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("intro_slide_6"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 52.dp else 66.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(TvAccentFillSubtle)
                .border(1.5.dp, TvCyan.copy(alpha = 0.7f), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = TvMint,
                modifier = Modifier.size(if (compact) 28.dp else 36.dp),
            )
        }
        Text(
            text = tr(R.string.intro_final_title),
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = if (compact) 24.sp else 30.sp,
                fontWeight = FontWeight.Bold,
                color = TvTextPrimary,
            ),
            textAlign = TextAlign.Center,
        )
        Text(
            text = tr(R.string.intro_final_sub),
            style = MaterialTheme.typography.bodyLarge.copy(
                color = TvTextSecondary,
                fontSize = if (compact) 13.5.sp else 15.sp,
            ),
            textAlign = TextAlign.Center,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IntroBadgePill("M3U URL", TvCyan)
            IntroBadgePill("Xtream Codes", TvViolet)
            IntroBadgePill(tr(R.string.intro_pill_runtime_logos), TvEntertainmentPink)
        }
    }
}

@Composable
private fun IntroSlideHeader(
    badge: String,
    badgeColor: Color,
    title: String,
    subtitle: String,
    compact: Boolean,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
    ) {
        IntroBadgePill(badge, badgeColor)
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontSize = if (compact) 20.sp else 26.sp,
                fontWeight = FontWeight.Bold,
                color = TvTextPrimary,
            ),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = if (compact) 12.sp else 13.5.sp,
                color = TvTextSecondary,
            ),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun IntroFeatureTile(
    icon: ImageVector,
    tint: Color,
    title: String,
    detail: String,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .tvPanelCanvas(
                cornerRadius = 14.dp,
                fillColor = TvSurface.copy(alpha = 0.6f),
                borderColor = TvBorderSubtle,
            )
            .padding(horizontal = 12.dp, vertical = if (compact) 10.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 28.dp else 34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(tint.copy(alpha = 0.18f))
                .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(if (compact) 16.dp else 18.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                color = TvTextPrimary,
                fontSize = if (compact) 12.sp else 13.5.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall.copy(
                color = TvTextSecondary,
                fontSize = if (compact) 10.5.sp else 11.5.sp,
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MiniGuideRow(
    channel: String,
    title: String,
    time: String,
    focused: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = channel,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (focused) TvCyan else TvTextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            modifier = Modifier.width(74.dp),
            maxLines = 1,
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .tvPanelCanvas(
                    cornerRadius = 7.dp,
                    fillBrush = if (focused) TvAccentFillSubtle else null,
                    fillColor = TvSurface.copy(alpha = 0.55f),
                    borderColor = TvBorderMuted,
                    useGradientBorder = focused,
                    showGlow = focused,
                )
                .padding(horizontal = 8.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TvTextPrimary,
                    fontSize = 10.sp,
                    fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Normal,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = time,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = TvTextMuted,
                    fontSize = 9.sp,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun IntroBadgePill(label: String, accent: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(50.dp))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = TvTextPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            maxLines = 1,
        )
    }
}

@Composable
private fun IntroPrimaryButton(
    label: String,
    tag: String,
    compact: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .height(if (compact) 40.dp else 46.dp)
            .testTag(tag)
            .tvInteractive(
                focused = focused,
                focusScale = 1.04f,
                onFocusChange = { focused = it },
                onClick = onClick,
            )
            .tvPanelCanvas(
                cornerRadius = 12.dp,
                fillBrush = TvAccentGradient,
                useGradientBorder = focused,
                showGlow = true,
            )
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = if (compact) 12.5.sp else 14.sp,
            ),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun IntroSecondaryButton(
    label: String,
    tag: String,
    compact: Boolean,
    icon: ImageVector? = null,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .height(if (compact) 40.dp else 46.dp)
            .testTag(tag)
            .tvInteractive(
                focused = focused,
                focusScale = 1.03f,
                onFocusChange = { focused = it },
                onClick = onClick,
            )
            .tvPanelCanvas(
                cornerRadius = 12.dp,
                fillColor = TvSurface.copy(alpha = 0.65f),
                borderColor = TvBorderSubtle,
                useGradientBorder = focused,
                showGlow = focused,
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TvTextSecondary,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                color = TvTextPrimary,
                fontWeight = FontWeight.Medium,
                fontSize = if (compact) 12.5.sp else 14.sp,
            ),
        )
    }
}
