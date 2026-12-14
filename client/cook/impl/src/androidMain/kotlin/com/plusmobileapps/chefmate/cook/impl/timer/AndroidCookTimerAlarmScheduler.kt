package com.plusmobileapps.chefmate.cook.impl.timer

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.getSystemService
import chefmate.client.cook.public.generated.resources.Res
import chefmate.client.cook.public.generated.resources.cook_timer_notification_body
import chefmate.client.cook.public.generated.resources.cook_timer_notification_channel
import com.plusmobileapps.chefmate.cook.timer.CookTimer
import com.plusmobileapps.chefmate.cook.timer.CookTimerAlarmScheduler
import com.plusmobileapps.chefmate.di.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import org.jetbrains.compose.resources.getString

/**
 * Fires the "timer done" notification through [AlarmManager] so it arrives with the app in the
 * background or killed. Uses an exact while-idle alarm when the user allows exact alarms, else an
 * inexact while-idle one (which Doze may delay by a few minutes).
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class AndroidCookTimerAlarmScheduler(private val context: Context) : CookTimerAlarmScheduler {

    override suspend fun schedule(timer: CookTimer) {
        val alarmManager = context.getSystemService<AlarmManager>() ?: return
        ensureChannel(context, getString(Res.string.cook_timer_notification_channel))
        val intent =
            alarmIntent(context, timer.id)
                .putExtra(CookTimerAlarmReceiver.EXTRA_TITLE, timer.recipeTitle)
                .putExtra(
                    CookTimerAlarmReceiver.EXTRA_BODY,
                    getString(
                        Res.string.cook_timer_notification_body,
                        timer.stepNumber.toString(),
                        timer.label,
                    ),
                )
        val pending =
            PendingIntent.getBroadcast(
                context,
                requestCode(timer.id),
                intent,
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

    override suspend fun cancel(timerId: String) {
        val pending =
            PendingIntent.getBroadcast(
                context,
                requestCode(timerId),
                alarmIntent(context, timerId),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            )
        if (pending != null) {
            context.getSystemService<AlarmManager>()?.cancel(pending)
            pending.cancel()
        }
        NotificationManagerCompat.from(context).cancel(TAG, requestCode(timerId))
    }

    internal companion object {
        const val CHANNEL_ID = "cook_timers"
        const val TAG = "cook_timer"

        fun requestCode(timerId: String): Int = timerId.hashCode()

        fun alarmIntent(context: Context, timerId: String): Intent =
            Intent(context, CookTimerAlarmReceiver::class.java)
                .setAction(CookTimerAlarmReceiver.ACTION_TIMER_DONE)
                .putExtra(CookTimerAlarmReceiver.EXTRA_ID, timerId)

        fun ensureChannel(context: Context, name: String) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService<NotificationManager>() ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_HIGH),
            )
        }
    }
}

/** Posts the "timer done" notification when a Cook Mode timer's alarm fires. */
class CookTimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TIMER_DONE) return
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val notificationManager = NotificationManagerCompat.from(context)
        if (!notificationManager.areNotificationsEnabled()) return
        val launch =
            context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
                PendingIntent.getActivity(
                    context,
                    0,
                    it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE,
                )
            }
        val notification =
            NotificationCompat.Builder(context, AndroidCookTimerAlarmScheduler.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(intent.getStringExtra(EXTRA_TITLE))
                .setContentText(intent.getStringExtra(EXTRA_BODY))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true)
                .setContentIntent(launch)
                .build()
        try {
            notificationManager.notify(
                AndroidCookTimerAlarmScheduler.TAG,
                AndroidCookTimerAlarmScheduler.requestCode(id),
                notification,
            )
        } catch (_: SecurityException) {
            // Notification permission revoked between the check and the post.
        }
    }

    internal companion object {
        const val ACTION_TIMER_DONE = "com.plusmobileapps.chefmate.cook.TIMER_DONE"
        const val EXTRA_ID = "timer_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_BODY = "body"
    }
}
