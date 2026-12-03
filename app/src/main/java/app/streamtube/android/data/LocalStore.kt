package app.streamtube.android.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

internal val Context.appDataStore by preferencesDataStore(name = "streamtube")

class LocalStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val HISTORY = stringPreferencesKey("history")
        val WATCH_LATER = stringPreferencesKey("watch_later")
        val SUBSCRIPTIONS = stringPreferencesKey("subscriptions")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
    }

    val history: Flow<List<HistoryEntry>> = context.appDataStore.data.map { prefs ->
        decodeList<HistoryEntry>(prefs[Keys.HISTORY])
    }

    val watchLater: Flow<List<VideoItem>> = context.appDataStore.data.map { prefs ->
        decodeList<VideoItem>(prefs[Keys.WATCH_LATER])
    }

    val subscriptions: Flow<List<SavedChannel>> = context.appDataStore.data.map { prefs ->
        decodeList<SavedChannel>(prefs[Keys.SUBSCRIPTIONS])
    }

    val recentSearches: Flow<List<String>> = context.appDataStore.data.map { prefs ->
        decodeList<String>(prefs[Keys.RECENT_SEARCHES])
    }

    suspend fun addHistory(video: VideoItem, positionMs: Long = 0L) {
        context.appDataStore.edit { prefs ->
            val entries = decodeList<HistoryEntry>(prefs[Keys.HISTORY]).toMutableList()
            entries.removeAll { it.video.id == video.id }
            entries.add(
                0,
                HistoryEntry(
                    video = video,
                    positionMs = positionMs,
                    watchedAt = System.currentTimeMillis(),
                ),
            )
            prefs[Keys.HISTORY] = json.encodeToString(entries.take(200))
        }
    }

    suspend fun updateHistoryPosition(videoId: String, positionMs: Long) {
        context.appDataStore.edit { prefs ->
            val entries = decodeList<HistoryEntry>(prefs[Keys.HISTORY]).toMutableList()
            val index = entries.indexOfFirst { it.video.id == videoId }
            if (index >= 0) {
                entries[index] = entries[index].copy(positionMs = positionMs)
                prefs[Keys.HISTORY] = json.encodeToString(entries)
            }
        }
    }

    suspend fun historyPosition(videoId: String): Long {
        val raw = context.appDataStore.data.first()[Keys.HISTORY]
        return decodeList<HistoryEntry>(raw)
            .firstOrNull { it.video.id == videoId }
            ?.positionMs ?: 0L
    }

    suspend fun removeHistory(videoId: String) {
        context.appDataStore.edit { prefs ->
            val entries = decodeList<HistoryEntry>(prefs[Keys.HISTORY])
                .filterNot { it.video.id == videoId }
            prefs[Keys.HISTORY] = json.encodeToString(entries)
        }
    }

    suspend fun clearHistory() {
        context.appDataStore.edit { prefs -> prefs.remove(Keys.HISTORY) }
    }

    suspend fun toggleWatchLater(video: VideoItem): Boolean {
        var saved = false
        context.appDataStore.edit { prefs ->
            val items = decodeList<VideoItem>(prefs[Keys.WATCH_LATER]).toMutableList()
            if (items.any { it.id == video.id }) {
                items.removeAll { it.id == video.id }
                saved = false
            } else {
                items.add(0, video)
                saved = true
            }
            prefs[Keys.WATCH_LATER] = json.encodeToString(items)
        }
        return saved
    }

    suspend fun clearWatchLater() {
        context.appDataStore.edit { prefs -> prefs.remove(Keys.WATCH_LATER) }
    }

    suspend fun addSubscription(channel: SavedChannel) {
        context.appDataStore.edit { prefs ->
            val channels = decodeList<SavedChannel>(prefs[Keys.SUBSCRIPTIONS]).toMutableList()
            channels.removeAll { it.id == channel.id }
            channels.add(0, channel.copy(addedAt = System.currentTimeMillis()))
            prefs[Keys.SUBSCRIPTIONS] = json.encodeToString(channels)
        }
    }

    suspend fun removeSubscription(channelId: String) {
        context.appDataStore.edit { prefs ->
            val channels = decodeList<SavedChannel>(prefs[Keys.SUBSCRIPTIONS])
                .filterNot { it.id == channelId }
            prefs[Keys.SUBSCRIPTIONS] = json.encodeToString(channels)
        }
    }

    suspend fun addRecentSearch(query: String) {
        if (query.isBlank()) return
        context.appDataStore.edit { prefs ->
            val searches = decodeList<String>(prefs[Keys.RECENT_SEARCHES]).toMutableList()
            searches.removeAll { it.equals(query, ignoreCase = true) }
            searches.add(0, query.trim())
            prefs[Keys.RECENT_SEARCHES] = json.encodeToString(searches.take(12))
        }
    }

    suspend fun clearRecentSearches() {
        context.appDataStore.edit { prefs -> prefs.remove(Keys.RECENT_SEARCHES) }
    }

    private inline fun <reified T> decodeList(raw: String?): List<T> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<T>>(raw) }.getOrDefault(emptyList())
    }
}
