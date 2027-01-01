package com.plusmobileapps.chefmate.cook.impl.timer

import chefmate.client.cook.public.generated.resources.Res
import chefmate.client.cook.public.generated.resources.cook_timer_notification_body
import com.plusmobileapps.chefmate.cook.timer.CookTimer
import com.plusmobileapps.chefmate.cook.timer.CookTimerAlarmScheduler
import com.plusmobileapps.chefmate.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Clock
import org.jetbrains.compose.resources.getString
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter

/**
 * Schedules the "timer done" local notification with `UNUserNotificationCenter`. Permission is
 * asked the first time a timer starts, so the prompt has obvious context. The Live Activity /
 * Dynamic Island countdown is driven separately from Swift (`CookTimerLiveActivityManager`).
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class AppleCookTimerAlarmScheduler(private val systemAlarms: AppleSystemAlarms) :
    CookTimerAlarmScheduler {

    private var hasRequestedAuthorization = false

    private val center: UNUserNotificationCenter
        get() = UNUserNotificationCenter.currentNotificationCenter()

    override suspend fun schedule(timer: CookTimer) {
        if (timer.isPaused || systemAlarms.isActive) {
            // Nothing to fire while paused (resuming schedules it again), or AlarmKit rings it.
            center.removePendingNotificationRequestsWithIdentifiers(listOf(identifier(timer.id)))
            return
        }
        if (!hasRequestedAuthorization) {
            hasRequestedAuthorization = true
            center.requestAuthorizationWithOptions(
                UNAuthorizationOptionAlert or UNAuthorizationOptionSound,
            ) { _, _ ->
            }
        }
        val content =
            UNMutableNotificationContent().apply {
                setTitle(timer.recipeTitle)
                setBody(
                    getString(
                        Res.string.cook_timer_notification_body,
                        timer.stepNumber.toString(),
                        timer.label,
                    ),
                )
                setSound(UNNotificationSound.defaultSound)
                setThreadIdentifier(THREAD_ID)
            }
        val seconds =
            ((timer.endsAtMillis - Clock.System.now().toEpochMilliseconds()) / 1000.0)
                .coerceAtLeast(1.0)
        val trigger =
            UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(seconds, repeats = false)
        center.addNotificationRequest(
            UNNotificationRequest.requestWithIdentifier(identifier(timer.id), content, trigger),
            withCompletionHandler = null,
        )
    }

    override suspend fun cancel(timerId: String) {
        val ids = listOf(identifier(timerId))
        center.removePendingNotificationRequestsWithIdentifiers(ids)
        center.removeDeliveredNotificationsWithIdentifiers(ids)
    }

    private fun identifier(timerId: String) = "cook-timer-$timerId"

    private companion object {
        const val THREAD_ID = "cook-timers"
    }
}
