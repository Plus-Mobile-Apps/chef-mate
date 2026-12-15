package com.plusmobileapps.chefmate.aichat.impl

import android.os.Build
import androidx.annotation.RequiresApi
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlin.coroutines.cancellation.CancellationException

/** Gemini Nano needs Android 8.0 (API 26); the app still runs on 24 and 25 without it. */
internal actual fun platformOnDeviceLanguageModel(): OnDeviceLanguageModel =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        GeminiNanoLanguageModel()
    } else {
        UnavailableOnDeviceLanguageModel
    }

/**
 * Gemini Nano through the ML Kit GenAI Prompt API (AICore). Only used once the model is already on
 * the device: we never start its download ourselves, since a cook mode hint isn't worth a
 * multi-gigabyte download the user didn't ask for.
 */
@RequiresApi(Build.VERSION_CODES.O)
private class GeminiNanoLanguageModel : OnDeviceLanguageModel {

    private val model: GenerativeModel by lazy { Generation.getClient() }

    override suspend fun isAvailable(): Boolean =
        try {
            model.checkStatus() == FeatureStatus.AVAILABLE
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Unsupported device, unlocked bootloader, AICore missing or still setting up.
            false
        }

    override suspend fun generate(prompt: String): String {
        val response =
            model.generateContent(
                generateContentRequest(TextPart(prompt)) {
                    // Matching is a lookup, not creative writing: keep the answer stable.
                    temperature = 0f
                },
            )
        return response.candidates.firstOrNull()?.text
            ?: throw IllegalStateException("Gemini Nano returned no candidate")
    }
}
