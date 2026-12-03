@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package app.streamtube.android.ui.watch

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.streamtube.android.data.AppContainer
import app.streamtube.android.data.Branding
import app.streamtube.android.data.CommentItem
import app.streamtube.android.data.MediaStream
import app.streamtube.android.data.PlayableMedia
import app.streamtube.android.data.RydData
import app.streamtube.android.data.Settings
import app.streamtube.android.data.SponsorCategories
import app.streamtube.android.data.SponsorSegment
import app.streamtube.android.data.StreamDetails
import app.streamtube.android.data.playable
import app.streamtube.android.util.playbackErrorMessage
import app.streamtube.android.player.PlayerState
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import org.schabi.newpipe.extractor.Page
import kotlin.math.abs

data class WatchUiState(
    val details: StreamDetails? = null,
    val loading: Boolean = true,
    val error: String? = null,
    val branding: Branding? = null,
    val ryd: RydData? = null,
    val segments: List<SponsorSegment> = emptyList(),
    val selectedQuality: Int = 1080,
    val saved: Boolean = false,
    val skippedMessage: String? = null,
    val comments: List<CommentItem> = emptyList(),
    val commentsLoading: Boolean = false,
    val commentsError: String? = null,
    val commentsNext: Page? = null,
    val nextUpId: String? = null,
) {
    val displayTitle: String
        get() = branding?.title?.takeIf { it.isNotBlank() } ?: details?.video?.title.orEmpty()

    val displayThumbnail: String
        get() = branding?.thumbnailUrl?.takeIf { it.isNotBlank() } ?: details?.video?.thumbnail.orEmpty()
}

