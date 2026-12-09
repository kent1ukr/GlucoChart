package com.kent1ukr.glucochart.core.android.notification

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/**
 * Glucose alarms need this permission on Android 13+. Asked only once someone is signed in,
 * because before that there is nothing to alert about, and then every time the app comes to the
 * front while it's missing: the dialog may have been dismissed unanswered, or the permission
 * revoked in settings. After repeated denials Android stops showing the dialog; the main screen's
 * "Alarms may not sound" warning then leads to the settings.
 */
@Composable
fun RequestNotificationPermission(signedIn: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    // Set while the dialog is open. Returning from it starts the app again before the answer
    // arrives, so this keeps a denial from opening the dialog again right away.
    var waitingForAnswer by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        waitingForAnswer = false
        if (!granted) Log.w("GlucoseAlerts", "Notification permission denied: glucose alarms can't be shown")
    }
    fun askIfMissing() {
        val missing = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (signedIn && missing && !waitingForAnswer) {
            waitingForAnswer = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { askIfMissing() }
    // A sign-in happens on the login screen, without the app being started again.
    LaunchedEffect(signedIn) { askIfMissing() }
}
