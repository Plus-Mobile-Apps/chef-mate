package com.plusmobileapps.chefmate.screenshot

import com.plusmobileapps.chefmate.auth.data.AuthenticationRepository
import com.plusmobileapps.chefmate.auth.data.testing.FakeAuthenticationRepository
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
import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.family.data.FamilyRepository
import com.plusmobileapps.chefmate.family.data.testing.FakeFamilyRepository
import com.plusmobileapps.chefmate.featureflag.FeatureFlags
import com.plusmobileapps.chefmate.featureflag.testing.FakeFeatureFlags
import com.plusmobileapps.chefmate.grocery.data.FamilyGroceryListRepository
import com.plusmobileapps.chefmate.grocery.data.testing.FakeFamilyGroceryListRepository
import com.plusmobileapps.chefmate.recipebook.data.FamilyRecipeBookRepository
import com.plusmobileapps.chefmate.recipebook.data.testing.FakeFamilyRecipeBookRepository
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesRepository
import com.plusmobileapps.chefmate.releasenotes.testing.FakeReleaseNotesRepository
import com.plusmobileapps.chefmate.subscription.SubscriptionRepository
import com.plusmobileapps.chefmate.subscription.testing.FakeSubscriptionRepository
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage

/**
 * The bindings every platform's screenshot graph swaps in for the production ones: a signed-in fake
 * user, fake families, flags, subscription and (empty) release notes, a Supabase client pointed at
 * a closed local port, and the query accessors over the graph's in-memory [Database].
 *
 * A screenshot graph lists this in `bindingContainers` and `excludes` the production bindings it
 * replaces (the Supabase module, auth, family, flag, subscription and release-notes impls, and the
 * database and settings components). It still provides [Database] and `Settings` itself, since both
 * are platform-specific.
 */
@BindingContainer
object ScreenshotBindings {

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
    fun supabaseClient(): SupabaseClient =
        createSupabaseClient(supabaseUrl = UNREACHABLE_URL, supabaseKey = "screenshot-mode") {
            install(Auth)
            install(Postgrest)
            install(Realtime)
            install(Storage)
            install(Functions)
        }

    // endregion

    // region Queries over the in-memory database (mirrors DatabaseComponent)

    @Provides fun groceryQueries(db: Database): GroceryQueries = db.groceryQueries

    @Provides fun groceryListQueries(db: Database): GroceryListQueries = db.groceryListQueries

    @Provides fun mealPlanQueries(db: Database): MealPlanQueries = db.mealPlanQueries

    @Provides fun recipeQueries(db: Database): RecipeQueries = db.recipeQueries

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

/** Port 9 (discard) on loopback: nothing listens there, so requests fail immediately. */
private const val UNREACHABLE_URL = "http://127.0.0.1:9"
