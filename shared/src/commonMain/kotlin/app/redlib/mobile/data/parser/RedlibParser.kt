package app.redlib.mobile.data.parser

import app.redlib.mobile.data.model.Comment
import app.redlib.mobile.data.model.CommentNode
import app.redlib.mobile.data.model.FeedItem
import app.redlib.mobile.data.model.Flair
import app.redlib.mobile.data.model.GalleryItem
import app.redlib.mobile.data.model.InstanceInfo
import app.redlib.mobile.data.model.ListingPage
import app.redlib.mobile.data.model.MoreComments
import app.redlib.mobile.data.model.Poll
import app.redlib.mobile.data.model.PollOption
import app.redlib.mobile.data.model.Post
import app.redlib.mobile.data.model.PostPage
import app.redlib.mobile.data.model.PostType
import app.redlib.mobile.data.model.SubredditInfo
import app.redlib.mobile.data.model.SubredditResult
import app.redlib.mobile.data.model.UserComment
import app.redlib.mobile.data.model.UserInfo
import app.redlib.mobile.data.model.VideoMedia
import com.fleeksoft.ksoup.Ksoup
import com.fleeksoft.ksoup.nodes.Document
import com.fleeksoft.ksoup.nodes.Element

/** Thrown when Redlib renders an error, gate or notice page instead of content. */
class RedlibPageException(
    message: String,
    val kind: Kind,
    /** For quarantine walls: the form action to POST to before retrying. */
    val actionPath: String? = null,
) : Exception(message) {
    enum class Kind { ERROR, NSFW_GATED, QUARANTINED, INFO }
}

/**
 * Parses the HTML that Redlib (polak14 fork, upstream-compatible templates) renders.
 * Pure Kotlin, shared by Android and iOS and covered by unit tests.
 */
object RedlibParser {

    private val POST_TYPES = mapOf(
        "self" to PostType.SELF, "image" to PostType.IMAGE, "video" to PostType.VIDEO,
        "gif" to PostType.GIF, "gallery" to PostType.GALLERY, "link" to PostType.LINK,
    )
    private val POST_TYPE_COMMENT = Regex("post_type:\\s*(\\w+)")
    private val AFTER = Regex("(?:^|[?&\\s])after=([^&\\s]+)")
    private val BEFORE = Regex("(?:^|[?&\\s])before=([^&\\s]+)")
    private val COUNT = Regex("\\((\\d+)\\)")
    private val CURSOR = Regex("[?&]cursor=([^&#\\s]+)")
    private val POST_ID = Regex("/comments/([a-z0-9]+)")
    private val CSS_COLOR = Regex("(?:^|;|\\s)color:\\s*([^;]*)")
    private val CSS_BG = Regex("background(?:-color)?:\\s*([^;]*)")

    fun document(html: String, baseUrl: String): Document = Ksoup.parse(html, baseUrl)

    // ---------------------------------------------------------------- errors

    fun checkForErrors(doc: Document) {
        doc.getElementById("nsfw_landing")?.let { gate ->
            val title = gate.selectFirst("h1")?.text().orEmpty()
            throw RedlibPageException(
                listOf(title, "Turn on \"Show NSFW content\" in Settings to view it.").filter { it.isNotBlank() }.joinToString("\n"),
                RedlibPageException.Kind.NSFW_GATED,
            )
        }
        doc.getElementById("wall")?.let { wall ->
            val title = wall.selectFirst("h1")?.text().orEmpty()
            val msg = wall.selectFirst("p")?.text().orEmpty()
            throw RedlibPageException(
                listOf(title, msg).filter { it.isNotBlank() }.joinToString("\n"),
                RedlibPageException.Kind.QUARANTINED,
                wall.selectFirst("form")?.attr("action"),
            )
        }
        doc.getElementById("error")?.let { err ->
            val h1 = err.selectFirst("h1")?.text()
            if (!h1.isNullOrBlank()) throw RedlibPageException(h1, RedlibPageException.Kind.ERROR)
            val h2 = err.selectFirst("h2")?.text()
            throw RedlibPageException(h2 ?: "Something went wrong", RedlibPageException.Kind.INFO)
        }
        doc.getElementById("message")?.let { m ->
            if (doc.selectFirst("div.post") == null) {
                throw RedlibPageException(m.selectFirst("h1")?.text() ?: m.text(), RedlibPageException.Kind.INFO)
            }
        }
    }

