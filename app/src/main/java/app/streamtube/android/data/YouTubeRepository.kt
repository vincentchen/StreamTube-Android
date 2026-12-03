package app.streamtube.android.data

import app.streamtube.android.util.channelIdFromUrl
import app.streamtube.android.util.formatCount
import app.streamtube.android.util.videoIdFromUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.StreamingService
import org.schabi.newpipe.extractor.channel.ChannelInfo
import org.schabi.newpipe.extractor.channel.ChannelInfoItem
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabExtractor
import org.schabi.newpipe.extractor.comments.CommentsInfo
import org.schabi.newpipe.extractor.comments.CommentsInfoItem
import org.schabi.newpipe.extractor.Image
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

class YouTubeRepository(
    private val innerTube: InnerTubeClient,
    private val rss: RssClient,
) {

    private val service: StreamingService
        get() = NewPipe.getService(0)

    suspend fun home(category: HomeCategory): List<VideoItem> = withContext(Dispatchers.IO) {
        val result = innerTube.search(category.query, filter = "videos")
        val videos = result.items.mapNotNull { (it as? FeedEntry.Video)?.video }
        val ordered = if (category == HomeCategory.LIVE) {
            videos.sortedByDescending { it.isLive }
        } else {
            videos
        }
        ordered.distinctBy { it.id }
    }

    suspend fun search(
        query: String,
        filter: String?,
        continuation: String? = null,
    ): SearchResult = innerTube.search(query, filter, continuation)

    suspend fun suggestions(query: String): List<String> = innerTube.suggestions(query)

    suspend fun channelFeed(channelId: String): List<VideoItem> = rss.channelFeed(channelId)

    suspend fun streamDetails(url: String): StreamDetails = withContext(Dispatchers.IO) {
        val info = StreamInfo.getInfo(service, url)
        val videoId = videoIdFromUrl(url) ?: info.id.orEmpty()
        val video = VideoItem(
            id = videoId,
            title = info.name.orEmpty(),
            channelName = info.uploaderName.orEmpty(),
            channelUrl = absolute(info.uploaderUrl),
            channelId = channelIdFromUrl(info.uploaderUrl.orEmpty()).orEmpty(),
            thumbnail = bestImage(info.thumbnails),
            durationSeconds = info.duration,
            viewsText = if (info.viewCount > 0) "${formatCount(info.viewCount)} views" else "",
            publishedText = info.textualUploadDate.orEmpty(),
            isLive = info.streamType.name.contains("LIVE"),
            isShort = runCatching { info.isShortFormContent }.getOrDefault(false),
        )

        val videoStreams = buildList {
            info.videoStreams.forEach { stream ->
                add(
                    MediaStream(
                        url = stream.url.orEmpty(),
                        label = stream.resolution,
                        height = if (stream.height > 0) stream.height else parseHeight(stream.resolution),
                        bitrate = stream.bitrate,
                        format = stream.format?.name.orEmpty(),
                        isVideoOnly = false,
                        isAudio = false,
                        codec = stream.codec,
                    ),
                )
            }
            info.videoOnlyStreams.forEach { stream ->
                add(
                    MediaStream(
                        url = stream.url.orEmpty(),
                        label = stream.resolution,
                        height = if (stream.height > 0) stream.height else parseHeight(stream.resolution),
                        bitrate = stream.bitrate,
                        format = stream.format?.name.orEmpty(),
                        isVideoOnly = true,
                        isAudio = false,
                        codec = stream.codec,
                    ),
                )
            }
        }.sortedByDescending { it.height }

        val audioStreams = info.audioStreams.map { stream ->
            MediaStream(
                url = stream.url.orEmpty(),
                label = stream.quality,
                height = 0,
                bitrate = stream.averageBitrate,
                format = stream.format?.name.orEmpty(),
                isVideoOnly = false,
                isAudio = true,
                codec = stream.codec,
            )
        }.sortedByDescending { it.bitrate }

        StreamDetails(
            video = video,
            description = info.description?.content().orEmpty(),
            likeCount = info.likeCount.takeIf { it > 0 },
            uploaderAvatar = bestImage(info.uploaderAvatars),
            uploaderSubscribersText = if (info.uploaderSubscriberCount > 0) {
                "${formatCount(info.uploaderSubscriberCount)} subscribers"
            } else {
                ""
            },
            related = info.relatedItems
                .filterIsInstance<StreamInfoItem>()
                .map { it.toVideoItem() }
                .filter { it.id.isNotBlank() }
                .distinctBy { it.id }
                .take(24),
            videoStreams = videoStreams,
            audioStreams = audioStreams,
            hlsUrl = info.hlsUrl?.takeIf { it.isNotBlank() },
            subtitles = info.subtitles.map { track ->
                SubtitleTrack(
                    url = track.url.orEmpty(),
                    label = track.displayLanguageName,
                    language = track.languageTag,
                    isAutoGenerated = track.isAutoGenerated,
                )
            },
        )
    }

    suspend fun channel(url: String): ChannelDetails = withContext(Dispatchers.IO) {
        val info = ChannelInfo.getInfo(service, url)
        val base = absolute(info.url).ifBlank { url }
        val tabs = linkedMapOf<String, ChannelTab>()
        info.tabs.forEach { tab ->
            val tabUrl = absolute(tab.url)
            val key = when {
                tabUrl.contains("/shorts") -> "shorts"
                tabUrl.contains("/streams") -> "live"
                tabUrl.contains("/playlists") -> "playlists"
                tabUrl.contains("/videos") -> "videos"
                else -> null
            } ?: return@forEach
            val label = when (key) {
                "shorts" -> "Shorts"
                "live" -> "Live"
                "playlists" -> "Playlists"
                else -> "Videos"
            }
            tabs[key] = ChannelTab(key, label, tabUrl)
        }
        if ("videos" !in tabs) {
            tabs["videos"] = ChannelTab("videos", "Videos", "$base/videos")
        }
        ChannelDetails(
            id = info.id ?: channelIdFromUrl(base).orEmpty(),
            name = info.name.orEmpty(),
            url = base,
            avatar = bestImage(info.avatars),
            banner = bestImage(info.banners),
            subscribersText = if (info.subscriberCount > 0) {
                "${formatCount(info.subscriberCount)} subscribers"
            } else {
                ""
            },
            description = info.description.orEmpty(),
            tabs = tabs.values.toList(),
        )
    }

    suspend fun channelPage(tabUrl: String, next: Page?): ChannelPage =
        withContext(Dispatchers.IO) {
            val linkHandler = service.channelTabLHFactory.fromUrl(tabUrl)
            val extractor: ChannelTabExtractor = service.getChannelTabExtractor(linkHandler)
            val page = if (next == null) {
                extractor.fetchPage()
                extractor.initialPage
            } else {
                extractor.getPage(next)
            }
            ChannelPage(
                items = page.items.mapNotNull { item -> item.toFeedEntry() },
                next = page.nextPage,
            )
        }

    suspend fun comments(videoUrl: String, next: Page?): CommentsPage =
        withContext(Dispatchers.IO) {
            if (next == null) {
                val info = CommentsInfo.getInfo(service, videoUrl)
                CommentsPage(
                    items = info.relatedItems.map { it.toCommentItem() },
                    next = info.nextPage,
                )
            } else {
                val page = CommentsInfo.getMoreItems(service, videoUrl, next)
                CommentsPage(
                    items = page.items.map { it.toCommentItem() },
                    next = page.nextPage,
                )
            }
        }

    private fun StreamInfoItem.toVideoItem(): VideoItem = VideoItem(
        id = videoIdFromUrl(url).orEmpty(),
        title = name.orEmpty(),
        channelName = uploaderName.orEmpty(),
        channelUrl = absolute(uploaderUrl),
        channelId = channelIdFromUrl(uploaderUrl.orEmpty()).orEmpty(),
        thumbnail = bestImage(thumbnails),
        durationSeconds = duration,
        viewsText = if (viewCount > 0) "${formatCount(viewCount)} views" else "",
        publishedText = textualUploadDate.orEmpty(),
        isLive = streamType.name.contains("LIVE"),
        isShort = runCatching { isShortFormContent }.getOrDefault(false),
    )

    private fun CommentsInfoItem.toCommentItem(): CommentItem = CommentItem(
        id = commentId.orEmpty(),
        author = uploaderName.orEmpty(),
        avatar = bestImage(uploaderAvatars),
        text = commentText?.content().orEmpty(),
        likesText = textualLikeCount.orEmpty(),
        publishedText = textualUploadDate.orEmpty(),
        pinned = isPinned,
        hearted = isHeartedByUploader,
    )

    private fun org.schabi.newpipe.extractor.InfoItem.toFeedEntry(): FeedEntry? = when (this) {
        is StreamInfoItem -> FeedEntry.Video(toVideoItem())
        is ChannelInfoItem -> FeedEntry.Channel(
            ChannelItem(
                id = channelIdFromUrl(url).orEmpty(),
                name = name.orEmpty(),
                url = absolute(url),
                avatar = bestImage(thumbnails),
                subscribersText = if (subscriberCount > 0) {
                    "${formatCount(subscriberCount)} subscribers"
                } else {
                    ""
                },
                description = description.orEmpty(),
            ),
        )
        else -> null
    }

    private fun bestImage(images: List<Image>?): String =
        images?.maxByOrNull { it.height }?.url.orEmpty()

    private fun absolute(url: String?): String {
        if (url.isNullOrBlank()) return ""
        return when {
            url.startsWith("http") -> url
            url.startsWith("/") -> "https://www.youtube.com$url"
            else -> "https://www.youtube.com/$url"
        }
    }

    private fun parseHeight(resolution: String?): Int =
        resolution?.removeSuffix("p")?.toIntOrNull() ?: 0
}
