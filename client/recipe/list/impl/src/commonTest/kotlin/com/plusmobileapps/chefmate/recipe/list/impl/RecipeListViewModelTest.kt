@file:Suppress("FunctionName")
@file:OptIn(ExperimentalCoroutinesApi::class, ExperimentalTime::class)

package com.plusmobileapps.chefmate.recipe.list.impl

import app.cash.turbine.test
import com.plusmobileapps.chefmate.cook.data.CookingSessionRepository
import com.plusmobileapps.chefmate.di.CoachMarkController
import com.plusmobileapps.chefmate.di.CoachMarkId
import com.plusmobileapps.chefmate.featureflag.FeatureFlagRegistry
import com.plusmobileapps.chefmate.featureflag.testing.FakeFeatureFlags
import com.plusmobileapps.chefmate.recipe.data.BuiltinCategory
import com.plusmobileapps.chefmate.recipe.data.Category
import com.plusmobileapps.chefmate.recipe.data.ExtractedRecipeData
import com.plusmobileapps.chefmate.recipe.data.Recipe
import com.plusmobileapps.chefmate.recipe.data.RecipeExtractionError
import com.plusmobileapps.chefmate.recipe.data.RecipeExtractionException
import com.plusmobileapps.chefmate.recipe.data.SyncStatus
import com.plusmobileapps.chefmate.recipe.data.testing.FakeCategoryRepository
import com.plusmobileapps.chefmate.recipe.data.testing.FakePendingRecipePhotoStore
import com.plusmobileapps.chefmate.recipe.data.testing.FakeRecipeImageExtractor
import com.plusmobileapps.chefmate.recipe.data.testing.FakeRecipeRepository
import com.plusmobileapps.chefmate.recipe.list.RecipeFilterOption
import com.plusmobileapps.chefmate.recipe.list.RecipeSortOption
import com.plusmobileapps.chefmate.recipebook.data.RecipeBook
import com.plusmobileapps.chefmate.recipebook.data.testing.FakeRecipeBookCollaborationRepository
import com.plusmobileapps.chefmate.recipebook.data.testing.FakeRecipeBookRepository
import com.plusmobileapps.chefmate.subscription.testing.FakeSubscriptionRepository
import com.plusmobileapps.chefmate.text.FixedString
import com.plusmobileapps.chefmate.text.PhraseModel
import com.russhwolf.settings.MapSettings
import com.russhwolf.settings.Settings
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.matcher.any
import dev.mokkery.mock
import dev.mokkery.verify
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlin.test.Test
import kotlin.time.ExperimentalTime
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

class RecipeListViewModelTest {

    private val recipes = MutableStateFlow<List<Recipe>>(emptyList())
    private val repository = FakeRecipeRepository(recipes)
    private val cookingSessionRepository: CookingSessionRepository = mock {
        every { observeRecipeIds() } returns MutableStateFlow(emptyList())
    }
    private val settings: Settings = mock {
        every { getBoolean("recipe_list_is_grid_view", false) } returns false
        every { getString("recipe_list_sort_option", "RECENTLY_ADDED") } returns "RECENTLY_ADDED"
        every { getString("recipe_list_active_filters", "") } returns ""
        every { getString("recipe_list_active_categories", "") } returns ""
        every { getString("recipe_list_active_user_categories", "") } returns ""
        every { putBoolean(any(), any()) } returns Unit
        every { putString(any(), any()) } returns Unit
    }
    private val categoryRepository = FakeCategoryRepository()
    private val imageExtractor = FakeRecipeImageExtractor()
    private val pendingPhotoStore = FakePendingRecipePhotoStore()
    private val featureFlags = FakeFeatureFlags()
    private val subscriptionRepository = FakeSubscriptionRepository(initiallySubscribed = true)
    private val recipeBookRepository = FakeRecipeBookRepository(MutableStateFlow(emptyList()))
    private val collaborationRepository = FakeRecipeBookCollaborationRepository()
    private val coachMarkController = CoachMarkController(MapSettings())
    private val viewModel =
        RecipeListViewModel(
            mainContext = UnconfinedTestDispatcher(),
            repository = repository,
            recipeBookRepository = recipeBookRepository,
            collaborationRepository = collaborationRepository,
            categoryRepository = categoryRepository,
            cookingSessionRepository = cookingSessionRepository,
            imageExtractor = imageExtractor,
            pendingPhotoStore = pendingPhotoStore,
            featureFlags = featureFlags,
            subscriptionRepository = subscriptionRepository,
            settings = settings,
            coachMarkController = coachMarkController,
        )

    @Test
    fun When_scan_succeeds_Then_emits_recipe_stores_photo_and_clears_scanning() =
        runTest(UnconfinedTestDispatcher()) {
            imageExtractor.response = sampleExtracted()
            val bytes = byteArrayOf(1, 2, 3)

            viewModel.scannedRecipe.test {
                viewModel.scanRecipeFromPhoto(bytes, "jpg")
                awaitItem() shouldBe sampleExtracted()
                cancelAndIgnoreRemainingEvents()
            }

            pendingPhotoStore.consume()?.fileExtension shouldBe "jpg"
            imageExtractor.calls.single().mimeType shouldBe "image/jpeg"
            viewModel.state.value.isScanning shouldBe false
            viewModel.state.value.scanError shouldBe null
        }

