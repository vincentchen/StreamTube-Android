@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package app.streamtube.android.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.compose.ui.res.stringResource
import app.streamtube.android.R
import app.streamtube.android.data.VideoItem
import app.streamtube.android.player.PlayerController
import app.streamtube.android.util.formatDuration
import app.streamtube.android.util.formatSpeed
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayer(
    controller: PlayerController,
    video: VideoItem?,
    modifier: Modifier = Modifier,
    fullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit,
    onPip: (() -> Unit)? = null,
    onSettings: () -> Unit,
) {
    val state by controller.state.collectAsStateWithLifecycle()
    var controlsVisible by remember { mutableStateOf(true) }
    var sliderValue by remember { mutableStateOf<Float?>(null) }
    val view = LocalView.current

    LaunchedEffect(state.isPlaying, controlsVisible) {
        if (state.isPlaying && controlsVisible) {
            delay(3500)
            controlsVisible = false
        }
    }

    DisposableEffect(state.isPlaying) {
        view.keepScreenOn = state.isPlaying
        onDispose { view.keepScreenOn = false }
    }

    val durationMs = state.durationMs.coerceAtLeast(1L)
    val currentFraction = sliderValue
        ?: (state.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    val shownPositionMs = (currentFraction * durationMs).toLong()

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                PlayerView(context).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    player = controller.player
                }
            },
            update = { playerView -> playerView.player = controller.player },
            onRelease = { playerView -> playerView.player = null },
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = { offset ->
                            val delta = if (offset.x < size.width / 2f) -10_000L else 10_000L
                            controller.seekTo((controller.player.currentPosition + delta).coerceAtLeast(0L))
                            controlsVisible = true
                        },
                    )
                },
        )

        if (state.isBuffering) {
            CircularProgressIndicator(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(38.dp),
                color = Color.White,
                strokeWidth = 3.dp,
            )
        }

        state.error?.let { error ->
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color.Black.copy(alpha = 0.72f))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.player_error), color = Color.White, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = error,
                    color = Color.White.copy(alpha = 0.75f),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { controller.clearError() }) { Text(stringResource(R.string.action_dismiss)) }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible || !state.isPlaying,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(Modifier.fillMaxSize()) {
                if (fullscreen) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent),
                                ),
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onToggleFullscreen) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.player_exit_fullscreen), tint = Color.White)
                        }
                        Text(
                            text = video?.title.orEmpty(),
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                IconButton(
                    onClick = {
                        if (state.ended) {
                            controller.seekTo(0)
                            controller.togglePlayPause()
                        } else {
                            controller.togglePlayPause()
                        }
                        controlsVisible = true
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(68.dp)
                        .background(Color.Black.copy(alpha = 0.45f), shape = MaterialTheme.shapes.extraLarge),
                ) {
                    Icon(
                        imageVector = when {
                            state.ended -> Icons.Rounded.Replay
                            state.isPlaying -> Icons.Rounded.Pause
                            else -> Icons.Rounded.PlayArrow
                        },
                        contentDescription = if (state.isPlaying) stringResource(R.string.player_pause) else stringResource(R.string.player_play),
                        tint = Color.White,
                        modifier = Modifier.size(40.dp),
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.82f)),
                            ),
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Slider(
                        value = currentFraction,
                        onValueChange = { sliderValue = it },
                        onValueChangeFinished = {
                            sliderValue?.let { controller.seekTo((it * durationMs).toLong()) }
                            sliderValue = null
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                        ),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formatDuration(shownPositionMs / 1000),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(
                            text = " / ${formatDuration(state.durationMs / 1000)}",
                            color = Color.White.copy(alpha = 0.65f),
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = onSettings) {
                            Text(
                                text = formatSpeed(state.speed),
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                        IconButton(
                            onClick = { controller.setSubtitlesEnabled(!state.subtitlesEnabled) },
                        ) {
                            Icon(
                                Icons.Rounded.Subtitles,
                                contentDescription = stringResource(R.string.player_captions),
                                tint = if (state.subtitlesEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.White
                                },
                            )
                        }
                        IconButton(onClick = onSettings) {
                            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.player_settings), tint = Color.White)
                        }
                        if (onPip != null) {
                            IconButton(onClick = onPip) {
                                Icon(
                                    Icons.Rounded.PictureInPictureAlt,
                                    contentDescription = stringResource(R.string.player_pip),
                                    tint = Color.White,
                                )
                            }
                        }
                        IconButton(onClick = onToggleFullscreen) {
                            Icon(
                                imageVector = if (fullscreen) {
                                    Icons.Rounded.FullscreenExit
                                } else {
                                    Icons.Rounded.Fullscreen
                                },
                                contentDescription = if (fullscreen) stringResource(R.string.player_exit_fullscreen) else stringResource(R.string.player_fullscreen),
                                tint = Color.White,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyPlayer(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.player_no_video),
            color = Color.White.copy(alpha = 0.6f),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
fun PlaybackActionRow(
    onLike: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onDownload: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        TextButton(onClick = onLike) { Text(stringResource(R.string.player_like)) }
        TextButton(onClick = onSave) { Text(stringResource(R.string.action_save)) }
        TextButton(onClick = onShare) { Text(stringResource(R.string.action_share)) }
        if (onDownload != null) {
            TextButton(onClick = onDownload) { Text(stringResource(R.string.player_download)) }
        }
    }
}
