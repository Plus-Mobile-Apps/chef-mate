package com.plusmobileapps.chefmate.harness

import android.Manifest
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry

actual fun grantTimerAlertPermissions() {
    val instrumentation = InstrumentationRegistry.getInstrumentation()
    val packageName = instrumentation.targetContext.packageName
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        instrumentation.uiAutomation.grantRuntimePermission(
            packageName,
            Manifest.permission.POST_NOTIFICATIONS,
        )
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        instrumentation.uiAutomation
            .executeShellCommand("appops set $packageName SCHEDULE_EXACT_ALARM allow")
            .close()
    }
}
