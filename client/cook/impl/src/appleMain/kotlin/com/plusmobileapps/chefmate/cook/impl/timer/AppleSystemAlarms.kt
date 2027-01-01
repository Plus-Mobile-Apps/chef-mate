package com.plusmobileapps.chefmate.cook.impl.timer

import com.plusmobileapps.chefmate.di.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/**
 * Whether Swift's AlarmKit (iOS 26+) rings Cook Mode timers as real alarms. While it does,
 * [AppleCookTimerAlarmScheduler] schedules no notification of its own, so a timer alerts once.
 * Swift sets it from the AlarmKit authorization state through `CookTimerBridge`.
 */
@Inject
@SingleIn(AppScope::class)
class AppleSystemAlarms {
    var isActive: Boolean = false
}
