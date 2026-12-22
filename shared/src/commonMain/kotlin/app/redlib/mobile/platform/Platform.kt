package app.redlib.mobile.platform

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.window.DialogProperties
import app.redlib.mobile.data.prefs.ThemeMode
import coil3.ComponentRegistry
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig

/** Things the app asks the phone to do. Android and iOS each implement this once. */
interface PlatformActions {
    val versionName: String

    /** Sent to the instance as the User-Agent. */
    val userAgent: String

    /** Where downloaded pictures are cached. */
    val imageCacheDir: String

    /** Shown after an image was saved, e.g. "Saved to Photos". */
    val savedImageMessage: String

    /** Opens a web page or another app. [inApp] prefers a browser tab inside the app. */
    fun openUrl(url: String, inApp: Boolean)

    fun shareText(text: String, title: String?)

    /** Brief, non-blocking message. */
    fun showMessage(text: String)

    /** True on Wi-Fi and other connections that aren't billed by data use. */
    fun isUnmeteredConnection(): Boolean

    /** Saves a picture to the photo gallery. Throws with a readable message when that fails. */
    suspend fun saveImage(bytes: ByteArray, mimeType: String, name: String)
}

enum class NetworkProblem { HOST_NOT_FOUND, CONNECTION_REFUSED, TIMEOUT, OFFLINE, INSECURE }

/** Recognises platform networking errors, or returns null for anything else. */
expect fun networkProblem(error: Throwable): NetworkProblem?

expect fun createPlatformHttpClient(configure: HttpClientConfig<*>.() -> Unit): HttpClient

/** Registers platform image decoders (animated GIFs on Android). */
expect fun ComponentRegistry.Builder.addPlatformDecoders()

/** Blurring needs Android 12+; elsewhere hidden media gets an opaque cover. */
expect val supportsBlur: Boolean

/** Whether colours can follow the wallpaper (Material You). */
expect val supportsDynamicColor: Boolean

@Composable
expect fun dynamicColorScheme(dark: Boolean): ColorScheme?

/** Makes system UI such as the status bar text match the app's theme. */
@Composable
expect fun ApplySystemTheme(mode: ThemeMode, dark: Boolean)

/** A dialog that covers the whole screen, including behind the system bars. */
expect fun fullscreenDialogProperties(): DialogProperties

/** Hides the system bars while the calling dialog is shown, where the platform allows it. */
@Composable
expect fun ImmersiveSystemBars()

/** iOS's own player has mute and fullscreen buttons in its top corners, so ours stay out of the way. */
expect val hasNativePlayerButtons: Boolean
