package app.streamtube.android.ui.subscriptions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.streamtube.android.data.AppContainer
import app.streamtube.android.data.SavedChannel
import app.streamtube.android.data.VideoItem
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SubscriptionsUiState(
    val channels: List<SavedChannel> = emptyList(),
    val videos: List<VideoItem> = emptyList(),
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val loaded: Boolean = false,
)

class SubscriptionsViewModel(private val container: AppContainer) : ViewModel() {

    private val _ui = MutableStateFlow(SubscriptionsUiState())
    val ui: StateFlow<SubscriptionsUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            container.localStore.subscriptions.collect { channels ->
                val changed = channels.map { it.id } != _ui.value.channels.map { it.id }
                _ui.update { it.copy(channels = channels) }
                if (changed) load(refreshing = _ui.value.loaded)
            }
        }
    }

    fun refresh() {
        load(refreshing = true)
    }

    private fun load(refreshing: Boolean) {
        val channels = _ui.value.channels
        if (channels.isEmpty()) {
            _ui.update {
                it.copy(
                    videos = emptyList(),
                    loading = false,
                    refreshing = false,
                    loaded = true,
                    error = null,
                )
            }
            return
        }
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    loading = !refreshing && it.videos.isEmpty(),
                    refreshing = refreshing,
                    error = null,
                )
            }
            val videos = runCatching {
                coroutineScope {
                    channels.map { channel ->
                        async {
                            runCatching { container.repository.channelFeed(channel.id) }
                                .getOrDefault(emptyList())
                        }
                    }.awaitAll()
                }
            }.getOrDefault(emptyList())
                .flatten()
                .distinctBy { it.id }
                .sortedByDescending { it.publishedAtMs }
                .take(120)

            _ui.update {
                it.copy(
                    videos = videos,
                    loading = false,
                    refreshing = false,
                    loaded = true,
                    error = if (videos.isEmpty()) {
                        "No uploads found. Pull to refresh."
                    } else {
                        null
                    },
                )
            }
        }
    }

    fun remove(channel: SavedChannel) {
        viewModelScope.launch {
            container.localStore.removeSubscription(channel.id)
        }
    }
}
