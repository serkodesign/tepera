package com.serkodesign.tepera.util

/**
 * Коли можна просити оцінку (Play In-App Review). Чиста логіка без Android/Room — тестується без пристрою.
 *
 * Правила:
 * - не більше [MAX_ATTEMPTS] спроб за життя встановлення, між ними ≥ [MIN_DAYS_BETWEEN_ATTEMPTS] днів
 *   (Play сам квотує показ і не каже, чи вікно з'явилось — одна заглушена спроба не повинна закривати шанс назавжди);
 * - Home має бути спокійним (немає діалогу оновлення й карток, що можуть зачепити — [Input.calmHome]);
 * - людина нічого не додавала (0 записів і таймерів): достатньо [DAYS_NO_ENTRIES] днів із застосунком;
 * - людина користується записами: потрібно ≥ [MIN_ENTRIES] записів, ≥ [DAYS_WITH_ENTRIES] днів і позитивний момент —
 *   запис щойно збережено в цій сесії ([Input.savedEntryThisSession]);
 * - 1…[MIN_ENTRIES]-1 записів: ще замало сигналу, чекаємо.
 */
object ReviewPolicy {
    const val MAX_ATTEMPTS = 2
    const val MIN_DAYS_BETWEEN_ATTEMPTS = 75
    const val DAYS_NO_ENTRIES = 3
    const val DAYS_WITH_ENTRIES = 14
    const val MIN_ENTRIES = 5

    private const val DAY_MS = 24L * 60 * 60 * 1000

    data class Input(
        val nowMillis: Long,
        val firstLaunchMillis: Long,
        val attempts: Int,
        val lastAttemptMillis: Long,
        val entryCount: Int,
        val savedEntryThisSession: Boolean,
        val calmHome: Boolean
    )

    fun shouldRequest(input: Input): Boolean = with(input) {
        if (!calmHome) return false
        if (firstLaunchMillis == 0L) return false
        if (attempts >= MAX_ATTEMPTS) return false
        if (attempts > 0 && nowMillis - lastAttemptMillis < MIN_DAYS_BETWEEN_ATTEMPTS * DAY_MS) return false
        val daysSinceFirstLaunch = (nowMillis - firstLaunchMillis) / DAY_MS
        when {
            entryCount == 0 -> daysSinceFirstLaunch >= DAYS_NO_ENTRIES
            entryCount >= MIN_ENTRIES -> daysSinceFirstLaunch >= DAYS_WITH_ENTRIES && savedEntryThisSession
            else -> false
        }
    }
}
