package com.plusmobileapps.chefmate.cook.impl

import com.plusmobileapps.chefmate.cook.data.CookingProgress
import com.plusmobileapps.chefmate.cook.data.CookingSessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * In-memory [CookingSessionRepository]. [recipeIds] is the session list, last-selected first, as
 * the real one orders it; [progress] holds each session's saved progress.
 */
class FakeCookingSessionRepository(
    val recipeIds: MutableStateFlow<List<Long>> = MutableStateFlow(emptyList()),
) : CookingSessionRepository {

    val progress = MutableStateFlow<Map<Long, CookingProgress>>(emptyMap())
    var stopAllCalls = 0
        private set

    override fun observeRecipeIds(): Flow<List<Long>> = recipeIds

    override suspend fun start(recipeId: Long) {
        if (recipeId !in recipeIds.value) recipeIds.value = listOf(recipeId) + recipeIds.value
    }

    override suspend fun replaceAll(recipeIds: List<Long>) {
        if (recipeIds.isEmpty()) return
        this.recipeIds.value = recipeIds
        progress.value = emptyMap()
    }

    override suspend fun markSelected(recipeId: Long) {
        if (recipeId in recipeIds.value) {
            recipeIds.value = listOf(recipeId) + (recipeIds.value - recipeId)
        }
    }

    override suspend fun stop(recipeIds: List<Long>) {
        this.recipeIds.value = this.recipeIds.value - recipeIds.toSet()
        progress.value = progress.value - recipeIds.toSet()
    }

    override suspend fun stopAll() {
        stopAllCalls++
        recipeIds.value = emptyList()
        progress.value = emptyMap()
    }

    override fun observeProgress(recipeId: Long): Flow<CookingProgress> =
        progress.map { it[recipeId] ?: CookingProgress() }.distinctUntilChanged()

    override suspend fun setCurrentStep(recipeId: Long, step: Int) {
        update(recipeId) { it.copy(currentStep = step) }
    }

    override suspend fun setPrep(recipeId: Long, ingredient: Int, done: Boolean) {
        update(recipeId) { it.copy(prepIngredient = ingredient, isPrepDone = done) }
    }

    override suspend fun setCrossedOutIngredients(recipeId: Long, indexes: Set<Int>) {
        update(recipeId) { it.copy(crossedOutIngredients = indexes) }
    }

    private fun update(recipeId: Long, transform: (CookingProgress) -> CookingProgress) {
        if (recipeId !in recipeIds.value) return
        progress.value =
            progress.value + (recipeId to transform(progress.value[recipeId] ?: CookingProgress()))
    }
}
