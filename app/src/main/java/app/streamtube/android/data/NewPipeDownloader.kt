package app.streamtube.android.data

import app.streamtube.android.util.USER_AGENT
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request as NpeRequest
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException

/**
 * Bridges NewPipeExtractor's Downloader to OkHttp.
 *
 * When the user imported a YouTube browser session, its cookies and `SAPISIDHASH` authorization
 * header are attached to YouTube requests. That turns guest playback requests into authenticated
 * ones, which is the part that gets around "Sign in to confirm you're not a bot".
 */
class NewPipeDownloader(
    private val http: OkHttpClient,
    private val cookieStore: YouTubeCookieStore,
) : Downloader() {

    override fun execute(request: NpeRequest): Response {
        val builder = Request.Builder()
            .url(request.url())
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "en-US,en;q=0.9")

        var contentType: String? = null
        var existingCookie: String? = null
        request.headers().forEach { (name, values) ->
            if (name.equals("Accept-Encoding", true) || name.equals("Host", true)) return@forEach
            if (name.equals("Content-Type", true)) {
                contentType = values.firstOrNull()
                return@forEach
            }
            if (name.equals("Cookie", true)) {
                existingCookie = values.firstOrNull()
                return@forEach
            }
            values.forEach { value -> builder.addHeader(name, value) }
        }

        applyYouTubeAuthentication(builder, request.url(), existingCookie)

        val method = request.httpMethod().uppercase()
        val data = request.dataToSend()
        if (data != null) {
            val mediaType = contentType?.toMediaTypeOrNull()
            builder.method(method, data.toRequestBody(mediaType))
        } else {
            builder.method(method, null)
        }

        try {
            http.newCall(builder.build()).execute().use { response ->
                val body = response.body?.string().orEmpty()
                val headers = response.headers.toMultimap()
                return Response(
                    response.code,
                    response.message,
                    headers,
                    body,
                    response.request.url.toString(),
                )
            }
        } catch (e: ReCaptchaException) {
            throw e
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException("Network request failed: ${e.message}", e)
        }
    }

    private fun applyYouTubeAuthentication(
        builder: Request.Builder,
        url: String,
        existingCookie: String?,
    ) {
        val host = url.toHttpUrlOrNull()?.host ?: return
        if (!YouTubeCookies.isYouTubeHost(host)) return

        val imported = cookieStore.current() ?: return
        val cookie = listOfNotNull(existingCookie, imported)
            .filter { it.isNotBlank() }
            .joinToString("; ")

        builder.header("Cookie", cookie)
        YouTubeCookies.sapisidHash(imported)?.let { builder.header("Authorization", it) }
        builder.header("X-Origin", "https://www.youtube.com")
        builder.header("X-Goog-AuthUser", "0")
    }
}
