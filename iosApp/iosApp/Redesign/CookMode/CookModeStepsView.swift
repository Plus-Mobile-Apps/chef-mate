import SwiftUI
import ComposeApp

/// The step-by-step layout, mirroring the Android `StepsLayout`: one direction at a time in large
/// text with a "Step 3 of 9" progress bar, the ingredients that step mentions on a card under it,
/// and Back / Next at the bottom. Stepping past the last direction shows the Done screen. The
/// current step lives in the BLoC, so it survives switching recipes and reopening cook mode.
struct StepsBody: View {
    let state: CookModeBlocModel
    let lines: CookLines
    let bloc: CookModeBloc

    var body: some View {
        if state.isDone {
            DoneBody(state: state, bloc: bloc)
        } else {
            stepContent
        }
    }

    private var stepContent: some View {
        let stepCount = Int(state.stepCount)
        let current = Int(state.currentStep)
        let isLast = current == stepCount - 1
        return VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: ChefTheme.Spacing.small) {
                Text(String(format: ComposeStrings["cook_mode_step_progress"], Int64(current + 1), Int64(stepCount)))
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(ChefTheme.primary)
                    .accessibilityIdentifier("cookMode.stepProgress")
                ProgressView(value: Double(current + 1), total: Double(max(stepCount, 1)))
                    .accessibilityHidden(true)
            }
            .padding(.horizontal, ChefTheme.Spacing.normal)
            .padding(.vertical, ChefTheme.Spacing.small)

            ScrollView {
                VStack(alignment: .leading, spacing: ChefTheme.Spacing.large) {
                    if lines.directions.indices.contains(current) {
                        stepText(lines.directions[current])
                        // Durations in the step ("bake 25 minutes") become tap-to-start timers.
                        let durations = lines.directions[current].durations
                        if !durations.isEmpty {
                            StepTimerChips(
                                durations: durations,
                                stepIndex: current,
                                recipeId: lines.recipeId,
                                timers: lines.timers,
                                onTap: { lines.onStepTimer(current, $0) }
                            )
                        }
                    }
                    let matched = state.currentStepIngredients.map { Int($0.intValue) }
                        .filter { lines.ingredients.indices.contains($0) }
                    if !matched.isEmpty {
                        ingredientsCard(matched)
                    }
                }
                .padding(ChefTheme.Spacing.normal)
            }

            HStack(spacing: ChefTheme.Spacing.normal) {
                Button(action: bloc.onPreviousStepClicked) {
                    Text(ComposeStrings["cook_mode_step_back"]).frame(maxWidth: .infinity)
                }
                .buttonStyle(.bordered)
                .disabled(current == 0)
                .accessibilityIdentifier("cookMode.stepBack")
                Button(action: bloc.onNextStepClicked) {
                    Text(ComposeStrings[isLast ? "cook_mode_step_done" : "cook_mode_step_next"])
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
                .accessibilityIdentifier("cookMode.stepNext")
            }
            .controlSize(.large)
            .padding(.horizontal, ChefTheme.Spacing.normal)
            .padding(.vertical, ChefTheme.Spacing.small)
        }
        // A fresh step scrolls back to the top and animates in.
        .id(current)
        .transition(.opacity)
        .animation(.snappy, value: current)
    }

    @ViewBuilder
    private func stepText(_ line: RecipeTextLine) -> some View {
        Text(line.attributed)
            .modifier(CookLineText(textStyle: .title1))
            .fontWeight(line.isHeader ? .bold : nil)
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityIdentifier("cookMode.stepText")
    }

    /// The ingredients this step mentions; tap one to cross it off, as in the ingredient list.
    private func ingredientsCard(_ indexes: [Int]) -> some View {
        VStack(alignment: .leading, spacing: ChefTheme.Spacing.extraSmall) {
            Text(ComposeStrings["cook_mode_step_ingredients"])
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(ChefTheme.primary)
                .padding(.horizontal, ChefTheme.Spacing.normal)
                .padding(.bottom, ChefTheme.Spacing.extraSmall)
            ForEach(indexes, id: \.self) { index in
                IngredientLine(line: lines.ingredients[index], isCrossedOut: lines.crossedOut.contains(index)) {
                    lines.onIngredientToggled(index)
                }
                .modifier(CookLineText(textStyle: .title3))
            }
        }
        .padding(.vertical, ChefTheme.Spacing.normal)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color(.secondarySystemBackground), in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("cookMode.stepIngredients")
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
