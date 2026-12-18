package com.plusmobileapps.chefmate.cook.impl.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import com.plusmobileapps.chefmate.cook.CookModeBloc
import com.plusmobileapps.chefmate.cook.WhatsCookingBloc
import com.plusmobileapps.chefmate.cook.cookModeLines
import com.plusmobileapps.chefmate.cook.cookModePrepIngredients
import com.plusmobileapps.chefmate.cook.impl.StepIngredientMatcher
import com.plusmobileapps.chefmate.cook.timer.CookTimer
import com.plusmobileapps.chefmate.cook.timer.StepDuration
import com.plusmobileapps.chefmate.cook.timer.StepDurationParser
import com.plusmobileapps.chefmate.cook.ui.CookModeScreen
import com.plusmobileapps.chefmate.cook.ui.CookTimerEditPreviewContent
import com.plusmobileapps.chefmate.cook.ui.CookTimersMenuPreviewContent
import com.plusmobileapps.chefmate.cook.ui.LocalCookTimerClock
import com.plusmobileapps.chefmate.cook.voice.CookVoiceCommand
import com.plusmobileapps.chefmate.recipe.data.Recipe
import com.plusmobileapps.chefmate.ui.theme.ChefMateTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow

val previewWhatsCookingBloc: WhatsCookingBloc =
    object : WhatsCookingBloc {
        override val state =
            MutableStateFlow(
                WhatsCookingBloc.Model(
                    recipes =
                        persistentListOf(
                            WhatsCookingBloc.Model.Item(1L, "Pasta Carbonara", null),
                            WhatsCookingBloc.Model.Item(2L, "Caesar Salad", null),
                        ),
                ),
            )

        override fun onRecipeClicked(recipeId: Long) = Unit

        override fun onSelectModeToggled() = Unit

        override fun onSelectionToggled(recipeId: Long) = Unit

        override fun onDeleteSelectedClicked() = Unit

        override fun onCloseClicked() = Unit
    }

/**
 * Fills in what the real BLoC derives from the active recipe (its lines and the current step's
 * ingredients), so each preview only has to set the recipe and the progress.
 */
private fun CookModeBloc.Model.withRecipeLines(): CookModeBloc.Model {
    val recipe = activeRecipe ?: return this
    val ingredients = cookModeLines(recipe.ingredients)
    val steps = cookModeLines(recipe.directions)
    return copy(
        ingredientLines = ingredients.toImmutableList(),
        directionSteps = steps.toImmutableList(),
        currentStepIngredients =
            steps
                .getOrNull(currentStep)
                ?.let { StepIngredientMatcher.match(it, ingredients) }
                .orEmpty()
                .toImmutableList(),
        prepIngredients = cookModePrepIngredients(ingredients).toImmutableList(),
        prepIngredientSteps =
            steps.indices
                .filter { prepIngredient in StepIngredientMatcher.match(steps[it], ingredients) }
                .toImmutableList(),
    )
}

private fun cookBloc(model: CookModeBloc.Model): CookModeBloc =
    object : CookModeBloc {
        override val state = MutableStateFlow(model.withRecipeLines())
        override val whatsCookingBloc = previewWhatsCookingBloc

        override fun onCloseClicked() = Unit

        override fun onFinishClicked() = Unit

        override fun onRecipeChipClicked(recipeId: Long) = Unit

        override fun onScaleChanged(scale: Double) = Unit

        override fun onAiChatClicked() = Unit

        override fun onViewRecipeClicked() = Unit

        override fun onPremiumRequiredDismissed() = Unit

        override fun onStepTimerClicked(stepIndex: Int, duration: StepDuration) = Unit

        override fun onTimerClicked(id: String) = Unit

        override fun onTimerDismissed(id: String) = Unit

        override fun onTimerEdited(id: String, remainingMillis: Long) = Unit

        override fun onLayoutToggled() = Unit

        override fun onLayoutModeSelected(mode: CookModeBloc.LayoutMode) = Unit

        override fun onIngredientToggled(index: Int) = Unit

        override fun onNextStepClicked() = Unit

        override fun onPreviousStepClicked() = Unit

        override fun onStepClicked(index: Int) = Unit

        override fun onPrepIngredientClicked(index: Int) = Unit

        override fun onSkipPrepClicked() = Unit

        override fun onVoiceControlChanged(enabled: Boolean) = Unit

        override fun onVoiceCommand(command: CookVoiceCommand) = Unit

        override fun onFinishRecipeClicked() = Unit

        override fun onRatingChanged(stars: Int) = Unit

        override fun onNoteSaved(note: String) = Unit

        override fun onKeepScreenOnToggled() = Unit

        override fun onTextSizeIncreased() = Unit

        override fun onTextSizeDecreased() = Unit

        override fun onBoldTextToggled() = Unit

        override fun onCoachMarkDismissed(id: String) = Unit

        override fun onBackClicked() = Unit
    }

