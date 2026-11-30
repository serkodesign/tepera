package com.serkodesign.tepera.util

import android.app.Activity
import android.util.Log
import com.google.android.play.core.review.ReviewManagerFactory
import com.serkodesign.tepera.data.local.SettingsStore
import com.serkodesign.tepera.data.repository.ActivityRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

/**
 * Запит оцінки через Google Play In-App Review — системне вікно "оцініть застосунок" поверх Home,
 * без виходу з Tepera. Умови — у [ReviewPolicy] (до 2 спроб, рідко, лише коли Home спокійний).
 *
 * Спроба фіксується ПІСЛЯ успішного `requestReviewFlow()` і ДО запуску: API не повідомляє, чи вікно справді
 * з'явилось (Play квотує показ). Для збірок поза Google Play (sideload, debug) `requestReviewFlow` падає —
 * спроба тоді не витрачається. Пункт "Оцінити застосунок" в Налаштуваннях лишається прямим посиланням у
 * Play ([PlayStore.openListing]) — це явна дія людини, не контекстний запит.
 */
object ReviewPrompt {
    private const val TAG = "ReviewPrompt"

    suspend fun maybeRequest(
        activity: Activity,
        settingsStore: SettingsStore,
        activityRepository: ActivityRepository,
        calmHome: Boolean
    ) {
        if (!calmHome) return
        val input = ReviewPolicy.Input(
            nowMillis = System.currentTimeMillis(),
            firstLaunchMillis = settingsStore.firstLaunchMillis.first(),
            attempts = settingsStore.reviewPromptAttempts.first(),
            lastAttemptMillis = settingsStore.reviewPromptShownAt.first(),
            entryCount = activityRepository.countEntries(),
            savedEntryThisSession = EntrySavedSignal.savedThisSession,
            calmHome = calmHome
        )
        if (!ReviewPolicy.shouldRequest(input)) return

        val manager = ReviewManagerFactory.create(activity)
        val info = runCatching { manager.requestReviewFlow().await() }
            .onFailure { Log.w(TAG, "requestReviewFlow failed", it) }
            .getOrNull() ?: return
        settingsStore.recordReviewPromptAttempt(input.nowMillis)
        runCatching { manager.launchReviewFlow(activity, info).await() }
            .onFailure { Log.w(TAG, "launchReviewFlow failed", it) }
    }
}
