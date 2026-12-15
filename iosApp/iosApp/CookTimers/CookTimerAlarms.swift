import AlarmKit
import AppIntents
import ComposeApp
import CryptoKit
import Foundation
import SwiftUI

/// Rings Cook Mode timers as real alarms on iOS 26+ (AlarmKit): when a timer ends the phone rings
/// like the Clock app's timer, through silent mode and Focus, until the cook taps Stop or +1 min.
///
/// It mirrors the Kotlin `CookTimerRepository` (via `CookTimerBridge`) into AlarmKit: each running
/// timer has an alarm fixed at its end; pausing or dismissing a timer cancels it (which also stops
/// one that's ringing), and +1 min moves it. The countdown itself stays in the Cook Mode Live
/// Activity, so these alarms only alert. Without AlarmKit authorization, Kotlin's local
/// notification alerts instead (`setSystemAlarmsActive`).
@available(iOS 26.0, *)
@MainActor
final class CookTimerAlarms {
    static let shared = CookTimerAlarms()

    private let manager = AlarmManager.shared
    private var bridge: CookTimerBridge?
    private var cancelObservation: (() -> Void)?
    private var timers: [CookTimer] = []
    /// When each timer's alarm is set to ring, by timer id.
    private var scheduled: [String: Date] = [:]
    /// Alarms left from an earlier run are reconciled once, against the first timers seen.
    private var reconciledLaunchAlarms = false

    func start(bridge: CookTimerBridge) {
        guard self.bridge == nil else { return }
        self.bridge = bridge
        // Until the cook answers the AlarmKit prompt, treat alarms as on, so the first timer doesn't
        // also ask for notification permission. A denial falls back to notifications.
        bridge.setSystemAlarmsActive(active: manager.authorizationState != .denied)
        // Kotlin collects on the main dispatcher, so the callback is already on the main thread.
        cancelObservation = bridge.observe { [weak self] timers in
            MainActor.assumeIsolated { self?.apply(timers) }
        }
        Task { [weak self] in
            guard let updates = self?.manager.authorizationUpdates else { return }
            for await state in updates {
                guard let self else { return }
                self.bridge?.setSystemAlarmsActive(active: state != .denied)
                self.apply(self.timers)
            }
        }
    }

    private func apply(_ timers: [CookTimer]) {
        self.timers = timers
        let now = Date()
        // Running and still to ring: the alarms that should exist, by timer id.
        let wanted = Dictionary(
            uniqueKeysWithValues: timers
                .filter { !$0.isPaused && Self.endDate($0) > now }
                .map { ($0.id, $0) }
        )
        switch manager.authorizationState {
        case .notDetermined:
            // Asked when the first timer starts, which is always in the foreground.
            if !wanted.isEmpty {
                Task { _ = try? await manager.requestAuthorization() }
            }
            return
        case .denied:
            return
        case .authorized:
            break
        @unknown default:
            return
        }

        // A finished timer's alarm is ringing (or already stopped): leave it until the timer is
        // dismissed or extended, both of which change the timers.
        let finished = Set(timers.filter { !$0.isPaused && Self.endDate($0) <= now }.map(\.id))
        reconcileLaunchAlarms(keeping: Set(wanted.keys).union(finished))

        for (id, _) in scheduled where wanted[id] == nil && !finished.contains(id) {
            try? manager.cancel(id: Self.alarmID(for: id))
            scheduled[id] = nil
        }
        for (id, timer) in wanted where scheduled[id] != Self.endDate(timer) {
            let endDate = Self.endDate(timer)
            scheduled[id] = endDate
            let alarmID = Self.alarmID(for: id)
            try? manager.cancel(id: alarmID)
            Task {
                do {
                    _ = try await manager.schedule(
                        id: alarmID,
                        configuration: Self.configuration(for: timer, at: endDate)
                    )
                } catch {
                    // Leave it unscheduled; the next change to this timer tries again.
                    scheduled[id] = nil
                }
            }
        }
    }

    /// Cancels alarms an earlier run scheduled for timers that are gone (dismissed while the app
    /// wasn't running). Ones for live timers are rescheduled by `apply`.
    private func reconcileLaunchAlarms(keeping ids: Set<String>) {
        guard !reconciledLaunchAlarms else { return }
        reconciledLaunchAlarms = true
        let live = Set(ids.map(Self.alarmID(for:)))
        for alarm in (try? manager.alarms) ?? [] where !live.contains(alarm.id) {
            try? manager.cancel(id: alarm.id)
        }
    }

