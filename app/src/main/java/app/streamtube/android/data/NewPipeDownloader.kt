package app.streamtube.android.data

import app.streamtube.android.util.USER_AGENT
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
 */
class NewPipeDownloader(private val http: OkHttpClient) : Downloader() {

    override fun execute(request: NpeRequest): Response {
        val builder = Request.Builder()
            .url(request.url())
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "en-US,en;q=0.9")

        var contentType: String? = null
        request.headers().forEach { (name, values) ->
            if (name.equals("Accept-Encoding", true) || name.equals("Host", true)) return@forEach
            if (name.equals("Content-Type", true)) {
                contentType = values.firstOrNull()
                return@forEach
            }
            values.forEach { value -> builder.addHeader(name, value) }
        }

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
}
