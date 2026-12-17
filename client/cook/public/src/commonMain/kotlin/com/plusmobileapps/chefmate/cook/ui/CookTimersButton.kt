package com.plusmobileapps.chefmate.cook.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import chefmate.client.cook.public.generated.resources.Res
import chefmate.client.cook.public.generated.resources.cook_timer_dismiss
import chefmate.client.cook.public.generated.resources.cook_timer_done
import chefmate.client.cook.public.generated.resources.cook_timer_edit
import chefmate.client.cook.public.generated.resources.cook_timer_edit_cancel
import chefmate.client.cook.public.generated.resources.cook_timer_edit_minutes
import chefmate.client.cook.public.generated.resources.cook_timer_edit_save
import chefmate.client.cook.public.generated.resources.cook_timer_edit_seconds
import chefmate.client.cook.public.generated.resources.cook_timer_edit_title
import chefmate.client.cook.public.generated.resources.cook_timer_less_minute
import chefmate.client.cook.public.generated.resources.cook_timer_less_seconds
import chefmate.client.cook.public.generated.resources.cook_timer_more_minute
import chefmate.client.cook.public.generated.resources.cook_timer_more_seconds
import chefmate.client.cook.public.generated.resources.cook_timer_pause
import chefmate.client.cook.public.generated.resources.cook_timer_paused
import chefmate.client.cook.public.generated.resources.cook_timer_resume
import chefmate.client.cook.public.generated.resources.cook_timer_step
import chefmate.client.cook.public.generated.resources.cook_timers
import chefmate.client.cook.public.generated.resources.cook_timers_more
import com.plusmobileapps.chefmate.cook.timer.CookTimer
import com.plusmobileapps.chefmate.cook.timer.formatCountdown
import com.plusmobileapps.chefmate.ui.components.PlusStepperTextField
import com.plusmobileapps.chefmate.ui.theme.ChefMateTheme
import org.jetbrains.compose.resources.stringResource

/**
 * Floating button for the bottom-right corner that shows the timer ending soonest and opens a menu
 * of every timer, where each can be paused or resumed, given a new time, or dismissed. Hidden while
 * there are no timers.
 */
@Composable
internal fun CookTimersButton(
    timers: List<CookTimer>,
    activeRecipeId: Long?,
    onToggle: (String) -> Unit,
    onDismiss: (String) -> Unit,
    onEdit: (id: String, remainingMillis: Long) -> Unit,
    modifier: Modifier = Modifier,
    inline: Boolean = false,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    // Close the menu once the last timer is dismissed, so it doesn't reopen with the next one.
    val noTimers = timers.isEmpty()
    LaunchedEffect(noTimers) { if (noTimers) expanded = false }

    AnimatedVisibility(
        visible = timers.isNotEmpty(),
        // Inline, it slides open beside the step buttons; floating, it pops in from its corner.
        enter = if (inline) expandHorizontally() + fadeIn() else scaleIn(),
        exit = if (inline) shrinkHorizontally() + fadeOut() else scaleOut(),
        modifier = modifier,
    ) {
        val now = rememberTimerNow(ticking = timers.anyRunning())
        val ordered = timers.sortedWith(mostUrgentFirst(now))
        val next = ordered.firstOrNull() ?: return@AnimatedVisibility
        val anyFinished = timers.any { it.isFinished(now) }
        Box {
            TimersFab(
                next = next,
                count = timers.size,
                now = now,
                anyFinished = anyFinished,
                inline = inline,
                onClick = { expanded = true },
            )
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier =
                    Modifier.widthIn(min = TimersMenuMinWidth)
                        .testTag(CookModeTestTags.TIMERS_MENU),
            ) {
                TimersMenuContent(
                    timers = ordered,
                    now = now,
                    activeRecipeId = activeRecipeId,
                    onToggle = onToggle,
                    onEdit = { id ->
                        expanded = false
                        editingId = id
                    },
                    onDismiss = onDismiss,
                )
            }
        }
    }

    val editing = timers.firstOrNull { it.id == editingId }
    if (editing != null) {
        TimerEditDialog(
            timer = editing,
            label = timerLabel(editing, activeRecipeId),
            onSave = { millis ->
                onEdit(editing.id, millis)
                editingId = null
            },
            onDismiss = { editingId = null },
        )
    }
    // The timer went away (dismissed elsewhere, e.g. from its notification) while editing.
    val editingGone = editingId != null && editing == null
    LaunchedEffect(editingGone) { if (editingGone) editingId = null }
}

