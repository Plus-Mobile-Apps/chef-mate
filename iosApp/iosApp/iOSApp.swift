import AppIntents
import SwiftUI
import ComposeApp
import UserNotifications

@main
struct iOSApp: App {
    // Must live on the `App` struct: `@UIApplicationDelegateAdaptor` is only honored here, not on a
    // child `View`. Placed on a `View` it silently no-ops ("used outside of an App or Scene"), so
    // `didFinishLaunchingWithOptions` never fires and the watch data bridge never starts.
    @UIApplicationDelegateAdaptor(AppDelegate.self) var appDelegate: AppDelegate

    var body: some Scene {
        WindowGroup {
            ContentView(appDelegate: appDelegate)
        }
    }
}

class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    var backDispatcher: BackDispatcher = BackDispatcherKt.BackDispatcher()
    private var launchDeepLinkUrl: String?

    /// Serves grocery data to the watch companion. Lazily created after `root` builds the DI graph
    /// (which sets `RootBlocProvider.watchDataBridge`).
    private lazy var watchDataSender = WatchDataSender(
        bridge: RootBlocProvider.shared.watchDataBridge
    )

    /// Screenshot mode (fastlane `snapshot`): the UI tests launch with `-screenshotMode`, which
    /// swaps in a fake, seeded app graph. Kotlin ignores it outside debug binaries; see
    /// `RootBlocProvider.buildRootBloc`.
    private let screenshotMode = ProcessInfo.processInfo.arguments.contains("-screenshotMode")

    override init() {
        super.init()
        if !screenshotMode {
            BugsnagStartup_iosKt.initializeBugsnag()
            // Before `root` builds the DI graph: the subscription repository resolves its
            // RevenueCat gateway on creation. Screenshot runs use a fake repository instead.
            SubscriptionStartup_iosKt.initializeSubscriptions()
            // Apple's on-device model for Kotlin (cook mode step ingredients). Left out of
            // screenshot runs so captures never depend on the simulator's Apple Intelligence.
            RootBlocProvider.shared.registerOnDeviceTextGenerator(
                generator: FoundationModelsTextGenerator()
            )
        }
    }

    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        if let url = launchOptions?[.url] as? URL,
           url.scheme == "chefmate",
           url.host != "import" {
            launchDeepLinkUrl = url.absoluteString
        }
        // `-screenshotDeepLink chefmate://…` lands in the argument domain of UserDefaults. It lets
        // each screenshot test open its screen directly instead of tapping through the app.
        if screenshotMode, let link = UserDefaults.standard.string(forKey: "screenshotDeepLink") {
            launchDeepLinkUrl = link
        }
        // Show Cook Mode "timer done" notifications even while the app is open.
        UNUserNotificationCenter.current().delegate = self
        // Build the graph (which sets watchDataBridge), then start the watch data bridge.
        _ = root
        _ = watchDataSender
        // Mirror Cook Mode timers into the Live Activity / Dynamic Island.
        CookTimerLiveActivityManager.shared.start(bridge: RootBlocProvider.shared.cookTimerBridge)
        // Ring finished timers like the Clock app's timer (iOS 26+); older iOS gets a notification.
        if #available(iOS 26.0, *) {
            CookTimerAlarms.shared.start(bridge: RootBlocProvider.shared.cookTimerBridge)
        }
        // Re-index the grocery names Siri listens for in "Add <item> to Chef Mate". Skipped for
        // screenshot runs so the fake groceries never reach the system's shortcut index.
        if !RootBlocProvider.shared.isScreenshotMode {
            ChefMateAppShortcuts.updateAppShortcutParameters()
        }
        return true
    }

    /// Cook Mode timer alerts are the only local notifications; present them in the foreground too
    /// (the in-app chip also flips to "Done", but the sound is what reaches a busy cook).
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        [.banner, .list, .sound]
    }

    lazy var root: RootBloc = RootBlocProvider.shared.buildRootBloc(
        componentContext: DefaultComponentContext(
            lifecycle: ApplicationLifecycle(),
            stateKeeper: nil,
            instanceKeeper: nil,
            backHandler: backDispatcher
        ),
        application: UIApplication.shared,
        deepLinkUrl: launchDeepLinkUrl,
        screenshotMode: screenshotMode
    )
}
