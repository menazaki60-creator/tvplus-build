package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.NavTab
import com.example.ui.i18n.localizedNavLabel
import com.example.ui.i18n.tr
import com.example.ui.theme.TvBorderMuted
import com.example.ui.theme.TvBorderSubtle
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvPillSurface
import com.example.ui.theme.TvRailBackground
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary

@Composable
fun IconRail(
    activeTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier,
    // Wide enough for the longest label at the real font size. The design's 180px is measured on
    // a 1344 artboard and does not survive being applied to a 1920 canvas: the labels clipped.
    railWidth: Dp = 339.dp,
) {
    var expanded by remember { mutableStateOf(false) }
    // The rail is a column of six focusable rows: search, four tabs, settings. Focus is moved here
    // by index so DOWN at the bottom stops at Settings instead of falling into the channel list,
    // which used to happen and started a channel instead of opening Settings.
    val railFocus = remember { List(6) { FocusRequester() } }
    var railIndex by remember { mutableIntStateOf(-1) }
    BoxWithConstraints(
        modifier = modifier
            .width(if (expanded) railWidth else 86.dp)
            .onFocusChanged { expanded = it.hasFocus }
            .fillMaxHeight()
            .testTag("icon_rail_container")
            .tvPanelCanvas(
                cornerRadius = 16.dp,
                fillColor = TvRailBackground,
                borderColor = TvBorderSubtle,
            ),
    ) {
        val isUltraCompact = maxHeight < 370.dp
        val isCompact = maxHeight < 460.dp

        val railPadV: Dp = when {
            isUltraCompact -> 6.dp
            isCompact -> 8.dp
            else -> 16.dp
        }
        val topBtnSize: Dp = if (isCompact) 34.dp else 40.dp
        val itemHeight: Dp = if (isUltraCompact) 40.dp else 43.dp
        val itemGap: Dp = if (isUltraCompact) 6.dp else 20.dp // 43 + 20 = 63dp pitch
        val dividerGap: Dp = if (isCompact) 5.dp else 12.dp

        Column(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .padding(vertical = railPadV, horizontal = 12.dp)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown || railIndex < 0) return@onPreviewKeyEvent false
                    when (event.key) {
                        // Inside the rail, up and down stay inside the rail. At the ends they are
                        // swallowed rather than handed to the content, which is what used to steal
                        // the focus and open a channel.
                        Key.DirectionDown -> {
                            val next = (railIndex + 1).coerceAtMost(railFocus.lastIndex)
                            if (next != railIndex) runCatching { railFocus[next].requestFocus() }
                            true
                        }
                        Key.DirectionUp -> {
                            val prev = (railIndex - 1).coerceAtLeast(0)
                            if (prev != railIndex) runCatching { railFocus[prev].requestFocus() }
                            true
                        }
                        else -> false
                    }
                },
            horizontalAlignment = Alignment.Start,
        ) {
            // Search sits at the top of the rail; the profile circle that used to share this
            // row did nothing when pressed, so it is gone rather than left as a hole.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                var searchFocused by remember { mutableStateOf(false) }
                val searchCd = tr(R.string.cd_search)
                Box(
                    modifier = Modifier
                        .size(topBtnSize)
                        .testTag("rail_search_button")
                        .semantics { contentDescription = searchCd }
                        .focusRequester(railFocus[0])
                        .tvInteractive(
                            focused = searchFocused,
                            focusScale = 1.05f,
                            onFocusChange = {
                                searchFocused = it
                                if (it) railIndex = 0
                            },
                            onClick = onOpenSearch,
                        )
                        .tvPanelCanvas(
                            cornerRadius = 10.dp,
                            fillColor = TvSurface,
                            borderColor = if (searchFocused) TvCyan else TvBorderSubtle,
                            borderWidth = if (searchFocused) 1.5.dp else 1.dp,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = if (searchFocused) TvCyan else TvTextPrimary,
                        modifier = Modifier.size(if (isCompact) 18.dp else 20.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(dividerGap))
            HorizontalDivider(
                modifier = Modifier.fillMaxWidth(),
                thickness = 1.dp,
                color = TvBorderMuted,
            )
            Spacer(modifier = Modifier.height(dividerGap))

            // Primary TV+ destinations: 52dp tall at 64dp pitch, icons beside labels
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(itemGap),
            ) {
                RailNavItem(
                    focusRequester = railFocus[1],
                    onFocused = { railIndex = 1 },
                    tab = NavTab.LIVE_TV,
                    icon = Icons.Rounded.LiveTv,
                    accentColor = TvTextSecondary,
                    active = activeTab == NavTab.LIVE_TV,
                    expanded = expanded,
                    itemHeight = itemHeight,
                    onClick = { onSelectTab(NavTab.LIVE_TV) },
                )
                RailNavItem(
                    focusRequester = railFocus[2],
                    onFocused = { railIndex = 2 },
                    tab = NavTab.GUIDE,
                    icon = Icons.AutoMirrored.Rounded.ViewList,
                    accentColor = TvTextSecondary,
                    active = activeTab == NavTab.GUIDE,
                    expanded = expanded,
                    itemHeight = itemHeight,
                    onClick = { onSelectTab(NavTab.GUIDE) },
                )
                RailNavItem(
                    focusRequester = railFocus[3],
                    onFocused = { railIndex = 3 },
                    tab = NavTab.MOVIES,
                    icon = Icons.Rounded.Movie,
                    accentColor = TvTextSecondary,
                    active = activeTab == NavTab.MOVIES,
                    expanded = expanded,
                    itemHeight = itemHeight,
                    onClick = { onSelectTab(NavTab.MOVIES) },
                )
                RailNavItem(
                    focusRequester = railFocus[4],
                    onFocused = { railIndex = 4 },
                    tab = NavTab.SERIES,
                    icon = Icons.Rounded.Tv,
                    accentColor = TvTextSecondary,
                    active = activeTab == NavTab.SERIES,
                    expanded = expanded,
                    itemHeight = itemHeight,
                    onClick = { onSelectTab(NavTab.SERIES) },
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Settings pinned at bottom, matching 52dp height
            RailNavItem(
                focusRequester = railFocus[5],
                onFocused = { railIndex = 5 },
                tab = NavTab.SETTINGS,
                icon = Icons.Rounded.Settings,
                accentColor = TvTextSecondary,
                active = activeTab == NavTab.SETTINGS,
                expanded = expanded,
                itemHeight = itemHeight,
                onClick = { onSelectTab(NavTab.SETTINGS) },
            )
        }
    }
}

@Composable
private fun RailNavItem(
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    tab: NavTab,
    icon: ImageVector,
    accentColor: Color,
    active: Boolean,
    expanded: Boolean,
    itemHeight: Dp,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val navLabel = localizedNavLabel(tab)
    val fillColor = when {
        active -> TvCyan
        focused -> TvSurface
        else -> Color.Transparent
    }
    val borderColor = when {
        active && focused -> Color.White
        active -> TvCyan
        focused -> TvCyan
        else -> Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(itemHeight)
            .testTag("rail_tab_${tab.name.lowercase()}")
            .semantics { contentDescription = navLabel }
            .focusRequester(focusRequester)
            .tvInteractive(
                focused = focused,
                focusScale = 1.02f,
                onFocusChange = {
                    focused = it
                    if (it) onFocused()
                },
                onClick = onClick,
            )
            .tvPanelCanvas(
                cornerRadius = 12.dp,
                fillColor = fillColor,
                borderColor = borderColor,
                borderWidth = if (focused) 1.5.dp else 1.dp,
            )
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) Color.White else accentColor,
            modifier = Modifier.size(30.dp),
        )
        if (expanded) Text(
            text = navLabel,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 20.sp,
                lineHeight = 24.sp,
                fontWeight = if (active || focused) FontWeight.SemiBold else FontWeight.Medium,
                color = if (active) Color.White else if (focused) TvTextPrimary else TvTextSecondary,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
