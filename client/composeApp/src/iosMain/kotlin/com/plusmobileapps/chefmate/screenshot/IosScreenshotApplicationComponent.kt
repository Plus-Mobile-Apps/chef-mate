package com.plusmobileapps.chefmate.screenshot

import com.plusmobileapps.chefmate.auth.data.AuthenticationRepository
import com.plusmobileapps.chefmate.auth.data.impl.SupabaseAuthenticationRepository
import com.plusmobileapps.chefmate.auth.data.impl.SupabaseModule
import com.plusmobileapps.chefmate.auth.data.testing.FakeAuthenticationRepository
import com.plusmobileapps.chefmate.browser.BrowserBookmarkRepository
import com.plusmobileapps.chefmate.client.database.di.DatabaseComponent
import com.plusmobileapps.chefmate.database.AiChatConversationQueries
import com.plusmobileapps.chefmate.database.AiChatMessageQueries
import com.plusmobileapps.chefmate.database.BrowserBookmarkQueries
import com.plusmobileapps.chefmate.database.BrowserHistoryQueries
import com.plusmobileapps.chefmate.database.CategoryQueries
import com.plusmobileapps.chefmate.database.CookingSessionQueries
import com.plusmobileapps.chefmate.database.Database
import com.plusmobileapps.chefmate.database.GroceryAutocompleteItemQueries
import com.plusmobileapps.chefmate.database.GroceryCategoryOverrideQueries
import com.plusmobileapps.chefmate.database.GroceryListMemberQueries
import com.plusmobileapps.chefmate.database.GroceryListQueries
import com.plusmobileapps.chefmate.database.GroceryQueries
import com.plusmobileapps.chefmate.database.MealPlanQueries
import com.plusmobileapps.chefmate.database.RecipeBookQueries
import com.plusmobileapps.chefmate.database.RecipeBookRecipeQueries
import com.plusmobileapps.chefmate.database.RecipeCategoryQueries
import com.plusmobileapps.chefmate.database.RecipeQueries
import com.plusmobileapps.chefmate.database.testing.createTestDatabase
import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.di.CoachMarkController
import com.plusmobileapps.chefmate.di.IosAppGraph
import com.plusmobileapps.chefmate.di.SettingsComponent
import com.plusmobileapps.chefmate.family.data.FamilyRepository
import com.plusmobileapps.chefmate.family.data.impl.FamilyRepositoryImpl
import com.plusmobileapps.chefmate.family.data.testing.FakeFamilyRepository
import com.plusmobileapps.chefmate.featureflag.FeatureFlags
import com.plusmobileapps.chefmate.featureflag.impl.FeatureFlagRepositoryImpl
import com.plusmobileapps.chefmate.featureflag.testing.FakeFeatureFlags
import com.plusmobileapps.chefmate.grocery.data.FamilyGroceryListRepository
import com.plusmobileapps.chefmate.grocery.data.GroceryRepository
import com.plusmobileapps.chefmate.grocery.data.impl.FamilyGroceryListRepositoryImpl
import com.plusmobileapps.chefmate.grocery.data.testing.FakeFamilyGroceryListRepository
import com.plusmobileapps.chefmate.meal.data.MealPlanRepository
import com.plusmobileapps.chefmate.recipe.data.RecipeRepository
import com.plusmobileapps.chefmate.recipebook.data.FamilyRecipeBookRepository
import com.plusmobileapps.chefmate.recipebook.data.impl.FamilyRecipeBookRepositoryImpl
import com.plusmobileapps.chefmate.recipebook.data.testing.FakeFamilyRecipeBookRepository
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesRepository
import com.plusmobileapps.chefmate.releasenotes.impl.SupabaseReleaseNotesRepository
import com.plusmobileapps.chefmate.releasenotes.testing.FakeReleaseNotesRepository
import com.plusmobileapps.chefmate.subscription.SubscriptionRepository
import com.plusmobileapps.chefmate.subscription.impl.StubSubscriptionRepository
import com.plusmobileapps.chefmate.subscription.testing.FakeSubscriptionRepository
import com.russhwolf.settings.NSUserDefaultsSettings
import com.russhwolf.settings.Settings
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIApplication

/**
 * The app graph behind screenshot mode (`-screenshotMode`, debug builds only — see
 * [com.plusmobileapps.chefmate.RootBlocProvider]). It is the production graph with everything that
 * would make a screenshot run non-deterministic swapped out:
 * - an in-memory database, so every launch starts empty and [ScreenshotSeeder] fills it
 * - a signed-in fake user, fake families, flags, subscription and (empty) release notes
 * - its own `NSUserDefaults` suite, so the run never reads or wipes the developer's real settings
 * - a Supabase client pointed at a closed local port: anything that still tries to sync fails fast
 *   instead of reaching the production backend with a fake user
 */
