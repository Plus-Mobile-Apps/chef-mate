package com.plusmobileapps.chefmate.cook.ui

import androidx.compose.runtime.Composable

// Desktop schedules no background notifications, so there is nothing to ask.
@Composable internal actual fun rememberTimerNotificationPermissionRequest(): () -> Unit = {}
