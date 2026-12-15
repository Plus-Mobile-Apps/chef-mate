package com.plusmobileapps.chefmate.cook.impl.timer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.getSystemService
import com.plusmobileapps.chefmate.cook.timer.CookTimer
import com.plusmobileapps.chefmate.cook.timer.formatCountdown

/**
 * Builds Cook Mode timer notifications. A timer has one notification, under a single tag and id:
 * the ongoing countdown while it runs or is paused, replaced by the alerting "done" one when it
 * ends, so a finished timer never leaves a stale countdown behind.
 */
internal object CookTimerNotifications {
    /** Silent channel for the ongoing countdown. */
    const val RUNNING_CHANNEL_ID = "cook_timers_running"

    /** Alerting channel for "timer done". */
    const val DONE_CHANNEL_ID = "cook_timers"

    private const val TAG = "cook_timer"

    /** Notification text, resolved from compose resources by the caller (it's suspending). */
    data class Labels(
        val running: String,
        val paused: String,
        val done: String,
        val pause: String,
        val resume: String,
        val addMinute: String,
    )

    fun requestCode(timerId: String): Int = timerId.hashCode()

    fun ensureChannels(context: Context, runningName: String, doneName: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService<NotificationManager>() ?: return
        if (manager.getNotificationChannel(RUNNING_CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    RUNNING_CHANNEL_ID,
                    runningName,
                    NotificationManager.IMPORTANCE_LOW,
                ),
            )
        }
        if (manager.getNotificationChannel(DONE_CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(DONE_CHANNEL_ID, doneName, NotificationManager.IMPORTANCE_HIGH),
            )
        }
    }

    /** The countdown for a running or paused [timer], with Pause/Resume and +1 min. */
    fun ongoing(context: Context, timer: CookTimer, labels: Labels, nowMillis: Long): Notification {
        val builder =
            NotificationCompat.Builder(context, RUNNING_CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(timer.recipeTitle)
                .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(openApp(context))
                // Android 16 promotes it to a Live Update: status bar chip and lock screen.
                .setRequestPromotedOngoing(true)
        if (timer.isPaused) {
            builder
                .setContentText(labels.paused)
                // The Live Update chip: the time left, frozen.
                .setShortCriticalText(formatCountdown(timer.pausedRemainingMillis ?: 0))
                .setShowWhen(false)
                .addAction(0, labels.resume, action(context, timer.id, ACTION_TOGGLE))
        } else {
            builder
                .setContentText(labels.running)
                // The system counts down to [CookTimer.endsAtMillis] itself; no per-second updates.
                .setWhen(timer.endsAtMillis)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setTimeoutAfter((timer.endsAtMillis - nowMillis).coerceAtLeast(0) + GRACE_MILLIS)
                .addAction(0, labels.pause, action(context, timer.id, ACTION_TOGGLE))
        }
        return builder
            .addAction(0, labels.addMinute, action(context, timer.id, ACTION_ADD_MINUTE))
            .build()
    }

    /** The alerting "timer done" notification, with +1 min to keep it going. */
    fun done(
        context: Context,
        timerId: String,
        title: String?,
        body: String?,
        addMinute: String?,
    ): Notification =
        NotificationCompat.Builder(context, DONE_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(openApp(context))
            .apply {
                if (addMinute != null) {
                    addAction(0, addMinute, action(context, timerId, ACTION_ADD_MINUTE))
                }
            }
            .build()

    fun post(context: Context, timerId: String, notification: Notification) {
        NotificationManagerCompat.from(context)
            .notifyIfAllowed(TAG, requestCode(timerId), notification)
    }

    fun cancel(context: Context, timerId: String) {
        NotificationManagerCompat.from(context).cancel(TAG, requestCode(timerId))
    }

    const val ACTION_TOGGLE = "com.plusmobileapps.chefmate.cook.TIMER_TOGGLE"
    const val ACTION_ADD_MINUTE = "com.plusmobileapps.chefmate.cook.TIMER_ADD_MINUTE"

    /**
     * If the "done" alarm is late (inexact alarms under Doze), the countdown would sit at 0:00 or
     * count past it; dropping it shortly after the end leaves room for the alarm to replace it.
     */
    private const val GRACE_MILLIS = 60_000L

    private fun action(context: Context, timerId: String, action: String): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            // Distinct per timer and action, so one timer's Pause can't overwrite another's.
            "$action/$timerId".hashCode(),
            Intent(context, CookTimerActionReceiver::class.java)
                .setAction(action)
                .putExtra(CookTimerActionReceiver.EXTRA_ID, timerId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun openApp(context: Context): PendingIntent? =
        context.packageManager.getLaunchIntentForPackage(context.packageName)?.let {
            PendingIntent.getActivity(
                context,
                0,
                it.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE,
            )
        }
}
