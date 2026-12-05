@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package app.streamtube.android.ui.watch

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.streamtube.android.R
import app.streamtube.android.data.CommentItem
import app.streamtube.android.data.StreamDetails
import app.streamtube.android.data.VideoItem
import app.streamtube.android.ui.AppViewModelFactory
import app.streamtube.android.ui.components.ChannelRow
import app.streamtube.android.ui.components.DotSeparator
import app.streamtube.android.ui.components.ErrorState
import app.streamtube.android.ui.components.LoadingState
import app.streamtube.android.ui.components.NetworkImage
import app.streamtube.android.ui.components.SectionHeader
import app.streamtube.android.ui.components.StreamTopBar
import app.streamtube.android.ui.components.VideoPlayer
import app.streamtube.android.ui.components.VideoRow
import app.streamtube.android.util.formatCount
import app.streamtube.android.util.formatDuration

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchScreen(
    videoId: String,
    container: app.streamtube.android.data.AppContainer,
    onBack: () -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
    onPip: () -> Unit,
) {
    val vm: WatchViewModel = viewModel(
        key = videoId,
        factory = AppViewModelFactory { WatchViewModel(videoId, container) },
    )
    val ui by vm.ui.collectAsStateWithLifecycle()
    val playerState by vm.playerState.collectAsStateWithLifecycle()
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var descriptionExpanded by rememberSaveable { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val view = LocalView.current

    LaunchedEffect(Unit) { vm.ensurePlaying() }

    DisposableEffect(Unit) {
        onDispose {
            if (container.player.currentVideo.value?.id == videoId) {
                container.player.stop()
            }
        }
    }

    LaunchedEffect(fullscreen) {
        val activity = view.context.findActivity() ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(activity.window, view)
        if (fullscreen) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    LaunchedEffect(ui.nextUpId) {
        val next = ui.nextUpId ?: return@LaunchedEffect
        vm.consumeNextUp()
        onOpenVideo(next)
    }

    if (fullscreen) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            VideoPlayer(
                controller = container.player,
                video = ui.details?.video,
                fullscreen = true,
                onToggleFullscreen = { fullscreen = false },
                onPip = onPip,
                onSettings = { showSettings = true },
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            StreamTopBar(
                title = ui.displayTitle.ifBlank { stringResource(R.string.watch_title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = {
                        val url = "https://www.youtube.com/watch?v=$videoId"
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, url)
                        }
                        context.startActivity(
                            Intent.createChooser(
                                intent,
                                context.getString(R.string.action_share_video),
                            ),
                        )
                    }) {
                        Icon(
                            Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.action_share),
                        )
                    }
                },
            )

            when {
                ui.loading && ui.details == null -> LoadingState()
                ui.error != null && ui.details == null -> ErrorState(
                    message = ui.error ?: stringResource(R.string.error_could_not_load_this_video),
                    onRetry = vm::load,
                )
                ui.details != null -> WatchContent(
                    ui = ui,
                    playerState = playerState,
                    descriptionExpanded = descriptionExpanded,
                    onToggleDescription = { descriptionExpanded = !descriptionExpanded },
                    onFullscreen = { fullscreen = true },
                    onPip = onPip,
                    onSettings = { showSettings = true },
                    onToggleSave = vm::toggleSave,
                    onOpenVideo = onOpenVideo,
                    onOpenChannel = onOpenChannel,
                    onLoadMoreComments = vm::loadMoreComments,
                    container = container,
                )
            }
        }
    }

    if (showSettings && ui.details != null) {
        val details = ui.details!!
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            PlaybackSettingsSheet(
                details = details,
                selectedQuality = ui.selectedQuality,
                speed = playerState.speed,
                onQuality = {
                    vm.setQuality(it)
                    showSettings = false
                },
                onSpeed = { vm.setSpeed(it) },
                onDismiss = { showSettings = false },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WatchContent(
    ui: WatchUiState,
    playerState: app.streamtube.android.player.PlayerState,
    descriptionExpanded: Boolean,
    onToggleDescription: () -> Unit,
    onFullscreen: () -> Unit,
    onPip: () -> Unit,
    onSettings: () -> Unit,
    onToggleSave: () -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
    onLoadMoreComments: () -> Unit,
    container: app.streamtube.android.data.AppContainer,
) {
    val details = ui.details ?: return
    val video = details.video
    val context = LocalContext.current
    var showDescriptionSheet by remember { mutableStateOf(false) }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item {
            VideoPlayer(
                controller = container.player,
                video = video,
                fullscreen = false,
                onToggleFullscreen = onFullscreen,
                onPip = onPip,
                onSettings = onSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            )
        }

        if (ui.skippedMessage != null) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = ui.skippedMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }

        item {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text(
                    text = ui.displayTitle,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = listOf(
                            video.viewsText.ifBlank {
                                ui.ryd?.views?.let {
                                    stringResource(R.string.watch_views, formatCount(it))
                                }.orEmpty()
                            },
                            video.publishedText,
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (video.isLive) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.label_live),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AssistChip(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, video.watchUrl)
                        }
                        context.startActivity(
                            Intent.createChooser(
                                intent,
                                context.getString(R.string.action_share_video),
                            ),
                        )
                    },
                    label = { Text(stringResource(R.string.action_share)) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                )
                AssistChip(
                    onClick = onToggleSave,
                    label = {
                        Text(
                            if (ui.saved) {
                                stringResource(R.string.action_saved)
                            } else {
                                stringResource(R.string.action_save)
                            },
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (ui.saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
                AssistChip(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, android.net.Uri.parse(video.watchUrl)),
                            )
                        }
                    },
                    label = { Text(stringResource(R.string.action_open)) },
                    leadingIcon = {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                )
            }
        }

        if (ui.ryd != null && (ui.ryd!!.likes > 0 || ui.ryd!!.dislikes > 0)) {
            item {
                val ryd = ui.ryd!!
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.ThumbUp,
                            contentDescription = stringResource(R.string.watch_likes),
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = formatCount(ryd.likes),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "${"%.1f".format(ryd.likes.toDouble() / (ryd.likes + ryd.dislikes).coerceAtLeast(1) * 100)}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = formatCount(ryd.dislikes),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Rounded.ThumbDown,
                            contentDescription = stringResource(R.string.watch_dislikes),
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    val total = (ryd.likes + ryd.dislikes).coerceAtLeast(1)
                    LinearProgressIndicator(
                        progress = { ryd.likes.toFloat() / total },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp)),
                    )
                }
            }
        }

        item {
            ChannelRow(
                name = video.channelName.ifBlank { details.video.channelName },
                avatar = details.uploaderAvatar,
                subtitle = details.uploaderSubscribersText,
                onClick = {
                    val url = video.channelUrl.ifBlank {
                        if (video.channelId.isNotBlank()) {
                            "https://www.youtube.com/channel/${video.channelId}"
                        } else {
                            ""
                        }
                    }
                    if (url.isNotBlank()) onOpenChannel(url)
                },
            )
        }

        if (details.description.isNotBlank()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { showDescriptionSheet = true }
                        .padding(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.watch_description),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = details.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (descriptionExpanded) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (descriptionExpanded) {
                            stringResource(R.string.action_show_less)
                        } else {
                            stringResource(R.string.action_show_more)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onToggleDescription() },
                    )
                }
            }
        }

        if (details.related.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.watch_up_next)) }
            items(details.related, key = { it.id }) { related ->
                VideoRow(video = related, onClick = { onOpenVideo(related.id) })
            }
        }

        item {
            SectionHeader(
                title = stringResource(R.string.watch_comments) +
                    if (ui.comments.isNotEmpty()) " · ${ui.comments.size}" else "",
            )
        }

        when {
            ui.commentsLoading && ui.comments.isEmpty() -> item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(26.dp))
                }
            }
            ui.commentsError != null && ui.comments.isEmpty() -> item {
                Text(
                    text = ui.commentsError,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
            ui.comments.isEmpty() -> item {
                Text(
                    text = stringResource(R.string.watch_no_comments),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            }
            else -> {
                items(ui.comments, key = { it.id.ifBlank { it.hashCode().toString() } }) { comment ->
                    CommentRow(comment)
                }
                if (ui.commentsNext != null) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            OutlinedButton(
                                onClick = onLoadMoreComments,
                                enabled = !ui.commentsLoading,
                            ) {
                                Text(
                                    if (ui.commentsLoading) {
                                        stringResource(R.string.state_loading)
                                    } else {
                                        stringResource(R.string.watch_load_more_comments)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    if (showDescriptionSheet) {
        ModalBottomSheet(
            onDismissRequest = { showDescriptionSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(
                    text = stringResource(R.string.watch_description),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = details.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun CommentRow(comment: CommentItem) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            NetworkImage(
                url = comment.avatar,
                contentDescription = comment.author,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = comment.author,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (comment.pinned) {
                    Text(
                        text = "  Pinned",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = comment.publishedText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = comment.text,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (comment.likesText.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.ThumbUp,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = comment.likesText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaybackSettingsSheet(
    details: StreamDetails,
    selectedQuality: Int,
    speed: Float,
    onQuality: (Int) -> Unit,
    onSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val heights = (details.videoStreams.map { it.height } + details.audioStreams.map { 0 })
        .filter { it > 0 }
        .distinct()
        .sortedDescending()
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(
            text = stringResource(R.string.watch_quality),
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(8.dp))
        if (heights.isEmpty()) {
            Text(
                text = stringResource(R.string.watch_quality_auto_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                heights.forEach { height ->
                    FilterChip(
                        selected = selectedQuality == height,
                        onClick = { onQuality(height) },
                        label = { Text("${height}p") },
                    )
                }
                FilterChip(
                    selected = selectedQuality == 0,
                    onClick = { onQuality(0) },
                    label = { Text(stringResource(R.string.label_auto)) },
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.watch_playback_speed),
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(8.dp))
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { value ->
                FilterChip(
                    selected = kotlin.math.abs(speed - value) < 0.01f,
                    onClick = { onSpeed(value) },
                    label = { Text(app.streamtube.android.util.formatSpeed(value)) },
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.action_done))
        }
        Spacer(Modifier.height(24.dp))
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
