package app.streamtube.android.data

import app.streamtube.android.util.USER_AGENT
import app.streamtube.android.util.parseDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import java.io.IOException

/**
 * A small client for YouTube's InnerTube web API. It is used for search,
 * suggestions and Shorts; playback metadata comes from NewPipeExtractor.
 */
class InnerTubeClient(private val http: OkHttpClient) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun search(
        query: String,
        filter: String? = null,
        continuation: String? = null,
    ): SearchResult = withContext(Dispatchers.IO) {
        val payload = buildJsonObject {
            put("context", clientContext())
            if (continuation != null) {
                put("continuation", continuation)
            } else {
                put("query", query)
                if (filter != null) {
                    val params = runCatching {
                        YoutubeSearchQueryHandlerFactory.getSearchParameter(filter)
                    }.getOrNull()
                    if (!params.isNullOrBlank()) put("params", params)
                }
            }
        }
        val body = post("search", payload.toString())
        parseSearch(body)
    }

    suspend fun suggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val url = "https://suggestqueries.google.com/complete/search" +
            "?client=firefox&ds=yt&q=" + java.net.URLEncoder.encode(query, "UTF-8")
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use emptyList<String>()
                val root = json.parseToJsonElement(response.body?.string().orEmpty()) as? JsonArray
                    ?: return@use emptyList<String>()
                (root.getOrNull(1) as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                    ?.filter { it.isNotBlank() }
                    ?.take(8)
                    .orEmpty()
            }
        }.getOrDefault(emptyList())
    }

    private fun clientContext(): JsonObject = buildJsonObject {
        putJsonObject("client") {
            put("clientName", "WEB")
            put("clientVersion", CLIENT_VERSION)
            put("hl", "en")
            put("gl", "US")
        }
    }

    private fun post(path: String, body: String): String {
        val request = Request.Builder()
            .url("https://www.youtube.com/youtubei/v1/$path?key=$API_KEY&prettyPrint=false")
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .header("User-Agent", USER_AGENT)
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Origin", "https://www.youtube.com")
            .header("Referer", "https://www.youtube.com/")
            .build()
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("YouTube returned HTTP ${response.code}")
            }
            if (text.isBlank()) throw IOException("YouTube returned an empty response")
            val root = json.parseToJsonElement(text)
            if (root is JsonObject && root.containsKey("error")) {
                throw IOException("YouTube rejected the request")
            }
            return text
        }
    }

    private fun parseSearch(body: String): SearchResult {
        val root = json.parseToJsonElement(body).jsonObject
        val items = mutableListOf<FeedEntry>()
        val seen = HashSet<String>()

        walk(root) { obj ->
            obj.obj("videoRenderer")?.let { renderer ->
                parseVideo(renderer)?.let { video ->
                    if (seen.add(video.id)) items.add(FeedEntry.Video(video))
                }
            }
            obj.obj("channelRenderer")?.let { renderer ->
                parseChannel(renderer)?.let { channel ->
                    if (seen.add(channel.id)) items.add(FeedEntry.Channel(channel))
                }
            }
            obj.obj("shortsLockupViewModel")?.let { renderer ->
                parseShort(renderer)?.let { video ->
                    if (seen.add(video.id)) items.add(FeedEntry.Video(video))
                }
            }
        }

        return SearchResult(items, findContinuation(root))
    }

    private fun parseVideo(renderer: JsonObject): VideoItem? {
        val id = renderer.str("videoId") ?: return null
        val title = renderer.text("title") ?: return null
        val ownerRun = (renderer["ownerText"] ?: renderer["longBylineText"])
            ?.jsonObjectOrNull()
            ?.array("runs")
            ?.firstOrNull()
            ?.jsonObjectOrNull()
        val channelName = ownerRun?.str("text").orEmpty()
        val browse = ownerRun?.obj("navigationEndpoint")?.obj("browseEndpoint")
        val channelId = browse?.str("browseId").orEmpty()
        val channelUrl = browse?.str("canonicalBaseUrl")
            ?.let { if (it.startsWith("http")) it else "https://www.youtube.com$it" }
            .orEmpty()
        val lengthText = renderer.obj("lengthText")?.str("simpleText").orEmpty()
        val isLive = renderer.array("badges")?.any {
            it.jsonObjectOrNull()?.obj("metadataBadgeRenderer")?.str("label")
                ?.equals("LIVE", ignoreCase = true) == true
        } == true || lengthText.equals("LIVE", ignoreCase = true)
        val thumbnail = renderer.obj("thumbnail")
            ?.array("thumbnails")
            ?.lastOrNull()
            ?.jsonObjectOrNull()
            ?.str("url")
            ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg"

        return VideoItem(
            id = id,
            title = title,
            channelName = channelName,
            channelUrl = channelUrl,
            channelId = channelId,
            thumbnail = thumbnail,
            durationSeconds = parseDuration(lengthText),
            viewsText = renderer.text("viewCountText").orEmpty(),
            publishedText = renderer.text("publishedTimeText").orEmpty(),
            isLive = isLive,
        )
    }

    private fun parseChannel(renderer: JsonObject): ChannelItem? {
        val id = renderer.str("channelId") ?: return null
        val name = renderer.text("title") ?: return null
        val avatar = renderer.obj("thumbnail")
            ?.array("thumbnails")
            ?.lastOrNull()
            ?.jsonObjectOrNull()
            ?.str("url")
            .orEmpty()
        val subscribers = renderer.text("subscriberCountText")
            ?: renderer.text("videoCountText")
            ?: ""
        return ChannelItem(
            id = id,
            name = name,
            url = "https://www.youtube.com/channel/$id",
            avatar = avatar,
            subscribersText = subscribers,
            description = renderer.text("descriptionSnippet").orEmpty(),
        )
    }

    private fun parseShort(renderer: JsonObject): VideoItem? {
        val rawId = renderer.str("entityId")
            ?.removePrefix("shorts-shelf-item-")
            ?: renderer.obj("onTap")
                ?.obj("innertubeCommand")
                ?.obj("reelWatchEndpoint")
                ?.str("videoId")
            ?: return null
        if (rawId.isBlank()) return null

        val accessibility = renderer.str("accessibilityText").orEmpty()
        var title = renderer.obj("overlayMetadata")
            ?.obj("primaryText")
            ?.str("content")
            ?: accessibility
        title = title
            .replace(Regex(",\\s*[^,]*\\bviews?\\s*-\\s*play Short$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s*-\\s*play Short$", RegexOption.IGNORE_CASE), "")
            .trim()
        if (title.isBlank()) title = "Short"

        val views = renderer.obj("overlayMetadata")
            ?.obj("secondaryText")
            ?.str("content")
            ?: Regex("([\\d.,]+[KMB]?|[\\d,.]+ (?:thousand|million|billion)) views?")
                .find(accessibility)
                ?.groupValues
                ?.getOrNull(1)
                ?.let { "$it views" }
                .orEmpty()

        val thumbnail = renderer.obj("thumbnail")
            ?.array("thumbnails")
            ?.lastOrNull()
            ?.jsonObjectOrNull()
            ?.str("url")
            ?: renderer.obj("onTap")
                ?.obj("innertubeCommand")
                ?.obj("reelWatchEndpoint")
                ?.obj("thumbnail")
                ?.array("thumbnails")
                ?.lastOrNull()
                ?.jsonObjectOrNull()
                ?.str("url")
            ?: "https://i.ytimg.com/vi/$rawId/frame0.jpg"

        return VideoItem(
            id = rawId,
            title = title,
            thumbnail = thumbnail,
            viewsText = views,
            isShort = true,
        )
    }

    private fun findContinuation(root: JsonObject): String? {
        var token: String? = null
        walk(root) { obj ->
            obj.obj("continuationItemRenderer")
                ?.obj("continuationEndpoint")
                ?.obj("continuationCommand")
                ?.str("token")
                ?.let { token = it }
        }
        if (token == null) {
            walk(root) { obj ->
                obj.obj("continuationCommand")?.str("token")?.let { token = it }
            }
        }
        return token
    }

    private fun walk(element: JsonElement, action: (JsonObject) -> Unit) {
        when (element) {
            is JsonObject -> {
                action(element)
                element.values.forEach { walk(it, action) }
            }
            is JsonArray -> element.forEach { walk(it, action) }
            else -> Unit
        }
    }

    private fun JsonObject.obj(key: String): JsonObject? = this[key]?.jsonObjectOrNull()
    private fun JsonObject.array(key: String): JsonArray? = this[key] as? JsonArray
    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.intOrNull

    private fun JsonObject.text(key: String): String? {
        val element = this[key] ?: return null
        if (element is JsonPrimitive) return element.contentOrNull
        val obj = element.jsonObjectOrNull() ?: return null
        obj.str("simpleText")?.let { return it }
        val runs = obj.array("runs") ?: return null
        val text = runs.joinToString("") {
            it.jsonObjectOrNull()?.str("text").orEmpty()
        }
        return text.ifBlank { null }
    }

    private fun JsonElement.jsonObjectOrNull(): JsonObject? = this as? JsonObject

    companion object {
        private const val API_KEY = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8"
        private const val CLIENT_VERSION = "2.20241126.01.00"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
