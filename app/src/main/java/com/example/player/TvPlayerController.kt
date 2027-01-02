package com.example.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.Tracks
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultAllocator
import com.example.data.AppSettings
import com.example.data.TrackOption

/**
 * The buffer windows the Playback page offers. The megabytes are what the allocator is allowed to
 * hold; the durations are the window ExoPlayer keeps around them, so the two move together.
 */
object PlayerBufferProfiles {
    data class Profile(
        val id: String,
        val label: String,
        val megabytes: Int,
        val minBufferMs: Int,
        val maxBufferMs: Int,
        val playMs: Int,
        val rebufferMs: Int,
    )

    val all = listOf(
        Profile("small", "Small", 16, 8_000, 16_000, 1_500, 3_000),
        Profile("medium", "Medium", 32, 15_000, 30_000, 2_000, 5_000),
        Profile("large", "Large", 64, 30_000, 60_000, 3_000, 8_000),
    )

    fun of(id: String): Profile = all.firstOrNull { it.id == id } ?: all[1]
}

/** What the Playback page decided, in the form the player needs. */
data class PlayerTuning(
    val bufferProfile: String = "medium",
    val videoDecode: String = "auto",
    val audioDecode: String = "auto",
    val audioOutput: String = "auto",
    val streamAgent: String = "vlc",
) {
    companion object {
        fun of(settings: AppSettings) = PlayerTuning(
            bufferProfile = settings.bufferProfile,
            videoDecode = settings.videoDecode,
            audioDecode = settings.audioDecode,
            audioOutput = settings.audioOutput,
            streamAgent = settings.streamAgent,
        )
    }
}

/**
 * The agents a stream request can announce itself as. Provider lines often refuse the player's
 * own agent and answer nothing, which reaches the screen as not available; VLC is the client
 * those panels whitelist most often. "player" keeps the ExoPlayer default.
 */
object StreamAgents {
    const val VLC = "VLC/3.0.20 LibVLC/3.0.20"
    const val SMARTERS = "IPTVSmartersPlayer"
    const val BROWSER = "Mozilla/5.0 (Linux; Android 12; SmartTV) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    val order = listOf("vlc", "smarters", "browser", "player")

    fun label(id: String): String = when (id) {
        "smarters" -> "IPTV Smarters"
        "browser" -> "Browser"
        "player" -> "Player default"
        else -> "VLC"
    }

