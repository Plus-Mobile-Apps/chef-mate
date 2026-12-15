import AppIntents
import SwiftUI
import ComposeApp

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

class AppDelegate: NSObject, UIApplicationDelegate {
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
        // Build the graph (which sets watchDataBridge), then start the watch data bridge.
        _ = root
        _ = watchDataSender
        // Re-index the grocery names Siri listens for in "Add <item> to Chef Mate". Skipped for
        // screenshot runs so the fake groceries never reach the system's shortcut index.
        if !RootBlocProvider.shared.isScreenshotMode {
            ChefMateAppShortcuts.updateAppShortcutParameters()
        }
        return true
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
