package com.plusmobileapps.chefmate.cook.impl.timer

import com.plusmobileapps.chefmate.cook.timer.CookTimer
import com.plusmobileapps.chefmate.cook.timer.CookTimerAlarmScheduler
import com.plusmobileapps.chefmate.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

/**
 * Desktop has no background alert: the app is either open (the in-app countdown shows "Done") or
 * not running at all.
 */
@Inject
@ContributesBinding(AppScope::class)
class DesktopCookTimerAlarmScheduler : CookTimerAlarmScheduler {
    override suspend fun schedule(timer: CookTimer) = Unit

    override suspend fun cancel(timerId: String) = Unit
}
