package app.streamtube.android.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.streamtube.android.data.AppContainer
import app.streamtube.android.data.SponsorCategories
import app.streamtube.android.data.ThemeMode
import app.streamtube.android.ui.AppViewModelFactory
import app.streamtube.android.ui.components.NetworkImage
import app.streamtube.android.ui.components.StreamTopBar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
) {
    val vm: SettingsViewModel = viewModel(
        factory = AppViewModelFactory { SettingsViewModel(container) },
    )
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize()) {
        StreamTopBar(
            title = "Settings",
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp),
        ) {
            item { SectionTitle("Google account") }
            item { GoogleAccountSection(container) }
            item { Spacer(Modifier.height(14.dp)) }
            item { HorizontalDivider() }

            item { SectionTitle("Appearance") }
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text("Theme", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.theme == mode,
                                onClick = { vm.setTheme(mode) },
                                label = {
                                    Text(
                                        when (mode) {
                                            ThemeMode.SYSTEM -> "System"
                                            ThemeMode.DARK -> "Dark"
                                            ThemeMode.LIGHT -> "Light"
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(14.dp)) }
            item { HorizontalDivider() }
            item { SectionTitle("Playback") }
            item {
                SwitchRow(
                    title = "Autoplay next video",
                    subtitle = "Continue with a related video when one ends",
                    checked = settings.autoplay,
                    onCheckedChange = vm::setAutoplay,
                )
            }
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text("Preferred quality", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "The player picks the best stream at or below this height.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2160, 1440, 1080, 720, 480, 360).forEach { height ->
                            FilterChip(
                                selected = settings.defaultQuality == height,
                                onClick = { vm.setDefaultQuality(height) },
                                label = { Text("${height}p") },
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(14.dp)) }
            item { HorizontalDivider() }
            item { SectionTitle("Enhancements") }
            item {
                SwitchRow(
                    title = "SponsorBlock",
                    subtitle = "Skip sponsor segments automatically",
                    checked = settings.sponsorBlock,
                    onCheckedChange = vm::setSponsorBlock,
                )
            }
            if (settings.sponsorBlock) {
                item {
                    FlowRow(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SponsorCategories.forEach { (key, label) ->
                            FilterChip(
                                selected = key in settings.sponsorCategories,
                                onClick = {
                                    vm.setSponsorCategory(key, key !in settings.sponsorCategories)
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }
            item {
                SwitchRow(
                    title = "DeArrow",
                    subtitle = "Replace clickbait titles and thumbnails",
                    checked = settings.deArrow,
                    onCheckedChange = vm::setDeArrow,
                )
            }
            item {
                SwitchRow(
                    title = "Return YouTube Dislike",
                    subtitle = "Show community dislike counts",
                    checked = settings.ryd,
                    onCheckedChange = vm::setRyd,
                )
            }

            item { Spacer(Modifier.height(14.dp)) }
            item { HorizontalDivider() }
            item { SectionTitle("About") }
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Text("StreamTube for Android", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "Version 0.1.0 · GPL-3.0-or-later",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "A native Android client inspired by Stream-Tube-Desktop. " +
                            "Playback metadata comes from NewPipeExtractor; search uses YouTube's " +
                            "public InnerTube API. Not affiliated with YouTube.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Open the project on GitHub",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable {
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(
                                            "https://github.com/vincentchen/StreamTube-Android",
                                        ),
                                    ),
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 6.dp),
    )
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun GoogleAccountSection(container: AppContainer) {
    val auth by container.googleAuth.state.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        container.googleAuth.handleSignInResult(result.data)
    }

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        if (auth.user == null) {
            Text(
                text = "Sign in with Google to load your YouTube subscriptions. " +
                    "StreamTube asks only for read-only access and never stores your password.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { launcher.launch(container.googleAuth.signInIntent()) },
                enabled = !auth.busy,
            ) {
                if (auth.busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text("Sign in with Google")
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.size(42.dp).clip(CircleShape)) {
                    if (auth.user?.avatar.isNullOrBlank()) {
                        Icon(
                            Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        NetworkImage(
                            url = auth.user?.avatar.orEmpty(),
                            contentDescription = auth.user?.name,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                Spacer(Modifier.padding(horizontal = 6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = auth.user?.name.orEmpty(),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = auth.user?.email.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Read-only access to your YouTube subscriptions. " +
                    "Your token stays on this device and is never uploaded.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { container.googleAuth.signOut() }) {
                Text("Sign out")
            }
        }

        auth.error?.let { message ->
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
            )
            TextButton(onClick = { container.googleAuth.clearError() }) { Text("Dismiss") }
        }
    }
}
