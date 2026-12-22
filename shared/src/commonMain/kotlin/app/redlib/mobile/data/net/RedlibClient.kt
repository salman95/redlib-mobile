package app.redlib.mobile.data.net

import app.redlib.mobile.data.model.InstanceInfo
import app.redlib.mobile.data.parser.RedlibParser
import app.redlib.mobile.data.prefs.SettingsStore
import app.redlib.mobile.platform.createPlatformHttpClient
import app.redlib.mobile.util.SimpleUrl
import app.redlib.mobile.util.escapeUnsafe
import app.redlib.mobile.util.withQuery
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.api.SendingRequest
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.client.plugins.cookies.CookiesStorage
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.client.statement.request
import io.ktor.http.Cookie
import io.ktor.http.CookieEncoding
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.io.encoding.Base64
import kotlin.time.Clock

/** A problem with a readable message, e.g. an invalid address. */
open class RedlibException(message: String) : Exception(message)

class HttpStatusException(val code: Int, message: String) : RedlibException(message)

/** [finalPathAndQuery] is where the request ended up after any redirects. */
data class FetchResult(val html: String, val finalPathAndQuery: String, val code: Int)

class DownloadedFile(val bytes: ByteArray, val mimeType: String)

/**
 * Talks to the configured Redlib instance.
 *  - Redlib preferences are sent as cookies (see AppSettings.redlibCookies).
 *  - Optional HTTP basic auth for instances behind a reverse proxy.
 *  - The same client loads images; video players ask [authorizationFor] instead.
 * Cookies and credentials are only ever sent to the instance, also when it redirects elsewhere.
 */
class RedlibClient(private val settings: SettingsStore, private val userAgent: String) {

    val http: HttpClient = createPlatformHttpClient {
        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 30_000
        }
        install(HttpCookies) { storage = InstanceCookies() }
        install(
            createClientPlugin("InstanceHeaders") {
                // Runs for every hop of a redirect, unlike onRequest.
                on(SendingRequest) { request, _ ->
                    request.headers[HttpHeaders.UserAgent] = userAgent
                    if (request.headers[HttpHeaders.Authorization] == null) {
                        authorizationFor(request.url.buildString())?.let { request.headers[HttpHeaders.Authorization] = it }
                    }
                }
            },
        )
    }

    private fun base(): SimpleUrl =
        parseBase(settings.current.instanceUrl) ?: throw RedlibException("No valid Redlib instance URL is configured")

    private fun parseBase(url: String): SimpleUrl? =
        SimpleUrl.parse(SettingsStore.normalizeInstanceUrl(url))?.takeIf { it.scheme == "http" || it.scheme == "https" }

    /** The instance address without a trailing slash, e.g. http://192.168.1.20:8080 */
    val baseUrlString: String get() = base().origin

    /** Builds an absolute URL on the instance from a path that may already contain a query string. */
    fun url(pathAndQuery: String, params: Map<String, String?> = emptyMap()): String {
        val path = if (pathAndQuery.startsWith("/")) pathAndQuery else "/$pathAndQuery"
        return withQuery(baseUrlString + escapeUnsafe(path), params)
    }

    suspend fun get(url: String): FetchResult = http.get(url).toResult()

    suspend fun post(url: String): FetchResult = http.post(url).toResult()

    suspend fun download(url: String): DownloadedFile {
        val response = http.get(url)
        if (!response.status.isSuccess()) throw HttpStatusException(response.status.value, "HTTP ${response.status.value}")
        val type = response.contentType()?.let { "${it.contentType}/${it.contentSubtype}" } ?: "image/jpeg"
        return DownloadedFile(response.readRawBytes(), type)
    }

    /** Checks an instance before it is saved, with the credentials typed on the setup screen. */
    suspend fun probe(baseUrl: String, user: String, password: String): InstanceInfo {
        val base = parseBase(baseUrl) ?: throw RedlibException("That doesn't look like a valid URL")
        val result = http.get(base.origin + "/info.json") {
            if (user.isNotEmpty()) header(HttpHeaders.Authorization, basicAuth(user, password))
        }.toResult()
        return RedlibParser.parseInstanceInfo(result.html)
            ?: if (result.html.contains("redlib", ignoreCase = true)) InstanceInfo("redlib", "unknown", "")
            else throw RedlibException("The server answered, but it doesn't look like Redlib")
    }

    private suspend fun HttpResponse.toResult(): FetchResult {
        val code = status.value
        if (code == 401 || code == 407) {
            throw HttpStatusException(code, "The server asked for a login. Check the username and password in Settings.")
        }
        val finalUrl = request.url
        val body = bodyAsText()
        // Redlib renders its own error pages with 4xx/5xx codes; let the parser read those.
        if (!status.isSuccess() && !body.contains("<html", ignoreCase = true)) {
            throw HttpStatusException(code, "HTTP $code from ${finalUrl.host}")
        }
        val query = finalUrl.encodedQuery
        return FetchResult(body, finalUrl.encodedPath + if (query.isEmpty()) "" else "?$query", code)
    }

    private fun isInstance(url: String): Boolean {
        val base = parseBase(settings.current.instanceUrl) ?: return false
        return SimpleUrl.parse(url)?.sameServerAs(base) == true
    }

    /** The Authorization header for [url], or null when it isn't on the instance or no login is set. */
    fun authorizationFor(url: String): String? {
        val s = settings.current
        return if (s.authUser.isNotEmpty() && isInstance(url)) basicAuth(s.authUser, s.authPassword) else null
    }

    private fun basicAuth(user: String, password: String): String =
        "Basic " + Base64.encode("$user:$password".encodeToByteArray())

    /** Merges cookies the server set (e.g. quarantine opt-ins) with the preference cookies. */
    private inner class InstanceCookies : CookiesStorage {
        private inner class Stored(val cookie: Cookie, val expiresAt: Long?)

        private val fromServer = MutableStateFlow<Map<String, Stored>>(emptyMap())

        override suspend fun get(requestUrl: Url): List<Cookie> {
            if (!isInstance(requestUrl.toString())) return emptyList()
            val now = Clock.System.now().toEpochMilliseconds()
            val merged = LinkedHashMap<String, Cookie>()
            fromServer.value.values
                .filter { it.expiresAt == null || it.expiresAt > now }
                .forEach { merged[it.cookie.name] = it.cookie }
            settings.current.redlibCookies().forEach { (name, value) ->
                merged[name] = Cookie(name, value, encoding = CookieEncoding.RAW)
            }
            return merged.values.toList()
        }

        override suspend fun addCookie(requestUrl: Url, cookie: Cookie) {
            if (!isInstance(requestUrl.toString())) return
            val maxAge = cookie.maxAge
            val expiresAt = if (maxAge != null) Clock.System.now().toEpochMilliseconds() + maxAge * 1000L else cookie.expires?.timestamp
            fromServer.update { it + (cookie.name to Stored(cookie, expiresAt)) }
        }

        override fun close() = Unit
    }
}
