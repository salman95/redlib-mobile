package app.redlib.mobile.util

private const val HEX = "0123456789ABCDEF"
private const val UNRESERVED = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_.~"

/** Percent-encodes everything except RFC 3986 unreserved characters (a space becomes %20). */
fun percentEncode(value: String): String = buildString {
    for (byte in value.encodeToByteArray()) {
        val c = (byte.toInt() and 0xFF)
        if (c < 0x80 && c.toChar() in UNRESERVED) append(c.toChar()) else appendEscaped(c)
    }
}

/** Decodes %XX sequences; malformed ones are left as they are. */
fun percentDecode(value: String, plusAsSpace: Boolean = true): String {
    if ('%' !in value && '+' !in value) return value
    val source = value.encodeToByteArray()
    val out = ByteArray(source.size)
    var length = 0
    var i = 0
    while (i < source.size) {
        val c = source[i].toInt().toChar()
        val high = if (c == '%' && i + 2 < source.size) hexDigit(source[i + 1]) else -1
        val low = if (high >= 0) hexDigit(source[i + 2]) else -1
        when {
            low >= 0 -> {
                out[length++] = (high * 16 + low).toByte()
                i += 3
            }
            c == '+' && plusAsSpace -> {
                out[length++] = ' '.code.toByte()
                i++
            }
            else -> {
                out[length++] = source[i]
                i++
            }
        }
    }
    return out.decodeToString(0, length)
}

/**
 * Escapes characters that may not appear raw in a URL (spaces, quotes, non-ASCII…) and leaves
 * everything else alone, including existing %XX escapes. For hrefs copied out of a page.
 */
fun escapeUnsafe(url: String): String = buildString {
    for (byte in url.encodeToByteArray()) {
        val c = byte.toInt() and 0xFF
        if (c <= 0x20 || c >= 0x7F || c.toChar() in "\"<>\\^`{|}") appendEscaped(c) else append(c.toChar())
    }
}

/** Sets query parameters on [url], replacing existing ones. Null or empty values are skipped. */
fun withQuery(url: String, params: Map<String, String?>): String {
    val set = params.filterValues { !it.isNullOrEmpty() }
    if (set.isEmpty()) return url
    val fragment = url.substringAfter('#', "")
    val beforeFragment = url.substringBefore('#')
    val kept = beforeFragment.substringAfter('?', "").split('&')
        .filter { it.isNotEmpty() && percentDecode(it.substringBefore('=')) !in set }
    val added = set.map { (key, value) -> percentEncode(key) + "=" + percentEncode(value.orEmpty()) }
    val query = (kept + added).joinToString("&")
    return beforeFragment.substringBefore('?') + "?" + query + if (fragment.isEmpty()) "" else "#$fragment"
}

private fun StringBuilder.appendEscaped(c: Int) {
    append('%').append(HEX[c shr 4]).append(HEX[c and 0xF])
}

private fun hexDigit(b: Byte): Int = when (val c = b.toInt().toChar()) {
    in '0'..'9' -> c - '0'
    in 'a'..'f' -> c - 'a' + 10
    in 'A'..'F' -> c - 'A' + 10
    else -> -1
}

/** The parts of an absolute URL, kept exactly as written (nothing is decoded). */
data class SimpleUrl(
    val scheme: String,
    val host: String,
    /** The explicit port, or the scheme's default. */
    val port: Int,
    val hasExplicitPort: Boolean,
    val rawPath: String,
    val rawQuery: String?,
) {
    /** scheme://host[:port], without a trailing slash. */
    val origin: String get() = "$scheme://$host" + if (hasExplicitPort) ":$port" else ""
    val pathAndQuery: String get() = rawPath.ifEmpty { "/" } + (rawQuery?.let { "?$it" } ?: "")

    fun sameServerAs(other: SimpleUrl): Boolean = host.equals(other.host, ignoreCase = true) && port == other.port

    companion object {
        private val PATTERN = Regex("^([A-Za-z][A-Za-z0-9+.-]*)://([^/?#]*)([^?#]*)(?:\\?([^#]*))?(?:#.*)?$")

        fun parse(url: String): SimpleUrl? {
            val match = PATTERN.find(url.trim()) ?: return null
            val scheme = match.groupValues[1].lowercase()
            val hostPort = match.groupValues[2].substringAfterLast('@')
            // IPv6 literals keep their brackets: [fe80::1]:8080
            val hostEnd = if (hostPort.startsWith("[")) hostPort.indexOf(']') + 1 else hostPort.indexOf(':').let { if (it < 0) hostPort.length else it }
            val host = hostPort.substring(0, hostEnd)
            if (host.isEmpty() || host.any { it.isWhitespace() }) return null
            val portText = hostPort.substring(hostEnd).removePrefix(":")
            val explicit = if (portText.isEmpty()) null else portText.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
            return SimpleUrl(
                scheme = scheme,
                host = host,
                port = explicit ?: if (scheme == "https") 443 else 80,
                hasExplicitPort = explicit != null,
                rawPath = match.groupValues[3],
                rawQuery = match.groups[4]?.value,
            )
        }
    }
}
