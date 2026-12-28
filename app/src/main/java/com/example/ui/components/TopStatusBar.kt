package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.WeatherSnapshot
import com.example.ui.i18n.appLocale
import com.example.ui.i18n.tr
import com.example.ui.theme.TvBorderSubtle
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvGold
import com.example.ui.theme.TvMint
import com.example.ui.theme.TvPanelDark
import com.example.ui.theme.TvPillSurface
import com.example.ui.theme.TvTextMuted
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TopStatusBar(
    weather: WeatherSnapshot,
    modifier: Modifier = Modifier,
    compactMode: Boolean = false,
) {
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val locale = appLocale()
    val clockText = remember(nowMs / 60_000L, locale) {
        SimpleDateFormat("h:mm a", locale).format(Date(nowMs))
    }
    val dateText = remember(nowMs / 3_600_000L, locale) {
        SimpleDateFormat("EEEE, MMM d", locale).format(Date(nowMs))
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .tvPanelCanvas(
                cornerRadius = 16.dp,
                fillColor = TvPanelDark,
                useGradientBorder = true,
                showGlow = false,
                activeBorderWidth = 1.dp,
            )
            .padding(horizontal = 16.dp, vertical = if (compactMode) 8.dp else 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        // Left: Clock pill + weather + date line
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50.dp))
                            .background(TvCyan.copy(alpha = 0.16f))
                            .border(1.dp, TvCyan.copy(alpha = 0.45f), RoundedCornerShape(50.dp))
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = clockText,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = if (compactMode) 16.sp else 19.sp,
                                fontFeatureSettings = "tnum",
                                color = TvTextPrimary,
                            ),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    // Layered sun + cloud icon matching reference
                    Box(modifier = Modifier.size(26.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.WbSunny,
                            contentDescription = null,
                            tint = TvGold,
                            modifier = Modifier
                                .size(15.dp)
                                .align(Alignment.TopEnd)
                                .offset(x = 1.dp, y = (-1).dp),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Cloud,
                            contentDescription = null,
                            tint = TvTextSecondary,
                            modifier = Modifier
                                .size(20.dp)
                                .align(Alignment.BottomStart),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50.dp))
                            .background(TvPillSurface)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "${weather.tempCelsius}°C",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Medium,
                                color = TvTextSecondary,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                }
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = TvTextMuted,
                        fontSize = 11.sp,
                    ),
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp),
                )
            }
        }

        // Right: Status badges (4K, wifi, cast/signal, TV, TV+)
        StatusBadgeRow(showLabel = !compactMode)
    }
}

@Composable
fun StatusBadgeRow(
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .border(1.dp, TvBorderSubtle, RoundedCornerShape(4.dp))
                .padding(horizontal = 5.dp, vertical = 1.5.dp),
        ) {
            Text(
                text = "4K",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = TvTextSecondary,
                    fontSize = 9.sp,
                ),
            )
        }
        Icon(
            imageVector = Icons.Rounded.Wifi,
            contentDescription = tr(R.string.cd_connected),
            tint = TvTextSecondary,
            modifier = Modifier.size(15.dp),
        )
        Icon(
            imageVector = Icons.Rounded.Sensors,
            contentDescription = tr(R.string.cd_cast_ready),
            tint = TvMint,
            modifier = Modifier.size(15.dp),
        )
        Icon(
            imageVector = Icons.Rounded.Tv,
            contentDescription = tr(R.string.cd_tv_output),
            tint = TvTextMuted,
            modifier = Modifier.size(15.dp),
        )
        if (showLabel) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.LiveTv,
                    contentDescription = null,
                    tint = TvCyan,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "TV+",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = TvTextSecondary,
                        fontWeight = FontWeight.SemiBold,
                    ),
                )
            }
        }
    }
}