    @Test
    fun Given_not_subscribed_When_scan_requested_Then_premium_required_and_nothing_extracted() {
        subscriptionRepository.setSubscribed(false)

        viewModel.scanRecipeFromPhoto(byteArrayOf(1), "jpg")

        viewModel.state.value.showScanPremiumRequiredDialog shouldBe true
        viewModel.state.value.isScanning shouldBe false
        imageExtractor.calls shouldBe emptyList()
        pendingPhotoStore.consume() shouldBe null

        viewModel.dismissScanPremiumRequired()
        viewModel.state.value.showScanPremiumRequiredDialog shouldBe false
    }

    @Test
    fun When_entitlement_changes_Then_state_tracks_it() {
        viewModel.state.value.isSubscribed shouldBe true
        subscriptionRepository.setSubscribed(false)
        viewModel.state.value.isSubscribed shouldBe false
    }

    @Test
    fun When_scan_fails_with_missing_api_key_Then_scan_error_set() {
        imageExtractor.error = RecipeExtractionException(RecipeExtractionError.MISSING_API_KEY)

        viewModel.scanRecipeFromPhoto(byteArrayOf(1), "jpg")

        (viewModel.state.value.scanError != null) shouldBe true
        viewModel.state.value.isScanning shouldBe false
    }

    @Test
    fun When_scan_fails_generically_Then_scan_error_set_and_dismissable() {
        imageExtractor.error = RecipeExtractionException(RecipeExtractionError.MALFORMED_JSON)

        viewModel.scanRecipeFromPhoto(byteArrayOf(1), "jpg")
        (viewModel.state.value.scanError != null) shouldBe true

        viewModel.dismissScanError()
        viewModel.state.value.scanError shouldBe null
    }

    @Test
    fun When_scan_flag_disabled_Then_state_scan_from_photo_disabled() {
        // Class-level viewModel uses default flags (scan_recipe_from_photo = false).
        viewModel.state.value.isScanFromPhotoEnabled shouldBe false
    }

    @Test
    fun When_invite_accepted_Then_repository_called_and_invites_reloaded() =
        runTest(UnconfinedTestDispatcher()) {
            collaborationRepository.invites.add(
                com.plusmobileapps.chefmate.recipebook.data.RecipeBookInvite(
                    memberId = "m1",
                    bookName = "Shared Book",
                    role = com.plusmobileapps.chefmate.recipebook.data.RecipeBookRole.EDITOR,
                ),
            )
            val vm =
                RecipeListViewModel(
                    mainContext = UnconfinedTestDispatcher(),
                    repository = repository,
                    recipeBookRepository = recipeBookRepository,
                    collaborationRepository = collaborationRepository,
                    categoryRepository = categoryRepository,
                    cookingSessionRepository = cookingSessionRepository,
                    imageExtractor = imageExtractor,
                    pendingPhotoStore = pendingPhotoStore,
                    featureFlags = featureFlags,
                    subscriptionRepository = subscriptionRepository,
                    settings = settings,
                    coachMarkController = CoachMarkController(MapSettings()),
                )

            vm.state.value.pendingInvites.map { it.memberId } shouldBe listOf("m1")

            vm.acceptInvite("m1")

            collaborationRepository.accepted shouldBe listOf("m1")
            vm.state.value.pendingInvites.isEmpty() shouldBe true
        }

    @Test
    fun When_pull_to_refresh_Then_pending_invites_reloaded() =
        runTest(UnconfinedTestDispatcher()) {
            // The screen opened before any invite existed, so the banner starts empty.
            viewModel.state.value.pendingInvites.isEmpty() shouldBe true

            // An invitation arrives while the list is already on screen.
            collaborationRepository.invites.add(
                com.plusmobileapps.chefmate.recipebook.data.RecipeBookInvite(
                    memberId = "m9",
                    bookName = "Late Book",
                    role = com.plusmobileapps.chefmate.recipebook.data.RecipeBookRole.EDITOR,
                ),
            )

            viewModel.onSyncClicked()

            viewModel.state.value.pendingInvites.map { it.memberId } shouldBe listOf("m9")
        }

    @Test
    fun When_scan_flag_enabled_Then_state_scan_from_photo_enabled() {
        val flags = FakeFeatureFlags(mapOf(FeatureFlagRegistry.ScanRecipeFromPhoto to true))
        val vm =
            RecipeListViewModel(
                mainContext = UnconfinedTestDispatcher(),
                repository = repository,
                recipeBookRepository = recipeBookRepository,
                collaborationRepository = FakeRecipeBookCollaborationRepository(),
                categoryRepository = categoryRepository,
                cookingSessionRepository = cookingSessionRepository,
                imageExtractor = imageExtractor,
                pendingPhotoStore = pendingPhotoStore,
                featureFlags = flags,
                subscriptionRepository = subscriptionRepository,
                settings = settings,
                coachMarkController = CoachMarkController(MapSettings()),
            )

        vm.state.value.isScanFromPhotoEnabled shouldBe true
    }

