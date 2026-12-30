package com.serkodesign.tepera.ui.risk

import org.junit.Assert.assertEquals
import org.junit.Test

class TypicalOnlineTest {
    /** Ніч до 05:00 не входить в «Online сьогодні», тож і в «зазвичай» її нема. */
    @Test
    fun nightHoursAreNotCounted() {
        val hourly = List(24) { if (it < 5) 50 else 20 }
        assertEquals(0, typicalOnlineSoFar(hourly, 2, 3 * 60))
        assertEquals(25, typicalOnlineSoFar(hourly, 2, 7 * 60 + 30))
    }
}
