package com.kent1ukr.glucochart.phone.alarm

import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Intent
import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kent1ukr.glucochart.core.android.notification.NotificationHelper
import com.kent1ukr.glucochart.phone.R
import com.kent1ukr.glucochart.phone.ui.MainActivity
import com.kent1ukr.glucochart.phone.ui.components.PhonePreviews
import com.kent1ukr.glucochart.phone.ui.theme.GlucoChartTheme
import java.util.Date
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A low alarm over the lock screen. The sound and vibration belong to the notification, so
 * dismissing here removes the notification too, and the screen closes when the notification goes
 * some other way.
 */
class AlarmActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Shown over the lock screen and wakes the display, like an alarm clock.
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        render(intent)
        // The alarm can end elsewhere: a patient switch or sign-out clears it, and the notification
        // can be swiped away or tapped. Close then rather than show a value that no longer applies.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    // notify() is asynchronous, so the first check waits too.
                    delay(CHECK_INTERVAL_MILLIS)
                    if (!lowAlarmShowing()) {
                        finish()
                        break
                    }
                }
            }
        }
    }

    private fun lowAlarmShowing() = getSystemService(NotificationManager::class.java)
        .activeNotifications.any { it.id == NotificationHelper.LOW_NOTIFICATION_ID }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        render(intent)
    }

    private fun render(intent: Intent) {
        val value = intent.getStringExtra(EXTRA_VALUE).orEmpty()
        val timeMillis = intent.getLongExtra(EXTRA_TIME_MILLIS, 0L)
        val time = if (timeMillis > 0) DateFormat.getTimeFormat(this).format(Date(timeMillis)) else ""
        setContent {
            GlucoChartTheme {
                AlarmScreen(
                    value = value,
                    time = time,
                    onDismiss = ::dismiss,
                    onOpenApp = ::openApp,
                )
            }
        }
    }

    private fun dismiss() {
        getSystemService(NotificationManager::class.java).cancel(NotificationHelper.LOW_NOTIFICATION_ID)
        finish()
    }

    private fun openApp() {
        getSystemService(NotificationManager::class.java).cancel(NotificationHelper.LOW_NOTIFICATION_ID)
        val open = {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            finish()
        }
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard.isKeyguardLocked) {
            // Asks for the PIN or fingerprint first; the app opens once the phone is unlocked.
            keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() = open()
            })
        } else {
            open()
        }
    }

    companion object {
        const val EXTRA_VALUE = "com.kent1ukr.glucochart.phone.extra.VALUE"
        const val EXTRA_TIME_MILLIS = "com.kent1ukr.glucochart.phone.extra.TIME_MILLIS"
        private const val CHECK_INTERVAL_MILLIS = 1_000L
    }
}

@Composable
fun AlarmScreen(value: String, time: String, onDismiss: () -> Unit, onOpenApp: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
        ) {
            Text(
                stringResource(R.string.alarm_low_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onErrorContainer,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(16.dp))
            Text(
                value,
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onErrorContainer,
                textAlign = TextAlign.Center,
            )
            if (time.isNotEmpty()) {
                Text(
                    stringResource(R.string.main_measured_at, time),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            Spacer(Modifier.height(48.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
            ) {
                Text(stringResource(R.string.alarm_dismiss), style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onOpenApp, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(stringResource(R.string.alarm_open_app), color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}

@PhonePreviews
@Composable
private fun AlarmScreenPreview() {
    GlucoChartTheme { AlarmScreen(value = "3.4 ↘ mmol/L", time = "14:05", onDismiss = {}, onOpenApp = {}) }
}