    private fun sampleExtracted() =
        ExtractedRecipeData(
            title = "Scanned",
            description = null,
            ingredients = listOf("flour"),
            directions = listOf("mix"),
            imageUrl = null,
            sourceUrl = "",
            servings = null,
            prepTime = null,
            cookTime = null,
            totalTime = null,
            calories = null,
        )

    private fun recipe(
        id: Long,
        title: String = "Recipe $id",
        isFavorite: Boolean = false,
        starRating: Int? = null,
        totalTime: Int? = null,
        category: BuiltinCategory? = null,
        recipeBookIds: Set<Long> = emptySet(),
        createdAt: Instant = Instant.fromEpochSeconds(id * 1000),
    ) =
        Recipe(
            id = id,
            title = title,
            description = null,
            ingredients = "",
            directions = "",
            imageUrl = null,
            sourceUrl = null,
            servings = null,
            prepTime = null,
            cookTime = null,
            totalTime = totalTime,
            calories = null,
            starRating = starRating,
            isFavorite = isFavorite,
            recipeBookIds = recipeBookIds,
            categories =
                category?.let {
                    setOf(Category(id = it.ordinal + 1L, name = it.id, builtinId = it.id))
                } ?: emptySet(),
            syncStatus = SyncStatus.NOT_SYNCED,
            createdAt = createdAt,
            updatedAt = createdAt,
        )

    @Test
    fun initial_state_has_empty_recipes_and_default_sort() {
        val state = viewModel.state.value
        state.recipes shouldBe emptyList()
        state.currentSort shouldBe RecipeSortOption.RECENTLY_ADDED
        state.activeFilters shouldBe emptySet()
        state.isGridView shouldBe false
    }

    @Test
    fun When_recipes_emitted_Then_state_updated() = runTest {
        viewModel.state.test {
            awaitItem().recipes shouldBe emptyList()
            val items = listOf(recipe(1), recipe(2))
            recipes.value = items
            val state = awaitItem()
            state.isLoading shouldBe false
            state.recipes shouldBe items
        }
    }

    @Test
    fun When_delete_recipe_Then_repository_removes_it() = runTest {
        recipes.value = listOf(recipe(1), recipe(2))
        viewModel.deleteRecipe(1)
        recipes.value.map { it.id } shouldBe listOf(2L)
    }

    @Test
    fun When_toggle_favorite_Then_recipe_favorite_is_flipped() = runTest {
        recipes.value = listOf(recipe(1, isFavorite = false))
        viewModel.toggleFavorite(1)
        recipes.value.first().isFavorite shouldBe true
    }

    @Test
    fun When_sort_alphabetical_asc_Then_displayRecipes_sorted_by_title() {
        recipes.value = listOf(recipe(1, title = "Zucchini"), recipe(2, title = "Apple"))
        viewModel.updateSort(RecipeSortOption.ALPHABETICAL_ASC)
        viewModel.state.value.displayRecipes.map { it.title } shouldBe listOf("Apple", "Zucchini")
    }

    @Test
    fun When_sort_alphabetical_desc_Then_displayRecipes_sorted_descending() {
        recipes.value = listOf(recipe(1, title = "Apple"), recipe(2, title = "Zucchini"))
        viewModel.updateSort(RecipeSortOption.ALPHABETICAL_DESC)
        viewModel.state.value.displayRecipes.map { it.title } shouldBe listOf("Zucchini", "Apple")
    }

    @Test
    fun When_sort_oldest_first_Then_displayRecipes_sorted_by_createdAt_ascending() {
        val old = recipe(1, createdAt = Instant.fromEpochSeconds(100))
        val newer = recipe(2, createdAt = Instant.fromEpochSeconds(200))
        recipes.value = listOf(newer, old)
        viewModel.updateSort(RecipeSortOption.OLDEST_FIRST)
        viewModel.state.value.displayRecipes.map { it.id } shouldBe listOf(1L, 2L)
    }

    @Test
    fun When_sort_recently_added_Then_displayRecipes_sorted_by_createdAt_descending() {
        val old = recipe(1, createdAt = Instant.fromEpochSeconds(100))
        val newer = recipe(2, createdAt = Instant.fromEpochSeconds(200))
        recipes.value = listOf(old, newer)
        viewModel.updateSort(RecipeSortOption.RECENTLY_ADDED)
        viewModel.state.value.displayRecipes.map { it.id } shouldBe listOf(2L, 1L)
    }

    @Test
    fun When_sort_top_rated_Then_rated_first_descending_then_unrated_alphabetical() {
        val unratedZ = recipe(1, title = "Zucchini", starRating = null)
        val threeStars = recipe(2, title = "Bread", starRating = 3)
        val fiveStars = recipe(3, title = "Cake", starRating = 5)
        val unratedA = recipe(4, title = "Apple", starRating = null)
        recipes.value = listOf(unratedZ, threeStars, fiveStars, unratedA)
        viewModel.updateSort(RecipeSortOption.TOP_RATED)
        // Highest rating first, descending by stars, then unrated at the bottom alphabetically.
        viewModel.state.value.displayRecipes.map { it.id } shouldBe listOf(3L, 2L, 4L, 1L)
    }

