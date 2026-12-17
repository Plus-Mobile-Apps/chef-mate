import SwiftUI
import ComposeApp

/// Every Cook Mode timer behind one button, mirroring the Compose `CookTimersButton`. The button
/// shows the most urgent timer (done first, then the soonest to end) and a count of the rest; it
/// opens a popover listing them all, where a row's tap pauses or resumes it, the pencil sets a new
/// time left, and the ✕ dismisses it. `inline` sizes it to sit in the step-by-step Back / Next
/// bar; otherwise it floats in the bottom-right corner. Hidden while there are no timers.
struct CookTimersButton: View {
    let timers: [CookTimer]
    let activeRecipeId: Int64?
    let onToggle: (String) -> Void
    let onDismiss: (String) -> Void
    let onEdit: (_ id: String, _ remainingMillis: Int64) -> Void
    var inline = false

    @State private var showMenu = false
    /// The timer whose edit sheet is open.
    @State private var editing: EditTarget?
    /// The timer to edit once the popover has finished closing: a sheet can't open while it's up.
    @State private var pendingEdit: String?

    var body: some View {
        Group {
            if !timers.isEmpty {
                TimelineView(.periodic(from: .now, by: 1)) { context in
                    let now = context.date.epochMillis
                    let ordered = timers.sorted(by: mostUrgentFirst(now))
                    if let next = ordered.first {
                        button(next: next, now: now)
                            .popover(isPresented: $showMenu, arrowEdge: .bottom) {
                                menu(ordered)
                                    .presentationCompactAdaptation(.popover)
                            }
                    }
                }
                .transition(.scale.combined(with: .opacity))
            }
        }
        .animation(.snappy, value: timers.isEmpty)
        .onChange(of: timers.isEmpty) { _, empty in if empty { showMenu = false } }
        .onChange(of: showMenu) { _, shown in
            guard !shown, let id = pendingEdit else { return }
            pendingEdit = nil
            // Let the popover finish animating out before the sheet comes up.
            DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { editing = EditTarget(id: id) }
        }
        .sheet(item: $editing) { target in
            if let timer = timers.first(where: { $0.id == target.id }) {
                CookTimerEditSheet(
                    timer: timer,
                    label: label(for: timer),
                    onSave: { millis in
                        onEdit(timer.id, millis)
                        editing = nil
                    },
                    onCancel: { editing = nil }
                )
                .presentationDetents([.medium])
            } else {
                // Dismissed elsewhere (e.g. its notification) while the sheet was opening.
                Color.clear.onAppear { editing = nil }
            }
        }
    }

    // MARK: Button

    private func button(next: CookTimer, now: Int64) -> some View {
        let anyFinished = timers.contains { $0.isFinished(nowMillis: now) }
        return Button { showMenu = true } label: {
            HStack(spacing: 6) {
                Image(systemName: symbol(for: next, now: now))
                Text(status(of: next, now: now))
                    .monospacedDigit()
                    .fontWeight(.semibold)
                if timers.count > 1 {
                    Text("+\(timers.count - 1)")
                        .font(inline ? .subheadline : .callout)
                        .opacity(0.8)
                }
                Image(systemName: "chevron.down")
                    .font(.caption.weight(.bold))
            }
            .font(inline ? .body : .title3)
            .lineLimit(1)
            .padding(.horizontal, inline ? 0 : 20)
            .padding(.vertical, inline ? 0 : 14)
            .foregroundStyle(anyFinished ? Color.white : ChefTheme.primary)
            .background {
                if !inline {
                    Capsule()
                        .fill(anyFinished ? AnyShapeStyle(Color.red) : AnyShapeStyle(.regularMaterial))
                        .shadow(color: .black.opacity(0.18), radius: 8, y: 3)
                }
            }
        }
        .modifier(InlineButtonStyle(inline: inline, finished: anyFinished))
        .accessibilityLabel(ComposeStrings["cook_timers"])
        .accessibilityValue(status(of: next, now: now))
        .accessibilityIdentifier("cookMode.timersButton")
    }

    // MARK: Menu

    private func menu(_ ordered: [CookTimer]) -> some View {
        // Its own clock, so the countdowns keep ticking while the popover is open.
        TimelineView(.periodic(from: .now, by: 1)) { context in
            let now = context.date.epochMillis
            VStack(alignment: .leading, spacing: 0) {
                Text(ComposeStrings["cook_timers"])
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(.secondary)
                    .padding(.horizontal, ChefTheme.Spacing.normal)
                    .padding(.vertical, ChefTheme.Spacing.small)
                ForEach(Array(ordered.enumerated()), id: \.element.id) { index, timer in
                    if index > 0 { Divider() }
                    row(timer, now: now)
                }
            }
            .padding(.vertical, ChefTheme.Spacing.small)
            .frame(minWidth: 300)
        }
    }

