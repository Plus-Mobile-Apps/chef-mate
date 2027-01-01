import SwiftUI
import ComposeApp

/// The redesigned Cook Mode, mirroring the Android `CookModeScreen`. Presented as a full-screen
/// cover (see `RootStackModel.modalEntries`). The active recipe's ingredients and directions show in
/// one of three layouts the BLoC remembers: stacked (one list under pinned headers), split (swipeable
/// Ingredients / Directions pages on a portrait iPhone, two resizable columns on iPad or in
/// landscape) or step by step (one direction at a time, ending on a Done screen). A floating glass bar switches between the recipes being cooked and opens What's
/// Cooking; in landscape, like the Android compact-height layout, it gives way to a fork-and-knife
/// toolbar button so the recipe gets the full height.
///
/// Ingredient cross-offs and the current step live in the BLoC and are saved with each cooking
/// session, so they survive switching recipes and reopening cook mode. The highlighted step of the
/// list layouts is screen-local and resets when the active recipe changes.
struct CookModeView: View {
    let bloc: CookModeBloc
    @StateObject private var model: ObservedFlow<CookModeBlocModel>
    @State private var showFinishConfirm = false
    @State private var showWhatsCooking = false
    @State private var highlightedStep: Int?
    @State private var isLandscape = false
    @SwiftUI.Environment(\.horizontalSizeClass) private var sizeClass

    init(bloc: CookModeBloc) {
        self.bloc = bloc
        _model = StateObject(wrappedValue: ObservedFlow(bloc.state))
    }

    var body: some View {
        let state = model.value
        content(state)
            .navigationTitle(state.activeRecipe?.title ?? "")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { toolbar(state) }
            .safeAreaInset(edge: .top, spacing: 0) {
                CoachMarkBanner(activeId: state.activeCoachMark, onDismiss: { bloc.onCoachMarkDismissed(id: $0) })
            }
            // The timers float in the bottom-right corner, above the bar; as an inset so the lists
            // scroll clear of them. Step by step puts them in its Back / Next bar instead.
            .safeAreaInset(edge: .bottom, alignment: .trailing, spacing: 0) {
                if !Self.timersInStepBar(state) {
                    CookTimersButton(
                        timers: state.timers,
                        activeRecipeId: state.activeRecipe?.id,
                        onToggle: { bloc.onTimerClicked(id: $0) },
                        onDismiss: { bloc.onTimerDismissed(id: $0) },
                        onEdit: { bloc.onTimerEdited(id: $0, remainingMillis: $1) }
                    )
                    .padding(.horizontal, ChefTheme.Spacing.normal)
                    .padding(.bottom, ChefTheme.Spacing.small)
                }
            }
            .safeAreaInset(edge: .bottom, spacing: 0) {
                if !isLandscape {
                    CookingBar(
                        chips: state.activeSessions,
                        onWhatsCookingClicked: { showWhatsCooking = true },
                        onChipClicked: { bloc.onRecipeChipClicked(recipeId: $0) }
                    )
                }
            }
            .onGeometryChange(for: Bool.self) { $0.size.width > $0.size.height } action: { isLandscape = $0 }
            .tint(ChefTheme.primary)
            .sheet(isPresented: $showWhatsCooking) {
                WhatsCookingSheet(bloc: bloc.whatsCookingBloc, onDismiss: { showWhatsCooking = false })
                    .presentationDetents([.medium, .large])
                    .presentationDragIndicator(.visible)
            }
            .alert(ComposeStrings["cook_mode_finish_confirm_title"], isPresented: $showFinishConfirm) {
                Button(ComposeStrings["cook_mode_finish_confirm_button"], role: .destructive, action: bloc.onFinishClicked)
                Button(ComposeStrings["cook_mode_finish_cancel_button"], role: .cancel) {}
            } message: {
                Text(ComposeStrings["cook_mode_finish_confirm_message"])
            }
            .premiumUpsell(
                isPresented: Binding(
                    get: { model.value.showPremiumRequiredDialog },
                    set: { shown in
                        if !shown && model.current.showPremiumRequiredDialog { bloc.onPremiumRequiredDismissed() }
                    }
                )
            )
            .keepScreenOn(state.keepScreenOn)
            // Switching recipes clears the highlight; cross-offs and the step are the BLoC's.
            .onChange(of: state.activeRecipe?.id) {
                highlightedStep = nil
            }
            .animation(.snappy, value: state.activeCoachMark)
    }