    @Test
    fun When_filter_favorites_Then_only_favorites_shown() {
        recipes.value = listOf(recipe(1, isFavorite = true), recipe(2, isFavorite = false))
        viewModel.toggleFilter(RecipeFilterOption.FAVORITES)
        viewModel.state.value.displayRecipes.map { it.id } shouldBe listOf(1L)
        viewModel.state.value.activeFilters shouldBe setOf(RecipeFilterOption.FAVORITES)
    }

    @Test
    fun When_filter_rated_Then_only_rated_shown() {
        recipes.value = listOf(recipe(1, starRating = 4), recipe(2, starRating = null))
        viewModel.toggleFilter(RecipeFilterOption.RATED)
        viewModel.state.value.displayRecipes.map { it.id } shouldBe listOf(1L)
    }

    @Test
    fun When_filter_quick_recipes_Then_only_30min_or_less_shown() {
        recipes.value =
            listOf(
                recipe(1, totalTime = 15),
                recipe(2, totalTime = 30),
                recipe(3, totalTime = 60),
                recipe(4, totalTime = null),
            )
        viewModel.toggleFilter(RecipeFilterOption.QUICK_RECIPES)
        val ids = viewModel.state.value.displayRecipes.map { it.id }.toSet()
        ids shouldBe setOf(1L, 2L)
    }

    @Test
    fun When_filter_toggled_twice_Then_filter_removed() {
        recipes.value = listOf(recipe(1, isFavorite = true), recipe(2, isFavorite = false))
        viewModel.toggleFilter(RecipeFilterOption.FAVORITES)
        viewModel.state.value.activeFilters shouldBe setOf(RecipeFilterOption.FAVORITES)
        viewModel.toggleFilter(RecipeFilterOption.FAVORITES)
        viewModel.state.value.activeFilters shouldBe emptySet()
        viewModel.state.value.displayRecipes.size shouldBe 2
    }

    @Test
    fun When_multiple_filters_applied_Then_all_must_match() {
        recipes.value =
            listOf(
                recipe(1, isFavorite = true, starRating = 5),
                recipe(2, isFavorite = true, starRating = null),
                recipe(3, isFavorite = false, starRating = 5),
            )
        viewModel.toggleFilter(RecipeFilterOption.FAVORITES)
        viewModel.toggleFilter(RecipeFilterOption.RATED)
        viewModel.state.value.displayRecipes.map { it.id } shouldBe listOf(1L)
    }

    @Test
    fun When_toggle_view_mode_Then_isGridView_flipped_and_persisted() {
        viewModel.state.value.isGridView shouldBe false
        viewModel.toggleViewMode()
        viewModel.state.value.isGridView shouldBe true
        verify { settings.putBoolean("recipe_list_is_grid_view", true) }
    }

    @Test
    fun When_settings_has_grid_view_true_Then_initial_state_is_grid() {
        val gridSettings: Settings = mock {
            every { getBoolean("recipe_list_is_grid_view", false) } returns true
            every { getString("recipe_list_sort_option", "RECENTLY_ADDED") } returns
                "RECENTLY_ADDED"
            every { getString("recipe_list_active_filters", "") } returns ""
            every { getString("recipe_list_active_categories", "") } returns ""
            every { getString("recipe_list_active_user_categories", "") } returns ""
        }
        val vm =
            RecipeListViewModel(
                mainContext = UnconfinedTestDispatcher(),
                repository = FakeRecipeRepository(),
                recipeBookRepository = FakeRecipeBookRepository(MutableStateFlow(emptyList())),
                collaborationRepository = FakeRecipeBookCollaborationRepository(),
                categoryRepository = FakeCategoryRepository(),
                cookingSessionRepository = cookingSessionRepository,
                imageExtractor = imageExtractor,
                pendingPhotoStore = pendingPhotoStore,
                featureFlags = featureFlags,
                subscriptionRepository = subscriptionRepository,
                settings = gridSettings,
                coachMarkController = CoachMarkController(MapSettings()),
            )
        vm.state.value.isGridView shouldBe true
    }

    @Test
    fun When_search_query_set_Then_recipes_filtered_by_title() {
        recipes.value =
            listOf(
                recipe(1, title = "Chicken Parmesan"),
                recipe(2, title = "Beef Stew"),
                recipe(3, title = "Chicken Alfredo"),
            )
        viewModel.updateSearchQuery("chicken")
        viewModel.state.value.displayRecipes.map { it.id }.toSet() shouldBe setOf(1L, 3L)
    }

    @Test
    fun When_search_query_cleared_Then_all_recipes_shown() {
        recipes.value = listOf(recipe(1, title = "Chicken"), recipe(2, title = "Beef"))
        viewModel.updateSearchQuery("chicken")
        viewModel.state.value.displayRecipes.size shouldBe 1
        viewModel.updateSearchQuery("")
        viewModel.state.value.displayRecipes.size shouldBe 2
    }

    @Test
    fun When_search_query_matches_no_recipes_Then_empty_list() {
        recipes.value = listOf(recipe(1, title = "Chicken"), recipe(2, title = "Beef"))
        viewModel.updateSearchQuery("pizza")
        viewModel.state.value.displayRecipes shouldBe emptyList()
        viewModel.state.value.isSearchActive shouldBe true
    }

    @Test
    fun When_screen_opens_Then_first_coach_mark_active() {
        viewModel.state.value.activeCoachMark shouldBe CoachMarkId.RECIPE_LIST_ADD
    }

