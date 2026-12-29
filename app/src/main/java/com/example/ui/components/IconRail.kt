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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import com.example.ui.theme.TvGuideCyan
import com.example.ui.theme.TvLiveRed
import com.example.ui.theme.TvMoviesPurple
import com.example.ui.theme.TvPillSurface
import com.example.ui.theme.TvRailBackground
import com.example.ui.theme.TvSeriesOrange
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import com.example.ui.theme.TvViolet

@Composable
fun IconRail(
    activeTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .width(339.dp)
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
        val itemGap: Dp = if (isUltraCompact) 6.dp else 20.dp // 43 + 20 = 63dp exact pitch (TiviMate measurement)
        val dividerGap: Dp = if (isCompact) 5.dp else 12.dp

        Column(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth()
                .padding(vertical = railPadV, horizontal = 12.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            // Top Profile + Search row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                var profileFocused by remember { mutableStateOf(false) }
                val profileCd = tr(R.string.cd_switch_profile)
                Box(
                    modifier = Modifier
                        .size(topBtnSize)
                        .testTag("rail_profile_button")
                        .semantics { contentDescription = profileCd }
                        .tvInteractive(
                            focused = profileFocused,
                            focusScale = 1.05f,
                            onFocusChange = { profileFocused = it },
                            onClick = onOpenProfile,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(topBtnSize - 4.dp)
                            .clip(CircleShape)
                            .drawBehind {
                                drawCircle(color = TvPillSurface)
                                drawCircle(
                                    color = if (profileFocused) TvCyan else TvBorderSubtle,
                                    style = Stroke(width = if (profileFocused) 1.5.dp.toPx() else 1.dp.toPx()),
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = if (profileFocused) TvCyan else TvGuideCyan,
                            modifier = Modifier.size(if (isCompact) 20.dp else 22.dp),
                        )
                    }
                }

                var searchFocused by remember { mutableStateOf(false) }
                val searchCd = tr(R.string.cd_search)
                Box(
                    modifier = Modifier
                        .size(topBtnSize)
                        .testTag("rail_search_button")
                        .semantics { contentDescription = searchCd }
                        .tvInteractive(
                            focused = searchFocused,
                            focusScale = 1.05f,
                            onFocusChange = { searchFocused = it },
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
                    tab = NavTab.LIVE_TV,
                    icon = Icons.Rounded.LiveTv,
                    accentColor = TvLiveRed,
                    active = activeTab == NavTab.LIVE_TV,
                    itemHeight = itemHeight,
                    onClick = { onSelectTab(NavTab.LIVE_TV) },
                )
                RailNavItem(
                    tab = NavTab.GUIDE,
                    icon = Icons.AutoMirrored.Rounded.ViewList,
                    accentColor = TvGuideCyan,
                    active = activeTab == NavTab.GUIDE,
                    itemHeight = itemHeight,
                    onClick = { onSelectTab(NavTab.GUIDE) },
                )
                RailNavItem(
                    tab = NavTab.MOVIES,
                    icon = Icons.Rounded.Movie,
                    accentColor = TvMoviesPurple,
                    active = activeTab == NavTab.MOVIES,
                    itemHeight = itemHeight,
                    onClick = { onSelectTab(NavTab.MOVIES) },
                )
                RailNavItem(
                    tab = NavTab.SERIES,
                    icon = Icons.Rounded.Tv,
                    accentColor = TvSeriesOrange,
                    active = activeTab == NavTab.SERIES,
                    itemHeight = itemHeight,
                    onClick = { onSelectTab(NavTab.SERIES) },
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Settings pinned at bottom, matching 52dp height
            RailNavItem(
                tab = NavTab.SETTINGS,
                icon = Icons.Rounded.Settings,
                accentColor = TvViolet,
                active = activeTab == NavTab.SETTINGS,
                itemHeight = itemHeight,
                onClick = { onSelectTab(NavTab.SETTINGS) },
            )
        }
    }
}

@Composable
private fun RailNavItem(
    tab: NavTab,
    icon: ImageVector,
    accentColor: Color,
    active: Boolean,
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
            .tvInteractive(
                focused = focused,
                focusScale = 1.02f,
                onFocusChange = { focused = it },
                onClick = onClick,
            )
            .tvPanelCanvas(
                cornerRadius = 12.dp,
                fillColor = fillColor,
                borderColor = borderColor,
                borderWidth = if (focused) 1.5.dp else 1.dp,
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) Color.White else accentColor,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = navLabel,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 14.sp,
                lineHeight = 16.sp,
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
