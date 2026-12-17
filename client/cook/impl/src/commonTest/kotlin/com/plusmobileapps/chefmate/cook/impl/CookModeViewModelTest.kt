@file:Suppress("FunctionName")
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.plusmobileapps.chefmate.cook.impl

import com.plusmobileapps.chefmate.cook.CookModeBloc
import com.plusmobileapps.chefmate.cook.data.CookingProgress
import com.plusmobileapps.chefmate.cook.impl.timer.CookTimerRepositoryImpl
import com.plusmobileapps.chefmate.cook.impl.timer.FakeCookTimerAlarmScheduler
import com.plusmobileapps.chefmate.cook.timer.StepDurationParser
import com.plusmobileapps.chefmate.di.CoachMarkController
import com.plusmobileapps.chefmate.di.CoachMarkId
import com.plusmobileapps.chefmate.di.CookTextPreferencesRepository
import com.plusmobileapps.chefmate.di.KeepScreenOnRepository
import com.plusmobileapps.chefmate.featureflag.FeatureFlagRegistry
import com.plusmobileapps.chefmate.featureflag.testing.FakeFeatureFlags
import com.plusmobileapps.chefmate.recipe.data.Recipe
import com.plusmobileapps.chefmate.recipe.data.testing.FakeIngredientScalePreferences
import com.plusmobileapps.chefmate.recipe.data.testing.FakeOnDeviceStepIngredientDetector
import com.plusmobileapps.chefmate.recipe.data.testing.FakeRecipeRepository
import com.plusmobileapps.chefmate.recipe.data.testing.FakeStepIngredientDetector
import com.plusmobileapps.chefmate.review.ReviewMilestone
import com.plusmobileapps.chefmate.review.testing.FakeInAppReviewService
import com.plusmobileapps.chefmate.subscription.testing.FakeSubscriptionRepository
import com.plusmobileapps.chefmate.util.testing.FakeDateTimeUtil
import com.russhwolf.settings.MapSettings
import io.kotest.matchers.shouldBe
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher

class CookModeViewModelTest {

    private val recipes = MutableStateFlow<List<Recipe>>(emptyList())
    private val recipeRepository = FakeRecipeRepository(recipes)
    private val recipeIds = MutableStateFlow<List<Long>>(emptyList())
    private val sessionRepository = FakeCookingSessionRepository(recipeIds)
    private val settings = MapSettings()
    private val scalePreferences = FakeIngredientScalePreferences()
    private val inAppReviewService = FakeInAppReviewService()
    private val textSettings = MapSettings()
    private val textPreferences = CookTextPreferencesRepository(textSettings)
    private val timerScheduler = FakeCookTimerAlarmScheduler()
    private val timerRepository =
        CookTimerRepositoryImpl(
            settings = MapSettings(),
            dateTimeUtil = FakeDateTimeUtil(),
            alarmScheduler = timerScheduler,
            mainContext = UnconfinedTestDispatcher(),
        )
    private val cloudDetector = FakeStepIngredientDetector()
    private val onDeviceDetector = FakeOnDeviceStepIngredientDetector()

    private fun createViewModel(
        coachMarkController: CoachMarkController = CoachMarkController(MapSettings()),
        featureFlags: FakeFeatureFlags = FakeFeatureFlags(),
        subscriptionRepository: FakeSubscriptionRepository = FakeSubscriptionRepository(),
    ) =
        CookModeViewModel(
            initialRecipeId = 1L,
            mainContext = UnconfinedTestDispatcher(),
            recipeRepository = recipeRepository,
            sessionRepository = sessionRepository,
            settings = settings,
            dateTimeUtil = FakeDateTimeUtil(),
            scalePreferences = scalePreferences,
            keepScreenOnRepository = KeepScreenOnRepository(MapSettings()),
            textPreferences = textPreferences,
            coachMarkController = coachMarkController,
            featureFlags = featureFlags,
            subscriptionRepository = subscriptionRepository,
            inAppReviewService = inAppReviewService,
            timerRepository = timerRepository,
            aiStepIngredients = AiStepIngredients(onDeviceDetector, cloudDetector, MapSettings()),
        )

