package app.streamtube.android.data

import java.security.MessageDigest

/**
 * Helpers for the YouTube "cookie login" used by playback.
 *
 * YouTube's InnerTube web endpoints authenticate with the cookies of a signed-in browser session
 * plus a `SAPISIDHASH` authorization header. This is the same mechanism yt-dlp uses when it is
 * given `--cookies`; OAuth bearer tokens from the Data API are not accepted for playback.
 */
object YouTubeCookies {

    /** Parses a pasted `Cookie:` header into a normalized `a=b; c=d` string. */
    fun normalize(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val withoutPrefix = raw
            .replace("\r", ";")
            .replace("\n", ";")
            .trim()
            .removePrefix("Cookie:")
            .removePrefix("cookie:")
        val pairs = withoutPrefix
            .split(';')
            .map { it.trim() }
            .filter { it.contains('=') }
        if (pairs.isEmpty()) return null
        return pairs.joinToString("; ")
    }

    fun value(cookie: String, name: String): String? = cookie
        .split(';')
        .map { it.trim() }
        .firstOrNull { it.startsWith("$name=") }
        ?.substringAfter('=')
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

    /**
     * Builds the `Authorization: SAPISIDHASH <timestamp>_<sha1>` header YouTube expects.
     * Returns null when the cookie has no SAPISID (the session is not usable for playback).
     */
    fun sapisidHash(cookie: String, timestampSeconds: Long = System.currentTimeMillis() / 1000): String? {
        val sapisid = value(cookie, "SAPISID")
            ?: value(cookie, "__Secure-3PAPISID")
            ?: return null
        val digest = MessageDigest.getInstance("SHA-1")
            .digest("$timestampSeconds $sapisid $ORIGIN".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return "SAPISIDHASH ${timestampSeconds}_$digest"
    }

    fun isYouTubeHost(host: String?): Boolean {
        if (host == null) return false
        return host == "youtube.com" ||
            host.endsWith(".youtube.com") ||
            host == "youtubei.googleapis.com" ||
            host == "www.youtube-nocookie.com"
    }

    private const val ORIGIN = "https://www.youtube.com"
}
