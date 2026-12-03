package app.streamtube.android.ui.channel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.streamtube.android.data.AppContainer
import app.streamtube.android.data.ChannelDetails
import app.streamtube.android.data.ChannelTab
import app.streamtube.android.data.FeedEntry
import app.streamtube.android.data.SavedChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.schabi.newpipe.extractor.Page

data class ChannelUiState(
    val details: ChannelDetails? = null,
    val items: List<FeedEntry> = emptyList(),
    val selectedTab: String = "videos",
    val loading: Boolean = true,
    val loadingTab: Boolean = false,
    val loadingMore: Boolean = false,
    val error: String? = null,
    val subscribed: Boolean = false,
    val next: Page? = null,
)

class ChannelViewModel(
    private val url: String,
    private val container: AppContainer,
) : ViewModel() {

    private val repository = container.repository

    private val _ui = MutableStateFlow(ChannelUiState())
    val ui: StateFlow<ChannelUiState> = _ui.asStateFlow()

    init {
        load()
        viewModelScope.launch {
            container.localStore.subscriptions.collect { channels ->
                _ui.update { state ->
                    state.copy(subscribed = channels.any { it.matches(url) })
                }
            }
        }
    }

    fun load() {
        viewModelScope.launch {
            _ui.update { it.copy(loading = true, error = null) }
            runCatching { repository.channel(url) }
                .onSuccess { details ->
                    val initialTab = details.tabs.firstOrNull() ?: ChannelTab("videos", "Videos", "$url/videos")
                    _ui.update {
                        it.copy(
                            details = details,
                            loading = false,
                            selectedTab = initialTab.key,
                        )
                    }
                    loadTab(initialTab)
                }
                .onFailure { error ->
                    _ui.update {
                        it.copy(
                            loading = false,
                            error = error.message ?: "Could not load this channel",
                        )
                    }
                }
        }
    }

    fun selectTab(tab: ChannelTab) {
        if (tab.key == _ui.value.selectedTab && _ui.value.items.isNotEmpty()) return
        _ui.update {
            it.copy(
                selectedTab = tab.key,
                items = emptyList(),
                next = null,
                error = null,
            )
        }
        loadTab(tab)
    }

    private fun loadTab(tab: ChannelTab) {
        viewModelScope.launch {
            _ui.update { it.copy(loadingTab = true) }
            runCatching { repository.channelPage(tab.url, null) }
                .onSuccess { page ->
                    _ui.update {
                        it.copy(
                            items = page.items,
                            next = page.next,
                            loadingTab = false,
                        )
                    }
                }
                .onFailure { error ->
                    _ui.update {
                        it.copy(
                            loadingTab = false,
                            error = error.message ?: "Could not load this tab",
                        )
                    }
                }
        }
    }

    fun loadMore() {
        val state = _ui.value
        val next = state.next ?: return
        val tab = state.details?.tabs?.firstOrNull { it.key == state.selectedTab } ?: return
        if (state.loadingMore || state.loadingTab) return
        _ui.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            runCatching { repository.channelPage(tab.url, next) }
                .onSuccess { page ->
                    _ui.update { current ->
                        val items = current.items.toMutableList()
                        val seen = items.map { it.key() }.toMutableSet()
                        page.items.forEach { if (seen.add(it.key())) items.add(it) }
                        current.copy(items = items, next = page.next, loadingMore = false)
                    }
                }
                .onFailure {
                    _ui.update { it.copy(loadingMore = false) }
                }
        }
    }

    fun toggleSubscription() {
        val details = _ui.value.details ?: return
        viewModelScope.launch {
            if (_ui.value.subscribed) {
                container.localStore.removeSubscription(details.id)
            } else {
                container.localStore.addSubscription(
                    SavedChannel(
                        id = details.id.ifBlank {
                            app.streamtube.android.util.channelIdFromUrl(details.url).orEmpty()
                        },
                        name = details.name,
                        url = details.url,
                        avatar = details.avatar,
                    ),
                )
            }
        }
    }

    private fun SavedChannel.matches(channelUrl: String): Boolean {
        if (id.isNotBlank() && channelUrl.contains(id)) return true
        return url.isNotBlank() && (channelUrl == url || channelUrl.startsWith(url))
    }

    private fun FeedEntry.key(): String = when (this) {
        is FeedEntry.Video -> "v:${video.id}"
        is FeedEntry.Channel -> "c:${channel.id}"
    }
}
