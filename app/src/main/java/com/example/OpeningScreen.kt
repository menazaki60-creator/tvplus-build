package com.example

import android.media.MediaPlayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalContext

private fun shape(vararg p: Int) = Path().apply {
    moveTo(p[0].toFloat(), p[1].toFloat())
    for (i in 2 until p.size step 2) lineTo(p[i].toFloat(), p[i + 1].toFloat())
    close()
}

private fun ease(x: Float): Float {
    val r = 1f - x.coerceIn(0f, 1f)
    return 1f - r * r * r
}

private fun back(x: Float): Float {
    val r = x.coerceIn(0f, 1f) - 1f
    return 1f + 2.4f * r * r * r + 1.4f * r * r
}

@Composable
fun OpeningScreen(onFinished: () -> Unit) {
    val context = LocalContext.current
    val time = remember { Animatable(0f) }
    val t = remember { shape(40,60, 250,60, 250,120, 175,120, 175,240, 115,240, 115,120, 40,120) }
    val v = remember { shape(200,60, 275,60, 320,170, 365,60, 440,60, 355,240, 285,240) }
    val plus = remember { shape(415,15, 475,15, 475,60, 520,60, 520,120, 475,120, 475,165, 415,165, 415,120, 370,120, 370,60, 415,60) }
    val done by rememberUpdatedState(onFinished)

    // TEMPORARY: the wav cannot be uploaded through this path yet, and R.raw.tvplus_open does not
    // exist without it, so the sound is wired back in the moment the file is in res/raw.
    val soundPending = context
    DisposableEffect(Unit) {
        onDispose { }
    }
    LaunchedEffect(Unit) {
        time.animateTo(3f, tween(3000, easing = LinearEasing))
        done()
    }

    Canvas(Modifier.fillMaxSize().background(Color(0xFF0B0B0D))) {
        val s = time.value
        if (s < 0.15f) return@Canvas
        val w = size.width * ease((s - 0.15f) / 0.25f)
        val h = maxOf(4f, size.height * ease((s - 0.4f) / 0.35f))
        val left = (size.width - w) / 2
        val top = (size.height - h) / 2
        val k = size.width / 1920f * 2.2f

        clipRect(left, top, left + w, top + h) {
            withTransform({
                translate(center.x - 280 * k, center.y - 127 * k)
                scale(k, k, pivot = Offset.Zero)
            }) {
                drawPath(t, Color.White)
                drawPath(v, Color.White)
            }
        }
        val flash = (1f - (s - 0.4f) / 0.45f).coerceIn(0f, 1f)
        if (flash > 0f) drawRect(Color.White.copy(alpha = flash), Offset(left, top), Size(w, h))

        if (s >= 1.2f) withTransform({
            translate(center.x - 280 * k, center.y - 127 * k)
            scale(k, k, pivot = Offset.Zero)
            rotate(540f * (1f - ease((s - 1.3f) / 0.7f)), pivot = Offset(445f, 90f))
            val z = back((s - 1.2f) / 0.5f)
            scale(z, z, pivot = Offset(445f, 90f))
        }) {
            drawPath(plus, Color(0xFFE11D2E))
        }
    }
}