    @Test
    fun When_active_coach_mark_dismissed_Then_persisted_and_next_shown() {
        viewModel.dismissCoachMark(CoachMarkId.RECIPE_LIST_ADD)

        coachMarkController.hasSeen(CoachMarkId.RECIPE_LIST_ADD) shouldBe true
        viewModel.state.value.activeCoachMark shouldBe CoachMarkId.RECIPE_LIST_VIEW_MODE
    }

    @Test
    fun When_dismissing_a_coach_mark_that_is_not_active_Then_ignored() {
        // The view-mode mark is queued behind the add mark, so dismissing it does nothing yet.
        viewModel.dismissCoachMark(CoachMarkId.RECIPE_LIST_VIEW_MODE)

        coachMarkController.hasSeen(CoachMarkId.RECIPE_LIST_VIEW_MODE) shouldBe false
        viewModel.state.value.activeCoachMark shouldBe CoachMarkId.RECIPE_LIST_ADD
    }

    // region Recipe-book scope / "All recipes"

    /** Books id 1 & 3 from the sample set, with one recipe filed under each. */
    private fun twoBookViewModel(): RecipeListViewModel {
        recipes.value =
            listOf(
                recipe(1, title = "Carbonara", recipeBookIds = setOf(1L)),
                recipe(2, title = "Stollen", recipeBookIds = setOf(3L)),
            )
        return RecipeListViewModel(
            mainContext = UnconfinedTestDispatcher(),
            repository = repository,
            recipeBookRepository = FakeRecipeBookRepository(MutableStateFlow(RecipeBook.Samples)),
            collaborationRepository = FakeRecipeBookCollaborationRepository(),
            categoryRepository = categoryRepository,
            cookingSessionRepository = cookingSessionRepository,
            imageExtractor = imageExtractor,
            pendingPhotoStore = pendingPhotoStore,
            featureFlags = featureFlags,
            subscriptionRepository = subscriptionRepository,
            settings = settings,
            coachMarkController = CoachMarkController(MapSettings()),
        )
    }

    @Test
    fun When_a_book_is_active_Then_only_its_recipes_are_shown() {
        val vm = twoBookViewModel()
        // Active book defaults to the first sample book (id 1).
        vm.state.value.isAllRecipesSelected shouldBe false
        vm.state.value.activeBook?.id shouldBe 1L
        vm.state.value.displayRecipes.map { it.id } shouldBe listOf(1L)
    }

    @Test
    fun When_select_all_recipes_Then_every_book_is_spanned_and_flag_set() {
        val vm = twoBookViewModel()

        vm.selectAllRecipes()

        vm.state.value.isAllRecipesSelected shouldBe true
        vm.state.value.activeBook shouldBe null
        vm.state.value.displayRecipes.map { it.id }.toSet() shouldBe setOf(1L, 2L)
    }

    @Test
    fun When_all_recipes_selected_Then_search_spans_every_book() {
        val vm = twoBookViewModel()
        // Scoped to book 1, a search for the book-3 recipe finds nothing.
        vm.updateSearchQuery("stollen")
        vm.state.value.displayRecipes shouldBe emptyList()

        vm.selectAllRecipes()

        // The query is retained and now matches across all books.
        vm.state.value.displayRecipes.map { it.id } shouldBe listOf(2L)
    }

    // endregion

    @Test
    fun When_search_is_case_insensitive_Then_matches_regardless_of_case() {
        recipes.value = listOf(recipe(1, title = "Chicken Parmesan"))
        viewModel.updateSearchQuery("CHICKEN")
        viewModel.state.value.displayRecipes.size shouldBe 1
    }

    @Test
    fun When_search_and_filter_combined_Then_both_applied() {
        recipes.value =
            listOf(
                recipe(1, title = "Chicken Parmesan", isFavorite = true),
                recipe(2, title = "Chicken Alfredo", isFavorite = false),
                recipe(3, title = "Beef Stew", isFavorite = true),
            )
        viewModel.updateSearchQuery("chicken")
        viewModel.toggleFilter(RecipeFilterOption.FAVORITES)
        viewModel.state.value.displayRecipes.map { it.id } shouldBe listOf(1L)
    }

    @Test
    fun When_filter_and_sort_combined_Then_both_applied() {
        recipes.value =
            listOf(
                recipe(1, title = "Zucchini", isFavorite = true),
                recipe(2, title = "Apple", isFavorite = true),
                recipe(3, title = "Banana", isFavorite = false),
            )
        viewModel.toggleFilter(RecipeFilterOption.FAVORITES)
        viewModel.updateSort(RecipeSortOption.ALPHABETICAL_ASC)
        viewModel.state.value.displayRecipes.map { it.title } shouldBe listOf("Apple", "Zucchini")
    }

    // region Persistence tests

    @Test
    fun When_sort_updated_Then_persisted_to_settings() {
        viewModel.updateSort(RecipeSortOption.ALPHABETICAL_ASC)
        verify { settings.putString("recipe_list_sort_option", "ALPHABETICAL_ASC") }
    }

