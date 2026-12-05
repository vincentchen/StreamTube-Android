@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package app.streamtube.android.ui.shorts

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import app.streamtube.android.R
import app.streamtube.android.data.AppContainer
import app.streamtube.android.data.VideoItem
import app.streamtube.android.ui.AppViewModelFactory
import app.streamtube.android.ui.components.ErrorState
import app.streamtube.android.ui.components.NetworkImage
import app.streamtube.android.ui.isTelevision
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun ShortsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenVideo: (String) -> Unit,
) {
    val vm: ShortsViewModel = viewModel(factory = AppViewModelFactory { ShortsViewModel(container) })
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { ui.videos.size })
    val isTv = isTelevision()
    val pagerFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(isTv, ui.videos.size) {
        if (isTv && ui.videos.isNotEmpty()) {
            runCatching { pagerFocus.requestFocus() }
        }
    }

    DisposableEffect(Unit) {
        onDispose { vm.stopPlayback() }
    }

    LaunchedEffect(ui.videos.size) {
        if (ui.videos.isNotEmpty() && pagerState.currentPage >= ui.videos.size) {
            pagerState.scrollToPage(0)
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            if (ui.videos.isNotEmpty()) vm.onPageSelected(page)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(pagerFocus)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) {
                    return@onPreviewKeyEvent false
                }
                when (event.key) {
                    Key.DirectionUp -> {
                        scope.launch {
                            pagerState.animateScrollToPage(
                                (pagerState.currentPage - 1).coerceAtLeast(0),
                            )
                        }
                        true
                    }
                    Key.DirectionDown -> {
                        scope.launch {
                            pagerState.animateScrollToPage(
                                (pagerState.currentPage + 1)
                                    .coerceAtMost((ui.videos.size - 1).coerceAtLeast(0)),
                            )
                        }
                        true
                    }
                    Key.DirectionCenter, Key.Enter, Key.MediaPlayPause -> {
                        vm.togglePlayPause()
                        true
                    }
                    else -> false
                }
            }
            .focusable(),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    player = container.player.player
                }
            },
            update = { view -> view.player = container.player.player },
            onRelease = { view -> view.player = null },
        )

        when {
            ui.loading -> CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = Color.White,
            )
            ui.error != null && ui.videos.isEmpty() -> ErrorState(
                message = ui.error ?: stringResource(R.string.error_could_not_load_shorts),
                onRetry = vm::load,
                modifier = Modifier.fillMaxSize(),
            )
            ui.videos.isEmpty() -> Text(
                text = stringResource(R.string.shorts_none),
                color = Color.White,
                modifier = Modifier.align(Alignment.Center),
            )
            else -> {
                VerticalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 1,
                ) { page ->
                    val video = ui.videos.getOrNull(page) ?: return@VerticalPager
                    val isCurrent = page == pagerState.currentPage
                    ShortsPage(
                        video = video,
                        isCurrent = isCurrent,
                        playing = ui.playing && isCurrent,
                        detailsLoading = ui.detailsLoading && isCurrent,
                        muted = ui.muted,
                        onTap = { if (isCurrent) vm.togglePlayPause() },
                        onShare = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "https://www.youtube.com/shorts/${video.id}",
                                )
                            }
                            context.startActivity(
                                Intent.createChooser(
                                    intent,
                                    context.getString(R.string.action_share_short),
                                ),
                            )
                        },
                        onOpen = { onOpenVideo(video.id) },
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent),
                            ),
                        )
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = Color.White,
                        )
                    }
                    Text(
                        text = stringResource(R.string.shorts_title),
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = vm::toggleMute) {
                        Icon(
                            imageVector = if (ui.muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = if (ui.muted) {
                                stringResource(R.string.shorts_unmute)
                            } else {
                                stringResource(R.string.shorts_mute)
                            },
                            tint = Color.White,
                        )
                    }
                }

                if (ui.videos.isNotEmpty() && ui.error != null) {
                    Text(
                        text = ui.error.orEmpty(),
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(start = 16.dp, end = 16.dp, top = 52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }

                if (ui.videos.size > 1) {
                    Text(
                        text = "${pagerState.currentPage + 1} / ${ui.videos.size}",
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortsPage(
    video: VideoItem,
    isCurrent: Boolean,
    playing: Boolean,
    detailsLoading: Boolean,
    muted: Boolean,
    onTap: () -> Unit,
    onShare: () -> Unit,
    onOpen: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTap,
            ),
    ) {
        if (!playing || detailsLoading) {
            NetworkImage(
                url = video.thumbnail,
                contentDescription = video.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        }
        if (detailsLoading && isCurrent) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = Color.White,
            )
        }

        if (isCurrent) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)),
                        ),
                    )
                    .padding(start = 16.dp, end = 72.dp, top = 48.dp, bottom = 28.dp),
            ) {
                Text(
                    text = video.title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = listOf(video.channelName, video.viewsText)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.labelMedium,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (muted) {
                        stringResource(R.string.shorts_tap_play_muted)
                    } else {
                        stringResource(R.string.shorts_tap_play)
                    },
                    color = Color.White.copy(alpha = 0.55f),
                    style = MaterialTheme.typography.labelMedium,
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 10.dp, bottom = 36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ShortAction(Icons.Rounded.Share, stringResource(R.string.action_share), onShare)
                ShortAction(Icons.Rounded.OpenInNew, stringResource(R.string.action_open), onOpen)
            }
        }
    }
}

@Composable
private fun ShortAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center,
        ) {
            IconButton(onClick = onClick) {
                Icon(icon, contentDescription = label, tint = Color.White)
            }
        }
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.8f),
            style = MaterialTheme.typography.labelMedium,
        )
    }
}