private val activeSessionsSample =
    persistentListOf(
        CookModeBloc.Model.Chip(1L, "Pasta Carbonara", isActive = true),
        CookModeBloc.Model.Chip(2L, "Caesar Salad", isActive = false),
    )

// Inline **bold** / _italic_ markdown in the ingredients and directions exercises the rich-text
// rendering on the cook-mode rows (issue: markdown wasn't formatted in cook mode).
private val sampleWithMarkdown =
    Recipe.Sample.copy(
        ingredients =
            "200g **spaghetti**\n100g _guanciale_\n2 large eggs\n50g pecorino romano\n" +
                "Freshly cracked **black pepper**\nSalt",
        directions =
            "Bring a large pot of **salted water** to a boil and cook pasta until _al dente_.\n" +
                "Meanwhile, render the guanciale in a wide pan over medium heat until crisp.\n" +
                "Whisk eggs and pecorino in a bowl with plenty of black pepper.\n" +
                "Drain pasta (reserving a cup of water) and add to the pan _off the heat_.\n" +
                "Pour in the egg mixture and toss vigorously until **silky**.",
    )

/**
 * Fixed "now" for timer previews; provide it via `LocalCookTimerClock` so countdowns are stable.
 */
const val PREVIEW_TIMER_NOW_MILLIS: Long = 1_700_000_000_000

private val sampleWithTimers =
    Recipe.Sample.copy(
        id = 1L,
        title = "Weeknight Lasagna",
        directions =
            "Simmer the sauce for 10–15 min, stirring occasionally.\n" +
                "Layer noodles, sauce, and cheese in a 9x13 dish.\n" +
                "Bake covered 25 minutes, then uncovered 10 minutes until bubbling.\n" +
                "Let rest for a 10-minute stretch before slicing.",
    )

private fun previewTimer(
    stepIndex: Int,
    durationIndex: Int,
    build: (CookTimer) -> CookTimer,
): CookTimer {
    val lines = sampleWithTimers.directions.split("\n")
    val duration = StepDurationParser.parse(lines[stepIndex])[durationIndex]
    return build(
        CookTimer(
            id = CookTimer.idFor(sampleWithTimers.id, stepIndex, duration),
            recipeId = sampleWithTimers.id,
            recipeTitle = sampleWithTimers.title,
            stepNumber = stepIndex + 1,
            label = duration.text,
            durationMillis = duration.minSeconds * 1000,
            endsAtMillis = PREVIEW_TIMER_NOW_MILLIS + duration.minSeconds * 1000,
        ),
    )
}

