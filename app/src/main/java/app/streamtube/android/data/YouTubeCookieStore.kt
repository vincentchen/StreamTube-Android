package app.streamtube.android.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Stores the cookies of a signed-in YouTube browser session. They authenticate InnerTube playback
 * requests, which is how the app gets past "Sign in to confirm you're not a bot" on networks where
 * YouTube blocks guest traffic.
 *
 * The value is kept in app-private preferences and is never uploaded anywhere.
 */
class YouTubeCookieStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _cookie = MutableStateFlow(YouTubeCookies.normalize(prefs.getString(KEY, null)))

    val cookie: StateFlow<String?> = _cookie.asStateFlow()

    fun current(): String? = _cookie.value

    /** Returns false when the pasted value has no cookies or cannot authenticate playback. */
    fun save(raw: String): Boolean {
        val normalized = YouTubeCookies.normalize(raw) ?: return false
        if (YouTubeCookies.sapisidHash(normalized) == null) return false
        prefs.edit().putString(KEY, normalized).apply()
        _cookie.value = normalized
        return true
    }

    fun clear() {
        prefs.edit().remove(KEY).apply()
        _cookie.value = null
    }

    private companion object {
        const val PREFS = "streamtube_youtube_auth"
        const val KEY = "cookies"
    }
}