    /// True while the step-by-step layout shows its Back / Next bar, which holds the timers button
    /// itself in place of the floating one.
    static func timersInStepBar(_ state: CookModeBlocModel) -> Bool {
        state.layoutMode == .steps && state.activeRecipe != nil && !state.isDone
    }

    // MARK: Body

    @ViewBuilder
    private func content(_ state: CookModeBlocModel) -> some View {
        if state.isLoading {
            VStack(spacing: ChefTheme.Spacing.normal) {
                ProgressView()
                Text(ComposeStrings["cook_mode_loading"])
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else if let recipe = state.activeRecipe {
            let formatter = RecipeTextFormatter.shared
            let lines = CookLines(
                ingredients: formatter.ingredientLines(recipe: recipe, scale: state.ingredientScale),
                directions: formatter.directionLines(recipe: recipe),
                crossedOut: Set(state.crossedOutIngredients.map(\.intValue)),
                onIngredientToggled: { bloc.onIngredientToggled(index: Int32($0)) },
                highlightedStep: $highlightedStep,
                recipeId: recipe.id,
                timers: state.timers,
                onStepTimer: { bloc.onStepTimerClicked(stepIndex: Int32($0), duration: $1) }
            )
            Group {
                switch state.layoutMode {
                case .stacked:
                    StackedBody(lines: lines)
                case .steps:
                    StepsBody(state: state, lines: lines, bloc: bloc, isWide: sizeClass == .regular || isLandscape)
                default:
                    if sizeClass == .regular || isLandscape {
                        SplitWideBody(lines: lines)
                    } else {
                        SplitCompactBody(lines: lines)
                    }
                }
            }
            .environment(\.cookTextStyle, CookTextStyle(scale: CGFloat(state.textScale), bold: state.boldText))
        } else {
            Text(ComposeStrings["cook_mode_no_active_recipe"])
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
    }

    // MARK: Toolbar

    @ToolbarContentBuilder
    private func toolbar(_ state: CookModeBlocModel) -> some ToolbarContent {
        ToolbarItem(placement: .cancellationAction) {
            Button { bloc.onCloseClicked() } label: {
                Label(ComposeStrings["cook_mode_close"], systemImage: "xmark")
            }
            .accessibilityIdentifier("cookMode.close")
        }
        if isLandscape {
            // The recipe switcher moves up here from the bottom bar, like the Android
            // compact-height header.
            ToolbarItem(placement: .topBarTrailing) {
                Button { showWhatsCooking = true } label: {
                    Label(ComposeStrings["cook_mode_whats_cooking"], systemImage: "fork.knife")
                }
            }
        }
        if sizeClass == .regular {
            // iPad has room for every control, like the Android tablet header.
            ToolbarItemGroup(placement: .topBarTrailing) {
                if state.activeRecipe != nil {
                    Button { bloc.onViewRecipeClicked() } label: {
                        Label(ComposeStrings["cook_mode_view_recipe"], systemImage: "book")
                    }
                }
                if state.showAiChat {
                    aiChatButton(state)
                }
                scaleMenu(state) {
                    Text(RecipeTextFormatter.shared.scaleLabel(factor: state.ingredientScale))
                }
                Menu {
                    textOptions(state)
                } label: {
                    Label(ComposeStrings["cook_mode_text_size"], systemImage: "textformat.size")
                }
                keepScreenOnButton(state)
                layoutButton(state)
            }
        } else {
            // Phone widths collapse everything but Finish behind one menu.
            ToolbarItem(placement: .topBarTrailing) {
                Menu {
                    if state.activeRecipe != nil {
                        Button { bloc.onViewRecipeClicked() } label: {
                            Label(ComposeStrings["cook_mode_view_recipe"], systemImage: "book")
                        }
                    }
                    if state.showAiChat {
                        aiChatButton(state)
                    }
                    scaleMenu(state) {
                        Label(
                            "\(ComposeStrings["cook_mode_scale_ingredients"]) (\(RecipeTextFormatter.shared.scaleLabel(factor: state.ingredientScale)))",
                            systemImage: "scalemass"
                        )
                    }
                    textOptions(state)
                    keepScreenOnButton(state)
                    layoutButton(state)
                } label: {
                    Label(ComposeStrings["cook_mode_more_options"], systemImage: "ellipsis")
                }
            }
        }
        ToolbarItem(placement: .confirmationAction) {
            Button { showFinishConfirm = true } label: {
                Label(ComposeStrings["cook_mode_finish"], systemImage: "checkmark")
            }
        }
    }

    /// Still tappable for a non-subscriber: the BLoC opens the premium upsell instead.
    private func aiChatButton(_ state: CookModeBlocModel) -> some View {
        Button { bloc.onAiChatClicked() } label: {
            Label(
                ComposeStrings[state.isSubscribed ? "cook_mode_ai_chat" : "cook_mode_ai_chat_premium"],
                systemImage: state.isSubscribed ? "sparkles" : "lock.fill"
            )
        }
    }

    /// The ingredient scale picker (½× through 4×), persisted per recipe by the BLoC.
    private func scaleMenu<L: View>(_ state: CookModeBlocModel, @ViewBuilder label: () -> L) -> some View {
        let formatter = RecipeTextFormatter.shared
        return Menu {
            Picker(
                ComposeStrings["cook_mode_scale_ingredients"],
                selection: Binding(get: { model.current.ingredientScale }, set: { bloc.onScaleChanged(scale: $0) })
            ) {
                ForEach(formatter.scaleOptions.map(\.doubleValue), id: \.self) { option in
                    Text(formatter.scaleLabel(factor: option)).tag(option)
                }
            }
        } label: {
            label()
        }
        .accessibilityLabel(ComposeStrings["cook_mode_scale_ingredients"])
        .accessibilityValue(formatter.scaleLabel(factor: state.ingredientScale))
    }

    /// The reading options: an A−/A+ stepper (a compact row of buttons inside a menu) and a bold text
    /// toggle. Both persist app-wide through the BLoC and only change the recipe lines.
    @ViewBuilder
    private func textOptions(_ state: CookModeBlocModel) -> some View {
        ControlGroup {
            Button { bloc.onTextSizeDecreased() } label: {
                Label(ComposeStrings["cook_mode_text_smaller"], systemImage: "textformat.size.smaller")
            }
            .disabled(!state.canDecreaseTextSize)
            Button { bloc.onTextSizeIncreased() } label: {
                Label(ComposeStrings["cook_mode_text_larger"], systemImage: "textformat.size.larger")
            }
            .disabled(!state.canIncreaseTextSize)
        } label: {
            Label(ComposeStrings["cook_mode_text_size"], systemImage: "textformat.size")
        }
        Toggle(
            isOn: Binding(get: { model.current.boldText }, set: { _ in bloc.onBoldTextToggled() })
        ) {
            Label(ComposeStrings["cook_mode_bold_text"], systemImage: "bold")
        }
    }

    private func keepScreenOnButton(_ state: CookModeBlocModel) -> some View {
        Button { bloc.onKeepScreenOnToggled() } label: {
            Label(
                ComposeStrings[state.keepScreenOn ? "cook_mode_allow_screen_off" : "cook_mode_keep_screen_on"],
                systemImage: state.keepScreenOn ? "sun.max.fill" : "moon.zzz"
            )
        }
    }

    /// The layout picker: a submenu of the layouts the bloc offers (step by step only with the
    /// `cook_mode_steps` flag on), with a checkmark on the current one.
    private func layoutButton(_ state: CookModeBlocModel) -> some View {
        Menu {
            Picker(
                ComposeStrings["cook_mode_layout"],
                selection: Binding(get: { model.current.layoutMode }, set: { bloc.onLayoutModeSelected(mode: $0) })
            ) {
                ForEach(state.layoutModes, id: \.self) { mode in
                    Label(Self.layoutLabel(mode), systemImage: Self.layoutIcon(mode)).tag(mode)
                }
            }
        } label: {
            Label(ComposeStrings["cook_mode_layout"], systemImage: Self.layoutIcon(state.layoutMode))
        }
        .accessibilityIdentifier("cookMode.layout")
    }

    private static func layoutLabel(_ mode: CookModeBlocLayoutMode) -> String {
        switch mode {
        case .stacked: ComposeStrings["cook_mode_layout_stacked"]
        case .steps: ComposeStrings["cook_mode_layout_steps"]
        default: ComposeStrings["cook_mode_layout_split"]
        }
    }

    private static func layoutIcon(_ mode: CookModeBlocLayoutMode) -> String {
        switch mode {
        case .stacked: "list.bullet"
        case .steps: "rectangle.stack"
        default: "rectangle.split.2x1"
        }
    }
}

// MARK: - Layouts

/// The active recipe's lines plus the screen-local cooking progress, shared by every layout.
struct CookLines {
    let ingredients: [RecipeTextLine]
    let directions: [RecipeTextLine]
    /// Indexes into `ingredients` the cook has struck out (the BLoC's, saved per session).
    let crossedOut: Set<Int>
    let onIngredientToggled: (Int) -> Void
    @Binding var highlightedStep: Int?
    let recipeId: Int64
    let timers: [CookTimer]
    let onStepTimer: (Int, StepDuration) -> Void

    var ingredientRows: some View {
        ForEach(Array(ingredients.enumerated()), id: \.offset) { index, line in
            IngredientLine(line: line, isCrossedOut: crossedOut.contains(index)) {
                onIngredientToggled(index)
            }
            .modifier(CookLineText())
        }
    }

    var directionRows: some View {
        ForEach(Array(directions.enumerated()), id: \.offset) { index, line in
            VStack(alignment: .leading, spacing: ChefTheme.Spacing.extraSmall) {
                DirectionLine(line: line, isHighlighted: highlightedStep == index) {
                    highlightedStep = highlightedStep == index ? nil : index
                }
                // Durations in the step ("bake 25 minutes") become tap-to-start timers.
                if !line.durations.isEmpty {
                    StepTimerChips(
                        durations: line.durations,
                        stepIndex: index,
                        recipeId: recipeId,
                        timers: timers,
                        onTap: { onStepTimer(index, $0) }
                    )
                    .padding(.horizontal, ChefTheme.Spacing.normal)
                }
            }
            .modifier(CookLineText())
        }
    }
}

/// Ingredients then directions in one scroll; the current section's header stays pinned.
private struct StackedBody: View {
    let lines: CookLines

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: ChefTheme.Spacing.extraSmall, pinnedViews: [.sectionHeaders]) {
                Section {
                    lines.ingredientRows
                } header: {
                    CookSectionHeader(title: ComposeStrings["cook_mode_ingredients"])
                }
                Section {
                    lines.directionRows
                } header: {
                    CookSectionHeader(title: ComposeStrings["cook_mode_directions"])
                }
            }
            .padding(.bottom, ChefTheme.Spacing.normal)
        }
        .pinnedHeaderEdgeEffect()
    }
}

