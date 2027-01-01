import SwiftUI
import ComposeApp

/// Entry point of the native SwiftUI redesign, shown instead of the Compose UI when the
/// Settings → Use legacy UI toggle is off (see `RootBlocProvider.useSwiftUiRedesign` and
/// docs/ios-swiftui-redesign.md).
///
/// Renders the Decompose root stack, with redesigned nested stacks flattened into it (see
/// `RootStackModel`), as one `NavigationStack`: the first entry is the stack's root (normally the
/// tab bar), every later entry is pushed. A modal root child (so far `AiChat`, `CookMode`) and everything above
/// it go into a full-screen cover with its own `NavigationStack` instead. Decompose stays the source
/// of truth — a native swipe-back or back button only asks the entry's owning BLoC to pop.
struct RedesignRootView: View {
    let appDelegate: AppDelegate
    @StateObject private var stack: RootStackModel
    @Namespace private var cookModeNamespace

    init(appDelegate: AppDelegate) {
        self.appDelegate = appDelegate
        _stack = StateObject(wrappedValue: RootStackModel(root: appDelegate.root))
    }

    var body: some View {
        let entries = stack.mainEntries
        if let base = entries.first {
            // A trailing sheet entry (e.g. the recipe book form) is presented over the stack
            // instead of pushed onto it, like the Android modal slide-up.
            let sheetEntry = entries.count > 1 && entries.last?.presentsAsSheet == true ? entries.last : nil
            let pushed = Array(entries.dropFirst().dropLast(sheetEntry == nil ? 0 : 1))
            let isModalShown = stack.modal != nil
            let path = Binding<[StackEntry]>(
                get: { pushed },
                set: { newPath in
                    // Only pops originate from SwiftUI; pushes always come from the BLoCs. The
                    // stack under a modal or sheet can't be popped from the UI while it is covered.
                    guard !isModalShown, sheetEntry == nil else { return }
                    stack.pop(count: pushed.count - newPath.count)
                }
            )
            let bottomNav = base.rootChild as? RootBlocChild.BottomNavigation
            Group {
                if let bottomNav {
                    BottomNavView(bloc: bottomNav.bloc, path: path)
                } else {
                    NavigationStack(path: path) {
                        StackEntryView(entry: base)
                            .navigationDestination(for: StackEntry.self) { StackEntryView(entry: $0) }
                    }
                }
            }
            // `item:` keeps the flow on screen while the sheet animates away after the BLoC closes it.
            .sheet(item: Binding(
                get: { stack.mealPlanner.map(ModalBloc.init) },
                set: { item in
                    // A swipe-down closes the whole add-meal flow, whichever step it was on.
                    if item == nil && stack.mealPlanner != nil { appDelegate.root.onBackClicked() }
                }
            )) { modal in
                MealPlannerSheet(bloc: modal.bloc)
            }
            .sheet(item: Binding(
                get: { sheetEntry },
                set: { newValue in
                    // A swipe-down dismisses natively; pop it through its BLoC. Skip if the BLoC
                    // already removed it (e.g. after Save), so nothing else gets popped.
                    if newValue == nil, let sheetEntry, stack.entries.last == sheetEntry { stack.pop(count: 1) }
                }
            )) { entry in
                NavigationStack {
                    StackEntryView(entry: entry)
                }
            }
            .globalHosts(
                toastService: RootBlocProvider.shared.toastService,
                reviewService: RootBlocProvider.shared.inAppReviewService,
                whatsNewService: RootBlocProvider.shared.whatsNewService,
                // Pushed entries hide the tab bar; only the bare tab content shows it.
                bottomInset: bottomNav != nil && pushed.isEmpty ? BottomNavView.tabBarHeight : 0,
                // A full-screen cover hides this overlay; the cover shows toasts itself.
                showsToasts: !isModalShown
            )
            .environment(\.cookModeTransition, cookModeNamespace)
            .fullScreenCover(item: Binding(
                get: { stack.modal },
                set: { item in
                    // Cook mode's zoom transition can be swiped down; close it through its BLoCs.
                    if item == nil, stack.modal != nil { stack.pop(count: stack.modalEntries.count) }
                }
            )) { modal in
                if modal.owner is RootBlocChild.CookMode {
                    // Zooms out of the "Continue cooking" button when it is on screen, and can be
                    // dragged down to close like the Android cook-mode sheet.
                    ModalStackView(stack: stack)
                        .toastOverlay(toastService: RootBlocProvider.shared.toastService)
                        .navigationTransition(.zoom(sourceID: CookModeTransition.sourceId, in: cookModeNamespace))
                } else {
                    ModalStackView(stack: stack)
                        .toastOverlay(toastService: RootBlocProvider.shared.toastService)
                }
            }
        }
    }

}
