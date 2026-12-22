package app.redlib.mobile.util

import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.Test

class LinkResolverTest {
    private val base = "http://192.168.1.20:8080"
    private fun r(href: String) = LinkResolver.resolve(href, base)

    @Test
    fun relativePaths() {
        assertEquals(LinkTarget.Subreddit("rust"), r("/r/rust"))
        assertEquals(LinkTarget.Subreddit("rust"), r("/r/rust/top"))
        assertEquals(LinkTarget.Post("/r/rust/comments/abc12/title/"), r("/r/rust/comments/abc12/title/"))
        assertEquals(LinkTarget.Post("/r/rust/comments/abc12/title/c1/?context=3"), r("/r/rust/comments/abc12/title/c1/?context=3#c1"))
        assertEquals(LinkTarget.User("spez"), r("/u/spez"))
        assertEquals(LinkTarget.User("spez"), r("/user/spez/comments"))
        assertEquals(LinkTarget.User("spez"), r("/r/u_spez"))
        assertEquals(LinkTarget.Search("flair_name:\"Question\"", "Android"), r("/r/Android/search?q=flair_name%3A%22Question%22&restrict_sr=on"))
        assertEquals(LinkTarget.Redirect("/r/pics/s/AbCdEf"), r("/r/pics/s/AbCdEf"))
        assertEquals(LinkTarget.Image("$base/img/x1.jpg"), r("/img/x1.jpg"))
        assertEquals(LinkTarget.InstancePage("$base/r/Android/wiki/index"), r("/r/Android/wiki/index"))
        assertEquals(LinkTarget.Subreddit("rust"), r("r/rust"))
        assertNull(r("#popup"))
    }

    @Test
    fun absoluteLinks() {
        assertEquals(LinkTarget.Post("/r/rust/comments/abc12/t/"), r("https://www.reddit.com/r/rust/comments/abc12/t/"))
        assertEquals(LinkTarget.Subreddit("pics"), r("https://old.reddit.com/r/pics/"))
        assertEquals(LinkTarget.Post("/comments/abc12"), r("https://redd.it/abc12"))
        assertEquals(LinkTarget.Image("$base/img/zz.png"), r("https://i.redd.it/zz.png"))
        assertEquals(LinkTarget.Image("$base/preview/pre/a.jpg?width=640&s=1"), r("https://preview.redd.it/a.jpg?width=640&s=1"))
        assertEquals(LinkTarget.User("bob"), r("http://192.168.1.20:8080/u/bob"))
        assertEquals(LinkTarget.External("https://example.com/a"), r("https://example.com/a"))
        assertEquals(LinkTarget.External("http://192.168.1.20:9000/x"), r("http://192.168.1.20:9000/x"))
        assertEquals(LinkTarget.External("mailto:a@b.c"), r("mailto:a@b.c"))
    }

    @Test
    fun appScheme() {
        assertEquals("/r/android/comments/abc12/", LinkResolver.unwrapAppScheme("redlib://r/android/comments/abc12/"))
        assertEquals("https://redd.it/abc12?a=1+2", LinkResolver.unwrapAppScheme("redlib://open?url=https%3A%2F%2Fredd.it%2Fabc12%3Fa%3D1+2"))
        assertEquals("https://www.reddit.com/r/pics", LinkResolver.unwrapAppScheme("https://www.reddit.com/r/pics"))
    }

    @Test
    fun oddLinks() {
        assertEquals(LinkTarget.Post("/r/de/comments/abc12/für/"), r("https://www.reddit.com/r/de/comments/abc12/für/#x"))
        assertEquals(LinkTarget.External("https://exa mple.com/a"), r("https://exa mple.com/a"))
        assertEquals(LinkTarget.External("ftp://example.com/a"), r("ftp://example.com/a"))
        assertEquals(LinkTarget.Subreddit("pics"), r("//www.reddit.com/r/pics"))
        assertEquals(LinkTarget.Subreddit("popular"), r("https://www.reddit.com"))
    }
}
