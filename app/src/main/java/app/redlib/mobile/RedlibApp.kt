package app.redlib.mobile

import android.app.Application
import android.os.Build
import android.util.LruCache
import app.redlib.mobile.data.model.Post
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import app.redlib.mobile.data.net.RedlibClient
import app.redlib.mobile.data.prefs.SavedStore
import app.redlib.mobile.data.prefs.SettingsStore
import app.redlib.mobile.data.repo.RedlibRepository

class AppContainer(app: Application) {
    val settings = SettingsStore(app)
    val saved = SavedStore(app)
    val client = RedlibClient(settings)
    val repository = RedlibRepository(client)

    /** Posts tapped in a feed, so the post screen can render them while comments load. */
    val postCache = LruCache<String, Post>(64)
}

class RedlibApp : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    /** Images are loaded through the same OkHttp client so basic auth applies to media too. */
    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .okHttpClient { container.client.okHttp }
            .components {
                if (Build.VERSION.SDK_INT >= 28) add(ImageDecoderDecoder.Factory()) else add(GifDecoder.Factory())
            }
            .memoryCache { MemoryCache.Builder(this).maxSizePercent(0.25).build() }
            .diskCache { DiskCache.Builder().directory(cacheDir.resolve("images")).maxSizeBytes(250L * 1024 * 1024).build() }
            .crossfade(true)
            .respectCacheHeaders(false)
            .build()
}