    @Test
    fun When_settings_has_sort_option_Then_initial_state_uses_it() {
        val sortSettings: Settings = mock {
            every { getBoolean("recipe_list_is_grid_view", false) } returns false
            every { getString("recipe_list_sort_option", "RECENTLY_ADDED") } returns "TOP_RATED"
            every { getString("recipe_list_active_filters", "") } returns ""
            every { getString("recipe_list_active_categories", "") } returns ""
            every { getString("recipe_list_active_user_categories", "") } returns ""
        }
        val vm =
            RecipeListViewModel(
                mainContext = UnconfinedTestDispatcher(),
                repository = FakeRecipeRepository(),
                recipeBookRepository = FakeRecipeBookRepository(MutableStateFlow(emptyList())),
                collaborationRepository = FakeRecipeBookCollaborationRepository(),
                categoryRepository = FakeCategoryRepository(),
                cookingSessionRepository = cookingSessionRepository,
                imageExtractor = imageExtractor,
                pendingPhotoStore = pendingPhotoStore,
                featureFlags = featureFlags,
                subscriptionRepository = subscriptionRepository,
                settings = sortSettings,
                coachMarkController = CoachMarkController(MapSettings()),
            )
        vm.state.value.currentSort shouldBe RecipeSortOption.TOP_RATED
    }

    @Test
    fun When_filter_toggled_Then_persisted_to_settings() {
        viewModel.toggleFilter(RecipeFilterOption.FAVORITES)
        verify { settings.putString("recipe_list_active_filters", "FAVORITES") }
    }

    @Test
    fun When_settings_has_active_filters_Then_initial_state_uses_them() {
        val filterSettings: Settings = mock {
            every { getBoolean("recipe_list_is_grid_view", false) } returns false
            every { getString("recipe_list_sort_option", "RECENTLY_ADDED") } returns
                "RECENTLY_ADDED"
            every { getString("recipe_list_active_filters", "") } returns "FAVORITES,RATED"
            every { getString("recipe_list_active_categories", "") } returns ""
            every { getString("recipe_list_active_user_categories", "") } returns ""
        }
        val vm =
            RecipeListViewModel(
                mainContext = UnconfinedTestDispatcher(),
                repository = FakeRecipeRepository(),
                recipeBookRepository = FakeRecipeBookRepository(MutableStateFlow(emptyList())),
                collaborationRepository = FakeRecipeBookCollaborationRepository(),
                categoryRepository = FakeCategoryRepository(),
                cookingSessionRepository = cookingSessionRepository,
                imageExtractor = imageExtractor,
                pendingPhotoStore = pendingPhotoStore,
                featureFlags = featureFlags,
                subscriptionRepository = subscriptionRepository,
                settings = filterSettings,
                coachMarkController = CoachMarkController(MapSettings()),
            )
        vm.state.value.activeFilters shouldBe
            setOf(RecipeFilterOption.FAVORITES, RecipeFilterOption.RATED)
    }

    @Test
    fun When_clear_filters_Then_all_filters_removed() {
        recipes.value = listOf(recipe(1, isFavorite = true), recipe(2, isFavorite = false))
        viewModel.toggleFilter(RecipeFilterOption.FAVORITES)
        viewModel.state.value.activeFilters shouldBe setOf(RecipeFilterOption.FAVORITES)
        viewModel.clearFilters()
        viewModel.state.value.activeFilters shouldBe emptySet()
        viewModel.state.value.displayRecipes.size shouldBe 2
    }

    @Test
    fun When_clear_filters_Then_persisted_to_settings() {
        viewModel.toggleFilter(RecipeFilterOption.FAVORITES)
        viewModel.clearFilters()
        verify { settings.putString("recipe_list_active_filters", "") }
    }

    @Test
    fun When_apply_sort_and_filters_Then_both_updated_and_persisted() {
        recipes.value =
            listOf(
                recipe(1, title = "Zucchini", isFavorite = true, starRating = 5),
                recipe(2, title = "Apple", isFavorite = false, starRating = null),
            )
        viewModel.applySortAndFilters(
            RecipeSortOption.ALPHABETICAL_ASC,
            setOf(RecipeFilterOption.FAVORITES, RecipeFilterOption.RATED),
            categories = emptySet(),
            userCategoryIds = emptySet(),
        )
        val state = viewModel.state.value
        state.currentSort shouldBe RecipeSortOption.ALPHABETICAL_ASC
        state.activeFilters shouldBe setOf(RecipeFilterOption.FAVORITES, RecipeFilterOption.RATED)
        state.displayRecipes.map { it.id } shouldBe listOf(1L)
        verify { settings.putString("recipe_list_sort_option", "ALPHABETICAL_ASC") }
        verify { settings.putString("recipe_list_active_filters", any()) }
    }

    // endregion

    // region Category filter tests

    @Test
    fun When_no_category_filter_Then_all_recipes_shown() {
        recipes.value =
            listOf(
                recipe(1, category = BuiltinCategory.BREAKFAST),
                recipe(2, category = BuiltinCategory.DINNER),
                recipe(3, category = null),
            )
        viewModel.state.value.activeCategories shouldBe emptySet()
        viewModel.state.value.displayRecipes.size shouldBe 3
    }

