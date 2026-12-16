import ActivityKit
import Foundation

/// The Cook Mode timers Live Activity: one activity for every running timer, the soonest first.
/// Compiled into both the app (which starts and updates it, see `CookTimerLiveActivityManager`) and
/// the `CookTimerWidget` extension (which draws it), so this folder belongs to both targets.
struct CookTimerActivityAttributes: ActivityAttributes {
    struct ContentState: Codable, Hashable {
        /// Up to a handful of timers, soonest-ending first; paused ones last.
        var timers: [CookTimerState]
        /// Localized "Done", from the app's strings (the extension has no string catalog).
        var doneLabel: String
    }
}

struct CookTimerState: Codable, Hashable, Identifiable {
    var id: String
    /// The recipe the timer belongs to.
    var title: String
    /// Which step and duration, e.g. "Step 3 · 25 minutes".
    var detail: String
    /// When a running timer ends. Ignored while paused.
    var endDate: Date
    /// Time left when paused, nil while running.
    var pausedRemaining: TimeInterval?

    var isPaused: Bool { pausedRemaining != nil }

    func isFinished(at date: Date) -> Bool { !isPaused && date >= endDate }
}
