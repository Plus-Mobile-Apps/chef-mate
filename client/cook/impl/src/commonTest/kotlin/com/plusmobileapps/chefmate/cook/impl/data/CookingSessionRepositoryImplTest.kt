@file:Suppress("FunctionName")

package com.plusmobileapps.chefmate.cook.impl.data

import com.plusmobileapps.chefmate.cook.data.CookingProgress
import com.plusmobileapps.chefmate.database.Database
import com.plusmobileapps.chefmate.database.testing.createTestDatabase
import io.kotest.matchers.shouldBe
import kotlin.test.Test
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

class CookingSessionRepositoryImplTest {

    private val db: Database = createTestDatabase()
    private val repository =
        CookingSessionRepositoryImpl(db.cookingSessionQueries, UnconfinedTestDispatcher())

    @Test
    fun When_session_started_Then_progress_starts_at_the_first_step() = runTest {
        val recipeId = insertRecipe()
        repository.start(recipeId)

        repository.observeProgress(recipeId).first() shouldBe CookingProgress()
    }

    @Test
    fun When_progress_saved_Then_read_back() = runTest {
        val recipeId = insertRecipe()
        repository.start(recipeId)

        repository.setCurrentStep(recipeId, 3)
        repository.setCrossedOutIngredients(recipeId, setOf(4, 0, 2))

        repository.observeProgress(recipeId).first() shouldBe
            CookingProgress(currentStep = 3, crossedOutIngredients = setOf(0, 2, 4))
    }

    @Test
    fun When_mise_en_place_progress_saved_Then_read_back() = runTest {
        val recipeId = insertRecipe()
        repository.start(recipeId)

        repository.setPrep(recipeId, ingredient = 4, done = true)

        repository.observeProgress(recipeId).first() shouldBe
            CookingProgress(prepIngredient = 4, isPrepDone = true)
    }

    @Test
    fun When_session_restarted_Then_progress_kept() = runTest {
        val recipeId = insertRecipe()
        repository.start(recipeId)
        repository.setCurrentStep(recipeId, 2)

        repository.start(recipeId)

        repository.observeProgress(recipeId).first().currentStep shouldBe 2
    }

    @Test
    fun When_session_stopped_Then_progress_reset() = runTest {
        val recipeId = insertRecipe()
        repository.start(recipeId)
        repository.setCurrentStep(recipeId, 2)
        repository.setCrossedOutIngredients(recipeId, setOf(1))

        repository.stop(listOf(recipeId))
        repository.start(recipeId)

        repository.observeProgress(recipeId).first() shouldBe CookingProgress()
    }

    @Test
    fun When_indexes_encoded_Then_round_trip() {
        decodeIndexes(encodeIndexes(setOf(10, 1, 5))) shouldBe setOf(1, 5, 10)
        decodeIndexes(encodeIndexes(emptySet())) shouldBe emptySet()
    }

    private fun insertRecipe(): Long {
        db.recipeQueries.create(
            title = "Pancakes",
            description = null,
            ingredients = null,
            directions = null,
            imageUrl = null,
            sourceUrl = null,
            servings = null,
            prepTime = null,
            cookTime = null,
            totalTime = null,
            calories = null,
            starRating = null,
            isFavorite = false,
            createdAt = "2026-01-01T00:00:00Z",
            updatedAt = "2026-01-01T00:00:00Z",
            clientId = null,
            ownerId = null,
        )
        return db.recipeQueries.lastInsertId().executeAsOne().MAX!!
    }
}
