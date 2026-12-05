package app.streamtube.android.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, DARK, LIGHT }

/** In-app language. [tag] is an IETF language tag, empty for "follow the system". */
enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    SIMPLIFIED_CHINESE("zh-CN"),
}

data class Settings(
    val theme: ThemeMode = ThemeMode.DARK,
    val sponsorBlock: Boolean = true,
    val sponsorCategories: Set<String> = setOf("sponsor", "selfpromo", "interaction"),
    val deArrow: Boolean = true,
    val ryd: Boolean = true,
    val autoplay: Boolean = true,
    val defaultQuality: Int = 1080,
)

class SettingsStore(private val context: Context) {

    private val languagePrefs = context.getSharedPreferences(LANGUAGE_PREFS, Context.MODE_PRIVATE)

    private val _language = MutableStateFlow(readLanguage())

    /** The language chosen in Settings, applied by the activity's base context. */
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    /** Synchronous read, used from [android.app.Activity.attachBaseContext]. */
    fun currentLanguage(): AppLanguage = readLanguage()

    fun setLanguage(language: AppLanguage) {
        languagePrefs.edit().putString(LANGUAGE_KEY, language.tag).apply()
        _language.value = readLanguage()
    }

    private fun readLanguage(): AppLanguage {
        val tag = languagePrefs.getString(LANGUAGE_KEY, "").orEmpty()
        return AppLanguage.entries.firstOrNull { it.tag == tag } ?: AppLanguage.SYSTEM
    }

    private object Keys {
        val THEME = stringPreferencesKey("settings_theme")
        val SPONSOR_BLOCK = booleanPreferencesKey("settings_sponsor_block")
        val SPONSOR_CATEGORIES = stringPreferencesKey("settings_sponsor_categories")
        val DEARROW = booleanPreferencesKey("settings_dearrow")
        val RYD = booleanPreferencesKey("settings_ryd")
        val AUTOPLAY = booleanPreferencesKey("settings_autoplay")
        val QUALITY = intPreferencesKey("settings_quality")
    }

    val settings: Flow<Settings> = context.appDataStore.data.map { prefs ->
        Settings(
            theme = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME] ?: ThemeMode.DARK.name)
            }.getOrDefault(ThemeMode.DARK),
            sponsorBlock = prefs[Keys.SPONSOR_BLOCK] ?: true,
            sponsorCategories = (prefs[Keys.SPONSOR_CATEGORIES]
                ?: "sponsor,selfpromo,interaction")
                .split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet(),
            deArrow = prefs[Keys.DEARROW] ?: true,
            ryd = prefs[Keys.RYD] ?: true,
            autoplay = prefs[Keys.AUTOPLAY] ?: true,
            defaultQuality = prefs[Keys.QUALITY] ?: 1080,
        )
    }

    suspend fun setTheme(mode: ThemeMode) = edit { it.copy(theme = mode) }

    suspend fun setSponsorBlock(enabled: Boolean) = edit { it.copy(sponsorBlock = enabled) }

    suspend fun setSponsorCategory(category: String, enabled: Boolean) = edit { current ->
        val categories = current.sponsorCategories.toMutableSet()
        if (enabled) categories.add(category) else categories.remove(category)
        current.copy(sponsorCategories = categories)
    }

    suspend fun setDeArrow(enabled: Boolean) = edit { it.copy(deArrow = enabled) }

    suspend fun setRyd(enabled: Boolean) = edit { it.copy(ryd = enabled) }

    suspend fun setAutoplay(enabled: Boolean) = edit { it.copy(autoplay = enabled) }

    suspend fun setDefaultQuality(height: Int) = edit { it.copy(defaultQuality = height) }

    private suspend fun edit(transform: (Settings) -> Settings) {
        context.appDataStore.edit { prefs ->
            val current = Settings(
                theme = runCatching {
                    ThemeMode.valueOf(prefs[Keys.THEME] ?: ThemeMode.DARK.name)
                }.getOrDefault(ThemeMode.DARK),
                sponsorBlock = prefs[Keys.SPONSOR_BLOCK] ?: true,
                sponsorCategories = (prefs[Keys.SPONSOR_CATEGORIES]
                    ?: "sponsor,selfpromo,interaction")
                    .split(',')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .toSet(),
                deArrow = prefs[Keys.DEARROW] ?: true,
                ryd = prefs[Keys.RYD] ?: true,
                autoplay = prefs[Keys.AUTOPLAY] ?: true,
                defaultQuality = prefs[Keys.QUALITY] ?: 1080,
            )
            val next = transform(current)
            prefs[Keys.THEME] = next.theme.name
            prefs[Keys.SPONSOR_BLOCK] = next.sponsorBlock
            prefs[Keys.SPONSOR_CATEGORIES] = next.sponsorCategories.joinToString(",")
            prefs[Keys.DEARROW] = next.deArrow
            prefs[Keys.RYD] = next.ryd
            prefs[Keys.AUTOPLAY] = next.autoplay
            prefs[Keys.QUALITY] = next.defaultQuality
        }
    }

    private companion object {
        const val LANGUAGE_PREFS = "streamtube_language"
        const val LANGUAGE_KEY = "language_tag"
    }
}