// Step timers: one running (step 3), one paused, one done, and one from another recipe in the bar.
val previewCookBlocTimers: CookModeBloc =
    cookBloc(
        CookModeBloc.Model(
            isLoading = false,
            activeRecipe = sampleWithTimers,
            activeSessions =
                persistentListOf(
                    CookModeBloc.Model.Chip(1L, "Weeknight Lasagna", isActive = true),
                    CookModeBloc.Model.Chip(2L, "Garlic Bread", isActive = false),
                ),
            layoutMode = CookModeBloc.LayoutMode.Stacked,
            keepScreenOn = true,
            timers =
                persistentListOf(
                    previewTimer(2, 0) {
                        it.copy(endsAtMillis = PREVIEW_TIMER_NOW_MILLIS + 754_000)
                    },
                    CookTimer(
                        id = "2-0-6",
                        recipeId = 2L,
                        recipeTitle = "Garlic Bread",
                        stepNumber = 1,
                        label = "8 minutes",
                        durationMillis = 480_000,
                        endsAtMillis = PREVIEW_TIMER_NOW_MILLIS + 300_000,
                    ),
                    previewTimer(0, 0) { it.copy(pausedRemainingMillis = 312_000) },
                    previewTimer(3, 0) { it.copy(endsAtMillis = PREVIEW_TIMER_NOW_MILLIS - 1_000) },
                ),
        ),
    )

val previewCookBlocStacked: CookModeBloc =
    cookBloc(
        CookModeBloc.Model(
            isLoading = false,
            activeRecipe = sampleWithMarkdown,
            activeSessions = activeSessionsSample,
            layoutMode = CookModeBloc.LayoutMode.Stacked,
            keepScreenOn = true,
        ),
    )

val previewCookBlocSplit: CookModeBloc =
    cookBloc(previewCookBlocStacked.state.value.copy(layoutMode = CookModeBloc.LayoutMode.Split))

// AI Chat feature flag on for a subscriber: the header surfaces the "Ask AI" button, unlocked.
val previewCookBlocWithAiChat: CookModeBloc =
    cookBloc(previewCookBlocStacked.state.value.copy(showAiChat = true, isSubscribed = true))

// Same, but for a non-subscriber: the button is dimmed and opens the premium upsell.
val previewCookBlocWithLockedAiChat: CookModeBloc =
    cookBloc(previewCookBlocStacked.state.value.copy(showAiChat = true, isSubscribed = false))

// Largest reading text size with bold on: only the ingredient and direction lines grow and bolden;
// the header, section headers and tabs keep their size.
val previewCookBlocLargeBoldText: CookModeBloc =
    cookBloc(
        previewCookBlocStacked.state.value.copy(
            textScale = 1.75f,
            canIncreaseTextSize = false,
            canDecreaseTextSize = true,
            boldText = true,
        ),
    )

val previewCookBlocSplitLargeBoldText: CookModeBloc =
    cookBloc(
        previewCookBlocLargeBoldText.state.value.copy(layoutMode = CookModeBloc.LayoutMode.Split),
    )

// Guided walkthrough on step 3 of 5: the step in big text, the ingredients it mentions (eggs,
// pecorino, black pepper; the eggs already struck out), and Next/Back.
val previewCookBlocSteps: CookModeBloc =
    cookBloc(
        previewCookBlocStacked.state.value.copy(
            layoutMode = CookModeBloc.LayoutMode.Steps,
            currentStep = 2,
            crossedOutIngredients = persistentSetOf(2),
        ),
    )

// Mise en place, ingredient 4 of 6: spaghetti, salt and guanciale gathered, the eggs current with
// the steps that use them, and section headers labelling the list.
val previewCookBlocMiseEnPlace: CookModeBloc =
    cookBloc(
        previewCookBlocStacked.state.value.copy(
            activeRecipe =
                sampleWithMarkdown.copy(
                    ingredients =
                        "For the pasta:\n200g **spaghetti**\nSalt\nFor the sauce:\n" +
                            "100g _guanciale_\n2 large eggs\n50g pecorino romano\n" +
                            "Freshly cracked **black pepper**",
                ),
            layoutMode = CookModeBloc.LayoutMode.Steps,
            isPrepping = true,
            prepIngredient = 5,
        ),
    )

// Step 3 with voice control on: the microphone toggle is filled while listening.
val previewCookBlocStepsVoice: CookModeBloc =
    cookBloc(previewCookBlocSteps.state.value.copy(voiceControl = true))

// Stepped past the last step: the Done screen with rating, note and Finish.
val previewCookBlocStepsDone: CookModeBloc =
    cookBloc(
        previewCookBlocStacked.state.value.copy(
            activeRecipe = sampleWithMarkdown.copy(starRating = 4),
            layoutMode = CookModeBloc.LayoutMode.Steps,
            currentStep = 5,
        ),
    )

