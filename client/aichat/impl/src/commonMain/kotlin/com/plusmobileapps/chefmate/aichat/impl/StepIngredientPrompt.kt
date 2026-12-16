package com.plusmobileapps.chefmate.aichat.impl

import com.plusmobileapps.chefmate.recipe.data.IngredientSection
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The question both step-ingredient detectors ask (cloud Gemini and the on-device model), and how
 * they read the answer.
 *
 * Every ingredient is numbered with its index into the full list; section headers ("For the
 * sauce:") are left out, so their indexes are never returned. The answer is
 * `{"steps":[{"step":0,"ingredients":[1,2]}]}`; indexes the model makes up are dropped, and the
 * result always has one entry per step.
 */
internal object StepIngredientPrompt {

    private val json = Json { ignoreUnknownKeys = true }

    /** Indexes of the lines in [ingredientLines] that are ingredients rather than headers. */
    fun ingredientIndexes(ingredientLines: List<String>): List<Int> =
        ingredientLines.indices.filter { !IngredientSection.isHeader(ingredientLines[it]) }

    /**
     * The prompt. [describeJson] spells out the answer's JSON shape, for models that can't be given
     * a response schema (the on-device ones).
     */
    fun prompt(
        ingredientLines: List<String>,
        ingredientIndexes: List<Int>,
        steps: List<String>,
        describeJson: Boolean,
    ): String = buildString {
        appendLine(
            "Below are a recipe's ingredients and its direction steps, each with a number in " +
                "brackets. For every step, list the numbers of the ingredients the cook needs to " +
                "have at hand for that step. Include an ingredient when the step uses it by name " +
                "or through a reference such as \"the dry ingredients\", \"the remaining butter\" " +
                "or \"season to taste\" (salt and pepper). Leave out ingredients that an earlier " +
                "step already combined, when this step only uses that mixture (\"pour the batter " +
                "into the pan\"). A step that uses no ingredients, like preheating the oven, gets " +
                "an empty list. Only use the ingredient numbers given. Return one entry for every " +
                "step.",
        )
        if (describeJson) {
            appendLine(
                "Answer with only JSON, no other text, in exactly this shape: " +
                    """{"steps":[{"step":0,"ingredients":[1,2]},{"step":1,"ingredients":[]}]}""",
            )
        }
        appendLine()
        appendLine("Ingredients:")
        ingredientIndexes.forEach { appendLine("[$it] ${ingredientLines[it]}") }
        appendLine()
        appendLine("Steps:")
        steps.forEachIndexed { index, step -> appendLine("[$index] $step") }
    }

    /**
     * Reads the model's [answer] into one ingredient list per step. Tolerates a Markdown code fence
     * or chatter around the JSON object, which on-device models sometimes add. Throws when there is
     * no JSON object to read.
     */
    fun parse(answer: String, ingredientIndexes: List<Int>, stepCount: Int): List<List<Int>> {
        val start = answer.indexOf('{')
        val end = answer.lastIndexOf('}')
        require(start >= 0 && end > start) { "No JSON object in the answer" }
        val parsed = json.decodeFromString(StepsJson.serializer(), answer.substring(start, end + 1))
        val valid = ingredientIndexes.toSet()
        val byStep = parsed.steps.associateBy { it.step }
        return (0 until stepCount).map { step ->
            byStep[step]?.ingredients.orEmpty().filter { it in valid }.distinct().sorted()
        }
    }

    @Serializable private data class StepsJson(val steps: List<StepJson> = emptyList())

    @Serializable
    private data class StepJson(val step: Int, val ingredients: List<Int> = emptyList())
}
