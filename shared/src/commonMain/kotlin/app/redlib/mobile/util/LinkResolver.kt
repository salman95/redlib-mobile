package app.redlib.mobile.util

sealed interface LinkTarget {
    data class Subreddit(val name: String) : LinkTarget
    data class Post(val path: String) : LinkTarget
    data class User(val name: String) : LinkTarget
    data class Search(val query: String, val subreddit: String?) : LinkTarget
    /** Absolute URL of an image served by the instance. */
    data class Image(val url: String) : LinkTarget
    /** Share links (/r/x/s/abc) that Redlib resolves with a redirect. */
    data class Redirect(val path: String) : LinkTarget
    /** Something on the instance the app has no screen for (wiki, settings…). */
    data class InstancePage(val url: String) : LinkTarget
    data class External(val url: String) : LinkTarget
}

/**
 * Maps links found in posts, comments and incoming intents to app destinations.
 * Reddit links are rewritten to the instance so nothing ever leaves for reddit.com.
 */
object LinkResolver {

    private const val APP_SCHEME = "redlib"

    private val REDDIT_HOSTS = setOf(
        "reddit.com", "www.reddit.com", "old.reddit.com", "new.reddit.com", "np.reddit.com",
        "m.reddit.com", "i.reddit.com", "amp.reddit.com", "sh.reddit.com",
    )
    private val SORTS = setOf("hot", "new", "top", "rising", "controversial", "best")
    private val IMAGE_EXT = Regex("\\.(jpe?g|png|gif|webp|avif)$", RegexOption.IGNORE_CASE)
    private val SHORT_ID = Regex("^[a-z0-9]{5,8}$")

    /**
     * Unwraps links that open this app through its own URL scheme:
     * redlib://r/android, or redlib://open?url=<encoded link> (handy for Shortcuts on iOS).
     */
    fun unwrapAppScheme(link: String): String {
        val rest = link.trim()
        if (!rest.startsWith("$APP_SCHEME://", ignoreCase = true)) return link
        val target = rest.substring(APP_SCHEME.length + 3)
        if (target.startsWith("open?url=")) return percentDecode(target.removePrefix("open?url="), plusAsSpace = false)
        return "/" + target.trimStart('/')
    }

    fun resolve(rawHref: String, instanceBase: String): LinkTarget? {
        val href = rawHref.trim()
        if (href.isEmpty() || href.startsWith("#") || href.startsWith("javascript:", ignoreCase = true)) return null
        val base = SimpleUrl.parse(instanceBase)

        if (href.startsWith("/") && !href.startsWith("//")) return routePath(href, instanceBase)
        if (!href.contains("://") && !href.startsWith("//")) {
            // "r/android" style references, or mailto:/tel:
            return if (href.startsWith("r/") || href.startsWith("u/")) routePath("/$href", instanceBase) else LinkTarget.External(href)
        }

        val url = SimpleUrl.parse(if (href.startsWith("//")) "https:$href" else href) ?: return LinkTarget.External(href)
        if (url.scheme != "http" && url.scheme != "https") return LinkTarget.External(href)
        val host = url.host.lowercase()
        val pathAndQuery = url.pathAndQuery

        if (base != null && url.sameServerAs(base)) return routePath(pathAndQuery, instanceBase)
        return when {
            host in REDDIT_HOSTS -> routePath(pathAndQuery, instanceBase)
            host == "redd.it" -> {
                val id = url.rawPath.trim('/')
                if (SHORT_ID.matches(id)) LinkTarget.Post("/comments/$id") else LinkTarget.External(href)
            }
            host == "i.redd.it" -> LinkTarget.Image(instanceBase.trimEnd('/') + "/img" + url.rawPath)
            host == "preview.redd.it" -> LinkTarget.Image(instanceBase.trimEnd('/') + "/preview/pre" + pathAndQuery)
            host == "external-preview.redd.it" -> LinkTarget.Image(instanceBase.trimEnd('/') + "/preview/external-pre" + pathAndQuery)
            else -> LinkTarget.External(href)
        }
    }

    private fun routePath(pathAndQuery: String, instanceBase: String): LinkTarget {
        val path = pathAndQuery.substringBefore('#').substringBefore('?')
        val query = pathAndQuery.substringBefore('#').substringAfter('?', "")
        val seg = path.split('/').filter { it.isNotEmpty() }
        val abs = instanceBase.trimEnd('/') + pathAndQuery.substringBefore('#')

        fun param(name: String): String? = query.split('&')
            .firstOrNull { it.startsWith("$name=") }
            ?.substringAfter('=')
            ?.let { percentDecode(it) }

        if (seg.isEmpty()) return LinkTarget.Subreddit("popular")
        val first = seg[0].lowercase()
        return when {
            first == "r" && seg.size >= 2 -> {
                val sub = seg[1]
                when {
                    sub.startsWith("u_") && seg.size == 2 -> LinkTarget.User(sub.removePrefix("u_"))
                    seg.size == 2 || (seg.size == 3 && seg[2].lowercase() in SORTS) -> LinkTarget.Subreddit(sub)
                    seg[2] == "comments" && seg.size >= 4 -> LinkTarget.Post(pathAndQuery.substringBefore('#'))
                    seg[2] == "s" && seg.size >= 4 -> LinkTarget.Redirect(path)
                    seg[2] == "search" -> LinkTarget.Search(param("q").orEmpty(), sub)
                    else -> LinkTarget.InstancePage(abs)
                }
            }
            (first == "u" || first == "user") && seg.size >= 2 -> when {
                seg.size >= 4 && seg[2] == "comments" -> LinkTarget.Post(pathAndQuery.substringBefore('#'))
                seg.size >= 4 && seg[2] == "s" -> LinkTarget.Redirect(path)
                else -> LinkTarget.User(seg[1])
            }
            first == "comments" && seg.size >= 2 -> LinkTarget.Post(pathAndQuery.substringBefore('#'))
            first == "search" -> LinkTarget.Search(param("q").orEmpty(), null)
            first in setOf("img", "preview", "thumb", "emote", "emoji", "static", "style") && IMAGE_EXT.containsMatchIn(path) ->
                LinkTarget.Image(abs)
            seg.size == 1 && SHORT_ID.matches(seg[0]) -> LinkTarget.Post("/comments/${seg[0]}")
            else -> LinkTarget.InstancePage(abs)
        }
    }

}
