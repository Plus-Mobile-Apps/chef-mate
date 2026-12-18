package com.plusmobileapps.chefmate.cook.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
import chefmate.client.cook.public.generated.resources.cook_mode_step_no_ingredients
import chefmate.client.cook.public.generated.resources.cook_mode_step_progress
import com.plusmobileapps.chefmate.cook.CookModeBloc
import com.plusmobileapps.chefmate.text.asTextData
import com.plusmobileapps.chefmate.ui.components.PlusButton
import com.plusmobileapps.chefmate.ui.components.PlusButtonVariant
import com.plusmobileapps.chefmate.ui.components.PlusTextField
import com.plusmobileapps.chefmate.ui.components.WindowSizeClass
import com.plusmobileapps.chefmate.ui.text.LineMarker
import com.plusmobileapps.chefmate.ui.text.parseListLine
import com.plusmobileapps.chefmate.ui.text.toDisplayAnnotatedString
import com.plusmobileapps.chefmate.ui.theme.ChefMateTheme
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Widest the phone step list grows, so the step text keeps a readable line length. */
internal val StepsMaxWidth = 720.dp

/** Widest the list + ingredient panel grow together on tablets. */
private val StepsWideMaxWidth = 1120.dp

/** How much of the previous step stays in view above the current one after scrolling to it. */
internal val PreviousStepPeek = 48.dp

private val StepBadgeSize = 32.dp

/**
 * The guided walkthrough. It opens on mise en place ([MiseEnPlaceContent]), the ingredients one at
 * a time, then shows every direction step in a vertical list, with the current step highlighted in
 * big text and Next/Back moving the highlight (and scrolling to it). The ingredients the current
 * step mentions sit in a panel beside the list on wider screens, and inside the current step's card
 * on phones. Stepping past the last step shows the Done screen.
 */
@Composable
internal fun StepsLayout(
    bloc: CookModeBloc,
    state: CookModeBloc.Model,
    scale: Double,
    windowSizeClass: WindowSizeClass,
    stepTimers: StepTimers,
    contentPadding: PaddingValues,
) {
    val layoutDir = LocalLayoutDirection.current
    val isWide = windowSizeClass != WindowSizeClass.COMPACT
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
        // Hands-free: "next", "back" and "skip" move the walkthrough, Done screen included.
        if (state.voiceControl && isVoiceControlSupported()) {
            ListenForVoiceCommands(
                onCommand = bloc::onVoiceCommand,
                onAccessLost = { bloc.onVoiceControlChanged(false) },
            )
        }
        if (state.isPrepping) {
            MiseEnPlaceContent(
                bloc = bloc,
                state = state,
                scale = scale,
                isWide = isWide,
                modifier =
                    Modifier.widthIn(max = if (isWide) StepsWideMaxWidth else StepsMaxWidth)
                        .fillMaxWidth()
                        .weight(1f),
            )
        } else if (state.isDone) {
            DoneContent(
                bloc = bloc,
                state = state,
                modifier = Modifier.widthIn(max = StepsMaxWidth).fillMaxWidth().weight(1f),
            )
        } else {
            StepListContent(
                bloc = bloc,
                state = state,
                scale = scale,
                isWide = isWide,
                stepTimers = stepTimers,
                modifier =
                    Modifier.widthIn(max = if (isWide) StepsWideMaxWidth else StepsMaxWidth)
                        .fillMaxWidth()
                        .weight(1f),
            )
        }
    }
}

