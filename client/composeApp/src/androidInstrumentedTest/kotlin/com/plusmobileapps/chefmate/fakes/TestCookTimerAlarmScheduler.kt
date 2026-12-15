package com.plusmobileapps.chefmate.fakes

import com.plusmobileapps.chefmate.cook.impl.timer.AndroidCookTimerAlarmScheduler
import com.plusmobileapps.chefmate.cook.timer.CookTimerAlarmScheduler
import com.plusmobileapps.chefmate.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding

/** Replaces [AndroidCookTimerAlarmScheduler] in tests; see [RecordingCookTimerAlarmScheduler]. */
@SingleIn(AppScope::class)
@Inject
@ContributesBinding(
    scope = AppScope::class,
    binding = binding<CookTimerAlarmScheduler>(),
    replaces = [AndroidCookTimerAlarmScheduler::class],
)
class TestCookTimerAlarmScheduler : RecordingCookTimerAlarmScheduler()
