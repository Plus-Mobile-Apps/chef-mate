package com.plusmobileapps.chefmate.cook.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

@Composable
internal actual fun rememberTimerNotificationPermissionRequest(): () -> Unit {
    // Previews and screenshot tests have no registry owner; there's nothing to ask there.
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return {}
    if (LocalActivityResultRegistryOwner.current == null) return {}
    val context = LocalContext.current
    // Denial is fine: the in-app countdown still works, there's just no background alert.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    return remember(context, launcher) {
        {
            val granted =
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) == PackageManager.PERMISSION_GRANTED
            if (!granted) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
