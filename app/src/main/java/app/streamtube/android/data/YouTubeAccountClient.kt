package app.streamtube.android.data

import app.streamtube.android.util.USER_AGENT
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder

class YouTubeUnauthorizedException : IOException("YouTube authorization expired")

/**
 * Reads the signed-in user's YouTube data with the Data API v3.
 * Only the read-only scope is used.
 */
class YouTubeAccountClient(private val http: OkHttpClient) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun subscriptions(accessToken: String): List<ChannelItem> =
        withContext(Dispatchers.IO) {
            if (accessToken.isBlank()) throw YouTubeUnauthorizedException()
            val channels = mutableListOf<ChannelItem>()
            var pageToken: String? = null
            var page = 0
            do {
                val url = buildString {
                    append("https://www.googleapis.com/youtube/v3/subscriptions")
                    append("?part=snippet&mine=true&maxResults=50")
                    if (pageToken != null) {
                        append("&pageToken=")
                        append(URLEncoder.encode(pageToken, "UTF-8"))
                    }
                }
                val request = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $accessToken")
                    .header("User-Agent", USER_AGENT)
                    .get()
                    .build()

                http.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    when {
                        response.code == 401 -> throw YouTubeUnauthorizedException()
                        !response.isSuccessful -> throw IOException(
                            "YouTube returned HTTP ${response.code}",
                        )
                    }
                    val root = json.parseToJsonElement(body) as? JsonObject ?: return@use
                    (root["items"] as? JsonArray)?.forEach { element ->
                        val item = element as? JsonObject ?: return@forEach
                        val snippet = item["snippet"] as? JsonObject ?: return@forEach
                        val channelId = (snippet["resourceId"] as? JsonObject)
                            ?.get("channelId")
                            ?.jsonPrimitive
                            ?.contentOrNull
                            ?: return@forEach
                        val title = snippet["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        val avatar = (snippet["thumbnails"] as? JsonObject)
                            ?.let { thumbs ->
                                val high = thumbs["high"] as? JsonObject
                                val medium = thumbs["medium"] as? JsonObject
                                val normal = thumbs["default"] as? JsonObject
                                (high ?: medium ?: normal)
                                    ?.get("url")
                                    ?.jsonPrimitive
                                    ?.contentOrNull
                            }
                            .orEmpty()
                        channels.add(
                            ChannelItem(
                                id = channelId,
                                name = title,
                                url = "https://www.youtube.com/channel/$channelId",
                                avatar = avatar,
                                description = snippet["description"]
                                    ?.jsonPrimitive
                                    ?.contentOrNull
                                    .orEmpty(),
                            ),
                        )
                    }
                    pageToken = root["nextPageToken"]?.jsonPrimitive?.contentOrNull
                }
                page++
            } while (!pageToken.isNullOrBlank() && page < 10)

            channels.distinctBy { it.id }
        }
}
