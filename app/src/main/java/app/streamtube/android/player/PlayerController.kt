package app.streamtube.android.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import app.streamtube.android.data.PlayableMedia
import app.streamtube.android.data.VideoItem
import app.streamtube.android.util.USER_AGENT
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val hasMedia: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val ended: Boolean = false,
    val error: String? = null,
    val videoId: String? = null,
    val speed: Float = 1f,
    val subtitlesEnabled: Boolean = false,
)

@UnstableApi
class PlayerController(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val ticker: Job

    val player: ExoPlayer = ExoPlayer.Builder(appContext).build().apply {
        setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true,
        )
        setHandleAudioBecomingNoisy(true)
        repeatMode = Player.REPEAT_MODE_OFF
    }

    private val dataSourceFactory = DefaultHttpDataSource.Factory()
        .setUserAgent(USER_AGENT)
        .setDefaultRequestProperties(
            mapOf(
                "Referer" to "https://www.youtube.com/",
                "Origin" to "https://www.youtube.com",
            ),
        )
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(15_000)
        .setReadTimeoutMs(25_000)

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private val _currentVideo = MutableStateFlow<VideoItem?>(null)
    val currentVideo: StateFlow<VideoItem?> = _currentVideo.asStateFlow()

    var subtitlesEnabled: Boolean = false
        private set

    init {
        player.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                updateState()
            }

            override fun onPlayerError(error: PlaybackException) {
                _state.update { it.copy(error = error.message ?: "Playback failed") }
            }
        })
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()

        ticker = scope.launch {
            while (isActive) {
                if (player.mediaItemCount > 0) updateState()
                delay(500)
            }
        }
    }

    fun play(media: PlayableMedia, video: VideoItem) {
        _currentVideo.value = video
        _state.update { it.copy(error = null, ended = false) }
        player.repeatMode = Player.REPEAT_MODE_OFF
        val source = buildSource(media, video)
        player.setMediaSource(source)
        player.prepare()
        player.playWhenReady = true
        if (media.startMs > 0) player.seekTo(media.startMs)
        updateState()
    }

    fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
        updateState()
    }

    fun pause() {
        player.pause()
        updateState()
    }

    fun seekTo(positionMs: Long) {
        player.seekTo(positionMs.coerceAtLeast(0))
        updateState()
    }

    fun setSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        _state.update { it.copy(speed = speed) }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    fun setSubtitlesEnabled(enabled: Boolean) {
        subtitlesEnabled = enabled
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
            .build()
        _state.update { it.copy(subtitlesEnabled = enabled) }
    }

    fun stop() {
        player.pause()
        player.clearMediaItems()
        _currentVideo.value = null
        updateState()
    }

    fun release() {
        scope.cancel()
        player.release()
    }

    private fun buildSource(media: PlayableMedia, video: VideoItem): MediaSource {
        val hls = media.hlsUrl
        if (media.videoUrl.isBlank() && hls != null) {
            return HlsMediaSource.Factory(dataSourceFactory)
                .createMediaSource(MediaItem.fromUri(hls))
        }

        val itemBuilder = MediaItem.Builder()
            .setUri(media.videoUrl)
            .setMediaId(video.id)
        if (media.subtitleUrl != null) {
            itemBuilder.setSubtitleConfigurations(
                listOf(
                    MediaItem.SubtitleConfiguration.Builder(Uri.parse(media.subtitleUrl))
                        .setMimeType(media.subtitleMime)
                        .setLanguage(media.subtitleLanguage)
                        .build(),
                ),
            )
        }
        val videoSource = ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(itemBuilder.build())

        val audioUrl = media.audioUrl
        return if (audioUrl != null) {
            MergingMediaSource(
                videoSource,
                ProgressiveMediaSource.Factory(dataSourceFactory)
                    .createMediaSource(MediaItem.fromUri(audioUrl)),
            )
        } else {
            videoSource
        }
    }

    private fun updateState() {
        val duration = player.duration
        _state.update { previous ->
            previous.copy(
                isPlaying = player.isPlaying,
                isBuffering = player.playbackState == Player.STATE_BUFFERING,
                hasMedia = player.mediaItemCount > 0,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = if (duration > 0) duration else previous.durationMs,
                ended = player.playbackState == Player.STATE_ENDED,
                videoId = _currentVideo.value?.id,
                speed = player.playbackParameters.speed,
                subtitlesEnabled = subtitlesEnabled,
            )
        }
    }
}
