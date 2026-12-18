package com.plusmobileapps.chefmate.cook

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.plusmobileapps.chefmate.BackClickBloc
import com.plusmobileapps.chefmate.BlocContext
import com.plusmobileapps.chefmate.Consumer
import com.plusmobileapps.chefmate.cook.timer.CookTimer
import com.plusmobileapps.chefmate.cook.timer.StepDuration
import com.plusmobileapps.chefmate.cook.ui.CookModeScreen
import com.plusmobileapps.chefmate.cook.voice.CookVoiceCommand
import com.plusmobileapps.chefmate.recipe.data.DEFAULT_INGREDIENT_SCALE
import com.plusmobileapps.chefmate.recipe.data.Recipe
import com.plusmobileapps.chefmate.ui.ComposeScreen
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.StateFlow

interface CookModeBloc : BackClickBloc, ComposeScreen {
    val state: StateFlow<Model>

    /**
     * What's Cooking sub-bloc — kept alive for the lifetime of Cook Mode so the inline mobile sheet
     * and the tablet modal share its state (selection, select-mode toggle, etc.).
     */
    val whatsCookingBloc: WhatsCookingBloc

    fun onCloseClicked()

    /** Clears every recipe from cook mode and finishes the session. */
    fun onFinishClicked()

    fun onRecipeChipClicked(recipeId: Long)

    /**
     * Pick a new ingredient scale factor (e.g. `2.0` for 2×) for the active recipe. Persisted per
     * recipe so it carries over from recipe detail and survives leaving Cook Mode.
     */
    fun onScaleChanged(scale: Double)

    /**
     * Open the AI chat grounded in the active recipe. Only surfaced when [Model.showAiChat]. For a
     * non-subscriber this opens the premium upsell instead — see [Model.isSubscribed].
     */
    fun onAiChatClicked()

    /** Close Cook Mode and open the active recipe's detail screen in its place. */
    fun onViewRecipeClicked()

    /** Dismiss the "ChefMate Premium required" dialog. */
    fun onPremiumRequiredDismissed()

    /**
     * Tap on a timer chip in a step: starts a timer for [duration] found in direction line
     * [stepIndex] of the active recipe (lines as split by
     * [com.plusmobileapps.chefmate.cook.timer.CookDirections.lines]). If that timer already exists
     * the tap pauses, resumes, or clears it instead.
     */
    fun onStepTimerClicked(stepIndex: Int, duration: StepDuration)

    /** Tap on a running timer in the bottom bar: pause, resume, or clear it once done. */
    fun onTimerClicked(id: String)

    fun onTimerDismissed(id: String)

    /** The cook set a new time left on the timer [id] from the timers menu. */
    fun onTimerEdited(id: String, remainingMillis: Long)

    /**
     * Flip between the split and stacked layouts (from step-by-step, back to split). Used by the
     * native iOS screen's two-state toggle; the Compose screen picks a layout with
     * [onLayoutModeSelected].
     */
    fun onLayoutToggled()

    fun onLayoutModeSelected(mode: LayoutMode)

    /** Strike out (or restore) the ingredient line at [index]. Saved with the cooking session. */
    fun onIngredientToggled(index: Int)

    /**
     * Step-by-step mode: advance to the next step, or from the last step to the Done screen. During
     * mise en place ([Model.isPrepping]) it moves to the next ingredient instead, and from the last
     * one on to the first step.
     */
    fun onNextStepClicked()

    /**
     * Step-by-step mode: go back one step (from the Done screen, back to the last step). From the
     * first step it goes back to the last ingredient of mise en place; during mise en place it
     * moves to the previous ingredient.
     */
    fun onPreviousStepClicked()

    /** Mise en place: jump to the ingredient line at [index] (tapped in the ingredient list). */
    fun onPrepIngredientClicked(index: Int)

    /** Mise en place: skip the rest of it and go straight to the first step. */
    fun onSkipPrepClicked()

    /**
     * Turn hands-free voice control of the step-by-step walkthrough on or off (see
     * [Model.voiceControl]). The screen asks for microphone access before turning it on, and turns
     * it off again if that access is lost.
     */
    fun onVoiceControlChanged(enabled: Boolean)

    /**
     * The cook said [command] with voice control on: Next and Back move like the buttons, and Skip
     * leaves mise en place (it does nothing once the steps have started).
     */
    fun onVoiceCommand(command: CookVoiceCommand)

    /** Step-by-step mode: jump straight to the step at [index] (tapped in the step list). */
    fun onStepClicked(index: Int)

    /**
     * Done screen: finish the active recipe only. Other recipes being cooked stay, and the next one
     * becomes active; cook mode closes once none are left.
     */
    fun onFinishRecipeClicked()

    /** Done screen: rate the active recipe from 1 to 5 stars. */
    fun onRatingChanged(stars: Int)

    /** Done screen: add [note] to the end of the active recipe's description, dated. */
    fun onNoteSaved(note: String)

    fun onKeepScreenOnToggled()

    /** Step the ingredient and direction text up one size (see [Model.textScale]). */
    fun onTextSizeIncreased()

    /** Step the ingredient and direction text down one size (see [Model.textScale]). */
    fun onTextSizeDecreased()

    /** Toggle bold, full-contrast ingredient and direction text for reading at arm's length. */
    fun onBoldTextToggled()

    /** Marks the first-run coach mark with [id] as seen so it never shows again. */
    fun onCoachMarkDismissed(id: String)

