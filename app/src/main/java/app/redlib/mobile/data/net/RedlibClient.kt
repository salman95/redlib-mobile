package app.redlib.mobile.data.net

import app.redlib.mobile.BuildConfig
import app.redlib.mobile.data.model.InstanceInfo
import app.redlib.mobile.data.parser.RedlibParser
import app.redlib.mobile.data.prefs.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.Credentials
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class HttpStatusException(val code: Int, message: String) : IOException(message)

data class FetchResult(val html: String, val finalUrl: HttpUrl, val code: Int)

/**
 * Thin OkHttp wrapper that talks to the configured Redlib instance.
 *  - Redlib preferences are sent as cookies (see AppSettings.redlibCookies).
 *  - Optional HTTP basic auth for instances behind a reverse proxy.
 *  - The same client is shared with Coil (images) and ExoPlayer (video).
 */
class RedlibClient(private val settings: SettingsStore) {

    private val cookieJar = RedlibCookieJar()

    val okHttp: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .addInterceptor { chain ->
            val request = chain.request()
            val builder = request.newBuilder()
                .header("User-Agent", "RedlibAndroid/${BuildConfig.VERSION_NAME}")
            val s = settings.current
            if (s.authUser.isNotEmpty() && request.header("Authorization") == null && isInstanceHost(request.url)) {
                builder.header("Authorization", Credentials.basic(s.authUser, s.authPassword))
            }
            chain.proceed(builder.build())
        }
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun baseUrl(): HttpUrl =
        SettingsStore.normalizeInstanceUrl(settings.current.instanceUrl).toHttpUrlOrNull()
            ?: throw IOException("No valid Redlib instance URL is configured")

    val baseUrlString: String get() = baseUrl().toString().trimEnd('/')

    /** Builds an absolute URL on the instance from a path that may already contain a query string. */
    fun url(pathAndQuery: String, params: Map<String, String?> = emptyMap()): HttpUrl {
        val base = baseUrl()
        val path = if (pathAndQuery.startsWith("/")) pathAndQuery else "/$pathAndQuery"
        val url = base.resolve(path) ?: throw IOException("Invalid path: $path")
        if (params.isEmpty()) return url
        val b = url.newBuilder()
        params.forEach { (k, v) -> if (!v.isNullOrEmpty()) b.setQueryParameter(k, v) }
        return b.build()
    }

    suspend fun get(url: HttpUrl): FetchResult = execute(Request.Builder().url(url).get().build())

    suspend fun post(url: HttpUrl): FetchResult =
        execute(Request.Builder().url(url).post(FormBody.Builder().build()).build())

    /**
     * Runs the call and reads the body on the IO dispatcher. Reading a response body is network I/O,
     * so it must never happen on the main thread (Android throws NetworkOnMainThreadException).
     */
    private suspend fun execute(request: Request): FetchResult = withContext(Dispatchers.IO) {
        okHttp.newCall(request).await().use { it.toResult() }
    }

    /** Checks an instance before it is saved, with the credentials typed on the setup screen. */
    suspend fun probe(baseUrl: String, user: String, password: String): InstanceInfo {
        val base = baseUrl.toHttpUrlOrNull() ?: throw IOException("That doesn't look like a valid URL")
        val url = base.resolve("/info.json") ?: throw IOException("That doesn't look like a valid URL")
        val request = Request.Builder().url(url).apply {
            if (user.isNotEmpty()) header("Authorization", Credentials.basic(user, password))
        }.build()
        val result = execute(request)
        return RedlibParser.parseInstanceInfo(result.html)
            ?: if (result.html.contains("redlib", ignoreCase = true)) InstanceInfo("redlib", "unknown", "")
            else throw IOException("The server answered, but it doesn't look like Redlib")
    }

    private fun Response.toResult(): FetchResult {
        if (code == 401 || code == 407) {
            throw HttpStatusException(code, "The server asked for a login. Check the username and password in Settings.")
        }
        val body = body?.string().orEmpty()
        // Redlib renders its own error pages with 4xx/5xx codes; let the parser read those.
        if (!isSuccessful && !body.contains("<html", ignoreCase = true)) {
            throw HttpStatusException(code, "HTTP $code from ${request.url.host}")
        }
        return FetchResult(body, request.url, code)
    }

    fun isInstanceHost(url: HttpUrl): Boolean {
        val base = runCatching { baseUrl() }.getOrNull() ?: return false
        return url.host.equals(base.host, ignoreCase = true) && url.port == base.port
    }

    /** Merges server-set cookies (e.g. quarantine opt-ins) with the preference cookies. */
    private inner class RedlibCookieJar : CookieJar {
        private val serverCookies = ConcurrentHashMap<String, Cookie>()

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            if (!isInstanceHost(url)) return
            cookies.forEach { serverCookies[it.name] = it }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            if (!isInstanceHost(url)) return emptyList()
            val now = System.currentTimeMillis()
            val merged = LinkedHashMap<String, Cookie>()
            serverCookies.values.filter { it.expiresAt > now }.forEach { merged[it.name] = it }
            settings.current.redlibCookies().forEach { (name, value) ->
                runCatching {
                    Cookie.Builder().name(name).value(value).hostOnlyDomain(url.host).path("/").build()
                }.getOrNull()?.let { merged[name] = it }
            }
            return merged.values.toList()
        }
    }
}

suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
    cont.invokeOnCancellation { runCatching { cancel() } }
    enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
            if (!cont.isCancelled) cont.resumeWithException(e)
        }

        override fun onResponse(call: Call, response: Response) {
            cont.resume(response)
        }
    })
}
