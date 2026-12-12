package com.plusmobileapps.chefmate.recipe.data.testing

import com.plusmobileapps.chefmate.recipe.data.ExtractedRecipeData
import com.plusmobileapps.chefmate.recipe.data.RecipeExtractionError
import com.plusmobileapps.chefmate.recipe.data.RecipeExtractionException
import com.plusmobileapps.chefmate.recipe.data.RecipeImageExtractor
import com.plusmobileapps.chefmate.recipe.data.RecipeImageInput

/**
 * Test [RecipeImageExtractor]. Returns [response] (or throws [error] if set) and records every
 * request's images in [calls] for assertions — a single-image call records a one-element list.
 */
class FakeRecipeImageExtractor(var response: ExtractedRecipeData? = null) : RecipeImageExtractor {

    val calls = mutableListOf<List<RecipeImageInput>>()
    var error: RecipeExtractionException? = null

    override suspend fun extractFromImages(images: List<RecipeImageInput>): ExtractedRecipeData {
        calls.add(images)
        error?.let { throw it }
        return response ?: throw RecipeExtractionException(RecipeExtractionError.EMPTY_RESPONSE)
    }
}
