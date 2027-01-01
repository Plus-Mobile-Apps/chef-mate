import AppKit
import ComposeApp
import SwiftUI
import UserNotifications

/// The native macOS app: SwiftUI throughout, over the same Kotlin BLoCs, database and sync as the
/// iOS app. Screens come from `iosApp/iosApp/Redesign`; this folder holds only the Mac shell.
@main
struct ChefMateMacApp: App {
    @NSApplicationDelegateAdaptor(MacAppDelegate.self) private var appDelegate

    var body: some Scene {
        // One window: the BLoC tree has a single navigation stack, so a second would mirror it.
        Window("Chef Mate", id: "main") {
            MacRootView(root: appDelegate.root)
                .frame(minWidth: 760, minHeight: 520)
                .onOpenURL { appDelegate.open($0) }
        }
        .defaultSize(width: 1100, height: 760)
        .commands { NavigationCommands() }
    }
}

final class MacAppDelegate: NSObject, NSApplicationDelegate, UNUserNotificationCenterDelegate {
    /// Fake, seeded data and no backend, in debug builds only (see `RootBlocProvider`).
    private let screenshotMode = ProcessInfo.processInfo.arguments.contains("-screenshotMode")

    private(set) lazy var root: RootBloc = {
        if !screenshotMode {
            RootBlocProvider.shared.registerOnDeviceTextGenerator(generator: FoundationModelsTextGenerator())
        }
        return RootBlocProvider.shared.buildRootBloc(
            deepLinkUrl: screenshotMode ? UserDefaults.standard.string(forKey: "screenshotDeepLink") : nil,
            screenshotMode: screenshotMode
        )
    }()

    func applicationDidFinishLaunching(_ notification: Notification) {
        // Show Cook Mode "timer done" notifications even while the app is in front.
        UNUserNotificationCenter.current().delegate = self
        _ = root
        RootBlocProvider.shared.setActive(isActive: true)
    }

    func applicationDidBecomeActive(_ notification: Notification) {
        RootBlocProvider.shared.setActive(isActive: true)
    }

    func applicationDidResignActive(_ notification: Notification) {
        RootBlocProvider.shared.setActive(isActive: false)
    }

    func applicationShouldTerminateAfterLastWindowClosed(_ sender: NSApplication) -> Bool { true }

    func open(_ url: URL) {
        if url.scheme == "chefmate", url.host == "import",
           let components = URLComponents(url: url, resolvingAgainstBaseURL: false),
           let sharedUrl = components.queryItems?.first(where: { $0.name == "url" })?.value {
            root.handleSharedUrl(url: sharedUrl)
        } else {
            root.handleDeepLink(url: url.absoluteString)
        }
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        [.banner, .list, .sound]
    }
}