    @Test
    fun When_single_category_filter_Then_only_matching_shown() {
        recipes.value =
            listOf(
                recipe(1, category = BuiltinCategory.BREAKFAST),
                recipe(2, category = BuiltinCategory.DINNER),
                recipe(3, category = null),
            )
        viewModel.applySortAndFilters(
            RecipeSortOption.RECENTLY_ADDED,
            filters = emptySet(),
            categories = setOf(BuiltinCategory.BREAKFAST),
            userCategoryIds = emptySet(),
        )
        viewModel.state.value.displayRecipes.map { it.id } shouldBe listOf(1L)
    }

    @Test
    fun When_multi_category_filter_Then_union_shown() {
        recipes.value =
            listOf(
                recipe(1, category = BuiltinCategory.BREAKFAST),
                recipe(2, category = BuiltinCategory.LUNCH),
                recipe(3, category = BuiltinCategory.DINNER),
            )
        viewModel.applySortAndFilters(
            RecipeSortOption.RECENTLY_ADDED,
            filters = emptySet(),
            categories = setOf(BuiltinCategory.BREAKFAST, BuiltinCategory.LUNCH),
            userCategoryIds = emptySet(),
        )
        viewModel.state.value.displayRecipes.map { it.id }.toSet() shouldBe setOf(1L, 2L)
    }

    @Test
    fun When_filter_excludes_all_Then_empty_result() {
        recipes.value =
            listOf(
                recipe(1, category = BuiltinCategory.BREAKFAST),
                recipe(2, category = BuiltinCategory.LUNCH),
            )
        viewModel.applySortAndFilters(
            RecipeSortOption.RECENTLY_ADDED,
            filters = emptySet(),
            categories = setOf(BuiltinCategory.DESSERT),
            userCategoryIds = emptySet(),
        )
        viewModel.state.value.displayRecipes shouldBe emptyList()
    }

    @Test
    fun When_OTHER_selected_Then_null_category_recipes_match() {
        recipes.value =
            listOf(
                recipe(1, category = BuiltinCategory.BREAKFAST),
                recipe(2, category = null),
                recipe(3, category = BuiltinCategory.OTHER),
            )
        viewModel.applySortAndFilters(
            RecipeSortOption.RECENTLY_ADDED,
            filters = emptySet(),
            categories = setOf(BuiltinCategory.OTHER),
            userCategoryIds = emptySet(),
        )
        viewModel.state.value.displayRecipes.map { it.id }.toSet() shouldBe setOf(2L, 3L)
    }

    @Test
    fun When_OTHER_not_selected_Then_null_category_recipes_excluded() {
        recipes.value =
            listOf(recipe(1, category = BuiltinCategory.BREAKFAST), recipe(2, category = null))
        viewModel.applySortAndFilters(
            RecipeSortOption.RECENTLY_ADDED,
            filters = emptySet(),
            categories = setOf(BuiltinCategory.BREAKFAST),
            userCategoryIds = emptySet(),
        )
        viewModel.state.value.displayRecipes.map { it.id } shouldBe listOf(1L)
    }

    @Test
    fun When_category_and_legacy_filter_combined_Then_both_applied() {
        recipes.value =
            listOf(
                recipe(1, category = BuiltinCategory.DINNER, isFavorite = true),
                recipe(2, category = BuiltinCategory.DINNER, isFavorite = false),
                recipe(3, category = BuiltinCategory.LUNCH, isFavorite = true),
            )
        viewModel.applySortAndFilters(
            RecipeSortOption.RECENTLY_ADDED,
            filters = setOf(RecipeFilterOption.FAVORITES),
            categories = setOf(BuiltinCategory.DINNER),
            userCategoryIds = emptySet(),
        )
        viewModel.state.value.displayRecipes.map { it.id } shouldBe listOf(1L)
    }

    @Test
    fun When_category_filter_applied_Then_persisted_to_settings() {
        viewModel.applySortAndFilters(
            RecipeSortOption.RECENTLY_ADDED,
            filters = emptySet(),
            categories = setOf(BuiltinCategory.DINNER, BuiltinCategory.LUNCH),
            userCategoryIds = emptySet(),
        )
        verify { settings.putString("recipe_list_active_categories", any()) }
    }

    @Test
    fun When_settings_has_active_categories_Then_initial_state_uses_them() {
        val catSettings: Settings = mock {
            every { getBoolean("recipe_list_is_grid_view", false) } returns false
            every { getString("recipe_list_sort_option", "RECENTLY_ADDED") } returns
                "RECENTLY_ADDED"
            every { getString("recipe_list_active_filters", "") } returns ""
            every { getString("recipe_list_active_categories", "") } returns "breakfast,dinner"
            every { getString("recipe_list_active_user_categories", "") } returns ""
        }
        val vm =
            RecipeListViewModel(
                mainContext = UnconfinedTestDispatcher(),
                repository = FakeRecipeRepository(),
                recipeBookRepository = FakeRecipeBookRepository(MutableStateFlow(emptyList())),
                collaborationRepository = FakeRecipeBookCollaborationRepository(),
                categoryRepository = FakeCategoryRepository(),
                cookingSessionRepository = cookingSessionRepository,
                imageExtractor = imageExtractor,
                pendingPhotoStore = pendingPhotoStore,
                featureFlags = featureFlags,
                subscriptionRepository = subscriptionRepository,
                settings = catSettings,
                coachMarkController = CoachMarkController(MapSettings()),
            )
        vm.state.value.activeCategories shouldBe
            setOf(BuiltinCategory.BREAKFAST, BuiltinCategory.DINNER)
    }

