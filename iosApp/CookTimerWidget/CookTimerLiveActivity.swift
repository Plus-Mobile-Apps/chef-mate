import ActivityKit
import SwiftUI
import WidgetKit

/// Cook Mode timers on the Lock Screen and in the Dynamic Island. Countdowns use
/// `Text(timerInterval:)`, which the system ticks on its own, so the app only updates the activity
/// when a timer starts, pauses, resumes, or is dismissed. The activity's stale date is the soonest
/// end, so the system redraws it then and a finished timer reads "Done" even if the app isn't
/// running to say so.
struct CookTimerLiveActivity: Widget {
    private static let accent = Color(red: 0.93, green: 0.42, blue: 0.20)

    var body: some WidgetConfiguration {
        ActivityConfiguration(for: CookTimerActivityAttributes.self) { context in
            LockScreenView(state: context.state)
                .padding()
                .activitySystemActionForegroundColor(Self.accent)
        } dynamicIsland: { context in
            let timers = context.state.timers
            let next = timers.first
            return DynamicIsland {
                DynamicIslandExpandedRegion(.leading) {
                    Label {
                        Text(next?.title ?? "")
                            .font(.headline)
                            .lineLimit(1)
                    } icon: {
                        Image(systemName: "timer").foregroundStyle(Self.accent)
                    }
                }
                DynamicIslandExpandedRegion(.trailing) {
                    if let next {
                        Countdown(timer: next, doneLabel: context.state.doneLabel)
                            .font(.title2.monospacedDigit().weight(.semibold))
                            .foregroundStyle(Self.accent)
                    }
                }
                DynamicIslandExpandedRegion(.bottom) {
                    VStack(alignment: .leading, spacing: 4) {
                        if let next {
                            Text(next.detail).font(.subheadline).foregroundStyle(.secondary)
                        }
                        ForEach(timers.dropFirst().prefix(2)) { timer in
                            TimerRow(timer: timer, doneLabel: context.state.doneLabel)
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
            } compactLeading: {
                Image(systemName: timers.count > 1 ? "timer.circle.fill" : "timer")
                    .foregroundStyle(Self.accent)
            } compactTrailing: {
                if let next {
                    Countdown(timer: next, doneLabel: context.state.doneLabel)
                        .monospacedDigit()
                        .frame(maxWidth: 56)
                        .foregroundStyle(Self.accent)
                }
            } minimal: {
                Image(systemName: "timer").foregroundStyle(Self.accent)
            }
        }
    }
}

private struct LockScreenView: View {
    let state: CookTimerActivityAttributes.ContentState

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            ForEach(state.timers.prefix(3)) { timer in
                TimerRow(timer: timer, doneLabel: state.doneLabel)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

private struct TimerRow: View {
    let timer: CookTimerState
    let doneLabel: String

    var body: some View {
        HStack {
            Image(systemName: timer.isPaused ? "pause.circle" : "timer")
                .foregroundStyle(.secondary)
            VStack(alignment: .leading, spacing: 0) {
                Text(timer.title).font(.subheadline.weight(.semibold)).lineLimit(1)
                Text(timer.detail).font(.caption).foregroundStyle(.secondary).lineLimit(1)
            }
            Spacer()
            Countdown(timer: timer, doneLabel: doneLabel)
                .font(.title3.monospacedDigit().weight(.semibold))
        }
    }
}

/// A running timer counts down on its own; a paused one shows its frozen time; a finished one shows
/// [doneLabel]. Reaching the stale date (the soonest end) redraws the view, which flips it to done.
private struct Countdown: View {
    let timer: CookTimerState
    let doneLabel: String

    var body: some View {
        let now = Date()
        if let remaining = timer.pausedRemaining {
            Text(Duration.seconds(remaining.rounded(.up)), format: .time(pattern: remaining >= 3600 ? .hourMinuteSecond : .minuteSecond))
        } else if timer.isFinished(at: now) {
            Text(doneLabel)
        } else {
            Text(timerInterval: now...timer.endDate, countsDown: true)
                .multilineTextAlignment(.trailing)
        }
    }
}
