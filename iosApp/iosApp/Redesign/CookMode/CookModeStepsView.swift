import SwiftUI
import ComposeApp

/// The step-by-step layout, mirroring the Compose `StepsLayout`. It opens on mise en place
/// (`MiseEnPlaceBody`), the ingredients one at a time, and then shows every direction step in a
/// scrolling list under a "Step 3 of 9" progress bar, the current step in a tinted card with big
/// text and the steps already cooked dimmed with a check. Tapping a step jumps to it, and Back /
/// Next move the highlight, scrolling it into view with a sliver of the previous step above it.
/// The ingredients the current step mentions sit inside its card on iPhone and in a panel beside
/// the list when wide. Stepping past the last direction shows the Done screen. The current step
/// lives in the BLoC, so it survives switching recipes and reopening cook mode.
struct StepsBody: View {
    let state: CookModeBlocModel
    let lines: CookLines
    let bloc: CookModeBloc
    /// Regular width (iPad) or a landscape iPhone: ingredients go in a side panel.
    let isWide: Bool

    var body: some View {
        Group {
            if state.isPrepping {
                MiseEnPlaceBody(state: state, lines: lines, bloc: bloc, isWide: isWide)
            } else if state.isDone {
                DoneBody(state: state, bloc: bloc)
            } else {
                StepList(state: state, lines: lines, bloc: bloc, isWide: isWide)
            }
        }
        // Hands-free: "next", "back" and "skip" move the walkthrough, Done screen included.
        .background {
            if state.voiceControl {
                ListenForVoiceCommands(
                    onCommand: { bloc.onVoiceCommand(command: $0) },
                    onAccessLost: { bloc.onVoiceControlChanged(enabled: false) }
                )
            }
        }
    }
}

private struct StepList: View {
    let state: CookModeBlocModel
    let lines: CookLines
    let bloc: CookModeBloc
    let isWide: Bool

    /// How much of the previous step stays in view above the current one after scrolling to it.
    private static let previousStepPeek: CGFloat = 48
    /// Widest the list grows on its own (phone) and beside the panel (tablet), for line length.
    private static let maxWidth: CGFloat = 720
    private static let wideMaxWidth: CGFloat = 1120
    private static let contentSpace = "cookMode.stepList.content"

    @State private var position = ScrollPosition()
    /// Each step row's top in the list's content, for scrolling a step to the top.
    @State private var rowTops: [Int: CGFloat] = [:]

    private var steps: [RecipeTextLine] {
        RecipeTextFormatter.shared.stepLines(steps: state.directionSteps)
    }

    /// The current step's matched ingredients, guarded against a stale index.
    private var matched: [Int] {
        state.currentStepIngredients.map { Int($0.intValue) }.filter { lines.ingredients.indices.contains($0) }
    }

    var body: some View {
        let stepCount = Int(state.stepCount)
        let current = Int(state.currentStep)
        let isLast = current == stepCount - 1
        VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: ChefTheme.Spacing.small) {
                Text(String(format: ComposeStrings["cook_mode_step_progress"], Int64(current + 1), Int64(stepCount)))
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(ChefTheme.primary)
                    .accessibilityIdentifier("cookMode.stepProgress")
                ProgressView(value: Double(current + 1), total: Double(max(stepCount, 1)))
                    .accessibilityHidden(true)
            }
            .padding(.vertical, ChefTheme.Spacing.small)

            if isWide {
                // List : panel at 3 : 2, like Compose.
                GeometryReader { geo in
                    let spacing = ChefTheme.Spacing.large
                    let listWidth = (geo.size.width - spacing) * 0.6
                    HStack(alignment: .top, spacing: spacing) {
                        stepScroll(current: current, showIngredientsInline: false)
                            .frame(width: listWidth)
                        ingredientsPanel
                            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                    }
                }
            } else {
                stepScroll(current: current, showIngredientsInline: true)
            }

