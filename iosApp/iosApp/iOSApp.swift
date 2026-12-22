import SwiftUI
import Shared

@main
struct iOSApp: App {
    var body: some Scene {
        WindowGroup {
            ContentView()
                // redlib://r/android or redlib://open?url=<reddit link>, e.g. from a Shortcut
                .onOpenURL { url in
                    MainViewControllerKt.openLinkFromOutside(link: url.absoluteString)
                }
        }
    }
}