    private static func configuration(
        for timer: CookTimer,
        at endDate: Date
    ) -> AlarmManager.AlarmConfiguration<CookTimerAlarmMetadata> {
        let step = String(format: ComposeStrings["cook_timer_step"], String(timer.stepNumber))
        let title = LocalizedStringResource(stringLiteral: "\(timer.recipeTitle) · \(step)")
        let addMinute = AlarmButton(
            text: LocalizedStringResource(stringLiteral: ComposeStrings["cook_timer_add_minute"]),
            textColor: .white,
            systemImageName: "plus"
        )
        let alert: AlarmPresentation.Alert
        if #available(iOS 26.1, *) {
            // The system supplies Stop.
            alert = AlarmPresentation.Alert(
                title: title,
                secondaryButton: addMinute,
                secondaryButtonBehavior: .custom
            )
        } else {
            alert = AlarmPresentation.Alert(
                title: title,
                stopButton: AlarmButton(
                    text: LocalizedStringResource(
                        stringLiteral: ComposeStrings["cook_timer_action_stop"]
                    ),
                    textColor: .white,
                    systemImageName: "stop.fill"
                ),
                secondaryButton: addMinute,
                secondaryButtonBehavior: .custom
            )
        }
        return .alarm(
            schedule: .fixed(endDate),
            attributes: AlarmAttributes(
                presentation: AlarmPresentation(alert: alert),
                metadata: CookTimerAlarmMetadata(),
                tintColor: .orange
            ),
            stopIntent: StopCookTimerIntent(timerId: timer.id),
            secondaryIntent: AddMinuteToCookTimerIntent(timerId: timer.id)
        )
    }

    private static func endDate(_ timer: CookTimer) -> Date {
        Date(timeIntervalSince1970: TimeInterval(timer.endsAtMillis) / 1000)
    }

    /// A stable AlarmKit id for a Cook Mode timer id, so alarms can be found again after relaunch.
    static func alarmID(for timerId: String) -> UUID {
        var bytes = Array(SHA256.hash(data: Data("cook-timer-\(timerId)".utf8)).prefix(16))
        bytes[6] = (bytes[6] & 0x0F) | 0x50  // name-based UUID (version 5 layout)
        bytes[8] = (bytes[8] & 0x3F) | 0x80  // RFC 4122 variant
        return UUID(uuid: (
            bytes[0], bytes[1], bytes[2], bytes[3], bytes[4], bytes[5], bytes[6], bytes[7],
            bytes[8], bytes[9], bytes[10], bytes[11], bytes[12], bytes[13], bytes[14], bytes[15]
        ))
    }
}

@available(iOS 26.0, *)
struct CookTimerAlarmMetadata: AlarmMetadata {}

/// Stop on a ringing Cook Mode alarm: AlarmKit silences it, and this clears the timer in the app.
struct StopCookTimerIntent: LiveActivityIntent {
    static var title: LocalizedStringResource = "Stop Cook Mode Timer"
    static var isDiscoverable = false

    @Parameter(title: "Timer")
    var timerId: String

    init() {}

    init(timerId: String) {
        self.timerId = timerId
    }

    func perform() async throws -> some IntentResult {
        if let bridge = await CookTimerBridgeAccess.ready() {
            await MainActor.run { bridge.dismiss(id: timerId) }
        }
        return .result()
    }
}

/// +1 min on a ringing Cook Mode alarm: the timer runs one more minute, and its alarm moves with it.
struct AddMinuteToCookTimerIntent: LiveActivityIntent {
    static var title: LocalizedStringResource = "Add a Minute to Cook Mode Timer"
    static var isDiscoverable = false

    @Parameter(title: "Timer")
    var timerId: String

    init() {}

    init(timerId: String) {
        self.timerId = timerId
    }

    func perform() async throws -> some IntentResult {
        if let bridge = await CookTimerBridgeAccess.ready() {
            await MainActor.run { bridge.addMinute(id: timerId) }
        }
        return .result()
    }
}

private enum CookTimerBridgeAccess {
    /// Waits briefly for the DI graph on a cold background launch (the alarm's buttons can launch
    /// the app); see `GroceryBridge.ready`.
    static func ready() async -> CookTimerBridge? {
        for _ in 0 ..< 50 {  // up to ~5s
            if let bridge = RootBlocProvider.shared.cookTimerBridgeOrNull {
                return bridge
            }
            try? await Task.sleep(nanoseconds: 100_000_000)  // 0.1s
        }
        return RootBlocProvider.shared.cookTimerBridgeOrNull
    }
}
