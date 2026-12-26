package com.serkodesign.tepera.domain.risk

import java.time.Instant
import java.time.ZoneId

/**
 * «Треба відповісти на повідомлення»: коротке відкриття стрічки без задачки. Менше тертя — менше часу: [LENGTH_MILLIS],
 * одна додаткова хвилина, [PER_WINDOW] разів на годину скролінгу. Вихід раніше строку відкриття повертає, але не більше
 * [MAX_REFUNDS] разів, інакше «зайшов на хвилину — вийшов» стало б необмеженим обходом задачок.
 */
object ReplyPass {
    const val PER_WINDOW = 3
    const val MAX_REFUNDS = 3
    const val MINUTES = 2
    const val LENGTH_MILLIS = MINUTES * 60_000L
    const val EXTRA_MILLIS = 60_000L

    /** Скільки перерване відкриття чекає на повернення; далі воно закінчене, і стрічка знову показує лист. */
    const val HELD_MILLIS = 30_000L

    /** [untilMillis] — кінець години скролінгу, до якої належить рахунок; після нього все починається спочатку. */
    data class Usage(val used: Int = 0, val refunds: Int = 0, val untilMillis: Long = 0L)

    fun current(usage: Usage, nowMillis: Long): Usage = if (nowMillis >= usage.untilMillis) Usage() else usage

    fun left(usage: Usage, nowMillis: Long): Int = (PER_WINDOW - current(usage, nowMillis).used).coerceAtLeast(0)

    fun take(usage: Usage, nowMillis: Long, windowEndMillis: Long): Usage {
        val c = current(usage, nowMillis)
        return c.copy(used = c.used + 1, untilMillis = if (c.untilMillis == 0L) windowEndMillis else c.untilMillis)
    }

    /** `null` — повертати нічого або ліміт повернень вичерпано. */
    fun refund(usage: Usage, nowMillis: Long): Usage? {
        val c = current(usage, nowMillis)
        return if (c.used == 0 || c.refunds >= MAX_REFUNDS) null else c.copy(used = c.used - 1, refunds = c.refunds + 1)
    }

    /** Людина повернулась у те саме відкриття одразу після виходу: повернене знову рахується. */
    fun undoRefund(usage: Usage, nowMillis: Long): Usage {
        val c = current(usage, nowMillis)
        return if (c.refunds == 0) c else c.copy(used = c.used + 1, refunds = c.refunds - 1)
    }

    /** Найближчий кінець години скролінгу [endMinute] (хвилина доби; година може переходити через північ). */
    fun windowEndMillis(nowMillis: Long, endMinute: Int, zone: ZoneId): Long {
        val now = Instant.ofEpochMilli(nowMillis).atZone(zone)
        val m = ((endMinute % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        val today = now.toLocalDate().atTime(m / 60, m % 60).atZone(zone)
        return (if (today.isAfter(now)) today else now.toLocalDate().plusDays(1).atTime(m / 60, m % 60).atZone(zone)).toInstant().toEpochMilli()
    }

    private const val MINUTES_PER_DAY = 24 * 60
}