    @Test
    fun When_screen_opens_Then_first_coach_mark_active() {
        val vm = createViewModel()
        vm.state.value.activeCoachMark shouldBe CoachMarkId.COOK_MODE_KEEP_SCREEN_ON
    }

    @Test
    fun When_active_coach_mark_dismissed_Then_persisted_and_next_shown() {
        val controller = CoachMarkController(MapSettings())
        val vm = createViewModel(coachMarkController = controller)

        vm.dismissCoachMark(CoachMarkId.COOK_MODE_KEEP_SCREEN_ON)

        controller.hasSeen(CoachMarkId.COOK_MODE_KEEP_SCREEN_ON) shouldBe true
        vm.state.value.activeCoachMark shouldBe CoachMarkId.COOK_MODE_LAYOUT
    }

    @Test
    fun When_screen_opens_Then_text_is_default_size_and_not_bold() {
        val vm = createViewModel()
        vm.state.value.textScale shouldBe 1f
        vm.state.value.boldText shouldBe false
    }

    @Test
    fun When_text_size_increased_Then_steps_up_and_stops_at_largest() {
        val vm = createViewModel()

        vm.increaseTextSize()
        vm.state.value.textScale shouldBe 1.25f

        repeat(5) { vm.increaseTextSize() }
        vm.state.value.textScale shouldBe 1.75f
    }

    @Test
    fun When_text_size_decreased_Then_steps_down_and_stops_at_smallest() {
        val vm = createViewModel()
        repeat(2) { vm.increaseTextSize() }

        vm.decreaseTextSize()
        vm.state.value.textScale shouldBe 1.25f

        repeat(5) { vm.decreaseTextSize() }
        vm.state.value.textScale shouldBe 1f
    }

    @Test
    fun When_bold_text_toggled_Then_state_updates() {
        val vm = createViewModel()

        vm.toggleBoldText()
        vm.state.value.boldText shouldBe true

        vm.toggleBoldText()
        vm.state.value.boldText shouldBe false
    }

    @Test
    fun When_text_preferences_changed_Then_persisted_for_next_session() {
        createViewModel().apply {
            increaseTextSize()
            toggleBoldText()
        }

        val reopened = CookTextPreferencesRepository(textSettings)

        reopened.textScale.value shouldBe 1.25f
        reopened.boldText.value shouldBe true
    }

    @Test
    fun When_ai_chat_flag_off_Then_showAiChat_is_false() {
        val vm = createViewModel()
        vm.state.value.showAiChat shouldBe false
    }

    @Test
    fun When_ai_chat_flag_on_Then_showAiChat_is_true() {
        val vm =
            createViewModel(
                featureFlags = FakeFeatureFlags(mapOf(FeatureFlagRegistry.AiChat to true)),
            )
        vm.state.value.showAiChat shouldBe true
    }

    @Test
    fun When_steps_flag_off_Then_stepsEnabled_is_false() {
        createViewModel().state.value.stepsEnabled shouldBe false
    }

    @Test
    fun When_steps_flag_on_Then_stepsEnabled_is_true() {
        val vm =
            createViewModel(
                featureFlags = FakeFeatureFlags(mapOf(FeatureFlagRegistry.CookModeSteps to true)),
            )
        vm.state.value.stepsEnabled shouldBe true
    }

    @Test
    fun When_subscribed_Then_requestAiChat_allows_opening_the_chat() {
        val vm = createViewModel(subscriptionRepository = FakeSubscriptionRepository(true))

        vm.requestAiChat() shouldBe true
        vm.state.value.showPremiumRequiredDialog shouldBe false
    }

    @Test
    fun When_not_subscribed_Then_requestAiChat_raises_the_upsell_instead() {
        val vm = createViewModel()

        vm.requestAiChat() shouldBe false
        vm.state.value.showPremiumRequiredDialog shouldBe true
    }

    @Test
    fun When_upsell_dismissed_Then_dialog_hidden() {
        val vm = createViewModel()
        vm.requestAiChat()

        vm.dismissPremiumRequiredDialog()

        vm.state.value.showPremiumRequiredDialog shouldBe false
    }

    @Test
    fun When_subscription_starts_while_cooking_Then_state_reflects_it() {
        val subscriptions = FakeSubscriptionRepository()
        val vm = createViewModel(subscriptionRepository = subscriptions)
        vm.state.value.isSubscribed shouldBe false

        subscriptions.setSubscribed(true)

        vm.state.value.isSubscribed shouldBe true
    }

