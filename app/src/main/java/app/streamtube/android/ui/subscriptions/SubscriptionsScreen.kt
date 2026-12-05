package app.streamtube.android.ui.subscriptions

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.streamtube.android.data.AppContainer
import app.streamtube.android.R
import app.streamtube.android.data.ChannelItem
import app.streamtube.android.ui.AppViewModelFactory
import app.streamtube.android.ui.components.LoadingState
import app.streamtube.android.ui.components.NetworkImage
import app.streamtube.android.ui.components.SectionHeader
import app.streamtube.android.ui.components.StreamTopBar
import app.streamtube.android.ui.components.VideoRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsScreen(
    container: AppContainer,
    onOpenVideo: (String) -> Unit,
    onOpenChannel: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val vm: SubscriptionsViewModel = viewModel(
        factory = AppViewModelFactory { SubscriptionsViewModel(container) },
    )
    val ui by vm.ui.collectAsStateWithLifecycle()
    val signInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        container.googleAuth.handleSignInResult(result.data)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        StreamTopBar(
            title = stringResource(R.string.subscriptions_title),
            actions = {
                if (ui.googleUser != null) {
                    IconButton(onClick = vm::refreshAccount) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.subscriptions_refresh),
                        )
                    }
                }
                IconButton(onClick = onOpenSearch) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.subscriptions_find_channels),
                    )
                }
            },
        )

        PullToRefreshBox(
            isRefreshing = ui.refreshing,
            onRefresh = vm::refresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                ui.loading && ui.videos.isEmpty() && ui.googleUser == null -> LoadingState()
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    item {
                        if (ui.googleUser != null) {
                            GoogleAccountCard(
                                name = ui.googleUser?.name.orEmpty(),
                                email = ui.googleUser?.email.orEmpty(),
                                avatar = ui.googleUser?.avatar.orEmpty(),
                                loading = ui.accountLoading,
                                error = ui.accountError,
                                importing = ui.importing,
                                channels = ui.accountChannels,
                                onRetry = vm::refreshAccount,
                                onImport = vm::importAccountChannels,
                                onOpenChannel = onOpenChannel,
                            )
                        } else {
                            SignInPrompt(
                                busy = ui.googleBusy,
                                onSignIn = {
                                    signInLauncher.launch(container.googleAuth.signInIntent())
                                },
                                onOpenSettings = onOpenSettings,
                            )
                        }
                    }

                    if (ui.channels.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = stringResource(R.string.subscriptions_your_channels),
                                actionLabel = stringResource(R.string.subscriptions_find),
                                onAction = onOpenSearch,
                            )
                        }
                        item {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                items(ui.channels, key = { it.id }) { channel ->
                                    Column(
                                        modifier = Modifier
                                            .width(76.dp)
                                            .clickable { onOpenChannel(channel.url) },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(CircleShape),
                                        ) {
                                            NetworkImage(
                                                url = channel.avatar,
                                                contentDescription = channel.name,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = channel.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item { SectionHeader(stringResource(R.string.subscriptions_latest_uploads)) }

                    if (ui.videos.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    Icons.Rounded.PersonAdd,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = ui.error ?: stringResource(R.string.subscriptions_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(onClick = onOpenSearch) {
                                    Text(stringResource(R.string.subscriptions_find_channels))
                                }
                            }
                        }
                    } else {
                        items(ui.videos, key = { it.id }) { video ->
                            VideoRow(
                                video = video,
                                onClick = { onOpenVideo(video.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoogleAccountCard(
    name: String,
    email: String,
    avatar: String,
    loading: Boolean,
    error: String?,
    importing: Boolean,
    channels: List<ChannelItem>,
    onRetry: () -> Unit,
    onImport: () -> Unit,
    onOpenChannel: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape),
            ) {
                if (avatar.isNotBlank()) {
                    NetworkImage(
                        url = avatar,
                        contentDescription = name,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        Icons.Rounded.AccountCircle,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name.ifBlank { stringResource(R.string.subscriptions_google_account) },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = email,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = if (channels.isEmpty()) {
                stringResource(R.string.subscriptions_readonly_note)
            } else {
                stringResource(R.string.subscriptions_found_count, channels.size)
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (error != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = error,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
            )
            TextButton(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
        }

        if (channels.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(channels, key = { it.id }) { channel ->
                    Column(
                        modifier = Modifier
                            .width(64.dp)
                            .clickable { onOpenChannel(channel.url) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape),
                        ) {
                            NetworkImage(
                                url = channel.avatar,
                                contentDescription = channel.name,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onImport, enabled = !importing) {
                Text(
                    if (importing) {
                        stringResource(R.string.subscriptions_importing)
                    } else {
                        stringResource(R.string.subscriptions_import_all)
                    },
                )
            }
        }
    }
}

@Composable
private fun SignInPrompt(
    busy: Boolean,
    onSignIn: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(14.dp),
    ) {
        Text(
            stringResource(R.string.subscriptions_google_account),
            style = MaterialTheme.typography.titleSmall,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.subscriptions_sign_in_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onSignIn, enabled = !busy) {
                Text(stringResource(R.string.subscriptions_sign_in))
            }
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = onOpenSettings) {
                Text(stringResource(R.string.menu_settings))
            }
        }
    }
}
