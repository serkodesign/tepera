package com.serkodesign.tepera.domain.risk

import org.junit.Assert.assertEquals
import org.junit.Test

class SheetBlockersTest {
    private val ready = SheetConditions(consent = true, connected = true, sheetEnabled = true, feeds = 2, activeHour = true, observedHour = false)

    @Test
    fun nothingBlocksWhenEverythingIsReady() = assertEquals(emptyList<SheetBlocker>(), sheetBlockers(ready))

    @Test
    fun namesTheHourProblem() {
        assertEquals(listOf(SheetBlocker.NO_HOUR_NOW), sheetBlockers(ready.copy(activeHour = false)))
        assertEquals(listOf(SheetBlocker.HOUR_OBSERVING), sheetBlockers(ready.copy(activeHour = false, observedHour = true)))
    }

    @Test
    fun listsEveryReasonAtOnce() = assertEquals(
        listOf(SheetBlocker.NO_CONSENT, SheetBlocker.NOT_CONNECTED, SheetBlocker.SHEET_OFF, SheetBlocker.NO_FEEDS, SheetBlocker.NO_HOUR_NOW),
        sheetBlockers(SheetConditions(false, false, false, 0, false, false))
    )
}