    // ---------------------------------------------------------------- listings

    /** Subreddit / front page, user profile and search results all share this. */
    fun parseListing(html: String, baseUrl: String): ListingPage {
        val doc = document(html, baseUrl)
        checkForErrors(doc)
        val column = doc.getElementById("column_one") ?: doc.body()

        val items = mutableListOf<FeedItem>()
        for (el in column.select("div.post, div.comment")) {
            // Comments nested in another result (never expected) are skipped.
            if (el.parents().any { it.hasClass("post") || it.hasClass("comment") }) continue
            when {
                el.hasClass("post") -> parsePost(el, full = false)?.let { items += FeedItem.PostItem(it) }
                el.hasClass("comment") -> parseUserComment(el, baseUrl)?.let { items += FeedItem.CommentItem(it) }
            }
        }

        val nextHref = doc.selectFirst("a[accesskey=N]")?.attr("href").orEmpty()
        val prevHref = doc.selectFirst("a[accesskey=P]")?.attr("href").orEmpty()

        val sort = doc.selectFirst("#sort_options a.selected")?.text()?.lowercase()
            ?: doc.selectFirst("select#sort_options option[selected]")?.attr("value")
            ?: doc.selectFirst("select#sort_select option[selected]")?.attr("value")
        val timeframe = doc.selectFirst("select#timeframe option[selected]")?.attr("value")

        val notice = column.select("center, span.listing_warn").firstOrNull()?.text()?.takeIf { it.isNotBlank() }

        return ListingPage(
            items = items,
            after = AFTER.find(nextHref)?.groupValues?.get(1),
            before = BEFORE.find(prevHref)?.groupValues?.get(1),
            sort = sort?.takeIf { it.isNotBlank() },
            timeframe = timeframe?.takeIf { it.isNotBlank() },
            subreddit = parseSubredditInfo(doc),
            user = parseUserInfo(doc),
            subredditResults = parseSubredditResults(doc),
            notice = if (items.isEmpty()) notice else null,
        )
    }

