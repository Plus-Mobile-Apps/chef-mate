package com.plusmobileapps.chefmate.aichat.impl

import com.plusmobileapps.chefmate.di.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

/**
 * The device's own language model: Gemini Nano through ML Kit on Android, Apple Foundation Models
 * on iOS (bridged from Swift), none on desktop. Plain text in, plain text out.
 */
interface OnDeviceLanguageModel {
    /** Whether the model is on this device and ready to answer now. Never throws. */
    suspend fun isAvailable(): Boolean

    /** The model's answer to [prompt]. Throws when generation fails. */
    suspend fun generate(prompt: String): String
}

/** For platforms, devices and OS versions without an on-device model. */
object UnavailableOnDeviceLanguageModel : OnDeviceLanguageModel {
    override suspend fun isAvailable(): Boolean = false

    override suspend fun generate(prompt: String): String =
        throw UnsupportedOperationException("No on-device language model")
}

/** This platform's [OnDeviceLanguageModel]. */
internal expect fun platformOnDeviceLanguageModel(): OnDeviceLanguageModel

@BindingContainer
@ContributesTo(AppScope::class)
object OnDeviceLanguageModelComponent {
    @Provides
    @SingleIn(AppScope::class)
    fun providesOnDeviceLanguageModel(): OnDeviceLanguageModel = platformOnDeviceLanguageModel()
}
