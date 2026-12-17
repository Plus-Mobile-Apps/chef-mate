package com.plusmobileapps.chefmate.cook.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.plusmobileapps.chefmate.cook.timer.CookTimer

/*
 * The timers menu and edit dialog are popups, which screenshot tests don't render, so these show
 * their contents on a surface styled like the popup. For previews and screenshot tests only.
 */

/** The timers menu as it looks opened from the floating button. */
@Composable
fun CookTimersMenuPreviewContent(timers: List<CookTimer>, now: Long, activeRecipeId: Long?) {
    Surface(
        shape = MaterialTheme.shapes.extraSmall,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 3.dp,
        modifier = Modifier.padding(16.dp).width(320.dp),
    ) {
        TimersMenuContent(
            timers = timers.sortedWith(mostUrgentFirst(now)),
            now = now,
            activeRecipeId = activeRecipeId,
            onToggle = {},
            onEdit = {},
            onDismiss = {},
        )
    }
}

/** The edit dialog's body, set to [minutes] and [seconds]. */
@Composable
fun CookTimerEditPreviewContent(label: String, minutes: String, seconds: String) {
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.padding(16.dp).width(320.dp),
    ) {
        Box(Modifier.padding(24.dp)) {
            TimerEditFields(
                label = label,
                minutes = minutes,
                seconds = seconds,
                onMinutesChange = {},
                onSecondsChange = {},
                onStepMinutes = {},
                onStepSeconds = {},
            )
        }
    }
}
