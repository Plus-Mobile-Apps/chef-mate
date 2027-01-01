import SwiftUI

// iOS-only SwiftUI modifiers the shared screens apply. Those with a Mac equivalent map to it; the
// rest (on-screen keyboard hints, bar title sizes) have nothing to do here and do nothing.
// Compiled into ChefMateMac only.

enum NavigationBarTitleDisplayMode { case automatic, inline, large }

enum UIKeyboardType { case `default`, URL, emailAddress, numberPad, webSearch }

enum TextInputAutocapitalization { case never, words, sentences, characters }

/// The bars an iPhone screen can hide. On the Mac the window toolbar and sidebar stay put.
enum PhoneBar { case navigationBar, tabBar }

enum SearchDrawerDisplayMode { case automatic, always }

/// iPhone push and cover transitions. Mac sheets always use the system one.
enum PhoneTransition {
    case zoom

    static func zoom(sourceID: some Hashable, in namespace: Namespace.ID) -> PhoneTransition { .zoom }
}

/// The iOS tab bar, whose height shared screens clear when placing toasts. The sidebar takes none.
enum BottomNavView {
    static let tabBarHeight: CGFloat = 0
}

enum ListSectionSpacing { case compact, `default` }

extension View {
    func navigationBarTitleDisplayMode(_ mode: NavigationBarTitleDisplayMode) -> some View { self }

    func keyboardType(_ type: UIKeyboardType) -> some View { self }

    func textInputAutocapitalization(_ autocapitalization: TextInputAutocapitalization?) -> some View { self }

    func toolbar(_ visibility: Visibility, for bars: PhoneBar...) -> some View { self }

    func listSectionSpacing(_ spacing: ListSectionSpacing) -> some View { self }

    func statusBarHidden(_ hidden: Bool = true) -> some View { self }

    func navigationTransition(_ transition: PhoneTransition) -> some View { self }

    /// Mac windows have no swipe-back gesture to veto.
    func blocksSwipeBack(_ isBlocked: Bool = true) -> some View { self }

    /// A Mac window has no full-screen cover; a large sheet is the closest modal.
    func fullScreenCover<Content: View>(
        isPresented: Binding<Bool>,
        onDismiss: (() -> Void)? = nil,
        @ViewBuilder content: @escaping () -> Content
    ) -> some View {
        sheet(isPresented: isPresented, onDismiss: onDismiss) {
            content().frame(minWidth: 760, minHeight: 600).phoneDesign()
        }
    }

    func fullScreenCover<Item: Identifiable, Content: View>(
        item: Binding<Item?>,
        onDismiss: (() -> Void)? = nil,
        @ViewBuilder content: @escaping (Item) -> Content
    ) -> some View {
        sheet(item: item, onDismiss: onDismiss) { value in
            content(value).frame(minWidth: 760, minHeight: 600).phoneDesign()
        }
    }
}

extension ToolbarItemPlacement {
    static var topBarLeading: ToolbarItemPlacement { .navigation }
    static var topBarTrailing: ToolbarItemPlacement { .primaryAction }
    static var bottomBar: ToolbarItemPlacement { .primaryAction }
}

extension SearchFieldPlacement {
    static func navigationBarDrawer(displayMode: SearchDrawerDisplayMode) -> SearchFieldPlacement { .automatic }
}

extension ListStyle where Self == InsetListStyle {
    static var insetGrouped: InsetListStyle { .inset }
}

extension PickerStyle where Self == MenuPickerStyle {
    /// Macs have no wheel picker; a pop-up button is the equivalent.
    static var wheel: MenuPickerStyle { .menu }
}
