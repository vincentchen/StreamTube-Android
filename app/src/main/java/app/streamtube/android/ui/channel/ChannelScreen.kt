package app.streamtube.android.ui.channel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.streamtube.android.R
import app.streamtube.android.data.AppContainer
import app.streamtube.android.data.FeedEntry
import app.streamtube.android.ui.isTelevision
import app.streamtube.android.ui.AppViewModelFactory
import app.streamtube.android.ui.components.ChannelRow
import app.streamtube.android.ui.components.ErrorState
import app.streamtube.android.ui.components.LoadingState
import app.streamtube.android.ui.components.NetworkImage
import app.streamtube.android.ui.components.StreamTopBar
import app.streamtube.android.ui.components.VideoRow

@Composable
fun ChannelScreen(
    channelUrl: String,
    container: AppContainer,
    onBack: () -> Unit,
    onOpenVideo: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
) {
    val vm: ChannelViewModel = viewModel(
        key = channelUrl,
        factory = AppViewModelFactory { ChannelViewModel(channelUrl, container) },
    )
    val ui by vm.ui.collectAsStateWithLifecycle()
    val isTv = isTelevision()

    LaunchedEffect(isTv) {
        if (isTv) {
            // Set focus after layout for TV navigation with remote
        }
    }

    var descriptionExpanded by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        StreamTopBar(
            title = ui.details?.name ?: stringResource(R.string.channel_title),
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
            },
        )

        when {
            ui.loading && ui.details == null -> LoadingState()
            ui.error != null && ui.details == null -> ErrorState(
                message = ui.error ?: stringResource(R.string.error_could_not_load_channel),
                onRetry = vm::load,
            )
            ui.details != null -> {
                val details = ui.details!!
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    if (details.banner.isNotBlank()) {
                        item {
                            NetworkImage(
                                url = details.banner,
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 1.4f),
                            )
                        }
                    }
                    item {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                ) {
                                    NetworkImage(
                                        url = details.avatar,
                                        contentDescription = details.name,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Spacer(Modifier.padding(horizontal = 7.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = details.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = listOf(
                                            details.subscribersText,
                                            stringResource(R.string.channel_loaded_count, ui.items.size),
                                        ).filter { it.isNotBlank() }.joinToString(" · "),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            if (ui.subscribed) {
                                OutlinedButton(
                                    onClick = vm::toggleSubscription,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringResource(R.string.channel_subscribed))
                                }
                            } else {
                                Button(
                                    onClick = vm::toggleSubscription,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringResource(R.string.channel_subscribe))
                                }
                            }
                            if (details.description.isNotBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = details.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = if (descriptionExpanded) Int.MAX_VALUE else 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                TextButton(onClick = { descriptionExpanded = !descriptionExpanded }) {
                                    Text(
                                        if (descriptionExpanded) {
                                            stringResource(R.string.action_show_less)
                                        } else {
                                            stringResource(R.string.action_show_more)
                                        },
                                    )
                                }
                            }
                        }
                    }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(details.tabs) { tab ->
                                FilterChip(
                                    selected = ui.selectedTab == tab.key,
                                    onClick = { vm.selectTab(tab) },
                                    label = { Text(tab.label) },
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }

                    when {
                        ui.loadingTab -> item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            }
                        }
                        ui.items.isEmpty() -> item {
                            Text(
                                text = ui.error ?: stringResource(R.string.channel_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp),
                            )
                        }
                        else -> {
                            items(ui.items, key = { it.key() }) { entry ->
                                when (entry) {
                                    is FeedEntry.Video -> VideoRow(
                                        video = entry.video,
                                        onClick = { onOpenVideo(entry.video.id) },
                                    )
                                    is FeedEntry.Channel -> ChannelRow(
                                        name = entry.channel.name,
                                        avatar = entry.channel.avatar,
                                        subtitle = entry.channel.subscribersText,
                                        onClick = { onOpenChannel(entry.channel.url) },
                                    )
                                }
                            }
                            if (ui.next != null) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        OutlinedButton(
                                            onClick = vm::loadMore,
                                            enabled = !ui.loadingMore,
                                        ) {
                                            Text(
                                                if (ui.loadingMore) {
                                                    stringResource(R.string.state_loading)
                                                } else {
                                                    stringResource(R.string.action_load_more)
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
            }
        }
    }
}

private fun FeedEntry.key(): String = when (this) {
    is FeedEntry.Video -> "v:${video.id}"
    is FeedEntry.Channel -> "c:${channel.id}"
}
