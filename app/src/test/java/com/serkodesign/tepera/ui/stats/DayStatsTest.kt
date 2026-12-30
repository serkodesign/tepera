package com.serkodesign.tepera.ui.stats

import com.serkodesign.tepera.data.local.entity.ActivityEntryEntity
import com.serkodesign.tepera.data.repository.GapCandidate
import com.serkodesign.tepera.util.offlineUnloggedMinutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DayStatsTest {

    private val midnight = 1_000_000_000_000L
    private val slot = 30 * 60_000L

    @Test
    fun median_handles_odd_even_and_empty() {
        assertNull(medianOf(emptyList()))
        assertEquals(3, medianOf(listOf(5, 1, 3)))
        assertEquals(3, medianOf(listOf(2, 4, 1, 5))) // (2 + 4) / 2
    }

    @Test
    fun slot_fill_is_proportional_to_online_minutes() {
        assertEquals(0f, onlineFillFraction(0), 0f)
        assertEquals(0.5f, onlineFillFraction(15), 0f)
        assertEquals(1f, onlineFillFraction(31), 0f)
    }

    @Test
    fun pause_only_fills_slots_without_online() {
        val online = IntArray(48).also { it[20] = 10 }
        // Пауза охоплює клітинки 19..22 (09:30-11:30): 20 — Online, решта — пауза.
        val gaps = listOf(GapCandidate(midnight + 19 * slot, 120))
        val timeline = buildDayTimeline(midnight, midnight, online, gaps)

        assertEquals(TimelineSlot.Pause, timeline[19])
        assertEquals(TimelineSlot.Online, timeline[20])
        assertEquals(TimelineSlot.Pause, timeline[22])
        assertEquals(TimelineSlot.Offline, timeline[23])
    }

    @Test
    fun without_online_data_unlogged_slots_stay_unknown() {
        val timeline = buildDayTimeline(midnight, midnight, IntArray(48), emptyList(), onlineKnown = false)
        assertEquals(TimelineSlot.Blank, timeline[5])
    }

    /** Перше розблокування о 07:16: хвилини до 07:30 лишаються на стрічці. */
    @Test
    fun online_in_the_slot_where_the_day_starts_is_kept() {
        val firstUse = midnight + 14 * slot + 16 * 60_000L
        val online = IntArray(48).also { it[13] = 5; it[14] = 13 }
        val timeline = buildDayTimeline(midnight, firstUse, online, emptyList(), nowMillis = midnight + 15 * slot - 60_000L)
        assertEquals(TimelineSlot.BeforeStart, timeline[13])
        assertEquals(TimelineSlot.Online, timeline[14])
        assertEquals(TimelineSlot.BeforeStart, timeline[15])
    }

    /** Екран «Сьогодні»: попереду ще нічого не було, це не «без телефону». */
    @Test
    fun slots_after_now_are_quiet() {
        val timeline = buildDayTimeline(midnight, midnight, IntArray(48), emptyList(), nowMillis = midnight + 20 * slot)
        assertEquals(TimelineSlot.Offline, timeline[19])
        assertEquals(TimelineSlot.BeforeStart, timeline[20])
    }

    @Test
    fun slots_before_first_use_are_before_start() {
        val timeline = buildDayTimeline(midnight, midnight + 10 * slot, IntArray(48), emptyList())
        assertEquals(TimelineSlot.BeforeStart, timeline[0])
        assertEquals(TimelineSlot.BeforeStart, timeline[9])
        assertEquals(TimelineSlot.Offline, timeline[12])
    }
}

class OfflineUnionTest {

    private val minute = 60_000L
    private val t0 = 1_000_000_000_000L

    private fun span(fromMin: Int, toMin: Int) =
        com.serkodesign.tepera.util.TimeSpan(t0 + fromMin * minute, t0 + toMin * minute)

    private fun entry(fromMin: Int, durationMin: Int) = com.serkodesign.tepera.data.local.entity.ActivityEntryEntity(
        categoryId = "c", startTime = t0 + fromMin * minute, durationMinutes = durationMin
    )

    @Test
    fun overlaps_between_online_and_entries_are_counted_once() {
        // Вікно 10 год. Online 0-60, записи 30-120 і 90-150: разом зайнято 0-150 (150 хв), а не 60+90+60 = 210.
        val offline = offlineUnloggedMinutes(
            windowStart = t0, windowEnd = t0 + 600 * minute,
            onlineIntervals = listOf(span(0, 60)),
            entries = listOf(entry(30, 90), entry(90, 60)),
            sleepWindows = emptyList()
        )
        assertEquals(600 - 150, offline)
    }

    @Test
    fun window_without_anything_is_all_offline_and_never_negative() {
        assertEquals(120, offlineUnloggedMinutes(t0, t0 + 120 * minute, emptyList(), emptyList(), emptyList()))
        assertEquals(0, offlineUnloggedMinutes(t0, t0 + 60 * minute, listOf(span(0, 60)), listOf(entry(0, 90)), emptyList()))
    }

    @Test
    fun merge_spans_joins_overlapping_and_touching() {
        val merged = com.serkodesign.tepera.util.mergeTimeSpans(listOf(span(50, 80), span(0, 30), span(30, 40), span(60, 70)))
        assertEquals(listOf(span(0, 40), span(50, 80)), merged)
    }
}