    /** Empty means send nothing of our own and let the player use its default agent. */
    fun valueOf(id: String): String = when (id) {
        "smarters" -> SMARTERS
        "browser" -> BROWSER
        "player" -> ""
        else -> VLC
    }
}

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
    // One silent re-open after a first failure, before a channel is called not available.
    private var retriedOnce = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var currentStreamUrl: String? = null
    private var playerUnavailable = false

    var tuning: PlayerTuning = PlayerTuning()
        private set

    /**
     * A decoder list the renderers can actually use. "Software" keeps only codecs the platform
     * does not hardware accelerate, so the choice changes the decoder rather than storing a word;
     * if that leaves nothing for a codec the player fails on that stream, which is the truth of
     * the setting rather than a silent fall back to the hardware decoder.
     */
    private fun decodeSelector(forTuning: PlayerTuning) = object : MediaCodecSelector {
        override fun getDecoderInfos(
            mimeType: String,
            requiresSecureDecoder: Boolean,
            requiresTunnelingDecoder: Boolean,
        ): List<MediaCodecInfo> {
            val all = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType,
                requiresSecureDecoder,
                requiresTunnelingDecoder,
            )
            val want = when {
                mimeType.startsWith("video/") -> forTuning.videoDecode
                mimeType.startsWith("audio/") -> forTuning.audioDecode
                else -> "auto"
            }
            return when (want) {
                "software" -> all.filter { !it.hardwareAccelerated }
                "hardware" -> all.filter { it.hardwareAccelerated }
                else -> all
            }
        }
    }

    /**
     * Applies a new tuning: the player is rebuilt, so a buffer or decoder change takes effect on
     * the stream that is on screen instead of on the next launch. The channel and its position
     * carry across, and a paused stream stays paused.
     */
    fun applyTuning(next: PlayerTuning) {
        if (next == tuning) return
        tuning = next
        val player = _exoPlayer ?: return
        val url = currentStreamUrl ?: return
        val position = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.isPlaying
        release()
        currentStreamUrl = null
        playUrl(url)
        runCatching {
            if (position > 0L) _exoPlayer?.seekTo(position)
            if (!wasPlaying) _exoPlayer?.pause()
        }
    }

    fun getOrCreatePlayer(): ExoPlayer? {
        if (_exoPlayer != null) return _exoPlayer
        if (playerUnavailable) return null
        return runCatching {
            val profile = PlayerBufferProfiles.of(tuning.bufferProfile)
            val renderers = DefaultRenderersFactory(context)
                .setEnableDecoderFallback(true)
                .setMediaCodecSelector(decodeSelector(tuning))
            val trackSelector = DefaultTrackSelector(context).apply {
                val params = buildUponParameters()
                // Stereo asks for two channels and no more, so a 5.1 stream is downmixed instead
                // of arriving as six channels the box may not know what to do with.
                if (tuning.audioOutput == "stereo") params.setMaxAudioChannelCount(2)
                parameters = params.build()
            }
            val agent = StreamAgents.valueOf(tuning.streamAgent)
            val httpFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
            if (agent.isNotEmpty()) httpFactory.setUserAgent(agent)
            val mediaSourceFactory = DefaultMediaSourceFactory(
                DefaultDataSource.Factory(context, httpFactory)
            )
            ExoPlayer.Builder(context, renderers)
                .setMediaSourceFactory(mediaSourceFactory)
                .setTrackSelector(trackSelector)
                .setHandleAudioBecomingNoisy(true)
                // Live IPTV: the window comes from the Playback page, so the same player can be
                // told to hold more before it starts or to start sooner.
                .setLoadControl(
                    DefaultLoadControl.Builder()
                        .setBufferDurationsMs(
                            profile.minBufferMs,
                            profile.maxBufferMs,
                            profile.playMs,
                            profile.rebufferMs,
                        )
                        .setAllocator(DefaultAllocator(true, profile.megabytes * 1024 * 1024))
                        .build(),
                )
                .build()
                .also { player ->
                    // Passthrough: offload hands the undecoded audio to the box, which is the only
                    // way Dolby reaches a receiver instead of being decoded into PCM first.
                    if (tuning.audioOutput == "passthrough") {
                        runCatching {
                            player.trackSelectionParameters = player.trackSelectionParameters
                                .buildUpon()
                                .setAudioOffloadPreferences(
                                    TrackSelectionParameters.AudioOffloadPreferences.DEFAULT
                                        .buildUpon()
                                        .setAudioOffloadMode(
                                            TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
                                        )
                                        .build()
                                )
                                .build()
                        }
                    }
                    player.addListener(
                        object : Player.Listener {
                            override fun onIsPlayingChanged(isPlaying: Boolean) {
                                if (isPlaying) {
                                    consecutiveFailures = 0
                                    retriedOnce = false
                                }
                                onStateChanged(isPlaying, player.playbackState == Player.STATE_BUFFERING)
                            }

                            override fun onPlaybackStateChanged(playbackState: Int) {
                                val buffering = playbackState == Player.STATE_BUFFERING
                                if (playbackState == Player.STATE_READY) {
                                    consecutiveFailures = 0
                                    retriedOnce = false
                                }
                                onStateChanged(player.isPlaying, buffering)
                            }

                            override fun onTracksChanged(tracks: Tracks) {
                                extractTracks(tracks)
                            }

                            override fun onPlayerError(error: PlaybackException) {
                                val reason = error.errorCodeName.replace("ERROR_CODE_", "").replace("_", " ")
                                // A line that is slow to answer fails once and plays on a second
                                // attempt. Re-open the same channel once, silently; only a second
                                // failure is reported as not available.
                                if (!retriedOnce) {
                                    retriedOnce = true
                                    mainHandler.postDelayed({
                                        runCatching {
                                            player.prepare()
                                            player.playWhenReady = true
                                        }
                                    }, 1200L)
                                    return
                                }
                                consecutiveFailures++
                                if (consecutiveFailures <= maxDeadChannelHops) {
                                    onDeadChannelHop(consecutiveFailures, reason)
                                } else {
                                    consecutiveFailures = 0
                                    onMaxHopsReached("Stream offline ($reason)")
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
        retriedOnce = false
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
