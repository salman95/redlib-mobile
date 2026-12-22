package app.redlib.mobile.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UrlsTest {

    @Test
    fun encodeAndDecode() {
        assertEquals("a%20b%26c%2Bd%2F%C3%BC", percentEncode("a b&c+d/ü"))
        assertEquals("a b&c+d/ü", percentDecode("a%20b%26c%2Bd%2F%C3%BC"))
        assertEquals("a b", percentDecode("a+b"))
        assertEquals("a+b", percentDecode("a+b", plusAsSpace = false))
        assertEquals("50%off%", percentDecode("50%off%"))
        assertEquals("A", percentDecode("%41"))
        assertEquals("😀", percentDecode(percentEncode("😀")))
    }

    @Test
    fun escapesOnlyWhatIsUnsafe() {
        assertEquals("/r/a+b/hot?x=%20y&z=%2F", escapeUnsafe("/r/a+b/hot?x= y&z=%2F"))
        assertEquals("/comments/1/f%C3%BCr/", escapeUnsafe("/comments/1/für/"))
    }

    @Test
    fun query() {
        assertEquals("http://h/p?t=day&after=t3_1", withQuery("http://h/p", mapOf("t" to "day", "x" to null, "after" to "t3_1")))
        assertEquals("http://h/p?context=3&sort=top", withQuery("http://h/p?sort=new&context=3", mapOf("sort" to "top")))
        assertEquals("http://h/p?q=a%20b%22c%22#c1", withQuery("http://h/p#c1", mapOf("q" to "a b\"c\"")))
        assertEquals("http://h/p?a=1", withQuery("http://h/p?a=1", mapOf("b" to "")))
    }

    @Test
    fun parse() {
        val url = SimpleUrl.parse("http://192.168.1.20:8080/r/x?a=1#f")!!
        assertEquals("http://192.168.1.20:8080", url.origin)
        assertEquals("/r/x?a=1", url.pathAndQuery)
        assertEquals("https://redlib.example.com", SimpleUrl.parse("https://redlib.example.com/")!!.origin)
        assertEquals(443, SimpleUrl.parse("https://redlib.example.com")!!.port)
        assertEquals("[fe80::1]", SimpleUrl.parse("http://[fe80::1]:81/")!!.host)
        assertEquals(81, SimpleUrl.parse("http://[fe80::1]:81/")!!.port)
        assertNull(SimpleUrl.parse("http://"))
        assertNull(SimpleUrl.parse("http://host:notaport/"))
        assertNull(SimpleUrl.parse("/just/a/path"))
    }

    @Test
    fun relativeTimes() {
        val minute = 60_000L
        val day = 24 * 60 * minute
        assertEquals("just now", relativeTime(0, 30_000))
        assertEquals("5 min ago", relativeTime(0, 5 * minute))
        assertEquals("1 hour ago", relativeTime(0, 61 * minute))
        assertEquals("3 days ago", relativeTime(0, 3 * day))
        assertEquals("2 weeks ago", relativeTime(0, 15 * day))
        assertEquals("1 year ago", relativeTime(0, 400 * day))
    }

    @Test
    fun lru() {
        val map = LruMap<String, Int>(2)
        map.put("a", 1)
        map.put("b", 2)
        map["a"]
        map.put("c", 3)
        assertNull(map["b"])
        assertEquals(1, map["a"])
    }
}
