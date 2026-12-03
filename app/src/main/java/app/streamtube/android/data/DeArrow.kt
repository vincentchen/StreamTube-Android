package app.streamtube.android.data

import app.streamtube.android.util.USER_AGENT
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

class DeArrowClient(private val http: OkHttpClient) {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun branding(videoId: String): Branding? = withContext(Dispatchers.IO) {
        if (videoId.isBlank()) return@withContext null
        val request = Request.Builder()
            .url("https://sponsor.ajay.app/api/branding?videoID=$videoId")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val root = json.parseToJsonElement(response.body?.string().orEmpty()) as? JsonObject
                    ?: return@use null

                val titles = root["titles"] as? JsonArray
                val title = titles
                    ?.mapNotNull { it as? JsonObject }
                    ?.filter { it["original"]?.jsonPrimitive?.booleanOrNull == false }
                    ?.maxByOrNull { it["votes"]?.jsonPrimitive?.doubleOrNull ?: 0.0 }
                    ?.get("title")
                    ?.jsonPrimitive
                    ?.content
                    ?.takeIf { it.isNotBlank() }

                val thumbnails = root["thumbnails"] as? JsonArray
                val thumbnail = thumbnails
                    ?.mapNotNull { it as? JsonObject }
                    ?.filter { it["original"]?.jsonPrimitive?.booleanOrNull == false }
                    ?.filter { it["timestamp"]?.jsonPrimitive?.doubleOrNull != null }
                    ?.maxByOrNull { it["votes"]?.jsonPrimitive?.doubleOrNull ?: 0.0 }
                    ?.get("timestamp")
                    ?.jsonPrimitive
                    ?.doubleOrNull
                    ?.let { ts ->
                        "https://dearrow-thumb.ajay.app/api/v1/getThumbnail" +
                            "?videoID=$videoId&time=$ts"
                    }

                if (title == null && thumbnail == null) null
                else Branding(title = title, thumbnailUrl = thumbnail)
            }
        }.getOrNull()
    }
}
