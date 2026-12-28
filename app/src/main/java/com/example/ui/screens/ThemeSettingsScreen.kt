package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.ThemeConfig
import com.example.data.ThemePresets
import com.example.ui.components.TvMarkBackground
import com.example.ui.components.TvPlusMarkBadge
import com.example.ui.components.tvInteractive
import com.example.ui.components.tvPanelCanvas
import com.example.ui.i18n.tr
import com.example.ui.theme.TvAccentFillSubtle
import com.example.ui.theme.TvBorderMuted
import com.example.ui.theme.TvBorderSubtle
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvFocusGlow
import com.example.ui.theme.TvPanelDark
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import kotlin.math.roundToInt

private val ACCENT_SWATCHES = listOf(
    0xFFE11D2EL to 0xFFE11D2EL, // Crimson (default)
    0xFF3B82F6L to 0xFF3B82F6L, // Blue
    0xFFDC2626L to 0xFFDC2626L, // Deep Scarlet
    0xFF22C55EL to 0xFF22C55EL, // Emerald
    0xFFA855F7L to 0xFFA855F7L, // Purple
    0xFFF97316L to 0xFFF97316L, // Amber Orange
    0xFFEC4899L to 0xFFEC4899L, // Pink
)

private val BACKGROUND_SWATCHES = listOf(
    0xFF0B0B0DL, // Flat dark background (default)
    0xFFF4F5F7L, // Crisp Light (Crimson Light default)
    0xFF050507L, // Deep Charcoal
    0xFFEAECEFL, // Soft Cool Gray
    0xFF140D12L, // Obsidian Wine
    0xFFFAF8F9L, // Warm Paper
)

private val PANEL_SWATCHES = listOf(
    0xFF1B1B20L, // Flat dark card & row fill (default)
    0xFFFFFFFFL, // Pure White (Crimson Light default)
    0xFF151519L, // Rail Slate
    0xFFF8FAFCL, // Frost Light
    0xFF24242AL, // Graphite
    0xFFF1F5F9L, // Soft Slate Light
)

private val GLOW_SWATCHES = listOf(
    0xFFE11D2EL, // Crimson (default)
    0xFF9F1239L, // Deep Rose
    0xFF818CF8L, // Soft Violet
    0xFF34D399L, // Mint
    0xFFFBBF24L, // Gold
    0xFFF472B6L, // Neon Rose
)

