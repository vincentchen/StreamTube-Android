package app.streamtube.android.data

import app.streamtube.android.util.USER_AGENT
import app.streamtube.android.util.formatCount
import app.streamtube.android.util.relativeTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.time.OffsetDateTime

/**
 * Reads YouTube's public RSS feeds. This is what powers the local
 * subscription feed without a Google account.
 */
class RssClient(private val http: OkHttpClient) {

    suspend fun channelFeed(channelId: String): List<VideoItem> = withContext(Dispatchers.IO) {
        if (channelId.isBlank()) return@withContext emptyList()
        val request = Request.Builder()
            .url("https://www.youtube.com/feeds/videos.xml?channel_id=$channelId")
            .header("User-Agent", USER_AGENT)
            .get()
            .build()
        val xml = runCatching {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                response.body?.string()
            }
        }.getOrNull() ?: return@withContext emptyList()

        runCatching { parseFeed(xml, channelId) }.getOrDefault(emptyList())
    }

    private fun parseFeed(xml: String, fallbackChannelId: String): List<VideoItem> {
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(StringReader(xml))
        val videos = mutableListOf<VideoItem>()
        var inEntry = false
        var entry = Entry()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "entry" -> {
                            inEntry = true
                            entry = Entry()
                        }
                        "videoId" -> if (inEntry) entry.id = parser.nextText()
                        "title" -> if (inEntry) entry.title = parser.nextText()
                        "published" -> if (inEntry) entry.published = parser.nextText()
                        "channelId" -> if (inEntry) entry.channelId = parser.nextText()
                        "name" -> if (inEntry) entry.channelName = parser.nextText()
                        "thumbnail" -> if (inEntry) {
                            entry.thumbnail = parser.getAttributeValue(null, "url").orEmpty()
                        }
                        "statistics" -> if (inEntry) {
                            entry.views = parser.getAttributeValue(null, "views")?.toLongOrNull()
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "entry" && inEntry) {
                        inEntry = false
                        val id = entry.id
                        if (!id.isNullOrBlank()) {
                            val publishedAt = runCatching {
                                OffsetDateTime.parse(entry.published).toInstant().toEpochMilli()
                            }.getOrDefault(0L)
                            videos.add(
                                VideoItem(
                                    id = id,
                                    title = entry.title.orEmpty(),
                                    channelName = entry.channelName.orEmpty(),
                                    channelId = entry.channelId ?: fallbackChannelId,
                                    channelUrl = "https://www.youtube.com/channel/" +
                                        (entry.channelId ?: fallbackChannelId),
                                    thumbnail = entry.thumbnail
                                        ?.takeIf { it.isNotBlank() }
                                        ?: "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                                    viewsText = entry.views?.let { "${formatCount(it)} views" }.orEmpty(),
                                    publishedText = relativeTime(publishedAt),
                                    publishedAtMs = publishedAt,
                                ),
                            )
                        }
                    }
                }
            }
            event = parser.next()
        }
        return videos.sortedByDescending { it.publishedAtMs }
    }

    private data class Entry(
        var id: String? = null,
        var title: String? = null,
        var published: String? = null,
        var channelId: String? = null,
        var channelName: String? = null,
        var thumbnail: String? = null,
        var views: Long? = null,
    )
}
