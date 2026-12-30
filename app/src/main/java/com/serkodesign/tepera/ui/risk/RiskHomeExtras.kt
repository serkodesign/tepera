package com.serkodesign.tepera.ui.risk

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serkodesign.tepera.R
import com.serkodesign.tepera.TeperaApp
import com.serkodesign.tepera.data.repository.DAY_START_EARLIEST_HOUR
import com.serkodesign.tepera.data.repository.PatternRepository
import com.serkodesign.tepera.ui.home.BalanceUiState
import com.serkodesign.tepera.ui.home.heroDuration
import com.serkodesign.tepera.ui.theme.M3Chevron
import com.serkodesign.tepera.ui.theme.TeperaCard
import com.serkodesign.tepera.ui.theme.TeperaCardVariant
import com.serkodesign.tepera.ui.theme.TeperaPalette
import com.serkodesign.tepera.util.minuteOfDay
import com.serkodesign.tepera.util.startOfTodayMillis

private const val TYPICAL_WINDOW_DAYS = 7
private const val TYPICAL_MIN_DAYS = 3
private const val DAY_MILLIS = 24L * 60 * 60 * 1000

/**
 * Скільки Online зазвичай набігає до [minuteOfDay]: середнє на день за [days] попередніх діб. [hourly] — сума Online-хвилин
 * по кожній з 24 годин за ці доби. Поточна година враховується пропорційно. Години до 05:00 не рахуємо: «Online сьогодні» теж
 * починається з першого розблокування після 05:00.
 */
internal fun typicalOnlineSoFar(hourly: List<Int>, days: Int, minuteOfDay: Int): Int {
    if (days <= 0 || hourly.size < 24) return 0
    val hour = (minuteOfDay / 60).coerceIn(0, 23)
    if (hour < DAY_START_EARLIEST_HOUR) return 0
    val whole = (DAY_START_EARLIEST_HOUR until hour).sumOf { hourly[it] }
    val partial = hourly[hour] * (minuteOfDay % 60) / 60f
    return ((whole + partial) / days).toInt()
}

/** «Зазвичай до цього часу» з власної історії; `null` — ще замало днів або ніч до 05:00, коли порівнювати нема чого. */
internal suspend fun typicalOnlineNow(repo: PatternRepository, now: Long = System.currentTimeMillis()): Int? {
    if (minuteOfDay(now) < DAY_START_EARLIEST_HOUR * 60) return null
    val days = repo.availableHistoryDays(now, TYPICAL_WINDOW_DAYS)
    if (days < TYPICAL_MIN_DAYS) return null
    val todayStart = startOfTodayMillis()
    val hourly = repo.hourlyOnlineMinutes(todayStart - days * DAY_MILLIS, todayStart)
    return typicalOnlineSoFar(hourly, days, minuteOfDay(now))
}

/**
 * Режим v3 (beta): картка «Online сьогодні» — число, тиха шкала з позначкою орієнтиру й друга, ледь помітна позначка «зазвичай до
 * цього часу» (порівняння лише з власною історією, FR-P.5). Позначки без підписів і ніколи не змінюють колір при перевищенні
 * (FR-3.10, ніякого світлофора). Без доступу до статистики не показується: заклик дати доступ уже є на екрані.
 * Тап відкриває екран «Сьогодні».
 */
@Composable
fun OnlineTodayCard(
    state: BalanceUiState,
    feedMinutesToday: Int? = null,
    onClick: () -> Unit
) {
    if (state.hasUsageAccess != true) return
    val context = LocalContext.current
    val target = state.targetMinutes
    // «Зазвичай»: лише коли є хоча б кілька днів реальної історії; null — нічого не показуємо.
    var typical by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(state.onlineMinutes) {
        typical = typicalOnlineNow((context.applicationContext as TeperaApp).patternRepository)
    }
    val typicalNow = typical
    // Близькість: заголовок → число 4, число → підписи 8, між підписами 4.
    Box {
    TeperaCard(
        modifier = Modifier.clip(RoundedCornerShape(TeperaCardVariant.Standard.radius)).clickable(role = Role.Button, onClick = onClick),
        title = stringResource(R.string.v3_online_today_title), headerGap = 4.dp
    ) {
      Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = if (feedMinutesToday != null || typicalNow != null) 4.dp else 0.dp),
            verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                heroDuration(state.onlineMinutes), color = TeperaPalette.textPrimary,
                fontSize = 32.sp, lineHeight = 36.sp
            )
            if (target != null) {
                Text(
                    stringResource(R.string.v3_online_target_format, heroDuration(target)),
                    color = TeperaPalette.textSecondary, fontSize = 14.sp, lineHeight = 20.sp
                )
            }
        }
        if (feedMinutesToday != null) {
            Text(
                stringResource(R.string.v3_online_feeds_format, feedDuration(feedMinutesToday)),
                color = TeperaPalette.textSecondary, fontSize = 14.sp, lineHeight = 20.sp
            )
        }
        if (typicalNow != null) {
            Text(
                stringResource(R.string.v3_online_typical_format, heroDuration(typicalNow)),
                color = TeperaPalette.textSecondary, fontSize = 14.sp, lineHeight = 20.sp
            )
        }
      }
    }
        M3Chevron(Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 12.dp))
    }
}
