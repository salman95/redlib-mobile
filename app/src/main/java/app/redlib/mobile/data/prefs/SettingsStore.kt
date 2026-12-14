package app.redlib.mobile.data.prefs

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class PostLayout { CARD, COMPACT }

enum class AutoplayMode { OFF, WIFI, ALWAYS }

data class AppSettings(
    val instanceUrl: String = "",
    val authUser: String = "",
    val authPassword: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val pureBlack: Boolean = false,
    val dynamicColor: Boolean = true,
    val layout: PostLayout = PostLayout.CARD,
    val showNsfw: Boolean = false,
    val blurNsfw: Boolean = true,
    val blurSpoilers: Boolean = true,
    val defaultSort: String = "hot",
    val commentSort: String = "confidence",
    val inAppBrowser: Boolean = true,
    val autoplay: AutoplayMode = AutoplayMode.WIFI,
    val startMuted: Boolean = true,
    /** Feed videos show play/pause, seek and a fullscreen button; off = tap opens fullscreen. */
    val inlineVideoControls: Boolean = true,
    val subscriptions: List<String> = emptyList(),
    val filters: List<String> = emptyList(),
) {
    val isConfigured: Boolean get() = instanceUrl.isNotBlank()

    fun isSubscribed(name: String) = subscriptions.any { it.equals(name, ignoreCase = true) }
    fun isFiltered(name: String) = filters.any { it.equals(name, ignoreCase = true) }

    /** Values that change what the server renders; feeds reload when this changes. */
    val contentKey: String get() = "$instanceUrl|$showNsfw|${filters.joinToString("+")}"

    /**
     * Redlib reads its preferences from cookies. The app sends these with every request so the
     * server renders pages in the shape the parser expects, regardless of the instance defaults.
     */
    fun redlibCookies(): Map<String, String> = buildMap {
        put("layout", "card")
        put("show_nsfw", if (showNsfw) "on" else "off")
        put("blur_nsfw", "off") // blurring is done client side
        put("blur_spoiler", "off")
        put("use_hls", "on") // HLS streams carry audio for v.redd.it videos
        put("hide_hls_notification", "on")
        put("autoplay_videos", "off")
        put("hide_awards", "on")
        put("hide_score", "off")
        put("hide_sidebar_and_summary", "off")
        put("disable_visit_reddit_confirmation", "on")
        put("front_page", "default")
        put("remove_default_feeds", "off")
        put("video_quality", "best")
        put("filters", filters.joinToString("+"))
    }
}

class SettingsStore(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())

    val settings: StateFlow<AppSettings> = state.asStateFlow()
    val current: AppSettings get() = state.value

    fun update(transform: (AppSettings) -> AppSettings) {
        synchronized(this) {
            val next = transform(state.value)
            write(next)
            state.value = next
        }
    }

    fun subscribe(name: String) = update { s ->
        if (s.isSubscribed(name)) s else s.copy(subscriptions = (s.subscriptions + name).sortedBy { it.lowercase() })
    }

    fun unsubscribe(name: String) = update { s ->
        s.copy(subscriptions = s.subscriptions.filterNot { it.equals(name, ignoreCase = true) })
    }

    fun toggleSubscription(name: String) = if (current.isSubscribed(name)) unsubscribe(name) else subscribe(name)

    fun toggleFilter(name: String) = update { s ->
        if (s.isFiltered(name)) s.copy(filters = s.filters.filterNot { it.equals(name, ignoreCase = true) })
        else s.copy(filters = s.filters + name)
    }

    private fun read(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            instanceUrl = prefs.getString("instance_url", d.instanceUrl).orEmpty(),
            authUser = prefs.getString("auth_user", d.authUser).orEmpty(),
            authPassword = prefs.getString("auth_password", d.authPassword).orEmpty(),
            themeMode = enumValueOrDefault(prefs.getString("theme_mode", null), d.themeMode),
            pureBlack = prefs.getBoolean("pure_black", d.pureBlack),
            dynamicColor = prefs.getBoolean("dynamic_color", d.dynamicColor),
            layout = enumValueOrDefault(prefs.getString("layout", null), d.layout),
            showNsfw = prefs.getBoolean("show_nsfw", d.showNsfw),
            blurNsfw = prefs.getBoolean("blur_nsfw", d.blurNsfw),
            blurSpoilers = prefs.getBoolean("blur_spoilers", d.blurSpoilers),
            defaultSort = prefs.getString("default_sort", d.defaultSort) ?: d.defaultSort,
            commentSort = prefs.getString("comment_sort", d.commentSort) ?: d.commentSort,
            inAppBrowser = prefs.getBoolean("in_app_browser", d.inAppBrowser),
            autoplay = enumValueOrDefault(prefs.getString("autoplay", null), d.autoplay),
            startMuted = prefs.getBoolean("start_muted", d.startMuted),
            inlineVideoControls = prefs.getBoolean("inline_video_controls", d.inlineVideoControls),
            subscriptions = splitList(prefs.getString("subscriptions", "")),
            filters = splitList(prefs.getString("filters", "")),
        )
    }

    private fun write(s: AppSettings) {
        prefs.edit()
            .putString("instance_url", s.instanceUrl)
            .putString("auth_user", s.authUser)
            .putString("auth_password", s.authPassword)
            .putString("theme_mode", s.themeMode.name)
            .putBoolean("pure_black", s.pureBlack)
            .putBoolean("dynamic_color", s.dynamicColor)
            .putString("layout", s.layout.name)
            .putBoolean("show_nsfw", s.showNsfw)
            .putBoolean("blur_nsfw", s.blurNsfw)
            .putBoolean("blur_spoilers", s.blurSpoilers)
            .putString("default_sort", s.defaultSort)
            .putString("comment_sort", s.commentSort)
            .putBoolean("in_app_browser", s.inAppBrowser)
            .putString("autoplay", s.autoplay.name)
            .putBoolean("start_muted", s.startMuted)
            .putBoolean("inline_video_controls", s.inlineVideoControls)
            .putString("subscriptions", s.subscriptions.joinToString("+"))
            .putString("filters", s.filters.joinToString("+"))
            .apply()
    }

    private fun splitList(raw: String?): List<String> =
        raw.orEmpty().split('+', ',', ' ', '\n').map { it.trim() }.filter { it.isNotEmpty() }

    private inline fun <reified E : Enum<E>> enumValueOrDefault(name: String?, default: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: default

    companion object {
        /** Accepts "host:port", "http://host", trailing slashes etc. and returns a clean base URL. */
        fun normalizeInstanceUrl(input: String): String {
            var url = input.trim().trimEnd('/')
            if (url.isEmpty()) return url
            if (!url.contains("://")) url = "http://$url"
            return url
        }

        /**
         * Pulls subreddit names out of whatever the user pastes: a Redlib settings/restore link
         * (…?subscriptions=a%2Bb), or a plain list separated by +, commas, spaces or new lines.
         */
        fun parseSubscriptionImport(input: String): List<String> {
            val trimmed = input.trim()
            val decoded = runCatching { java.net.URLDecoder.decode(trimmed.replace("+", "%2B"), "UTF-8") }.getOrDefault(trimmed)
            val fromQuery = Regex("[?&]subscriptions=([^&]*)").find(decoded)?.groupValues?.get(1)
            val raw = fromQuery ?: decoded
            return raw.split('+', ',', ' ', '\n', '\t')
                .map { it.trim().removePrefix("/").removePrefix("r/") }
                .filter { it.matches(Regex("[A-Za-z0-9_]{2,32}")) }
                .distinctBy { it.lowercase() }
        }
    }
}
