package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay

/**
 * The opening, exactly as he drew it: the rendered 1920x1080 file from Opening.dc.html, played
 * full screen from the APK's assets. Nothing here re-creates the animation, so nothing can drift
 * from the design. It runs its full four seconds and cannot be skipped; the app takes over the
 * moment the file ends, and a timer guarantees the hand-over even if playback fails.
 */
@Composable
fun IntroVideoScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var handedOver by remember { mutableStateOf(false) }
    val finish = {
        if (!handedOver) {
            handedOver = true
            onFinished()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0B0B0D))
            .testTag("intro_video"),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    // Fit and centre on the app's background rather than cropping his frame.
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setBackgroundColor(android.graphics.Color.parseColor("#0B0B0D"))
                }
            },
            update = { view ->
                if (view.player == null) {
                    val player = ExoPlayer.Builder(context).build().also { exo ->
                        exo.setMediaItem(MediaItem.fromUri(Uri.parse("asset:///$INTRO_ASSET")))
                        exo.prepare()
                        exo.playWhenReady = true
                        exo.addListener(object : Player.Listener {
                            override fun onPlaybackStateChanged(playbackState: Int) {
                                if (playbackState == Player.STATE_ENDED) finish()
                            }
                        })
                    }
                    view.player = player
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }

    // Never let a playback problem become a black screen that blocks the app.
    LaunchedEffect(Unit) {
        delay(5_000L)
        finish()
    }

    DisposableEffect(Unit) {
        onDispose { }
    }
}

/** The file main rendered from Opening.dc.html and committed byte for byte. */
private const val INTRO_ASSET = "intro_1080p-312a4213.mp4"
