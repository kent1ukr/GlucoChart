package com.kent1ukr.cgmprovider.ui.notification

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext

/**
 * Glucose alarms need this permission on Android 13+. Asked only once someone is signed in,
 * because before that there is nothing to alert about.
 */
@Composable
fun RequestNotificationPermission(signedIn: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Log.w("GlucoseAlerts", "Notification permission denied: glucose alarms can't be shown")
    }
    LaunchedEffect(signedIn) {
        val missing = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (signedIn && missing) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
