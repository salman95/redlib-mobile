package app.redlib.mobile.platform

import android.content.Context
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.redlib.mobile.data.prefs.ThemeMode
import coil3.ComponentRegistry
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpRequestTimeoutException
import java.io.File
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.Executors
import javax.net.ssl.SSLException
import io.ktor.client.network.sockets.ConnectTimeoutException

actual fun createPlatformHttpClient(configure: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(OkHttp) { configure() }

actual fun networkProblem(error: Throwable): NetworkProblem? =
    generateSequence(error) { it.cause }.take(6).firstNotNullOfOrNull {
        when (it) {
            is ConnectTimeoutException, is SocketTimeoutException, is HttpRequestTimeoutException -> NetworkProblem.TIMEOUT
            is UnknownHostException -> NetworkProblem.HOST_NOT_FOUND
            is ConnectException, is NoRouteToHostException -> NetworkProblem.CONNECTION_REFUSED
            is SSLException -> NetworkProblem.INSECURE
            else -> null
        }
    }

actual fun ComponentRegistry.Builder.addPlatformDecoders() {
    if (Build.VERSION.SDK_INT >= 28) add(AnimatedImageDecoder.Factory()) else add(GifDecoder.Factory())
}

actual val supportsBlur: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

actual val supportsDynamicColor: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
actual fun dynamicColorScheme(dark: Boolean): ColorScheme? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val context = LocalContext.current
    return if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
}

/** MainActivity styles the system bars itself. */
@Composable
actual fun ApplySystemTheme(mode: ThemeMode, dark: Boolean) = Unit

actual fun fullscreenDialogProperties(): DialogProperties =
    DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)

/**
 * Hides the status and navigation bars (and the taskbar on tablets/foldables) while the
 * fullscreen video is open, like a normal video player. A swipe from the edge shows them briefly.
 */
@Composable
actual fun ImmersiveSystemBars() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.systemBars()) }
    }
}

actual val hasNativePlayerButtons: Boolean get() = false

/** Uses the same preferences file as the app did before it became multiplatform. */
class SharedPreferencesStore(context: Context, name: String) : KeyValueStore {
    private val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun getBoolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)

    override fun putAll(values: Map<String, Any>) {
        val editor = prefs.edit()
        values.forEach { (key, value) ->
            when (value) {
                is Boolean -> editor.putBoolean(key, value)
                else -> editor.putString(key, value.toString())
            }
        }
        editor.apply()
    }
}

class AndroidTextFile(private val file: File) : TextFile {
    private val writer = Executors.newSingleThreadExecutor()

    override fun read(): String? = runCatching { if (file.exists()) file.readText() else null }.getOrNull()

    override fun write(text: String) {
        writer.execute { runCatching { file.writeText(text) } }
    }
}
