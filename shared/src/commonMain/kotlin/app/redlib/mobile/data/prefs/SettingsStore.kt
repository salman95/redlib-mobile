package app.redlib.mobile.data.prefs

import app.redlib.mobile.platform.KeyValueStore
import app.redlib.mobile.util.percentDecode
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

/** All changes happen on the main thread. The keys are the same on both platforms. */
class SettingsStore(private val prefs: KeyValueStore) {

    private val state = MutableStateFlow(read())

    val settings: StateFlow<AppSettings> = state.asStateFlow()
    val current: AppSettings get() = state.value

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(state.value)
        write(next)
        state.value = next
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
            instanceUrl = prefs.getString("instance_url").orEmpty(),
            authUser = prefs.getString("auth_user").orEmpty(),
            authPassword = prefs.getString("auth_password").orEmpty(),
            themeMode = enumValueOrDefault(prefs.getString("theme_mode"), d.themeMode),
            pureBlack = prefs.getBoolean("pure_black", d.pureBlack),
            dynamicColor = prefs.getBoolean("dynamic_color", d.dynamicColor),
            layout = enumValueOrDefault(prefs.getString("layout"), d.layout),
            showNsfw = prefs.getBoolean("show_nsfw", d.showNsfw),
            blurNsfw = prefs.getBoolean("blur_nsfw", d.blurNsfw),
            blurSpoilers = prefs.getBoolean("blur_spoilers", d.blurSpoilers),
            defaultSort = prefs.getString("default_sort") ?: d.defaultSort,
            commentSort = prefs.getString("comment_sort") ?: d.commentSort,
            inAppBrowser = prefs.getBoolean("in_app_browser", d.inAppBrowser),
            autoplay = enumValueOrDefault(prefs.getString("autoplay"), d.autoplay),
            startMuted = prefs.getBoolean("start_muted", d.startMuted),
            inlineVideoControls = prefs.getBoolean("inline_video_controls", d.inlineVideoControls),
            subscriptions = splitList(prefs.getString("subscriptions")),
            filters = splitList(prefs.getString("filters")),
        )
    }

    private fun write(s: AppSettings) {
        prefs.putAll(
            mapOf(
                "instance_url" to s.instanceUrl,
                "auth_user" to s.authUser,
                "auth_password" to s.authPassword,
                "theme_mode" to s.themeMode.name,
                "pure_black" to s.pureBlack,
                "dynamic_color" to s.dynamicColor,
                "layout" to s.layout.name,
                "show_nsfw" to s.showNsfw,
                "blur_nsfw" to s.blurNsfw,
                "blur_spoilers" to s.blurSpoilers,
                "default_sort" to s.defaultSort,
                "comment_sort" to s.commentSort,
                "in_app_browser" to s.inAppBrowser,
                "autoplay" to s.autoplay.name,
                "start_muted" to s.startMuted,
                "inline_video_controls" to s.inlineVideoControls,
                "subscriptions" to s.subscriptions.joinToString("+"),
                "filters" to s.filters.joinToString("+"),
            ),
        )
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
            val decoded = percentDecode(trimmed, plusAsSpace = false)
            val fromQuery = Regex("[?&]subscriptions=([^&]*)").find(decoded)?.groupValues?.get(1)
            val raw = fromQuery ?: decoded
            return raw.split('+', ',', ' ', '\n', '\t')
                .map { it.trim().removePrefix("/").removePrefix("r/") }
                .filter { it.matches(Regex("[A-Za-z0-9_]{2,32}")) }
                .distinctBy { it.lowercase() }
        }
    }
}
