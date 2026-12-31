package com.example.player

import android.content.Context
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.TrackOption

/**
 * Wraps Media3 ExoPlayer lazily so TV+ first-frame startup never blocks or crashes
 * on missing system services (e.g. media_metrics in minimal/emulated runtimes).
 * Supports dead-channel hop protection (capped at 3 hops) and track switching.
 */
class TvPlayerController(
    private val context: Context,
    private val maxDeadChannelHops: Int = 3,
    private val onDeadChannelHop: (attempt: Int, errorReason: String) -> Unit,
    private val onMaxHopsReached: (errorReason: String) -> Unit,
    private val onStateChanged: (isPlaying: Boolean, isBuffering: Boolean) -> Unit,
    private val onTracksChanged: (audio: List<TrackOption>, subtitles: List<TrackOption>) -> Unit,
) {

    private var _exoPlayer: ExoPlayer? = null
    val exoPlayerOrNull: ExoPlayer? get() = _exoPlayer

    private var consecutiveFailures = 0
    private var currentStreamUrl: String? = null
    private var playerUnavailable = false

    fun getOrCreatePlayer(): ExoPlayer? {
        if (_exoPlayer != null) return _exoPlayer
        if (playerUnavailable) return null
        return runCatching {
            ExoPlayer.Builder(context)
                .setHandleAudioBecomingNoisy(true)
                // Live IPTV: start on a couple of seconds, hold a fifteen to thirty second window
                // so a stall at the source does not turn into a stutter in front of him, and do
                // not wait for a long buffer before the first frame.
                .setLoadControl(
                    DefaultLoadControl.Builder()
                        .setBufferDurationsMs(
                            15_000,
                            30_000,
                            2_000,
                            5_000,
                        )
                        .build(),
                )
                .build()
                .also { player ->
                    player.addListener(
                        object : Player.Listener {
                            override fun onIsPlayingChanged(isPlaying: Boolean) {
                                if (isPlaying) consecutiveFailures = 0
                                onStateChanged(isPlaying, player.playbackState == Player.STATE_BUFFERING)
                            }

                            override fun onPlaybackStateChanged(playbackState: Int) {
                                val buffering = playbackState == Player.STATE_BUFFERING
                                if (playbackState == Player.STATE_READY) {
                                    consecutiveFailures = 0
                                }
                                onStateChanged(player.isPlaying, buffering)
                            }

                            override fun onTracksChanged(tracks: Tracks) {
                                extractTracks(tracks)
                            }

                            override fun onPlayerError(error: PlaybackException) {
                                val reason = error.errorCodeName.replace("ERROR_CODE_", "").replace("_", " ")
                                consecutiveFailures++
                                if (consecutiveFailures <= maxDeadChannelHops) {
                                    onDeadChannelHop(consecutiveFailures, reason)
                                } else {
                                    consecutiveFailures = 0
                                    onMaxHopsReached("Stream offline after $maxDeadChannelHops hops ($reason)")
                                }
                            }
                        }
                    )
                    _exoPlayer = player
                }
        }.onFailure { err ->
            playerUnavailable = true
            Log.w("TvPlayerController", "ExoPlayer unavailable in this runtime: ${err.message}")
        }.getOrNull()
    }

    fun playUrl(url: String, resetHopCounter: Boolean = true) {
        if (resetHopCounter) consecutiveFailures = 0
        if (url.isBlank()) {
            onDeadChannelHop(++consecutiveFailures, "Empty stream URL")
            return
        }
        val player = getOrCreatePlayer() ?: run {
            onStateChanged(false, false)
            return
        }
        if (currentStreamUrl == url && player.playbackState != Player.STATE_IDLE) {
            if (!player.isPlaying) player.play()
            return
        }
        currentStreamUrl = url
        // Building a media source can throw for a stream the player has no module for (a DASH URL
        // with no DASH dependency did exactly that and took the whole app down on a channel
        // change). A stream that cannot be prepared is a dead channel, not a crash: hand it to the
        // hop path the same way an empty URL is.
        val started = runCatching {
            player.setMediaItem(MediaItem.fromUri(url))
            player.prepare()
            player.playWhenReady = true
        }
        if (started.isFailure) {
            currentStreamUrl = null
            val reason = started.exceptionOrNull()?.let { err ->
                err.cause?.javaClass?.simpleName ?: err.javaClass.simpleName
            } ?: "Unsupported stream"
            onDeadChannelHop(++consecutiveFailures, reason)
        }
    }

    fun togglePlayPause() {
        val player = _exoPlayer ?: return
        if (player.isPlaying) player.pause() else player.play()
    }

    fun currentPositionMs(): Long = _exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L

    fun durationMs(): Long = _exoPlayer?.duration?.coerceAtLeast(0L) ?: 0L

    fun seekTo(positionMs: Long) {
        val player = _exoPlayer ?: return
        val duration = player.duration
        if (duration > 0L) {
            player.seekTo(positionMs.coerceIn(0L, duration))
        }
    }

    fun setVolume(volume: Float) {
        _exoPlayer?.volume = volume.coerceIn(0f, 1f)
    }

    fun selectTrack(option: TrackOption, trackType: Int) {
        val player = _exoPlayer ?: return
        val groups = player.currentTracks.groups
        if (option.groupIndex !in groups.indices) return
        val group = groups[option.groupIndex]
        val override = TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex)
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setOverrideForType(override)
            .setTrackTypeDisabled(trackType, false)
            .build()
    }

    fun disableSubtitles() {
        val player = _exoPlayer ?: return
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    private fun extractTracks(tracks: Tracks) {
        val audio = mutableListOf<TrackOption>()
        val subs = mutableListOf<TrackOption>()
        tracks.groups.forEachIndexed { groupIdx, group ->
            when (group.type) {
                C.TRACK_TYPE_AUDIO -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val lang = fmt.language?.uppercase() ?: "AUD ${audio.size + 1}"
                        val label = listOfNotNull(lang, fmt.label).joinToString(" • ")
                        audio.add(
                            TrackOption(
                                id = "aud_${groupIdx}_$i",
                                label = label,
                                groupIndex = groupIdx,
                                trackIndex = i,
                                selected = group.isTrackSelected(i),
                            )
                        )
                    }
                }
                C.TRACK_TYPE_TEXT -> {
                    for (i in 0 until group.length) {
                        val fmt = group.getTrackFormat(i)
                        val lang = fmt.language?.uppercase() ?: "SUB ${subs.size + 1}"
                        val label = listOfNotNull(lang, fmt.label).joinToString(" • ")
                        subs.add(
                            TrackOption(
                                id = "sub_${groupIdx}_$i",
                                label = label,
                                groupIndex = groupIdx,
                                trackIndex = i,
                                selected = group.isTrackSelected(i),
                            )
                        )
                    }
                }
            }
        }
        onTracksChanged(audio, subs)
    }

    fun release() {
        runCatching { _exoPlayer?.release() }
        _exoPlayer = null
    }
}
