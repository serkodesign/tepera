package com.serkodesign.tepera.domain.risk

import com.serkodesign.tepera.domain.risk.GateSuggestions.Session
import org.junit.Assert.assertEquals
import org.junit.Test

class GateSuggestionsTest {
    private val minute = 60_000L

    @Test
    fun quickReturnsAreOneOpenAndDaytimeIsIgnored() {
        val sessions = listOf(
            Session("shop", 0, 2 * minute),
            Session("shop", 2 * minute + 5_000, 3 * minute), // повернення за 5 с
            Session("shop", 10 * minute, 11 * minute),
            Session("shop", 100 * minute, 101 * minute) // не вечір
        )
        assertEquals(mapOf("shop" to 2), GateSuggestions.eveningOpens(sessions) { it < 60 * minute })
    }

    /** Відкрито вдень і тримається до вечора з короткою перервою: нового вечірнього відкриття не було. */
    @Test
    fun continuedDaytimeSessionIsNotAnEveningOpen() {
        val sessions = listOf(Session("game", 0, 10 * minute), Session("game", 10 * minute + 1_000, 20 * minute))
        assertEquals(emptyMap<String, Int>(), GateSuggestions.eveningOpens(sessions) { it >= 5 * minute })
    }

    @Test
    fun rankedSkipsFeedsMessengersAndRareApps() {
        val opens = mapOf(
            "feed" to 90, "org.telegram.messenger" to 80, "shop" to 12, "news" to 30, "rare" to GateSuggestions.MIN_OPENS - 1
        )
        assertEquals(listOf("news", "shop"), GateSuggestions.ranked(opens, skip = setOf("feed")))
    }
}