// MARK: - Reading text style

/// The reader's Cook Mode text preferences: a multiplier on the body size and a bold toggle.
struct CookTextStyle: Equatable {
    var scale: CGFloat = 1
    var bold = false
}

extension EnvironmentValues {
    @Entry var cookTextStyle = CookTextStyle()
}

/// Sizes a recipe line at `scale` × `textStyle` (the body style by default), so it still follows
/// the system Dynamic Type setting and only the ingredient and direction lines grow (not headers or
/// the toolbar). Sub-section headers set their own font, which wins over this one.
struct CookLineText: ViewModifier {
    var textStyle: UIFont.TextStyle = .body
    @SwiftUI.Environment(\.cookTextStyle) private var style
    @SwiftUI.Environment(\.dynamicTypeSize) private var dynamicTypeSize

    func body(content: Content) -> some View {
        #if os(iOS)
        let traits = UITraitCollection(preferredContentSizeCategory: UIContentSizeCategory(dynamicTypeSize))
        let base = UIFont.preferredFont(forTextStyle: textStyle, compatibleWith: traits).pointSize
        #else
        // Mac text styles are sized for reading at a desk; cook mode is read from across the counter.
        let base = NSFont.preferredFont(forTextStyle: textStyle).pointSize * 1.3
        #endif
        return content.font(.system(size: base * style.scale, weight: style.bold ? .bold : .regular))
    }
}

