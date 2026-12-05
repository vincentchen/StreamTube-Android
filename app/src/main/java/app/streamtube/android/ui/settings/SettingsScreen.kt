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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.streamtube.android.R
import app.streamtube.android.data.AppContainer
import app.streamtube.android.data.AppLanguage
import app.streamtube.android.data.SponsorCategories
import app.streamtube.android.data.ThemeMode
import app.streamtube.android.ui.AppViewModelFactory
import app.streamtube.android.ui.components.NetworkImage
import app.streamtube.android.ui.components.StreamTopBar
import app.streamtube.android.util.findActivity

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
    val language by container.settingsStore.language.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize()) {
        StreamTopBar(
            title = stringResource(R.string.settings_title),
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item { SectionTitle(stringResource(R.string.settings_google_account)) }
            item { GoogleAccountSection(container) }
            item { Spacer(Modifier.height(14.dp)) }
            item { HorizontalDivider() }

            item { SectionTitle(stringResource(R.string.settings_youtube_login)) }
            item { YouTubePlaybackSection(container) }
            item { Spacer(Modifier.height(14.dp)) }
            item { HorizontalDivider() }

            item { SectionTitle(stringResource(R.string.settings_appearance)) }
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text(
                        stringResource(R.string.settings_theme),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.theme == mode,
                                onClick = { vm.setTheme(mode) },
                                label = {
                                    Text(
                                        when (mode) {
                                            ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                                            ThemeMode.DARK -> stringResource(R.string.theme_dark)
                                            ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                                        },
                                    )
                                },
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        stringResource(R.string.settings_language),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { option ->
                            FilterChip(
                                selected = language == option,
                                onClick = {
                                    if (language != option) {
                                        vm.setLanguage(option)
                                        // Rebuild the activity so the new locale applies everywhere.
                                        context.findActivity()?.recreate()
                                    }
                                },
                                label = {
                                    Text(
                                        when (option) {
                                            AppLanguage.SYSTEM ->
                                                stringResource(R.string.language_system)
                                            AppLanguage.ENGLISH ->
                                                stringResource(R.string.language_english)
                                            AppLanguage.SIMPLIFIED_CHINESE ->
                                                stringResource(R.string.language_chinese)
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
            item { SectionTitle(stringResource(R.string.settings_playback)) }
            item {
                SwitchRow(
                    title = stringResource(R.string.settings_autoplay),
                    subtitle = stringResource(R.string.settings_autoplay_desc),
                    checked = settings.autoplay,
                    onCheckedChange = vm::setAutoplay,
                )
            }
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(
                        stringResource(R.string.settings_quality),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stringResource(R.string.settings_quality_desc),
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
            item { SectionTitle(stringResource(R.string.settings_enhancements)) }
            item {
                SwitchRow(
                    title = "SponsorBlock",
                    subtitle = stringResource(R.string.settings_sponsorblock_desc),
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
                    title = stringResource(R.string.settings_dearrow),
                    subtitle = stringResource(R.string.settings_dearrow_desc),
                    checked = settings.deArrow,
                    onCheckedChange = vm::setDeArrow,
                )
            }
            item {
                SwitchRow(
                    title = stringResource(R.string.settings_ryd),
                    subtitle = stringResource(R.string.settings_ryd_desc),
                    checked = settings.ryd,
                    onCheckedChange = vm::setRyd,
                )
            }

            item { Spacer(Modifier.height(14.dp)) }
            item { HorizontalDivider() }
            item { SectionTitle(stringResource(R.string.settings_about)) }
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    Text(
                        "StreamTube for Android",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stringResource(R.string.settings_version),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.settings_about_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.settings_open_github),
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
                text = stringResource(R.string.settings_sign_in_desc),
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
                    Text(stringResource(R.string.subscriptions_sign_in))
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
                text = stringResource(R.string.settings_signed_in_desc),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { container.googleAuth.signOut() }) {
                Text(stringResource(R.string.settings_sign_out))
            }
        }

        auth.error?.let { message ->
            Spacer(Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
            )
            TextButton(onClick = { container.googleAuth.clearError() }) {
                Text(stringResource(R.string.action_dismiss))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun YouTubePlaybackSection(container: AppContainer) {
    val cookie by container.youTubeCookieStore.cookie.collectAsStateWithLifecycle()
    val cookieValid = container.youTubeCookieStore.isCookieValid()
    var editing by remember { mutableStateOf(false) }
    var signingIn by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(
            text = stringResource(R.string.settings_youtube_login_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        if (cookie != null) {
            Text(
                text = stringResource(R.string.youtube_cookie_imported),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            // Show validation badge
            Text(
                text = if (cookieValid) {
                    stringResource(R.string.youtube_cookie_valid)
                } else {
                    stringResource(R.string.youtube_cookie_invalid)
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (cookieValid) {
                    androidx.compose.ui.graphics.Color(0xFF4CAF50)
                } else {
                    androidx.compose.ui.graphics.Color(0xFFF44336)
                },
                modifier = Modifier.padding(start = 4.dp),
            )
            // Debug: show actual boolean value
            Text(
                text = "isValid=${cookieValid}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (cookie == null) {
                Button(onClick = { signingIn = true }) {
                    Text(stringResource(R.string.youtube_login_in_app))
                }
            } else {
                OutlinedButton(onClick = { signingIn = true }) {
                    Text(stringResource(R.string.youtube_login_in_app))
                }
            }
            OutlinedButton(
                onClick = {
                    draft = cookie.orEmpty()
                    invalid = false
                    editing = true
                },
            ) {
                Text(
                    stringResource(
                        if (cookie == null) {
                            R.string.youtube_cookie_import
                        } else {
                            R.string.youtube_cookie_update
                        },
                    ),
                )
            }
            if (cookie != null) {
                TextButton(onClick = container.youTubeCookieStore::clear) {
                    Text(stringResource(R.string.youtube_cookie_clear))
                }
            }
        }
    }

    if (signingIn) {
        YouTubeLoginDialog(
            saveCookies = container.youTubeCookieStore::save,
            onDismiss = { signingIn = false },
        )
    }

    if (editing) {
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text(stringResource(R.string.youtube_cookie_import)) },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.youtube_cookie_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = draft,
                        onValueChange = {
                            draft = it
                            invalid = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 5,
                        maxLines = 8,
                        placeholder = { Text("SID=...; HSID=...; SSID=...; SAPISID=...") },
                    )
                    if (invalid) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.youtube_cookie_invalid),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (container.youTubeCookieStore.save(draft)) {
                            editing = false
                        } else {
                            invalid = true
                        }
                    },
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { editing = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
