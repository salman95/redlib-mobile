package app.redlib.mobile.data.repo

import app.redlib.mobile.data.model.CommentNode
import app.redlib.mobile.data.model.InstanceInfo
import app.redlib.mobile.data.model.ListingPage
import app.redlib.mobile.data.model.PostPage
import app.redlib.mobile.data.net.RedlibClient
import app.redlib.mobile.data.parser.RedlibParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

class RedlibRepository(private val client: RedlibClient) {

    /**
     * A subreddit, a multireddit ("a+b+c"), "popular" or "all".
     * Sort is a path segment, exactly like Redlib's own sort links.
     */
    suspend fun subreddit(name: String, sort: String, timeframe: String?, after: String?): ListingPage {
        val path = "/r/$name/$sort"
        val url = client.url(path, mapOf("t" to timeframe.takeIf { sort.needsTimeframe() }, "after" to after))
        return listing(url)
    }

    suspend fun user(name: String, listing: String, sort: String, timeframe: String?, after: String?): ListingPage {
        val url = client.url(
            "/user/$name/$listing",
            mapOf("sort" to sort, "t" to timeframe.takeIf { sort.needsTimeframe() }, "after" to after),
        )
        return listing(url)
    }

    suspend fun search(
        query: String,
        subreddit: String?,
        sort: String,
        timeframe: String?,
        after: String?,
        communitiesOnly: Boolean = false,
    ): ListingPage {
        val path = if (subreddit.isNullOrBlank()) "/search" else "/r/$subreddit/search"
        val url = client.url(
            path,
            mapOf(
                "q" to query,
                "restrict_sr" to if (subreddit.isNullOrBlank()) null else "on",
                "sort" to sort,
                "t" to timeframe.takeIf { sort != "new" },
                "after" to after,
                "type" to if (communitiesOnly) "sr_user" else null,
            ),
        )
        return listing(url)
    }

    /** [path] is a permalink or a single-thread link, optionally with a query string. */
    suspend fun post(path: String, sort: String?): PostPage {
        val url = client.url(path).let { u ->
            if (sort.isNullOrBlank()) u else u.newBuilder().setQueryParameter("sort", sort).build()
        }
        val result = client.get(url)
        return withContext(Dispatchers.Default) { RedlibParser.parsePostPage(result.html, client.baseUrlString) }
    }

    /** Next page of top-level comments; [cursor] is already URL-encoded by Redlib. */
    suspend fun moreComments(permalink: String, sort: String, cursor: String): List<CommentNode> {
        val clean = permalink.substringBefore('?').substringBefore('#')
        val url = client.url("$clean?sort=$sort&cursor=$cursor")
        val result = client.get(url)
        return withContext(Dispatchers.Default) { RedlibParser.parseCommentsPage(result.html, client.baseUrlString) }
    }

    /** Quarantine walls are dismissed by POSTing their form; the server then sets a cookie. */
    suspend fun acceptWall(actionPath: String) {
        client.post(client.url(actionPath))
    }

    suspend fun instanceInfo(): InstanceInfo {
        val result = client.get(client.url("/info.json"))
        return RedlibParser.parseInstanceInfo(result.html)
            ?: if (result.html.contains("redlib", ignoreCase = true)) {
                InstanceInfo("redlib", "unknown", "")
            } else {
                throw IOException("This doesn't look like a Redlib instance")
            }
    }

    /** Resolves share links (/r/x/s/abc, /abc) that Redlib answers with a redirect. */
    suspend fun resolveRedirect(path: String): String {
        val result = client.get(client.url(path))
        return result.finalUrl.encodedPath + (result.finalUrl.encodedQuery?.let { "?$it" } ?: "")
    }

    private suspend fun listing(url: okhttp3.HttpUrl): ListingPage {
        val result = client.get(url)
        return withContext(Dispatchers.Default) { RedlibParser.parseListing(result.html, client.baseUrlString) }
    }

    private fun String.needsTimeframe() = this == "top" || this == "controversial"
}
