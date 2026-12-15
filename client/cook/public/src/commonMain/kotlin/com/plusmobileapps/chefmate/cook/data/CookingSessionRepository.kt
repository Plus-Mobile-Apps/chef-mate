package com.plusmobileapps.chefmate.cook.data

import kotlinx.coroutines.flow.Flow

interface CookingSessionRepository {
    /** Recipe ids in last-selected-first order. */
    fun observeRecipeIds(): Flow<List<Long>>

    suspend fun start(recipeId: Long)

    /**
     * Replace the current cooking session with [recipeIds]: stops all in-flight recipes, starts
     * each of the new ones, and marks the first as selected so cook mode opens to it. No-op when
     * [recipeIds] is empty.
     */
    suspend fun replaceAll(recipeIds: List<Long>)

    /** Bumps the recipe's last-selected timestamp so it sorts to the top. */
    suspend fun markSelected(recipeId: Long)

    suspend fun stop(recipeIds: List<Long>)

    /**
     * The saved [CookingProgress] of [recipeId]'s session. Emits the default (first step, nothing
     * struck out) when the recipe isn't being cooked.
     */
    fun observeProgress(recipeId: Long): Flow<CookingProgress>

    /** Saves the step [recipeId]'s session is on. No-op when the recipe isn't being cooked. */
    suspend fun setCurrentStep(recipeId: Long, step: Int)

    /** Saves which ingredient lines are struck out. No-op when the recipe isn't being cooked. */
    suspend fun setCrossedOutIngredients(recipeId: Long, indexes: Set<Int>)

    suspend fun stopAll()
}