    fun parsePost(el: Element, full: Boolean): Post? {
        val header = el.selectFirst("p.post_header") ?: return null
        val titleEl = el.selectFirst(".post_title") ?: return null

        val communityText = header.selectFirst("a.post_subreddit")?.text().orEmpty()
        val community = when {
            communityText.startsWith("u/") -> "u_" + communityText.removePrefix("u/")
            else -> communityText.removePrefix("r/")
        }
        val authorEl = header.selectFirst("a.post_author")
        val author = authorEl?.text()?.removePrefix("u/").orEmpty()
        val distinguished = authorEl?.classNames()?.firstOrNull { it != "post_author" && it.isNotBlank() }
        val created = header.selectFirst("span.created")

        val flairEl = titleEl.selectFirst("a.post_flair")
        val flair = flairEl?.let { f ->
            val style = f.attr("style")
            Flair(
                text = f.text(),
                textColor = CSS_COLOR.find(style)?.groupValues?.get(1)?.trim().orEmpty(),
                backgroundColor = CSS_BG.find(style)?.groupValues?.get(1)?.trim().orEmpty(),
            )
        }?.takeIf { it.text.isNotBlank() }

        val titleLink = titleEl.children().firstOrNull { it.normalName() == "a" && !it.hasClass("post_flair") }
        val title = if (titleLink != null) {
            titleLink.text()
        } else {
            titleEl.clone().apply { select("a.post_flair, small").remove() }.text()
        }

        val permalink = titleLink?.attr("href")
            ?: el.selectFirst("ul#post_links a")?.attr("href")
            ?: ""
        val id = el.id().ifBlank { POST_ID.find(permalink)?.groupValues?.get(1).orEmpty() }

        val scoreEl = el.selectFirst("div.post_score")
        val commentsEl = el.selectFirst("a.post_comments")

        // ---- media / type
        val declaredType = el.childNodes()
            .filterIsInstance<com.fleeksoft.ksoup.nodes.Comment>()
            .firstNotNullOfOrNull { POST_TYPE_COMMENT.find(it.getData())?.groupValues?.get(1) }
            ?.let { POST_TYPES[it] }

        val mediaContent = el.selectFirst("div.post_media_content")
        val imageAnchor = mediaContent?.selectFirst("a.post_media_image")
        val videoEl = mediaContent?.selectFirst("video")
        val thumbAnchor = el.selectFirst("a.post_thumbnail")
        val thumbLabel = thumbAnchor?.selectFirst("span")?.text()?.trim().orEmpty()
        val thumbnailUrl = thumbAnchor?.selectFirst("img")?.absAttr("src")
        val galleryEls = el.select("div.gallery figure")
        val postUrl = el.selectFirst("a#post_url")?.attr("href")

        val type: PostType = declaredType ?: when {
            imageAnchor != null -> PostType.IMAGE
            videoEl != null -> PostType.VIDEO
            galleryEls.isNotEmpty() -> PostType.GALLERY
            thumbAnchor != null -> POST_TYPES[thumbLabel.lowercase()] ?: PostType.LINK
            postUrl != null -> PostType.LINK
            else -> PostType.SELF
        }

        val imageUrl = imageAnchor?.let { a -> a.selectFirst("img")?.absAttr("src") ?: a.absAttr("href") }
        val video = videoEl?.let(::parseVideo)
        val gallery = galleryEls.mapNotNull { fig ->
            val src = fig.selectFirst("img")?.absAttr("src") ?: fig.selectFirst("a")?.absAttr("href") ?: return@mapNotNull null
            GalleryItem(
                url = src,
                caption = fig.selectFirst("figcaption p")?.text()?.takeIf { it.isNotBlank() },
                outboundUrl = fig.selectFirst("a.outbound_url")?.attr("href")?.takeIf { it.isNotBlank() },
            )
        }

        val linkUrl = when (type) {
            PostType.LINK -> postUrl ?: thumbAnchor?.attr("href")
            else -> null
        }?.takeIf { it.isNotBlank() }
        val domain = when {
            type != PostType.LINK -> null
            thumbAnchor != null && POST_TYPES[thumbLabel.lowercase()] == null -> thumbLabel
            else -> linkUrl?.let(::hostOf)
        }?.takeIf { it.isNotBlank() }

        // ---- body
        val bodyEl = el.selectFirst("div.post_body")?.clone()?.apply { select("div.post_poll").remove() }
        val body = HtmlContent.parse(bodyEl)
        val preview = bodyEl?.text()?.trim().orEmpty().let { if (it.length > 400) it.take(400) + "…" else it }

        val ratio = el.selectFirst("div.post_footer > p")?.text()?.substringBefore("%")?.trim()?.takeIf { it.isNotBlank() }

        return Post(
            id = id,
            title = title,
            community = community,
            author = author,
            authorDistinguished = distinguished,
            authorFlair = header.selectFirst("small.author_flair")?.text()?.takeIf { it.isNotBlank() },
            relativeTime = created?.text().orEmpty(),
            createdAt = created?.attr("title").orEmpty(),
            flair = flair,
            isNsfw = titleEl.selectFirst("small.nsfw") != null,
            isSpoiler = titleEl.selectFirst("small.spoiler") != null,
            isStickied = el.hasClass("stickied"),
            permalink = permalink,
            score = scoreEl?.ownText()?.trim().orEmpty(),
            scoreExact = scoreEl?.attr("title").orEmpty(),
            commentCount = commentsEl?.text()?.substringBefore(' ').orEmpty(),
            commentCountExact = commentsEl?.attr("title")?.substringBefore(' ').orEmpty(),
            type = type,
            imageUrl = imageUrl,
            video = video,
            thumbnailUrl = thumbnailUrl,
            linkUrl = linkUrl,
            domain = domain,
            gallery = gallery,
            body = body,
            bodyPreview = preview,
            upvoteRatio = ratio,
            poll = el.selectFirst("div.post_poll")?.let(::parsePoll),
        )
    }

