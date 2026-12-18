package com.plusmobileapps.chefmate.cook.impl

import com.plusmobileapps.chefmate.BlocContext
import com.plusmobileapps.chefmate.Consumer
import com.plusmobileapps.chefmate.cook.CookModeBloc
import com.plusmobileapps.chefmate.cook.WhatsCookingBloc
import com.plusmobileapps.chefmate.cook.cookModeLines
import com.plusmobileapps.chefmate.cook.cookModePrepIngredients
import com.plusmobileapps.chefmate.cook.timer.StepDuration
import com.plusmobileapps.chefmate.cook.voice.CookVoiceCommand
import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.di.CoachMarkId
import com.plusmobileapps.chefmate.di.CookTextPreferencesRepository
import com.plusmobileapps.chefmate.getViewModel
import com.plusmobileapps.chefmate.mapState
import com.plusmobileapps.metro.extensions.assistedfactory.ContributesAssistedFactory
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedInject
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.StateFlow

@AssistedInject
@ContributesAssistedFactory(scope = AppScope::class, assistedFactory = CookModeBloc.Factory::class)
class CookModeBlocImpl(
    @Assisted context: BlocContext,
    @Assisted private val initialRecipeId: Long,
    @Assisted private val output: Consumer<CookModeBloc.Output>,
    private val viewModelFactory: CookModeViewModel.Factory,
    whatsCookingFactory: WhatsCookingBloc.Factory,
) : CookModeBloc, BlocContext by context {

    private val viewModel: CookModeViewModel = instanceKeeper.getViewModel {
        viewModelFactory.create(initialRecipeId)
    }

    override val whatsCookingBloc: WhatsCookingBloc =
        whatsCookingFactory.create(context = context, output = ::handleWhatsCookingOutput)

    override val state: StateFlow<CookModeBloc.Model> =
        viewModel.state.mapState { vm ->
            val active = vm.activeRecipe
            val ingredientLines = active?.let { cookModeLines(it.ingredients) }.orEmpty()
            val directionSteps = active?.let { cookModeLines(it.directions) }.orEmpty()
            // A recipe edited mid-cook can have fewer lines than the saved progress points at.
            val currentStep = vm.progress.currentStep.coerceIn(0, directionSteps.size)
            val prep = cookModePrepIngredients(ingredientLines)
            val prepIngredient =
                vm.progress.prepIngredient.takeIf { it in prep } ?: prep.firstOrNull() ?: 0
            val isPrepping = vm.progress.copy(currentStep = currentStep).isPrepping(prep)
            val aiIngredients =
                vm.aiStepIngredients
                    ?.takeIf { it.recipeId == active?.id && it.steps == directionSteps }
                    ?.ingredients
            // The ingredients step [index] uses: the AI's answer once it has one, else the
            // ingredient names found in the step text.
            fun stepIngredients(index: Int): List<Int> {
                val step = directionSteps.getOrNull(index) ?: return emptyList()
                return aiIngredients?.getOrNull(index)?.filter { it in ingredientLines.indices }
                    ?: StepIngredientMatcher.match(step, ingredientLines)
            }
            CookModeBloc.Model(
                isLoading = vm.isLoading,
                activeRecipe = active,
                ingredientScale = vm.ingredientScale,
                activeSessions =
                    vm.cookingRecipes
                        .map { recipe ->
                            CookModeBloc.Model.Chip(
                                recipeId = recipe.id,
                                title = recipe.title,
                                isActive = recipe.id == vm.activeRecipeId,
                            )
                        }
                        .toImmutableList(),
                // With the flag off, a saved step-by-step choice shows as split but stays saved,
                // so it comes back if the flag is turned on again.
                layoutMode =
                    if (!vm.stepsEnabled && vm.layoutMode == CookModeBloc.LayoutMode.Steps) {
                        CookModeBloc.LayoutMode.Split
                    } else {
                        vm.layoutMode
                    },
                layoutModes =
                    CookModeBloc.LayoutMode.entries
                        .filter { vm.stepsEnabled || it != CookModeBloc.LayoutMode.Steps }
                        .toImmutableList(),
                keepScreenOn = vm.keepScreenOn,
                textScale = vm.textScale,
                canIncreaseTextSize =
                    vm.textScale < CookTextPreferencesRepository.TEXT_SCALES.last(),
                canDecreaseTextSize =
                    vm.textScale > CookTextPreferencesRepository.TEXT_SCALES.first(),
                boldText = vm.boldText,
                voiceControl = vm.voiceControl,
                activeCoachMark = vm.activeCoachMark,
                // Only offer AI chat once a recipe is active — it's the context handed to the chat.
                showAiChat = vm.showAiChat && active != null,
                isSubscribed = vm.isSubscribed,
                showPremiumRequiredDialog = vm.showPremiumRequiredDialog,
                timers = vm.timers.toImmutableList(),
                ingredientLines = ingredientLines.toImmutableList(),
                directionSteps = directionSteps.toImmutableList(),
                crossedOutIngredients =
                    vm.progress.crossedOutIngredients
                        .filter { it in ingredientLines.indices }
                        .toImmutableSet(),
                currentStep = currentStep,
                currentStepIngredients = stepIngredients(currentStep).toImmutableList(),
                isNoteSaved = vm.isNoteSaved,
                isPrepping = isPrepping,
                prepIngredients = prep.toImmutableList(),
                prepIngredient = prepIngredient,
                // Matching every step is only worth it while mise en place shows the answer.
                prepIngredientSteps =
                    if (isPrepping) {
                        directionSteps.indices
                            .filter { prepIngredient in stepIngredients(it) }
                            .toImmutableList()
                    } else {
                        persistentListOf()
                    },
            )
        }

    override fun onCloseClicked() {
        output.onNext(CookModeBloc.Output.Finished)
    }

    override fun onFinishClicked() {
        viewModel.finishCooking { output.onNext(CookModeBloc.Output.Finished) }
    }

    override fun onRecipeChipClicked(recipeId: Long) {
        viewModel.selectRecipe(recipeId)
    }

    override fun onScaleChanged(scale: Double) {
        viewModel.setScale(scale)
    }

    override fun onAiChatClicked() {
        val activeRecipeId = state.value.activeRecipe?.id ?: return
        if (viewModel.requestAiChat()) {
            output.onNext(CookModeBloc.Output.OpenAiChat(activeRecipeId))
        }
    }

    override fun onViewRecipeClicked() {
        val activeRecipeId = state.value.activeRecipe?.id ?: return
        output.onNext(CookModeBloc.Output.OpenRecipeDetail(activeRecipeId))
    }

    override fun onPremiumRequiredDismissed() {
        viewModel.dismissPremiumRequiredDialog()
    }

    override fun onStepTimerClicked(stepIndex: Int, duration: StepDuration) {
        viewModel.onStepTimer(stepIndex, duration)
    }

    override fun onTimerClicked(id: String) {
        viewModel.toggleTimer(id)
    }

    override fun onTimerDismissed(id: String) {
        viewModel.dismissTimer(id)
    }

    override fun onTimerEdited(id: String, remainingMillis: Long) {
        viewModel.editTimer(id, remainingMillis)
    }

    override fun onLayoutToggled() {
        viewModel.dismissCoachMark(CoachMarkId.COOK_MODE_LAYOUT)
        viewModel.toggleLayout()
    }

    override fun onLayoutModeSelected(mode: CookModeBloc.LayoutMode) {
        viewModel.dismissCoachMark(CoachMarkId.COOK_MODE_LAYOUT)
        viewModel.setLayoutMode(mode)
    }

    override fun onIngredientToggled(index: Int) {
        viewModel.toggleIngredient(index)
    }

    override fun onNextStepClicked() {
        viewModel.nextStep()
    }

    override fun onPreviousStepClicked() {
        viewModel.previousStep()
    }

    override fun onStepClicked(index: Int) {
        viewModel.goToStep(index)
    }

    override fun onPrepIngredientClicked(index: Int) {
        viewModel.goToPrep(index)
    }

    override fun onSkipPrepClicked() {
        viewModel.skipPrep()
    }

    override fun onVoiceControlChanged(enabled: Boolean) {
        viewModel.setVoiceControl(enabled)
    }

    override fun onVoiceCommand(command: CookVoiceCommand) {
        when (command) {
            CookVoiceCommand.Next -> viewModel.nextStep()
            CookVoiceCommand.Back -> viewModel.previousStep()
            CookVoiceCommand.Skip -> if (viewModel.isPrepping()) viewModel.skipPrep()
        }
    }

    override fun onFinishRecipeClicked() {
        viewModel.finishActiveRecipe { output.onNext(CookModeBloc.Output.Finished) }
    }

    override fun onRatingChanged(stars: Int) {
        viewModel.setRating(stars)
    }

    override fun onNoteSaved(note: String) {
        viewModel.saveNote(note)
    }

    override fun onKeepScreenOnToggled() {
        viewModel.dismissCoachMark(CoachMarkId.COOK_MODE_KEEP_SCREEN_ON)
        viewModel.toggleKeepScreenOn()
    }

    override fun onTextSizeIncreased() {
        viewModel.increaseTextSize()
    }

    override fun onTextSizeDecreased() {
        viewModel.decreaseTextSize()
    }

    override fun onBoldTextToggled() {
        viewModel.toggleBoldText()
    }

    override fun onCoachMarkDismissed(id: String) {
        viewModel.dismissCoachMark(id)
    }

    override fun onBackClicked() {
        output.onNext(CookModeBloc.Output.Finished)
    }

    private fun handleWhatsCookingOutput(out: WhatsCookingBloc.Output) {
        when (out) {
            WhatsCookingBloc.Output.Closed -> {
                // Dismissal is handled at the screen level (sheet swipe / modal close button) —
                // nothing to do at the bloc layer.
            }
            is WhatsCookingBloc.Output.RecipeSelected -> viewModel.selectRecipe(out.recipeId)
        }
    }
}
