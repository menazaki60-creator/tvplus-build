package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.i18n.tr
import com.example.ui.theme.TvAccentFillSubtle
import com.example.ui.theme.TvBorderMuted
import com.example.ui.theme.TvBorderSubtle
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvFocusGlowGradient
import com.example.ui.theme.TvIsLightTheme
import com.example.ui.theme.TvLiveRed
import com.example.ui.theme.TvPanelDark
import com.example.ui.theme.TvPillSurface
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import com.example.ui.theme.TvThemeController
import com.example.ui.theme.TvViolet

@Immutable
data class OptionMenuItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val selected: Boolean = false,
    val trailingPill: String? = null,
    val trailingPillAccent: Color? = null,
)

/**
 * Exact 7-row channel options menu matching the reference specification:
 * 1. Programme info row
 * 2. Favourite (with star + state pill on right)
 * 3. Record (circle icon + optional REC pill)
 * 4. Multi-view (grid icon)
 * 5. Mute (speaker icon)
 * 6. Restart / From the start (clock icon)
 * 7. Settings (gear icon)
 */
@Composable
fun rememberChannelOptionsItems(
    programmeTitle: String,
    isFavorite: Boolean,
    isRecording: Boolean,
    isMuted: Boolean,
    isMultiView: Boolean,
): List<OptionMenuItem> {
    val fallbackBroadcast = tr(R.string.live_broadcast)
    val labelFav = tr(R.string.opt_favourite)
    val labelOn = tr(R.string.on)
    val labelOff = tr(R.string.off)
    val labelRec = tr(if (isRecording) R.string.opt_recording else R.string.opt_record)
    val recBadge = tr(R.string.rec_badge)
    val labelMv = tr(if (isMultiView) R.string.opt_single_view else R.string.opt_multiview)
    val labelMute = tr(if (isMuted) R.string.opt_unmute else R.string.opt_mute)
    val labelRestart = tr(R.string.opt_from_start)
    val labelSettings = tr(R.string.opt_settings)
    return remember(
        programmeTitle,
        isFavorite,
        isRecording,
        isMuted,
        isMultiView,
        fallbackBroadcast,
        labelFav,
        labelOn,
        labelOff,
        labelRec,
        recBadge,
        labelMv,
        labelMute,
        labelRestart,
        labelSettings,
    ) {
        listOf(
            OptionMenuItem(
                id = "info",
                label = programmeTitle.ifBlank { fallbackBroadcast },
                icon = Icons.AutoMirrored.Outlined.Article,
            ),
            OptionMenuItem(
                id = "favorite",
                label = labelFav,
                icon = Icons.Rounded.Star,
                trailingPill = if (isFavorite) labelOn else labelOff,
                trailingPillAccent = if (isFavorite) TvCyan else null,
            ),
            OptionMenuItem(
                id = "record",
                label = labelRec,
                icon = Icons.Rounded.RadioButtonChecked,
                trailingPill = if (isRecording) recBadge else null,
                trailingPillAccent = if (isRecording) TvLiveRed else null,
            ),
            OptionMenuItem(
                id = "multiview",
                label = labelMv,
                icon = Icons.Rounded.GridView,
            ),
            OptionMenuItem(
                id = "mute",
                label = labelMute,
                icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
            ),
            OptionMenuItem(
                id = "restart",
                label = labelRestart,
                icon = Icons.Rounded.History,
            ),
            OptionMenuItem(
                id = "settings",
                label = labelSettings,
                icon = Icons.Rounded.Settings,
            ),
        )
    }
}

fun buildChannelOptionsItems(
    programmeTitle: String,
    isFavorite: Boolean,
    isRecording: Boolean,
    isMuted: Boolean,
    isMultiView: Boolean,
): List<OptionMenuItem> = listOf(
    OptionMenuItem(
        id = "info",
        label = programmeTitle.ifBlank { "Live Broadcast" },
        icon = Icons.AutoMirrored.Outlined.Article,
    ),
    OptionMenuItem(
        id = "favorite",
        label = "Favourite",
        icon = Icons.Rounded.Star,
        trailingPill = if (isFavorite) "On" else "Off",
        trailingPillAccent = if (isFavorite) TvCyan else null,
    ),
    OptionMenuItem(
        id = "record",
        label = if (isRecording) "Recording" else "Record",
        icon = Icons.Rounded.RadioButtonChecked,
        trailingPill = if (isRecording) "REC" else null,
        trailingPillAccent = if (isRecording) TvLiveRed else null,
    ),
    OptionMenuItem(
        id = "multiview",
        label = if (isMultiView) "Single View" else "Multi-view",
        icon = Icons.Rounded.GridView,
    ),
    OptionMenuItem(
        id = "mute",
        label = if (isMuted) "Unmute" else "Mute",
        icon = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
    ),
    OptionMenuItem(
        id = "restart",
        label = "From the start",
        icon = Icons.Rounded.History,
    ),
    OptionMenuItem(
        id = "settings",
        label = "Settings",
        icon = Icons.Rounded.Settings,
    ),
)

private val OptionsPanelBg: Color get() = TvPanelDark
private val OptionsPanelBorder: Color get() = TvBorderSubtle
private val OptionsDivider: Color get() = TvBorderMuted
private val OptionsFocusedFill: Brush get() = TvAccentFillSubtle
private val OptionsFocusedBorder: Brush get() = TvFocusGlowGradient

/**
 * Floating rounded dark blue-black channel options panel matching the reference image:
 * - Zero scrolling: sizes strictly to its content and fits all 7 rows at once on both
 *   the tighter ~2.22:1 preview frame and full 16:9 TV screens
 * - Opens with focus on the first row; closes on Back or Escape
 */
