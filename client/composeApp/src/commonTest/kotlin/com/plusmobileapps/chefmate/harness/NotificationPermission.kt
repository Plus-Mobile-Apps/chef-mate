package com.plusmobileapps.chefmate.harness

/**
 * Grants the app permission to post notifications, where the platform asks at runtime (Android
 * 13+). Call it before a flow that would otherwise open the system permission dialog, such as
 * starting the first Cook Mode timer: the dialog covers the app, so nothing on screen can be found.
 */
expect fun grantNotificationPermission()
