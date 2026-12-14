import Foundation
import SwiftUI

/// Holds the grocery snapshot the phone sends, and forwards the user's actions back to the phone.
/// Optimistically applies toggles locally so the UI feels instant; the phone's next snapshot push
/// reconciles.
@MainActor
final class GroceryStore: ObservableObject {
    @Published private(set) var snapshot: WatchSnapshot = .empty
    @Published private(set) var hasLoaded = false

    private let connectivity = WatchConnectivityManager.shared

    /// Checks made here that the phone hasn't confirmed yet, keyed by item id.
    ///
    /// Our mutation goes out on `transferUserInfo`, so the phone can already be mid-push with
    /// pre-toggle data when it lands — that snapshot legitimately still shows the old value and
    /// would visibly undo the tap. Re-applying pending checks on top of every incoming snapshot
    /// holds the user's change until the phone agrees with it. Entries also expire, so a mutation
    /// the phone genuinely dropped surfaces instead of being masked here forever.
    private var pendingChecks: [Int64: (isChecked: Bool, sentAt: Date)] = [:]
    private let pendingCheckTimeout: TimeInterval = 60

    init() {
        #if DEBUG
        if WatchScreenshotMode.isEnabled {
            snapshot = WatchScreenshotMode.snapshot
            hasLoaded = true
            return
        }
        #endif
        connectivity.onSnapshot = { [weak self] snapshot in
            self?.apply(snapshot)
        }
    }

    private func apply(_ incoming: WatchSnapshot) {
        let now = Date()
        pendingChecks = pendingChecks.filter { id, pending in
            guard now.timeIntervalSince(pending.sentAt) < pendingCheckTimeout else { return false }
            guard let item = incoming.items.first(where: { $0.id == id }) else { return false }
            return item.isChecked != pending.isChecked  // still unconfirmed — keep overriding
        }
        snapshot = incoming.applyingChecked(pendingChecks.mapValues(\.isChecked))
        hasLoaded = true
    }

    var lists: [WatchGroceryList] { snapshot.lists }

    func items(for listId: Int64) -> [WatchGroceryItem] {
        snapshot.items.filter { $0.listId == listId }
    }

    /// Pull the latest snapshot from the phone (call when the app becomes active).
    func refresh() {
        #if DEBUG
        if WatchScreenshotMode.isEnabled { return }
        #endif
        connectivity.requestSnapshot()
    }

    func setChecked(itemId: Int64, isChecked: Bool) {
        pendingChecks[itemId] = (isChecked: isChecked, sentAt: Date())
        snapshot = snapshot.applyingChecked([itemId: isChecked])
        connectivity.sendSetChecked(itemId: itemId, isChecked: isChecked)
    }

    func addItem(listId: Int64, name: String) {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return }
        connectivity.sendAddItem(listId: listId, name: trimmed)
    }
}

#if DEBUG
/// App Store screenshot mode (Debug builds only): launched with `-screenshotMode`, the watch shows
/// fixed sample lists instead of waiting for the phone, and `-screenshotList <id>` opens one list.
/// Driven by `fastlane ios watch_screenshots`.
enum WatchScreenshotMode {
    static let isEnabled = ProcessInfo.processInfo.arguments.contains("-screenshotMode")

    /// The list to open at launch, if any.
    static var initialPath: [Int64] {
        guard isEnabled else { return [] }
        let id = UserDefaults.standard.integer(forKey: "screenshotList")
        return id > 0 ? [Int64(id)] : []
    }

    static let snapshot: WatchSnapshot = {
        let lists = [
            WatchGroceryList(id: 1, name: "Weekly groceries", isShared: true),
            WatchGroceryList(id: 2, name: "Taco night", isShared: true),
            WatchGroceryList(id: 3, name: "My Grocery List", isShared: false),
        ]
        let weekly: [(String, String?, String, Bool)] = [
            ("Romaine lettuce", "1 head", "PRODUCE", false),
            ("Fresh basil", "1 bunch", "PRODUCE", false),
            ("Lemons", "3", "PRODUCE", true),
            ("San Marzano tomatoes", "28 oz", "CANNED_GOODS", false),
            ("Large eggs", "1 dozen", "DAIRY", false),
            ("Fresh mozzarella", "8 oz", "DAIRY", false),
            ("Unsalted butter", "1 lb", "DAIRY", true),
            ("Spaghetti", "1 lb", "GRAINS", false),
        ]
        let tacos: [(String, String?, String, Bool)] = [
            ("Ground beef", "1 lb", "MEAT", false),
            ("Corn tortillas", "12", "BAKERY", false),
            ("Cilantro", "1 bunch", "PRODUCE", false),
            ("White onion", "1", "PRODUCE", false),
            ("Limes", "4", "PRODUCE", true),
            ("Cotija cheese", "4 oz", "DAIRY", false),
        ]
        var nextId: Int64 = 1
        func items(_ rows: [(String, String?, String, Bool)], listId: Int64) -> [WatchGroceryItem] {
            rows.map { name, quantity, category, isChecked in
                defer { nextId += 1 }
                return WatchGroceryItem(
                    id: nextId, listId: listId, name: name, quantity: quantity, category: category,
                    isChecked: isChecked
                )
            }
        }
        return WatchSnapshot(lists: lists, items: items(weekly, listId: 1) + items(tacos, listId: 2))
    }()
}
#endif
