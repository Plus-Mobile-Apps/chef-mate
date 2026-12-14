import SwiftUI

@main
struct ChefMateWatchApp: App {
    @StateObject private var store = GroceryStore()
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(store)
                .tint(WatchTheme.primary)
        }
        .onChange(of: scenePhase) { _, phase in
            if phase == .active { store.refresh() }
        }
    }
}

struct RootView: View {
    @EnvironmentObject private var store: GroceryStore
    @State private var path: [Int64] = {
        #if DEBUG
        WatchScreenshotMode.initialPath
        #else
        []
        #endif
    }()

    var body: some View {
        NavigationStack(path: $path) {
            if !store.hasLoaded && store.lists.isEmpty {
                ContentUnavailableView(
                    "Open Chef Mate on iPhone",
                    systemImage: "iphone.and.arrow.forward",
                    description: Text("Your grocery lists sync from your iPhone.")
                )
            } else {
                GroceryListsView()
            }
        }
        .task { store.refresh() }
    }
}
