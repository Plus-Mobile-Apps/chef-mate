import AVFoundation
import ComposeApp
import Speech
import SwiftUI

/// The microphone toggle in the walkthrough's Back/Next bar, mirroring the Compose
/// `VoiceControlButton`. Turning it on asks for microphone and speech recognition access first.
struct VoiceControlButton: View {
    let isOn: Bool
    let onChange: (Bool) -> Void

    var body: some View {
        Button {
            if isOn {
                onChange(false)
            } else {
                Task { if await CookVoiceListener.requestAccess() { onChange(true) } }
            }
        } label: {
            Image(systemName: isOn ? "mic.fill" : "mic.slash")
                .frame(minWidth: 24)
        }
        .buttonStyle(.bordered)
        .tint(isOn ? ChefTheme.primary : nil)
        .background(isOn ? ChefTheme.primary.opacity(0.18) : .clear, in: Capsule())
        .accessibilityLabel(ComposeStrings["cook_mode_voice_control"])
        .accessibilityValue(ComposeStrings[isOn ? "cook_mode_voice_listening" : "cook_mode_voice_off"])
        .accessibilityAddTraits(isOn ? .isSelected : [])
        .accessibilityIdentifier("cookMode.voiceControl")
    }
}

/// While on screen and the app is active, listens for voice commands and passes each to
/// `onCommand`. Calls `onAccessLost` when microphone or speech access has been taken away.
struct ListenForVoiceCommands: View {
    let onCommand: (CookVoiceCommand) -> Void
    let onAccessLost: () -> Void

    @SwiftUI.Environment(\.scenePhase) private var scenePhase
    @State private var listener = CookVoiceListener()

    var body: some View {
        Color.clear
            .frame(width: 0, height: 0)
            .accessibilityHidden(true)
            .onAppear { update(active: scenePhase == .active) }
            .onDisappear { listener.stop() }
            // The microphone closes when the app leaves the foreground.
            .onChange(of: scenePhase) { _, phase in update(active: phase == .active) }
    }

    private func update(active: Bool) {
        guard active else {
            listener.stop()
            return
        }
        guard CookVoiceListener.hasAccess else {
            onAccessLost()
            return
        }
        listener.start(onCommand: onCommand)
    }
}

/// Keeps an `SFSpeechRecognizer` listening (on-device where it can) and turns what it hears into
/// `CookVoiceCommand`s with the shared Kotlin parser. Recognition runs as one long task, so a
/// pause in the speech marks where one utterance ends and the next begins: only the latest one is
/// parsed, and a short one at that, so conversation near the microphone isn't taken as a command.
@MainActor
final class CookVoiceListener {
    /// Silence that ends an utterance.
    private static let utterancePause: Duration = .milliseconds(900)
    /// Transcript length after which recognition starts over, to keep it short.
    private static let maxSegments = 60

    private let engine = AVAudioEngine()
    private let recognizer = SFSpeechRecognizer(locale: .current) ?? SFSpeechRecognizer(locale: Locale(identifier: "en-US"))
    /// The recognition request the microphone feeds, read from the audio thread.
    private let current = CurrentRequest()
    private var request: SFSpeechAudioBufferRecognitionRequest? {
        get { current.get() }
        set { current.set(newValue) }
    }
    private var task: SFSpeechRecognitionTask?
    private var onCommand: ((CookVoiceCommand) -> Void)?
    /// Transcript segments that belong to utterances already over (or acted on).
    private var consumedSegments = 0
    private var segmentCount = 0
    private var pauseTimer: Task<Void, Never>?
    private var isRunning = false

    static var hasAccess: Bool {
        SFSpeechRecognizer.authorizationStatus() == .authorized
            && AVAudioApplication.shared.recordPermission == .granted
    }

    /// Asks for speech recognition, then microphone, access; true once both are granted.
    static func requestAccess() async -> Bool {
        let speech = await withCheckedContinuation { continuation in
            SFSpeechRecognizer.requestAuthorization { continuation.resume(returning: $0) }
        }
        guard speech == .authorized else { return false }
        return await AVAudioApplication.requestRecordPermission()
    }

    func start(onCommand: @escaping (CookVoiceCommand) -> Void) {
        self.onCommand = onCommand
        guard !isRunning, let recognizer, recognizer.isAvailable else { return }
        do {
            #if os(iOS)
            let session = AVAudioSession.sharedInstance()
            // Mixes with music or a video recipe playing alongside instead of stopping it.
            try session.setCategory(.playAndRecord, mode: .default, options: [.mixWithOthers, .defaultToSpeaker])
            try session.setActive(true)
            #endif
            let input = engine.inputNode
            // The tap runs on an audio thread, so it reads the request through the lock.
            let current = self.current
            input.installTap(onBus: 0, bufferSize: 1024, format: input.outputFormat(forBus: 0)) { buffer, _ in
                current.get()?.append(buffer)
            }
            engine.prepare()
            try engine.start()
            isRunning = true
            startRecognition()
        } catch {
            stop()
        }
    }

    func stop() {
        pauseTimer?.cancel()
        task?.cancel()
        request?.endAudio()
        task = nil
        request = nil
        guard isRunning else { return }
        isRunning = false
        engine.stop()
        engine.inputNode.removeTap(onBus: 0)
        #if os(iOS)
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        #endif
    }

    private func startRecognition() {
        guard isRunning, let recognizer else { return }
        task?.cancel()
        request?.endAudio()
        let request = SFSpeechAudioBufferRecognitionRequest()
        request.shouldReportPartialResults = true
        request.taskHint = .confirmation
        if recognizer.supportsOnDeviceRecognition { request.requiresOnDeviceRecognition = true }
        self.request = request
        consumedSegments = 0
        segmentCount = 0
        task = recognizer.recognitionTask(with: request) { [weak self] result, error in
            let segments = result?.bestTranscription.segments.map(\.substring)
            let isFinal = result?.isFinal ?? false
            Task { @MainActor in self?.handle(segments: segments, isFinal: isFinal || error != nil) }
        }
    }

    private func handle(segments: [String]?, isFinal: Bool) {
        guard isRunning else { return }
        if let segments {
            segmentCount = segments.count
            let utterance = segments.dropFirst(min(consumedSegments, segments.count)).joined(separator: " ")
            if let command = CookVoiceCommands.shared.parse(heard: utterance) {
                onCommand?(command)
                // Start over so the same words aren't acted on again as the transcript updates.
                startRecognition()
                return
            }
            schedulePauseCheck()
        }
        // The task ended (a final result, an error, or the server's time limit): listen again.
        if isFinal || segmentCount > Self.maxSegments {
            startRecognition()
        }
    }

    /// After a pause in speech, what was said so far is one finished utterance.
    private func schedulePauseCheck() {
        pauseTimer?.cancel()
        pauseTimer = Task { @MainActor [weak self] in
            try? await Task.sleep(for: Self.utterancePause)
            guard !Task.isCancelled, let self else { return }
            self.consumedSegments = self.segmentCount
        }
    }
}

/// The request `CookVoiceListener` is feeding: swapped on the main actor each time recognition
/// starts over, read by the microphone tap on the audio thread.
private final class CurrentRequest: @unchecked Sendable {
    private let lock = NSLock()
    private var request: SFSpeechAudioBufferRecognitionRequest?

    func get() -> SFSpeechAudioBufferRecognitionRequest? {
        lock.withLock { request }
    }

    func set(_ request: SFSpeechAudioBufferRecognitionRequest?) {
        lock.withLock { self.request = request }
    }
}
