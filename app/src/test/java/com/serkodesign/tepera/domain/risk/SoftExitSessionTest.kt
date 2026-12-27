package com.serkodesign.tepera.domain.risk

import com.serkodesign.tepera.domain.risk.SoftExitSession.More
import com.serkodesign.tepera.domain.risk.SoftExitSession.Move
import com.serkodesign.tepera.domain.risk.SoftExitSession.Reminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoftExitSessionTest {
    private val t0 = 1_800_000_000_000L
    private val sec = 1_000L
    private val min = 60_000L
    private val feed = "com.instagram.android"
    private val own = "com.serkodesign.tepera"

    private fun regular() = SoftExitSession.start(feed, "Instagram", "", t0, reply = false)
    private fun reply() = SoftExitSession.start(feed, "Instagram", "", t0, reply = true)

    // --- Звичайні «5 хв» ---

    @Test
    fun regularSessionLastsFiveMinutes() {
        val s = regular()
        assertEquals(t0 + 5 * min, s.deadline)
        assertEquals(Reminder.REGULAR, s.reminder)
        assertEquals(5, s.plannedMinutes)
        assertFalse(s.canRefund(t0 + min))
    }

    @Test
    fun regularMoreEscalates() {
        val s = regular()
        assertEquals(More.Extend, s.more(true))
        s.extend(t0 + 5 * min)
        assertEquals(t0 + 10 * min, s.deadline)
        assertEquals(10, s.plannedMinutes)
        assertEquals(More.Confirm, s.more(true))
        s.extend(t0 + 10 * min)
        assertEquals(More.Puzzles(1), s.more(true))
        repeat(3) { s.extend(t0 + 15 * min) }
        assertEquals(More.Puzzles(2), s.more(true))
    }

    @Test
    fun withoutPuzzlesRegularMoreKeepsAskingToConfirm() {
        val s = regular()
        repeat(6) { s.extend(t0) }
        assertEquals(More.Confirm, s.more(false))
    }

    // --- «Треба відповісти на повідомлення» ---

    @Test
    fun replyGoesThroughMinuteThenPuzzleThenRegular() {
        val s = reply()
        assertEquals(t0 + 2 * min, s.deadline)
        assertEquals(Reminder.REPLY_FIRST, s.reminder)
        assertEquals(More.ReplyMinute, s.more(true))

        s.addReplyMinute(t0 + 2 * min)
        assertEquals(t0 + 3 * min, s.deadline)
        assertEquals(Reminder.REPLY_LAST, s.reminder)
        assertEquals(3, s.plannedMinutes)
        assertEquals(More.Puzzles(1), s.more(true))

        val solvedAt = t0 + 4 * min
        s.becomeRegular(solvedAt)
        assertEquals(Reminder.REGULAR, s.reminder)
        assertEquals(solvedAt + 5 * min, s.deadline)
        assertEquals(5, s.plannedMinutes)
        assertEquals(5, s.minutesSinceStart(s.deadline))
        // Далі — та сама послідовність, що у звичайної сесії.
        assertEquals(More.Extend, s.more(true))
    }

    @Test
    fun replyWithPuzzlesOffContinuesAsRegular() {
        val s = reply().apply { addReplyMinute(t0 + 2 * min) }
        assertEquals(More.BecomeRegular, s.more(false))
    }

    @Test
    fun onlyOneExtraMinuteEvenIfTheReminderIsIgnored() {
        val s = reply()
        s.ignoreReplyReminder()
        assertEquals(t0 + 2 * min, s.deadline)
        assertEquals(Reminder.REPLY_LAST, s.reminder)
        assertEquals(More.Puzzles(1), s.more(true))
    }

    @Test
    fun refundOnlyBeforeTheDeadlineAndOnce() {
        val s = reply()
        assertTrue(s.canRefund(t0 + 2 * min - 1))
        assertFalse(s.canRefund(t0 + 2 * min))
        s.refunded = true
        assertFalse(s.canRefund(t0 + min))
        assertFalse(reply().apply { addReplyMinute(t0 + min) }.canRefund(t0 + min + sec))
    }

    // --- Вихід і повернення ---

    @Test
    fun anotherAppSuspendsButNotDuringTheFirstSeconds() {
        val s = reply()
        assertEquals(Move.KEEP, s.onForeground("com.other", true, false, t0 + 3 * sec))
        assertEquals(Move.SUSPEND, s.onForeground("com.other", true, false, t0 + 5 * sec))
        assertEquals(Move.KEEP, s.onForeground(feed, true, false, t0 + 5 * sec))
        assertEquals(Move.KEEP, s.onForeground("com.other", false, false, t0 + 5 * sec))
    }

    @Test
    fun sharedCountMovesIntoAnotherFeed() {
        assertEquals(Move.SWITCH_FEED, regular().onForeground("com.zhiliaoapp.musically", true, true, t0 + min))
    }

    @Test
    fun quickExitInTheFirstSecondsIsNoticedLater() {
        for (s in listOf(reply(), regular())) {
            assertTrue(s.leftDuringStart("com.launcher", own, false, realScreen = true))
            assertFalse(s.leftDuringStart(feed, own, false, realScreen = true))
            assertFalse(s.leftDuringStart(own, own, false, realScreen = true))
            assertFalse(s.leftDuringStart(null, own, false, realScreen = false))
            assertFalse(s.leftDuringStart("com.zhiliaoapp.musically", own, true, realScreen = true))
        }
    }

    /** Знахідка рев'ю 26.12.2026: вибір фото в перші секунди переривав сесію, і стрічка лишалась без таймера й листа. */
    @Test
    fun systemPickerInTheFirstSecondsIsNotAnExit() {
        assertFalse(reply().leftDuringStart("com.android.providers.media.module", own, false, realScreen = false))
    }

    @Test
    fun graceEndsExactlyAtFourSeconds() {
        val s = reply()
        assertTrue(s.justStarted(t0 + 4 * sec - 1))
        assertFalse(s.justStarted(t0 + 4 * sec))
    }

    @Test
    fun suspendedReplyWaitsThirtySecondsRegularTenMinutes() {
        val left = t0 + min
        fun expired(reply: Boolean, after: Long) = SoftExitSession.isHeldExpired(reply, left, t0 + 2 * min, left + after)
        assertFalse(expired(true, 30 * sec))
        assertTrue(expired(true, 30 * sec + 1))
        assertFalse(expired(false, 10 * min))
        assertTrue(expired(false, 10 * min + 1))
    }

    /** Знахідка рев'ю 26.12.2026: служба перезапустилась, поки на екрані плашка чи задачка, — сесія губилась. */
    @Test
    fun runningReplySurvivesServiceRestartWhileReminderIsShown() {
        val deadline = t0 + 2 * min
        assertFalse(SoftExitSession.isHeldExpired(reply = true, suspendedAt = 0L, deadline = deadline, nowMillis = deadline + 3 * min))
        assertTrue(SoftExitSession.isHeldExpired(reply = true, suspendedAt = 0L, deadline = deadline, nowMillis = deadline + 11 * min))
    }

    /** Знахідка рев'ю 26.12.2026: тост казав «12:05 із 5 хв», хоча в стрічці було 3 хв. */
    @Test
    fun breaksAreNotCountedAsTimeInTheFeed() {
        val s = regular()
        val left = t0 + 3 * min
        val back = left + 9 * min
        s.awayMillis = SoftExitSession.awayAfterReturn(0L, left, back)
        assertEquals(3 * min + 5 * sec, s.inFeedMillis(back + 5 * sec))
        // Плашка каже, скільки минуло від старту: інакше незрозуміло, чому «5 хв» уже скінчились.
        assertEquals(12, s.minutesSinceStart(back + 5 * sec))
        assertEquals(9 * min, SoftExitSession.awayAfterReturn(9 * min, 0L, back))
        s.becomeRegular(back)
        assertEquals(min, s.inFeedMillis(back + min))
    }

    /** Знахідка рев'ю 26.12.2026: вихід із задачки в інший застосунок клав плашку поверх нього. */
    @Test
    fun puzzleResultRevivesOnlyASessionLostByTheService() {
        assertTrue(SoftExitSession.resumesAfterPuzzle(suspendedAt = 0L, closedWithoutAnswer = false))
        assertFalse(SoftExitSession.resumesAfterPuzzle(suspendedAt = 0L, closedWithoutAnswer = true))
        assertFalse(SoftExitSession.resumesAfterPuzzle(suspendedAt = t0, closedWithoutAnswer = false))
    }

    @Test
    fun replyCountdownStandsStillWhileAway() {
        val s = reply()
        val left = t0 + min
        val back = left + 20 * sec
        s.awayMillis = SoftExitSession.awayAfterReturn(0L, left, back)
        assertTrue(s.pauseCountdown(left, back))
        assertEquals(t0 + 2 * min + 20 * sec, s.deadline)
        assertEquals(1, s.minutesSinceStart(back))
    }

    @Test
    fun pauseLeavesExpiredAndRegularDeadlinesAlone() {
        assertFalse(reply().pauseCountdown(t0 + 3 * min, t0 + 4 * min))
        assertFalse(reply().pauseCountdown(0L, t0 + min))
        assertFalse(regular().pauseCountdown(t0 + min, t0 + 2 * min))
    }

    // --- Таймер на краю ---

    @Test
    fun timerUnfoldsAtTheStartAndTheEnd() {
        assertTrue(EdgeTimerRules.isExpanded(0L, 120 * sec))
        assertFalse(EdgeTimerRules.isExpanded(4 * sec, 116 * sec))
        assertFalse(EdgeTimerRules.isExpanded(99 * sec, 20 * sec + 1))
        assertTrue(EdgeTimerRules.isExpanded(100 * sec, 20 * sec))
    }

    @Test
    fun timerDotsAndLabel() {
        assertEquals(8, EdgeTimerRules.litDots(120 * sec))
        assertEquals(7, EdgeTimerRules.litDots(105 * sec))
        assertEquals(1, EdgeTimerRules.litDots(1L))
        assertEquals(0, EdgeTimerRules.litDots(0L))
        assertEquals("2:00", EdgeTimerRules.label(120 * sec))
        assertEquals("1:05", EdgeTimerRules.label(64 * sec + 1))
        assertEquals("0:00", EdgeTimerRules.label(-5L))
        assertEquals("1:04", EdgeTimerRules.elapsed(64 * sec + 999))
        assertEquals("12:00", EdgeTimerRules.elapsed(12 * min))
    }
}
