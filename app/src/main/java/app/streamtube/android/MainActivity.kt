package app.streamtube.android

import android.app.PictureInPictureParams
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.streamtube.android.data.AppContainer
import app.streamtube.android.data.ThemeMode
import app.streamtube.android.ui.channel.ChannelScreen
import app.streamtube.android.ui.home.HomeScreen
import app.streamtube.android.ui.library.LibraryScreen
import app.streamtube.android.ui.search.SearchScreen
import app.streamtube.android.ui.settings.SettingsScreen
import app.streamtube.android.ui.shorts.ShortsScreen
import app.streamtube.android.ui.subscriptions.SubscriptionsScreen
import app.streamtube.android.ui.theme.StreamTubeTheme
import app.streamtube.android.ui.watch.WatchScreen
import app.streamtube.android.util.channelIdFromUrl
import app.streamtube.android.util.videoIdFromUrl

class MainActivity : ComponentActivity() {

    private var deepLink by mutableStateOf<String?>(null)
    private lateinit var container: AppContainer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        deepLink = parseIntent(intent)

        container = (application as StreamTubeApp).container
        setContent {
            val settings by container.settingsStore.settings.collectAsStateWithLifecycle(
                initialValue = app.streamtube.android.data.Settings(),
            )
            val dark = when (settings.theme) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            StreamTubeTheme(darkTheme = dark) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    StreamTubeRoot(
                        container = container,
                        deepLink = deepLink,
                        onDeepLinkHandled = { deepLink = null },
                        onEnterPip = { enterPip() },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLink = parseIntent(intent)
    }

    private fun parseIntent(intent: Intent?): String? {
        val data = intent?.data ?: return null
        return data.toString()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (::container.isInitialized && container.player.player.isPlaying) {
            enterPip()
        }
    }

    private fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val builder = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    builder.setAutoEnterEnabled(true)
                    builder.setSeamlessResizeEnabled(true)
                }
                enterPictureInPictureMode(builder.build())
            }
        }
    }
}

private data class TopDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

private val topDestinations = listOf(
    TopDestination("home", "Home", Icons.Rounded.Home),
    TopDestination("shorts", "Shorts", Icons.Rounded.PlayCircle),
    TopDestination("subscriptions", "Subscriptions", Icons.Rounded.Subscriptions),
    TopDestination("library", "Library", Icons.Rounded.VideoLibrary),
)

@Composable
private fun StreamTubeRoot(
    container: AppContainer,
    deepLink: String?,
    onDeepLinkHandled: () -> Unit,
    onEnterPip: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = topDestinations.any { it.route == currentRoute }

    val openVideo: (String) -> Unit = { id ->
        navController.navigate("watch/$id") {
            if (currentRoute == "watch/{videoId}") {
                popUpTo("watch/{videoId}") { inclusive = true }
            }
        }
    }

    LaunchedEffect(deepLink) {
        val link = deepLink ?: return@LaunchedEffect
        val videoId = videoIdFromUrl(link)
        if (videoId != null) {
            navController.navigate("watch/$videoId")
            onDeepLinkHandled()
            return@LaunchedEffect
        }
        val channelId = channelIdFromUrl(link)
        if (channelId != null && (link.contains("/channel/") || link.contains("/@"))) {
            navController.navigate("channel/${android.net.Uri.encode(link)}")
        }
        onDeepLinkHandled()
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    topDestinations.forEach { destination ->
                        NavigationBarItem(
                            selected = currentRoute == destination.route,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(destination.icon, contentDescription = destination.label)
                            },
                            label = { Text(destination.label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = innerPadding.calculateTopPadding(),
                    bottom = innerPadding.calculateBottomPadding(),
                ),
        ) {
            NavHost(
                navController = navController,
                startDestination = "home",
                modifier = Modifier.fillMaxSize(),
            ) {
                composable("home") {
                    HomeScreen(
                        repository = container.repository,
                        onOpenVideo = openVideo,
                        onOpenSearch = { navController.navigate("search") },
                        onOpenSettings = { navController.navigate("settings") },
                    )
                }
                composable("search") {
                    SearchScreen(
                        repository = container.repository,
                        localStore = container.localStore,
                        onBack = { navController.popBackStack() },
                        onOpenVideo = openVideo,
                        onOpenChannel = { url ->
                            navController.navigate("channel/${android.net.Uri.encode(url)}")
                        },
                    )
                }
                composable("shorts") {
                    ShortsScreen(
                        container = container,
                        onBack = {
                            if (!navController.popBackStack()) {
                                navController.navigate("home")
                            }
                        },
                        onOpenVideo = openVideo,
                    )
                }
                composable("subscriptions") {
                    SubscriptionsScreen(
                        container = container,
                        onOpenVideo = openVideo,
                        onOpenChannel = { url ->
                            navController.navigate("channel/${android.net.Uri.encode(url)}")
                        },
                        onOpenSearch = { navController.navigate("search") },
                    )
                }
                composable("library") {
                    LibraryScreen(
                        container = container,
                        onOpenVideo = openVideo,
                        onOpenSearch = { navController.navigate("search") },
                    )
                }
                composable("settings") {
                    SettingsScreen(
                        container = container,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable(
                    route = "watch/{videoId}",
                    arguments = listOf(navArgument("videoId") { type = NavType.StringType }),
                ) { entry ->
                    val videoId = entry.arguments?.getString("videoId").orEmpty()
                    WatchScreen(
                        videoId = videoId,
                        container = container,
                        onBack = { navController.popBackStack() },
                        onOpenVideo = openVideo,
                        onOpenChannel = { url ->
                            navController.navigate("channel/${android.net.Uri.encode(url)}")
                        },
                        onPip = onEnterPip,
                    )
                }
                composable(
                    route = "channel/{channelUrl}",
                    arguments = listOf(navArgument("channelUrl") { type = NavType.StringType }),
                ) { entry ->
                    val url = android.net.Uri.decode(
                        entry.arguments?.getString("channelUrl").orEmpty(),
                    )
                    ChannelScreen(
                        channelUrl = url,
                        container = container,
                        onBack = { navController.popBackStack() },
                        onOpenVideo = openVideo,
                        onOpenChannel = { next ->
                            navController.navigate("channel/${android.net.Uri.encode(next)}")
                        },
                    )
                }
            }
        }
    }
}