    private fun parseVideo(v: Element): VideoMedia {
        val sources = v.select("source")
        val hls = sources.firstOrNull { it.attr("type").contains("mpegurl", ignoreCase = true) }?.absAttr("src")
        val mp4 = v.absAttr("src") ?: sources.firstOrNull { it.attr("type") == "video/mp4" }?.absAttr("src")
        return VideoMedia(
            mp4Url = mp4,
            hlsUrl = hls,
            posterUrl = v.absAttr("poster"),
            width = v.attr("width").toIntOrNull() ?: 0,
            height = v.attr("height").toIntOrNull() ?: 0,
        )
    }

    private fun parsePoll(el: Element): Poll {
        val summary = el.children().filter { it.normalName() == "span" }.joinToString(" ") { it.text() }
        val options = el.select("div.poll_option").map { opt ->
            val spans = opt.children().filter { it.normalName() == "span" }
            PollOption(text = spans.lastOrNull()?.text().orEmpty(), votes = spans.getOrNull(0)?.takeIf { spans.size > 1 }?.text()?.takeIf { it.isNotBlank() })
        }
        return Poll(summary, options)
    }

    /** Comments shown in a user profile (div.comment.user-comment) or in search results. */
    private fun parseUserComment(el: Element, baseUrl: String): UserComment? {
        val details = el.children().firstOrNull { it.normalName() == "details" } ?: return null
        val link = details.selectFirst("a.comment_link") ?: return null
        val href = link.attr("href")
        val bodyEl = details.selectFirst(".comment_body")
        val blocks = when {
            bodyEl == null -> emptyList()
            // Search results render the body escaped: the HTML arrives as text.
            bodyEl.children().isEmpty() && bodyEl.text().trimStart().startsWith("<") ->
                HtmlContent.parseFragment(bodyEl.text(), baseUrl)
            else -> {
                // `<p class="comment_body"><div class="md">…` – the HTML parser closes the <p>
                // before the <div>, so the real body ends up in the following siblings.
                val container = Element("div")
                container.appendChildren(bodyEl.childNodesCopy())
                bodyEl.nextElementSiblings()
                    .filterNot { it.normalName() == "p" && it.text().isBlank() && it.children().isEmpty() }
                    .forEach { container.appendChild(it.clone()) }
                HtmlContent.parse(container)
            }
        }
        val community = details.selectFirst("a.comment_subreddit")?.text()?.removePrefix("r/")
            ?: Regex("^/r/([^/]+)/").find(href)?.groupValues?.get(1).orEmpty()
        val linkTitle = link.attr("title").ifBlank { link.text() }.let { if (it == "COMMENT") "" else it }
        return UserComment(
            id = href.substringAfter('#', "").ifBlank { href.trimEnd('/').substringAfterLast('/') },
            linkTitle = linkTitle,
            permalink = href.substringBefore('#'),
            community = community,
            relativeTime = details.selectFirst(".created")?.text()?.trim().orEmpty(),
            score = el.selectFirst("p.comment_score")?.text()?.trim().orEmpty(),
            body = blocks,
        )
    }

