package com.serkodesign.tepera.data.repository

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import com.serkodesign.tepera.data.local.dao.ExcludedAppDao
import com.serkodesign.tepera.domain.risk.FeedSuggestions
import com.serkodesign.tepera.domain.risk.GateSuggestions
import com.serkodesign.tepera.util.foregroundSessionsByPackage
import com.serkodesign.tepera.util.queryEventsOrNull
import com.serkodesign.tepera.util.systemExclusionPackages
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Рекомендовані для затримки ([GateSuggestions]) із системної історії за [HISTORY_DAYS] днів. Нічого не вмикає й не зберігає.
 * Не пропонує: обрані стрічки (для них є підказка), месенджери, виключені людиною застосунки, телефон, SMS, годинник, камеру й
 * налаштування — затримка там лише заважала б.
 */
class GateSuggestionProvider(
    private val context: Context,
    private val feedAppRepository: FeedAppRepository,
    private val excludedAppDao: ExcludedAppDao
) {
    /** `null` — система не віддала історію (збій або нема доступу). */
    suspend fun suggest(): List<String>? = withContext(Dispatchers.IO) {
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val skip = systemExclusionPackages(context) + everydayTools() + feedAppRepository.packages() + excludedAppDao.getExcludedPackageNames()
        val sessions = mutableListOf<GateSuggestions.Session>()
        try {
            // По добі, як у FeedSuggestionProvider: загублена подія «у фон» не розтягується на кілька днів.
            var day = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().minusDays(HISTORY_DAYS)
            while (true) {
                val from = day.atStartOfDay(zone).toInstant().toEpochMilli()
                if (from >= now) break
                val to = minOf(day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), now)
                // Перший прохід збирає пакети, другий рахує сеанси.
                val events = usm.queryEventsOrNull(from, to) ?: return@withContext null
                val packages = HashSet<String>()
                val event = UsageEvents.Event()
                while (events.hasNextEvent()) {
                    events.getNextEvent(event)
                    event.packageName?.let { if (it !in skip) packages += it }
                }
                if (packages.isNotEmpty()) {
                    val again = usm.queryEventsOrNull(from, to) ?: return@withContext null
                    foregroundSessionsByPackage(again, packages, to).mapTo(sessions) { (pkg, span) ->
                        GateSuggestions.Session(pkg, span.start, span.end)
                    }
                }
                day = day.plusDays(1)
            }
        } catch (e: SecurityException) {
            return@withContext null
        }
        val opens = GateSuggestions.eveningOpens(sessions) { millis ->
            val time = Instant.ofEpochMilli(millis).atZone(zone)
            FeedSuggestions.isEveningSlot((time.hour * 60 + time.minute) / 15)
        }
        GateSuggestions.ranked(opens, skip)
    }

    private fun everydayTools(): Set<String> {
        val pm = context.packageManager
        val byIntent = listOf(Settings.ACTION_SETTINGS, AlarmClock.ACTION_SHOW_ALARMS, MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            // Усі, хто вміє: коли камер кілька, resolveActivity повернув би системне вікно вибору.
            .flatMap { action -> @Suppress("DEPRECATION") pm.queryIntentActivities(Intent(action), 0).map { it.activityInfo.packageName } }
        val dialer = (context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager)?.defaultDialerPackage
        return (byIntent + listOfNotNull(dialer, Telephony.Sms.getDefaultSmsPackage(context))).toSet()
    }

    private companion object {
        const val HISTORY_DAYS = 9L
    }
}
