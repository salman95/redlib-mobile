package app.redlib.mobile.data.parser

import app.redlib.mobile.data.model.Comment
import app.redlib.mobile.data.model.FeedItem
import app.redlib.mobile.data.model.MoreComments
import app.redlib.mobile.data.model.PostType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class RedlibParserTest {

    private val base = "http://192.168.1.20:8080"

    private fun fixture(name: String): String =
        requireNotNull(javaClass.classLoader!!.getResource("fixtures/$name")) { "missing $name" }.readText()

    private fun posts(page: app.redlib.mobile.data.model.ListingPage) =
        page.items.filterIsInstance<FeedItem.PostItem>().map { it.post }

    @Test
    fun subredditListing() {
        val page = RedlibParser.parseListing(fixture("subreddit.html"), base)
        val posts = posts(page)
        assertEquals(5, posts.size)
        assertEquals("t3_1lnk01", page.after)
        assertEquals("hot", page.sort)

        val sticky = posts[0]
        assertEquals("1abcde", sticky.id)
        assertEquals("Weekly Questions Thread", sticky.title)
        assertEquals("Android", sticky.community)
        assertEquals("AutoModerator", sticky.author)
        assertEquals("moderator", sticky.authorDistinguished)
        assertTrue(sticky.isStickied)
        assertEquals("Weekly", sticky.flair?.text)
        assertEquals("white", sticky.flair?.textColor)
        assertEquals("#0079d3", sticky.flair?.backgroundColor)
        assertEquals("152", sticky.score)
        assertEquals("1.2k", sticky.commentCount)
        assertEquals("1204", sticky.commentCountExact)
        assertEquals(PostType.SELF, sticky.type)
        assertEquals("Ask your questions here.", sticky.bodyPreview)
        assertEquals("/r/Android/comments/1abcde/weekly_questions_thread/", sticky.permalink)

        val image = posts[1]
        assertEquals(PostType.IMAGE, image.type)
        assertEquals("$base/img/abc123.jpg", image.imageUrl)
        assertEquals("5.3k", image.score)
        assertEquals("1", image.commentCount)
        assertNull(image.authorDistinguished)

        val video = posts[2]
        assertEquals(PostType.VIDEO, video.type)
        assertEquals("$base/hls/vid123/HLSPlaylist.m3u8", video.video?.hlsUrl)
        assertEquals("$base/vid/vid123/DASH_720.mp4", video.video?.mp4Url)
        assertEquals("$base/preview/pre/poster1.jpg?width=1280", video.video?.posterUrl)
        assertEquals(1280, video.video?.width)
        assertTrue(video.isNsfw)
        assertTrue(video.isSpoiler)
        assertEquals("Hands on", video.title)

        val gallery = posts[3]
        assertEquals(PostType.GALLERY, gallery.type)
        assertEquals("u_photog", gallery.community)
        assertEquals("u/photog", gallery.communityLabel)
        assertEquals("$base/thumb/b/thumb1.jpg", gallery.thumbnailUrl)

        val link = posts[4]
        assertEquals(PostType.LINK, link.type)
        assertEquals("https://www.theverge.com/android-17", link.linkUrl)
        assertEquals("theverge.com", link.domain)
        assertNull(link.thumbnailUrl)

        val sub = assertNotNotNull(page.subreddit)
        assertEquals("Android", sub.name)
        assertEquals("Android News & Discussion", sub.title)
        assertEquals("4.3m", sub.members)
        assertEquals("12.3k", sub.active)
        assertEquals("$base/style/5x/icon.png", sub.iconUrl)
        assertTrue(sub.hasWiki)
        assertTrue(sub.sidebar.any { it is ListBlock })
    }

    @Test
    fun postPageWithComments() {
        val page = RedlibParser.parsePostPage(fixture("post.html"), base)
        val post = page.post
        assertEquals("Which phone should I buy?", post.title)
        assertEquals("1abcde", post.id)
        assertEquals("Question", post.flair?.text)
        assertEquals("Pixel 9", post.authorFlair)
        assertEquals(PostType.SELF, post.type)
        assertEquals("97", post.upvoteRatio)
        assertEquals("42", post.commentCount)
        assertEquals("1.5k", post.score)
        assertEquals("top", page.commentSort)
        assertFalse(page.isSingleThread)

        // Body blocks
        val body = post.body
        val first = body.first() as TextBlock
        assertTrue(first.text.text.startsWith("I need a phone with a great camera"))
        assertTrue(first.text.text.contains("\nThoughts?"))
        assertTrue(first.text.spans.any { it.kind == SpanKind.ITALIC })
        val link = first.text.spans.first { it.kind == SpanKind.LINK }
        assertEquals("/r/GooglePixel", link.href)
        assertTrue(body.any { it is QuoteBlock })
        val list = body.filterIsInstance<ListBlock>().single()
        assertEquals(2, list.items.size)
        assertEquals("adb devices\n  list", body.filterIsInstance<CodeBlock>().single().code)
        val spoilerPara = body.filterIsInstance<TextBlock>().first { it.text.spans.any { s -> s.kind == SpanKind.SPOILER } }
        assertEquals(1, spoilerPara.text.images.size)
        assertEquals("$base/static/marketplace-assets/emotes/shrug.gif", spoilerPara.text.images[0].url)
        val table = body.filterIsInstance<TableBlock>().single()
        assertEquals("Phone", table.header!![0].text)
        assertEquals("$799", table.rows[0][1].text)
        val image = body.filterIsInstance<ImageBlock>().single()
        assertEquals("$base/preview/pre/inline1.png", image.url)

        // Comments
        assertEquals(3, page.comments.size)
        val c1 = page.comments[0] as Comment
        assertEquals("c1", c1.id)
        assertEquals("asker", c1.author)
        assertTrue(c1.isOp)
        assertEquals("250", c1.score)
        assertEquals("edited 20h ago", c1.edited)
        assertEquals(0, c1.depth)
        assertEquals("Top level reply", (c1.body.single() as TextBlock).text.text)
        assertEquals(2, c1.replies.size)
        assertEquals(2, c1.descendantCount())

        val c2 = c1.replies[0] as Comment
        assertEquals(1, c2.depth)
        assertEquals("moderator", c2.distinguished)
        assertEquals("Mod", c2.authorFlair)
        val more = c2.replies.single() as MoreComments
        assertEquals(7, more.count)
        assertEquals("/r/Android/comments/1abcde/which_phone_should_i_buy/c2", more.threadPath)
        assertNull(more.cursor)

        val c3 = c1.replies[1] as Comment
        assertTrue(c3.isDeletedAuthor)
        assertTrue(c3.collapsedByDefault)
        assertEquals("-3", c3.score)

        val c4 = page.comments[1] as Comment
        assertTrue(c4.isFiltered)

        val cursor = page.comments[2] as MoreComments
        assertEquals("YzI%3D", cursor.cursor)
        assertEquals(90, cursor.count)
        assertNull(cursor.threadPath)
    }

    @Test
    fun galleryPostWithPoll() {
        val page = RedlibParser.parsePostPage(fixture("post_gallery.html"), base)
        val post = page.post
        assertEquals(PostType.GALLERY, post.type)
        assertEquals("Mountains [OC]", post.title)
        assertTrue(post.isNsfw)
        assertEquals("1gal99", post.id)
        assertEquals(2, post.gallery.size)
        assertEquals("First peak", post.gallery[0].caption)
        assertEquals("https://example.com/print", post.gallery[0].outboundUrl)
        assertNull(post.gallery[1].caption)
        val poll = assertNotNotNull(post.poll)
        assertEquals(2, poll.options.size)
        assertEquals("Yes", poll.options[0].text)
        assertEquals("80", poll.options[0].votes)
        assertTrue(post.body.isEmpty())
        assertTrue(page.comments.isEmpty())
    }

    @Test
    fun userProfile() {
        val page = RedlibParser.parseListing(fixture("user.html"), base)
        assertEquals(2, page.items.size)
        assertEquals("new", page.sort)
        assertEquals("t1_kcom1", page.after)
        val post = (page.items[0] as FeedItem.PostItem).post
        assertEquals("admin", post.authorDistinguished)
        val comment = (page.items[1] as FeedItem.CommentItem).comment
        assertEquals("A photo", comment.linkTitle)
        assertEquals("pics", comment.community)
        assertEquals("2d ago", comment.relativeTime)
        assertEquals("45", comment.score)
        assertEquals("/r/pics/comments/1xyz/a_photo/kcom1/", comment.permalink)
        assertEquals("kcom1", comment.id)
        val text = comment.body.filterIsInstance<TextBlock>().joinToString { it.text.text }
        assertEquals("Nice shot!", text)
        val user = assertNotNotNull(page.user)
        assertEquals("spez", user.name)
        assertEquals("123,456", user.karma)
        assertEquals("$base/style/avatar.png", user.iconUrl)
    }

    @Test
    fun searchResults() {
        val page = RedlibParser.parseListing(fixture("search.html"), base)
        assertEquals("t3_abc9", page.after)
        assertEquals("relevance", page.sort)
        assertEquals("all", page.timeframe)
        assertEquals(1, page.subredditResults.size)
        val sr = page.subredditResults[0]
        assertEquals("rust", sr.name)
        assertEquals("300k", sr.members)
        assertEquals("$base/style/rust.png", sr.iconUrl)
        val comment = (page.items.single() as FeedItem.CommentItem).comment
        assertEquals("", comment.linkTitle)
        assertEquals("rust", comment.community)
        val para = comment.body.single() as TextBlock
        assertEquals("Use Rc", para.text.text)
        assertTrue(para.text.spans.any { it.kind == SpanKind.CODE })
    }

    @Test
    fun gatesAndErrors() {
        try {
            RedlibParser.parseListing(fixture("nsfw.html"), base); fail()
        } catch (e: RedlibPageException) {
            assertEquals(RedlibPageException.Kind.NSFW_GATED, e.kind)
            assertTrue(e.message!!.contains("NSFW"))
        }
        try {
            RedlibParser.parseListing(fixture("error.html"), base); fail()
        } catch (e: RedlibPageException) {
            assertEquals(RedlibPageException.Kind.ERROR, e.kind)
            assertEquals("Subreddit doesn't exist", e.message)
        }
    }

    @Test
    fun instanceInfo() {
        val info = RedlibParser.parseInstanceInfo("""{"package_name":"redlib","crate_version":"0.36.0","git_commit":"29f1835","deploy_date":"x"}""")
        assertEquals("0.36.0", info?.version)
        assertEquals("29f1835", info?.gitCommit)
        assertNull(RedlibParser.parseInstanceInfo("<html>"))
    }

    @Test
    fun richTextWhitespaceAndSpans() {
        val blocks = HtmlContent.parseFragment("<p>  Hello   <strong>bold\n text</strong> <a href=\"https://x.y\">link</a>  </p><hr><h2>Title</h2>", base)
        val p = blocks[0] as TextBlock
        assertEquals("Hello bold text link", p.text.text)
        val bold = p.text.spans.first { it.kind == SpanKind.BOLD }
        assertEquals("bold text", p.text.text.substring(bold.start, bold.end))
        val link = p.text.spans.first { it.kind == SpanKind.LINK }
        assertEquals("link", p.text.text.substring(link.start, link.end))
        assertEquals(RuleBlock, blocks[1])
        assertEquals(2, (blocks[2] as TextBlock).headingLevel)
    }

    private fun <T> assertNotNotNull(value: T?): T {
        assertNotNull(value)
        return value!!
    }
}
