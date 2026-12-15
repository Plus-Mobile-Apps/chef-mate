package com.plusmobileapps.chefmate.screenshot

import com.plusmobileapps.chefmate.auth.data.testing.FakeAuthenticationRepository
import com.plusmobileapps.chefmate.browser.BrowserBookmarkRepository
import com.plusmobileapps.chefmate.database.Database
import com.plusmobileapps.chefmate.database.RecipeQueries
import com.plusmobileapps.chefmate.di.CoachMarkController
import com.plusmobileapps.chefmate.di.OnboardingRepository
import com.plusmobileapps.chefmate.family.data.testing.FakeFamilyRepository
import com.plusmobileapps.chefmate.grocery.data.GroceryRepository
import com.plusmobileapps.chefmate.grocery.data.testing.FakeFamilyGroceryListRepository
import com.plusmobileapps.chefmate.meal.data.MealPlanRepository
import com.plusmobileapps.chefmate.recipe.data.RecipeRepository
import com.plusmobileapps.chefmate.recipebook.data.RecipeBookRepository
import com.russhwolf.settings.Settings

/**
 * What [ScreenshotSeeder] reads from a screenshot graph. Each platform's screenshot
 * `@DependencyGraph` implements it alongside its app graph interface.
 */
interface ScreenshotGraph {
    val fakeAuthenticationRepository: FakeAuthenticationRepository
    val fakeFamilyRepository: FakeFamilyRepository
    val fakeFamilyGroceryListRepository: FakeFamilyGroceryListRepository
    val recipeRepository: RecipeRepository
    val recipeQueries: RecipeQueries
    val recipeBookRepository: RecipeBookRepository
    val groceryRepository: GroceryRepository
    val mealPlanRepository: MealPlanRepository
    val browserBookmarkRepository: BrowserBookmarkRepository
    val coachMarkController: CoachMarkController
    val onboardingRepository: OnboardingRepository
    val settings: Settings
    val database: Database
}