@SingleIn(AppScope::class)
@DependencyGraph(
    scope = AppScope::class,
    excludes =
        [
            DatabaseComponent::class,
            SettingsComponent::class,
            SupabaseModule::class,
            SupabaseAuthenticationRepository::class,
            FamilyRepositoryImpl::class,
            FamilyRecipeBookRepositoryImpl::class,
            FamilyGroceryListRepositoryImpl::class,
            FeatureFlagRepositoryImpl::class,
            StubSubscriptionRepository::class,
            SupabaseReleaseNotesRepository::class,
        ],
)
abstract class IosScreenshotApplicationComponent : IosAppGraph {
    abstract val fakeAuthenticationRepository: FakeAuthenticationRepository
    abstract val fakeFamilyRepository: FakeFamilyRepository
    abstract val recipeRepository: RecipeRepository
    abstract val groceryRepository: GroceryRepository
    abstract val mealPlanRepository: MealPlanRepository
    abstract val coachMarkController: CoachMarkController
    abstract val recipeQueries: RecipeQueries
    abstract val fakeFamilyGroceryListRepository: FakeFamilyGroceryListRepository
    abstract val database: Database
    abstract val browserBookmarkRepository: BrowserBookmarkRepository

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides application: UIApplication): IosScreenshotApplicationComponent
    }

    // region Fakes

    @Provides
    @SingleIn(AppScope::class)
    fun provideFakeAuthenticationRepository(): FakeAuthenticationRepository =
        FakeAuthenticationRepository()

    @Provides
    fun authenticationRepository(fake: FakeAuthenticationRepository): AuthenticationRepository =
        fake

    @Provides
    @SingleIn(AppScope::class)
    fun provideFakeFamilyRepository(): FakeFamilyRepository =
        FakeFamilyRepository(selfEmail = ScreenshotSeeder.USER_EMAIL)

    @Provides fun familyRepository(fake: FakeFamilyRepository): FamilyRepository = fake

    @Provides
    @SingleIn(AppScope::class)
    fun familyRecipeBookRepository(): FamilyRecipeBookRepository = FakeFamilyRecipeBookRepository()

    @Provides
    @SingleIn(AppScope::class)
    fun provideFakeFamilyGroceryListRepository(): FakeFamilyGroceryListRepository =
        FakeFamilyGroceryListRepository()

    @Provides
    fun familyGroceryListRepository(
        fake: FakeFamilyGroceryListRepository,
    ): FamilyGroceryListRepository = fake

    @Provides
    @SingleIn(AppScope::class)
    fun featureFlags(): FeatureFlags = FakeFeatureFlags(ScreenshotSeeder.featureFlags)

    @Provides
    @SingleIn(AppScope::class)
    fun subscriptionRepository(): SubscriptionRepository =
        FakeSubscriptionRepository(initiallySubscribed = true)

    @Provides
    @SingleIn(AppScope::class)
    fun releaseNotesRepository(): ReleaseNotesRepository = FakeReleaseNotesRepository()

    @Provides
    @SingleIn(AppScope::class)
    fun provideSettings(): Settings {
        val defaults = NSUserDefaults(suiteName = SETTINGS_SUITE)
        return NSUserDefaultsSettings(defaults).apply { clear() }
    }

    @Provides
    @SingleIn(AppScope::class)
    fun supabaseClient(): SupabaseClient =
        createSupabaseClient(supabaseUrl = UNREACHABLE_URL, supabaseKey = "screenshot-mode") {
            install(Auth)
            install(Postgrest)
            install(Realtime)
            install(Storage)
            install(Functions)
        }

    // endregion

    // region In-memory database (mirrors DatabaseComponent)

    @Provides @SingleIn(AppScope::class) fun database(): Database = createTestDatabase()

    @Provides fun groceryQueries(db: Database): GroceryQueries = db.groceryQueries

    @Provides fun groceryListQueries(db: Database): GroceryListQueries = db.groceryListQueries

    @Provides fun mealPlanQueries(db: Database): MealPlanQueries = db.mealPlanQueries

    @Provides fun provideRecipeQueries(db: Database): RecipeQueries = db.recipeQueries

    @Provides fun recipeBookQueries(db: Database): RecipeBookQueries = db.recipeBookQueries

    @Provides
    fun recipeBookRecipeQueries(db: Database): RecipeBookRecipeQueries = db.recipeBookRecipeQueries

    @Provides
    fun browserHistoryQueries(db: Database): BrowserHistoryQueries = db.browserHistoryQueries

    @Provides
    fun browserBookmarkQueries(db: Database): BrowserBookmarkQueries = db.browserBookmarkQueries

    @Provides
    fun cookingSessionQueries(db: Database): CookingSessionQueries = db.cookingSessionQueries

    @Provides fun categoryQueries(db: Database): CategoryQueries = db.categoryQueries

    @Provides
    fun recipeCategoryQueries(db: Database): RecipeCategoryQueries = db.recipeCategoryQueries

    @Provides fun aiChatMessageQueries(db: Database): AiChatMessageQueries = db.aiChatMessageQueries

    @Provides
    fun aiChatConversationQueries(db: Database): AiChatConversationQueries =
        db.aiChatConversationQueries

    @Provides
    fun groceryListMemberQueries(db: Database): GroceryListMemberQueries =
        db.groceryListMemberQueries

    @Provides
    fun groceryAutocompleteItemQueries(db: Database): GroceryAutocompleteItemQueries =
        db.groceryAutocompleteItemQueries

    @Provides
    fun groceryCategoryOverrideQueries(db: Database): GroceryCategoryOverrideQueries =
        db.groceryCategoryOverrideQueries

    // endregion
}

private const val SETTINGS_SUITE = "com.plusmobileapps.chefmate.screenshots"

/** Port 9 (discard) on loopback: nothing listens there, so requests fail immediately. */
private const val UNREACHABLE_URL = "http://127.0.0.1:9"
