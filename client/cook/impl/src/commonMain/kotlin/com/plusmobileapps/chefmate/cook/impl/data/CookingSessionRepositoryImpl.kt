package com.plusmobileapps.chefmate.cook.impl.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.plusmobileapps.chefmate.cook.data.CookingProgress
import com.plusmobileapps.chefmate.cook.data.CookingSessionRepository
import com.plusmobileapps.chefmate.database.CookingSessionQueries
import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.di.IO
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class CookingSessionRepositoryImpl(
    private val queries: CookingSessionQueries,
    @IO private val ioContext: CoroutineContext,
) : CookingSessionRepository {

    override fun observeRecipeIds(): Flow<List<Long>> =
        queries.readRecipeIds().asFlow().mapToList(ioContext)

    override suspend fun start(recipeId: Long) {
        withContext(ioContext) { queries.start(recipeId) }
    }

    override suspend fun replaceAll(recipeIds: List<Long>) {
        if (recipeIds.isEmpty()) return
        withContext(ioContext) {
            queries.transaction {
                queries.deleteAll()
                recipeIds.forEach { queries.start(it) }
                queries.markSelected(recipeIds.first())
            }
        }
    }

    override suspend fun markSelected(recipeId: Long) {
        withContext(ioContext) { queries.markSelected(recipeId) }
    }

    override suspend fun stop(recipeIds: List<Long>) {
        if (recipeIds.isEmpty()) return
        withContext(ioContext) { queries.deleteByRecipeIds(recipeIds) }
    }

    override fun observeProgress(recipeId: Long): Flow<CookingProgress> =
        queries
            .readProgress(recipeId)
            .asFlow()
            .mapToOneOrNull(ioContext)
            .map { row ->
                if (row == null) CookingProgress()
                else
                    CookingProgress(
                        currentStep = row.currentStep.toInt(),
                        crossedOutIngredients = decodeIndexes(row.crossedOutIngredients),
                        prepIngredient = row.prepIngredient.toInt(),
                        isPrepDone = row.isPrepDone,
                    )
            }
            .distinctUntilChanged()

    override suspend fun setCurrentStep(recipeId: Long, step: Int) {
        withContext(ioContext) { queries.setCurrentStep(step.toLong(), recipeId) }
    }

    override suspend fun setPrep(recipeId: Long, ingredient: Int, done: Boolean) {
        withContext(ioContext) { queries.setPrep(ingredient.toLong(), done, recipeId) }
    }

    override suspend fun setCrossedOutIngredients(recipeId: Long, indexes: Set<Int>) {
        withContext(ioContext) {
            queries.setCrossedOutIngredients(encodeIndexes(indexes), recipeId)
        }
    }

    override suspend fun stopAll() {
        withContext(ioContext) { queries.deleteAll() }
    }
}

/** Comma-separated, sorted line indexes, e.g. `"0,3,4"`; empty for none. */
internal fun encodeIndexes(indexes: Set<Int>): String = indexes.sorted().joinToString(",")

internal fun decodeIndexes(encoded: String): Set<Int> =
    encoded.split(',').mapNotNull { it.trim().toIntOrNull() }.toSet()
