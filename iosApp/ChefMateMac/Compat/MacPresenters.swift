import AppKit
import ComposeApp
import SwiftUI

// Mac versions of the iOS app's UIKit-backed presenters, under the names the shared screens call.

/// A web page to open. The Mac app hands links to the default browser rather than an in-app sheet.
struct WebPage: Identifiable {
    let url: URL
    var id: URL { url }
}

extension View {
    func safariSheet(item: Binding<WebPage?>) -> some View {
        onChange(of: item.wrappedValue?.url) { _, url in
            guard let url else { return }
            NSWorkspace.shared.open(url)
            item.wrappedValue = nil
        }
    }

    /// The premium gate. purchases-kmp has no macOS build, so there is nothing to subscribe to here:
    /// this shows the shared "subscribe on your phone" message; a subscription follows the account.
    func premiumUpsell(
        isPresented: Binding<Bool>,
        messageKey: String = "premium_required_message"
    ) -> some View {
        alert(ComposeStrings["premium_required_title"], isPresented: isPresented) {
            Button(ComposeStrings["premium_paywall_unavailable_confirm"], role: .cancel) {}
        } message: {
            Text(ComposeStrings[messageKey] + "\n\n" + ComposeStrings["premium_paywall_unavailable_message"])
        }
    }

    /// Keeps the display awake while this view is on screen and `enabled` is true.
    func keepScreenOn(_ enabled: Bool) -> some View {
        modifier(KeepDisplayAwake(enabled: enabled))
    }
}

private struct KeepDisplayAwake: ViewModifier {
    let enabled: Bool
    @State private var activity: NSObjectProtocol?

    func body(content: Content) -> some View {
        content
            .onAppear { update(enabled) }
            .onChange(of: enabled) { _, on in update(on) }
            .onDisappear { update(false) }
    }

    private func update(_ on: Bool) {
        if on, activity == nil {
            activity = ProcessInfo.processInfo.beginActivity(
                options: [.idleDisplaySleepDisabled, .userInitiated],
                reason: "Cooking from a recipe"
            )
        } else if !on, let activity {
            ProcessInfo.processInfo.endActivity(activity)
            self.activity = nil
        }
    }
}

enum SharePresenter {
    /// Shows the share menu at the top of the front window.
    static func share(_ text: String) {
        guard let view = NSApp.keyWindow?.contentView else { return }
        let item: Any = URL(string: text).flatMap { $0.scheme == nil ? nil : $0 } ?? text
        let anchor = NSRect(x: view.bounds.midX, y: view.isFlipped ? 0 : view.bounds.maxY, width: 1, height: 1)
        NSSharingServicePicker(items: [item]).show(relativeTo: anchor, of: view, preferredEdge: .minY)
    }
}

/// Stands in for a screen that only exists in Compose, which the Mac app doesn't host. Every screen
/// has a SwiftUI version today, so this shows only if a new one is added without it.
struct ComposeScreenHost: View {
    let screen: PublicComposeScreen
    var edges: Edge.Set = .all

    var body: some View {
        ContentUnavailableView("Not available on Mac yet", systemImage: "macbook")
    }
}