@Composable
fun OptionsMenuPanel(
    items: List<OptionMenuItem>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
) {
    var activeIndex by remember(items.size) { mutableIntStateOf(0) }
    val rowRequesters = remember(items.size) { List(items.size) { FocusRequester() } }

    LaunchedEffect(items.size) {
        if (rowRequesters.isNotEmpty()) {
            activeIndex = 0
            runCatching { rowRequesters[0].requestFocus() }
        }
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.CenterEnd,
    ) {
        val isCompactH = maxHeight < 460.dp
        val isUltraShortH = maxHeight < 340.dp
        val panelWidth = (maxWidth * 0.33f).coerceIn(250.dp, 320.dp)
        val panelPadV = when {
            isUltraShortH -> 6.dp
            isCompactH -> 8.dp
            else -> 10.dp
        }
        val rowPadV = when {
            isUltraShortH -> 5.dp
            isCompactH -> 7.dp
            else -> 11.dp
        }
        val rowGap = if (isCompactH) 1.dp else 2.dp
        val iconSize = if (isCompactH) 18.dp else 20.dp
        val textSize = if (isCompactH) 12.5.sp else 13.5.sp

        Column(
            modifier = Modifier
                .width(panelWidth)
                .wrapContentHeight()
                .testTag("channel_options_panel")
                .onKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown) {
                        when (event.key) {
                            Key.Escape, Key.Back -> {
                                onDismiss?.invoke()
                                true
                            }
                            Key.DirectionDown -> {
                                if (activeIndex < items.lastIndex) {
                                    activeIndex += 1
                                    runCatching { rowRequesters[activeIndex].requestFocus() }
                                }
                                true
                            }
                            Key.DirectionUp -> {
                                if (activeIndex > 0) {
                                    activeIndex -= 1
                                    runCatching { rowRequesters[activeIndex].requestFocus() }
                                }
                                true
                            }
                            else -> false
                        }
                    } else {
                        false
                    }
                }
                .drawBehind {
                    val r = 20.dp.toPx()
                    val cr = CornerRadius(r, r)
                    // Soft ambient elevation shadow
                    drawRoundRect(
                        color = if (TvIsLightTheme) Color(0x200F172A) else Color(0x66020617),
                        topLeft = Offset(-2.dp.toPx(), 6.dp.toPx()),
                        size = Size(size.width + 4.dp.toPx(), size.height + 4.dp.toPx()),
                        cornerRadius = CornerRadius(r + 2.dp.toPx(), r + 2.dp.toPx()),
                    )
                    drawRoundRect(color = OptionsPanelBg, cornerRadius = cr)
                    drawRoundRect(
                        color = OptionsPanelBorder,
                        cornerRadius = cr,
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
                .padding(vertical = panelPadV, horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(rowGap),
        ) {
            items.forEachIndexed { index, item ->
                val isFocusedRow = index == activeIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("option_row_${item.id}")
                        .focusRequester(rowRequesters[index])
                        .onFocusChanged { state ->
                            if (state.isFocused) activeIndex = index
                        }
                        .tvInteractive(
                            focused = isFocusedRow,
                            focusScale = 1.015f,
                            onFocusChange = { if (it) activeIndex = index },
                            onClick = {
                                activeIndex = index
                                onSelect(item.id)
                            },
                        )
                        .drawBehind {
                            if (isFocusedRow) {
                                val r = 50.dp.toPx()
                                val cr = CornerRadius(r, r)
                                // Soft outer neon glow
                                drawRoundRect(
                                    brush = OptionsFocusedBorder,
                                    topLeft = Offset(-2.dp.toPx(), -2.dp.toPx()),
                                    size = Size(size.width + 4.dp.toPx(), size.height + 4.dp.toPx()),
                                    cornerRadius = CornerRadius(r + 2.dp.toPx(), r + 2.dp.toPx()),
                                    alpha = 0.24f,
                                    style = Stroke(width = 5.dp.toPx()),
                                )
                                // Gradient pill fill
                                drawRoundRect(brush = OptionsFocusedFill, cornerRadius = cr)
                                // Thin light gradient border
                                drawRoundRect(
                                    brush = OptionsFocusedBorder,
                                    cornerRadius = cr,
                                    style = Stroke(width = 1.25.dp.toPx()),
                                )
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = rowPadV),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = if (isFocusedRow) TvCyan else TvTextMuted,
                        modifier = Modifier.size(iconSize),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = textSize,
                            fontWeight = if (isFocusedRow) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isFocusedRow) TvTextPrimary else TvTextSecondary,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    item.trailingPill?.let { pillText ->
                        Spacer(modifier = Modifier.width(8.dp))
                        val pillAccent = item.trailingPillAccent
                        Box(
                            modifier = Modifier
                                .testTag("option_pill_${item.id}")
                                .clip(RoundedCornerShape(50.dp))
                                .background(
                                    when {
                                        pillAccent != null -> pillAccent.copy(alpha = 0.90f)
                                        isFocusedRow -> TvPillSurface
                                        else -> TvPillSurface
                                    }
                                )
                                .border(
                                    width = 0.75.dp,
                                    color = when {
                                        pillAccent != null -> pillAccent
                                        isFocusedRow -> TvBorderSubtle
                                        else -> TvBorderMuted
                                    },
                                    shape = RoundedCornerShape(50.dp),
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = pillText,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = when {
                                        pillAccent != null -> Color.White
                                        isFocusedRow -> TvTextPrimary
                                        else -> TvTextSecondary
                                    },
                                ),
                                maxLines = 1,
                            )
                        }
                    }
                }
                if (index < items.lastIndex && !isFocusedRow && index + 1 != activeIndex) {
                    HorizontalDivider(
                        color = OptionsDivider,
                        thickness = 0.75.dp,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        }
    }
}
