package com.plusmobileapps.chefmate.screenshot

import com.plusmobileapps.chefmate.auth.data.ChefMateUser
import com.plusmobileapps.chefmate.browser.BROWSER_SEARCH_ENGINE_KEY
import com.plusmobileapps.chefmate.browser.SearchEngine
import com.plusmobileapps.chefmate.database.Database
import com.plusmobileapps.chefmate.di.CoachMarkId
import com.plusmobileapps.chefmate.family.data.FamilyRole
import com.plusmobileapps.chefmate.family.data.testing.FakeFamilyRepository
import com.plusmobileapps.chefmate.featureflag.FeatureFlag
import com.plusmobileapps.chefmate.featureflag.FeatureFlagRegistry
import com.plusmobileapps.chefmate.grocery.data.FamilyGroceryList
import com.plusmobileapps.chefmate.meal.data.MealType
import com.plusmobileapps.chefmate.recipe.data.Recipe
import kotlin.time.Clock
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn

/**
 * Fills a fresh [ScreenshotGraph] with the content the App Store and Play Store screenshots show,
 * the same on every platform. Runs once per launch, before the root BLoC is built, so the first
 * frame is already populated. Recipes keep their insertion order, so [Recipe.Samples]' first recipe
 * is always id 1 — the capture scripts open it with `chefmate://recipe/1`.
 */
object ScreenshotSeeder {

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

    /**
     * @param photoUrl resolves a bundled recipe photo (`screenshot_fixture_<name>.jpg`, by
     *   `<name>`) to a URL the image loader can open, or null if the platform build doesn't ship
     *   it.
     * @param gridView show the recipes as a photo grid (the title shot) instead of a list.
     */
    suspend fun seed(
        graph: ScreenshotGraph,
        photoUrl: (fixtureName: String) -> String?,
        gridView: Boolean = false,
    ) {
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

        // The recipe book repository creates the default book ("My Recipes") and selects it in the
        // background when it's built. Wait for that: a recipe created before it exists lands in no
        // book and is missing from the list. (Calling getDefaultBookId() here instead races that
        // creation and can make a second, empty "My Recipes".)
        val defaultBookId = graph.recipeBookRepository.activeBookId.filterNotNull().first()
        val recipes =
            Recipe.Samples.map { sample ->
                // The samples reference category id 1, but built-in categories aren't in the fresh
                // in-memory database yet at this point, so attaching one fails its foreign key.
                val created =
                    graph.recipeRepository.createRecipe(
                        sample.copy(
                            categories = emptySet(),
                            recipeBookIds = setOf(defaultBookId),
                            imageUrl = photoNames[sample.title]?.let(photoUrl),
                        ),
                    )
                // A remote id marks the row as synced, so the list shows no "Not synced" badge.
                graph.recipeQueries.updateRemoteId("screenshot-${created.id}", created.id)
                created
            }
        seedGroceries(graph)
        seedMealPlan(graph, recipes)
        val familyId = seedFamily(graph.fakeFamilyRepository)
        graph.fakeFamilyGroceryListRepository.lists[familyId] =
            mutableListOf(
                FamilyGroceryList(id = "family-list-1", name = "Weekly groceries", itemCount = 14),
                FamilyGroceryList(id = "family-list-2", name = "Taco night", itemCount = 6),
            )
        markEverythingSynced(graph.database)
        seedBookmarks(graph)
        // The recipe list reads this preference when it's created, which is after seeding.
        if (gridView) {
            graph.settings.putBoolean("recipe_list_is_grid_view", true)
        }
    }

    /**
     * Sample recipe title to its bundled photo, `screenshot_fixture_<name>.jpg`. The photos live in
     * `iosApp/iosApp/ScreenshotFixtures` and ship in debug builds only (on Android as assets).
     */
    private val photoNames: Map<String, String> =
        mapOf(
            "Pasta Carbonara" to "carbonara",
            "Margherita Pizza" to "margherita_pizza",
            "Beef Tacos" to "beef_tacos",
            "Caesar Salad" to "caesar_salad",
            "Chocolate Chip Cookies" to "chocolate_chip_cookies",
            "Chicken Curry" to "chicken_curry",
        )

    private suspend fun seedGroceries(graph: ScreenshotGraph) {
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
        graph: ScreenshotGraph,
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

    /**
     * Gives every seeded meal, grocery list and grocery item a remote id, as a completed sync
     * would, so rows don't show the "not synced" icon. Runs last: checking an item marks it dirty.
     */
    private fun markEverythingSynced(database: Database) {
        database.mealPlanQueries.getUnsynced().executeAsList().forEach {
            database.mealPlanQueries.updateRemoteId("screenshot-meal-${it.id}", it.id)
        }
        val listRemoteIds = mutableMapOf<Long, String>()
        database.groceryListQueries.getAll().executeAsList().forEach {
            val remoteId = it.remoteId ?: "screenshot-list-${it.id}"
            if (it.remoteId == null || it.isDirty) {
                database.groceryListQueries.updateRemoteId(remoteId, it.id)
            }
            listRemoteIds[it.id] = remoteId
        }
        database.groceryQueries.readAll().executeAsList().forEach {
            database.groceryQueries.updateRemoteId(
                it.remoteId ?: "screenshot-item-${it.id}",
                it.listId?.let(listRemoteIds::get),
                it.id,
            )
        }
    }

    /** Recipe sites on the browser's start page. Fictional, so no real site's brand is shown. */
    private suspend fun seedBookmarks(graph: ScreenshotGraph) {
        // Skips the browser's first-run "Choose a search engine" prompt.
        graph.settings.putString(BROWSER_SEARCH_ENGINE_KEY, SearchEngine.DUCK_DUCK_GO.id)
        listOf(
                "https://riverafamilykitchen.com" to "Rivera Family Kitchen",
                "https://weeknightplates.com" to "Weeknight Plates",
                "https://thesundaybakehouse.com" to "The Sunday Bakehouse",
                "https://greenbowldaily.com" to "Green Bowl Daily",
                "https://slowsimmer.com" to "Slow Simmer",
                "https://pastanight.com" to "Pasta Night",
            )
            .forEach { (url, title) -> graph.browserBookmarkRepository.addBookmark(url, title) }
    }

    private fun seedFamily(repository: FakeFamilyRepository): String =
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