    @Test
    fun When_not_subscribed_Then_ai_chat_button_still_shown() {
        // The gate is an upsell, not a hide — only the feature flag removes the button.
        val vm =
            createViewModel(
                featureFlags = FakeFeatureFlags(mapOf(FeatureFlagRegistry.AiChat to true)),
            )

        vm.state.value.showAiChat shouldBe true
        vm.state.value.isSubscribed shouldBe false
    }

    @Test
    fun When_finish_cooking_Then_all_sessions_cleared_and_callback_run() {
        val vm = createViewModel()
        var finished = false

        vm.finishCooking { finished = true }

        sessionRepository.stopAllCalls shouldBe 1
        finished shouldBe true
    }

    @Test
    fun When_recipes_cooking_Then_no_review_milestone() {
        recipes.value = listOf(Recipe.Sample.copy(id = 1L), Recipe.Sample.copy(id = 2L))
        recipeIds.value = listOf(2L, 1L)

        createViewModel()

        inAppReviewService.milestones shouldBe emptyList()
    }

    @Test
    fun When_finish_cooking_Then_review_milestone_reported() {
        val vm = createViewModel()

        vm.finishCooking {}

        inAppReviewService.milestones shouldBe listOf(ReviewMilestone.CookingFinished)
    }

    @Test
    fun When_recipe_has_saved_scale_Then_state_reflects_it() {
        scalePreferences.setScale(1L, 2.0)
        recipes.value = listOf(Recipe.Sample.copy(id = 1L))
        recipeIds.value = listOf(1L)

        val vm = createViewModel()

        vm.state.value.ingredientScale shouldBe 2.0
    }

    @Test
    fun When_setScale_called_Then_persisted_for_active_recipe_and_state_updates() {
        recipes.value = listOf(Recipe.Sample.copy(id = 1L))
        recipeIds.value = listOf(1L)
        val vm = createViewModel()

        vm.setScale(3.0)

        scalePreferences.scaleFor(1L).value shouldBe 3.0
        vm.state.value.ingredientScale shouldBe 3.0
    }

    @Test
    fun When_no_active_recipe_Then_scale_defaults_to_one() {
        val vm = createViewModel()
        vm.state.value.ingredientScale shouldBe 1.0
    }

    @Test
    fun When_inactive_coach_mark_dismissed_Then_ignored() {
        val controller = CoachMarkController(MapSettings())
        val vm = createViewModel(coachMarkController = controller)

        vm.dismissCoachMark(CoachMarkId.COOK_MODE_LAYOUT)

        controller.hasSeen(CoachMarkId.COOK_MODE_LAYOUT) shouldBe false
        vm.state.value.activeCoachMark shouldBe CoachMarkId.COOK_MODE_KEEP_SCREEN_ON
    }

    private fun startCooking(recipe: Recipe): CookModeViewModel {
        recipes.value = listOf(recipe)
        recipeIds.value = listOf(recipe.id)
        return createViewModel()
    }

    private val timerRecipe =
        Recipe.Sample.copy(
            id = 1L,
            title = "Lasagna",
            directions = "For the sauce:\nSimmer 10 minutes.\nBake 25 minutes.",
        )

    @Test
    fun When_step_timer_tapped_Then_timer_runs_with_step_number_and_shows_in_state() {
        val vm = startCooking(timerRecipe)
        val bake = StepDurationParser.parse("Bake 25 minutes.").single()

        vm.onStepTimer(stepIndex = 2, duration = bake)

        val timer = vm.state.value.timers.single()
        timer.recipeTitle shouldBe "Lasagna"
        // The "For the sauce:" header isn't a step.
        timer.stepNumber shouldBe 2
        timer.isPaused shouldBe false
        timerScheduler.scheduled.keys shouldBe setOf(timer.id)
    }

    @Test
    fun When_step_timer_tapped_again_Then_paused() {
        val vm = startCooking(timerRecipe)
        val bake = StepDurationParser.parse("Bake 25 minutes.").single()

        vm.onStepTimer(stepIndex = 2, duration = bake)
        vm.onStepTimer(stepIndex = 2, duration = bake)

        vm.state.value.timers.single().isPaused shouldBe true
    }

