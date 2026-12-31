package com.serkodesign.tepera.util

/**
 * Коли можна просити оцінку (Play In-App Review). Чиста логіка без Android/Room — тестується без пристрою.
 *
 * Правила:
 * - не більше [MAX_ATTEMPTS] спроб за життя встановлення, між ними ≥ [MIN_DAYS_BETWEEN_ATTEMPTS] днів
 *   (Play сам квотує показ і не каже, чи вікно з'явилось — одна заглушена спроба не повинна закривати шанс назавжди);
 * - екран має бути спокійним (немає діалогу оновлення, карток-підказок і туру — [Input.calmHome]);
 * - минула щонайменше [MIN_DAYS_WITH_APP] доба із застосунком. Умови про записи прибрано разом зі щоденником.
 * - разовий виняток (власник, 31.12.2026: набрати відгуки): якщо остання спроба була до [EXTRA_ATTEMPT_BEFORE], є наступна
 *   не чекає паузи й ліміту (у кого спроба була одна, це дострокова друга; у кого дві — третя). Після неї мітка вже новіша, тож діють звичайні правила.
 */
object ReviewPolicy {
    const val MAX_ATTEMPTS = 2
    const val MIN_DAYS_BETWEEN_ATTEMPTS = 75
    const val MIN_DAYS_WITH_APP = 1

    /** 31.12.2026 00:00 UTC. Має бути раніше за будь-яку спробу з цієї збірки, інакше вікно просили б знову й знову. */
    const val EXTRA_ATTEMPT_BEFORE = 1_798_675_200_000L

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
        val extraAttempt = attempts > 0 && lastAttemptMillis < EXTRA_ATTEMPT_BEFORE && nowMillis >= EXTRA_ATTEMPT_BEFORE
        if (!extraAttempt) {
            if (attempts >= MAX_ATTEMPTS) return false
            if (attempts > 0 && nowMillis - lastAttemptMillis < MIN_DAYS_BETWEEN_ATTEMPTS * DAY_MS) return false
        }
        (nowMillis - firstLaunchMillis) / DAY_MS >= MIN_DAYS_WITH_APP
    }
}
