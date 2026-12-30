package com.example

import android.media.MediaPlayer
import android.os.SystemClock
import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.withFrameNanos
import java.util.concurrent.atomic.AtomicReference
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

    // Instrumentation only - the drawing below is untouched. He reports the opening finishing
    // early on his stick: a still logo and half the sound. Every stage is timed against the
    // monotonic clock and logged with one TVPERF prefix so the numbers can be read back.
    val composedAt = remember { SystemClock.elapsedRealtime() }
    val playerRef = remember { AtomicReference<MediaPlayer?>(null) }

    DisposableEffect(Unit) {
        Log.i("TVPERF", "opening player create begin atMs=${SystemClock.elapsedRealtime() - composedAt}")
        val player = MediaPlayer.create(context, R.raw.tvplus_open)
        playerRef.set(player)
        val startedAt = SystemClock.elapsedRealtime()
        player?.start()
        Log.i(
            "TVPERF",
            "opening player start atMs=${startedAt - composedAt} " +
                "durationMs=${runCatching { player?.duration }.getOrNull()}",
        )
        onDispose {
            val p = playerRef.get()
            Log.i(
                "TVPERF",
                "opening player release atMs=${SystemClock.elapsedRealtime() - composedAt} " +
                    "positionMs=${runCatching { p?.currentPosition }.getOrNull()} " +
                    "playing=${runCatching { p?.isPlaying }.getOrNull()}",
            )
            p?.release()
        }
    }
    // The frame clock the animation actually gets: first frame, then one line every 500 ms.
    LaunchedEffect(Unit) {
        var frames = 0
        var nextLog = 0L
        while (true) {
            withFrameNanos { }
            frames++
            val now = SystemClock.elapsedRealtime() - composedAt
            if (frames == 1) Log.i("TVPERF", "opening frame1 atMs=$now value=${time.value}")
            if (now >= nextLog) {
                Log.i("TVPERF", "opening t=${now}ms value=${time.value} frames=$frames")
                nextLog = now + 500
            }
        }
    }
    LaunchedEffect(Unit) {
        val t0 = SystemClock.elapsedRealtime()
        time.animateTo(3f, tween(3000, easing = LinearEasing))
        Log.i(
            "TVPERF",
            "opening animation finish value=${time.value} elapsedMs=${SystemClock.elapsedRealtime() - t0} " +
                "sinceComposeMs=${SystemClock.elapsedRealtime() - composedAt}",
        )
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
