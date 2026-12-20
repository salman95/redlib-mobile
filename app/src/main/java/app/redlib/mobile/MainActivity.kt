package app.redlib.mobile

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.redlib.mobile.ui.nav.AppNavigator
import app.redlib.mobile.ui.nav.LocalAppContainer
import app.redlib.mobile.ui.nav.LocalNavigator
import app.redlib.mobile.ui.nav.MediaRequest
import app.redlib.mobile.ui.nav.Routes
import app.redlib.mobile.ui.screens.CommunitiesScreen
import app.redlib.mobile.ui.screens.HomeScreen
import app.redlib.mobile.ui.screens.MediaViewer
import app.redlib.mobile.ui.screens.PostScreen
import app.redlib.mobile.ui.screens.SavedScreen
import app.redlib.mobile.ui.screens.SearchScreen
import app.redlib.mobile.ui.screens.SettingsScreen
import app.redlib.mobile.ui.screens.SetupScreen
import app.redlib.mobile.ui.screens.SubredditScreen
import app.redlib.mobile.ui.screens.UserScreen
import app.redlib.mobile.ui.theme.RedlibTheme
import app.redlib.mobile.ui.theme.isAppInDarkTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    /** Reddit/Redlib links opened from other apps. */
    private val pendingLink = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) pendingLink.value = linkFrom(intent)
        val container = (application as RedlibApp).container

        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle()
            val dark = isAppInDarkTheme(settings)
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            RedlibTheme(settings) {
                CompositionLocalProvider(LocalAppContainer provides container) {
                    if (settings.isConfigured) AppRoot(container, pendingLink) else SetupScreen(container)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        linkFrom(intent)?.let { pendingLink.value = it }
    }

    private fun linkFrom(intent: Intent?): String? = when (intent?.action) {
        Intent.ACTION_VIEW -> intent.dataString
        Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let { text ->
            Regex("https?://\\S+").find(text)?.value
        }
        else -> null
    }
}

private fun slideIn(scope: AnimatedContentTransitionScope<NavBackStackEntry>) =
    scope.slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(260)) + fadeIn(tween(260))

private fun slideOut(scope: AnimatedContentTransitionScope<NavBackStackEntry>) =
    scope.slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(260)) + fadeOut(tween(200))

/** Detail destinations slide in from the side; tab destinations just cross-fade. */
private fun NavGraphBuilder.detail(
    route: String,
    arguments: List<androidx.navigation.NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) = composable(
    route = route,
    arguments = arguments,
    enterTransition = { slideIn(this) },
    exitTransition = { fadeOut(tween(200)) },
    popEnterTransition = { fadeIn(tween(200)) },
    popExitTransition = { slideOut(this) },
) { entry -> content(entry) }

@Composable
private fun AppRoot(container: AppContainer, pendingLink: MutableStateFlow<String?>) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var media by remember { mutableStateOf<MediaRequest?>(null) }
    val navigator = remember(nav) { AppNavigator(nav, context, container, scope) { media = it } }

    CompositionLocalProvider(LocalNavigator provides navigator) {
        NavHost(
            navController = nav,
            startDestination = Routes.HOME,
            enterTransition = { fadeIn(tween(180)) },
            exitTransition = { fadeOut(tween(180)) },
        ) {
            composable(Routes.HOME) { HomeScreen() }
            composable(Routes.COMMUNITIES) { CommunitiesScreen() }
            composable(Routes.SETTINGS) { SettingsScreen() }
            composable(
                Routes.SEARCH,
                arguments = listOf(
                    navArgument("q") { type = NavType.StringType; defaultValue = "" },
                    navArgument("sub") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { entry ->
                val q = entry.arguments?.getString("q").orEmpty()
                val sub = entry.arguments?.getString("sub").orEmpty()
                // The Search tab is the root search entry; searches opened from elsewhere get a back button.
                val isTab = nav.previousBackStackEntry?.destination?.route == Routes.HOME || nav.previousBackStackEntry == null
                SearchScreen(q, sub.ifBlank { null }, isTab = isTab && q.isBlank() && sub.isBlank())
            }
            detail(Routes.SUBREDDIT, listOf(navArgument("name") { type = NavType.StringType })) { entry ->
                SubredditScreen(entry.arguments?.getString("name").orEmpty())
            }
            detail(Routes.USER, listOf(navArgument("name") { type = NavType.StringType })) { entry ->
                UserScreen(entry.arguments?.getString("name").orEmpty())
            }
            detail(Routes.SAVED) { SavedScreen() }
            detail(Routes.POST, listOf(navArgument("path") { type = NavType.StringType; defaultValue = "" })) { entry ->
                PostScreen(entry.arguments?.getString("path").orEmpty())
            }
        }

        media?.let { request -> MediaViewer(request) { media = null } }
    }

    val link by pendingLink.collectAsStateWithLifecycle()
    LaunchedEffect(link) {
        val l = link ?: return@LaunchedEffect
        pendingLink.value = null
        navigator.openLink(l)
    }
}