    @Test
    fun When_timer_edited_Then_state_shows_new_time_left_and_alarm_moves() {
        val vm = startCooking(timerRecipe)
        vm.onStepTimer(2, StepDurationParser.parse("Bake 25 minutes.").single())
        val id = vm.state.value.timers.single().id

        vm.editTimer(id, remainingMillis = 90_000)

        val timer = vm.state.value.timers.single()
        timer.durationMillis shouldBe 90_000
        timerScheduler.scheduled[id] shouldBe timer
    }

    @Test
    fun When_recipe_switched_Then_timers_keep_running() {
        val other = Recipe.Sample.copy(id = 2L, title = "Bread")
        recipes.value = listOf(timerRecipe, other)
        recipeIds.value = listOf(1L, 2L)
        val vm = createViewModel()
        vm.onStepTimer(2, StepDurationParser.parse("Bake 25 minutes.").single())

        recipeIds.value = listOf(2L, 1L)

        vm.state.value.activeRecipeId shouldBe 2L
        vm.state.value.timers.single().recipeId shouldBe 1L
    }

    @Test
    fun When_cooking_finished_Then_timers_cleared() {
        val vm = startCooking(timerRecipe)
        vm.onStepTimer(2, StepDurationParser.parse("Bake 25 minutes.").single())

        vm.finishCooking {}

        vm.state.value.timers.size shouldBe 0
        timerScheduler.scheduled.size shouldBe 0
    }

    @Test
    fun When_one_recipe_finished_Then_only_its_timers_cleared() {
        val other = Recipe.Sample.copy(id = 2L, title = "Bread", directions = "Rise 1 hour.")
        recipes.value = listOf(timerRecipe, other)
        recipeIds.value = listOf(1L, 2L)
        val vm = createViewModel()
        vm.onStepTimer(2, StepDurationParser.parse("Bake 25 minutes.").single())
        vm.selectRecipe(2L)
        vm.onStepTimer(0, StepDurationParser.parse("Rise 1 hour.").single())
        vm.selectRecipe(1L)

        vm.finishActiveRecipe {}

        vm.state.value.timers.single().recipeId shouldBe 2L
        timerScheduler.scheduled.keys shouldBe setOf(vm.state.value.timers.single().id)
    }

    // region Guided walkthrough

    /** Three steps; "Bake" is the last. */
    private val stepsRecipe =
        Recipe.Sample.copy(
            id = 1L,
            ingredients = "2 cups flour\n3 eggs\n1 cup milk",
            directions = "Whisk the eggs and milk.\nFold in the flour.\nBake for 30 minutes.",
            description = "Grandma's pancakes.",
            starRating = null,
        )

    private fun cookingStepsRecipe(): CookModeViewModel {
        recipes.value = listOf(stepsRecipe, Recipe.Sample.copy(id = 2L))
        recipeIds.value = listOf(1L, 2L)
        return createViewModel()
    }

    @Test
    fun When_no_layout_saved_Then_split() {
        createViewModel().state.value.layoutMode shouldBe CookModeBloc.LayoutMode.Split
    }

    @Test
    fun When_only_the_old_stacked_preference_saved_Then_stacked() {
        settings.putBoolean("cook_mode_layout_split", false)
        createViewModel().state.value.layoutMode shouldBe CookModeBloc.LayoutMode.Stacked
    }

    @Test
    fun When_steps_layout_selected_Then_persisted_across_screens() {
        createViewModel().setLayoutMode(CookModeBloc.LayoutMode.Steps)

        createViewModel().state.value.layoutMode shouldBe CookModeBloc.LayoutMode.Steps
    }

    @Test
    fun When_layout_toggled_from_steps_Then_split() {
        val vm = createViewModel()
        vm.setLayoutMode(CookModeBloc.LayoutMode.Steps)

        vm.toggleLayout()

        vm.state.value.layoutMode shouldBe CookModeBloc.LayoutMode.Split
    }

    @Test
    fun When_next_step_Then_current_step_saved_with_the_session() {
        val vm = cookingStepsRecipe()

        vm.nextStep()

        vm.state.value.progress.currentStep shouldBe 1
        sessionRepository.progress.value[1L]?.currentStep shouldBe 1
    }

