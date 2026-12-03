package app.streamtube.android.ui.subscriptions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.streamtube.android.data.AppContainer
import app.streamtube.android.data.ChannelItem
import app.streamtube.android.data.GoogleUser
import app.streamtube.android.data.SavedChannel
import app.streamtube.android.data.VideoItem
import app.streamtube.android.data.YouTubeUnauthorizedException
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
    val googleUser: GoogleUser? = null,
    val googleBusy: Boolean = false,
    val accountChannels: List<ChannelItem> = emptyList(),
    val accountLoading: Boolean = false,
    val accountError: String? = null,
    val importing: Boolean = false,
)

class SubscriptionsViewModel(private val container: AppContainer) : ViewModel() {

    private val _ui = MutableStateFlow(SubscriptionsUiState())
    val ui: StateFlow<SubscriptionsUiState> = _ui.asStateFlow()

    private var accountEmail: String? = null

    init {
        viewModelScope.launch {
            container.localStore.subscriptions.collect { channels ->
                val changed = channels.map { it.id } != _ui.value.channels.map { it.id }
                _ui.update { it.copy(channels = channels) }
                if (changed) load(refreshing = _ui.value.loaded)
            }
        }
        viewModelScope.launch {
            container.googleAuth.state.collect { auth ->
                _ui.update { it.copy(googleUser = auth.user, googleBusy = auth.busy) }
                if (auth.user == null) {
                    accountEmail = null
                    _ui.update {
                        it.copy(
                            accountChannels = emptyList(),
                            accountLoading = false,
                            accountError = null,
                        )
                    }
                } else if (auth.user.email != accountEmail) {
                    accountEmail = auth.user.email
                    loadAccountChannels()
                }
            }
        }
    }

    fun refresh() {
        load(refreshing = true)
        if (_ui.value.googleUser != null) loadAccountChannels(force = true)
    }

    fun refreshAccount() {
        loadAccountChannels(force = true)
    }

    fun importAccountChannels() {
        val channels = _ui.value.accountChannels
        if (channels.isEmpty() || _ui.value.importing) return
        viewModelScope.launch {
            _ui.update { it.copy(importing = true) }
            channels.forEach { channel ->
                container.localStore.addSubscription(
                    SavedChannel(
                        id = channel.id,
                        name = channel.name,
                        url = channel.url,
                        avatar = channel.avatar,
                    ),
                )
            }
            _ui.update { it.copy(importing = false) }
        }
    }

    private fun loadAccountChannels(force: Boolean = false) {
        val user = container.googleAuth.state.value.user ?: return
        if (!force && _ui.value.accountLoading) return
        viewModelScope.launch {
            _ui.update { it.copy(accountLoading = true, accountError = null) }
            val token = container.googleAuth.accessToken()
            if (token == null) {
                _ui.update {
                    it.copy(
                        accountLoading = false,
                        accountError = "Google authorization is required. Sign in again.",
                    )
                }
                return@launch
            }
            runCatching { container.accountClient.subscriptions(token) }
                .onSuccess { channels ->
                    _ui.update {
                        it.copy(
                            accountChannels = channels,
                            accountLoading = false,
                            accountError = null,
                        )
                    }
                }
                .onFailure { error ->
                    _ui.update {
                        it.copy(
                            accountLoading = false,
                            accountError = if (error is YouTubeUnauthorizedException) {
                                "Google authorization expired. Sign in again."
                            } else {
                                error.message ?: "Could not load your Google subscriptions"
                            },
                        )
                    }
                }
        }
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
