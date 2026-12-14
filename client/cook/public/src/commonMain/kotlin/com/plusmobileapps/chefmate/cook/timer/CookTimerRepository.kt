package com.plusmobileapps.chefmate.cook.timer

import kotlinx.coroutines.flow.StateFlow

/**
 * App-scoped store of the running Cook Mode timers. Survives switching recipes and closing Cook
 * Mode, and is persisted so a timer outlives process death. Every change keeps the platform's
 * scheduled "timer done" notification ([CookTimerAlarmScheduler]) in step.
 */
interface CookTimerRepository {
    /** Every timer, running, paused, or finished-but-not-dismissed, soonest-ending first. */
    val timers: StateFlow<List<CookTimer>>

    /**
     * Starts a timer for [duration] (its [StepDuration.minSeconds]) in step [stepIndex] of
     * [recipeId]. Does nothing if a timer with that id already exists.
     */
    fun start(
        recipeId: Long,
        recipeTitle: String,
        stepIndex: Int,
        stepNumber: Int,
        duration: StepDuration,
    )

    /**
     * The tap action on a timer: pauses a running timer, resumes a paused one, and clears one that
     * has finished.
     */
    fun toggle(id: String)

    /** Removes a timer, cancelling its notification. */
    fun dismiss(id: String)

    /** Removes every timer, e.g. when the cook finishes cooking. */
    fun dismissAll()
}

/**
 * Schedules the local notification that tells the cook a timer is done, so it fires even with the
 * app in the background. Android uses `AlarmManager`; iOS `UNUserNotificationCenter`; desktop has
 * no background alert and relies on the in-app countdown.
 */
interface CookTimerAlarmScheduler {
    /** Schedules (or reschedules) the notification for [timer] at [CookTimer.endsAtMillis]. */
    suspend fun schedule(timer: CookTimer)

    /** Cancels [timerId]'s pending notification and clears it if already delivered. */
    suspend fun cancel(timerId: String)
}
