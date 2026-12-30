package com.serkodesign.tepera.domain.risk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EdgeTimerMotionTest {
    private val times = 0L..EdgeTimerMotion.DURATION_MILLIS

    @Test fun `до початку нічого не видно`() {
        for (t in listOf(-EdgeTimerMotion.DELAY_MILLIS, 0L)) {
            assertEquals(0f, EdgeTimerMotion.width(t), 0f)
            assertEquals(0f, EdgeTimerMotion.length(t), 0f)
            assertEquals(0f, EdgeTimerMotion.content(t), 0f)
        }
    }

    @Test fun `наприкінці повний розмір без стрибка`() {
        val before = EdgeTimerMotion.DURATION_MILLIS - 1
        assertEquals(1f, EdgeTimerMotion.width(before), .01f)
        assertEquals(1f, EdgeTimerMotion.length(before), .01f)
        assertEquals(1f, EdgeTimerMotion.content(before), .05f)
        assertEquals(1f, EdgeTimerMotion.width(before + 1), 0f)
        assertEquals(1f, EdgeTimerMotion.length(before + 1), 0f)
    }

    @Test fun `пружина не виходить за межі вікна`() {
        val peak = times.maxOf { EdgeTimerMotion.width(it) }
        assertTrue("пік $peak", peak > 1.01f && peak < 1.05f)
    }

    @Test fun `довжина лише росте, а вміст з'являється останнім`() {
        times.zipWithNext { a, b -> assertTrue(EdgeTimerMotion.length(b) >= EdgeTimerMotion.length(a)) }
        times.filter { EdgeTimerMotion.length(it) < .85f }.forEach { assertEquals(0f, EdgeTimerMotion.content(it), 0f) }
    }
}
