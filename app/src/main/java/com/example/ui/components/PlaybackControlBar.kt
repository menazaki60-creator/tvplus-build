package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeMute
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.i18n.tr
import com.example.ui.theme.TvAccentGradient
import com.example.ui.theme.TvAccentGradientDiagonal
import com.example.ui.theme.TvBorderSubtle
import com.example.ui.theme.TvCyan
import com.example.ui.theme.TvFocusGlow
import com.example.ui.theme.TvPanelDark
import com.example.ui.theme.TvSurface
import com.example.ui.theme.TvTextPrimary
import com.example.ui.theme.TvTextSecondary
import com.example.ui.theme.TvViolet

/**
 * Exact reference playback control bar:
 * - Gradient progress track with glowing round handle
 * - Left: Audio track, Subtitles, Multi-view layout icons
 * - Center: Previous, Play/Pause inside glowing circular gradient ring, Next
 * - Right: Volume icon + slider, Fullscreen, Settings
 */
@Composable
fun PlaybackControlBar(
    isPlaying: Boolean,
    progress: Float,
    volume: Float,
    isMuted: Boolean,
    isFullscreen: Boolean,
    isMultiView: Boolean,
    onSeekFraction: (Float) -> Unit,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onOpenAudio: () -> Unit,
    onOpenSubtitles: () -> Unit,
    onToggleMultiView: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    timeLabel: String? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .tvPanelCanvas(
                cornerRadius = 18.dp,
                fillColor = TvPanelDark,
                borderColor = TvBorderSubtle,
                borderWidth = 1.dp,
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        // Gradient progress track with glowing circular handle
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onSeekFraction(frac)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp),
            ) {
                val trackH = 5.dp.toPx()
                val cy = size.height / 2f
                val corner = CornerRadius(trackH / 2f, trackH / 2f)
                val clamped = progress.coerceIn(0f, 1f)
                val fillW = (size.width * clamped).coerceAtLeast(trackH)

                drawRoundRect(
                    color = Color(0x4064748B),
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(size.width, trackH),
                    cornerRadius = corner,
                )
                drawRoundRect(
                    brush = TvAccentGradient,
                    topLeft = Offset(0f, cy - trackH / 2f),
                    size = Size(fillW, trackH),
                    cornerRadius = corner,
                )
                val cx = (size.width * clamped).coerceIn(8.dp.toPx(), size.width - 8.dp.toPx())
                // Soft outer neon glow around handle
                drawCircle(
                    color = TvFocusGlow.copy(alpha = 0.28f),
                    radius = 11.dp.toPx(),
                    center = Offset(cx, cy),
                )
                drawCircle(
                    color = TvSurface,
                    radius = 7.dp.toPx(),
                    center = Offset(cx, cy),
                )
                drawCircle(
                    brush = TvAccentGradientDiagonal,
                    radius = 7.dp.toPx(),
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }

        if (!timeLabel.isNullOrBlank()) {
            Text(
                text = timeLabel,
                style = MaterialTheme.typography.labelSmall.copy(color = TvTextSecondary),
                modifier = Modifier.padding(bottom = 2.dp),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Left: Audio, Subtitles, Multi-view layout
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(
                    onClick = onOpenAudio,
                    modifier = Modifier.testTag("player_audio_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = tr(R.string.cd_audio_track),
                        tint = TvTextSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(
                    onClick = onOpenSubtitles,
                    modifier = Modifier.testTag("player_subtitles_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ClosedCaption,
                        contentDescription = tr(R.string.cd_subtitles),
                        tint = TvTextSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(
                    onClick = onToggleMultiView,
                    modifier = Modifier.testTag("player_multiview_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GridView,
                        contentDescription = tr(R.string.cd_multiview_layout),
                        tint = if (isMultiView) TvCyan else TvTextSecondary,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }

            // Center: Prev, glowing ring Play/Pause, Next
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier.testTag("player_prev_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastRewind,
                        contentDescription = tr(R.string.cd_previous_channel),
                        tint = TvTextSecondary,
                        modifier = Modifier.size(24.dp),
                    )
                }

                var playFocused by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("player_play_pause_button")
                        .drawBehind {
                            drawCircle(
                                color = TvFocusGlow.copy(alpha = if (playFocused) 0.34f else 0.18f),
                                radius = size.minDimension * 0.62f,
                            )
                            drawCircle(
                                color = TvSurface,
                                radius = size.minDimension * 0.48f,
                            )
                            drawCircle(
                                brush = TvAccentGradientDiagonal,
                                radius = size.minDimension * 0.48f,
                                style = Stroke(width = 2.4.dp.toPx()),
                            )
                        }
                        .clip(CircleShape)
                        .tvInteractive(
                            focused = playFocused,
                            focusScale = 1.08f,
                            onFocusChange = { playFocused = it },
                            onClick = onPlayPause,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = tr(if (isPlaying) R.string.cd_pause else R.string.cd_play),
                        tint = TvTextPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }

                IconButton(
                    onClick = onNext,
                    modifier = Modifier.testTag("player_next_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FastForward,
                        contentDescription = tr(R.string.cd_next_channel),
                        tint = TvTextSecondary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            // Right: Volume slider, Fullscreen, Settings
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("player_mute_button"),
                ) {
                    Icon(
                        imageVector = if (isMuted || volume <= 0.01f) {
                            Icons.Rounded.VolumeMute
                        } else {
                            Icons.Rounded.VolumeUp
                        },
                        contentDescription = tr(R.string.cd_toggle_mute),
                        tint = TvTextSecondary,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Slider(
                    value = if (isMuted) 0f else volume,
                    onValueChange = onVolumeChange,
                    modifier = Modifier.width(88.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = TvTextPrimary,
                        activeTrackColor = TvTextPrimary,
                        inactiveTrackColor = Color(0x4094A3B8),
                    ),
                )
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier.testTag("player_fullscreen_button"),
                ) {
                    Icon(
                        imageVector = if (isFullscreen) {
                            Icons.Rounded.FullscreenExit
                        } else {
                            Icons.Rounded.Fullscreen
                        },
                        contentDescription = tr(R.string.cd_toggle_fullscreen),
                        tint = TvTextSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("player_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = tr(R.string.cd_player_settings),
                        tint = TvTextSecondary,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }
    }
}
