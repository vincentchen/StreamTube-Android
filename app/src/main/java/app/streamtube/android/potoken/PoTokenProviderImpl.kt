package app.streamtube.android.potoken

import android.content.Context
import android.os.Looper
import android.util.Log
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.services.youtube.InnertubeClientRequestInfo
import org.schabi.newpipe.extractor.services.youtube.PoTokenProvider
import org.schabi.newpipe.extractor.services.youtube.PoTokenResult
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper

/**
 * Supplies poTokens to NewPipeExtractor so YouTube does not treat playback requests as bot traffic.
 * Ported from NewPipe's `PoTokenProviderImpl` (GPL-3.0-or-later).
 *
 * Everything is best effort: if the WebView is unavailable or BotGuard fails, this returns `null`
 * and the extractor falls back to its normal, tokenless requests.
 */
class PoTokenProviderImpl(
    private val context: Context,
    private val http: OkHttpClient,
) : PoTokenProvider {

    private val lock = Any()

    @Volatile
    private var webViewBroken = false

    private var generator: PoTokenGenerator? = null
    private var visitorData: String? = null
    private var streamingPot: String? = null

    override fun getWebClientPoToken(videoId: String): PoTokenResult? {
        if (webViewBroken) return null
        // Generating a token drives a WebView on the main thread, so it must never be requested
        // from the main thread itself.
        if (Looper.myLooper() == Looper.getMainLooper()) return null
        return try {
            getPoToken(videoId, forceRecreate = false)
        } catch (e: BadWebViewException) {
            webViewBroken = true
            Log.w(TAG, "WebView cannot run BotGuard, disabling poToken generation", e)
            null
        } catch (e: Exception) {
            // The caller is a background extraction thread, so this must never crash playback.
            Log.w(TAG, "Could not generate poToken for $videoId", e)
            null
        }
    }

    private fun getPoToken(videoId: String, forceRecreate: Boolean): PoTokenResult {
        val state = synchronized(lock) {
            val current = generator
            val shouldRecreate = current == null || forceRecreate || current.isExpired()
            if (!shouldRecreate) {
                return@synchronized State(current!!, visitorData!!, streamingPot!!, false)
            }

            current?.close()

            val clientInfo = InnertubeClientRequestInfo.ofWebClient()
            clientInfo.clientInfo.clientVersion = YoutubeParsingHelper.getClientVersion()
            val newVisitorData = YoutubeParsingHelper.getVisitorDataFromInnertube(
                clientInfo,
                NewPipe.getPreferredLocalization(),
                NewPipe.getPreferredContentCountry(),
                YoutubeParsingHelper.getYouTubeHeaders(),
                YoutubeParsingHelper.YOUTUBEI_V1_URL,
                null,
                false,
            )

            val newGenerator = runBlocking { PoTokenWebView.create(context, http) }
            // The streaming poToken must be generated exactly once before any player tokens.
            val newStreamingPot = runBlocking { newGenerator.generatePoToken(newVisitorData) }

            generator = newGenerator
            visitorData = newVisitorData
            streamingPot = newStreamingPot
            State(newGenerator, newVisitorData, newStreamingPot, true)
        }

        val playerPot = try {
            runBlocking { state.generator.generatePoToken(videoId) }
        } catch (t: Throwable) {
            // The WebView content can be lost when the app goes to the background. Recreate it
            // once before giving up, unless it was just created.
            if (state.recreated) throw t
            return getPoToken(videoId, forceRecreate = true)
        }

        return PoTokenResult(state.visitorData, playerPot, state.streamingPot)
    }

    private data class State(
        val generator: PoTokenGenerator,
        val visitorData: String,
        val streamingPot: String,
        val recreated: Boolean,
    )

    private companion object {
        const val TAG = "PoTokenProvider"
    }
}