    private fun parseSubredditInfo(doc: Document): SubredditInfo? {
        val panel = doc.getElementById("subreddit") ?: return null
        val meta = panel.getElementById("sub_meta") ?: return null
        val details = meta.select("#sub_details > div")
        val name = meta.getElementById("sub_name")?.text()?.removePrefix("r/").orEmpty()
        return SubredditInfo(
            name = name,
            title = meta.getElementById("sub_title")?.text().orEmpty(),
            iconUrl = meta.getElementById("sub_icon")?.absAttr("src"),
            description = meta.getElementById("sub_description")?.text().orEmpty(),
            members = details.getOrNull(0)?.text().orEmpty(),
            membersExact = details.getOrNull(0)?.attr("title").orEmpty(),
            active = details.getOrNull(1)?.text().orEmpty(),
            activeExact = details.getOrNull(1)?.attr("title").orEmpty(),
            sidebar = HtmlContent.parse(doc.getElementById("sidebar_contents")),
            hasWiki = panel.selectFirst("#top a") != null,
        )
    }

    private fun parseUserInfo(doc: Document): UserInfo? {
        val panel = doc.selectFirst("div#user") ?: return null
        val details = panel.select("#user_details > div")
        return UserInfo(
            name = panel.getElementById("user_name")?.text()?.removePrefix("u/").orEmpty(),
            title = panel.getElementById("user_title")?.text().orEmpty(),
            iconUrl = panel.getElementById("user_icon")?.absAttr("src"),
            description = panel.getElementById("user_description")?.text().orEmpty(),
            karma = details.getOrNull(0)?.text().orEmpty(),
            created = details.getOrNull(1)?.text().orEmpty(),
        )
    }

    private fun parseSubredditResults(doc: Document): List<SubredditResult> =
        doc.select("#search_subreddits a.search_subreddit").filter { it.id() != "more_subreddits" }.map { a ->
            SubredditResult(
                name = a.selectFirst(".search_subreddit_name")?.text()?.removePrefix("r/").orEmpty(),
                path = a.attr("href"),
                iconUrl = a.selectFirst(".search_subreddit_left img")?.absAttr("src"),
                members = a.selectFirst(".search_subreddit_members")?.text()?.removeSuffix(" Members").orEmpty(),
                description = a.selectFirst(".search_subreddit_description")?.text().orEmpty(),
            )
        }.filter { it.name.isNotBlank() }.distinctBy { it.name.lowercase() }

    // ---------------------------------------------------------------- post + comments

    fun parsePostPage(html: String, baseUrl: String): PostPage {
        val doc = document(html, baseUrl)
        checkForErrors(doc)
        val column = doc.getElementById("column_one") ?: throw RedlibPageException("Unexpected page layout", RedlibPageException.Kind.ERROR)
        val postEl = column.children().firstOrNull { it.hasClass("post") }
            ?: throw RedlibPageException("Post not found", RedlibPageException.Kind.ERROR)
        var post = parsePost(postEl, full = true) ?: throw RedlibPageException("Couldn't read post", RedlibPageException.Kind.ERROR)
        val countText = doc.getElementById("comment_count")?.ownText()?.trim().orEmpty()
        if (countText.isNotBlank()) post = post.copy(commentCount = countText.substringBefore(' '))

        return PostPage(
            post = post,
            comments = parseComments(column),
            commentSort = doc.selectFirst("#commentSortSelect option[selected]")?.attr("value") ?: "confidence",
            isSingleThread = doc.selectFirst("p.thread_nav") != null,
            hasParentContext = doc.select("p.thread_nav a").any { it.attr("href").contains("context=") },
        )
    }

    /** Parses only the comment threads of a post page (used when loading more top-level comments). */
    fun parseCommentsPage(html: String, baseUrl: String): List<CommentNode> {
        val doc = document(html, baseUrl)
        checkForErrors(doc)
        return parseComments(doc.getElementById("column_one") ?: return emptyList())
    }

