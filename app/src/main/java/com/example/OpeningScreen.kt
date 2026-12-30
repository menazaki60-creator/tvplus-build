package com.example

import android.media.MediaPlayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

private fun shape(vararg p: Int) = Path().apply {
    moveTo(p[0].toFloat(), p[1].toFloat())
    for (i in 2 until p.size step 2) lineTo(p[i].toFloat(), p[i + 1].toFloat())
    close()
}

// The opening, after his instruction: half the sound, a static logo, and no waiting.
//
// The drawing is still his. The paths and the transform below are the settled frame of the
// animation that used to run here - the white T and V, the red plus already landed - with the
// motion removed rather than redrawn, so the mark stays exactly his. One and a half seconds of
// his own recording plays underneath it, and then the app hands over as it did before. Nothing
// follows the hand-over and nothing is held at the end.
@Composable
fun OpeningScreen(onFinished: () -> Unit) {
    val context = LocalContext.current
    val t = remember { shape(40,60, 250,60, 250,120, 175,120, 175,240, 115,240, 115,120, 40,120) }
    val v = remember { shape(200,60, 275,60, 320,170, 365,60, 440,60, 355,240, 285,240) }
    val plus = remember { shape(415,15, 475,15, 475,60, 520,60, 520,120, 475,120, 475,165, 415,165, 415,120, 370,120, 370,60, 415,60) }
    val done by rememberUpdatedState(onFinished)

    DisposableEffect(Unit) {
        val player = MediaPlayer.create(context, R.raw.tvplus_open)
        player?.start()
        onDispose { player?.release() }
    }
    LaunchedEffect(Unit) {
        delay(OPENING_MS)
        done()
    }

    Canvas(Modifier.fillMaxSize().background(Color(0xFF0B0B0D))) {
        // Settled state of his animation: the full-frame clip, the two white paths, then the red
        // plus at rest. No rotation, no flash, no travelling plus.
        val k = size.width / 1920f * 2.2f
        withTransform({
            translate(center.x - 280 * k, center.y - 127 * k)
            scale(k, k, pivot = Offset.Zero)
        }) {
            drawPath(t, Color.White)
            drawPath(v, Color.White)
            drawPath(plus, Color(0xFFE11D2E))
        }
    }
}

// His clip is exactly 1.5 s with a 40 ms fade, so the opening is that long and no longer.
private const val OPENING_MS = 1500L
