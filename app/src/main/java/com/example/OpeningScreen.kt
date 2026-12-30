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
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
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

    // The opening used to finish early on his stick: a still logo and half the sound. Two causes,
    // both fixed here without touching the drawing.
    //
    // 1. The sound. MediaPlayer.create is synchronous and used to run on the main thread inside
    //    composition, so the first frame could wait behind media setup. It is created and started
    //    on its own thread now, and the composable never blocks on it. Release stays synchronous
    //    in onDispose, which is cheap; if the thread has not produced a player yet, the flag makes
    //    it release what it built instead of leaking it.
    // 2. The clock. A tween advanced by frame timestamps teleports when the main thread stalls: one
    //    late frame moves the value by the whole stall, and a stall past three seconds lands the
    //    animation on its last frame, which is the still logo he described. The value is now
    //    accumulated from real frame deltas with each delta clamped, so a stalled frame can never
    //    move it more than a frame's worth, and the opening cannot finish before three seconds of
    //    animation have been drawn. It may take longer than three seconds on a slow device, which
    //    is the honest way round: never short, never still.
    val composedAt = remember { SystemClock.elapsedRealtime() }
    val playerRef = remember { AtomicReference<MediaPlayer?>(null) }
    val disposed = remember { AtomicBoolean(false) }
    val animMs = remember { AtomicLong(0L) }
    // The clock that actually ends the opening is the sound, not the animation: the clip only
    // starts when MediaPlayer.create returns on the worker, and on a slow device that is late
    // enough to cut the tail. These carry the moment it really started and how long it is.
    val audioStartMs = remember { AtomicLong(0L) }
    val audioDurationMs = remember { AtomicLong(0L) }
    val audioFailed = remember { AtomicBoolean(false) }

    DisposableEffect(Unit) {
        val thread = Thread {
            val createdAt = SystemClock.elapsedRealtime()
            val player = runCatching { MediaPlayer.create(context, R.raw.tvplus_open) }.getOrNull()
            if (player == null) {
                // No sound: the animation clock ends the opening, exactly as it did before.
                audioFailed.set(true)
                Log.i("TVPERF", "opening player unavailable atMs=${SystemClock.elapsedRealtime() - composedAt}")
                return@Thread
            }
            // Publish first, then take it back atomically. Checking the flag and then storing would
            // let onDispose run in between: the player would be stored after onDispose had already
            // taken the field, so it would never be released and the jingle would play over live TV.
            playerRef.set(player)
            if (disposed.get() && playerRef.compareAndSet(player, null)) {
                Log.i("TVPERF", "opening player released immediately after dispose atMs=${SystemClock.elapsedRealtime() - composedAt}")
                runCatching { player.release() }
                return@Thread
            }
            val startedAt = SystemClock.elapsedRealtime()
            val started = runCatching { player.start() }.isSuccess
            val durationMs = runCatching { player.duration }.getOrDefault(0).toLong()
            if (started && durationMs > 0L) {
                audioDurationMs.set(durationMs)
                audioStartMs.set(startedAt)
            } else {
                audioFailed.set(true)
            }
            Log.i(
                "TVPERF",
                "opening player start atMs=${startedAt - composedAt} createMs=${startedAt - createdAt} " +
                    "durationMs=$durationMs started=$started",
            )
        }
        thread.start()
        onDispose {
            disposed.set(true)
            val p = playerRef.getAndSet(null)
            Log.i(
                "TVPERF",
                "opening player release atMs=${SystemClock.elapsedRealtime() - composedAt} " +
                    "positionMs=${runCatching { p?.currentPosition }.getOrNull()} " +
                    "playing=${runCatching { p?.isPlaying }.getOrNull()} animMs=${animMs.get()}",
            )
            runCatching { p?.release() }
        }
    }
    LaunchedEffect(Unit) {
        var frames = 0
        var lastFrameMs = -1L
        var firstFrameMs = -1L
        var nextLog = 0L
        var endedBy = "animMs"
        while (true) {
            withFrameNanos { }
            frames++
            val now = SystemClock.elapsedRealtime() - composedAt
            if (lastFrameMs < 0L) {
                lastFrameMs = now
                firstFrameMs = now
            }
            // Clamped advance: a frame that arrives late moves the animation by at most one
            // frame's worth, so a stalled main thread cannot jump it to the settled logo.
            val delta = (now - lastFrameMs).coerceIn(0L, FRAME_CLAMP_MS)
            lastFrameMs = now
            val next = (animMs.get() + delta).coerceAtMost(OPENING_MS)
            animMs.set(next)
            time.snapTo(next / 1000f)
            if (frames == 1) Log.i("TVPERF", "opening frame1 atMs=$now value=${time.value}")
            if (now >= nextLog) {
                Log.i("TVPERF", "opening t=${now}ms value=${time.value} frames=$frames animMs=$next")
                nextLog = now + 500
            }
            // Hand over on the sound. Three seconds of drawn animation is the floor, so it can
            // never end early; the clip playing out is the signal, so it can never be cut; and the
            // wall cap is the ceiling for a device that can do neither in time.
            val audioStart = audioStartMs.get()
            val audioDuration = audioDurationMs.get()
            val audioDone = audioStart > 0L && audioDuration > 0L &&
                SystemClock.elapsedRealtime() - audioStart >= audioDuration
            if (next >= OPENING_MS && (audioDone || audioFailed.get())) {
                endedBy = if (audioDone) "audio" else "animMs"
                break
            }
            if (now - firstFrameMs >= WALL_CAP_MS) {
                endedBy = "wallCap"
                break
            }
        }
        val livePlayer = playerRef.get()
        val audioStarted = audioStartMs.get()
        val audioElapsed = if (audioStarted > 0L) SystemClock.elapsedRealtime() - audioStarted else -1L
        Log.i(
            "TVPERF",
            "opening animation finish value=${time.value} animMs=${animMs.get()} " +
                "audioMs=$audioElapsed audioDurationMs=${audioDurationMs.get()} " +
                "audioPositionMs=${runCatching { livePlayer?.currentPosition }.getOrNull()} " +
                "wallMs=${SystemClock.elapsedRealtime() - composedAt} frames=$frames endedBy=$endedBy",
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

// His clip is three seconds. The opening draws three seconds of animation, accumulated from real
// frame deltas with each delta clamped to FRAME_CLAMP_MS so a stalled frame cannot skip ahead.
private const val OPENING_MS = 3000L
private const val FRAME_CLAMP_MS = 100L

// Wall-clock ceiling measured from the opening's first drawn frame. Three seconds of animation plus
// a three-second clip needs a little over three; six is the point where a device is not drawing and
// he is just staring at a logo.
private const val WALL_CAP_MS = 6000L
