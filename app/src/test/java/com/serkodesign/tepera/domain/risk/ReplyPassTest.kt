package com.serkodesign.tepera.domain.risk

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReplyPassTest {
    private val zone = ZoneId.of("Europe/Kiev")
    private fun at(day: Int, h: Int, m: Int) = LocalDateTime.of(2026, 12, day, h, m).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun threePerWindowThenNone() {
        val now = at(26, 22, 45)
        val end = at(27, 0, 10)
        var u = ReplyPass.Usage()
        assertEquals(3, ReplyPass.left(u, now))
        repeat(3) { u = ReplyPass.take(u, now, end) }
        assertEquals(0, ReplyPass.left(u, now))
        assertEquals(end, u.untilMillis)
    }

    @Test
    fun resetsWhenTheWindowEnds() {
        val end = at(27, 0, 10)
        var u = ReplyPass.Usage()
        repeat(3) { u = ReplyPass.take(u, at(26, 22, 45), end) }
        assertEquals(0, ReplyPass.left(u, end - 1))
        assertEquals(3, ReplyPass.left(u, end))
        assertEquals(1, ReplyPass.take(u, end, at(28, 0, 10)).used)
    }

    @Test
    fun earlyExitReturnsThePassButNotForever() {
        val now = at(26, 23, 0)
        val end = at(27, 0, 10)
        var u = ReplyPass.Usage()
        repeat(ReplyPass.MAX_REFUNDS) {
            u = ReplyPass.refund(ReplyPass.take(u, now, end), now)!!
            assertEquals(3, ReplyPass.left(u, now))
        }
        u = ReplyPass.take(u, now, end)
        assertNull(ReplyPass.refund(u, now))
        assertEquals(2, ReplyPass.left(u, now))
    }

    @Test
    fun quickReturnCountsAgain() {
        val now = at(26, 23, 0)
        val u = ReplyPass.refund(ReplyPass.take(ReplyPass.Usage(), now, at(27, 0, 10)), now)!!
        val back = ReplyPass.undoRefund(u, now)
        assertEquals(1, back.used)
        assertEquals(0, back.refunds)
    }

    @Test
    fun nothingToRefund() = assertNull(ReplyPass.refund(ReplyPass.Usage(), at(26, 23, 0)))

    @Test
    fun windowEndCrossesMidnight() {
        assertEquals(at(27, 0, 10), ReplyPass.windowEndMillis(at(26, 22, 45), 10, zone))
        assertEquals(at(27, 0, 10), ReplyPass.windowEndMillis(at(27, 0, 5), 10, zone))
        assertEquals(at(26, 14, 0), ReplyPass.windowEndMillis(at(26, 13, 0), 14 * 60, zone))
        assertEquals(at(27, 0, 0), ReplyPass.windowEndMillis(at(26, 23, 0), 24 * 60, zone))
    }
}