/// iPhone split: a segmented control over swipeable Ingredients / Directions pages.
private struct SplitCompactBody: View {
    let lines: CookLines
    @State private var page = 0

    var body: some View {
        VStack(spacing: 0) {
            Picker("", selection: $page.animation()) {
                Text(ComposeStrings["cook_mode_ingredients"]).tag(0)
                Text(ComposeStrings["cook_mode_directions"]).tag(1)
            }
            .pickerStyle(.segmented)
            .labelsHidden()
            .padding(.horizontal, ChefTheme.Spacing.normal)
            .padding(.vertical, ChefTheme.Spacing.small)

            SwipePager(selection: $page, count: 2) { index in
                if index == 0 {
                    pageContent { lines.ingredientRows }
                } else {
                    pageContent { lines.directionRows }
                }
            }
        }
    }

    private func pageContent<Rows: View>(@ViewBuilder rows: () -> Rows) -> some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: ChefTheme.Spacing.extraSmall) {
                rows()
            }
            .padding(.vertical, ChefTheme.Spacing.small)
        }
    }
}

/// Wide split (iPad, or any landscape): ingredients and directions side by side, the divider draggable from 20% to 80%.
private struct SplitWideBody: View {
    let lines: CookLines
    @State private var ingredientsFraction: CGFloat = 0.5
    @State private var dragStartFraction: CGFloat?

