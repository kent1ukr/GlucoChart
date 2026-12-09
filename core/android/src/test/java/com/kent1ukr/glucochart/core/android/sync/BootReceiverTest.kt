package com.kent1ukr.glucochart.core.android.sync

import android.content.Intent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BootReceiverTest {

    @Test
    fun `starts updates after a reboot and after an app update`() {
        assertTrue(BootReceiver.startsUpdates(Intent.ACTION_BOOT_COMPLETED))
        assertTrue(BootReceiver.startsUpdates(Intent.ACTION_MY_PACKAGE_REPLACED))
    }

    @Test
    fun `ignores anything else`() {
        assertFalse(BootReceiver.startsUpdates(Intent.ACTION_PACKAGE_REPLACED)) // another app's update
        assertFalse(BootReceiver.startsUpdates("com.example.FAKE_BOOT"))
        assertFalse(BootReceiver.startsUpdates(null))
    }
}
