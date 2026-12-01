package com.serkodesign.tepera.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.serkodesign.tepera.MainActivity
import com.serkodesign.tepera.R
import com.serkodesign.tepera.TeperaApp
import com.serkodesign.tepera.analytics.track
import com.serkodesign.tepera.util.GateAccessibility
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val UNIQUE_WORK_NAME = "day2_reminder"
private const val NOTIFICATION_ID = 4412

/** Раніше за стільки годин від «зараз» нагадування не планується (інакше потрапило б на той самий вечір, не на 2-й день). */
private const val MIN_DELAY_HOURS = 6L

/** За скільки хвилин до початку години приходить нагадування. */
private const val LEAD_MINUTES = 15

/**
 * Онбординг, пункт «канал повернення»: ОДНЕ тихе нагадування наступного дня за 15 хв до години, яку людина обрала
 * в онбордингу. Не повторюється й не планує наступних. Тільки там, де службу доступності не ввімкнено: коли вона
 * працює, лист поверх стрічки сам нагадує у потрібну мить, і сповіщення лише дублювало б його (рішення власника
 * 30.10.2026 про вимкнені нагадування перед годиною стосується саме цього дублювання). Текст статичний.
 */
class Day2ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        if (GateAccessibility.isEnabled(ctx)) return Result.success()
        if (!WeeklySummaryWorker.canNotify(ctx)) return Result.success()
        val app = ctx as TeperaApp
        // Нагадування має повертати людину; якщо вона вже відкривала застосунок сьогодні, воно зайве.
        val startOfToday = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (app.settingsStore.lastOpenMillis.first() >= startOfToday) return Result.success()
        val window = app.riskWindowRepository.getAll().firstOrNull { it.isManual && !it.isUserDisabled } ?: return Result.success()
        notifyNow(ctx, window.startMinute, window.endMinute)
        return Result.success()
    }

    companion object {
        private const val PREFS = "day2_reminder"
        private const val KEY_SCHEDULED = "scheduled"

        /** Лише для нових користувачів: пізніше за стільки діб після встановлення «нагадування наступного дня» вже не має сенсу. */
        private const val NEW_USER_DAYS = 7L

        /**
         * Планує нагадування рівно один раз за життя встановлення, і лише для нового користувача: першу годину можна додати
         * в онбордингу, на екрані «Інший час» чи пізніше на Головній. Повторні виклики нічого не роблять.
         */
        fun scheduleOnce(context: Context, startMinute: Int) {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            if (prefs.getBoolean(KEY_SCHEDULED, false)) return
            val installedAt = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime }.getOrDefault(0L)
            if (System.currentTimeMillis() - installedAt > TimeUnit.DAYS.toMillis(NEW_USER_DAYS)) return
            prefs.edit().putBoolean(KEY_SCHEDULED, true).apply()
            schedule(context, startMinute)
        }

        /** Планує нагадування на завтра; повторний виклик замінює попереднє (остання обрана година). */
        fun schedule(context: Context, startMinute: Int, now: LocalDateTime = LocalDateTime.now()) {
            val zone = ZoneId.systemDefault()
            val delayMillis = delayMillis(now, startMinute, zone)
            val request = OneTimeWorkRequestBuilder<Day2ReminderWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        }

        /** Чиста арифметика (тестується без пристрою): завтра о (початок − 15 хв), але не раніше ніж через [MIN_DELAY_HOURS] год. */
        internal fun delayMillis(now: LocalDateTime, startMinute: Int, zone: ZoneId): Long {
            val fireMinute = (startMinute - LEAD_MINUTES).coerceAtLeast(0)
            var fireAt = LocalDate.from(now).plusDays(1).atStartOfDay().plusMinutes(fireMinute.toLong())
            if (fireAt.isBefore(now.plusHours(MIN_DELAY_HOURS))) fireAt = fireAt.plusDays(1)
            val from = now.atZone(zone).toInstant().toEpochMilli()
            val to = fireAt.atZone(zone).toInstant().toEpochMilli()
            return (to - from).coerceAtLeast(0)
        }

        private fun notifyNow(context: Context, startMinute: Int, endMinute: Int) {
            NudgeChannel.create(context)
            val open = PendingIntent.getActivity(
                context, NOTIFICATION_ID,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val time = String.format(
                Locale.ROOT, "%02d:%02d – %02d:%02d",
                startMinute / 60 % 24, startMinute % 60, endMinute / 60 % 24, endMinute % 60
            )
            val notification = NotificationCompat.Builder(context, NudgeChannel.ID)
                .setSmallIcon(R.drawable.ic_notification_summary)
                .setContentTitle(context.getString(R.string.v3_day2_title))
                .setContentText(context.getString(R.string.v3_day2_body, time))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setSilent(true)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            try {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
                context.track(com.serkodesign.tepera.analytics.AnalyticsEvent.Day2ReminderShown)
            } catch (e: SecurityException) {
                // Дозвіл відкликали між перевіркою й відправкою.
            }
        }
    }
}