    var body: some View {
        GeometryReader { geometry in
            let handleWidth: CGFloat = 16
            let available = max(geometry.size.width - handleWidth, 1)
            VStack(spacing: 0) {
                // One header row across both columns and the handle gap, so its bar material reaches
                // up behind the navigation bar unbroken and the divider starts below it.
                HStack(spacing: 0) {
                    CookSectionHeader(title: ComposeStrings["cook_mode_ingredients"], hasBackground: false)
                        .frame(width: available * ingredientsFraction)
                    Color.clear.frame(width: handleWidth)
                    CookSectionHeader(title: ComposeStrings["cook_mode_directions"], hasBackground: false)
                }
                .fixedSize(horizontal: false, vertical: true)
                .background(.bar)
                .overlay(alignment: .bottom) { Divider() }
                HStack(spacing: 0) {
                    column { lines.ingredientRows }
                        .frame(width: available * ingredientsFraction)
                    dragHandle(available: available)
                        .frame(width: handleWidth)
                    column { lines.directionRows }
                }
            }
        }
    }

    /// The headers sit above the scroll views rather than pinned inside them: two side-by-side
    /// scroll views under one navigation bar each draw their own edge effect, and in landscape lines
    /// still slipped past a pinned header into the bar behind the title. Here the lines stop at the
    /// header row.
    private func column<Rows: View>(@ViewBuilder rows: () -> Rows) -> some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: ChefTheme.Spacing.extraSmall) {
                rows()
            }
            .padding(.bottom, ChefTheme.Spacing.normal)
        }
    }

    private func dragHandle(available: CGFloat) -> some View {
        Capsule()
            .fill(Color(.separator))
            .frame(width: 4, height: 40)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .contentShape(Rectangle())
            .gesture(
                DragGesture()
                    .onChanged { value in
                        let start = dragStartFraction ?? ingredientsFraction
                        dragStartFraction = start
                        ingredientsFraction = min(max(start + value.translation.width / available, 0.2), 0.8)
                    }
                    .onEnded { _ in dragStartFraction = nil }
            )
            .accessibilityHidden(true)
    }
}

/// A pinned section header on the bar material, so lines scroll under it. `hasBackground: false`
/// leaves the material and divider to a containing row (the wide split's shared header).
private struct CookSectionHeader: View {
    let title: String
    var hasBackground = true

    var body: some View {
        let label = Text(title)
            .font(.headline)
            .foregroundStyle(ChefTheme.primary)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, ChefTheme.Spacing.normal)
            .padding(.vertical, 12)
            .accessibilityAddTraits(.isHeader)
        if hasBackground {
            label
                .background(.bar)
                .overlay(alignment: .bottom) { Divider() }
        } else {
            label
        }
    }
}

// MARK: - Chrome

/// The floating glass bar: What's Cooking, then a chip per recipe in cook mode, the active one
/// filled. Timers have their own button (`CookTimersButton`). The Android phone layout uses a peeking bottom sheet; iOS uses this bar on every size
/// and opens What's Cooking as a native sheet.
private struct CookingBar: View {
    let chips: [CookModeBlocModel.Chip]
    let onWhatsCookingClicked: () -> Void
    let onChipClicked: (Int64) -> Void

