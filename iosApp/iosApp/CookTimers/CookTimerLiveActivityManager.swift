import ActivityKit
import ComposeApp
import Foundation

/// Mirrors the app-scoped Cook Mode timers (Kotlin `CookTimerRepository`, via `CookTimerBridge`)
/// into one Live Activity on the Lock Screen and in the Dynamic Island: started with the first
/// timer, updated as timers start, pause, resume, or are dismissed, and ended when none are left.
/// The countdowns tick on their own in the widget, so nothing here runs every second.
@MainActor
final class CookTimerLiveActivityManager {
    static let shared = CookTimerLiveActivityManager()

    /// The widget shows at most three; a couple more keeps the order right as they finish.
    private static let maxTimers = 5

    private var cancel: (() -> Void)?
    private var lastState: CookTimerActivityAttributes.ContentState?

    func start(bridge: CookTimerBridge) {
        guard cancel == nil else { return }
        // Kotlin collects on the main dispatcher, so the callback is already on the main thread.
        cancel = bridge.observe { [weak self] timers in
            MainActor.assumeIsolated { self?.apply(timers) }
        }
    }

    private func apply(_ timers: [CookTimer]) {
        guard ActivityAuthorizationInfo().areActivitiesEnabled else { return }
        let activity = Activity<CookTimerActivityAttributes>.activities.first
        guard !timers.isEmpty else {
            lastState = nil
            if let activity {
                Task { await activity.end(nil, dismissalPolicy: .immediate) }
            }
            return
        }

        let state = CookTimerActivityAttributes.ContentState(
            timers: timers.prefix(Self.maxTimers).map(Self.state(for:)),
            doneLabel: ComposeStrings["cook_timer_done"]
        )
        guard state != lastState || activity == nil else { return }
        lastState = state
        // Stale at the soonest end, so the system redraws the activity to show "Done" then.
        let staleDate = state.timers.filter { !$0.isPaused && $0.endDate > Date() }.map(\.endDate).min()
        let content = ActivityContent(state: state, staleDate: staleDate)

        if let activity {
            Task { await activity.update(content) }
        } else {
            // Only allowed while the app is in the foreground, which is where timers are started.
            _ = try? Activity.request(attributes: CookTimerActivityAttributes(), content: content)
        }
    }

    private static func state(for timer: CookTimer) -> CookTimerState {
        let step = String(format: ComposeStrings["cook_timer_step"], String(timer.stepNumber))
        return CookTimerState(
            id: timer.id,
            title: timer.recipeTitle,
            detail: "\(step) · \(timer.label)",
            endDate: Date(timeIntervalSince1970: TimeInterval(timer.endsAtMillis) / 1000),
            pausedRemaining: timer.pausedRemainingMillis.map { TimeInterval($0.int64Value) / 1000 }
        )
    }
}
