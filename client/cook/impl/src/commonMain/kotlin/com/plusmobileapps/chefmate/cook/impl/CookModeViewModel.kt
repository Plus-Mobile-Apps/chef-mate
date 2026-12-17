package com.plusmobileapps.chefmate.cook.impl

import com.plusmobileapps.chefmate.ViewModel
import com.plusmobileapps.chefmate.combineStates
import com.plusmobileapps.chefmate.cook.CookModeBloc
import com.plusmobileapps.chefmate.cook.cookModeLines
import com.plusmobileapps.chefmate.cook.cookModePrepIngredients
import com.plusmobileapps.chefmate.cook.data.CookingProgress
import com.plusmobileapps.chefmate.cook.data.CookingSessionRepository
import com.plusmobileapps.chefmate.cook.timer.CookDirections
import com.plusmobileapps.chefmate.cook.timer.CookTimer
import com.plusmobileapps.chefmate.cook.timer.CookTimerRepository
import com.plusmobileapps.chefmate.cook.timer.StepDuration
import com.plusmobileapps.chefmate.di.CoachMarkController
import com.plusmobileapps.chefmate.di.CoachMarkId
import com.plusmobileapps.chefmate.di.CookTextPreferencesRepository
import com.plusmobileapps.chefmate.di.KeepScreenOnRepository
import com.plusmobileapps.chefmate.di.Main
import com.plusmobileapps.chefmate.featureflag.FeatureFlagRegistry
import com.plusmobileapps.chefmate.featureflag.FeatureFlags
import com.plusmobileapps.chefmate.featureflag.isEnabled
import com.plusmobileapps.chefmate.recipe.data.DEFAULT_INGREDIENT_SCALE
import com.plusmobileapps.chefmate.recipe.data.IngredientScalePreferences
import com.plusmobileapps.chefmate.recipe.data.Recipe
import com.plusmobileapps.chefmate.recipe.data.RecipeRepository
import com.plusmobileapps.chefmate.review.InAppReviewService
import com.plusmobileapps.chefmate.review.ReviewMilestone
import com.plusmobileapps.chefmate.subscription.SubscriptionRepository
import com.plusmobileapps.chefmate.util.DateTimeUtil
import com.russhwolf.settings.Settings
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@AssistedInject
class CookModeViewModel(
    @Assisted private val initialRecipeId: Long,
    @Main mainContext: CoroutineContext,
    private val recipeRepository: RecipeRepository,
    private val sessionRepository: CookingSessionRepository,
    private val scalePreferences: IngredientScalePreferences,
    private val keepScreenOnRepository: KeepScreenOnRepository,
    private val textPreferences: CookTextPreferencesRepository,
    private val coachMarkController: CoachMarkController,
    featureFlags: FeatureFlags,
    subscriptionRepository: SubscriptionRepository,
    private val inAppReviewService: InAppReviewService,
    private val timerRepository: CookTimerRepository,
    private val settings: Settings,
    private val dateTimeUtil: DateTimeUtil,
    private val aiStepIngredients: AiStepIngredients,
) : ViewModel(mainContext) {

    private val showAiChat = featureFlags.isEnabled(FeatureFlagRegistry.AiChat)

    private val stepsEnabled = featureFlags.isEnabled(FeatureFlagRegistry.CookModeSteps)

    private val isSubscribed = subscriptionRepository.isSubscribed

    private val _state =
        MutableStateFlow(
            State(
                layoutMode = readLayoutMode(),
                keepScreenOn = keepScreenOnRepository.keepScreenOn.value,
                textScale = textPreferences.textScale.value,
                boldText = textPreferences.boldText.value,
                voiceControl = settings.getBoolean(KEY_VOICE_CONTROL, defaultValue = false),
            ),
        )

    // Fold the shared controller's active mark into state so the screen shows at most one coach
    // mark at a time across the whole app.
    val state: StateFlow<State> =
        combineStates(
            combineStates(
                combineStates(
                    combineStates(
                        combineStates(_state, coachMarkController.activeCoachMark) {
                            state,
                            activeCoachMark ->
                            state.copy(activeCoachMark = activeCoachMark)
                        },
                        showAiChat,
                    ) { state, showChat ->
                        state.copy(showAiChat = showChat)
                    },
                    stepsEnabled,
                ) { state, steps ->
                    state.copy(stepsEnabled = steps)
                },
                isSubscribed,
            ) { state, subscribed ->
                state.copy(isSubscribed = subscribed)
            },
            // Timers are app-scoped, so they keep running across recipe chips and after Cook Mode
            // closes; this screen just shows them.
            timerRepository.timers,
        ) { state, timers ->
            state.copy(timers = timers)
        }

    init {
        // Queue every cook-mode coach mark in order; the controller shows them one at a time.
        CoachMarkId.cookModeSequence.forEach(coachMarkController::request)
        scope.launch {
            sessionRepository.start(initialRecipeId)
            sessionRepository.markSelected(initialRecipeId)
        }
        scope.launch {
            combine(sessionRepository.observeRecipeIds(), recipeRepository.getRecipes()) {
                    ids,
                    allRecipes ->
                    val byId = allRecipes.associateBy { it.id }
                    ids.mapNotNull { byId[it] }
                }
                .collect { recipes ->
                    // Recipes arrive ordered by lastSelectedAt DESC, so the first is active.
                    _state.update { current ->
                        current.copy(
                            isLoading = false,
                            cookingRecipes = recipes,
                            activeRecipeId = recipes.firstOrNull()?.id,
                        )
                    }
                }
        }
        scope.launch {
            keepScreenOnRepository.keepScreenOn.collect { keepScreenOn ->
                _state.update { it.copy(keepScreenOn = keepScreenOn) }
            }
        }
        scope.launch {
            textPreferences.textScale.collect { textScale ->
                _state.update { it.copy(textScale = textScale) }
            }
        }
        scope.launch {
            textPreferences.boldText.collect { boldText ->
                _state.update { it.copy(boldText = boldText) }
            }
        }
        // Track the persisted scale of whichever recipe is active, switching the source flow as the
        // user changes recipes so each shows its own saved factor (and one set here persists back).
        scope.launch {
            _state
                .map { it.activeRecipeId }
                .distinctUntilChanged()
                .flatMapLatest { id ->
                    if (id == null) MutableStateFlow(DEFAULT_INGREDIENT_SCALE)
                    else scalePreferences.scaleFor(id)
                }
                .collect { scale -> _state.update { it.copy(ingredientScale = scale) } }
        }
        // Same for the active recipe's saved progress (current step, struck-out ingredients), so
        // switching recipe chips or reopening cook mode picks up where the cook left off.
        scope.launch {
            _state
                .map { it.activeRecipeId }
                .distinctUntilChanged()
                .flatMapLatest { id ->
                    if (id == null) MutableStateFlow(CookingProgress())
                    else sessionRepository.observeProgress(id)
                }
                .collect { progress -> _state.update { it.copy(progress = progress) } }
        }
        // In step-by-step mode, ask AI which ingredients each step uses (once per recipe content;
        // the answer is cached): the device's own model for everyone, the cloud one only for
        // subscribers. Until it answers, or when none can, the bloc falls back to matching
        // ingredient names in the step text.
        scope.launch {
            combine(_state, stepsEnabled, isSubscribed) { state, steps, subscribed ->
                    val recipe = state.activeRecipe
                    if (
                        !steps ||
                            state.layoutMode != CookModeBloc.LayoutMode.Steps ||
                            recipe == null
                    ) {
                        null
                    } else {
                        AiStepRequest(
                            recipeId = recipe.id,
                            ingredientLines = cookModeLines(recipe.ingredients),
                            steps = cookModeLines(recipe.directions),
                            allowCloud = subscribed,
                        )
                    }
                }
                .distinctUntilChanged()
                .collectLatest { request ->
                    _state.update { it.copy(aiStepIngredients = null) }
                    if (request == null || request.steps.isEmpty()) return@collectLatest
                    val result =
                        aiStepIngredients.forRecipe(
                            recipeId = request.recipeId,
                            ingredientLines = request.ingredientLines,
                            steps = request.steps,
                            allowCloud = request.allowCloud,
                        ) ?: return@collectLatest
                    _state.update {
                        it.copy(
                            aiStepIngredients =
                                AiStepIngredientMatch(
                                    recipeId = request.recipeId,
                                    steps = request.steps,
                                    ingredients = result,
                                ),
                        )
                    }
                }
        }
        // A saved note belongs to the recipe it was written for.
        scope.launch {
            _state
                .map { it.activeRecipeId }
                .distinctUntilChanged()
                .collect { _state.update { it.copy(isNoteSaved = false) } }
        }
    }

    fun selectRecipe(recipeId: Long) {
        scope.launch { sessionRepository.markSelected(recipeId) }
    }

    /** Persist the chosen ingredient [scale] for the active recipe; the state flow reflects it. */
    fun setScale(scale: Double) {
        val recipeId = _state.value.activeRecipeId ?: return
        scalePreferences.setScale(recipeId, scale)
    }

    /**
     * Clears every cooking session, then invokes [onDone] so the caller can finish the screen. The
     * callback runs only after the clear completes so it isn't cancelled by the screen tearing
     * down.
     */
    fun finishCooking(onDone: () -> Unit) {
        scope.launch {
            sessionRepository.stopAll()
            timerRepository.dismissAll()
            inAppReviewService.onMilestone(ReviewMilestone.CookingFinished)
            onDone()
        }
    }

    /**
     * Tap on a step's timer chip: starts a timer for [duration] in direction line [stepIndex] of
     * the active recipe, or, if that timer already exists, pauses, resumes, or clears it.
     */
    fun onStepTimer(stepIndex: Int, duration: StepDuration) {
        val recipe = _state.value.activeRecipe ?: return
        val id = CookTimer.idFor(recipe.id, stepIndex, duration)
        if (timerRepository.timers.value.any { it.id == id }) {
            timerRepository.toggle(id)
            return
        }
        timerRepository.start(
            recipeId = recipe.id,
            recipeTitle = recipe.title,
            stepIndex = stepIndex,
            stepNumber =
                CookDirections.stepNumber(CookDirections.lines(recipe.directions), stepIndex),
            duration = duration,
        )
    }

    /** Tap on a running timer: pause, resume, or clear it once done. */
    fun toggleTimer(id: String) {
        timerRepository.toggle(id)
    }

    fun dismissTimer(id: String) {
        timerRepository.dismiss(id)
    }

    fun editTimer(id: String, remainingMillis: Long) {
        timerRepository.setRemaining(id, remainingMillis)
    }

    /** Two-state toggle for the native iOS screen: split ↔ stacked, step-by-step → split. */
    fun toggleLayout() {
        val next =
            if (_state.value.layoutMode == CookModeBloc.LayoutMode.Split) {
                CookModeBloc.LayoutMode.Stacked
            } else {
                CookModeBloc.LayoutMode.Split
            }
        setLayoutMode(next)
    }

    fun setLayoutMode(mode: CookModeBloc.LayoutMode) {
        settings.putString(KEY_LAYOUT_MODE, mode.name)
        _state.update { it.copy(layoutMode = mode) }
    }

    /** Strike out, or restore, the active recipe's ingredient line at [index]. */
    fun toggleIngredient(index: Int) {
        val recipeId = _state.value.activeRecipeId ?: return
        val current = _state.value.progress.crossedOutIngredients
        val next = if (index in current) current - index else current + index
        _state.update { it.copy(progress = it.progress.copy(crossedOutIngredients = next)) }
        scope.launch { sessionRepository.setCrossedOutIngredients(recipeId, next) }
    }

    /**
     * Next ingredient during mise en place (on to the first step after the last), else next step.
     */
    fun nextStep() {
        if (isPrepping()) movePrep(1) else moveStep { current, _ -> current + 1 }
    }

    /**
     * Previous ingredient during mise en place, else previous step. From the first step of the
     * step-by-step walkthrough, goes back to the last ingredient of mise en place.
     */
    fun previousStep() {
        val state = state.value
        val recipe = state.activeRecipe ?: return
        val prep = prepIngredients(recipe)
        when {
            isPrepping() -> movePrep(-1)
            state.layoutMode == CookModeBloc.LayoutMode.Steps &&
                state.progress.currentStep <= 0 &&
                prep.isNotEmpty() -> setPrep(recipe.id, prep.last(), done = false)
            else -> moveStep { current, _ -> current - 1 }
        }
    }

    /** Mise en place: jump to the ingredient line at [index], unless it's a section header. */
    fun goToPrep(index: Int) {
        val recipe = _state.value.activeRecipe ?: return
        if (index !in prepIngredients(recipe)) return
        setPrep(recipe.id, index, done = false)
    }

    /** Ends mise en place, leaving the first step current. */
    fun skipPrep() {
        val state = _state.value
        val recipe = state.activeRecipe ?: return
        setPrep(recipe.id, state.progress.prepIngredient, done = true)
    }

    /**
     * True while the step-by-step walkthrough is on mise en place. The other layouts show every
     * ingredient at once, so they never are.
     */
    fun isPrepping(): Boolean {
        val state = state.value
        val recipe = state.activeRecipe ?: return false
        return state.layoutMode == CookModeBloc.LayoutMode.Steps &&
            state.progress.isPrepping(prepIngredients(recipe))
    }

    /** Moves mise en place [delta] ingredients; moving past the last one finishes it. */
    private fun movePrep(delta: Int) {
        val state = _state.value
        val recipe = state.activeRecipe ?: return
        val prep = prepIngredients(recipe)
        val position = prep.indexOf(state.progress.prepIngredient).coerceAtLeast(0)
        val next = position + delta
        when {
            next < 0 -> return
            next >= prep.size -> setPrep(recipe.id, prep.last(), done = true)
            else -> setPrep(recipe.id, prep[next], done = false)
        }
    }

    private fun setPrep(recipeId: Long, ingredient: Int, done: Boolean) {
        _state.update {
            it.copy(progress = it.progress.copy(prepIngredient = ingredient, isPrepDone = done))
        }
        scope.launch { sessionRepository.setPrep(recipeId, ingredient, done) }
    }

    private fun prepIngredients(recipe: Recipe): List<Int> =
        cookModePrepIngredients(cookModeLines(recipe.ingredients))

    /** Jumps to the step at [index]: a real step, never the Done screen. */
    fun goToStep(index: Int) = moveStep { _, stepCount -> index.coerceAtMost(stepCount - 1) }

    /**
     * Moves the current step to [target] (given the current step and the step count), kept between
     * the first step and the Done screen.
     */
    private fun moveStep(target: (current: Int, stepCount: Int) -> Int) {
        val state = _state.value
        val recipe = state.activeRecipe ?: return
        val stepCount = cookModeLines(recipe.directions).size
        val current = state.progress.currentStep.coerceIn(0, stepCount)
        val next = target(current, stepCount).coerceIn(0, stepCount)
        if (next == state.progress.currentStep) return
        _state.update { it.copy(progress = it.progress.copy(currentStep = next)) }
        scope.launch { sessionRepository.setCurrentStep(recipe.id, next) }
    }

    /**
     * Finishes only the active recipe: its session is removed, and the next recipe being cooked
     * becomes active. When it was the last one, reports the cooking milestone and invokes [onDone]
     * so the caller can close cook mode.
     */
    fun finishActiveRecipe(onDone: () -> Unit) {
        val state = _state.value
        val recipeId = state.activeRecipeId ?: return
        val othersCooking = state.cookingRecipes.any { it.id != recipeId }
        scope.launch {
            sessionRepository.stop(listOf(recipeId))
            // Its timers end with it; other recipes' timers keep running.
            timerRepository.timers.value
                .filter { it.recipeId == recipeId }
                .forEach { timerRepository.dismiss(it.id) }
            if (!othersCooking) {
                inAppReviewService.onMilestone(ReviewMilestone.CookingFinished)
                onDone()
            }
        }
    }

    fun setRating(stars: Int) {
        val recipe = _state.value.activeRecipe ?: return
        val rating = stars.coerceIn(1, MAX_STARS)
        if (recipe.starRating == rating) return
        scope.launch { recipeRepository.updateRecipe(recipe.copy(starRating = rating)) }
    }

    /**
     * Adds [note] to the end of the active recipe's description, on its own line and prefixed with
     * today's date, e.g. "March 23, 2021: Needed 5 more minutes." Recipes have no notes field, and
     * the description syncs and shows on recipe detail.
     */
    fun saveNote(note: String) {
        val recipe = _state.value.activeRecipe ?: return
        val text = note.trim()
        if (text.isEmpty()) return
        val dated = "${dateTimeUtil.longDate(dateTimeUtil.now)}: $text"
        val description =
            recipe.description?.trimEnd()?.takeIf { it.isNotEmpty() }?.let { "$it\n\n$dated" }
                ?: dated
        _state.update { it.copy(isNoteSaved = true) }
        scope.launch { recipeRepository.updateRecipe(recipe.copy(description = description)) }
    }

    fun setVoiceControl(enabled: Boolean) {
        settings.putBoolean(KEY_VOICE_CONTROL, enabled)
        _state.update { it.copy(voiceControl = enabled) }
    }

    fun toggleKeepScreenOn() {
        keepScreenOnRepository.toggle()
    }

    fun increaseTextSize() = textPreferences.increaseTextSize()

    fun decreaseTextSize() = textPreferences.decreaseTextSize()

    fun toggleBoldText() = textPreferences.toggleBoldText()

    /**
     * Mark a coach mark seen, but only if it's the one currently showing, so tapping a control
     * dismisses its own tip without consuming tips further down the queue.
     */
    fun dismissCoachMark(id: String) {
        if (coachMarkController.activeCoachMark.value == id) {
            coachMarkController.dismiss(id)
        }
    }

    /**
     * Gate for the AI chat button. Returns true when the caller should emit the open-chat output;
     * otherwise it has raised the premium upsell and the caller should do nothing.
     *
     * Read from [state] rather than `_state` — the entitlement is folded in downstream by
     * [combineStates], so `_state` never carries it.
     */
    fun requestAiChat(): Boolean {
        if (state.value.isSubscribed) return true
        _state.update { it.copy(showPremiumRequiredDialog = true) }
        return false
    }

    fun dismissPremiumRequiredDialog() {
        _state.update { it.copy(showPremiumRequiredDialog = false) }
    }

    override fun onCleared() {
        super.onCleared()
        // Leaving the screen without dismissing frees the queue so other coach marks can show.
        CoachMarkId.cookModeSequence.forEach(coachMarkController::release)
    }

    data class State(
        val isLoading: Boolean = true,
        val cookingRecipes: List<Recipe> = emptyList(),
        val activeRecipeId: Long? = null,
        val ingredientScale: Double = DEFAULT_INGREDIENT_SCALE,
        val layoutMode: CookModeBloc.LayoutMode = CookModeBloc.LayoutMode.Split,
        val keepScreenOn: Boolean = true,
        val textScale: Float = CookTextPreferencesRepository.TEXT_SCALES.first(),
        val boldText: Boolean = false,
        val voiceControl: Boolean = false,
        val activeCoachMark: String? = null,
        val showAiChat: Boolean = false,
        /** Gated on the Cook Mode Steps feature flag. */
        val stepsEnabled: Boolean = false,
        val isSubscribed: Boolean = false,
        val showPremiumRequiredDialog: Boolean = false,
        val timers: List<CookTimer> = emptyList(),
        val progress: CookingProgress = CookingProgress(),
        val isNoteSaved: Boolean = false,
        /** The AI's per-step ingredients for the active recipe, once it has answered. */
        val aiStepIngredients: AiStepIngredientMatch? = null,
    ) {
        val activeRecipe: Recipe?
            get() = cookingRecipes.firstOrNull { it.id == activeRecipeId }
    }

    /** The AI's per-step ingredient indexes for [recipeId], as asked about [steps]. */
    data class AiStepIngredientMatch(
        val recipeId: Long,
        val steps: List<String>,
        val ingredients: List<List<Int>>,
    )

    private data class AiStepRequest(
        val recipeId: Long,
        val ingredientLines: List<String>,
        val steps: List<String>,
        val allowCloud: Boolean,
    )

    @AssistedFactory
    fun interface Factory {
        fun create(initialRecipeId: Long): CookModeViewModel
    }

    /**
     * The saved layout. Older builds only stored a split/stacked boolean under [KEY_LAYOUT_SPLIT],
     * so fall back to it before the default (split).
     */
    private fun readLayoutMode(): CookModeBloc.LayoutMode {
        settings.getStringOrNull(KEY_LAYOUT_MODE)?.let { saved ->
            CookModeBloc.LayoutMode.entries
                .firstOrNull { it.name == saved }
                ?.let {
                    return it
                }
        }
        return if (settings.getBoolean(KEY_LAYOUT_SPLIT, defaultValue = true)) {
            CookModeBloc.LayoutMode.Split
        } else {
            CookModeBloc.LayoutMode.Stacked
        }
    }

    private companion object {
        const val KEY_LAYOUT_SPLIT = "cook_mode_layout_split"
        const val KEY_LAYOUT_MODE = "cook_mode_layout"
        const val KEY_VOICE_CONTROL = "cook_mode_voice_control"
        const val MAX_STARS = 5
    }
}