            StepNavBar(
                state: state,
                bloc: bloc,
                // From the first step, Back reopens mise en place.
                backEnabled: current > 0 || state.prepIngredients.count > 0,
                nextLabel: ComposeStrings[isLast ? "cook_mode_step_done" : "cook_mode_step_next"]
            )
        }
        .padding(.horizontal, ChefTheme.Spacing.normal)
        .frame(maxWidth: isWide ? Self.wideMaxWidth : Self.maxWidth)
        .frame(maxWidth: .infinity)
    }

    private func stepScroll(current: Int, showIngredientsInline: Bool) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: ChefTheme.Spacing.small) {
                ForEach(Array(steps.enumerated()), id: \.offset) { index, line in
                    StepRow(
                        number: index + 1,
                        line: line,
                        isCurrent: index == current,
                        isPast: index < current,
                        onTap: { bloc.onStepClicked(index: Int32(index)) }
                    ) {
                        // Durations in the step ("bake 25 minutes") become tap-to-start timers.
                        if !line.durations.isEmpty {
                            StepTimerChips(
                                durations: line.durations,
                                stepIndex: index,
                                recipeId: lines.recipeId,
                                timers: lines.timers,
                                onTap: { lines.onStepTimer(index, $0) }
                            )
                            .padding(.top, ChefTheme.Spacing.small)
                        }
                        if index == current && showIngredientsInline && !matched.isEmpty {
                            stepIngredients
                                .padding(.top, ChefTheme.Spacing.normal)
                        }
                    }
                    .onGeometryChange(for: CGFloat.self) { $0.frame(in: .named(Self.contentSpace)).minY } action: {
                        rowTops[index] = $0
                    }
                }
            }
            .padding(.vertical, ChefTheme.Spacing.normal)
            .coordinateSpace(.named(Self.contentSpace))
        }
        .scrollPosition($position)
        .accessibilityIdentifier("cookMode.stepList")
        .onAppear { scroll(to: current, animated: false) }
        .onChange(of: current) { _, step in scroll(to: step, animated: true) }
        .onChange(of: state.activeRecipe?.id) { _, _ in scroll(to: current, animated: false) }
    }

    /// Scrolls `step` to the top, leaving `previousStepPeek` of the step before it in view (the
    /// first step scrolls to the very top). The scroll view clamps at the end of the list.
    private func scroll(to step: Int, animated: Bool) {
        // Deferred a frame so a fresh list has measured its rows (and a step's card has grown).
        DispatchQueue.main.async {
            let y = step == 0 ? 0 : max(0, (rowTops[step] ?? 0) - Self.previousStepPeek)
            if animated {
                withAnimation(.snappy) { position.scrollTo(y: y) }
            } else {
                position.scrollTo(y: y)
            }
        }
    }

    /// The ingredients this step mentions; tap one to cross it off, as in the ingredient list.
    private var stepIngredients: some View {
        VStack(alignment: .leading, spacing: ChefTheme.Spacing.extraSmall) {
            ingredientsTitle
            ForEach(matched, id: \.self) { index in
                StepIngredientLine(line: lines.ingredients[index], isCrossedOut: lines.crossedOut.contains(index)) {
                    lines.onIngredientToggled(index)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("cookMode.stepIngredients")
    }

    private var ingredientsTitle: some View {
        Text(ComposeStrings["cook_mode_step_ingredients"])
            .font(.subheadline.weight(.semibold))
            .foregroundStyle(ChefTheme.primary)
    }

    /// Wide layout: the current step's ingredients beside the list, so they stay put while it
    /// scrolls. Hugs its content and scrolls only once it outgrows the list's height.
    private var ingredientsPanel: some View {
        ViewThatFits(in: .vertical) {
            panelContent
            ScrollView { panelContent }
        }
        .background(Color(.secondarySystemBackground), in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        .padding(.vertical, ChefTheme.Spacing.normal)
    }

    private var panelContent: some View {
        Group {
            if matched.isEmpty {
                VStack(alignment: .leading, spacing: ChefTheme.Spacing.small) {
                    ingredientsTitle
                    Text(ComposeStrings["cook_mode_step_no_ingredients"])
                        .font(.subheadline)
                        .foregroundStyle(.secondary)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            } else {
                stepIngredients
            }
        }
        .padding(ChefTheme.Spacing.normal)
    }
}

/// Back and Next under the walkthrough's list, between the voice control toggle and the timers
/// button.
struct StepNavBar: View {
    let state: CookModeBlocModel
    let bloc: CookModeBloc
    let backEnabled: Bool
    let nextLabel: String

    var body: some View {
        HStack(spacing: ChefTheme.Spacing.small) {
            VoiceControlButton(isOn: state.voiceControl) { bloc.onVoiceControlChanged(enabled: $0) }
            Button(action: bloc.onPreviousStepClicked) {
                Text(ComposeStrings["cook_mode_step_back"]).frame(maxWidth: .infinity)
            }
            .buttonStyle(.bordered)
            .disabled(!backEnabled)
            .accessibilityIdentifier("cookMode.stepBack")
            Button(action: bloc.onNextStepClicked) {
                Text(nextLabel).frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent)
            .accessibilityIdentifier("cookMode.stepNext")
            // The timers share this bar rather than floating over the list.
            CookTimersButton(
                timers: state.timers,
                activeRecipeId: state.activeRecipe?.id,
                onToggle: { bloc.onTimerClicked(id: $0) },
                onDismiss: { bloc.onTimerDismissed(id: $0) },
                onEdit: { bloc.onTimerEdited(id: $0, remainingMillis: $1) },
                inline: true
            )
            .fixedSize()
        }
        .controlSize(.large)
        .padding(.vertical, ChefTheme.Spacing.small)
    }
}

/// A matched ingredient in the step card or panel: tap to cross it off. Unlike the list's
/// `IngredientLine` it has no side padding, so it lines up with the "For this step" title.
private struct StepIngredientLine: View {
    let line: RecipeTextLine
    let isCrossedOut: Bool
    let onTap: () -> Void

    var body: some View {
        Text(line.attributed)
            .modifier(CookLineText(textStyle: .title3))
            .strikethrough(isCrossedOut)
            .foregroundStyle(isCrossedOut ? .secondary : .primary)
            .fixedSize(horizontal: false, vertical: true)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.vertical, ChefTheme.Spacing.extraSmall)
            .contentShape(Rectangle())
            .onTapGesture(perform: onTap)
            .accessibilityAddTraits(.isButton)
            .accessibilityValue(isCrossedOut ? "Crossed off" : "")
    }
}

/// One step in the list: a numbered badge (a check once cooked) and the step text. The current
/// step gets a tinted card and big text; the others stay small and dimmed, and tapping one jumps
/// to it. Mise en place lists its ingredients with it too.
struct StepRow<Extra: View>: View {
    let number: Int
    let line: RecipeTextLine
    let isCurrent: Bool
    let isPast: Bool
    var identifier = "cookMode.step"
    let onTap: () -> Void
    @ViewBuilder let extra: () -> Extra

    var body: some View {
        HStack(alignment: .top, spacing: ChefTheme.Spacing.normal) {
            badge
            VStack(alignment: .leading, spacing: 0) {
                if isCurrent {
                    Text(line.attributed)
                        .modifier(CookLineText(textStyle: .title2))
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .accessibilityIdentifier("\(identifier)Text")
                } else {
                    Text(line.attributed)
                        .modifier(CookLineText())
                        .foregroundStyle(isPast ? AnyShapeStyle(.tertiary) : AnyShapeStyle(.secondary))
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
                extra()
            }
        }
        .padding(ChefTheme.Spacing.normal)
        .background(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .fill(isCurrent ? ChefTheme.primary.opacity(0.14) : Color.clear)
        )
        .contentShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .onTapGesture { if !isCurrent { onTap() } }
        .accessibilityElement(children: .contain)
        .accessibilityAddTraits(isCurrent ? .isSelected : .isButton)
        .accessibilityIdentifier("\(identifier).\(number - 1)")
        .animation(.snappy, value: isCurrent)
    }

    private var badge: some View {
        ZStack {
            Circle().fill(isCurrent ? ChefTheme.primary : Color(.tertiarySystemFill))
            if isPast {
                Image(systemName: "checkmark")
                    .font(.footnote.weight(.bold))
                    .foregroundStyle(ChefTheme.primary)
            } else {
                Text("\(number)")
                    .font(.subheadline.weight(.bold))
                    .foregroundStyle(isCurrent ? ChefTheme.onPrimary : .secondary)
            }
        }
        .frame(width: 32, height: 32)
        .accessibilityHidden(true)
    }
}

/// Shown after the last step: rate the recipe, add a note to its description, then Finish (which
/// ends this recipe's session and closes cook mode when nothing else is cooking). Back returns to
/// the last step.
private struct DoneBody: View {
    let state: CookModeBlocModel
    let bloc: CookModeBloc
    @State private var note = ""
    @FocusState private var isNoteFocused: Bool

    var body: some View {
        ScrollView {
            VStack(spacing: ChefTheme.Spacing.large) {
                Image(systemName: "checkmark.circle.fill")
                    .font(.system(size: 64))
                    .foregroundStyle(ChefTheme.primary)
                    .accessibilityHidden(true)
                VStack(spacing: ChefTheme.Spacing.small) {
                    Text(ComposeStrings["cook_mode_done_title"])
                        .font(.largeTitle.bold())
                        .accessibilityAddTraits(.isHeader)
                    Text(ComposeStrings["cook_mode_done_message"])
                        .foregroundStyle(.secondary)
                }
                starRating
                noteField
                Button(action: bloc.onFinishRecipeClicked) {
                    Text(ComposeStrings["cook_mode_done_finish"]).frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.large)
                .accessibilityIdentifier("cookMode.doneFinish")
                Button(ComposeStrings["cook_mode_step_back"], action: bloc.onPreviousStepClicked)
            }
            .frame(maxWidth: 520)
            .frame(maxWidth: .infinity)
            .padding(ChefTheme.Spacing.normal)
        }
        .scrollDismissesKeyboard(.interactively)
        .accessibilityIdentifier("cookMode.done")
    }

    private var starRating: some View {
        let rating = state.activeRecipe?.starRating?.intValue ?? 0
        return HStack(spacing: ChefTheme.Spacing.small) {
            ForEach(1...5, id: \.self) { star in
                Button { bloc.onRatingChanged(stars: Int32(star)) } label: {
                    Image(systemName: star <= rating ? "star.fill" : "star")
                        .font(.largeTitle)
                        .foregroundStyle(star <= rating ? ChefTheme.primary : Color.secondary.opacity(0.5))
                        .frame(minWidth: 48, minHeight: 48)
                }
                .buttonStyle(.borderless)
                .accessibilityLabel(String(format: ComposeStrings["cook_mode_done_star"], Int64(star)))
                .accessibilityAddTraits(star == rating ? .isSelected : [])
            }
        }
    }

    /// Once saved, the field gives way to a confirmation, like Android.
    @ViewBuilder
    private var noteField: some View {
        if state.isNoteSaved {
            Label(ComposeStrings["cook_mode_done_note_saved"], systemImage: "checkmark")
                .foregroundStyle(.secondary)
        } else {
            VStack(alignment: .leading, spacing: ChefTheme.Spacing.small) {
                Text(ComposeStrings["cook_mode_done_note_label"])
                    .font(.subheadline.weight(.semibold))
                TextField(ComposeStrings["cook_mode_done_note_placeholder"], text: $note, axis: .vertical)
                    .lineLimit(3...6)
                    .focused($isNoteFocused)
                    .padding(12)
                    .background(Color(.secondarySystemBackground), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .accessibilityIdentifier("cookMode.doneNote")
                Button(ComposeStrings["cook_mode_done_note_save"]) {
                    isNoteFocused = false
                    bloc.onNoteSaved(note: note)
                }
                .buttonStyle(.bordered)
                .disabled(note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                .frame(maxWidth: .infinity, alignment: .trailing)
            }
        }
    }
}
