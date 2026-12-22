package app.redlib.mobile.platform

import app.redlib.mobile.data.net.RedlibException
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSBundle
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSData
import platform.Foundation.NSURL
import platform.Foundation.create
import platform.Network.nw_path_get_status
import platform.Network.nw_path_is_constrained
import platform.Network.nw_path_is_expensive
import platform.Network.nw_path_monitor_create
import platform.Network.nw_path_monitor_set_queue
import platform.Network.nw_path_monitor_set_update_handler
import platform.Network.nw_path_monitor_start
import platform.Network.nw_path_status_satisfied
import platform.Photos.PHAccessLevelAddOnly
import platform.Photos.PHAssetCreationRequest
import platform.Photos.PHAssetResourceTypePhoto
import platform.Photos.PHAuthorizationStatusAuthorized
import platform.Photos.PHAuthorizationStatusLimited
import platform.Photos.PHPhotoLibrary
import platform.SafariServices.SFSafariViewController
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIAlertController
import platform.UIKit.UIAlertControllerStyleAlert
import platform.UIKit.UIApplication
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.popoverPresentationController
import platform.darwin.DISPATCH_TIME_NOW
import platform.darwin.NSEC_PER_MSEC
import platform.darwin.dispatch_after
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_time
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val MESSAGE_MILLIS = 1600L

internal fun windowScenes(): List<UIWindowScene> =
    UIApplication.sharedApplication.connectedScenes.filterIsInstance<UIWindowScene>()

/** The view controller currently on top, for presenting sheets. */
private fun topViewController(): UIViewController? {
    val scenes = windowScenes()
    val scene = scenes.firstOrNull { it.activationState == UISceneActivationStateForegroundActive } ?: scenes.firstOrNull()
    val windows = scene?.windows.orEmpty().filterIsInstance<UIWindow>()
    var top = (windows.firstOrNull { it.isKeyWindow() } ?: windows.firstOrNull())?.rootViewController
    while (true) top = top?.presentedViewController ?: return top
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class IosActions : PlatformActions {

    override val versionName: String =
        NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: "dev"
    override val userAgent = "RedlibIOS/$versionName"
    override val imageCacheDir: String by lazy { userDirectory(NSCachesDirectory) + "/images" }
    override val savedImageMessage = "Saved to Photos"

    private var unmetered = true

    init {
        val monitor = nw_path_monitor_create()
        nw_path_monitor_set_update_handler(monitor) { path ->
            unmetered = nw_path_get_status(path) == nw_path_status_satisfied &&
                !nw_path_is_expensive(path) && !nw_path_is_constrained(path)
        }
        nw_path_monitor_set_queue(monitor, dispatch_get_main_queue())
        nw_path_monitor_start(monitor)
    }

    override fun isUnmeteredConnection(): Boolean = unmetered

    override fun openUrl(url: String, inApp: Boolean) {
        val target = NSURL.URLWithString(url) ?: return showMessage("This link can't be opened")
        val top = topViewController()
        val isWeb = target.scheme?.lowercase().let { it == "http" || it == "https" }
        if (inApp && isWeb && top != null) {
            top.presentViewController(SFSafariViewController(uRL = target), animated = true, completion = null)
        } else {
            UIApplication.sharedApplication.openURL(target, options = emptyMap<Any?, Any>()) { opened ->
                if (!opened) showMessage("No app can open this link")
            }
        }
    }

    override fun shareText(text: String, title: String?) {
        val top = topViewController() ?: return
        // Sharing a URL object rather than text gives a proper link preview in the share sheet.
        val item: Any = NSURL.URLWithString(text) ?: text
        val sheet = UIActivityViewController(activityItems = listOf(item), applicationActivities = null)
        // On iPad the sheet is a popover and must be anchored to something.
        sheet.popoverPresentationController?.let {
            it.sourceView = top.view
            it.sourceRect = top.view.bounds
            it.permittedArrowDirections = 0u
        }
        top.presentViewController(sheet, animated = true, completion = null)
    }

    /** iOS has no toasts, so this is a small alert that closes itself. */
    override fun showMessage(text: String) {
        dispatch_async(dispatch_get_main_queue()) {
            val alert = UIAlertController.alertControllerWithTitle(null, message = text, preferredStyle = UIAlertControllerStyleAlert)
            topViewController()?.presentViewController(alert, animated = true) {
                val closeAt = dispatch_time(DISPATCH_TIME_NOW, MESSAGE_MILLIS * NSEC_PER_MSEC.toLong())
                dispatch_after(closeAt, dispatch_get_main_queue()) { alert.dismissViewControllerAnimated(true, completion = null) }
            }
        }
    }

    override suspend fun saveImage(bytes: ByteArray, mimeType: String, name: String) {
        if (bytes.isEmpty()) throw RedlibException("the picture is empty")
        if (!requestPhotoAccess()) throw RedlibException("allow adding photos for Redlib in the Settings app")
        // Adding the original data keeps GIFs animated and avoids recompressing.
        val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
        suspendCancellableCoroutine { continuation ->
            PHPhotoLibrary.sharedPhotoLibrary().performChanges(
                changeBlock = {
                    PHAssetCreationRequest.creationRequestForAsset().addResourceWithType(PHAssetResourceTypePhoto, data = data, options = null)
                },
                completionHandler = { success, error ->
                    if (success) continuation.resume(Unit)
                    else continuation.resumeWithException(RedlibException(error?.localizedDescription ?: "Photos didn't accept the picture"))
                },
            )
        }
    }

    private suspend fun requestPhotoAccess(): Boolean = suspendCancellableCoroutine { continuation ->
        PHPhotoLibrary.requestAuthorizationForAccessLevel(PHAccessLevelAddOnly) { status ->
            continuation.resume(status == PHAuthorizationStatusAuthorized || status == PHAuthorizationStatusLimited)
        }
    }
}
