package app.streamtube.android.data

import android.content.Context
import android.util.Log
import android.webkit.CookieManager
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

    /** Returns the current raw cookie, or null when none is stored. */
    fun current(): String? = _cookie.value

    /**
     * Validates whether the stored cookie can produce a working SAPISIDHASH for YouTube playback.
     * Returns null when no cookie is stored, or when the cookie has no SAPISID/__Secure-3PAPISID.
     */
    fun isCookieValid(): Boolean {
        val c = _cookie.value
        val result = c != null && YouTubeCookies.sapisidHash(c) != null
        Log.d(TAG, "isCookieValid result=$result")
        return result
    }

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
        // Also sign out of the in-app WebView, otherwise reopening the sign-in dialog would
        // silently import the same session again.
        try {
            CookieManager.getInstance().apply {
                removeAllCookies(null)
                flush()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not clear the WebView cookie jar", e)
        }
    }

    private companion object {
        const val TAG = "YouTubeCookieStore"
        const val PREFS = "streamtube_youtube_auth"
        const val KEY = "cookies"
    }
}
