package app.streamtube.android.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.streamtube.android.data.FeedEntry
import app.streamtube.android.data.LocalStore
import app.streamtube.android.data.YouTubeRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val suggestions: List<String> = emptyList(),
    val recent: List<String> = emptyList(),
    val filter: String = "all",
    val items: List<FeedEntry> = emptyList(),
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val searched: Boolean = false,
    val error: String? = null,
    val continuation: String? = null,
)

class SearchViewModel(
    private val repository: YouTubeRepository,
    private val localStore: LocalStore,
) : ViewModel() {

    private val _ui = MutableStateFlow(SearchUiState())
    val ui: StateFlow<SearchUiState> = _ui.asStateFlow()

    private var suggestionJob: Job? = null

    init {
        viewModelScope.launch {
            localStore.recentSearches.collect { recent ->
                _ui.update { it.copy(recent = recent) }
            }
        }
    }

    fun onQueryChange(query: String) {
        _ui.update { it.copy(query = query, searched = false) }
        suggestionJob?.cancel()
        if (query.isBlank()) {
            _ui.update { it.copy(suggestions = emptyList()) }
            return
        }
        suggestionJob = viewModelScope.launch {
            delay(250)
            val suggestions = runCatching { repository.suggestions(query) }.getOrDefault(emptyList())
            if (_ui.value.query == query) {
                _ui.update { it.copy(suggestions = suggestions) }
            }
        }
    }

    fun submit(query: String = _ui.value.query) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        _ui.update {
            it.copy(
                query = trimmed,
                suggestions = emptyList(),
                loading = true,
                error = null,
                items = emptyList(),
                continuation = null,
                searched = true,
            )
        }
        viewModelScope.launch {
            localStore.addRecentSearch(trimmed)
            runCatching { repository.search(trimmed, filterParam(_ui.value.filter)) }
                .onSuccess { result ->
                    _ui.update {
                        it.copy(
                            items = result.items,
                            continuation = result.continuation,
                            loading = false,
                        )
                    }
                }
                .onFailure { error ->
                    _ui.update {
                        it.copy(
                            loading = false,
                            error = error.message ?: "Search failed",
                        )
                    }
                }
        }
    }

    fun setFilter(filter: String) {
        if (filter == _ui.value.filter) return
        _ui.update { it.copy(filter = filter) }
        if (_ui.value.query.isNotBlank()) submit(_ui.value.query)
    }

    fun loadMore() {
        val state = _ui.value
        val continuation = state.continuation ?: return
        if (state.loadingMore || state.loading) return
        _ui.update { it.copy(loadingMore = true) }
        viewModelScope.launch {
            runCatching {
                repository.search(state.query, filterParam(state.filter), continuation)
            }.onSuccess { result ->
                _ui.update { current ->
                    val existing = current.items.toMutableList()
                    val seen = existing.map { it.key() }.toMutableSet()
                    result.items.forEach { if (seen.add(it.key())) existing.add(it) }
                    current.copy(
                        items = existing,
                        continuation = result.continuation,
                        loadingMore = false,
                    )
                }
            }.onFailure {
                _ui.update { it.copy(loadingMore = false) }
            }
        }
    }

    fun clear() {
        suggestionJob?.cancel()
        _ui.update { it.copy(query = "", suggestions = emptyList(), searched = false) }
    }

    fun clearRecentSearches() {
        viewModelScope.launch { localStore.clearRecentSearches() }
    }

    fun useRecent(query: String) {
        _ui.update { it.copy(query = query) }
        submit(query)
    }

    private fun filterParam(filter: String): String? = when (filter) {
        "videos" -> "videos"
        "channels" -> "channels"
        else -> null
    }

    private fun FeedEntry.key(): String = when (this) {
        is FeedEntry.Video -> "v:${video.id}"
        is FeedEntry.Channel -> "c:${channel.id}"
    }
}
