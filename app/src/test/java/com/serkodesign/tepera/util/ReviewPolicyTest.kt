package com.serkodesign.tepera.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewPolicyTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 1_000 * day

    private fun input(daysSinceFirst: Long = 20, attempts: Int = 0, daysSinceAttempt: Long = 0, calm: Boolean = true) =
        ReviewPolicy.Input(
            nowMillis = now,
            firstLaunchMillis = now - daysSinceFirst * day,
            attempts = attempts,
            lastAttemptMillis = if (attempts == 0) 0L else now - daysSinceAttempt * day,
            calmHome = calm
        )

    @Test fun after3Days() {
        assertFalse(ReviewPolicy.shouldRequest(input(daysSinceFirst = 2)))
        assertTrue(ReviewPolicy.shouldRequest(input(daysSinceFirst = 3)))
    }

    @Test fun notCalmHome_never() {
        assertFalse(ReviewPolicy.shouldRequest(input(calm = false)))
    }

    @Test fun secondAttempt_onlyAfterInterval_andNoThird() {
        assertFalse(ReviewPolicy.shouldRequest(input(attempts = 1, daysSinceAttempt = 74)))
        assertTrue(ReviewPolicy.shouldRequest(input(attempts = 1, daysSinceAttempt = 75)))
        assertFalse(ReviewPolicy.shouldRequest(input(attempts = 2, daysSinceAttempt = 365)))
    }

    @Test fun unknownFirstLaunch_never() {
        assertFalse(ReviewPolicy.shouldRequest(input().copy(firstLaunchMillis = 0L)))
    }
}