    @Composable
    override fun Content(modifier: Modifier) {
        CookModeScreen(bloc = this, modifier = modifier)
    }

    enum class LayoutMode {
        Stacked,
        Split,
        /**
         * Guided walkthrough. It opens on mise en place, a pass through the ingredients one at a
         * time (see [Model.isPrepping]), then shows every direction step in a scrolling list, the
         * current one highlighted with the ingredients it mentions beside it (below it on phones).
         */
        Steps,
    }

    data class Model(
        val isLoading: Boolean = true,
        val activeRecipe: Recipe? = null,
        /**
         * Scale factor applied to the active recipe's ingredient amounts (1× = author's amounts).
         */
        val ingredientScale: Double = DEFAULT_INGREDIENT_SCALE,
        val activeSessions: ImmutableList<Chip> = persistentListOf(),
        val layoutMode: LayoutMode = LayoutMode.Split,
        /** Layouts the picker offers. [LayoutMode.Steps] is gated on the Cook Mode Steps flag. */
        val layoutModes: ImmutableList<LayoutMode> = LayoutMode.entries.toImmutableList(),
        val keepScreenOn: Boolean = true,
        /**
         * Multiplier applied to the ingredient and direction text only (not the header). Persisted
         * app-wide.
         */
        val textScale: Float = 1f,
        val canIncreaseTextSize: Boolean = true,
        val canDecreaseTextSize: Boolean = false,
        /** Bold, full-contrast ingredient and direction text. */
        val boldText: Boolean = false,
        /**
         * Hands-free control of the step-by-step walkthrough: while on, the screen listens for
         * "next", "back" and "skip" (see [CookVoiceCommand]). Persisted app-wide.
         */
        val voiceControl: Boolean = false,
        /** Id of the first-run coach mark currently allowed to show, or null when none. */
        val activeCoachMark: String? = null,
        /** Gated on the AI Chat feature flag — hides the chat button entirely when off. */
        val showAiChat: Boolean = false,
        /**
         * ChefMate Premium entitlement. Unlike [showAiChat] this doesn't hide the button: a
         * non-subscriber still sees it, marked as premium, and tapping it opens the upsell.
         */
        val isSubscribed: Boolean = false,
        /** True while the premium upsell dialog is shown. */
        val showPremiumRequiredDialog: Boolean = false,
        /**
         * Every Cook Mode timer, across all recipes, soonest-ending first. Countdowns are derived
         * from wall-clock time ([CookTimer.remainingMillis]) so the UI ticks without the BLoC
         * emitting every second.
         */
        val timers: ImmutableList<CookTimer> = persistentListOf(),
        /** The active recipe's ingredient lines (see [cookModeLines]). */
        val ingredientLines: ImmutableList<String> = persistentListOf(),
        /** The active recipe's direction steps, one per line (see [cookModeLines]). */
        val directionSteps: ImmutableList<String> = persistentListOf(),
        /** Indexes into [ingredientLines] the cook has struck out. */
        val crossedOutIngredients: ImmutableSet<Int> = persistentSetOf(),
        /**
         * 0-based index into [directionSteps] of the step being cooked. Equal to the step count
         * once the cook has stepped past the last one: see [isDone].
         */
        val currentStep: Int = 0,
        /**
         * Indexes into [ingredientLines] of the ingredients the current step mentions, matched
         * fuzzily by name, so the step card can list them without flipping back to the list.
         */
        val currentStepIngredients: ImmutableList<Int> = persistentListOf(),
        /** True once a note from the Done screen has been saved to the active recipe. */
        val isNoteSaved: Boolean = false,
        /**
         * True while the cook is on mise en place, gathering and measuring the ingredients one at a
         * time before the first step. Only the step-by-step layout shows it. False once they've
         * finished or skipped it, past the first step, or when the recipe has no ingredients.
         */
        val isPrepping: Boolean = false,
        /**
         * Indexes into [ingredientLines] that mise en place walks through, in order: every line but
         * section headers.
         */
        val prepIngredients: ImmutableList<Int> = persistentListOf(),
        /** Index into [ingredientLines] of the ingredient being gathered in mise en place. */
        val prepIngredient: Int = 0,
        /**
         * Indexes into [directionSteps] of the steps that use [prepIngredient], so the cook knows
         * how to prep it (chopped for step 2, melted for step 5).
         */
        val prepIngredientSteps: ImmutableList<Int> = persistentListOf(),
    ) {
        /** 0-based position of [prepIngredient] in [prepIngredients], for "Ingredient 3 of 9". */
        val prepPosition: Int
            get() = prepIngredients.indexOf(prepIngredient).coerceAtLeast(0)

        /** Step count, for the "Step 3 of 9" progress label. */
        val stepCount: Int
            get() = directionSteps.size

        /** True when the cook has stepped past the last step, so the Done screen shows. */
        val isDone: Boolean
            get() = currentStep >= directionSteps.size

        data class Chip(val recipeId: Long, val title: String, val isActive: Boolean)
    }

    sealed class Output {
        data object Finished : Output()

        /** Open the AI chat grounded in the recipe with this id. */
        data class OpenAiChat(val recipeId: Long) : Output()

        /** Close Cook Mode and show the detail screen for the recipe with this id. */
        data class OpenRecipeDetail(val recipeId: Long) : Output()
    }

    fun interface Factory {
        fun create(
            context: BlocContext,
            initialRecipeId: Long,
            output: Consumer<Output>,
        ): CookModeBloc
    }
}
