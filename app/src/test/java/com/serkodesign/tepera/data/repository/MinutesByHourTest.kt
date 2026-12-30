package com.serkodesign.tepera.data.repository

import com.serkodesign.tepera.util.TimeSpan
import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class MinutesByHourTest {
    private val tenOClock = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 28, 10, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
    private fun at(seconds: Int) = tenOClock + seconds * 1000L

    /** 20 відкриттів по 1 хв 30 с — це 30 хв, а не 20. */
    @Test
    fun shortSessionsKeepTheirSeconds() {
        val hours = minutesByHour(List(20) { TimeSpan(at(it * 120), at(it * 120 + 90)) })
        assertEquals(30, hours[10])
        assertEquals(30, hours.sum())
    }

    @Test
    fun sessionIsSplitAtTheHour() {
        val hours = minutesByHour(listOf(TimeSpan(at(50 * 60), at(75 * 60))))
        assertEquals(10, hours[10])
        assertEquals(15, hours[11])
    }

    @Test
    fun nothingGivesZeros() = assertEquals(List(24) { 0 }, minutesByHour(emptyList()))
}