@Composable
fun ThemeSettingsScreen(
    theme: ThemeConfig,
    onUpdateTheme: (ThemeConfig) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("theme_settings_screen"),
        contentAlignment = Alignment.Center,
    ) {
        val isUltraShortH = maxHeight < 400.dp
        val isCompactH = maxHeight < 540.dp

        val cardPadH = if (isCompactH) 16.dp else 24.dp
        val cardPadV = when {
            isUltraShortH -> 6.dp
            isCompactH -> 10.dp
            else -> 16.dp
        }
        val gap = when {
            isUltraShortH -> 4.dp
            isCompactH -> 6.dp
            else -> 10.dp
        }
        val swatchSize = when {
            isUltraShortH -> 20.dp
            isCompactH -> 24.dp
            else -> 28.dp
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .testTag("theme_settings_card")
                .tvPanelCanvas(
                    cornerRadius = 18.dp,
                    fillColor = TvPanelDark,
                    borderColor = TvBorderSubtle,
                )
                .padding(horizontal = cardPadH, vertical = cardPadV),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(if (isUltraShortH) 30.dp else if (isCompactH) 34.dp else 40.dp)
                            .testTag("theme_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = tr(R.string.cd_back_to_settings),
                            tint = TvTextPrimary,
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        tint = TvCyan,
                        modifier = Modifier.size(if (isCompactH) 18.dp else 23.dp),
                    )
                    Text(
                        text = tr(R.string.theme_title),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = if (isUltraShortH) 15.sp else if (isCompactH) 16.5.sp else 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = TvTextPrimary,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
                Text(
                    text = tr(R.string.theme_live_hint),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TvTextMuted,
                        fontSize = if (isCompactH) 10.5.sp else 12.sp,
                    ),
                )
            }

            HorizontalDivider(color = TvBorderMuted, thickness = 1.dp)

            // Three presets: Crimson Dark (default), Crimson Light, and Blue
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(if (isCompactH) 8.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tr(R.string.theme_presets),
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TvTextSecondary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        fontSize = if (isCompactH) 9.5.sp else 11.sp,
                    ),
                    modifier = Modifier.width(if (isCompactH) 82.dp else 120.dp),
                )
                PresetPillCard(
                    tag = "theme_preset_crimson",
                    title = tr(R.string.theme_preset_crimson),
                    subtitle = tr(R.string.theme_preset_crimson_sub),
                    accentColor = Color(ThemePresets.CRIMSON_DARK.accentArgb.toInt()),
                    panelColor = Color(ThemePresets.CRIMSON_DARK.panelArgb.toInt()),
                    selected = theme.presetId == ThemePresets.CRIMSON_DARK.presetId,
                    compact = isCompactH,
                    onClick = { onUpdateTheme(ThemePresets.CRIMSON_DARK) },
                    modifier = Modifier.weight(1f),
                )
                PresetPillCard(
                    tag = "theme_preset_crimson_light",
                    title = tr(R.string.theme_preset_crimson_light),
                    subtitle = tr(R.string.theme_preset_crimson_light_sub),
                    accentColor = Color(ThemePresets.CRIMSON_LIGHT.accentArgb.toInt()),
                    panelColor = Color(ThemePresets.CRIMSON_LIGHT.panelArgb.toInt()),
                    selected = theme.presetId == ThemePresets.CRIMSON_LIGHT.presetId,
                    compact = isCompactH,
                    onClick = { onUpdateTheme(ThemePresets.CRIMSON_LIGHT) },
                    modifier = Modifier.weight(1f),
                )
                PresetPillCard(
                    tag = "theme_preset_blue",
                    title = tr(R.string.theme_preset_blue),
                    subtitle = tr(R.string.theme_preset_blue_sub),
                    accentColor = Color(ThemePresets.BLUE.accentArgb.toInt()),
                    panelColor = Color(ThemePresets.BLUE.panelArgb.toInt()),
                    selected = theme.presetId == ThemePresets.BLUE.presetId,
                    compact = isCompactH,
                    onClick = { onUpdateTheme(ThemePresets.BLUE) },
                    modifier = Modifier.weight(1f),
                )
            }

            HorizontalDivider(color = TvBorderMuted, thickness = 0.75.dp)

            // Accent colour swatches
            SwatchSelectorRow(
                label = tr(R.string.theme_accent),
                tagPrefix = "swatch_accent",
                colors = ACCENT_SWATCHES.map { it.first },
                selectedArgb = theme.accentArgb,
                swatchSize = swatchSize,
                compact = isCompactH,
                onSelect = { argb ->
                    val pair = ACCENT_SWATCHES.firstOrNull { it.first == argb }
                    onUpdateTheme(
                        theme.copy(
                            presetId = "custom",
                            accentArgb = argb,
                            secondaryAccentArgb = pair?.second ?: theme.secondaryAccentArgb,
                        ),
                    )
                },
            )

            // Background colour swatches
            SwatchSelectorRow(
                label = tr(R.string.theme_background),
                tagPrefix = "swatch_bg",
                colors = BACKGROUND_SWATCHES,
                selectedArgb = theme.backgroundArgb,
                swatchSize = swatchSize,
                compact = isCompactH,
                onSelect = { argb ->
                    onUpdateTheme(theme.copy(presetId = "custom", backgroundArgb = argb))
                },
            )

            // Panel colour swatches
            SwatchSelectorRow(
                label = tr(R.string.theme_panel),
                tagPrefix = "swatch_panel",
                colors = PANEL_SWATCHES,
                selectedArgb = theme.panelArgb,
                swatchSize = swatchSize,
                compact = isCompactH,
                onSelect = { argb ->
                    onUpdateTheme(theme.copy(presetId = "custom", panelArgb = argb))
                },
            )

            // Focus glow colour swatches
            SwatchSelectorRow(
                label = tr(R.string.theme_glow),
                tagPrefix = "swatch_glow",
                colors = GLOW_SWATCHES,
                selectedArgb = theme.focusGlowArgb,
                swatchSize = swatchSize,
                compact = isCompactH,
                onSelect = { argb ->
                    onUpdateTheme(theme.copy(presetId = "custom", focusGlowArgb = argb))
                },
            )

            // Compact Canvas Transparency Slider (never overflows 28..32dp layout bounds into panels below)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("theme_transparency_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = tr(R.string.theme_transparency),
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = TvTextPrimary,
                        fontSize = if (isCompactH) 12.sp else 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    modifier = Modifier.width(if (isCompactH) 130.dp else 160.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                CompactThemeSlider(
                    value = theme.panelAlpha,
                    min = 0.45f,
                    max = 1.0f,
                    height = if (isUltraShortH) 22.dp else if (isCompactH) 26.dp else 30.dp,
                    onValueChange = { next ->
                        onUpdateTheme(theme.copy(presetId = "custom", panelAlpha = next.coerceIn(0.45f, 1.0f)))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_transparency_slider"),
                )
                val opacityPct = (theme.panelAlpha * 100f).roundToInt()
                Text(
                    text = "$opacityPct%",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = TvCyan,
                        fontFeatureSettings = "tnum",
                        fontSize = if (isCompactH) 11.5.sp else 13.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    modifier = Modifier.width(42.dp),
                )
            }

            // Bottom preview bar + Launcher Assets (generous vertical room so label is never clipped)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("theme_assets_panel")
                    .tvPanelCanvas(
                        cornerRadius = 11.dp,
                        fillBrush = TvAccentFillSubtle,
                        useGradientBorder = true,
                        showGlow = true,
                        glowColorA = TvFocusGlow,
                    )
                    .padding(horizontal = 12.dp, vertical = if (isUltraShortH) 6.dp else 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = tr(R.string.theme_assets_label),
                        modifier = Modifier.testTag("theme_assets_label"),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TvCyan,
                            fontSize = if (isUltraShortH) 10.sp else 11.5.sp,
                            lineHeight = if (isUltraShortH) 12.sp else 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = tr(R.string.theme_preview_bar),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = TvTextPrimary,
                            fontSize = if (isUltraShortH) 9.5.sp else 11.sp,
                            lineHeight = if (isUltraShortH) 11.5.sp else 13.sp,
                            fontWeight = FontWeight.Medium,
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(if (isCompactH) 8.dp else 12.dp),
                    modifier = Modifier.testTag("launcher_assets_preview"),
                ) {
                    val iconPreviewSize = when {
                        isUltraShortH -> 34.dp
                        isCompactH -> 38.dp
                        else -> 48.dp
                    }
                    val bannerPreviewH = iconPreviewSize
                    // Rounded square launcher icon (fixed brand #0B0B0D)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(iconPreviewSize)
                                .clip(RoundedCornerShape(if (isCompactH) 8.dp else 11.dp))
                                .background(TvMarkBackground)
                                .border(0.75.dp, TvBorderSubtle, RoundedCornerShape(if (isCompactH) 8.dp else 11.dp))
                                .padding(if (isCompactH) 4.dp else 6.dp)
                                .testTag("preview_launcher_icon_square"),
                            contentAlignment = Alignment.Center,
                        ) {
                            TvPlusMarkBadge(
                                modifier = Modifier.fillMaxWidth(),
                                showBorder = false,
                                fixedBrandAssets = true,
                                cornerRadius = 0.dp,
                            )
                        }
                        if (!isCompactH) {
                            Text(
                                text = tr(R.string.theme_asset_square),
                                style = MaterialTheme.typography.labelSmall.copy(color = TvTextSecondary, fontSize = 9.sp),
                            )
                        }
                    }
                    // Adaptive round mask icon preview
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(iconPreviewSize)
                                .clip(CircleShape)
                                .background(TvMarkBackground)
                                .border(0.75.dp, TvBorderSubtle, CircleShape)
                                .padding(if (isCompactH) 5.dp else 7.dp)
                                .testTag("preview_launcher_icon_round"),
                            contentAlignment = Alignment.Center,
                        ) {
                            TvPlusMarkBadge(
                                modifier = Modifier.fillMaxWidth(),
                                showBorder = false,
                                fixedBrandAssets = true,
                                cornerRadius = 0.dp,
                            )
                        }
                        if (!isCompactH) {
                            Text(
                                text = tr(R.string.theme_asset_round),
                                style = MaterialTheme.typography.labelSmall.copy(color = TvTextSecondary, fontSize = 9.sp),
                            )
                        }
                    }
                    // Standard 320×180 Android TV Leanback banner preview
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .height(bannerPreviewH)
                                .aspectRatio(320f / 180f, matchHeightConstraintsFirst = true)
                                .clip(RoundedCornerShape(if (isCompactH) 5.dp else 7.dp))
                                .background(TvMarkBackground)
                                .border(0.75.dp, TvBorderSubtle, RoundedCornerShape(if (isCompactH) 5.dp else 7.dp))
                                .padding(horizontal = if (isCompactH) 7.dp else 10.dp)
                                .testTag("preview_tv_banner"),
                            contentAlignment = Alignment.Center,
                        ) {
                            TvPlusMarkBadge(
                                modifier = Modifier.fillMaxWidth(),
                                showBorder = false,
                                fixedBrandAssets = true,
                                cornerRadius = 0.dp,
                            )
                        }
                        if (!isCompactH) {
                            Text(
                                text = tr(R.string.theme_asset_banner),
                                style = MaterialTheme.typography.labelSmall.copy(color = TvTextSecondary, fontSize = 9.sp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactThemeSlider(
    value: Float,
    min: Float,
    max: Float,
    height: Dp,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeColor = TvCyan
    val trackBg = TvBorderSubtle
    val thumbCore = TvSurface
    val fraction = ((value - min) / (max - min)).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .height(height)
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = value,
                    range = min..max,
                )
            }
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.DirectionLeft -> {
                            onValueChange((value - 0.05f).coerceIn(min, max))
                            true
                        }
                        Key.DirectionRight -> {
                            onValueChange((value + 0.05f).coerceIn(min, max))
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .pointerInput(min, max) {
                detectTapGestures { offset ->
                    val f = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onValueChange(min + f * (max - min))
                }
            }
            .pointerInput(min, max) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    val f = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onValueChange(min + f * (max - min))
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val trackH = 5.dp.toPx()
            val cy = size.height / 2f
            val corner = CornerRadius(trackH / 2f, trackH / 2f)
            val thumbR = (size.height * 0.36f).coerceIn(6.dp.toPx(), 9.dp.toPx())
            val travelW = (size.width - thumbR * 2f).coerceAtLeast(1f)
            val cx = thumbR + travelW * fraction

            drawRoundRect(
                color = trackBg,
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(size.width, trackH),
                cornerRadius = corner,
            )
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(0f, cy - trackH / 2f),
                size = Size(cx.coerceAtLeast(trackH), trackH),
                cornerRadius = corner,
            )
            drawCircle(
                color = activeColor,
                radius = thumbR,
                center = Offset(cx, cy),
            )
            drawCircle(
                color = thumbCore,
                radius = thumbR * 0.45f,
                center = Offset(cx, cy),
            )
        }
    }
}

