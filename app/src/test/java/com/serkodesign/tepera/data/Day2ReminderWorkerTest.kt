package com.serkodesign.tepera.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.concurrent.TimeUnit

class Day2ReminderWorkerTest {
    private val zone = ZoneOffset.UTC
    private fun minutes(delayMillis: Long) = TimeUnit.MILLISECONDS.toMinutes(delayMillis)

    @Test
    fun `daytime onboarding fires tomorrow 15 minutes before the hour`() {
        // 10:00 → завтра 18:45 = 32 год 45 хв
        val delay = Day2ReminderWorker.delayMillis(LocalDateTime.of(2026, 12, 1, 10, 0), 19 * 60, zone)
        assertEquals(32 * 60 + 45L, minutes(delay))
    }

    @Test
    fun `late evening onboarding for a morning hour fires next morning`() {
        // 22:00 → завтра 06:45 = 8 год 45 хв (більше мінімуму)
        val delay = Day2ReminderWorker.delayMillis(LocalDateTime.of(2026, 12, 1, 22, 0), 7 * 60, zone)
        assertEquals(8 * 60 + 45L, minutes(delay))
    }

    @Test
    fun `too soon is pushed one more day`() {
        // 23:30, година 00:10: завтра 00:00 вже за 30 хв (< 6 год) → ще на добу далі = 24 год 30 хв
        val delay = Day2ReminderWorker.delayMillis(LocalDateTime.of(2026, 12, 1, 23, 30), 10, zone)
        assertEquals(24 * 60 + 30L, minutes(delay))
    }
}
