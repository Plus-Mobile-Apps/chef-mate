import ComposeApp
import SwiftUI

/// The sidebar's sections, published by the window so the menu bar can switch between them.
struct SidebarSections {
    let tabs: [BottomNavBlocTab]
    let select: (BottomNavBlocTab) -> Void
}

extension FocusedValues {
    @Entry var sidebarSections: SidebarSections?
    /// False while going back would close the tabs themselves (`tabsCoverOlderScreens`).
    @Entry var canGoBack: Bool?
}

/// The Go menu: back, and ⌘1…⌘5 for the sidebar sections in the user's order.
struct NavigationCommands: Commands {
    @FocusedValue(\.sidebarSections) private var sections
    @FocusedValue(\.canGoBack) private var canGoBack

    var body: some Commands {
        CommandMenu("Go") {
            Button("Back") { _ = RootBlocProvider.shared.back() }
                .keyboardShortcut("[", modifiers: .command)
                .disabled(canGoBack != true)
            if let sections {
                Divider()
                ForEach(Array(sections.tabs.enumerated()), id: \.element) { index, tab in
                    Button(tab.title) { sections.select(tab) }
                        .keyboardShortcut(KeyEquivalent(Character("\(index + 1)")), modifiers: .command)
                }
            }
        }
    }
}
