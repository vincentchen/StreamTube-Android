package app.streamtube.android.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.streamtube.android.data.AppContainer
import app.streamtube.android.data.HistoryEntry
import app.streamtube.android.data.VideoItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val history: List<HistoryEntry> = emptyList(),
    val watchLater: List<VideoItem> = emptyList(),
    val tab: String = "history",
)

class LibraryViewModel(private val container: AppContainer) : ViewModel() {

    private val store = container.localStore

    private val _ui = MutableStateFlow(LibraryUiState())
    val ui: StateFlow<LibraryUiState> = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            store.history.collect { history ->
                _ui.update { it.copy(history = history) }
            }
        }
        viewModelScope.launch {
            store.watchLater.collect { items ->
                _ui.update { it.copy(watchLater = items) }
            }
        }
    }

    fun selectTab(tab: String) {
        _ui.update { it.copy(tab = tab) }
    }

    fun removeHistory(videoId: String) {
        viewModelScope.launch { store.removeHistory(videoId) }
    }

    fun clearHistory() {
        viewModelScope.launch { store.clearHistory() }
    }

    fun removeWatchLater(video: VideoItem) {
        viewModelScope.launch { store.toggleWatchLater(video) }
    }

    fun clearWatchLater() {
        viewModelScope.launch { store.clearWatchLater() }
    }
}
