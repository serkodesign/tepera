package com.serkodesign.tepera.domain.risk

/**
 * Рекомендовані для затримки: застосунки, які людина часто ВІДКРИВАЄ ввечері (затримка діє на відкриття, а не на тривалість).
 * Лише порядок у списку: додає застосунок тільки людина.
 */
object GateSuggestions {
    /** Рідше за це за всю переглянуту історію — випадковість, а не звичка. */
    const val MIN_OPENS = 5
    const val LIMIT = 5

    /** Повернення в той самий застосунок швидше за це — те саме відкриття (діалог дозволу, сповіщення, зміна активності). */
    const val SAME_OPEN_MILLIS = 60_000L

    /** Сеанс одного застосунку: [start]–[end] у мілісекундах. */
    data class Session(val packageName: String, val start: Long, val end: Long)

    /** Скільки разів кожен застосунок відкрито ввечері; [isEvening] — чи належить момент до вечірніх годин. */
    fun eveningOpens(sessions: List<Session>, isEvening: (Long) -> Boolean): Map<String, Int> {
        val lastEnd = HashMap<String, Long>()
        val opens = HashMap<String, Int>()
        for (s in sessions.sortedBy { it.start }) {
            val previous = lastEnd[s.packageName]
            if ((previous == null || s.start - previous >= SAME_OPEN_MILLIS) && isEvening(s.start)) opens.merge(s.packageName, 1, Int::plus)
            lastEnd[s.packageName] = maxOf(previous ?: s.end, s.end)
        }
        return opens
    }

    /** Найчастіші першими; [LIMIT] застосовує екран, коли відкине застосунки без іконки запуску й ті, що вже із затримкою. Без [skip] (стрічки, службові, виключені) і месенджерів. */
    fun ranked(opens: Map<String, Int>, skip: Set<String>): List<String> =
        opens.entries
            .filter { it.value >= MIN_OPENS && it.key !in skip && it.key !in FeedSuggestions.MESSENGERS }
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key }
}