    @Test
    fun When_stepping_past_the_last_step_Then_stops_on_the_done_screen() {
        val vm = cookingStepsRecipe()

        repeat(5) { vm.nextStep() }

        // Three steps: index 3 is the Done screen, and Next can't go further.
        vm.state.value.progress.currentStep shouldBe 3
    }

    @Test
    fun When_previous_step_on_the_first_step_Then_stays() {
        val vm = cookingStepsRecipe()

        vm.previousStep()

        vm.state.value.progress.currentStep shouldBe 0
    }

    @Test
    fun When_step_tapped_in_the_list_Then_jumps_to_it_and_saves() {
        val vm = cookingStepsRecipe()

        vm.goToStep(2)

        vm.state.value.progress.currentStep shouldBe 2
        sessionRepository.progress.value[1L]?.currentStep shouldBe 2
    }

    @Test
    fun When_step_tapped_past_the_last_step_Then_stops_on_the_last_step_not_done() {
        val vm = cookingStepsRecipe()

        vm.goToStep(10)

        vm.state.value.progress.currentStep shouldBe 2
    }

    @Test
    fun When_voice_control_turned_on_Then_persisted_for_next_session() {
        createViewModel().state.value.voiceControl shouldBe false

        createViewModel().setVoiceControl(true)

        createViewModel().state.value.voiceControl shouldBe true
    }

    // region Mise en place

    private val prepRecipe =
        stepsRecipe.copy(ingredients = "For the batter:\n2 cups flour\n3 eggs\n1 cup milk")

    /** The step-by-step walkthrough of [prepRecipe]: line 0 is a header, so prep runs 1, 2, 3. */
    private fun prepping(progress: CookingProgress? = null): CookModeViewModel {
        recipes.value = listOf(prepRecipe)
        recipeIds.value = listOf(1L)
        progress?.let { sessionRepository.progress.value = mapOf(1L to it) }
        return createViewModel().apply { setLayoutMode(CookModeBloc.LayoutMode.Steps) }
    }

    @Test
    fun When_next_during_mise_en_place_Then_next_ingredient_saved_and_step_unchanged() {
        val vm = prepping()

        vm.nextStep()

        vm.state.value.progress shouldBe CookingProgress(prepIngredient = 2)
        sessionRepository.progress.value[1L] shouldBe CookingProgress(prepIngredient = 2)
    }

    @Test
    fun When_next_on_the_last_ingredient_Then_mise_en_place_done_on_the_first_step() {
        val vm = prepping(CookingProgress(prepIngredient = 3))

        vm.nextStep()

        vm.state.value.progress shouldBe CookingProgress(prepIngredient = 3, isPrepDone = true)
        vm.nextStep()
        vm.state.value.progress.currentStep shouldBe 1
    }

    @Test
    fun When_back_on_the_first_ingredient_Then_stays() {
        val vm = prepping()

        vm.previousStep()

        vm.state.value.progress shouldBe CookingProgress()
    }

    @Test
    fun When_back_during_mise_en_place_Then_previous_ingredient_skipping_headers() {
        val vm = prepping(CookingProgress(prepIngredient = 2))

        vm.previousStep()

        vm.state.value.progress.prepIngredient shouldBe 1
    }

    @Test
    fun When_back_on_the_first_step_Then_mise_en_place_reopens_on_the_last_ingredient() {
        val vm = prepping(CookingProgress(prepIngredient = 1, isPrepDone = true))

        vm.previousStep()

        vm.state.value.progress shouldBe CookingProgress(prepIngredient = 3, isPrepDone = false)
    }

    @Test
    fun When_ingredient_tapped_Then_jumps_to_it_but_not_to_a_header() {
        val vm = prepping()

        vm.goToPrep(3)
        vm.state.value.progress.prepIngredient shouldBe 3
        vm.goToPrep(0)
        vm.state.value.progress.prepIngredient shouldBe 3
    }

