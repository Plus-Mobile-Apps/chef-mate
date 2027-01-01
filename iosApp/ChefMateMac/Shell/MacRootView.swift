import ComposeApp
import SwiftUI

/// The Mac window: the same flattened Decompose stack the iOS `RedesignRootView` renders
/// (`RootStackModel`), laid out as a sidebar and a detail column instead of a tab bar.
struct MacRootView: View {
    let root: RootBloc
    @StateObject private var stack: RootStackModel

    init(root: RootBloc) {
        self.root = root
        _stack = StateObject(wrappedValue: RootStackModel(root: root))
    }

    var body: some View {
        content
            .tint(ChefTheme.primary)
            .focusedSceneValue(\.canGoBack, !stack.tabsCoverOlderScreens)
            .sheet(item: Binding(
                get: { stack.mealPlanner.map(ModalBloc.init) },
                set: { if $0 == nil && stack.mealPlanner != nil { root.onBackClicked() } }
            ), onDismiss: nil) { modal in
                MealPlannerSheet(bloc: modal.bloc)
                    .frame(minWidth: 520, minHeight: 560)
                    .phoneDesign()
            }
            .sheet(item: Binding(
                get: { sheetEntry },
                // Skip the pop if the BLoC already removed the entry (e.g. after Save).
                set: { if $0 == nil, let sheetEntry, stack.entries.last == sheetEntry { stack.pop(count: 1) } }
            )) { entry in
                NavigationStack { StackEntryView(entry: entry) }
            }
            .globalHosts(
                toastService: RootBlocProvider.shared.toastService,
                reviewService: RootBlocProvider.shared.inAppReviewService,
                whatsNewService: RootBlocProvider.shared.whatsNewService,
                bottomInset: 0
            )
    }

    /// A trailing entry that presents over the stack instead of being pushed.
    private var sheetEntry: StackEntry? {
        let entries = stack.shownEntries
        return entries.count > 1 && entries.last?.presentsAsSheet == true ? entries.last : nil
    }

    @ViewBuilder
    private var content: some View {
        if stack.modal != nil {
            // Cook mode and AI chat take over the window, as they take over the screen on iOS. They
            // replace the split view rather than covering it, so its toolbar items go away too.
            ModalStackView(stack: stack)
                .phoneDesign()
        } else if let base = stack.shownEntries.first {
            if let bottomNav = base.rootChild as? RootBlocChild.BottomNavigation {
                MacSplitView(bloc: bottomNav.bloc, stack: stack, path: path)
            } else {
                NavigationStack(path: path) {
                    StackEntryView(entry: base)
                        .phoneDesign()
                        .navigationDestination(for: StackEntry.self) { StackEntryView(entry: $0).phoneDesign() }
                }
            }
        }
    }

    private var path: Binding<[StackEntry]> {
        let pushed = Array(stack.shownEntries.dropFirst().dropLast(sheetEntry == nil ? 0 : 1))
        return Binding(
            get: { pushed },
            set: { newPath in
                // Only pops originate here; pushes always come from the BLoCs.
                guard stack.modal == nil, sheetEntry == nil else { return }
                stack.pop(count: pushed.count - newPath.count)
            }
        )
    }
}

/// The app's tabs as a sidebar, with the selected tab's screens in the detail column.
private struct MacSplitView: View {
    let bloc: BottomNavBloc
    let stack: RootStackModel
    @Binding var path: [StackEntry]
    @StateObject private var model: ObservedFlow<BottomNavBlocModel>
    @StateObject private var content: ObservedValue<ChildStack<AnyObject, BottomNavBlocChild>>

    init(bloc: BottomNavBloc, stack: RootStackModel, path: Binding<[StackEntry]>) {
        self.bloc = bloc
        self.stack = stack
        _path = path
        _model = StateObject(wrappedValue: ObservedFlow(bloc.state))
        _content = StateObject(wrappedValue: ObservedValue(bloc.content))
    }

    var body: some View {
        NavigationSplitView {
            List(selection: Binding(get: { model.current.selectedTab }, set: { if let tab = $0 { select(tab) } })) {
                ForEach(model.value.tabs, id: \.self) { tab in
                    Label(tab.title, systemImage: tab.systemImage)
                        .badge(tab == .settings ? Int(model.value.notificationCount) : 0)
                        .tag(tab)
                }
            }
            .navigationSplitViewColumnWidth(min: 160, ideal: 190, max: 260)
        } detail: {
            NavigationStack(path: $path) {
                TabChildView(child: content.value.active.instance)
                    .phoneDesign()
                    .id(model.value.selectedTab)
                    .navigationDestination(for: StackEntry.self) { StackEntryView(entry: $0).phoneDesign() }
            }
        }
        .focusedSceneValue(\.sidebarSections, SidebarSections(tabs: model.value.tabs, select: select))
    }

    /// The sidebar stays visible over pushed screens (the iOS tab bar doesn't), so choosing a tab
    /// first closes them, one at a time: a screen that asks before closing, like a recipe with
    /// unsaved edits, stops here with its prompt showing and the tab unchanged.
    private func select(_ tab: BottomNavBlocTab) {
        while stack.shownEntries.count > 1 {
            let count = stack.shownEntries.count
            stack.pop(count: 1)
            if stack.shownEntries.count >= count { return }
        }
        bloc.onTabSelected(tab: tab)
    }
}

extension RootStackModel {
    /// The main entries the window shows: the tabs and what is pushed over them. Opening a link can
    /// bring the tabs in front of screens that were already open (`RootBlocImpl.handleSharedUrl`);
    /// those stay in the stack underneath, but the sidebar must never be nested inside one of them.
    var shownEntries: [StackEntry] {
        let entries = mainEntries
        let tabs = entries.lastIndex { $0.rootChild is RootBlocChild.BottomNavigation }
        return Array(entries[(tabs ?? 0)...])
    }

    /// Whether the tabs are frontmost with older screens underneath. Going back from here would
    /// close the tabs, which is right for a phone's back button but would strand a Mac window.
    var tabsCoverOlderScreens: Bool {
        modal == nil && mealPlanner == nil && shownEntries.count == 1 && mainEntries.count > 1
    }
}
