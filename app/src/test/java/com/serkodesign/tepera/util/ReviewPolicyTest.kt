package com.serkodesign.tepera.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewPolicyTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 1_000 * day

    private fun input(
        daysSinceFirst: Long = 20,
        attempts: Int = 0,
        daysSinceAttempt: Long = 0,
        entries: Int = 10,
        saved: Boolean = true,
        calm: Boolean = true
    ) = ReviewPolicy.Input(
        nowMillis = now,
        firstLaunchMillis = now - daysSinceFirst * day,
        attempts = attempts,
        lastAttemptMillis = if (attempts == 0) 0L else now - daysSinceAttempt * day,
        entryCount = entries,
        savedEntryThisSession = saved,
        calmHome = calm
    )

    @Test fun noEntries_after3Days() {
        assertFalse(ReviewPolicy.shouldRequest(input(daysSinceFirst = 2, entries = 0, saved = false)))
        assertTrue(ReviewPolicy.shouldRequest(input(daysSinceFirst = 3, entries = 0, saved = false)))
    }

    @Test fun withEntries_needs14DaysAndFreshSave() {
        assertFalse(ReviewPolicy.shouldRequest(input(daysSinceFirst = 13, entries = 5)))
        assertFalse(ReviewPolicy.shouldRequest(input(daysSinceFirst = 14, entries = 5, saved = false)))
        assertTrue(ReviewPolicy.shouldRequest(input(daysSinceFirst = 14, entries = 5)))
    }

    @Test fun fewEntries_wait() {
        assertFalse(ReviewPolicy.shouldRequest(input(daysSinceFirst = 60, entries = 1)))
        assertFalse(ReviewPolicy.shouldRequest(input(daysSinceFirst = 60, entries = 4)))
    }

    @Test fun notCalmHome_never() {
        assertFalse(ReviewPolicy.shouldRequest(input(calm = false)))
        assertFalse(ReviewPolicy.shouldRequest(input(entries = 0, saved = false, calm = false)))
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
