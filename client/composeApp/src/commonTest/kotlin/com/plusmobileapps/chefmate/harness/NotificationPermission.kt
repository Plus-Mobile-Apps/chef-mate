package com.plusmobileapps.chefmate.harness

/**
 * Grants what Cook Mode timers ask for, where the platform asks at runtime: posting notifications
 * (Android 13+) and exact alarms (Android 12+). Call it before a flow that starts the first timer:
 * otherwise the system permission dialog, or the app's exact-alarm prompt, covers Cook Mode and
 * nothing on screen can be found.
 */
expect fun grantTimerAlertPermissions()
