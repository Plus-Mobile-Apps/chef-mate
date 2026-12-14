@file:Suppress("FunctionName")
@file:OptIn(ExperimentalCoroutinesApi::class)

package com.plusmobileapps.chefmate.cook.impl

import com.plusmobileapps.chefmate.cook.data.CookingSessionRepository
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
import com.plusmobileapps.chefmate.recipe.data.testing.FakeRecipeRepository
import com.plusmobileapps.chefmate.review.ReviewMilestone
import com.plusmobileapps.chefmate.review.testing.FakeInAppReviewService
import com.plusmobileapps.chefmate.subscription.testing.FakeSubscriptionRepository
import com.plusmobileapps.chefmate.util.testing.FakeDateTimeUtil
import com.russhwolf.settings.MapSettings
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.everySuspend
import dev.mokkery.matcher.any
import dev.mokkery.mock
import dev.mokkery.verifySuspend
import io.kotest.matchers.shouldBe
import kotlin.test.Test
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher

class CookModeViewModelTest {

    private val recipes = MutableStateFlow<List<Recipe>>(emptyList())
    private val recipeRepository = FakeRecipeRepository(recipes)
    private val recipeIds = MutableStateFlow<List<Long>>(emptyList())
    private val sessionRepository: CookingSessionRepository = mock {
        every { observeRecipeIds() } returns recipeIds
        everySuspend { start(any()) } returns Unit
        everySuspend { markSelected(any()) } returns Unit
        everySuspend { stopAll() } returns Unit
    }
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
            settings = MapSettings(),
            scalePreferences = scalePreferences,
            keepScreenOnRepository = KeepScreenOnRepository(MapSettings()),
            textPreferences = textPreferences,
            coachMarkController = coachMarkController,
            featureFlags = featureFlags,
            subscriptionRepository = subscriptionRepository,
            inAppReviewService = inAppReviewService,
            timerRepository = timerRepository,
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

        verifySuspend { sessionRepository.stopAll() }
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
}
