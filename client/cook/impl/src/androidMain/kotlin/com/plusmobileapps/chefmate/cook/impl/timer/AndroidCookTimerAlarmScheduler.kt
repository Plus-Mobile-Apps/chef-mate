package com.plusmobileapps.chefmate.cook.impl.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.getSystemService
import chefmate.client.cook.public.generated.resources.Res
import chefmate.client.cook.public.generated.resources.cook_timer_action_pause
import chefmate.client.cook.public.generated.resources.cook_timer_action_resume
import chefmate.client.cook.public.generated.resources.cook_timer_action_stop
import chefmate.client.cook.public.generated.resources.cook_timer_add_minute
import chefmate.client.cook.public.generated.resources.cook_timer_notification_body
import chefmate.client.cook.public.generated.resources.cook_timer_notification_channel
import chefmate.client.cook.public.generated.resources.cook_timer_notification_paused
import chefmate.client.cook.public.generated.resources.cook_timer_notification_running
import chefmate.client.cook.public.generated.resources.cook_timer_running_channel
import com.plusmobileapps.chefmate.cook.timer.CookTimer
import com.plusmobileapps.chefmate.cook.timer.CookTimerAlarmScheduler
import com.plusmobileapps.chefmate.cook.timer.formatCountdown
import com.plusmobileapps.chefmate.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Clock
import org.jetbrains.compose.resources.getString

/**
 * Android's Cook Mode timer notifications, the counterpart of the iOS Live Activity:
 * - While a timer runs or is paused, an ongoing notification shows it, counting down on its own (a
 *   chronometer), with Pause/Resume and +1 min actions ([CookTimerActionReceiver]). On Android 16
 *   it's a promoted "Live Update": a countdown chip in the status bar and on the lock screen.
 * - When it ends, an [AlarmManager] alarm fires [CookTimerAlarmReceiver], which replaces the
 *   ongoing notification with an alerting "timer done" one, even with the app killed. The alarm is
 *   exact when the user allows exact alarms, else inexact while-idle (Doze may delay it).
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class AndroidCookTimerAlarmScheduler(private val context: Context) : CookTimerAlarmScheduler {

    override suspend fun schedule(timer: CookTimer) {
        CookTimerNotifications.ensureChannels(
            context,
            runningName = getString(Res.string.cook_timer_running_channel),
            doneName = getString(Res.string.cook_timer_notification_channel),
        )
        val labels = labels(timer)
        if (timer.isPaused) cancelAlarm(timer.id) else setAlarm(timer, labels)
        CookTimerNotifications.post(
            context,
            timer.id,
            CookTimerNotifications.ongoing(
                context,
                timer,
                labels,
                nowMillis = Clock.System.now().toEpochMilliseconds(),
            ),
        )
    }

    override suspend fun cancel(timerId: String) {
        cancelAlarm(timerId)
        CookTimerNotifications.cancel(context, timerId)
    }

    private suspend fun labels(timer: CookTimer) =
        CookTimerNotifications.Labels(
            running =
                getString(
                    Res.string.cook_timer_notification_running,
                    timer.stepNumber.toString(),
                    timer.label,
                ),
            paused =
                getString(
                    Res.string.cook_timer_notification_paused,
                    formatCountdown(timer.pausedRemainingMillis ?: 0),
                ),
            done =
                getString(
                    Res.string.cook_timer_notification_body,
                    timer.stepNumber.toString(),
                    timer.label,
                ),
            pause = getString(Res.string.cook_timer_action_pause),
            resume = getString(Res.string.cook_timer_action_resume),
            addMinute = getString(Res.string.cook_timer_add_minute),
            stop = getString(Res.string.cook_timer_action_stop),
        )

    private fun setAlarm(timer: CookTimer, labels: CookTimerNotifications.Labels) {
        val alarmManager = context.getSystemService<AlarmManager>() ?: return
        val pending =
            PendingIntent.getBroadcast(
                context,
                CookTimerNotifications.requestCode(timer.id),
                CookTimerAlarmReceiver.intent(context, timer.id)
                    .putExtra(CookTimerAlarmReceiver.EXTRA_TITLE, timer.recipeTitle)
                    .putExtra(CookTimerAlarmReceiver.EXTRA_BODY, labels.done)
                    .putExtra(CookTimerAlarmReceiver.EXTRA_ADD_MINUTE, labels.addMinute)
                    .putExtra(CookTimerAlarmReceiver.EXTRA_STOP, labels.stop),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val canExact =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                timer.endsAtMillis,
                pending,
            )
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timer.endsAtMillis, pending)
        }
    }

    private fun cancelAlarm(timerId: String) {
        val pending =
            PendingIntent.getBroadcast(
                context,
                CookTimerNotifications.requestCode(timerId),
                CookTimerAlarmReceiver.intent(context, timerId),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) ?: return
        context.getSystemService<AlarmManager>()?.cancel(pending)
        pending.cancel()
    }
}

/** Keeps [NotificationManagerCompat] calls that need the notification permission in one place. */
internal fun NotificationManagerCompat.notifyIfAllowed(
    tag: String,
    id: Int,
    notification: android.app.Notification,
) {
    if (!areNotificationsEnabled()) return
    try {
        notify(tag, id, notification)
    } catch (_: SecurityException) {
        // Notification permission revoked between the check and the post.
    }
}
