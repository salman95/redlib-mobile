package app.redlib.mobile.ui.nav

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import app.redlib.mobile.AppContainer
import app.redlib.mobile.data.model.GalleryItem
import app.redlib.mobile.data.model.Post
import app.redlib.mobile.data.model.VideoMedia
import app.redlib.mobile.util.LinkResolver
import app.redlib.mobile.util.LinkTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val COMMUNITIES = "communities"
    const val SEARCH = "search?q={q}&sub={sub}"
    const val SETTINGS = "settings"
    const val SUBREDDIT = "r/{name}"
    const val POST = "post?path={path}"
    const val USER = "u/{name}"
    const val SAVED = "saved"

    val topLevel = setOf(HOME, COMMUNITIES, SEARCH, SETTINGS)

    fun subreddit(name: String) = "r/${Uri.encode(name)}"
    fun user(name: String) = "u/${Uri.encode(name)}"
    fun post(path: String) = "post?path=${Uri.encode(path)}"
    fun search(query: String = "", sub: String? = null) = "search?q=${Uri.encode(query)}&sub=${Uri.encode(sub.orEmpty())}"
}

sealed interface MediaRequest {
    data class Images(val items: List<GalleryItem>, val startIndex: Int = 0) : MediaRequest
    /** [startPositionMs] lets fullscreen continue from where an inline player was. */
    data class Video(val video: VideoMedia, val loop: Boolean, val startPositionMs: Long = 0L) : MediaRequest
}

class AppNavigator(
    private val nav: NavHostController,
    private val context: Context,
    private val container: AppContainer,
    private val scope: CoroutineScope,
    private val onMedia: (MediaRequest) -> Unit,
) {
    private val baseUrl: String get() = runCatching { container.client.baseUrlString }.getOrDefault("")

    fun back() {
        nav.popBackStack()
    }

    fun switchTab(route: String) {
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openSubreddit(name: String) {
        if (name.isNotBlank()) nav.navigate(Routes.subreddit(name))
    }

    fun openUser(name: String) {
        if (name.isNotBlank() && name != "[deleted]") nav.navigate(Routes.user(name))
    }

    /** [post] (when known) is cached so the post screen can show it before comments load. */
    fun openPost(path: String, post: Post? = null) {
        val clean = path.substringBefore('#')
        if (post != null) container.postCache.put(clean, post)
        nav.navigate(Routes.post(clean))
    }

    fun openSearch(query: String = "", subreddit: String? = null) {
        nav.navigate(Routes.search(query, subreddit))
    }

    fun openSaved() {
        nav.navigate(Routes.SAVED)
    }

    fun openMedia(request: MediaRequest) = onMedia(request)

    fun openImage(url: String) = onMedia(MediaRequest.Images(listOf(GalleryItem(url))))

    /** Route any link: internal Reddit/Redlib links open in-app, everything else in the browser. */
    fun openLink(href: String) {
        when (val target = LinkResolver.resolve(href, baseUrl)) {
            null -> Unit
            is LinkTarget.Subreddit -> openSubreddit(target.name)
            is LinkTarget.Post -> openPost(target.path)
            is LinkTarget.User -> openUser(target.name)
            is LinkTarget.Search -> openSearch(target.query, target.subreddit)
            is LinkTarget.Image -> openImage(target.url)
            is LinkTarget.InstancePage -> openExternal(target.url)
            is LinkTarget.External -> openExternal(target.url)
            is LinkTarget.Redirect -> scope.launch {
                val resolved = runCatching { container.repository.resolveRedirect(target.path) }.getOrNull()
                if (resolved != null && resolved != target.path) openLink(resolved)
                else openExternal(baseUrl + target.path)
            }
        }
    }

    fun openExternal(url: String) {
        val uri = Uri.parse(url)
        try {
            if (container.settings.current.inAppBrowser && (uri.scheme == "http" || uri.scheme == "https")) {
                CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, uri)
            } else {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show()
        }
    }

    fun share(text: String, title: String? = null) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            if (title != null) putExtra(Intent.EXTRA_SUBJECT, title)
        }
        context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun redditUrl(path: String) = "https://www.reddit.com$path"
    fun instanceUrl(path: String) = baseUrl + path
}

val LocalNavigator = staticCompositionLocalOf<AppNavigator> { error("AppNavigator not provided") }
val LocalAppContainer = staticCompositionLocalOf<AppContainer> { error("AppContainer not provided") }
