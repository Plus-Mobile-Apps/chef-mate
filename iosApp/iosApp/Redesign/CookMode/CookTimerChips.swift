import SwiftUI
import ComposeApp

/// The timer chips under a direction line, one per duration the step mentions ("bake 25
/// minutes"). Tapping starts that timer; once it exists the chip shows its countdown and a tap
/// pauses, resumes, or (when done) clears it. Mirrors the Android `StepTimerChips`.
struct StepTimerChips: View {
    let durations: [StepDuration]
    let stepIndex: Int
    let recipeId: Int64
    let timers: [CookTimer]
    let onTap: (StepDuration) -> Void

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: ChefTheme.Spacing.small) {
                ForEach(Array(durations.enumerated()), id: \.offset) { _, duration in
                    let id = CookTimer.companion.idFor(recipeId: recipeId, stepIndex: Int32(stepIndex), duration: duration)
                    if let timer = timers.first(where: { $0.id == id }) {
                        CookTimerChip(timer: timer, label: nil, onTap: { onTap(duration) })
                    } else {
                        Button { onTap(duration) } label: {
                            Label(duration.text, systemImage: "timer")
                                .font(.subheadline.weight(.medium))
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .background(Color(.tertiarySystemFill), in: Capsule())
                        }
                        .buttonStyle(.plain)
                        .foregroundStyle(ChefTheme.primary)
                        .accessibilityLabel(String(format: ComposeStrings["cook_timer_start"], duration.text))
                    }
                }
            }
        }
        .scrollClipDisabled()
    }
}

/// A running, paused, or finished timer: its countdown (or "Done"), an optional label, and, in the
/// bar, a dismiss button. Redraws every second while running.
struct CookTimerChip: View {
    let timer: CookTimer
    let label: String?
    let onTap: () -> Void
    var onDismiss: (() -> Void)?

    var body: some View {
        TimelineView(.periodic(from: .now, by: 1)) { context in
            let now = Int64(context.date.timeIntervalSince1970 * 1000)
            let finished = timer.isFinished(nowMillis: now)
            HStack(spacing: 6) {
                Button(action: onTap) {
                    HStack(spacing: 6) {
                        Image(systemName: finished ? "alarm.waves.left.and.right" : timer.isPaused ? "pause.fill" : "timer")
                        Text(finished ? ComposeStrings["cook_timer_done"] : CookTimerKt.formatCountdown(millis: timer.remainingMillis(nowMillis: now)))
                            .monospacedDigit()
                        if let label {
                            Text(label)
                                .lineLimit(1)
                                .frame(maxWidth: 140)
                                .opacity(0.8)
                        }
                    }
                }
                .buttonStyle(.plain)
                .accessibilityValue(timer.isPaused ? ComposeStrings["cook_timer_paused"] : "")
                .accessibilityHint(ComposeStrings[finished ? "cook_timer_dismiss" : timer.isPaused ? "cook_timer_resume" : "cook_timer_pause"])
                if let onDismiss {
                    Button(action: onDismiss) {
                        Image(systemName: "xmark")
                            .font(.caption.weight(.bold))
                            .frame(width: 20, height: 20)
                            .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel(ComposeStrings["cook_timer_dismiss"])
                }
            }
            .font(.subheadline.weight(.semibold))
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
            .foregroundStyle(finished ? Color.white : timer.isPaused ? Color.primary : ChefTheme.primary)
            .background(
                finished ? AnyShapeStyle(Color.red)
                    : timer.isPaused ? AnyShapeStyle(Color(.tertiarySystemFill))
                    : AnyShapeStyle(ChefTheme.primary.opacity(0.15)),
                in: Capsule()
            )
        }
    }
}
