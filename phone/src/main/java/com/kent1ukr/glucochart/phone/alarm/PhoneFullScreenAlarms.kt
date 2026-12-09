package com.kent1ukr.glucochart.phone.alarm

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.kent1ukr.glucochart.core.android.notification.FullScreenAlarms
import com.kent1ukr.glucochart.core.domain.alert.GlucoseAlertType
import com.kent1ukr.glucochart.core.domain.model.GlucoseReading
import com.kent1ukr.glucochart.core.domain.model.longText

/**
 * Low alarms take over the screen, over the lock screen too (decided for E2.3); high and
 * signal-loss alarms stay heads-up notifications.
 */
class PhoneFullScreenAlarms(context: Context) : FullScreenAlarms {
    private val appContext = context.applicationContext

    override val used = true

    override fun intentFor(type: GlucoseAlertType, reading: GlucoseReading): PendingIntent? {
        if (type != GlucoseAlertType.LOW) return null
        val intent = Intent(appContext, AlarmActivity::class.java)
            .putExtra(AlarmActivity.EXTRA_VALUE, reading.longText())
            .putExtra(AlarmActivity.EXTRA_TIME_MILLIS, reading.timestampMillis)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            appContext,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private companion object {
        const val REQUEST_CODE = 102
    }
}
