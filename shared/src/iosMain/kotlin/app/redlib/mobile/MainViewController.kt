package app.redlib.mobile

import androidx.compose.ui.window.ComposeUIViewController
import app.redlib.mobile.platform.IosActions
import app.redlib.mobile.platform.IosTextFile
import app.redlib.mobile.platform.UserDefaultsStore
import platform.UIKit.UIViewController

private val container by lazy {
    AppContainer(
        platform = IosActions(),
        preferences = UserDefaultsStore(),
        savedPosts = IosTextFile("saved_posts.json"),
    )
}

/** Called from ContentView.swift. */
fun MainViewController(): UIViewController = ComposeUIViewController { RedlibMobileApp(container) }

/** Called from iOSApp.swift for redlib:// links. */
fun openLinkFromOutside(link: String) = container.openLinkFromOutside(link)