    @Test
    fun When_clear_filters_Then_categories_also_cleared() {
        viewModel.applySortAndFilters(
            RecipeSortOption.RECENTLY_ADDED,
            filters = setOf(RecipeFilterOption.FAVORITES),
            categories = setOf(BuiltinCategory.DINNER),
            userCategoryIds = emptySet(),
        )
        viewModel.clearFilters()
        viewModel.state.value.activeFilters shouldBe emptySet()
        viewModel.state.value.activeCategories shouldBe emptySet()
    }

    // endregion

    // region Multi-select bulk actions

    private fun booksViewModel(): RecipeListViewModel =
        RecipeListViewModel(
            mainContext = UnconfinedTestDispatcher(),
            repository = repository,
            recipeBookRepository = FakeRecipeBookRepository(MutableStateFlow(RecipeBook.Samples)),
            collaborationRepository = FakeRecipeBookCollaborationRepository(),
            categoryRepository = categoryRepository,
            cookingSessionRepository = cookingSessionRepository,
            imageExtractor = imageExtractor,
            pendingPhotoStore = pendingPhotoStore,
            featureFlags = featureFlags,
            subscriptionRepository = subscriptionRepository,
            settings = settings,
            coachMarkController = CoachMarkController(MapSettings()),
        )

    @Test
    fun When_long_press_Then_selection_mode_entered_with_that_recipe() {
        recipes.value = listOf(recipe(1), recipe(2))
        viewModel.enterSelectionModeWith(2)
        viewModel.state.value.isSelectionMode shouldBe true
        viewModel.state.value.selectedRecipeIds shouldBe setOf(2L)
    }

    @Test
    fun When_add_selected_to_book_Then_recipes_filed_and_selection_exited() = runTest {
        recipes.value =
            listOf(
                recipe(1, recipeBookIds = setOf(1L)),
                recipe(2, recipeBookIds = setOf(1L)),
            )
        val vm = booksViewModel()
        vm.enterSelectionModeWith(1)
        vm.toggleRecipeSelected(2)

        vm.addSelectedToBook(3L)

        recipes.value.first { it.id == 1L }.recipeBookIds shouldBe setOf(1L, 3L)
        recipes.value.first { it.id == 2L }.recipeBookIds shouldBe setOf(1L, 3L)
        vm.state.value.isSelectionMode shouldBe false
        vm.state.value.selectedRecipeIds shouldBe emptySet()
    }

    @Test
    fun When_add_selected_to_book_Then_confirmation_message_emitted() = runTest {
        recipes.value = listOf(recipe(1, recipeBookIds = setOf(1L)))
        val vm = booksViewModel()
        vm.enterSelectionModeWith(1)

        vm.bulkActionMessage.test {
            vm.addSelectedToBook(3L)
            val message = awaitItem()
            message.shouldBeInstanceOf<PhraseModel>()
            (message.args["book"] as FixedString).value shouldBe "Holiday Baking"
            (message.args["count"] as FixedString).value shouldBe "1"
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun When_add_selected_to_builtin_category_Then_category_materialized_and_attached() = runTest {
        recipes.value = listOf(recipe(1), recipe(2))
        viewModel.enterSelectionModeWith(1)
        viewModel.toggleRecipeSelected(2)

        viewModel.addSelectedToBuiltinCategory(BuiltinCategory.DESSERT)

        recipes.value.forEach { r ->
            r.categories.map { it.builtinId } shouldBe listOf(BuiltinCategory.DESSERT.id)
        }
        // The preset was materialized into a concrete row as a side effect.
        (categoryRepository.findBuiltin(BuiltinCategory.DESSERT) != null) shouldBe true
        viewModel.state.value.isSelectionMode shouldBe false
    }

    @Test
    fun When_add_selected_to_user_category_Then_attached_and_selection_exited() = runTest {
        recipes.value = listOf(recipe(1))
        val userCategory = categoryRepository.createUserCategory("Weeknight")
        viewModel.enterSelectionModeWith(1)

        viewModel.addSelectedToUserCategory(userCategory.id)

        recipes.value.first().categories.map { it.id } shouldBe listOf(userCategory.id)
        viewModel.state.value.isSelectionMode shouldBe false
    }

    @Test
    fun When_bulk_book_picker_toggled_Then_flag_tracks_state() {
        viewModel.openBulkBookPicker()
        viewModel.state.value.isBulkBookPickerOpen shouldBe true
        viewModel.dismissBulkBookPicker()
        viewModel.state.value.isBulkBookPickerOpen shouldBe false
    }

    @Test
    fun When_exit_selection_mode_Then_open_pickers_are_dismissed() {
        viewModel.enterSelectionModeWith(1)
        viewModel.openBulkCategoryPicker()

        viewModel.exitSelectionMode()

        viewModel.state.value.isSelectionMode shouldBe false
        viewModel.state.value.isBulkCategoryPickerOpen shouldBe false
    }

    // endregion
}
