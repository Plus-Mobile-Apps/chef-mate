package com.plusmobileapps.chefmate.cook.ui

import androidx.compose.runtime.Composable

// iOS asks when the first notification is scheduled (AppleCookTimerAlarmScheduler), which also
// covers the SwiftUI Cook Mode.
@Composable internal actual fun rememberTimerNotificationPermissionRequest(): () -> Unit = {}
