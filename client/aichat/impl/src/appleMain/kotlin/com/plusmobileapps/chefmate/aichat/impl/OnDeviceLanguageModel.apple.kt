package com.plusmobileapps.chefmate.aichat.impl

/**
 * Apple Foundation Models is Swift-only, so the iOS app registers its Swift implementation here at
 * launch (see `RootBlocProvider.registerOnDeviceTextGenerator`). Until it does, and on iOS versions
 * or devices without Apple Intelligence, there is no on-device model.
 */
object AppleOnDeviceLanguageModel : OnDeviceLanguageModel {

    /** The Swift-backed model; set once at launch, before the graph is used. */
    var delegate: OnDeviceLanguageModel? = null

    override suspend fun isAvailable(): Boolean = delegate?.isAvailable() ?: false

    override suspend fun generate(prompt: String): String =
        (delegate ?: UnavailableOnDeviceLanguageModel).generate(prompt)
}

internal actual fun platformOnDeviceLanguageModel(): OnDeviceLanguageModel =
    AppleOnDeviceLanguageModel