    @Test
    fun When_mise_en_place_skipped_Then_done_and_next_moves_the_steps() {
        val vm = prepping()

        vm.skipPrep()
        vm.nextStep()

        vm.state.value.progress shouldBe CookingProgress(currentStep = 1, isPrepDone = true)
        sessionRepository.progress.value[1L] shouldBe
            CookingProgress(currentStep = 1, isPrepDone = true)
    }

    @Test
    fun When_already_past_the_first_step_Then_no_mise_en_place() {
        val vm = prepping(CookingProgress(currentStep = 1))

        vm.nextStep()

        vm.state.value.progress.currentStep shouldBe 2
    }

    @Test
    fun When_not_step_by_step_Then_next_moves_the_steps_not_mise_en_place() {
        val vm = prepping()
        vm.setLayoutMode(CookModeBloc.LayoutMode.Split)

        vm.nextStep()

        vm.state.value.progress shouldBe CookingProgress(currentStep = 1)
    }

    @Test
    fun When_recipe_has_no_ingredients_Then_back_on_the_first_step_stays() {
        recipes.value = listOf(stepsRecipe.copy(ingredients = ""))
        recipeIds.value = listOf(1L)
        val vm = createViewModel().apply { setLayoutMode(CookModeBloc.LayoutMode.Steps) }

        vm.previousStep()
        vm.nextStep()

        vm.state.value.progress shouldBe CookingProgress(currentStep = 1)
    }

    // endregion

    @Test
    fun When_ingredient_toggled_Then_struck_out_and_saved() {
        val vm = cookingStepsRecipe()

        vm.toggleIngredient(1)

        vm.state.value.progress.crossedOutIngredients shouldBe setOf(1)
        sessionRepository.progress.value[1L]?.crossedOutIngredients shouldBe setOf(1)
    }

    @Test
    fun When_struck_out_ingredient_toggled_again_Then_restored() {
        val vm = cookingStepsRecipe()
        vm.toggleIngredient(1)

        vm.toggleIngredient(1)

        vm.state.value.progress.crossedOutIngredients shouldBe emptySet()
    }

    @Test
    fun When_switching_recipes_and_back_Then_progress_restored() {
        val vm = cookingStepsRecipe()
        vm.nextStep()
        vm.toggleIngredient(0)

        vm.selectRecipe(2L)
        vm.state.value.progress shouldBe CookingProgress()
        vm.selectRecipe(1L)

        vm.state.value.progress shouldBe
            CookingProgress(currentStep = 1, crossedOutIngredients = setOf(0))
    }

    @Test
    fun When_cook_mode_reopened_Then_progress_restored() {
        cookingStepsRecipe().apply {
            nextStep()
            nextStep()
            toggleIngredient(2)
        }

        val reopened = createViewModel()

        reopened.state.value.progress shouldBe
            CookingProgress(currentStep = 2, crossedOutIngredients = setOf(2))
    }

    @Test
    fun When_finishing_one_of_several_recipes_Then_only_it_stops_and_cook_mode_stays_open() {
        val vm = cookingStepsRecipe()
        var closed = false

        vm.finishActiveRecipe { closed = true }

        recipeIds.value shouldBe listOf(2L)
        vm.state.value.activeRecipeId shouldBe 2L
        closed shouldBe false
        inAppReviewService.milestones shouldBe emptyList()
    }

    @Test
    fun When_finishing_the_last_recipe_Then_cook_mode_closes_and_milestone_reported() {
        recipes.value = listOf(stepsRecipe)
        recipeIds.value = listOf(1L)
        val vm = createViewModel()
        var closed = false

        vm.finishActiveRecipe { closed = true }

        recipeIds.value shouldBe emptyList()
        closed shouldBe true
        inAppReviewService.milestones shouldBe listOf(ReviewMilestone.CookingFinished)
    }

    @Test
    fun When_rated_Then_recipe_star_rating_saved() {
        val vm = cookingStepsRecipe()

        vm.setRating(4)

        recipes.value.first { it.id == 1L }.starRating shouldBe 4
    }

    @Test
    fun When_note_saved_Then_appended_to_description_with_the_date() {
        val vm = cookingStepsRecipe()

        vm.saveNote("  Needed 5 more minutes.  ")

        recipes.value.first { it.id == 1L }.description shouldBe
            "Grandma's pancakes.\n\n1/1/2024: Needed 5 more minutes."
        vm.state.value.isNoteSaved shouldBe true
    }

