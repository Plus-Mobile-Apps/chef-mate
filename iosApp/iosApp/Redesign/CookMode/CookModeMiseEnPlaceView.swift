import SwiftUI
import ComposeApp

/// Mise en place, the first part of the step-by-step walkthrough, mirroring the Compose
/// `MiseEnPlaceContent`: every ingredient in a list under a "Mise en place · 3 of 9" progress bar,
/// the one being gathered in a tinted card with big text (scaled to the chosen amount) and the
/// ones already gathered dimmed with a check. The steps that use the current ingredient sit inside
/// its card on iPhone and in a panel beside the list when wide. Back / Next move through the
/// ingredients, Next on the last one starts the first step, and "Skip to steps" jumps ahead.
/// Section headers ("For the sauce:") label the list but aren't stops.
struct MiseEnPlaceBody: View {
    let state: CookModeBlocModel
    let lines: CookLines
    let bloc: CookModeBloc
    /// Regular width (iPad) or a landscape iPhone: the steps using the ingredient go in a panel.
    let isWide: Bool

    private static let previousPeek: CGFloat = 48
    private static let maxWidth: CGFloat = 720
    private static let wideMaxWidth: CGFloat = 1120
    private static let contentSpace = "cookMode.prepList.content"

    @State private var position = ScrollPosition()
    /// Each ingredient row's top in the list's content, for scrolling it to the top.
    @State private var rowTops: [Int: CGFloat] = [:]

    /// Ingredient line indexes mise en place stops at, in order (every line but headers).
    private var prep: [Int] { state.prepIngredients.map { Int($0.intValue) } }
    private var current: Int { Int(state.prepIngredient) }
    private var currentPosition: Int { Int(state.prepPosition) }

    private var usedInSteps: [Int] {
        state.prepIngredientSteps.map { Int($0.intValue) }.filter { state.directionSteps.indices.contains($0) }
    }

    var body: some View {
        let count = prep.count
        VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: ChefTheme.Spacing.small) {
                HStack {
                    Text(String(format: ComposeStrings["cook_mode_prep_progress"], Int64(currentPosition + 1), Int64(count)))
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(ChefTheme.primary)
                        .accessibilityIdentifier("cookMode.prepProgress")
                    Spacer()
                    Button(ComposeStrings["cook_mode_prep_skip"], action: bloc.onSkipPrepClicked)
                        .font(.subheadline.weight(.semibold))
                        .accessibilityIdentifier("cookMode.prepSkip")
                }
                ProgressView(value: Double(currentPosition + 1), total: Double(max(count, 1)))
                    .accessibilityHidden(true)
            }
            .padding(.vertical, ChefTheme.Spacing.small)

            if isWide {
                // List : panel at 3 : 2, like Compose.
                GeometryReader { geo in
                    let spacing = ChefTheme.Spacing.large
                    let listWidth = (geo.size.width - spacing) * 0.6
                    HStack(alignment: .top, spacing: spacing) {
                        prepScroll(showUsedInInline: false)
                            .frame(width: listWidth)
                        usedInPanel
                            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                    }
                }
            } else {
                prepScroll(showUsedInInline: true)
            }

            StepNavBar(
                state: state,
                bloc: bloc,
                backEnabled: currentPosition > 0,
                nextLabel: ComposeStrings[currentPosition >= count - 1 ? "cook_mode_prep_start" : "cook_mode_step_next"]
            )
        }
        .padding(.horizontal, ChefTheme.Spacing.normal)
        .frame(maxWidth: isWide ? Self.wideMaxWidth : Self.maxWidth)
        .frame(maxWidth: .infinity)
    }

    private func prepScroll(showUsedInInline: Bool) -> some View {
        ScrollView {
            VStack(alignment: .leading, spacing: ChefTheme.Spacing.small) {
                ForEach(Array(lines.ingredients.enumerated()), id: \.offset) { index, line in
                    Group {
                        if let stop = prep.firstIndex(of: index) {
                            StepRow(
                                number: stop + 1,
                                line: line,
                                isCurrent: index == current,
                                isPast: stop < currentPosition,
                                identifier: "cookMode.prepIngredient",
                                onTap: { bloc.onPrepIngredientClicked(index: Int32(index)) }
                            ) {
                                if index == current && showUsedInInline {
                                    usedIn.padding(.top, ChefTheme.Spacing.normal)
                                }
                            }
                        } else {
                            // A section header: labels the ingredients under it, never a stop.
                            Text(line.attributed)
                                .font(.subheadline.bold())
                                .padding(.horizontal, ChefTheme.Spacing.normal)
                                .padding(.top, ChefTheme.Spacing.small)
                                .accessibilityAddTraits(.isHeader)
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
        .accessibilityIdentifier("cookMode.prepList")
        .onAppear { scroll(animated: false) }
        .onChange(of: current) { _, _ in scroll(animated: true) }
        .onChange(of: state.activeRecipe?.id) { _, _ in scroll(animated: false) }
    }

    /// Scrolls the current ingredient to the top, leaving `previousPeek` of the line before it in
    /// view (the first ingredient scrolls to the very top, headers above it included).
    private func scroll(animated: Bool) {
        // Deferred a frame so a fresh list has measured its rows (and the card has grown).
        DispatchQueue.main.async {
            let y = currentPosition == 0 ? 0 : max(0, (rowTops[current] ?? 0) - Self.previousPeek)
            if animated {
                withAnimation(.snappy) { position.scrollTo(y: y) }
            } else {
                position.scrollTo(y: y)
            }
        }
    }

    /// The steps that use the current ingredient, so the cook knows how to prep it.
    private var usedIn: some View {
        let steps = RecipeTextFormatter.shared.stepLines(steps: state.directionSteps)
        return VStack(alignment: .leading, spacing: ChefTheme.Spacing.small) {
            Text(ComposeStrings["cook_mode_prep_used_in"])
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(ChefTheme.primary)
            if usedInSteps.isEmpty {
                Text(ComposeStrings["cook_mode_prep_not_used"])
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
            }
            ForEach(usedInSteps, id: \.self) { stepIndex in
                VStack(alignment: .leading, spacing: 2) {
                    Text(String(format: ComposeStrings["cook_mode_prep_used_in_step"], Int64(stepIndex + 1)))
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(ChefTheme.primary)
                    if steps.indices.contains(stepIndex) {
                        Text(steps[stepIndex].attributed)
                            .font(.subheadline)
                            .lineLimit(3)
                    }
                }
                .accessibilityElement(children: .combine)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("cookMode.prepUsedIn")
    }

    /// Wide layout: the steps using the current ingredient beside the list, so they stay put while
    /// it scrolls. Hugs its content and scrolls only once it outgrows the list's height.
    private var usedInPanel: some View {
        ViewThatFits(in: .vertical) {
            usedIn.padding(ChefTheme.Spacing.normal)
            ScrollView { usedIn.padding(ChefTheme.Spacing.normal) }
        }
        .background(Color(.secondarySystemBackground), in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        .padding(.vertical, ChefTheme.Spacing.normal)
    }
}
