package app.redlib.mobile

import android.app.Application
import app.redlib.mobile.platform.AndroidActions
import app.redlib.mobile.platform.AndroidTextFile
import app.redlib.mobile.platform.SharedPreferencesStore
import java.io.File
import kotlin.concurrent.thread

class RedlibApp : Application() {

    lateinit var actions: AndroidActions
        private set
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        actions = AndroidActions(this, BuildConfig.VERSION_NAME)
        container = AppContainer(
            platform = actions,
            preferences = SharedPreferencesStore(this, "settings"),
            savedPosts = AndroidTextFile(File(filesDir, "saved_posts.json")),
        )
        // Versions up to 1.0.8 cached pictures here in a format the current image library can't read.
        thread { File(cacheDir, "images").deleteRecursively() }
    }
}
