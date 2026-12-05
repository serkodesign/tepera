package com.serkodesign.tepera.util

/**
 * Коли можна просити оцінку (Play In-App Review). Чиста логіка без Android/Room — тестується без пристрою.
 *
 * Правила:
 * - не більше [MAX_ATTEMPTS] спроб за життя встановлення, між ними ≥ [MIN_DAYS_BETWEEN_ATTEMPTS] днів
 *   (Play сам квотує показ і не каже, чи вікно з'явилось — одна заглушена спроба не повинна закривати шанс назавжди);
 * - екран має бути спокійним (немає діалогу оновлення, карток-підказок і туру — [Input.calmHome]);
 * - минуло щонайменше [MIN_DAYS_WITH_APP] дні із застосунком. Умови про записи прибрано разом зі щоденником.
 */
object ReviewPolicy {
    const val MAX_ATTEMPTS = 2
    const val MIN_DAYS_BETWEEN_ATTEMPTS = 75
    const val MIN_DAYS_WITH_APP = 3

    private const val DAY_MS = 24L * 60 * 60 * 1000

    data class Input(
        val nowMillis: Long,
        val firstLaunchMillis: Long,
        val attempts: Int,
        val lastAttemptMillis: Long,
        val calmHome: Boolean
    )

    fun shouldRequest(input: Input): Boolean = with(input) {
        if (!calmHome) return false
        if (firstLaunchMillis == 0L) return false
        if (attempts >= MAX_ATTEMPTS) return false
        if (attempts > 0 && nowMillis - lastAttemptMillis < MIN_DAYS_BETWEEN_ATTEMPTS * DAY_MS) return false
        (nowMillis - firstLaunchMillis) / DAY_MS >= MIN_DAYS_WITH_APP
    }
}
