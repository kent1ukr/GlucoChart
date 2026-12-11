package com.kent1ukr.glucochart.phone.ui.alarmhealth

import android.app.NotificationManager.IMPORTANCE_HIGH
import android.app.NotificationManager.INTERRUPTION_FILTER_ALL
import android.app.NotificationManager.INTERRUPTION_FILTER_NONE
import android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY
import com.kent1ukr.glucochart.core.android.notification.AlarmDeliveryState
import com.kent1ukr.glucochart.core.android.notification.AlarmProblem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AlarmWarningTest {

    private val fine = AlarmDeliveryState(
        permissionGranted = true,
        notificationsEnabled = true,
        alertChannelImportance = IMPORTANCE_HIGH,
        interruptionFilter = INTERRUPTION_FILTER_ALL,
        alarmsAllowedInPriority = true,
    )

    @Test
    fun `no warning when alarms get through`() {
        assertNull(fine.warning())
    }

    @Test
    fun `total silence is told apart from a priority mode without alarms`() {
        assertEquals(
            AlarmWarning(AlarmProblem.DO_NOT_DISTURB, totalSilence = true),
            fine.copy(interruptionFilter = INTERRUPTION_FILTER_NONE).warning(),
        )
        assertEquals(
            AlarmWarning(AlarmProblem.DO_NOT_DISTURB, totalSilence = false),
            fine.copy(interruptionFilter = INTERRUPTION_FILTER_PRIORITY, alarmsAllowedInPriority = false).warning(),
        )
    }

    @Test
    fun `the most important problem wins`() {
        assertEquals(
            AlarmWarning(AlarmProblem.NOTIFICATIONS_OFF, totalSilence = true),
            fine.copy(permissionGranted = false, interruptionFilter = INTERRUPTION_FILTER_NONE, exactAlarmsAllowed = false).warning(),
        )
        assertEquals(AlarmWarning(AlarmProblem.EXACT_ALARMS_OFF), fine.copy(exactAlarmsAllowed = false).warning())
    }
}
