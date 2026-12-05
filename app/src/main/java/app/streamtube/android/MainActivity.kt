package app.streamtube.android

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.streamtube.android.R
import app.streamtube.android.data.AppContainer
import app.streamtube.android.data.ThemeMode
import app.streamtube.android.ui.channel.ChannelScreen
import app.streamtube.android.ui.isTelevision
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
import app.streamtube.android.util.withAppLanguage

class MainActivity : ComponentActivity() {

    private var deepLink by mutableStateOf<String?>(null)
    private lateinit var container: AppContainer

    override fun attachBaseContext(newBase: Context) {
        val language = runCatching {
            (newBase.applicationContext as StreamTubeApp).container.settingsStore.currentLanguage()
        }.getOrDefault(app.streamtube.android.data.AppLanguage.SYSTEM)
        super.attachBaseContext(newBase.withAppLanguage(language))
    }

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
    @StringRes val labelRes: Int,
    val icon: ImageVector,
)

private val topDestinations = listOf(
    TopDestination("home", R.string.menu_home, Icons.Rounded.Home),
    TopDestination("shorts", R.string.menu_shorts, Icons.Rounded.PlayCircle),
    TopDestination("subscriptions", R.string.menu_subscriptions, Icons.Rounded.Subscriptions),
    TopDestination("library", R.string.menu_library, Icons.Rounded.VideoLibrary),
)

private val tvDestinations = topDestinations + listOf(
    TopDestination("search", R.string.menu_search, Icons.Rounded.Search),
    TopDestination("settings", R.string.menu_settings, Icons.Rounded.Settings),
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

    val isTv = isTelevision()
    val navigationRoutes = if (isTv) {
        tvDestinations.map { it.route }.toSet()
    } else {
        topDestinations.map { it.route }.toSet()
    }
    val showNavigation = currentRoute in navigationRoutes

    val navigateTop: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (!isTv && showNavigation) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    topDestinations.forEach { destination ->
                        NavigationBarItem(
                            selected = currentRoute == destination.route,
                            onClick = { navigateTop(destination.route) },
                            icon = {
                                Icon(destination.icon, contentDescription = stringResource(destination.labelRes))
                            },
                            label = { Text(stringResource(destination.labelRes)) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        if (isTv) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (showNavigation) {
                    TvNavigationRail(
                        currentRoute = currentRoute,
                        onNavigate = navigateTop,
                    )
                }
                AppNavHost(
                    navController = navController,
                    container = container,
                    openVideo = openVideo,
                    onEnterPip = onEnterPip,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        } else {
            AppNavHost(
                navController = navController,
                container = container,
                openVideo = openVideo,
                onEnterPip = onEnterPip,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
        }
    }
}

@Composable
private fun TvNavigationRail(currentRoute: String?, onNavigate: (String) -> Unit) {
    NavigationRail(
        modifier = Modifier.fillMaxHeight(),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        tvDestinations.forEach { destination ->
            NavigationRailItem(
                selected = currentRoute == destination.route,
                onClick = { onNavigate(destination.route) },
                icon = {
                    Icon(destination.icon, contentDescription = stringResource(destination.labelRes))
                },
                label = { Text(stringResource(destination.labelRes)) },
                alwaysShowLabel = false,
            )
        }
    }
}

@Composable
private fun AppNavHost(
    navController: androidx.navigation.NavHostController,
    container: AppContainer,
    openVideo: (String) -> Unit,
    onEnterPip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = "home",
        modifier = modifier,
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
                onOpenSettings = { navController.navigate("settings") },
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