    var body: some View {
        HStack(spacing: ChefTheme.Spacing.extraSmall) {
            Button(action: onWhatsCookingClicked) {
                Image(systemName: "fork.knife")
                    .font(.title3)
                    .frame(width: 44, height: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .foregroundStyle(ChefTheme.primary)
            .accessibilityLabel(ComposeStrings["cook_mode_whats_cooking"])

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: ChefTheme.Spacing.small) {
                    ForEach(chips, id: \.recipeId) { chip in
                        Button { onChipClicked(chip.recipeId) } label: {
                            Text(chip.title)
                                .font(.subheadline.weight(.medium))
                                .lineLimit(1)
                                .frame(maxWidth: 200)
                                .padding(.horizontal, 12)
                                .padding(.vertical, 8)
                                .foregroundStyle(chip.isActive ? Color.white : Color.primary)
                                .background(
                                    chip.isActive ? AnyShapeStyle(ChefTheme.primary) : AnyShapeStyle(Color(.tertiarySystemFill)),
                                    in: Capsule()
                                )
                        }
                        .buttonStyle(.plain)
                        .accessibilityAddTraits(chip.isActive ? .isSelected : [])
                    }
                }
                .padding(.trailing, ChefTheme.Spacing.small)
            }
            .scrollClipDisabled()
            .clipShape(Capsule())
        }
        .padding(.leading, 6)
        .padding(.vertical, 6)
        .chefGlass()
        .padding(.horizontal, ChefTheme.Spacing.normal)
        .padding(.bottom, ChefTheme.Spacing.small)
    }
}

/// The first-run coach marks for the header controls, as a dismissible glass callout under the
/// navigation bar (on iPhone those controls sit in the overflow menu, so there is no single button
/// to point at).
private struct CoachMarkBanner: View {
    let activeId: String?
    let onDismiss: (String) -> Void

    var body: some View {
        if let id = activeId, let message = Self.message(for: id) {
            HStack(alignment: .top, spacing: 12) {
                Image(systemName: "lightbulb")
                    .foregroundStyle(ChefTheme.primary)
                Text(message)
                    .font(.subheadline)
                    .frame(maxWidth: .infinity, alignment: .leading)
                Button { onDismiss(id) } label: {
                    Image(systemName: "xmark")
                        .font(.footnote.weight(.semibold))
                        .foregroundStyle(.secondary)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(ComposeStrings["coach_mark_dismiss"])
            }
            .padding(12)
            .chefGlass(in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            .padding(.horizontal, ChefTheme.Spacing.normal)
            .padding(.vertical, ChefTheme.Spacing.small)
            .transition(.move(edge: .top).combined(with: .opacity))
            .onTapGesture { onDismiss(id) }
        }
    }

    private static func message(for id: String) -> String? {
        switch id {
        case CoachMarkId.shared.COOK_MODE_KEEP_SCREEN_ON: ComposeStrings["cook_mode_keep_screen_on_onboarding"]
        case CoachMarkId.shared.COOK_MODE_LAYOUT: ComposeStrings["cook_mode_layout_onboarding"]
        default: nil
        }
    }
}

private extension View {
    /// Lines scrolled past a pinned section header keep going up under the navigation bar. The
    /// default soft edge effect barely fades them, which is most visible in landscape where the bar
    /// is short, so they clash with the title. The hard style gives the bar an opaque backing, as
    /// Apple recommends for content with pinned headers.
    @ViewBuilder
    func pinnedHeaderEdgeEffect() -> some View {
        if #available(iOS 26.0, macOS 26.0, *) {
            scrollEdgeEffectStyle(.hard, for: .top)
        } else {
            self
        }
    }
}

#if os(iOS)
extension View {
    /// Keeps the display awake while this view is on screen and `enabled` is true — the native
    /// counterpart of Compose's `KeepScreenOn()`.
    func keepScreenOn(_ enabled: Bool) -> some View {
        onAppear { UIApplication.shared.isIdleTimerDisabled = enabled }
            .onChange(of: enabled) { _, on in UIApplication.shared.isIdleTimerDisabled = on }
            .onDisappear { UIApplication.shared.isIdleTimerDisabled = false }
    }
}
#endif
