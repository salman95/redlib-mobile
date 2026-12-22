package app.redlib.mobile

import app.redlib.mobile.data.model.Post
import app.redlib.mobile.data.net.RedlibClient
import app.redlib.mobile.data.prefs.SavedStore
import app.redlib.mobile.data.prefs.SettingsStore
import app.redlib.mobile.data.repo.RedlibRepository
import app.redlib.mobile.platform.KeyValueStore
import app.redlib.mobile.platform.PlatformActions
import app.redlib.mobile.platform.TextFile
import app.redlib.mobile.platform.addPlatformDecoders
import app.redlib.mobile.util.LinkResolver
import app.redlib.mobile.util.LruMap
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import kotlinx.coroutines.flow.MutableStateFlow
import okio.Path.Companion.toPath

/** Everything that lives as long as the app. Created once by the Android or iOS entry point. */
class AppContainer(
    val platform: PlatformActions,
    preferences: KeyValueStore,
    savedPosts: TextFile,
) {
    val settings = SettingsStore(preferences)
    val saved = SavedStore(savedPosts)
    val client = RedlibClient(settings, platform.userAgent)
    val repository = RedlibRepository(client)

    /** Posts tapped in a feed, so the post screen can render them while comments load. */
    val postCache = LruMap<String, Post>(64)

    /** A Reddit/Redlib link opened from another app, until the UI picks it up. */
    val pendingLink = MutableStateFlow<String?>(null)

    init {
        // Images go through the same client, so basic auth applies to media too.
        SingletonImageLoader.setSafe { context ->
            ImageLoader.Builder(context)
                .components {
                    add(KtorNetworkFetcherFactory(client.http))
                    addPlatformDecoders()
                }
                .memoryCache { MemoryCache.Builder().maxSizePercent(context, 0.25).build() }
                .diskCache { DiskCache.Builder().directory(platform.imageCacheDir.toPath()).maxSizeBytes(250L * 1024 * 1024).build() }
                .crossfade(true)
                .build()
        }
    }

    fun openLinkFromOutside(link: String) {
        pendingLink.value = LinkResolver.unwrapAppScheme(link)
    }
}
