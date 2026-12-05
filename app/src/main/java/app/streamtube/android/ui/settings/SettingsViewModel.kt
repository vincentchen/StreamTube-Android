package app.streamtube.android.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.streamtube.android.data.AppContainer
import app.streamtube.android.data.AppLanguage
import app.streamtube.android.data.Settings
import app.streamtube.android.data.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    val settings: StateFlow<Settings> = container.settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch { container.settingsStore.setTheme(mode) }
    }

    /** Writes synchronously so the caller can recreate the activity right away. */
    fun setLanguage(language: AppLanguage) {
        container.settingsStore.setLanguage(language)
    }

    fun setSponsorBlock(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.setSponsorBlock(enabled) }
    }

    fun setSponsorCategory(category: String, enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.setSponsorCategory(category, enabled) }
    }

    fun setDeArrow(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.setDeArrow(enabled) }
    }

    fun setRyd(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.setRyd(enabled) }
    }

    fun setAutoplay(enabled: Boolean) {
        viewModelScope.launch { container.settingsStore.setAutoplay(enabled) }
    }

    fun setDefaultQuality(height: Int) {
        viewModelScope.launch { container.settingsStore.setDefaultQuality(height) }
    }
}