val previewCookBlocLoading: CookModeBloc = cookBloc(CookModeBloc.Model(isLoading = true))

val previewCookBlocEmpty: CookModeBloc = cookBloc(CookModeBloc.Model(isLoading = false))

// Recipe with an unusually long title — guards against the header growing past two lines and
// breaking the sticky section header (issue #149).
val previewCookBlocLongTitle: CookModeBloc =
    cookBloc(
        CookModeBloc.Model(
            isLoading = false,
            activeRecipe =
                Recipe.Sample.copy(
                    title =
                        "Grandma's Authentic Sunday Slow-Simmered Pasta Carbonara with " +
                            "Hand-Rolled Spaghetti and Crispy Guanciale",
                ),
            activeSessions = activeSessionsSample,
            layoutMode = CookModeBloc.LayoutMode.Stacked,
            keepScreenOn = true,
        ),
    )

// Recipe whose ingredients are grouped into sub-sections (issue #177): the "For the …:" headers
// render bold and are not crossable.
val previewCookBlocSections: CookModeBloc =
    cookBloc(
        CookModeBloc.Model(
            isLoading = false,
            activeRecipe = Recipe.SampleWithSections,
            activeSessions = activeSessionsSample,
            layoutMode = CookModeBloc.LayoutMode.Stacked,
            keepScreenOn = true,
        ),
    )

@Preview(showBackground = true, heightDp = 1100)
@Composable
internal fun CookModeSectionsPreview() {
    ChefMateTheme { CookModeScreen(bloc = previewCookBlocSections) }
}

@Preview(showBackground = true, heightDp = 1100)
@Composable
internal fun CookModeStackedPreview() {
    ChefMateTheme { CookModeScreen(bloc = previewCookBlocStacked) }
}

@Preview(showBackground = true, heightDp = 1100, widthDp = 800)
@Composable
internal fun CookModeSplitPreview() {
    ChefMateTheme { CookModeScreen(bloc = previewCookBlocSplit) }
}

@Preview(showBackground = true, heightDp = 1100)
@Composable
internal fun CookModeLoadingPreview() {
    ChefMateTheme { CookModeScreen(bloc = previewCookBlocLoading) }
}

@Preview(showBackground = true, heightDp = 1100)
@Composable
internal fun CookModeEmptyPreview() {
    ChefMateTheme { CookModeScreen(bloc = previewCookBlocEmpty) }
}

@Preview(showBackground = true, heightDp = 1100, widthDp = 800)
@Composable
internal fun CookModeSplitDarkPreview() {
    ChefMateTheme(darkTheme = true) { CookModeScreen(bloc = previewCookBlocSplit) }
}

// Mobile landscape: widthDp stays under 600dp so the responsive container picks the
// COMPACT (mobile) shell with the bottom-sheet peek row.
@Preview(showBackground = true, widthDp = 580, heightDp = 360)
@Composable
internal fun CookModeStackedLandscapePreview() {
    ChefMateTheme { CookModeScreen(bloc = previewCookBlocStacked) }
}

@Preview(showBackground = true, widthDp = 580, heightDp = 360)
@Composable
internal fun CookModeStackedLandscapeDarkPreview() {
    ChefMateTheme(darkTheme = true) { CookModeScreen(bloc = previewCookBlocStacked) }
}

// Tablet/large-phone landscape with the split body — mirrors the configuration in issue #155
// where the body layouts must stay clear of horizontal insets without double-padding the
// cutout side. (Screenshot rendering doesn't inject real display-cutout insets, so this
// preview locks in the no-cutout baseline for the split landscape layout.)
@Preview(showBackground = true, widthDp = 1000, heightDp = 460)
@Composable
internal fun CookModeSplitLandscapePreview() {
    ChefMateTheme { CookModeScreen(bloc = previewCookBlocSplit) }
}

