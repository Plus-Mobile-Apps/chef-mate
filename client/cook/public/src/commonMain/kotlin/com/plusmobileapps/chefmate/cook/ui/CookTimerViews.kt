@file:OptIn(ExperimentalLayoutApi::class)

package com.plusmobileapps.chefmate.cook.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import chefmate.client.cook.public.generated.resources.Res
import chefmate.client.cook.public.generated.resources.cook_timer_dismiss
import chefmate.client.cook.public.generated.resources.cook_timer_done
import chefmate.client.cook.public.generated.resources.cook_timer_pause
import chefmate.client.cook.public.generated.resources.cook_timer_paused
import chefmate.client.cook.public.generated.resources.cook_timer_resume
import chefmate.client.cook.public.generated.resources.cook_timer_start
import com.plusmobileapps.chefmate.cook.timer.CookTimer
import com.plusmobileapps.chefmate.cook.timer.StepDuration
import com.plusmobileapps.chefmate.cook.timer.StepDurationParser
import com.plusmobileapps.chefmate.cook.timer.formatCountdown
import com.plusmobileapps.chefmate.ui.theme.ChefMateTheme
import kotlin.time.Clock
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

/**
 * Wall-clock source for the timer countdowns, in epoch milliseconds. Previews and screenshot tests
 * provide a fixed clock so a running timer renders deterministically.
 */
val LocalCookTimerClock =
    compositionLocalOf<() -> Long> { { Clock.System.now().toEpochMilliseconds() } }

/** Asks for notification permission where the platform needs it before a timer can alert. */
@Composable internal expect fun rememberTimerNotificationPermissionRequest(): () -> Unit

/** What a step needs to render its timer chips. */
@Immutable
internal class StepTimers(
    val recipeId: Long,
    val timers: List<CookTimer>,
    val onClick: (stepIndex: Int, duration: StepDuration) -> Unit,
)

/**
 * The current time, re-read every second while [ticking] so countdowns advance. Stops when nothing
 * is running so an idle screen doesn't recompose every second.
 */
@Composable
internal fun rememberTimerNow(ticking: Boolean): Long {
    val clock = LocalCookTimerClock.current
    var now by remember(clock) { mutableLongStateOf(clock()) }
    LaunchedEffect(ticking, clock) {
        now = clock()
        while (ticking) {
            // Wake on the next whole second so every countdown flips together.
            delay(1000 - now % 1000)
            now = clock()
        }
    }
    return now
}

internal fun List<CookTimer>.anyRunning(): Boolean = any { !it.isPaused }

/** One chip per duration found in a step: tap to start, then it shows that timer's countdown. */
@Composable
internal fun StepTimerChips(text: String, stepIndex: Int, stepTimers: StepTimers) {
    val durations = remember(text) { StepDurationParser.parse(text) }
    if (durations.isEmpty()) return
    val requestPermission = rememberTimerNotificationPermissionRequest()
    val timersById = stepTimers.timers.associateBy { it.id }
    val stepHasRunning = durations.any {
        timersById[CookTimer.idFor(stepTimers.recipeId, stepIndex, it)]?.isPaused == false
    }
    val now = rememberTimerNow(ticking = stepHasRunning)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(ChefMateTheme.dimens.paddingSmall)) {
        durations.forEach { duration ->
            val timer = timersById[CookTimer.idFor(stepTimers.recipeId, stepIndex, duration)]
            val onClick = {
                if (timer == null) requestPermission()
                stepTimers.onClick(stepIndex, duration)
            }
            if (timer == null) {
                val description = stringResource(Res.string.cook_timer_start, duration.text)
                AssistChip(
                    onClick = onClick,
                    label = { Text(duration.text) },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Timer,
                            contentDescription = null,
                            modifier = Modifier.size(AssistChipDefaults.IconSize),
                        )
                    },
                    modifier =
                        Modifier.testTag(CookModeTestTags.STEP_TIMER).semantics {
                            contentDescription = description
                        },
                )
            } else {
                TimerChip(
                    timer = timer,
                    now = now,
                    onClick = onClick,
                    modifier = Modifier.testTag(CookModeTestTags.STEP_TIMER),
                )
            }
        }
    }
}

@Composable
private fun TimerChip(
    timer: CookTimer,
    now: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val finished = timer.isFinished(now)
    val status =
        when {
            finished -> stringResource(Res.string.cook_timer_done)
            else -> formatCountdown(timer.remainingMillis(now))
        }
    val actionDescription =
        stringResource(
            when {
                finished -> Res.string.cook_timer_dismiss
                timer.isPaused -> Res.string.cook_timer_resume
                else -> Res.string.cook_timer_pause
            },
        )
    val pausedDescription =
        if (timer.isPaused) stringResource(Res.string.cook_timer_paused) else null
    InputChip(
        selected = !timer.isPaused,
        onClick = onClick,
        label = {
            Text(
                text = status,
                maxLines = 1,
                fontWeight = FontWeight.Medium,
                // Tabular digits keep the countdown from jittering as it ticks.
                style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
            )
        },
        leadingIcon = {
            Icon(
                imageVector =
                    when {
                        finished -> Icons.Default.AlarmOn
                        timer.isPaused -> Icons.Default.Pause
                        else -> Icons.Default.Timer
                    },
                contentDescription = null,
                modifier = Modifier.size(InputChipDefaults.IconSize),
            )
        },
        colors =
            if (finished) {
                InputChipDefaults.inputChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer,
                )
            } else {
                InputChipDefaults.inputChipColors()
            },
        modifier =
            modifier.semantics {
                stateDescription =
                    listOfNotNull(pausedDescription, actionDescription).joinToString(", ")
            },
    )
}
