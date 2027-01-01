import ComposeApp
import Foundation
#if canImport(FoundationModels)
import FoundationModels
#endif

/// Apple's on-device model (Foundation Models, iOS 26+ with Apple Intelligence on) for the Kotlin
/// side, which can't call Swift-only APIs itself. Registered at launch with
/// `RootBlocProvider.registerOnDeviceTextGenerator`; cook mode uses it to work out which
/// ingredients each step needs. On older iOS, or when Apple Intelligence is off, not downloaded
/// or unsupported, `isAvailable()` is false and Kotlin falls back to the cloud model.
final class FoundationModelsTextGenerator: NSObject, OnDeviceTextGenerator {

    func isAvailable() -> Bool {
        #if canImport(FoundationModels)
        if #available(iOS 26.0, macOS 26.0, *) {
            return SystemLanguageModel.default.availability == .available
        }
        #endif
        return false
    }

    func generate(prompt: String, callback: OnDeviceTextCallback) {
        #if canImport(FoundationModels)
        if #available(iOS 26.0, macOS 26.0, *) {
            Task {
                do {
                    // A fresh session per request: each prompt is self-contained, and a shared
                    // transcript would only eat into the model's context window.
                    let session = LanguageModelSession()
                    // Matching is a lookup, not creative writing: keep the answer stable.
                    let response = try await session.respond(
                        to: prompt,
                        options: GenerationOptions(temperature: 0)
                    )
                    callback.onResult(text: response.content)
                } catch {
                    callback.onError(message: String(describing: error))
                }
            }
            return
        }
        #endif
        callback.onError(message: "Foundation Models needs iOS 26")
    }
}
