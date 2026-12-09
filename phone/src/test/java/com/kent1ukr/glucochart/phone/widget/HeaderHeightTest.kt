package com.kent1ukr.glucochart.phone.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeaderHeightTest {

    @Test
    fun `default font leaves more than the old fixed 100 dp for the header`() {
        assertEquals(109.4f, headerHeightDp(fontScale = 1f, hasName = true), 0.5f)
    }

    @Test
    fun `header grows with the system font size`() {
        assertTrue(headerHeightDp(1.3f, hasName = true) > headerHeightDp(1f, hasName = true) + 20f)
    }

    @Test
    fun `no name means one line less`() {
        assertEquals(13 * 1.32f, headerHeightDp(1f, true) - headerHeightDp(1f, false), 0.01f)
    }
}
