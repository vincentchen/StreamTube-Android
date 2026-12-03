package app.streamtube.android.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.streamtube.android.data.HomeCategory
import app.streamtube.android.data.VideoItem
import app.streamtube.android.data.YouTubeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HomeUiState(
    val category: HomeCategory = HomeCategory.FOR_YOU,
    val videos: List<VideoItem> = emptyList(),
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
)

class HomeViewModel(private val repository: YouTubeRepository) : ViewModel() {

    private val _ui = MutableStateFlow(HomeUiState())
    val ui: StateFlow<HomeUiState> = _ui.asStateFlow()

    private val cache = mutableMapOf<HomeCategory, List<VideoItem>>()

    init {
        load(HomeCategory.FOR_YOU)
    }

    fun select(category: HomeCategory) {
        if (category == _ui.value.category) return
        val cached = cache[category]
        _ui.update {
            it.copy(
                category = category,
                videos = cached.orEmpty(),
                loading = cached == null,
                error = null,
            )
        }
        if (cached == null) load(category)
    }

    fun refresh() {
        load(_ui.value.category, refreshing = true)
    }

    private fun load(category: HomeCategory, refreshing: Boolean = false) {
        viewModelScope.launch {
            _ui.update {
                it.copy(
                    loading = !refreshing && it.videos.isEmpty(),
                    refreshing = refreshing,
                    error = null,
                )
            }
            runCatching { repository.home(category) }
                .onSuccess { videos ->
                    cache[category] = videos
                    _ui.update {
                        if (it.category == category) {
                            it.copy(videos = videos, loading = false, refreshing = false)
                        } else {
                            it.copy(loading = false, refreshing = false)
                        }
                    }
                }
                .onFailure { error ->
                    _ui.update {
                        it.copy(
                            loading = false,
                            refreshing = false,
                            error = error.message ?: "Could not load the feed",
                        )
                    }
                }
        }
    }
}
