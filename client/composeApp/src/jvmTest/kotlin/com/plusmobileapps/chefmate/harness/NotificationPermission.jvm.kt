package com.plusmobileapps.chefmate.harness

/** Notifications need no runtime permission grant in tests here. */
actual fun grantNotificationPermission() = Unit
