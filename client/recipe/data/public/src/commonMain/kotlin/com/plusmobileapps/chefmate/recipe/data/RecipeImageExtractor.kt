package com.plusmobileapps.chefmate.recipe.data

/**
 * Extracts a recipe from one or more images — photos of cookbook pages, food labels, screenshots,
 * or handwritten cards — into [ExtractedRecipeData].
 *
 * Implemented by the Gemini-backed extractor so both the AI-chat photo-attach flow and the
 * standalone "Scan from photo" flow can reuse one vision call. Lives in the public layer (rather
 * than `aichat/impl`) so the recipe flow can inject it without depending on another `impl` module.
 */
interface RecipeImageExtractor {
    /** Extracts a recipe from a single image. */
    suspend fun extractFromImage(bytes: ByteArray, mimeType: String): ExtractedRecipeData =
        extractFromImages(listOf(RecipeImageInput(bytes = bytes, mimeType = mimeType)))

    /**
     * Extracts one recipe spread across [images] — e.g. a cookbook recipe that continues onto the
     * next page, or separate shots of the ingredients and the method — in a single request, so the
     * model merges them into one recipe rather than returning a partial one per photo.
     */
    suspend fun extractFromImages(images: List<RecipeImageInput>): ExtractedRecipeData
}

/** One encoded image handed to [RecipeImageExtractor.extractFromImages]. */
data class RecipeImageInput(val bytes: ByteArray, val mimeType: String) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RecipeImageInput) return false
        return mimeType == other.mimeType && bytes.contentEquals(other.bytes)
    }

    override fun hashCode(): Int = 31 * bytes.contentHashCode() + mimeType.hashCode()
}

/** The distinct ways recipe extraction (from chat text or an image) can fail. */
enum class RecipeExtractionError {
    /** No Gemini API key is configured. */
    MISSING_API_KEY,
    /** The network request to Gemini failed. */
    REQUEST_FAILED,
    /** Gemini returned no usable candidate/content. */
    EMPTY_RESPONSE,
    /** Gemini's structured-output payload couldn't be parsed as a recipe. */
    MALFORMED_JSON,
    /** A recipe was parsed but is missing required fields (title, ingredients, or directions). */
    INCOMPLETE_RECIPE,
}

/**
 * Thrown when recipe extraction fails. [error] is a typed [RecipeExtractionError] so callers can
 * branch exhaustively (e.g. surface a "missing API key" message) without matching on strings.
 */
class RecipeExtractionException(val error: RecipeExtractionError, cause: Throwable? = null) :
    RuntimeException(error.name, cause)