    private func row(_ timer: CookTimer, now: Int64) -> some View {
        let finished = timer.isFinished(nowMillis: now)
        return HStack(spacing: ChefTheme.Spacing.small) {
            Button { onToggle(timer.id) } label: {
                HStack(spacing: ChefTheme.Spacing.normal) {
                    Image(systemName: finished ? "alarm.waves.left.and.right" : timer.isPaused ? "play.fill" : "pause.fill")
                        .font(.title3)
                        .frame(width: 28)
                        .foregroundStyle(finished ? Color.red : Color.secondary)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(status(of: timer, now: now))
                            .font(.title2.weight(.semibold))
                            .monospacedDigit()
                            .foregroundStyle(finished ? Color.red : Color.primary)
                        Text("\(label(for: timer)) · \(timer.label)")
                            .font(.subheadline)
                            .foregroundStyle(.secondary)
                            .lineLimit(1)
                    }
                    Spacer(minLength: 0)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityValue(timer.isPaused ? ComposeStrings["cook_timer_paused"] : "")
            .accessibilityHint(ComposeStrings[finished ? "cook_timer_dismiss" : timer.isPaused ? "cook_timer_resume" : "cook_timer_pause"])

            Button {
                pendingEdit = timer.id
                showMenu = false
            } label: {
                Image(systemName: "pencil")
                    .frame(width: 44, height: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(ComposeStrings["cook_timer_edit"])

            Button { onDismiss(timer.id) } label: {
                Image(systemName: "xmark")
                    .font(.subheadline.weight(.semibold))
                    .frame(width: 44, height: 44)
                    .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(ComposeStrings["cook_timer_dismiss"])
        }
        .padding(.leading, ChefTheme.Spacing.normal)
        .padding(.trailing, ChefTheme.Spacing.small)
        .padding(.vertical, ChefTheme.Spacing.extraSmall)
    }

    // MARK: Helpers

    /// The step it came from for the recipe on screen; otherwise the recipe, since timers keep
    /// running across recipes.
    private func label(for timer: CookTimer) -> String {
        timer.recipeId == activeRecipeId
            ? String(format: ComposeStrings["cook_timer_step"], String(timer.stepNumber))
            : timer.recipeTitle
    }

    private func status(of timer: CookTimer, now: Int64) -> String {
        timer.isFinished(nowMillis: now)
            ? ComposeStrings["cook_timer_done"]
            : CookTimerKt.formatCountdown(millis: timer.remainingMillis(nowMillis: now))
    }

    private func symbol(for timer: CookTimer, now: Int64) -> String {
        timer.isFinished(nowMillis: now) ? "alarm.waves.left.and.right" : timer.isPaused ? "pause.fill" : "timer"
    }

    /// Done timers first, then running ones by time left, then paused ones.
    private func mostUrgentFirst(_ now: Int64) -> (CookTimer, CookTimer) -> Bool {
        { a, b in
            let key = { (t: CookTimer) in (t.isFinished(nowMillis: now) ? 0 : 1, t.isPaused ? 1 : 0, t.remainingMillis(nowMillis: now)) }
            return key(a) < key(b)
        }
    }

    private struct EditTarget: Identifiable {
        let id: String
    }
}

/// Inline: a bordered button the height of Back and Next. Floating: plain, since the label draws
/// its own capsule and shadow.
private struct InlineButtonStyle: ViewModifier {
    let inline: Bool
    let finished: Bool

    func body(content: Content) -> some View {
        if inline {
            content
                .buttonStyle(.bordered)
                .tint(finished ? .red : ChefTheme.primary)
        } else {
            content.buttonStyle(.plain)
        }
    }
}

/// Sets a timer's time left with hour, minute, and second wheels, like the Clock app's timer.
/// Starts from the time left now; a finished timer starts from its full length.
struct CookTimerEditSheet: View {
    let timer: CookTimer
    let label: String
    let onSave: (Int64) -> Void
    let onCancel: () -> Void

    @State private var hours = 0
    @State private var minutes = 0
    @State private var seconds = 0
    @State private var seeded = false

    private var totalSeconds: Int { hours * 3600 + minutes * 60 + seconds }

    var body: some View {
        NavigationStack {
            VStack(spacing: ChefTheme.Spacing.normal) {
                Text("\(label) · \(timer.label)")
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                HStack(spacing: 0) {
                    wheel($hours, range: 0..<24, unit: "h")
                    wheel($minutes, range: 0..<60, unit: "min")
                    wheel($seconds, range: 0..<60, unit: "s")
                }
            }
            .padding()
            .navigationTitle(ComposeStrings["cook_timer_edit_title"])
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(ComposeStrings["cook_timer_edit_cancel"], action: onCancel)
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(ComposeStrings["cook_timer_edit_save"]) { onSave(Int64(totalSeconds) * 1000) }
                        .disabled(totalSeconds == 0)
                }
            }
        }
        .onAppear(perform: seed)
    }

    private func wheel(_ value: Binding<Int>, range: Range<Int>, unit: String) -> some View {
        HStack(spacing: 4) {
            Picker(unit, selection: value) {
                ForEach(range, id: \.self) { Text("\($0)").monospacedDigit().tag($0) }
            }
            .pickerStyle(.wheel)
            .labelsHidden()
            Text(unit)
                .font(.headline)
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity)
    }

    private func seed() {
        guard !seeded else { return }
        seeded = true
        let now = Date().epochMillis
        let millis = timer.isFinished(nowMillis: now) ? timer.durationMillis : timer.remainingMillis(nowMillis: now)
        // Round up so a timer with 4:59.2 left opens at 5:00, never a second short.
        let total = min(Int((millis + 999) / 1000), 24 * 3600 - 1)
        hours = total / 3600
        minutes = total % 3600 / 60
        seconds = total % 60
    }
}

private extension Date {
    var epochMillis: Int64 { Int64(timeIntervalSince1970 * 1000) }
}
