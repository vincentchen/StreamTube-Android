package app.streamtube.android.data

import app.streamtube.android.util.USER_AGENT
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder

class SponsorBlockClient(private val http: OkHttpClient) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun segments(videoId: String, categories: Collection<String>): List<SponsorSegment> =
        withContext(Dispatchers.IO) {
            if (videoId.isBlank()) return@withContext emptyList()
            val catJson = categories.joinToString(",", "[", "]") { "\"$it\"" }
            val url = "https://sponsor.ajay.app/api/skipSegments?videoID=$videoId" +
                "&categories=" + URLEncoder.encode(catJson, "UTF-8")
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .get()
                .build()
            runCatching {
                http.newCall(request).execute().use { response ->
                    if (response.code == 404) return@use emptyList()
                    if (!response.isSuccessful) return@use emptyList()
                    val root = json.parseToJsonElement(response.body?.string().orEmpty())
                    (root as? JsonArray)?.mapNotNull { element ->
                        val obj = element as? JsonObject ?: return@mapNotNull null
                        val segment = obj["segment"] as? JsonArray ?: return@mapNotNull null
                        val start = segment.getOrNull(0)?.jsonPrimitive?.doubleOrNull
                            ?: return@mapNotNull null
                        val end = segment.getOrNull(1)?.jsonPrimitive?.doubleOrNull
                            ?: return@mapNotNull null
                        SponsorSegment(
                            startSeconds = start,
                            endSeconds = end,
                            category = obj["category"]?.jsonPrimitive?.content.orEmpty(),
                            actionType = obj["actionType"]?.jsonPrimitive?.content.orEmpty(),
                            uuid = obj["UUID"]?.jsonPrimitive?.content.orEmpty(),
                        )
                    }.orEmpty()
                }
            }.getOrDefault(emptyList())
        }
}
