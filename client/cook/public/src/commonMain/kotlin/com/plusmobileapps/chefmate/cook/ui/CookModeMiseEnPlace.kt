package com.plusmobileapps.chefmate.cook.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import chefmate.client.cook.public.generated.resources.Res
import chefmate.client.cook.public.generated.resources.cook_mode_prep_not_used
import chefmate.client.cook.public.generated.resources.cook_mode_prep_progress
import chefmate.client.cook.public.generated.resources.cook_mode_prep_skip
import chefmate.client.cook.public.generated.resources.cook_mode_prep_start
import chefmate.client.cook.public.generated.resources.cook_mode_prep_used_in
import chefmate.client.cook.public.generated.resources.cook_mode_prep_used_in_step
import chefmate.client.cook.public.generated.resources.cook_mode_step_next
import com.plusmobileapps.chefmate.cook.CookModeBloc
import com.plusmobileapps.chefmate.recipe.data.IngredientScaler
import com.plusmobileapps.chefmate.ui.text.LineMarker
import com.plusmobileapps.chefmate.ui.text.parseListLine
import com.plusmobileapps.chefmate.ui.text.toDisplayAnnotatedString
import com.plusmobileapps.chefmate.ui.theme.ChefMateTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Mise en place, the first part of the guided walkthrough: every ingredient in a list, the one
 * being gathered highlighted in big text (scaled to the chosen amount), with the steps that use it
 * beside the list on wider screens and under the ingredient on phones. Next/Back move through the
 * ingredients and Next on the last one starts the first step. Section headers ("For the sauce:")
 * label the list but aren't stops.
 */
@Composable
internal fun MiseEnPlaceContent(
    bloc: CookModeBloc,
    state: CookModeBloc.Model,
    scale: Double,
    isWide: Boolean,
    modifier: Modifier = Modifier,
) {
    val dimens = ChefMateTheme.dimens
    val position = state.prepPosition
    val count = state.prepIngredients.size
    Column(modifier = modifier.padding(horizontal = dimens.paddingNormal)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = dimens.paddingExtraSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(Res.string.cook_mode_prep_progress, position + 1, count),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f).testTag(CookModeTestTags.PREP_PROGRESS),
            )
            TextButton(
                onClick = bloc::onSkipPrepClicked,
                modifier = Modifier.testTag(CookModeTestTags.PREP_SKIP),
            ) {
                Text(stringResource(Res.string.cook_mode_prep_skip))
            }
        }
        LinearProgressIndicator(
            progress = { (position + 1).toFloat() / count },
            modifier = Modifier.fillMaxWidth(),
        )
        if (isWide) {
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(dimens.paddingLarge),
            ) {
                PrepList(
                    bloc = bloc,
                    state = state,
                    scale = scale,
                    showUsedInInline = false,
                    modifier = Modifier.weight(3f).fillMaxHeight(),
                )
                Card(
                    // Wraps its content, scrolling only once it outgrows the list's height.
                    modifier = Modifier.weight(2f).padding(vertical = dimens.paddingNormal),
                    colors =
                        CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        ),
                ) {
                    PrepUsedIn(
                        state = state,
                        modifier =
                            Modifier.verticalScroll(rememberScrollState())
                                .padding(dimens.paddingNormal),
                    )
                }
            }
        } else {
            PrepList(
                bloc = bloc,
                state = state,
                scale = scale,
                showUsedInInline = true,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
        StepNavBar(
            bloc = bloc,
            state = state,
            backEnabled = position > 0,
            nextLabel =
                if (position >= count - 1) Res.string.cook_mode_prep_start
                else Res.string.cook_mode_step_next,
        )
    }
}

/**
 * Every ingredient line, top to bottom. Whenever the current ingredient changes the list scrolls it
 * into view, keeping a sliver of the one above for context.
 */
