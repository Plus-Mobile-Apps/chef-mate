package com.plusmobileapps.chefmate.cook.impl.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.plusmobileapps.chefmate.cook.timer.CookTimerRepository

/**
 * Implemented by the app's `Application` so [CookTimerActionReceiver] can reach the app-scoped
 * [CookTimerRepository], including when the notification action is what starts the process.
 */
interface CookTimerRepositoryOwner {
    val cookTimerRepository: CookTimerRepository
}

/**
 * Pause/Resume and +1 min on a timer notification. Goes through [CookTimerRepository] like the
 * in-app chips, so the app, the alarm, and the notification all stay in step.
 */
class CookTimerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val repository =
            (context.applicationContext as? CookTimerRepositoryOwner)?.cookTimerRepository ?: return
        when (intent.action) {
            CookTimerNotifications.ACTION_TOGGLE -> repository.toggle(id)
            CookTimerNotifications.ACTION_ADD_MINUTE -> repository.addMinute(id)
        }
    }

    internal companion object {
        const val EXTRA_ID = "timer_id"
    }
}

/** Replaces a timer's countdown notification with the alerting "done" one when its alarm fires. */
class CookTimerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_TIMER_DONE) return
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        CookTimerNotifications.post(
            context,
            id,
            CookTimerNotifications.done(
                context,
                timerId = id,
                title = intent.getStringExtra(EXTRA_TITLE),
                body = intent.getStringExtra(EXTRA_BODY),
                addMinute = intent.getStringExtra(EXTRA_ADD_MINUTE),
            ),
        )
    }

    internal companion object {
        const val ACTION_TIMER_DONE = "com.plusmobileapps.chefmate.cook.TIMER_DONE"
        const val EXTRA_ID = "timer_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_BODY = "body"
        const val EXTRA_ADD_MINUTE = "add_minute"

        fun intent(context: Context, timerId: String): Intent =
            Intent(context, CookTimerAlarmReceiver::class.java)
                .setAction(ACTION_TIMER_DONE)
                .putExtra(EXTRA_ID, timerId)
    }
}