@Composable
private fun StepListContent(
    bloc: CookModeBloc,
    state: CookModeBloc.Model,
    scale: Double,
    isWide: Boolean,
    stepTimers: StepTimers,
    modifier: Modifier = Modifier,
) {
    val dimens = ChefMateTheme.dimens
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
        if (isWide) {
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(dimens.paddingLarge),
            ) {
                StepList(
                    bloc = bloc,
                    state = state,
                    scale = scale,
                    showIngredientsInline = false,
                    stepTimers = stepTimers,
                    modifier = Modifier.weight(3f).fillMaxHeight(),
                )
                StepIngredientsPanel(
                    bloc = bloc,
                    state = state,
                    scale = scale,
                    // Wraps its content, scrolling only once it outgrows the list's height.
                    modifier = Modifier.weight(2f).padding(vertical = dimens.paddingNormal),
                )
            }
        } else {
            StepList(
                bloc = bloc,
                state = state,
                scale = scale,
                showIngredientsInline = true,
                stepTimers = stepTimers,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
        val isLastStep = state.currentStep == state.stepCount - 1
        StepNavBar(
            bloc = bloc,
            state = state,
            // From the first step, Back reopens mise en place.
            backEnabled = state.currentStep > 0 || state.prepIngredients.isNotEmpty(),
            nextLabel =
                if (isLastStep) Res.string.cook_mode_step_done else Res.string.cook_mode_step_next,
        )
    }
}

/**
 * Back and Next under the walkthrough's list, between the voice control toggle and the timers
 * button.
 */
@Composable
internal fun StepNavBar(
    bloc: CookModeBloc,
    state: CookModeBloc.Model,
    backEnabled: Boolean,
    nextLabel: StringResource,
) {
    val dimens = ChefMateTheme.dimens
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .padding(top = dimens.paddingSmall, bottom = dimens.paddingNormal),
        horizontalArrangement = Arrangement.spacedBy(dimens.paddingSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VoiceControlButton(
            enabled = state.voiceControl,
            onEnabledChange = bloc::onVoiceControlChanged,
        )
        PlusButton(
            text = Res.string.cook_mode_step_back.asTextData(),
            variant = PlusButtonVariant.SECONDARY,
            enabled = backEnabled,
            modifier = Modifier.weight(1f).testTag(CookModeTestTags.STEP_BACK),
            onClick = bloc::onPreviousStepClicked,
        )
        PlusButton(
            text = nextLabel.asTextData(),
            modifier = Modifier.weight(1f).testTag(CookModeTestTags.STEP_NEXT),
            onClick = bloc::onNextStepClicked,
        )
        // The timers share this bar rather than floating over the list.
        CookTimersButton(
            timers = state.timers,
            activeRecipeId = state.activeRecipe?.id,
            onToggle = bloc::onTimerClicked,
            onDismiss = bloc::onTimerDismissed,
            onEdit = bloc::onTimerEdited,
            inline = true,
        )
    }
}

/**
 * Every step, top to bottom. Whenever the current step changes (Next, Back, or a tap on another
 * step) the list scrolls it into view, keeping a sliver of the previous step above it for context.
 */
@Composable
private fun StepList(
    bloc: CookModeBloc,
    state: CookModeBloc.Model,
    scale: Double,
    showIngredientsInline: Boolean,
    stepTimers: StepTimers,
    modifier: Modifier = Modifier,
) {
    val dimens = ChefMateTheme.dimens
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = state.currentStep)
    val peekPx = with(LocalDensity.current) { PreviousStepPeek.roundToPx() }
    var hasScrolledOnce by remember { mutableStateOf(false) }
    LaunchedEffect(state.activeRecipe?.id, state.currentStep) {
        val offset = if (state.currentStep == 0) 0 else -peekPx
        if (hasScrolledOnce) {
            listState.animateScrollToItem(state.currentStep, offset)
        } else {
            listState.scrollToItem(state.currentStep, offset)
            hasScrolledOnce = true
        }
    }
    LazyColumn(
        state = listState,
        modifier = modifier.testTag(CookModeTestTags.STEP_LIST),
        contentPadding = PaddingValues(vertical = dimens.paddingNormal),
        verticalArrangement = Arrangement.spacedBy(dimens.paddingSmall),
    ) {
        itemsIndexed(state.directionSteps) { index, step ->
            val isCurrent = index == state.currentStep
            StepItem(
                index = index,
                step = step,
                isCurrent = isCurrent,
                isPast = index < state.currentStep,
                onClick = { bloc.onStepClicked(index) },
            ) {
                // Durations in the step ("bake 25 minutes") become tap-to-start timers.
                StepTimerChips(text = step, stepIndex = index, stepTimers = stepTimers)
                if (
                    isCurrent && showIngredientsInline && state.currentStepIngredients.isNotEmpty()
                ) {
                    StepIngredients(
                        bloc = bloc,
                        state = state,
                        scale = scale,
                        modifier = Modifier.padding(top = dimens.paddingNormal),
                    )
                }
            }
        }
    }
}

