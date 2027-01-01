import SwiftUI

// The shared screens rely on iOS defaults for anything they don't style: borderless buttons, menus
// and fields, grouped forms, and sheets that fill their height. Mac defaults differ, so the shell
// sets the iOS ones at the root of each screen and sheet.

extension View {
    /// iOS defaults for buttons, menus, forms and text fields. An explicit style inside a screen still wins.
    func phoneDesign() -> some View {
        buttonStyle(PhoneButtonStyle())
            .menuStyle(.button)
            .menuIndicator(.hidden)
            .formStyle(.grouped)
            .textFieldStyle(.plain)
    }

    // These shadow SwiftUI's own versions, which take an `onDismiss`. A Mac sheet shrinks to its
    // content's minimum, and a list's minimum is nothing, so give each one a usable size.

    func sheet<Content: View>(
        isPresented: Binding<Bool>,
        @ViewBuilder content: @escaping () -> Content
    ) -> some View {
        sheet(isPresented: isPresented, onDismiss: nil) {
            content().frame(minWidth: 460, minHeight: 440).phoneDesign()
        }
    }

    func sheet<Item: Identifiable, Content: View>(
        item: Binding<Item?>,
        @ViewBuilder content: @escaping (Item) -> Content
    ) -> some View {
        sheet(item: item, onDismiss: nil) { value in
            content(value).frame(minWidth: 460, minHeight: 440).phoneDesign()
        }
    }
}

/// The iOS automatic button: just its label, tinted, and clickable across its whole frame.
private struct PhoneButtonStyle: ButtonStyle {
    @SwiftUI.Environment(\.isEnabled) private var isEnabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .foregroundStyle(configuration.role == .destructive ? Color.red : ChefTheme.primary)
            .contentShape(Rectangle())
            .opacity(!isEnabled ? 0.4 : configuration.isPressed ? 0.5 : 1)
    }
}

// Toolbar items inherit their screen's `phoneDesign`, but should look like every other Mac app's.
// Shadowing SwiftUI's types resets the styles without the shared screens having to know.

struct ToolbarItem<Content: View>: ToolbarContent {
    let placement: ToolbarItemPlacement
    let content: Content

    init(placement: ToolbarItemPlacement = .automatic, @ViewBuilder content: () -> Content) {
        self.placement = placement
        self.content = content()
    }

    var body: some ToolbarContent {
        SwiftUI.ToolbarItem(placement: placement) { content.macToolbarDesign() }
    }
}

struct ToolbarItemGroup<Content: View>: ToolbarContent {
    let placement: ToolbarItemPlacement
    let content: Content

    init(placement: ToolbarItemPlacement = .automatic, @ViewBuilder content: () -> Content) {
        self.placement = placement
        self.content = content()
    }

    var body: some ToolbarContent {
        SwiftUI.ToolbarItemGroup(placement: placement) { content.macToolbarDesign() }
    }
}

private extension View {
    func macToolbarDesign() -> some View {
        buttonStyle(.automatic)
            .menuStyle(.automatic)
            .menuIndicator(.automatic)
    }
}