/** The timers menu's rows. A plain column, so previews can show it outside its popup. */
@Composable
internal fun TimersMenuContent(
    timers: List<CookTimer>,
    now: Long,
    activeRecipeId: Long?,
    onToggle: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDismiss: (String) -> Unit,
) {
    Column {
        Text(
            text = stringResource(Res.string.cook_timers),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier =
                Modifier.padding(
                    horizontal = ChefMateTheme.dimens.paddingNormal,
                    vertical = ChefMateTheme.dimens.paddingSmall,
                ),
        )
        timers.forEachIndexed { index, timer ->
            if (index > 0) HorizontalDivider()
            TimerMenuRow(
                timer = timer,
                now = now,
                label = timerLabel(timer, activeRecipeId),
                onToggle = { onToggle(timer.id) },
                onEdit = { onEdit(timer.id) },
                onDismiss = { onDismiss(timer.id) },
            )
        }
    }
}

/**
 * The step it came from for the recipe on screen; otherwise the recipe, since timers keep running
 * across recipes.
 */
@Composable
private fun timerLabel(timer: CookTimer, activeRecipeId: Long?): String =
    if (timer.recipeId == activeRecipeId) {
        stringResource(Res.string.cook_timer_step, timer.stepNumber.toString())
    } else {
        timer.recipeTitle
    }

