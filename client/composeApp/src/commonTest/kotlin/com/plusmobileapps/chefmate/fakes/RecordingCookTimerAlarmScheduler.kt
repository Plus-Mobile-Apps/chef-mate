package com.plusmobileapps.chefmate.fakes

import com.plusmobileapps.chefmate.cook.timer.CookTimer
import com.plusmobileapps.chefmate.cook.timer.CookTimerAlarmScheduler

/**
 * Records the "timer done" notifications Cook Mode would schedule, instead of touching the OS
 * (`AlarmManager` needs a real `Context`; `UNUserNotificationCenter` crashes in a test binary with
 * no app bundle). Each test platform contributes a `TestCookTimerAlarmScheduler` subclass that
 * replaces its production scheduler.
 */
open class RecordingCookTimerAlarmScheduler : CookTimerAlarmScheduler {
    /** Pending alarms by timer id. */
    val scheduled = mutableMapOf<String, CookTimer>()

    override suspend fun schedule(timer: CookTimer) {
        scheduled[timer.id] = timer
    }

    override suspend fun cancel(timerId: String) {
        scheduled.remove(timerId)
    }
}