@Composable
private fun PrepList(
    bloc: CookModeBloc,
    state: CookModeBloc.Model,
    scale: Double,
    showUsedInInline: Boolean,
    modifier: Modifier = Modifier,
) {
    val dimens = ChefMateTheme.dimens
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = state.prepIngredient)
    val peekPx = with(LocalDensity.current) { PreviousStepPeek.roundToPx() }
    var hasScrolledOnce by remember { mutableStateOf(false) }
    LaunchedEffect(state.activeRecipe?.id, state.prepIngredient) {
        val offset = if (state.prepPosition == 0) 0 else -peekPx
        // The first ingredient follows any header above it, so start from the very top.
        val target = if (state.prepPosition == 0) 0 else state.prepIngredient
        if (hasScrolledOnce) {
            listState.animateScrollToItem(target, offset)
        } else {
            listState.scrollToItem(target, offset)
            hasScrolledOnce = true
        }
    }
    LazyColumn(
        state = listState,
        modifier = modifier.testTag(CookModeTestTags.PREP_LIST),
        contentPadding = PaddingValues(vertical = dimens.paddingNormal),
        verticalArrangement = Arrangement.spacedBy(dimens.paddingSmall),
    ) {
        itemsIndexed(state.ingredientLines) { index, line ->
            val position = state.prepIngredients.indexOf(index)
            if (position < 0) {
                // A section header: labels the ingredients under it, never a stop.
                Text(
                    text = line,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    modifier =
                        Modifier.padding(
                            start = dimens.paddingNormal,
                            top = dimens.paddingSmall,
                        ),
                )
            } else {
                val isCurrent = index == state.prepIngredient
                PrepItem(
                    number = position + 1,
                    text = line,
                    scale = scale,
                    isCurrent = isCurrent,
                    isPast = position < state.prepPosition,
                    onClick = { bloc.onPrepIngredientClicked(index) },
                ) {
                    if (isCurrent && showUsedInInline) {
                        PrepUsedIn(
                            state = state,
                            modifier = Modifier.padding(top = dimens.paddingNormal),
                        )
                    }
                }
            }
        }
    }
}

/**
 * One ingredient in the list: a numbered badge (a check once gathered) and the scaled ingredient.
 * The current one gets a tinted card and big text; the others stay small, and tapping one jumps to
 * it.
 */
@Composable
private fun PrepItem(
    number: Int,
    text: String,
    scale: Double,
    isCurrent: Boolean,
    isPast: Boolean,
    onClick: () -> Unit,
    extraContent: @Composable () -> Unit,
) {
    val dimens = ChefMateTheme.dimens
    val colors = MaterialTheme.colorScheme
    val rendered =
        remember(text, scale) {
            // The badge numbers the ingredient, so drop the author's own bullet.
            val parsed = parseListLine(text)
            parsed
                .copy(
                    content = IngredientScaler.scale(parsed.content, scale),
                    marker = LineMarker.None,
                )
                .toDisplayAnnotatedString()
        }
    val containerColor by
        animateColorAsState(if (isCurrent) colors.primaryContainer else Color.Transparent)
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .background(containerColor)
                .then(
                    if (isCurrent) Modifier
                    else Modifier.clickable(role = Role.Button, onClick = onClick),
                )
                .padding(dimens.paddingNormal)
                .animateContentSize(),
        horizontalArrangement = Arrangement.spacedBy(dimens.paddingNormal),
    ) {
        StepBadge(number = number, isCurrent = isCurrent, isPast = isPast)
        Column(modifier = Modifier.weight(1f)) {
            if (isCurrent) {
                Text(
                    text = rendered,
                    style =
                        cookLineTextStyle(
                            MaterialTheme.typography.headlineSmall.copy(lineHeight = 36.sp),
                        ),
                    color = colors.onPrimaryContainer,
                    modifier = Modifier.testTag(CookModeTestTags.PREP_INGREDIENT),
                )
            } else {
                Text(
                    text = rendered,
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

/** The steps that use the current ingredient, so the cook knows how to prep it. */
@Composable
private fun PrepUsedIn(state: CookModeBloc.Model, modifier: Modifier = Modifier) {
    val dimens = ChefMateTheme.dimens
    Column(
        modifier = modifier.fillMaxWidth().testTag(CookModeTestTags.PREP_USED_IN),
        verticalArrangement = Arrangement.spacedBy(dimens.paddingSmall),
    ) {
        Text(
            text = stringResource(Res.string.cook_mode_prep_used_in),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        if (state.prepIngredientSteps.isEmpty()) {
            Text(
                text = stringResource(Res.string.cook_mode_prep_not_used),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        state.prepIngredientSteps.forEach { stepIndex ->
            val step = state.directionSteps.getOrNull(stepIndex) ?: return@forEach
            val stepText =
                remember(step) {
                    parseListLine(step).copy(marker = LineMarker.None).toDisplayAnnotatedString()
                }
            Column {
                Text(
                    text = stringResource(Res.string.cook_mode_prep_used_in_step, stepIndex + 1),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stepText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