@Composable
private fun TimersFab(
    next: CookTimer,
    count: Int,
    now: Long,
    anyFinished: Boolean,
    inline: Boolean,
    onClick: () -> Unit,
) {
    val status =
        if (next.isFinished(now)) {
            stringResource(Res.string.cook_timer_done)
        } else {
            formatCountdown(next.remainingMillis(now))
        }
    val description = stringResource(Res.string.cook_timers)
    val containerColor =
        if (anyFinished) MaterialTheme.colorScheme.errorContainer
        else MaterialTheme.colorScheme.tertiaryContainer
    val contentColor =
        if (anyFinished) MaterialTheme.colorScheme.onErrorContainer
        else MaterialTheme.colorScheme.onTertiaryContainer
    val modifier =
        Modifier.testTag(CookModeTestTags.TIMERS_BUTTON).semantics {
            contentDescription = description
        }
    val content: @Composable RowScope.() -> Unit = {
        // Inline it matches the Back and Next buttons' height, so it takes their icon and text
        // size.
        val iconSize = if (inline) ButtonDefaults.IconSize else 24.dp
        val textStyle =
            if (inline) MaterialTheme.typography.labelLarge
            else MaterialTheme.typography.titleMedium
        Icon(
            imageVector = timerIcon(next, now),
            contentDescription = null,
            modifier = Modifier.size(iconSize),
        )
        Spacer(Modifier.width(ChefMateTheme.dimens.paddingSmall))
        Text(
            text = status,
            fontWeight = FontWeight.SemiBold,
            // Tabular digits keep the countdown from jittering as it ticks.
            style = textStyle.copy(fontFeatureSettings = "tnum"),
        )
        if (count > 1) {
            Spacer(Modifier.width(ChefMateTheme.dimens.paddingSmall))
            Text(
                text = stringResource(Res.string.cook_timers_more, count - 1),
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Icon(
            imageVector = Icons.Default.ArrowDropDown,
            contentDescription = null,
            modifier = Modifier.size(iconSize),
        )
    }
    if (inline) {
        // Sized like the Back and Next buttons it sits beside.
        Button(
            onClick = onClick,
            colors =
                ButtonDefaults.buttonColors(
                    containerColor = containerColor,
                    contentColor = contentColor,
                ),
            contentPadding = PaddingValues(start = 16.dp, end = 8.dp),
            modifier = modifier,
            content = content,
        )
    } else {
        ExtendedFloatingActionButton(
            onClick = onClick,
            shape = ChefMateTheme.shapes.extraLarge,
            containerColor = containerColor,
            contentColor = contentColor,
            modifier = modifier,
            content = content,
        )
    }
}

/** Done timers first, then running ones by time left, then paused ones. */
internal fun mostUrgentFirst(now: Long): Comparator<CookTimer> =
    compareBy<CookTimer>({ !it.isFinished(now) }, { it.isPaused }, { it.remainingMillis(now) })

private fun timerIcon(timer: CookTimer, now: Long): ImageVector =
    when {
        timer.isFinished(now) -> Icons.Default.AlarmOn
        timer.isPaused -> Icons.Default.Pause
        else -> Icons.Default.Timer
    }

/** One timer in the menu: tap the row to pause or resume, or use its edit and dismiss buttons. */
@Composable
private fun TimerMenuRow(
    timer: CookTimer,
    now: Long,
    label: String,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val finished = timer.isFinished(now)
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
    Row(
        modifier =
            Modifier.clickable(onClick = onToggle)
                .testTag(CookModeTestTags.RUNNING_TIMER)
                .semantics {
                    stateDescription =
                        listOfNotNull(pausedDescription, actionDescription).joinToString(", ")
                }
                .padding(start = ChefMateTheme.dimens.paddingNormal),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector =
                when {
                    finished -> Icons.Default.AlarmOn
                    timer.isPaused -> Icons.Default.PlayArrow
                    else -> Icons.Default.Pause
                },
            contentDescription = null,
            tint =
                if (finished) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(
            modifier =
                Modifier.weight(1f)
                    .padding(
                        horizontal = ChefMateTheme.dimens.paddingNormal,
                        vertical = ChefMateTheme.dimens.paddingSmall,
                    ),
        ) {
            Text(
                text =
                    if (finished) stringResource(Res.string.cook_timer_done)
                    else formatCountdown(timer.remainingMillis(now)),
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.SemiBold,
                color =
                    if (finished) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "$label · ${timer.label}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(
            onClick = onEdit,
            modifier = Modifier.testTag(CookModeTestTags.RUNNING_TIMER_EDIT),
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = stringResource(Res.string.cook_timer_edit),
            )
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag(CookModeTestTags.RUNNING_TIMER_DISMISS),
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(Res.string.cook_timer_dismiss),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Sets a timer's time left in minutes and seconds, starting from what's left now. The fields can be
 * typed into or stepped (a minute, or 15 seconds, at a time).
 */
@Composable
internal fun TimerEditDialog(
    timer: CookTimer,
    label: String,
    onSave: (remainingMillis: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val clock = LocalCookTimerClock.current
    // Seed from the time left when the dialog opens; a finished timer starts from its full length.
    val initialSeconds =
        remember(timer.id) {
            val now = clock()
            val millis =
                if (timer.isFinished(now)) timer.durationMillis else timer.remainingMillis(now)
            ((millis + 999) / 1000).coerceAtLeast(1)
        }
    var minutes by rememberSaveable(timer.id) { mutableStateOf((initialSeconds / 60).toString()) }
    var seconds by rememberSaveable(timer.id) { mutableStateOf((initialSeconds % 60).toString()) }
    val totalSeconds = (minutes.toLongOrNull() ?: 0) * 60 + (seconds.toLongOrNull() ?: 0)

    fun setTotal(total: Long) {
        val clamped = total.coerceIn(0, MaxTimerSeconds)
        minutes = (clamped / 60).toString()
        seconds = (clamped % 60).toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(CookModeTestTags.TIMER_EDIT_DIALOG),
        title = { Text(stringResource(Res.string.cook_timer_edit_title)) },
        text = {
            TimerEditFields(
                label = "$label · ${timer.label}",
                minutes = minutes,
                seconds = seconds,
                onMinutesChange = { minutes = it.filter(Char::isDigit).take(3) },
                onSecondsChange = { seconds = it.filter(Char::isDigit).take(2) },
                onStepMinutes = { setTotal(totalSeconds + it * 60) },
                onStepSeconds = { setTotal(totalSeconds + it * SecondsStep) },
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(totalSeconds.coerceAtMost(MaxTimerSeconds) * 1000) },
                enabled = totalSeconds > 0,
                modifier = Modifier.testTag(CookModeTestTags.TIMER_EDIT_SAVE),
            ) {
                Text(stringResource(Res.string.cook_timer_edit_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(Res.string.cook_timer_edit_cancel))
            }
        },
    )
}

/**
 * The edit dialog's body: what the timer is for, then minutes and seconds steppers. [onStepMinutes]
 * and [onStepSeconds] get -1 or +1.
 */
@Composable
internal fun TimerEditFields(
    label: String,
    minutes: String,
    seconds: String,
    onMinutesChange: (String) -> Unit,
    onSecondsChange: (String) -> Unit,
    onStepMinutes: (Int) -> Unit,
    onStepSeconds: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(ChefMateTheme.dimens.paddingNormal)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        PlusStepperTextField(
            value = minutes,
            onValueChange = onMinutesChange,
            onDecrement = { onStepMinutes(-1) },
            onIncrement = { onStepMinutes(1) },
            decrementContentDescription = stringResource(Res.string.cook_timer_less_minute),
            incrementContentDescription = stringResource(Res.string.cook_timer_more_minute),
            label = { Text(stringResource(Res.string.cook_timer_edit_minutes)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.testTag(CookModeTestTags.TIMER_EDIT_MINUTES),
        )
        PlusStepperTextField(
            value = seconds,
            onValueChange = onSecondsChange,
            onDecrement = { onStepSeconds(-1) },
            onIncrement = { onStepSeconds(1) },
            decrementContentDescription = stringResource(Res.string.cook_timer_less_seconds),
            incrementContentDescription = stringResource(Res.string.cook_timer_more_seconds),
            label = { Text(stringResource(Res.string.cook_timer_edit_seconds)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.testTag(CookModeTestTags.TIMER_EDIT_SECONDS),
        )
    }
}

private val TimersMenuMinWidth = 280.dp

/** How far the seconds stepper moves. */
private const val SecondsStep = 15L

/** 999 minutes, the most the minutes field holds. */
private const val MaxTimerSeconds = 999L * 60 + 59

/** Room the floating timers button takes in the bottom-right corner, margin included. */
internal val TimersButtonReserve = 72.dp
