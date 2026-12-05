package app.streamtube.android.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.WatchLater
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import app.streamtube.android.R
import app.streamtube.android.data.AppContainer
import app.streamtube.android.ui.isTelevision
import app.streamtube.android.ui.AppViewModelFactory
import app.streamtube.android.ui.components.EmptyState
import app.streamtube.android.ui.components.StreamTopBar
import app.streamtube.android.ui.components.VideoRow

@Composable
fun LibraryScreen(
    container: AppContainer,
    onOpenVideo: (String) -> Unit,
    onOpenSearch: () -> Unit,
) {
    val vm: LibraryViewModel = viewModel(
        factory = AppViewModelFactory { LibraryViewModel(container) },
    )
    val isTv = isTelevision()

    LaunchedEffect(isTv) {
        if (isTv) {
            // Set focus after layout for TV navigation with remote
        }
    }

    val ui by vm.ui.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        StreamTopBar(title = stringResource(R.string.library_title))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = ui.tab == "history",
                    onClick = { vm.selectTab("history") },
                    label = { Text(stringResource(R.string.library_history)) },
                    leadingIcon = {
                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.padding(0.dp))
                    },
                )
            }
            item {
                FilterChip(
                    selected = ui.tab == "watch_later",
                    onClick = { vm.selectTab("watch_later") },
                    label = { Text(stringResource(R.string.library_watch_later)) },
                    leadingIcon = {
                        Icon(Icons.Rounded.WatchLater, contentDescription = null)
                    },
                )
            }
        }

        if (ui.tab == "history") {
            if (ui.history.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.library_no_history),
                    message = stringResource(R.string.library_no_history_desc),
                    actionLabel = stringResource(R.string.library_browse_videos),
                    onAction = onOpenSearch,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 20.dp),
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.library_video_count, ui.history.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = vm::clearHistory) {
                                Text(stringResource(R.string.library_clear_history))
                            }
                        }
                    }
                    items(ui.history, key = { it.video.id }) { entry ->
                        val duration = entry.video.durationSeconds * 1000
                        val progress = if (duration > 0) {
                            (entry.positionMs.toFloat() / duration).coerceIn(0f, 1f)
                        } else {
                            null
                        }
                        VideoRow(
                            video = entry.video,
                            onClick = { onOpenVideo(entry.video.id) },
                            progress = progress,
                            trailing = {
                                IconButton(onClick = { vm.removeHistory(entry.video.id) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(
                                            R.string.library_remove_from_history,
                                        ),
                                    )
                                }
                            },
                        )
                    }
                }
            }
        } else {
            if (ui.watchLater.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.library_nothing_saved),
                    message = stringResource(R.string.library_nothing_saved_desc),
                    actionLabel = stringResource(R.string.library_browse_videos),
                    onAction = onOpenSearch,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 20.dp),
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.library_saved_count, ui.watchLater.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = vm::clearWatchLater) {
                                Text(stringResource(R.string.action_clear))
                            }
                        }
                    }
                    items(ui.watchLater, key = { it.id }) { video ->
                        VideoRow(
                            video = video,
                            onClick = { onOpenVideo(video.id) },
                            trailing = {
                                IconButton(onClick = { vm.removeWatchLater(video) }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.library_remove),
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
