package app.streamtube.android.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.streamtube.android.R
import app.streamtube.android.data.HomeCategory
import app.streamtube.android.data.YouTubeRepository
import app.streamtube.android.ui.components.ErrorState
import app.streamtube.android.ui.components.LoadingState
import app.streamtube.android.ui.components.StreamTopBar
import app.streamtube.android.ui.components.VideoCard
import app.streamtube.android.ui.isTelevision
import androidx.lifecycle.viewmodel.compose.viewModel
import app.streamtube.android.ui.AppViewModelFactory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    repository: YouTubeRepository,
    onOpenVideo: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val vm: HomeViewModel = viewModel(factory = AppViewModelFactory { HomeViewModel(repository) })
    val ui by vm.ui.collectAsStateWithLifecycle()
    val isTv = isTelevision()
    val firstCard = remember { FocusRequester() }

    LaunchedEffect(isTv, ui.videos.size) {
        if (isTv && ui.videos.isNotEmpty()) {
            runCatching { firstCard.requestFocus() }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        StreamTopBar(
            title = stringResource(R.string.app_name),
            actions = {
                IconButton(onClick = onOpenSearch) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.menu_search),
                    )
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.menu_settings),
                    )
                }
            },
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(HomeCategory.entries.size) { index ->
                val category = HomeCategory.entries[index]
                FilterChip(
                    selected = ui.category == category,
                    onClick = { vm.select(category) },
                    label = { Text(stringResource(category.labelRes())) },
                )
            }
        }
        PullToRefreshBox(
            isRefreshing = ui.refreshing,
            onRefresh = vm::refresh,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            when {
                ui.loading && ui.videos.isEmpty() -> LoadingState()
                ui.error != null && ui.videos.isEmpty() -> ErrorState(
                    message = ui.error ?: stringResource(R.string.home_error),
                    onRetry = vm::refresh,
                )
                ui.videos.isEmpty() -> ErrorState(
                    message = stringResource(R.string.home_empty),
                    onRetry = vm::refresh,
                )
                else -> LazyVerticalGrid(
                    columns = if (isTv) {
                        GridCells.Fixed(2) // TV: 2 columns, larger targets for remote navigation
                    } else {
                        GridCells.Adaptive(minSize = 300.dp)
                    },
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = if (isTv) {
                        PaddingValues(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 28.dp)
                    } else {
                        PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 20.dp)
                    },
                    horizontalArrangement = Arrangement.spacedBy(if (isTv) { 24.dp } else { 16.dp }),
                    verticalArrangement = Arrangement.spacedBy(if (isTv) { 8.dp } else { 4.dp }),
                ) {
                    itemsIndexed(ui.videos, key = { _, video -> video.id }) { index, video ->
                        VideoCard(
                            video = video,
                            onClick = { onOpenVideo(video.id) },
                            modifier = if (index == 0) {
                                Modifier.focusRequester(firstCard)
                            } else {
                                Modifier
                            },
                        )
                    }
                }
            }
        }
        if (ui.error != null && ui.videos.isNotEmpty()) {
            Text(
                text = ui.error.orEmpty(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
    }
}

private fun HomeCategory.labelRes(): Int = when (this) {
    HomeCategory.FOR_YOU -> R.string.category_for_you
    HomeCategory.MUSIC -> R.string.category_music
    HomeCategory.GAMING -> R.string.category_gaming
    HomeCategory.TECHNOLOGY -> R.string.category_technology
    HomeCategory.LIVE -> R.string.category_live
    HomeCategory.PODCASTS -> R.string.category_podcasts
    HomeCategory.MOVIES -> R.string.category_movies
}
