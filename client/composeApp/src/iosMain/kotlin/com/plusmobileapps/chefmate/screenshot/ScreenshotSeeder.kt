package com.plusmobileapps.chefmate.screenshot

import com.plusmobileapps.chefmate.auth.data.ChefMateUser
import com.plusmobileapps.chefmate.di.CoachMarkId
import com.plusmobileapps.chefmate.family.data.FamilyRole
import com.plusmobileapps.chefmate.family.data.testing.FakeFamilyRepository
import com.plusmobileapps.chefmate.featureflag.FeatureFlag
import com.plusmobileapps.chefmate.featureflag.FeatureFlagRegistry
import com.plusmobileapps.chefmate.meal.data.MealType
import com.plusmobileapps.chefmate.recipe.data.Recipe
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

/**
 * Fills a fresh [IosScreenshotApplicationComponent] with the content the App Store screenshots
 * show. Runs once per launch, before the root BLoC is built, so the first frame is already
 * populated. Recipes keep their insertion order, so [Recipe.Samples]' first recipe is always id 1 —
 * the UI tests open it with `chefmate://recipe/1`.
 */
internal object ScreenshotSeeder {

    const val USER_EMAIL = "alex@example.com"

    /**
     * Flags the screenshots rely on. Everything else keeps its default, so a screenshot never shows
     * a feature that is still dark in production without it being listed here.
     */
    val featureFlags: Map<FeatureFlag<*>, Any> =
        mapOf(
            FeatureFlagRegistry.ManageFamily to true,
            FeatureFlagRegistry.FamilyMealPlans to true,
            FeatureFlagRegistry.FamilyGroceryLists to true,
        )

    private val coachMarks: List<String> =
        CoachMarkId.recipeDetailSequence +
            CoachMarkId.recipeListSequence +
            CoachMarkId.mealPlanSequence +
            CoachMarkId.browserSequence +
            CoachMarkId.editRecipeSequence +
            CoachMarkId.cookModeSequence +
            CoachMarkId.GROCERY_LIST_SYNC

    suspend fun seed(graph: IosScreenshotApplicationComponent) {
        graph.onboardingRepository.setOnboardingCompleted()
        // First-run coach marks would cover the buttons the tests tap and end up in the shots.
        coachMarks.forEach(graph.coachMarkController::dismiss)
        graph.fakeAuthenticationRepository.setAuthenticated(
            ChefMateUser(
                userId = "screenshot-user",
                userName = "Alex Rivera",
                userEmail = USER_EMAIL,
                userProfileImageUrl = null,
            ),
        )

        // The samples reference category id 1, but built-in categories aren't in the fresh
        // in-memory database yet at this point, so attaching one fails its foreign key.
        val recipes =
            Recipe.Samples.map {
                graph.recipeRepository.createRecipe(it.copy(categories = emptySet()))
            }
        seedGroceries(graph)
        seedMealPlan(graph, recipes)
        seedFamily(graph.fakeFamilyRepository)
    }

    private suspend fun seedGroceries(graph: IosScreenshotApplicationComponent) {
        val repository = graph.groceryRepository
        val listId = repository.ensureDefaultList()
        repository.addGroceries(
            listId = listId,
            names =
                listOf(
                    "Spaghetti",
                    "Guanciale",
                    "Large eggs",
                    "Pecorino romano",
                    "Fresh basil",
                    "San Marzano tomatoes",
                    "Fresh mozzarella",
                    "Romaine lettuce",
                    "Lemons",
                    "Coconut milk",
                    "Dark chocolate",
                    "Unsalted butter",
                ),
        )
        // A couple of crossed-off items show the list is in use.
        val checked = setOf("Lemons", "Unsalted butter")
        repository
            .getGroceries(listId)
            .first()
            .filter { it.name in checked }
            .forEach { repository.updateChecked(it, isChecked = true) }
    }

    private suspend fun seedMealPlan(
        graph: IosScreenshotApplicationComponent,
        recipes: List<Recipe>,
    ) {
        val today = Clock.System.todayIn(TimeZone.currentSystemDefault())
        fun recipe(index: Int) = recipes[index % recipes.size].id
        val plan =
            listOf(
                Triple(0, MealType.LUNCH, recipe(3)),
                Triple(0, MealType.DINNER, recipe(0)),
                Triple(0, MealType.SNACKS, recipe(4)),
                Triple(1, MealType.DINNER, recipe(5)),
                Triple(2, MealType.DINNER, recipe(2)),
                Triple(3, MealType.LUNCH, recipe(3)),
                Triple(3, MealType.DINNER, recipe(1)),
                Triple(4, MealType.DINNER, recipe(0)),
            )
        for ((dayOffset, mealType, recipeId) in plan) {
            graph.mealPlanRepository.addMeal(
                recipeId = recipeId,
                date = today.plus(DatePeriod(days = dayOffset)).toString(),
                mealType = mealType,
            )
        }
    }

    private fun seedFamily(repository: FakeFamilyRepository) {
        repository.seedFamily(
            name = "The Rivera Family",
            myRole = FamilyRole.OWNER,
            others =
                listOf(
                    FakeFamilyRepository.SeedMember(
                        email = "sam@example.com",
                        role = FamilyRole.ADMIN,
                        name = "Sam Rivera",
                    ),
                    FakeFamilyRepository.SeedMember(
                        email = "maya@example.com",
                        role = FamilyRole.MEMBER,
                        name = "Maya Rivera",
                    ),
                    FakeFamilyRepository.SeedMember(
                        email = "leo@example.com",
                        role = FamilyRole.MEMBER,
                        name = "Leo Rivera",
                    ),
                ),
        )
    }
}