class WatchViewModel(
    private val videoId: String,
    private val container: AppContainer,
) : ViewModel() {

    private val repository = container.repository
    private val player = container.player
    private val localStore = container.localStore

    private val _ui = MutableStateFlow(WatchUiState())
    val ui: StateFlow<WatchUiState> = _ui.asStateFlow()

    val settings: StateFlow<Settings> = container.settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    val playerState: StateFlow<PlayerState> = player.state

    private val skipped = mutableSetOf<String>()
    private var lastSavedPosition = 0L
    private var lastKnownPosition = 0L
    private var messageJob: Job? = null

    init {
        load()
        viewModelScope.launch {
            localStore.watchLater.collect { items ->
                _ui.update { it.copy(saved = items.any { video -> video.id == videoId }) }
            }
        }
        viewModelScope.launch {
            player.state.collect { state ->
                if (state.videoId != videoId) return@collect
                if (state.positionMs > 0) lastKnownPosition = state.positionMs
                if (state.positionMs > 0 && abs(state.positionMs - lastSavedPosition) > 10_000) {
                    lastSavedPosition = state.positionMs
                    localStore.updateHistoryPosition(videoId, state.positionMs)
                }
                handleSponsorSkip(state)
                handleAutoplay(state)
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null) }
            runCatching {
                repository.streamDetails("https://www.youtube.com/watch?v=$videoId")
            }.onSuccess { details ->
                val resume = runCatching { localStore.historyPosition(videoId) }.getOrDefault(0L)
                val durationMs = details.video.durationSeconds * 1000
                val start = if (
                    resume > 5_000 &&
                    (durationMs <= 0 || resume < durationMs - 10_000)
                ) {
                    resume
                } else {
                    0L
                }
                val quality = settings.value.defaultQuality
                _ui.update {
                    it.copy(
                        details = details,
                        loading = false,
                        selectedQuality = quality,
                    )
                }
                play(details, quality, start)
                localStore.addHistory(details.video, start)
                loadExtras(details.video.id)
                loadComments()
            }.onFailure { error ->
                _ui.update {
                    it.copy(
                        loading = false,
                        error = playbackErrorMessage(error, "Could not load this video"),
                    )
                }
            }
        }
    }

    fun ensurePlaying() {
        val details = _ui.value.details ?: return
        if (player.currentVideo.value?.id == videoId) return
        val start = lastKnownPosition.takeIf { it > 5_000 } ?: 0L
        play(details, _ui.value.selectedQuality, start)
    }

    fun consumeNextUp() {
        _ui.update { it.copy(nextUpId = null) }
    }

    fun setQuality(height: Int) {
        val details = _ui.value.details ?: return
        _ui.update { it.copy(selectedQuality = height) }
        play(details, height, player.state.value.positionMs)
    }

    fun setSpeed(speed: Float) {
        player.setSpeed(speed)
    }

    fun toggleSave() {
        val details = _ui.value.details ?: return
        viewModelScope.launch {
            val saved = localStore.toggleWatchLater(details.video)
            _ui.update { it.copy(saved = saved) }
        }
    }

    fun loadMoreComments() {
        val next = _ui.value.commentsNext ?: return
        if (_ui.value.commentsLoading) return
        val details = _ui.value.details ?: return
        _ui.update { it.copy(commentsLoading = true) }
        viewModelScope.launch {
            runCatching { repository.comments(details.video.watchUrl, next) }
                .onSuccess { page ->
                    _ui.update { current ->
                        current.copy(
                            comments = current.comments + page.items,
                            commentsNext = page.next,
                            commentsLoading = false,
                        )
                    }
                }
                .onFailure {
                    _ui.update { it.copy(commentsLoading = false) }
                }
        }
    }

    private fun play(details: StreamDetails, quality: Int, startMs: Long) {
        val media = details.playable(quality, startMs)
        if (media == null) {
            _ui.update { it.copy(error = "No playable stream was found") }
            return
        }
        player.play(media, details.video)
    }

    private fun loadExtras(id: String) {
        viewModelScope.launch {
            supervisorScope {
                val settings = settings.value
                val branding = async {
                    if (settings.deArrow) container.deArrow.branding(id) else null
                }
                val ryd = async {
                    if (settings.ryd) container.ryd.votes(id) else null
                }
                val segments = async {
                    if (settings.sponsorBlock) {
                        container.sponsorBlock.segments(id, settings.sponsorCategories)
                    } else {
                        emptyList()
                    }
                }
                _ui.update {
                    it.copy(
                        branding = branding.await(),
                        ryd = ryd.await(),
                        segments = segments.await(),
                    )
                }
            }
        }
    }

    private fun loadComments() {
        val details = _ui.value.details ?: return
        _ui.update { it.copy(commentsLoading = true, commentsError = null) }
        viewModelScope.launch {
            runCatching { repository.comments(details.video.watchUrl, null) }
                .onSuccess { page ->
                    _ui.update {
                        it.copy(
                            comments = page.items,
                            commentsNext = page.next,
                            commentsLoading = false,
                        )
                    }
                }
                .onFailure { error ->
                    _ui.update {
                        it.copy(
                            commentsLoading = false,
                            commentsError = error.message ?: "Comments unavailable",
                        )
                    }
                }
        }
    }

    private fun handleSponsorSkip(state: PlayerState) {
        val current = settings.value
        if (!current.sponsorBlock) return
        val segments = _ui.value.segments
        if (segments.isEmpty() || state.positionMs <= 0) return
        val position = state.positionMs / 1000.0
        val segment = segments.firstOrNull {
            position >= it.startSeconds &&
                position < it.endSeconds - 0.25 &&
                it.category in current.sponsorCategories
        } ?: return
        val key = segment.uuid.ifBlank { "${segment.startSeconds}-${segment.endSeconds}" }
        if (!skipped.add(key)) return
        player.seekTo((segment.endSeconds * 1000).toLong())
        showSkipMessage("Skipped ${SponsorCategories.toMap()[segment.category] ?: segment.category}")
    }

    private fun handleAutoplay(state: PlayerState) {
        if (!state.ended) return
        val details = _ui.value.details ?: return
        if (!settings.value.autoplay) return
        if (_ui.value.nextUpId != null) return
        val next = details.related.firstOrNull { it.id != details.video.id } ?: return
        _ui.update { it.copy(nextUpId = next.id) }
    }

    private fun showSkipMessage(text: String) {
        _ui.update { it.copy(skippedMessage = text) }
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            delay(3000)
            _ui.update { it.copy(skippedMessage = null) }
        }
    }
}