/**
 * One step in the list: a numbered badge (a check once cooked) and the step text. The current step
 * gets a tinted card and big text; the others stay small and dimmed, and tapping one jumps to it.
 */
@Composable
private fun StepItem(
    index: Int,
    step: String,
    isCurrent: Boolean,
    isPast: Boolean,
    onClick: () -> Unit,
    extraContent: @Composable () -> Unit,
) {
    val dimens = ChefMateTheme.dimens
    val colors = MaterialTheme.colorScheme
    val stepText =
        remember(step) {
            // The badge already numbers the step, so drop the author's own marker.
            parseListLine(step).copy(marker = LineMarker.None).toDisplayAnnotatedString()
        }
    val containerColor by
        animateColorAsState(if (isCurrent) colors.primaryContainer else Color.Transparent)
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .background(containerColor)
                // No clickable at all on the current step: even a disabled one merges its
                // children's
                // semantics, which would swallow the inline ingredient rows (each its own toggle).
                .then(
                    if (isCurrent) Modifier
                    else Modifier.clickable(role = Role.Button, onClick = onClick),
                )
                .padding(dimens.paddingNormal)
                .animateContentSize(),
        horizontalArrangement = Arrangement.spacedBy(dimens.paddingNormal),
    ) {
        StepBadge(number = index + 1, isCurrent = isCurrent, isPast = isPast)
        Column(modifier = Modifier.weight(1f)) {
            if (isCurrent) {
                Text(
                    text = stepText,
                    style =
                        cookLineTextStyle(
                            MaterialTheme.typography.headlineSmall.copy(lineHeight = 36.sp),
                        ),
                    color = colors.onPrimaryContainer,
                    modifier = Modifier.testTag(CookModeTestTags.STEP_TEXT),
                )
            } else {
                Text(
                    text = stepText,
                    style = cookLineTextStyle(),
                    color =
                        if (isPast) colors.onSurfaceVariant.copy(alpha = 0.6f)
                        else colors.onSurfaceVariant,
                )
            }
            extraContent()
        }
    }
}

@Composable
internal fun StepBadge(number: Int, isCurrent: Boolean, isPast: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            Modifier.size(StepBadgeSize)
                .clip(CircleShape)
                .background(
                    when {
                        isCurrent -> colors.primary
                        else -> colors.surfaceContainerHighest
                    },
                ),
        contentAlignment = Alignment.Center,
    ) {
        if (isPast) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(18.dp),
            )
        } else {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (isCurrent) colors.onPrimary else colors.onSurfaceVariant,
            )
        }
    }
}

/**
 * Tablet/landscape: the current step's ingredients in a panel beside the list, so they stay put
 * while the list scrolls.
 */
@Composable
private fun StepIngredientsPanel(
    bloc: CookModeBloc,
    state: CookModeBloc.Model,
    scale: Double,
    modifier: Modifier = Modifier,
) {
    val dimens = ChefMateTheme.dimens
    Card(
        modifier = modifier,
        colors =
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(
            modifier =
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(dimens.paddingNormal),
        ) {
            if (state.currentStepIngredients.isEmpty()) {
                Text(
                    text = stringResource(Res.string.cook_mode_step_ingredients),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(Res.string.cook_mode_step_no_ingredients),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = dimens.paddingSmall),
                )
            } else {
                StepIngredients(bloc = bloc, state = state, scale = scale)
            }
        }
    }
}

/** The ingredients the current step mentions; tapping one strikes it out, as in the full list. */
@Composable
private fun StepIngredients(
    bloc: CookModeBloc,
    state: CookModeBloc.Model,
    scale: Double,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().testTag(CookModeTestTags.STEP_INGREDIENTS),
        verticalArrangement = Arrangement.spacedBy(ChefMateTheme.dimens.paddingExtraSmall),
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
