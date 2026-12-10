package com.kent1ukr.glucochart.core.android.notification

import android.app.NotificationManager.IMPORTANCE_DEFAULT
import android.app.NotificationManager.IMPORTANCE_HIGH
import android.app.NotificationManager.IMPORTANCE_LOW
import android.app.NotificationManager.IMPORTANCE_MIN
import android.app.NotificationManager.IMPORTANCE_NONE
import android.app.NotificationManager.INTERRUPTION_FILTER_ALARMS
import android.app.NotificationManager.INTERRUPTION_FILTER_ALL
import android.app.NotificationManager.INTERRUPTION_FILTER_NONE
import android.app.NotificationManager.INTERRUPTION_FILTER_PRIORITY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlarmDeliveryTest {

    private val fine = AlarmDeliveryState(
        permissionGranted = true,
        notificationsEnabled = true,
        alertChannelImportance = IMPORTANCE_HIGH,
        interruptionFilter = INTERRUPTION_FILTER_ALL,
        alarmsAllowedInPriority = true,
    )

    @Test
    fun `all fine`() {
        assertEquals(emptyList<AlarmProblem>(), fine.problems())
        assertEquals(emptyList<AlarmProblem>(), fine.copy(alertChannelImportance = null).problems())
        assertEquals(emptyList<AlarmProblem>(), fine.copy(alertChannelImportance = IMPORTANCE_DEFAULT).problems())
    }

    @Test
    fun `denied permission or switched-off notifications`() {
        assertEquals(listOf(AlarmProblem.NOTIFICATIONS_OFF), fine.copy(permissionGranted = false).problems())
        assertEquals(listOf(AlarmProblem.NOTIFICATIONS_OFF), fine.copy(notificationsEnabled = false).problems())
    }

    @Test
    fun `blocked or silent alert channel`() {
        for (importance in listOf(IMPORTANCE_NONE, IMPORTANCE_MIN, IMPORTANCE_LOW)) {
            assertEquals(listOf(AlarmProblem.ALERTS_MUTED), fine.copy(alertChannelImportance = importance).problems())
        }
    }

    @Test
    fun `do not disturb only counts when it blocks alarms`() {
        assertEquals(listOf(AlarmProblem.DO_NOT_DISTURB), fine.copy(interruptionFilter = INTERRUPTION_FILTER_NONE).problems())
        assertEquals(emptyList<AlarmProblem>(), fine.copy(interruptionFilter = INTERRUPTION_FILTER_ALARMS).problems())
        assertEquals(emptyList<AlarmProblem>(), fine.copy(interruptionFilter = INTERRUPTION_FILTER_PRIORITY).problems())
        assertEquals(
            listOf(AlarmProblem.DO_NOT_DISTURB),
            fine.copy(interruptionFilter = INTERRUPTION_FILTER_PRIORITY, alarmsAllowedInPriority = false).problems(),
        )
    }

    @Test
    fun `alerts that override do not disturb get through priority mode but not total silence`() {
        val overriding = fine.copy(alarmsAllowedInPriority = false, alertChannelBypassesDnd = true)
        assertEquals(emptyList<AlarmProblem>(), overriding.copy(interruptionFilter = INTERRUPTION_FILTER_PRIORITY).problems())
        assertTrue(overriding.copy(interruptionFilter = INTERRUPTION_FILTER_PRIORITY).readingsSilencedByDnd())
        assertEquals(
            listOf(AlarmProblem.DO_NOT_DISTURB),
            overriding.copy(interruptionFilter = INTERRUPTION_FILTER_NONE).problems(),
        )
    }

    @Test
    fun `dnd that lets alarms through only silences readings`() {
        assertFalse(fine.readingsSilencedByDnd())
        assertTrue(fine.copy(interruptionFilter = INTERRUPTION_FILTER_PRIORITY).readingsSilencedByDnd())
        assertTrue(fine.copy(interruptionFilter = INTERRUPTION_FILTER_ALARMS).readingsSilencedByDnd())
        // These already get the red warning instead.
        assertFalse(fine.copy(interruptionFilter = INTERRUPTION_FILTER_NONE).readingsSilencedByDnd())
        assertFalse(
            fine.copy(interruptionFilter = INTERRUPTION_FILTER_PRIORITY, alarmsAllowedInPriority = false)
                .readingsSilencedByDnd()
        )
    }

    @Test
    fun `most important problem first`() {
        val all = AlarmDeliveryState(
            false, false, IMPORTANCE_NONE, INTERRUPTION_FILTER_NONE, false,
            fullScreenAllowed = false, exactAlarmsAllowed = false,
        )
        assertEquals(
            listOf(
                AlarmProblem.NOTIFICATIONS_OFF,
                AlarmProblem.ALERTS_MUTED,
                AlarmProblem.DO_NOT_DISTURB,
                AlarmProblem.EXACT_ALARMS_OFF,
                AlarmProblem.FULL_SCREEN_OFF,
            ),
            all.problems(),
        )
    }

    @Test
    fun `exact alarms not allowed`() {
        assertEquals(listOf(AlarmProblem.EXACT_ALARMS_OFF), fine.copy(exactAlarmsAllowed = false).problems())
        // Alarms still get through Do Not Disturb, so the neutral note stays.
        assertTrue(
            fine.copy(exactAlarmsAllowed = false, interruptionFilter = INTERRUPTION_FILTER_ALARMS).readingsSilencedByDnd()
        )
    }

    @Test
    fun `full-screen alarms switched off`() {
        assertEquals(listOf(AlarmProblem.FULL_SCREEN_OFF), fine.copy(fullScreenAllowed = false).problems())
        // Not a Do Not Disturb matter: the neutral note still shows when DND lets alarms through.
        assertTrue(
            fine.copy(fullScreenAllowed = false, interruptionFilter = INTERRUPTION_FILTER_PRIORITY).readingsSilencedByDnd()
        )
    }
}