    private fun parseComments(column: Element): List<CommentNode> {
        val out = mutableListOf<CommentNode>()
        for (thread in column.children().filter { it.hasClass("thread") }) {
            for (child in thread.children()) {
                parseCommentNode(child, depth = 0, parentKey = "root${out.size}")?.let { out += it }
            }
        }
        return out
    }

    private fun parseCommentNode(el: Element, depth: Int, parentKey: String): CommentNode? = when {
        el.normalName() == "div" && el.hasClass("comment") -> parseComment(el, depth, parentKey)
        el.normalName() == "a" && el.hasClass("deeper_replies") -> {
            val href = el.attr("href")
            val cursor = CURSOR.find(href)?.groupValues?.get(1)
            MoreComments(
                threadPath = if (cursor == null) href else null,
                cursor = cursor,
                count = COUNT.find(el.text())?.groupValues?.get(1)?.toIntOrNull() ?: 0,
                depth = depth,
                key = "more_${parentKey}_${cursor ?: href}",
            )
        }
        else -> null
    }

    private fun parseComment(el: Element, depth: Int, parentKey: String): Comment? {
        val details = el.children().firstOrNull { it.normalName() == "details" } ?: return null
        val summary = details.children().firstOrNull { it.normalName() == "summary" }
        val authorEl = summary?.selectFirst(".comment_author")
        val authorText = authorEl?.text()?.removePrefix("u/").orEmpty()
        val bodyEl = details.children().firstOrNull { it.hasClass("comment_body") || it.hasClass("comment_body_filtered") }
        val scoreEl = el.children().firstOrNull { it.hasClass("comment_left") }?.selectFirst("p.comment_score")
        val created = summary?.selectFirst(".created")
        val repliesEl = details.children().firstOrNull { it.normalName() == "blockquote" && it.hasClass("replies") }
        // Deleted comments can come without an id; keys must stay unique for the UI list.
        val id = el.id().ifBlank { "anon_${parentKey}_${el.elementSiblingIndex()}_${el.text().hashCode()}" }
        val replies = repliesEl?.children()?.mapNotNull { parseCommentNode(it, depth + 1, id) }.orEmpty()
        val classes = authorEl?.classNames().orEmpty()

        return Comment(
            id = id,
            author = authorText,
            isDeletedAuthor = authorEl?.normalName() == "span",
            distinguished = classes.firstOrNull { it == "moderator" || it == "admin" },
            isOp = "op" in classes,
            authorFlair = summary?.selectFirst(".author_flair")?.text()?.takeIf { it.isNotBlank() },
            relativeTime = created?.text()?.trim().orEmpty(),
            createdAt = created?.attr("title").orEmpty(),
            edited = summary?.selectFirst(".edited")?.text()?.takeIf { it.isNotBlank() },
            score = scoreEl?.text()?.trim().orEmpty(),
            scoreExact = scoreEl?.attr("title").orEmpty(),
            body = if (bodyEl?.hasClass("comment_body_filtered") == true) emptyList() else HtmlContent.parse(bodyEl),
            isFiltered = bodyEl?.hasClass("comment_body_filtered") == true,
            collapsedByDefault = !details.hasAttr("open"),
            highlighted = bodyEl?.hasClass("highlighted") == true,
            depth = depth,
            replies = replies,
        )
    }

    // ---------------------------------------------------------------- misc

    /** Parses /info.json without a JSON library (keeps this file platform-independent). */
    fun parseInstanceInfo(json: String): InstanceInfo? {
        fun field(name: String) = Regex("\"$name\"\\s*:\\s*\"([^\"]*)\"").find(json)?.groupValues?.get(1)
        val version = field("crate_version") ?: return null
        return InstanceInfo(field("package_name") ?: "redlib", version, field("git_commit").orEmpty())
    }

    private fun hostOf(url: String): String? =
        Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://([^/:?#]+)").find(url)?.groupValues?.get(1)?.removePrefix("www.")
}