@Preview(showBackground = true, widthDp = 1000, heightDp = 460)
@Composable
internal fun CookModeSplitLandscapeDarkPreview() {
    ChefMateTheme(darkTheme = true) { CookModeScreen(bloc = previewCookBlocSplit) }
}

@Preview(showBackground = true, widthDp = 1000, heightDp = 460)
@Composable
internal fun CookModeStackedLandscapeWidePreview() {
    ChefMateTheme { CookModeScreen(bloc = previewCookBlocStacked) }
}

@Preview(showBackground = true, heightDp = 1100)
@Composable
internal fun CookModeLongTitlePreview() {
    ChefMateTheme { CookModeScreen(bloc = previewCookBlocLongTitle) }
}

/**
 * [CookModeScreen] with timers counting from [PREVIEW_TIMER_NOW_MILLIS], so countdowns are stable.
 */
@Composable
fun CookModeTimersPreviewContent(darkTheme: Boolean = false) {
    CompositionLocalProvider(LocalCookTimerClock provides { PREVIEW_TIMER_NOW_MILLIS }) {
        ChefMateTheme(darkTheme = darkTheme) { CookModeScreen(bloc = previewCookBlocTimers) }
    }
}

/** The timers preview in the step-by-step layout, on step 3 (which has a running timer). */
@Composable
fun CookModeTimersStepsPreviewContent(darkTheme: Boolean = false) {
    val bloc = remember {
        cookBloc(
            previewCookBlocTimers.state.value.let { model ->
                model.copy(
                    layoutMode = CookModeBloc.LayoutMode.Steps,
                    directionSteps =
                        model.activeRecipe?.directions.orEmpty().split("\n").toImmutableList(),
                    currentStep = 2,
                )
            },
        )
    }
    CompositionLocalProvider(LocalCookTimerClock provides { PREVIEW_TIMER_NOW_MILLIS }) {
        ChefMateTheme(darkTheme = darkTheme) { CookModeScreen(bloc = bloc) }
    }
}

/** The floating button's timers menu, opened, with the preview timers. */
@Composable
fun CookModeTimersMenuPreviewContent(darkTheme: Boolean = false) {
    ChefMateTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            CookTimersMenuPreviewContent(
                timers = previewCookBlocTimers.state.value.timers,
                now = PREVIEW_TIMER_NOW_MILLIS,
                activeRecipeId = previewCookBlocTimers.state.value.activeRecipe?.id,
            )
        }
    }
}

/** The edit timer dialog's fields, as opened on a timer with 12:34 left. */
@Composable
fun CookModeTimerEditPreviewContent(darkTheme: Boolean = false) {
    ChefMateTheme(darkTheme = darkTheme) {
        Surface(color = MaterialTheme.colorScheme.background) {
            CookTimerEditPreviewContent(
                label = "Step 3 · 25 minutes",
                minutes = "12",
                seconds = "34",
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
internal fun CookModeTimersMenuPreview() {
    CookModeTimersMenuPreviewContent()
}

@Preview(showBackground = true)
@Composable
internal fun CookModeTimerEditPreview() {
    CookModeTimerEditPreviewContent()
}

@Preview(showBackground = true, heightDp = 900)
@Composable
internal fun CookModeTimersPreview() {
    CookModeTimersPreviewContent()
}

@Preview(showBackground = true, widthDp = 1000, heightDp = 700)
@Composable
internal fun CookModeTimersTabletDarkPreview() {
    CookModeTimersPreviewContent(darkTheme = true)
}

@Preview(showBackground = true, heightDp = 1100)
@Composable
internal fun CookModeStepsPreview() {
    ChefMateTheme { CookModeScreen(bloc = previewCookBlocSteps) }
}

@Preview(showBackground = true, heightDp = 1100)
@Composable
internal fun CookModeStepsDonePreview() {
    ChefMateTheme { CookModeScreen(bloc = previewCookBlocStepsDone) }
}

@Preview(showBackground = true, heightDp = 1100)
@Composable
internal fun CookModeMiseEnPlacePreview() {
    ChefMateTheme { CookModeScreen(bloc = previewCookBlocMiseEnPlace) }
}
