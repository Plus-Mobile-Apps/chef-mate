package com.plusmobileapps.chefmate.cook.ui

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import chefmate.client.cook.public.generated.resources.Res
import chefmate.client.cook.public.generated.resources.cook_timer_exact_alarm_allow
import chefmate.client.cook.public.generated.resources.cook_timer_exact_alarm_message
import chefmate.client.cook.public.generated.resources.cook_timer_exact_alarm_not_now
import chefmate.client.cook.public.generated.resources.cook_timer_exact_alarm_title
import org.jetbrains.compose.resources.stringResource

/**
 * Before the first timer: asks for notification permission (Android 13+), then, once, whether to
 * allow exact alarms. Without them Android may ring a timer a minute or more late; the grant is a
 * system settings page, so a short explanation comes first. Saying "Not now" isn't asked again.
 */
@Composable
internal actual fun rememberTimerNotificationPermissionRequest(): () -> Unit {
    // Previews and screenshot tests have no registry owner; there's nothing to ask there.
    if (LocalActivityResultRegistryOwner.current == null) return {}
    val context = LocalContext.current
    var showExactAlarmPrompt by remember { mutableStateOf(false) }
    val askForExactAlarms = { if (shouldAskForExactAlarms(context)) showExactAlarmPrompt = true }
    // Denial is fine: the in-app countdown still works, there's just no background alert.
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) askForExactAlarms()
        }

    if (showExactAlarmPrompt) {
        val dismiss = {
            showExactAlarmPrompt = false
            markExactAlarmsAsked(context)
        }
        AlertDialog(
            onDismissRequest = dismiss,
            title = { Text(stringResource(Res.string.cook_timer_exact_alarm_title)) },
            text = { Text(stringResource(Res.string.cook_timer_exact_alarm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        dismiss()
                        openExactAlarmSettings(context)
                    },
                ) {
                    Text(stringResource(Res.string.cook_timer_exact_alarm_allow))
                }
            },
            dismissButton = {
                TextButton(onClick = dismiss) {
                    Text(stringResource(Res.string.cook_timer_exact_alarm_not_now))
                }
            },
        )
    }

    return remember(context, launcher) {
        {
            val needsNotificationPermission =
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED
            if (needsNotificationPermission) {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                askForExactAlarms()
            }
        }
    }
}

private const val PREFS = "cook_timers"
private const val KEY_ASKED_EXACT_ALARMS = "asked_exact_alarms"

private fun shouldAskForExactAlarms(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
    if (context.getSystemService<AlarmManager>()?.canScheduleExactAlarms() != false) return false
    return !context
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getBoolean(KEY_ASKED_EXACT_ALARMS, false)
}

private fun markExactAlarmsAsked(context: Context) {
    context
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_ASKED_EXACT_ALARMS, true)
        .apply()
}

private fun openExactAlarmSettings(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    // The grant arrives as SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED, which re-arms the timers.
    context.startActivity(
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            .setData(Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
