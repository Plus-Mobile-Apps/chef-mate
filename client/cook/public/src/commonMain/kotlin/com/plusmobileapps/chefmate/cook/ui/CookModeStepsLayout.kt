package com.plusmobileapps.chefmate.cook.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import chefmate.client.cook.public.generated.resources.Res
import chefmate.client.cook.public.generated.resources.cook_mode_done_finish
import chefmate.client.cook.public.generated.resources.cook_mode_done_message
import chefmate.client.cook.public.generated.resources.cook_mode_done_note_label
import chefmate.client.cook.public.generated.resources.cook_mode_done_note_placeholder
import chefmate.client.cook.public.generated.resources.cook_mode_done_note_save
import chefmate.client.cook.public.generated.resources.cook_mode_done_note_saved
import chefmate.client.cook.public.generated.resources.cook_mode_done_star
import chefmate.client.cook.public.generated.resources.cook_mode_done_title
import chefmate.client.cook.public.generated.resources.cook_mode_step_back
import chefmate.client.cook.public.generated.resources.cook_mode_step_done
import chefmate.client.cook.public.generated.resources.cook_mode_step_ingredients
import chefmate.client.cook.public.generated.resources.cook_mode_step_next
import chefmate.client.cook.public.generated.resources.cook_mode_step_progress
import com.plusmobileapps.chefmate.cook.CookModeBloc
import com.plusmobileapps.chefmate.text.asTextData
import com.plusmobileapps.chefmate.ui.components.PlusButton
import com.plusmobileapps.chefmate.ui.components.PlusButtonVariant
import com.plusmobileapps.chefmate.ui.components.PlusTextField
import com.plusmobileapps.chefmate.ui.text.LineMarker
import com.plusmobileapps.chefmate.ui.text.parseListLine
import com.plusmobileapps.chefmate.ui.text.toDisplayAnnotatedString
import com.plusmobileapps.chefmate.ui.theme.ChefMateTheme
import org.jetbrains.compose.resources.stringResource

/** Widest the step card grows on tablets, so the big step text keeps a readable line length. */
private val StepsMaxWidth = 720.dp

/**
 * The guided walkthrough: one direction step at a time in big text, the ingredients that step
 * mentions, Next/Back, and a progress bar. Stepping past the last step shows the Done screen.
 */
