package app.streamtube.android.potoken

/**
 * Runs YouTube's BotGuard inside a hidden WebView to mint poToken values.
 *
 * Ported from NewPipe's `org.schabi.newpipe.util.potoken` package
 * (https://github.com/TeamNewPipe/NewPipe), licensed GPL-3.0-or-later.
 */
interface PoTokenGenerator {
    /** Generates a poToken for the given identifier (usually a video ID). */
    suspend fun generatePoToken(identifier: String): String

    /** Whether the underlying integrity token has expired and needs regeneration. */
    fun isExpired(): Boolean

    /** Releases the WebView and any pending work. Safe to call more than once. */
    fun close()
}
