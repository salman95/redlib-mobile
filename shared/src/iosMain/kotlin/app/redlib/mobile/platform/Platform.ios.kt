package app.redlib.mobile.platform

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.DialogProperties
import app.redlib.mobile.data.prefs.ThemeMode
import coil3.ComponentRegistry
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.engine.darwin.DarwinHttpRequestException
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import platform.Foundation.NSURLErrorCannotConnectToHost
import platform.Foundation.NSURLErrorCannotFindHost
import platform.Foundation.NSURLErrorDNSLookupFailed
import platform.Foundation.NSURLErrorNetworkConnectionLost
import platform.Foundation.NSURLErrorNotConnectedToInternet
import platform.Foundation.NSURLErrorSecureConnectionFailed
import platform.Foundation.NSURLErrorServerCertificateHasBadDate
import platform.Foundation.NSURLErrorServerCertificateHasUnknownRoot
import platform.Foundation.NSURLErrorServerCertificateNotYetValid
import platform.Foundation.NSURLErrorServerCertificateUntrusted
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIWindow

actual fun createPlatformHttpClient(configure: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(Darwin) { configure() }

actual fun networkProblem(error: Throwable): NetworkProblem? =
    generateSequence(error) { it.cause }.take(6).firstNotNullOfOrNull {
        when (it) {
            is ConnectTimeoutException, is SocketTimeoutException, is HttpRequestTimeoutException -> NetworkProblem.TIMEOUT
            is DarwinHttpRequestException -> urlProblem(it.origin.code)
            else -> null
        }
    }

private fun urlProblem(code: Long): NetworkProblem? = when (code) {
    NSURLErrorCannotFindHost, NSURLErrorDNSLookupFailed -> NetworkProblem.HOST_NOT_FOUND
    NSURLErrorCannotConnectToHost, NSURLErrorNetworkConnectionLost -> NetworkProblem.CONNECTION_REFUSED
    // Also what iOS reports when "Local Network" access was denied for the app.
    NSURLErrorNotConnectedToInternet -> NetworkProblem.OFFLINE
    NSURLErrorSecureConnectionFailed, NSURLErrorServerCertificateHasBadDate, NSURLErrorServerCertificateUntrusted,
    NSURLErrorServerCertificateHasUnknownRoot, NSURLErrorServerCertificateNotYetValid,
    -> NetworkProblem.INSECURE
    else -> null
}

/** Coil decodes everything with Skia on iOS; animated GIFs show their first frame. */
actual fun ComponentRegistry.Builder.addPlatformDecoders() = Unit

actual val supportsBlur: Boolean get() = true

actual val supportsDynamicColor: Boolean get() = false

@Composable
actual fun dynamicColorScheme(dark: Boolean): ColorScheme? = null

/** Keeps the status bar, keyboard and native sheets in the theme chosen in the app's settings. */
@Composable
actual fun ApplySystemTheme(mode: ThemeMode, dark: Boolean) {
    LaunchedEffect(mode) {
        val style = when (mode) {
            ThemeMode.SYSTEM -> UIUserInterfaceStyle.UIUserInterfaceStyleUnspecified
            ThemeMode.LIGHT -> UIUserInterfaceStyle.UIUserInterfaceStyleLight
            ThemeMode.DARK -> UIUserInterfaceStyle.UIUserInterfaceStyleDark
        }
        windowScenes().flatMap { it.windows }.forEach { (it as? UIWindow)?.overrideUserInterfaceStyle = style }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
actual fun fullscreenDialogProperties(): DialogProperties =
    DialogProperties(usePlatformDefaultWidth = false, usePlatformInsets = false)

/** The video player's own fullscreen mode hides the bars; ours keeps the status bar. */
@Composable
actual fun ImmersiveSystemBars() = Unit

actual val hasNativePlayerButtons: Boolean get() = true
