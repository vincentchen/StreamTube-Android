@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package app.streamtube.android.ui.shorts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.streamtube.android.data.AppContainer
import app.streamtube.android.data.StreamDetails
import app.streamtube.android.data.VideoItem
import app.streamtube.android.data.playable
import app.streamtube.android.player.PlayerState
import app.streamtube.android.util.playbackErrorMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ShortsUiState(
    val videos: List<VideoItem> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    val detailsLoading: Boolean = false,
    val playing: Boolean = false,
    val index: Int = 0,
    val muted: Boolean = false,
)

class ShortsViewModel(private val container: AppContainer) : ViewModel() {

    private val repository = container.repository
    private val player = container.player

    private val _ui = MutableStateFlow(ShortsUiState())
    val ui: StateFlow<ShortsUiState> = _ui.asStateFlow()

    val playerState: StateFlow<PlayerState> = player.state

    private var loadJob: Job? = null
    private var playJob: Job? = null
    private val detailsCache = mutableMapOf<String, StreamDetails>()

    init {
        load()
        viewModelScope.launch {
            player.state.collect { state ->
                if (state.ended && _ui.value.playing) {
                    player.seekTo(0)
                    player.togglePlayPause()
                }
            }
        }
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null) }
            runCatching {
                repository.search("#shorts", null)
            }.onSuccess { result ->
                val videos = result.items
                    .mapNotNull { (it as? app.streamtube.android.data.FeedEntry.Video)?.video }
                    .filter { it.id.isNotBlank() }
                    .distinctBy { it.id }
                _ui.update {
                    it.copy(
                        videos = videos,
                        loading = false,
                        error = if (videos.isEmpty()) "No Shorts found" else null,
                    )
                }
                if (videos.isNotEmpty()) play(0)
            }.onFailure { error ->
                _ui.update {
                    it.copy(
                        loading = false,
                        error = error.message ?: "Could not load Shorts",
                    )
                }
            }
        }
    }

    fun onPageSelected(index: Int) {
        val state = _ui.value
        if (index == state.index && (state.playing || state.detailsLoading)) return
        play(index)
    }

    fun stopPlayback() {
        val current = player.currentVideo.value?.id ?: return
        if (_ui.value.videos.none { it.id == current }) return
        player.stop()
        player.player.repeatMode = androidx.media3.common.Player.REPEAT_MODE_OFF
        _ui.update { it.copy(playing = false) }
    }

    fun togglePlayPause() {
        player.togglePlayPause()
    }

    fun toggleMute() {
        val muted = !_ui.value.muted
        player.player.volume = if (muted) 0f else 1f
        _ui.update { it.copy(muted = muted) }
    }

    private fun play(index: Int) {
        val video = _ui.value.videos.getOrNull(index) ?: return
        _ui.update { it.copy(index = index, detailsLoading = true, playing = false, error = null) }
        playJob?.cancel()
        playJob = viewModelScope.launch {
            var failure: Throwable? = null
            val details = detailsCache[video.id] ?: runCatching {
                repository.streamDetails(video.watchUrl)
            }.onFailure { failure = it }.getOrNull()?.also { detailsCache[video.id] = it }

            if (_ui.value.index != index) return@launch
            if (details == null) {
                _ui.update {
                    it.copy(
                        detailsLoading = false,
                        error = playbackErrorMessage(failure, "Could not play this Short"),
                    )
                }
                return@launch
            }
            val media = details.playable(720)
            if (media == null) {
                _ui.update {
                    it.copy(detailsLoading = false, error = "No playable stream was found")
                }
                return@launch
            }
            player.play(media, details.video)
            player.player.repeatMode = androidx.media3.common.Player.REPEAT_MODE_ONE
            player.player.volume = if (_ui.value.muted) 0f else 1f
            _ui.update { it.copy(detailsLoading = false, playing = true, error = null) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopPlayback()
    }
}