    @Test
    fun When_note_saved_on_a_recipe_without_description_Then_note_is_the_description() {
        recipes.value = listOf(stepsRecipe.copy(description = null))
        recipeIds.value = listOf(1L)
        val vm = createViewModel()

        vm.saveNote("Great")

        recipes.value.first().description shouldBe "1/1/2024: Great"
    }

    @Test
    fun When_blank_note_saved_Then_ignored() {
        val vm = cookingStepsRecipe()

        vm.saveNote("   ")

        recipes.value.first { it.id == 1L }.description shouldBe "Grandma's pancakes."
        vm.state.value.isNoteSaved shouldBe false
    }

    // endregion
    // region AI step ingredients

    private val aiAnswer = listOf(listOf(1, 2), listOf(0), emptyList())

    private fun aiStepsViewModel(
        subscribed: Boolean = true,
        featureFlags: FakeFeatureFlags =
            FakeFeatureFlags(mapOf(FeatureFlagRegistry.CookModeSteps to true)),
    ): CookModeViewModel {
        recipes.value = listOf(stepsRecipe)
        recipeIds.value = listOf(1L)
        cloudDetector.response = aiAnswer
        onDeviceDetector.response = aiAnswer
        return createViewModel(
                featureFlags = featureFlags,
                subscriptionRepository = FakeSubscriptionRepository(subscribed),
            )
            .apply { setLayoutMode(CookModeBloc.LayoutMode.Steps) }
    }

    private val expectedMatch =
        CookModeViewModel.AiStepIngredientMatch(
            recipeId = 1L,
            steps =
                listOf("Whisk the eggs and milk.", "Fold in the flour.", "Bake for 30 minutes."),
            ingredients = aiAnswer,
        )

    @Test
    fun When_on_device_model_available_Then_it_answers_and_cloud_not_asked() {
        onDeviceDetector.available = true

        val vm = aiStepsViewModel()

        vm.state.value.aiStepIngredients shouldBe expectedMatch
        onDeviceDetector.calls.size shouldBe 1
        cloudDetector.calls shouldBe emptyList()
    }

    @Test
    fun When_on_device_model_available_and_not_subscribed_Then_it_still_answers() {
        onDeviceDetector.available = true

        val vm = aiStepsViewModel(subscribed = false)

        vm.state.value.aiStepIngredients shouldBe expectedMatch
    }

    @Test
    fun When_no_on_device_model_and_subscribed_Then_cloud_answers() {
        val vm = aiStepsViewModel()

        vm.state.value.aiStepIngredients shouldBe expectedMatch
        cloudDetector.calls.size shouldBe 1
    }

    @Test
    fun When_on_device_model_fails_and_subscribed_Then_cloud_answers() {
        onDeviceDetector.available = true
        onDeviceDetector.error = IllegalStateException("bad JSON")

        val vm = aiStepsViewModel()

        vm.state.value.aiStepIngredients shouldBe expectedMatch
        cloudDetector.calls.size shouldBe 1
    }

    @Test
    fun When_no_on_device_model_and_not_subscribed_Then_no_ai_answer() {
        val vm = aiStepsViewModel(subscribed = false)

        vm.state.value.aiStepIngredients shouldBe null
        cloudDetector.calls shouldBe emptyList()
    }

    @Test
    fun When_steps_flag_off_Then_ai_never_asked() {
        onDeviceDetector.available = true

        val vm = aiStepsViewModel(featureFlags = FakeFeatureFlags())

        vm.state.value.aiStepIngredients shouldBe null
        onDeviceDetector.calls shouldBe emptyList()
        cloudDetector.calls shouldBe emptyList()
    }

    @Test
    fun When_not_in_steps_layout_Then_ai_answer_cleared() {
        val vm = aiStepsViewModel()

        vm.setLayoutMode(CookModeBloc.LayoutMode.Split)

        vm.state.value.aiStepIngredients shouldBe null
    }

    @Test
    fun When_every_model_fails_Then_no_ai_answer_so_word_matching_is_used() {
        cloudDetector.error = IllegalStateException("offline")

        val vm = aiStepsViewModel()

        vm.state.value.aiStepIngredients shouldBe null
    }

    // endregion
}