@Composable
private fun PresetPillCard(
    tag: String,
    title: String,
    subtitle: String,
    accentColor: Color,
    panelColor: Color,
    selected: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val active = selected || focused
    Row(
        modifier = modifier
            .testTag(tag)
            .tvInteractive(
                focused = focused,
                focusScale = 1.015f,
                onFocusChange = { focused = it },
                onClick = onClick,
            )
            .tvPanelCanvas(
                cornerRadius = 11.dp,
                fillBrush = if (active) TvAccentFillSubtle else null,
                fillColor = TvSurface.copy(alpha = 0.55f),
                borderColor = TvBorderSubtle,
                useGradientBorder = active,
                showGlow = active,
            )
            .padding(horizontal = 10.dp, vertical = if (compact) 5.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 20.dp else 26.dp)
                .clip(CircleShape)
                .background(panelColor)
                .border(2.5.dp, accentColor, CircleShape),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = TvTextPrimary,
                    fontSize = if (compact) 11.5.sp else 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!compact) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = TvTextMuted,
                        fontSize = 10.sp,
                        platformStyle = PlatformTextStyle(includeFontPadding = false),
                    ),
                    maxLines = 1,
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = tr(R.string.cd_selected_preset),
                tint = TvCyan,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun SwatchSelectorRow(
    label: String,
    tagPrefix: String,
    colors: List<Long>,
    selectedArgb: Long,
    swatchSize: Dp,
    compact: Boolean,
    onSelect: (Long) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                color = TvTextPrimary,
                fontSize = if (compact) 11.5.sp else 13.5.sp,
                fontWeight = FontWeight.Medium,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            modifier = Modifier.width(if (compact) 130.dp else 160.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            colors.forEachIndexed { idx, argb ->
                val color = Color(argb.toInt())
                val selected = argb == selectedArgb
                var focused by remember { mutableStateOf(false) }
                val selectionContrast = if (color.luminance() > 0.5f) Color(0xFF0F172A) else Color.White
                Box(
                    modifier = Modifier
                        .size(swatchSize)
                        .testTag("${tagPrefix}_$idx")
                        .tvInteractive(
                            focused = focused,
                            focusScale = 1.12f,
                            onFocusChange = { focused = it },
                            onClick = { onSelect(argb) },
                        )
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (selected || focused) 2.5.dp else 1.dp,
                            color = if (selected) selectionContrast else if (focused) TvCyan else TvBorderSubtle,
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Box(
                            modifier = Modifier
                                .size(if (compact) 6.dp else 8.dp)
                                .clip(CircleShape)
                                .background(selectionContrast),
                        )
                    }
                }
            }
        }
    }
}
