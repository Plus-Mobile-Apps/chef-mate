package com.plusmobileapps.chefmate.cook.impl

import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.recipe.data.OnDeviceStepIngredientDetector
import com.plusmobileapps.chefmate.recipe.data.StepIngredientDetector
import com.russhwolf.settings.Settings
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The AI's answer to "which ingredients does each step use", cached per recipe.
 *
 * The device's own model is asked first: it's free, private and works offline. When the device has
 * none, or it fails, the cloud model is asked instead, but only when [forRecipe] is allowed to
 * (subscribers; the cloud model costs money per request).
 *
 * One request covers the whole recipe, and the answer is saved with a hash of the ingredient and
 * direction lines it was asked about, so reopening cook mode, switching recipes or moving between
 * steps never asks again. Editing the recipe changes the hash, so the next look asks afresh.
 */
@Inject
@SingleIn(AppScope::class)
class AiStepIngredients(
    private val onDevice: OnDeviceStepIngredientDetector,
    private val cloud: StepIngredientDetector,
    private val settings: Settings,
) {

    /**
     * One list of ingredient indexes per step of [steps], or null when no model could answer (no
     * on-device model and [allowCloud] false, no network, a malformed answer); the caller then
     * falls back to word matching.
     */
    suspend fun forRecipe(
        recipeId: Long,
        ingredientLines: List<String>,
        steps: List<String>,
        allowCloud: Boolean,
    ): List<List<Int>>? {
        val hash = contentHash(ingredientLines, steps)
        val key = cacheKey(recipeId)
        cached(key)
            ?.takeIf { it.hash == hash && it.steps.size == steps.size }
            ?.let {
                return it.steps
            }

        val detected =
            (if (onDevice.isAvailable()) ask(onDevice, ingredientLines, steps) else null)
                ?: (if (allowCloud) ask(cloud, ingredientLines, steps) else null)
                ?: return null
        settings.putString(
            key,
            json.encodeToString(Cached.serializer(), Cached(hash = hash, steps = detected)),
        )
        return detected
    }

    /** [detector]'s answer, or null when it failed or answered for the wrong number of steps. */
    private suspend fun ask(
        detector: StepIngredientDetector,
        ingredientLines: List<String>,
        steps: List<String>,
    ): List<List<Int>>? =
        try {
            detector.detect(ingredientLines, steps).takeIf { it.size == steps.size }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }

    private fun cached(key: String): Cached? =
        settings.getStringOrNull(key)?.let {
            runCatching { json.decodeFromString(Cached.serializer(), it) }.getOrNull()
        }

    @Serializable private data class Cached(val hash: String, val steps: List<List<Int>>)

    internal companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun cacheKey(recipeId: Long) = "cook_ai_step_ingredients_$recipeId"

        /**
         * 64-bit FNV-1a over the lines, written out by hand so the hash is the same on every
         * platform and across app versions (unlike [String.hashCode] on some targets).
         */
        fun contentHash(ingredientLines: List<String>, steps: List<String>): String {
            var hash = FNV_OFFSET
            fun add(text: String) {
                text.forEach { char ->
                    hash = (hash xor char.code.toULong()) * FNV_PRIME
                }
                // Separator, so ["ab", "c"] and ["a", "bc"] hash differently.
                hash = (hash xor 0x1FUL) * FNV_PRIME
            }
            ingredientLines.forEach(::add)
            add("\u0000steps")
            steps.forEach(::add)
            return hash.toString(16)
        }

        private const val FNV_OFFSET = 0xcbf29ce484222325UL
        private const val FNV_PRIME = 0x100000001b3UL
    }
}
