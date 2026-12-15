package com.plusmobileapps.chefmate.cook.timer

import kotlinx.serialization.Serializable

/**
 * A kitchen timer started from a recipe step in Cook Mode. Timers are app-scoped (see
 * [CookTimerRepository]): they keep running while the cook switches recipes or leaves Cook Mode,
 * and a local notification fires when one ends even if the app is in the background.
 *
 * Times are wall-clock epoch milliseconds so a timer stays correct across process death.
 *
 * @property id stable per recipe step and duration phrase; see [idFor].
 * @property stepNumber 1-based step number within the recipe's directions (section headers don't
 *   count), shown next to the recipe title so two timers from one recipe are distinguishable.
 * @property label the duration as written in the step, e.g. "10–15 min".
 * @property endsAtMillis when a running timer ends. Meaningless while [isPaused].
 * @property pausedRemainingMillis time left when the timer was paused, or null while running.
 */
@Serializable
data class CookTimer(
    val id: String,
    val recipeId: Long,
    val recipeTitle: String,
    val stepNumber: Int,
    val label: String,
    val durationMillis: Long,
    val endsAtMillis: Long,
    val pausedRemainingMillis: Long? = null,
) {
    val isPaused: Boolean
        get() = pausedRemainingMillis != null

    fun remainingMillis(nowMillis: Long): Long =
        pausedRemainingMillis ?: (endsAtMillis - nowMillis).coerceAtLeast(0)

    fun isFinished(nowMillis: Long): Boolean = !isPaused && nowMillis >= endsAtMillis

    companion object {
        /** The timer id for [duration] in step [stepIndex] of the recipe [recipeId]. */
        fun idFor(recipeId: Long, stepIndex: Int, duration: StepDuration): String =
            "$recipeId-$stepIndex-${duration.start}"
    }
}

/**
 * Formats [millis] as a countdown: `m:ss` under an hour, `h:mm:ss` from an hour up. Rounds up so a
 * timer shows `0:01` until it's actually done, never `0:00` early.
 */
fun formatCountdown(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0) + 999) / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    val ss = seconds.toString().padStart(2, '0')
    return if (hours > 0) {
        "$hours:${minutes.toString().padStart(2, '0')}:$ss"
    } else {
        "$minutes:$ss"
    }
}
