package app.streamtube.android.data

import app.streamtube.android.util.USER_AGENT
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

class RydClient(private val http: OkHttpClient) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun votes(videoId: String): RydData? = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext null
        val request = Request.Builder()
            .url("https://returnyoutubedislikeapi.com/votes?videoId=$videoId")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val root = json.parseToJsonElement(response.body?.string().orEmpty()) as? JsonObject
                    ?: return@use null
                RydData(
                    likes = root["likes"]?.jsonPrimitive?.longOrNull ?: 0L,
                    dislikes = root["dislikes"]?.jsonPrimitive?.longOrNull ?: 0L,
                    rating = root["rating"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
                    views = root["viewCount"]?.jsonPrimitive?.longOrNull ?: 0L,
                )
            }
        }.getOrNull()
    }
}
