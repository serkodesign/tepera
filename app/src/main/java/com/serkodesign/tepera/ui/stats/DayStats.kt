package com.serkodesign.tepera.ui.stats

import com.serkodesign.tepera.data.local.entity.SleepWindowEntity
import com.serkodesign.tepera.util.SleepWindowCalculator


import com.serkodesign.tepera.data.repository.GapCandidate

/** Доба клітинками по 30 хв. */
const val DAILY_GRID_SLOT_COUNT = 48
private const val SLOT_MILLIS = 30 * 60_000L

/** Мінімум днів із даними, щоб "типовий день" узагалі показувався (менше — це не медіана, а випадковість). */
const val MIN_DAYS_FOR_TYPICAL = 3

/**
 * Клітинка хронології вчорашньої доби (Статистика → День). Окремий від віджетного [DailyGridSlot]
 * тип, бо тут є ще "Пауза" — виявлена пауза без телефону (FR-D.1), якої віджет не показує.
 */
sealed class TimelineSlot {
    /** Поза неспаним днем: до точки старту дня або у вікні сну (T-12) — нейтрально, не "порожнеча" й не офлайн. */
    data object BeforeStart : TimelineSlot()
    data object Online : TimelineSlot()
    /** День уже почався, а Online нема: нейтральна клітинка без назви. */
    data object Offline : TimelineSlot()
    /** Виявлена й не зайнята Online пауза без телефону. */
    data object Pause : TimelineSlot()
    /** Невідомо: нема доступу до статистики (Online не знаємо) або день не починався. */
    data object Blank : TimelineSlot()
}

/**
 * 48 клітинок по 30 хв від календарної півночі [dayStartMillis] за минулу добу. Пріоритет у межах клітинки:
 * Online > пауза без телефону > офлайн > невідомо. [firstUseMillis] — точка старту дня (`null`, коли в добі не було
 * жодного суттєвого розблокування): клітинки до неї — [TimelineSlot.BeforeStart]. [onlineKnown] — чи маємо Online
 * (доступ до статистики): лише тоді порожня клітинка після старту дня — [TimelineSlot.Offline]. [nowMillis] — для доби, що
 * ще триває: клітинки попереду так само тихі, як до старту дня.
 */
fun buildDayTimeline(
    dayStartMillis: Long,
    firstUseMillis: Long?,
    onlineMinutesPerSlot: IntArray,
    gaps: List<GapCandidate>,
    onlineKnown: Boolean = true,
    sleepWindows: List<SleepWindowEntity> = emptyList(),
    nowMillis: Long = Long.MAX_VALUE
): List<TimelineSlot> = List(DAILY_GRID_SLOT_COUNT) { index ->
    val mid = dayStartMillis + index * SLOT_MILLIS + SLOT_MILLIS / 2
    val start = firstUseMillis ?: dayStartMillis
    when {
        // День міг початись усередині клітинки: для Online дивимось на її кінець, інакше перші хвилини зникли б зі стрічки.
        onlineMinutesPerSlot.getOrElse(index) { 0 } > 0 && mid + SLOT_MILLIS / 2 > start -> TimelineSlot.Online
        mid < start -> TimelineSlot.BeforeStart
        mid >= nowMillis -> TimelineSlot.BeforeStart
        // Порожня клітинка у вікні сну — це сон, а не офлайн.
        SleepWindowCalculator.isInsideWindow(sleepWindows, mid) -> TimelineSlot.BeforeStart
        gaps.any { mid >= it.startTime && mid < it.startTime + it.durationMinutes * 60_000L } -> TimelineSlot.Pause
        onlineKnown && firstUseMillis != null -> TimelineSlot.Offline
        else -> TimelineSlot.Blank
    }
}

/** Яку частку висоти клітинки заповнює Online: [minutes] із 30 хв слоту. */
fun onlineFillFraction(minutes: Int): Float = (minutes / 30f).coerceIn(0f, 1f)

/** Медіана (для парної кількості — середнє двох центральних); `null` для порожнього списку. */
fun medianOf(values: List<Int>): Int? {
    if (values.isEmpty()) return null
    val sorted = values.sorted()
    val mid = sorted.size / 2
    return if (sorted.size % 2 == 0) (sorted[mid - 1] + sorted[mid]) / 2 else sorted[mid]
}

/** Підсумок вчорашніх пауз: кількість і найдовша. */
data class PauseSummary(val count: Int, val longest: GapCandidate)

/** Online вчора проти власної типової доби — лише з власною історією, ніколи з "нормою" (FR-P.5). */
data class OnlineComparison(val yesterdayMinutes: Int, val typicalMinutes: Int, val daysCount: Int)

data class DayDetailsUiState(
    /** Календарна північ вчорашньої доби. */
    val dayStartMillis: Long = 0L,
    val timeline: List<TimelineSlot> = List(DAILY_GRID_SLOT_COUNT) { TimelineSlot.Blank },
    val pauses: PauseSummary? = null,
    /** Online-хвилини кожного з 48 слотів: клітинка стрічки заповнюється пропорційно, а не повністю. */
    val onlineBySlot: List<Int> = emptyList(),
    /** Сума тривалостей пауз доби (не кількість клітинок × 30 хв). */
    val pauseMinutes: Int = 0,
    val comparison: OnlineComparison? = null,
    /**
     * Точні Online-хвилини доби (ті самі, що "Online вчора" й Digital Wellbeing). Кількість клітинок для цього не годиться:
     * клітинка = "Online", якщо в ній була бодай хвилина, тож клітинки × 30 хв завищували час у рази.
     */
    val onlineMinutes: Int? = null,
    /** Точка старту дня вчора; `null` — жодного суттєвого розблокування. */
    val firstUseMillis: Long? = null,
    val lastUseMillis: Long? = null,
    /** `null` — нема доступу або API < 28 (не "0", той був би хибним фактом). */
    val unlockCount: Int? = null
) {
    /** Є що показати в хронології: хоч одна клітинка з даними. */
    val hasTimelineData: Boolean
        get() = timeline.any { it !is TimelineSlot.Blank && it !is TimelineSlot.BeforeStart }
}
