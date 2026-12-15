package com.plusmobileapps.chefmate.ondevice

import com.plusmobileapps.chefmate.aichat.impl.OnDeviceLanguageModel
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * The on-device language model as Swift implements it (Apple Foundation Models is Swift-only).
 * Callback-based because Swift can't implement a Kotlin `suspend fun`. Registered at launch with
 * [com.plusmobileapps.chefmate.RootBlocProvider.registerOnDeviceTextGenerator].
 */
interface OnDeviceTextGenerator {
    /** Whether the model is on this device and ready to answer now. */
    fun isAvailable(): Boolean

    /** Answers [prompt], calling [callback] exactly once, on any thread. */
    fun generate(prompt: String, callback: OnDeviceTextCallback)
}

/** Receives one [OnDeviceTextGenerator.generate] result. */
interface OnDeviceTextCallback {
    fun onResult(text: String)

    fun onError(message: String)
}

/** Adapts the Swift [generator] to the Kotlin [OnDeviceLanguageModel]. */
internal class SwiftOnDeviceLanguageModel(private val generator: OnDeviceTextGenerator) :
    OnDeviceLanguageModel {

    override suspend fun isAvailable(): Boolean = generator.isAvailable()

    override suspend fun generate(prompt: String): String = suspendCancellableCoroutine { cont ->
        generator.generate(
            prompt,
            object : OnDeviceTextCallback {
                override fun onResult(text: String) {
                    if (cont.isActive) cont.resume(text)
                }

                override fun onError(message: String) {
                    if (cont.isActive) cont.resumeWithException(IllegalStateException(message))
                }
            },
        )
    }
}