@Composable
internal fun StepsLayout(
    bloc: CookModeBloc,
    state: CookModeBloc.Model,
    scale: Double,
    stepTimers: StepTimers,
    contentPadding: PaddingValues,
) {
    val layoutDir = LocalLayoutDirection.current
    Column(
        modifier =
            Modifier.fillMaxSize()
                .padding(
                    start = contentPadding.calculateStartPadding(layoutDir),
                    end = contentPadding.calculateEndPadding(layoutDir),
                    top = contentPadding.calculateTopPadding(),
                    bottom = contentPadding.calculateBottomPadding(),
                ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val modifier = Modifier.widthIn(max = StepsMaxWidth).fillMaxWidth().weight(1f)
        if (state.isDone) {
            DoneContent(bloc = bloc, state = state, modifier = modifier)
        } else {
            StepContent(
                bloc = bloc,
                state = state,
                scale = scale,
                stepTimers = stepTimers,
                modifier = modifier,
            )
        }
    }
}

@Composable
private fun StepContent(
    bloc: CookModeBloc,
    state: CookModeBloc.Model,
    scale: Double,
    stepTimers: StepTimers,
    modifier: Modifier = Modifier,
) {
    val dimens = ChefMateTheme.dimens
    val step = state.directionSteps[state.currentStep]
    val stepText =
        remember(step) {
            // The progress label already numbers the step, so drop the author's own marker.
            parseListLine(step).copy(marker = LineMarker.None).toDisplayAnnotatedString()
        }
    Column(modifier = modifier.padding(horizontal = dimens.paddingNormal)) {
        Text(
            text =
                stringResource(
                    Res.string.cook_mode_step_progress,
                    state.currentStep + 1,
                    state.stepCount,
                ),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier =
                Modifier.padding(top = dimens.paddingNormal, bottom = dimens.paddingSmall)
                    .testTag(CookModeTestTags.STEP_PROGRESS),
        )
        LinearProgressIndicator(
            progress = { (state.currentStep + 1).toFloat() / state.stepCount },
            modifier = Modifier.fillMaxWidth(),
        )
        Column(
            modifier =
                Modifier.weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = dimens.paddingLarge),
            verticalArrangement = Arrangement.spacedBy(dimens.paddingLarge),
        ) {
            Text(
                text = stepText,
                style =
                    cookLineTextStyle(
                        MaterialTheme.typography.headlineSmall.copy(lineHeight = 36.sp),
                    ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag(CookModeTestTags.STEP_TEXT),
            )
            // Durations in the step ("bake 25 minutes") become tap-to-start timers.
            StepTimerChips(text = step, stepIndex = state.currentStep, stepTimers = stepTimers)
            if (state.currentStepIngredients.isNotEmpty()) {
                StepIngredientsCard(state = state, scale = scale, bloc = bloc)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = dimens.paddingNormal),
            horizontalArrangement = Arrangement.spacedBy(dimens.paddingNormal),
        ) {
            PlusButton(
                text = Res.string.cook_mode_step_back.asTextData(),
                variant = PlusButtonVariant.SECONDARY,
                enabled = state.currentStep > 0,
                modifier = Modifier.weight(1f).testTag(CookModeTestTags.STEP_BACK),
                onClick = bloc::onPreviousStepClicked,
            )
            val isLastStep = state.currentStep == state.stepCount - 1
            PlusButton(
                text =
                    (if (isLastStep) Res.string.cook_mode_step_done
                        else Res.string.cook_mode_step_next)
                        .asTextData(),
                modifier = Modifier.weight(1f).testTag(CookModeTestTags.STEP_NEXT),
                onClick = bloc::onNextStepClicked,
            )
        }
    }
}

/** The ingredients the current step mentions; tapping one strikes it out, as in the full list. */
@Composable
private fun StepIngredientsCard(state: CookModeBloc.Model, scale: Double, bloc: CookModeBloc) {
    val dimens = ChefMateTheme.dimens
    Card(
        modifier = Modifier.fillMaxWidth().testTag(CookModeTestTags.STEP_INGREDIENTS),
        colors =
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier = Modifier.padding(dimens.paddingNormal),
            verticalArrangement = Arrangement.spacedBy(dimens.paddingExtraSmall),
        ) {
            Text(
                text = stringResource(Res.string.cook_mode_step_ingredients),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            state.currentStepIngredients.forEach { index ->
                IngredientRow(
                    text = state.ingredientLines[index],
                    scale = scale,
                    crossedOut = index in state.crossedOutIngredients,
                    onClick = { bloc.onIngredientToggled(index) },
                    textStyle = cookLineTextStyle(MaterialTheme.typography.titleMedium),
                )
            }
        }
    }
}

/** End of the walkthrough: finish the recipe, rate it, or add a note to it. */
@Composable
private fun DoneContent(
    bloc: CookModeBloc,
    state: CookModeBloc.Model,
    modifier: Modifier = Modifier,
) {
    val dimens = ChefMateTheme.dimens
    val recipe = state.activeRecipe ?: return
    var note by remember(recipe.id) { mutableStateOf("") }
    Column(
        modifier =
            modifier
                .verticalScroll(rememberScrollState())
                .padding(dimens.paddingLarge)
                .testTag(CookModeTestTags.DONE),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(dimens.paddingNormal),
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(72.dp),
        )
        Text(
            text = stringResource(Res.string.cook_mode_done_title),
            style = MaterialTheme.typography.headlineLarge,
        )
        Text(
            text = stringResource(Res.string.cook_mode_done_message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        StarRatingRow(rating = recipe.starRating ?: 0, onRatingChanged = bloc::onRatingChanged)
        if (state.isNoteSaved) {
            Text(
                text = stringResource(Res.string.cook_mode_done_note_saved),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        } else {
            PlusTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(Res.string.cook_mode_done_note_label)) },
                placeholder = {
                    Text(stringResource(Res.string.cook_mode_done_note_placeholder))
                },
                minLines = 3,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().testTag(CookModeTestTags.DONE_NOTE),
            )
            PlusButton(
                text = Res.string.cook_mode_done_note_save.asTextData(),
                variant = PlusButtonVariant.SECONDARY,
                enabled = note.isNotBlank(),
                modifier = Modifier.fillMaxWidth().testTag(CookModeTestTags.DONE_SAVE_NOTE),
                onClick = { bloc.onNoteSaved(note) },
            )
        }
        PlusButton(
            text = Res.string.cook_mode_done_finish.asTextData(),
            modifier = Modifier.fillMaxWidth().testTag(CookModeTestTags.DONE_FINISH),
            onClick = bloc::onFinishRecipeClicked,
        )
        if (state.stepCount > 0) {
            TextButton(onClick = bloc::onPreviousStepClicked) {
                Text(stringResource(Res.string.cook_mode_step_back))
            }
        }
    }
}

@Composable
private fun StarRatingRow(rating: Int, onRatingChanged: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(ChefMateTheme.dimens.paddingSmall)) {
        for (stars in 1..5) {
            val filled = stars <= rating
            val description = stringResource(Res.string.cook_mode_done_star, stars)
            Icon(
                imageVector = if (filled) Icons.Filled.Star else Icons.Outlined.StarOutline,
                contentDescription = null,
                tint =
                    if (filled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier =
                    Modifier.size(48.dp)
                        .clickable(role = Role.Button) { onRatingChanged(stars) }
                        .semantics { contentDescription = description },
            )
        }
    }
}
