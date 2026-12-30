package com.serkodesign.tepera.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.serkodesign.tepera.data.GapDetectionConfig
import com.serkodesign.tepera.data.local.SettingsStore
import com.serkodesign.tepera.data.repository.BalanceRepository
import com.serkodesign.tepera.data.repository.PauseRepository
import com.serkodesign.tepera.data.repository.SleepWindowRepository
import com.serkodesign.tepera.data.repository.UnlockRepository
import com.serkodesign.tepera.util.startOfTodayMillis
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val MS_PER_DAY = 24 * 60 * 60 * 1000L

/**
 * Період Статистики. **DAY — це ВЧОРА** (завершена календарна доба, за прямим запитом користувача), а не сьогодні:
 * сьогодні вже є на першій вкладці, а вчорашня доба — повна й дає змістовну хронологію, паузи та порівняння.
 */
enum class StatsPeriod { DAY, WEEK }

/**
 * Скільки днів охоплює кожен період — 1/7/30, ковзне вікно (не календарний тиждень/місяць,
 * MVP-спрощення). Публічна, бо за прямим запитом користувача той самий перемикач тепер керує
 * й тепловим патерном доби (`StatsScreen` передає це значення в `PatternViewModel.refresh()`).
 */
fun daysForStatsPeriod(p: StatsPeriod): Int = when (p) {
    StatsPeriod.DAY -> 1
    StatsPeriod.WEEK -> 7
}

/**
 * FR-5.3: одна точка тижневого тренду — доба + абсолютні Online-хвилини на неї.
 * FR-P.6 (SRS v2.5): свідомо НЕ частка/відсоток від знаменника Grace Period Buffer — голий %
 * без контексту читається як оцінка, а не факт. Абсолютний час порівнюється сам із собою день
 * до дня, без прихованого "буфера справедливості", який мав сенс лише для Home-шкали сьогодні.
 */
data class DailyBalancePoint(
    val dayStartMillis: Long,
    /** Online за ВСЮ добу — включно з нічним використанням телефону. */
    val onlineMinutes: Int
)

/**
 * T-14 (tepera-dev-spec.md): "доступне... в тижневому огляді — звичайним рядком, без
 * виділення" — НЕ на Home (де UnlockEstimateCard іде через власну картку "оцінка →
 * реальність"), а саме тут, на Stats, лише при period == WEEK. "Деталі дня" (сьогодні/вчора)
 * переїхали в `DiaryViewModel` разом з `HistoryCard` (за прямим запитом користувача, Щоденник —
 * нова вкладка навбару). `null` — нема доступу до статистики використання АБО API < 28
 * (`UnlockRepository.isSupported()` == false, документ: фіча приховується, не апроксимується).
 */
data class UnlockStatsUiState(val weekCount: Int? = null)

/**
 * Те саме, що [UnlockStatsUiState], для часу останнього використання (FR-D.7, T-10) — медіана
 * за 7 днів, той самий розрахунок, що другий рядок `LastPhoneUseEstimateCard`. "Вчора" (деталі
 * дня) — тепер у `DiaryViewModel`.
 */
data class LastPhoneUseStatsUiState(val weekMedianMillis: Long? = null)

data class StatsUiState(
    val period: StatsPeriod = StatsPeriod.DAY,
    val weeklyTrend: List<DailyBalancePoint> = emptyList(),
    val hasUsageAccess: Boolean = true,
    val unlockStats: UnlockStatsUiState = UnlockStatsUiState(),
    val lastPhoneUseStats: LastPhoneUseStatsUiState = LastPhoneUseStatsUiState(),
    /** Деталі вчорашньої доби — лише для period == DAY. */
    val dayDetails: DayDetailsUiState = DayDetailsUiState()
)

/**
* FR-5.3: екран "Статистика". Дані з UsageStatsManager опитуються поштучно (live-потоку нема), так само як BalanceViewModel.
 */
class StatsViewModel(
    private val balanceRepository: BalanceRepository,
    private val sleepWindowRepository: SleepWindowRepository,
    private val unlockRepository: UnlockRepository,
    private val pauseRepository: PauseRepository,
    private val settingsStore: SettingsStore
) : ViewModel() {

    private val period = MutableStateFlow(StatsPeriod.DAY)
    private val weeklyTrend = MutableStateFlow<List<DailyBalancePoint>>(emptyList())
    private val hasUsageAccess = MutableStateFlow(true)
    private val unlockStats = MutableStateFlow(UnlockStatsUiState())
    private val lastPhoneUseStats = MutableStateFlow(LastPhoneUseStatsUiState())
    private val dayDetails = MutableStateFlow(DayDetailsUiState())

    // combine() підтримує щонайбільше 5 потоків з типізованою лямбдою (BalanceViewModel.kt —
    // той самий прийом) — усі три рахуються разом у refreshWeeklyTrend(), тож об'єднані в один
    // потік заздалегідь.
    private val trendAndUnlockStats = combine(weeklyTrend, unlockStats, lastPhoneUseStats) { trend, unlock, lastPhoneUse ->
        Triple(trend, unlock, lastPhoneUse)
    }

    val uiState: StateFlow<StatsUiState> = combine(
        period,
        trendAndUnlockStats,
        hasUsageAccess,
        dayDetails
    ) { p, (trend, unlock, lastPhoneUse), access, day ->
        StatsUiState(p, trend, access, unlock, lastPhoneUse, day)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    init {
        refreshWeeklyTrend()
    }

    // Довжина тренду Online-часу мала бути прив'язана до PeriodSelector так само, як
    // categoryBreakdown вище — до цього фіксу графік завжди показував ті самі 7 днів під
    // заголовком "Тижневий тренд" незалежно від обраного Дня/Тижня/Місяця (знайдено живим
    // тестуванням: перемикання на "Місяць" не міняло ні дані, ні підпис графіка).
    private fun daysForPeriod(p: StatsPeriod): Int = daysForStatsPeriod(p)

    private suspend fun computeTrend(p: StatsPeriod): List<DailyBalancePoint> {
        val todayStart = startOfTodayMillis()
        val sleepWindows = sleepWindowRepository.getEnabledWindows()
        val todayDayStart = balanceRepository.calculateDayStartMillis(sleepWindows)
        // DAY — єдина точка: вчорашня завершена доба (daysAgo == 1); WEEK — 7 діб, включно із сьогодні.
        val offsets = if (p == StatsPeriod.DAY) listOf(1) else (daysForPeriod(p) - 1 downTo 0).toList()
        val now = System.currentTimeMillis()
        return offsets.map { daysAgo ->
            // Сьогодні (daysAgo == 0) — Online від точки старту дня до "зараз", як на першій вкладці. Минулі доби —
            // за ВСЮ календарну добу. Точка на графіку прив'язана до календарного дня. Без ділення на знаменник (FR-P.6).
            val midnight = todayStart - daysAgo * MS_PER_DAY
            val online = if (daysAgo == 0) {
                balanceRepository.getOnlineMinutes(todayDayStart, now)
            } else {
                balanceRepository.getOnlineMinutes(midnight, midnight + MS_PER_DAY)
            }
            DailyBalancePoint(midnight, online)
        }
    }

    fun selectPeriod(p: StatsPeriod) {
        period.value = p
        viewModelScope.launch {
            if (hasUsageAccess.value) weeklyTrend.value = computeTrend(p)
            if (p == StatsPeriod.DAY) dayDetails.value = computeDayDetails(hasUsageAccess.value)
        }
    }

    /**
     * Деталі ВЧОРАШНЬОЇ доби (Статистика → День): хронологія (записи + Online + паузи), паузи,
     * порівняння Online із власною типовою добою, межі дня й розблокування. Усе — факти без оцінок;
     * розблокування й "востаннє брав телефон" — саме "деталі дня" на Stats, де їх дозволяє документ
     * (T-14/T-10), не на Home. [access] = false — лише те, що є без статистики використання
     * (записи вручну), решта лишається порожньою.
     */
    private suspend fun computeDayDetails(access: Boolean): DayDetailsUiState {
        val todayStart = startOfTodayMillis()
        val yesterdayStart = todayStart - MS_PER_DAY
        if (!access) {
            return DayDetailsUiState(
                dayStartMillis = yesterdayStart,
                timeline = buildDayTimeline(yesterdayStart, null, IntArray(DAILY_GRID_SLOT_COUNT), emptyList(), onlineKnown = false)
            )
        }

        val sleepWindows = sleepWindowRepository.getEnabledWindows()
        val config = GapDetectionConfig.forSensitivity(settingsStore.gapSensitivity.first())
        val dayStart = balanceRepository.calculateDayStartMillis(sleepWindows, yesterdayStart, todayStart)
        // calculateDayStartMillis повертає searchEnd, коли суттєвого розблокування не було — тоді дня "не було".
        val firstUse = dayStart.takeIf { it < todayStart }
        val online = balanceRepository.getOnlineMinutesPerSlot(yesterdayStart, 30, DAILY_GRID_SLOT_COUNT)
        val scan = pauseRepository.scan(firstUse ?: yesterdayStart, todayStart, sleepWindows, config)

        val longest = scan.gaps.maxByOrNull { it.durationMinutes }
        val pauses = longest?.let { PauseSummary(scan.gaps.size, it) }

        // Типовий день: Online за 7 діб ДО вчорашньої (2..8), лише ті, що повністю в системній історії.
        val earliest = balanceRepository.earliestUsageEventMillis(todayStart - 9 * MS_PER_DAY)
        val comparison = if (earliest != null && yesterdayStart >= earliest) {
            val previous = (2..8).map { todayStart - it * MS_PER_DAY }
                .filter { it >= earliest }
                .map { balanceRepository.getOnlineMinutes(it, it + MS_PER_DAY) }
            val typical = if (previous.size >= MIN_DAYS_FOR_TYPICAL) medianOf(previous) else null
            typical?.let {
                OnlineComparison(balanceRepository.getOnlineMinutes(yesterdayStart, todayStart), it, previous.size)
            }
        } else {
            null
        }

        return DayDetailsUiState(
            dayStartMillis = yesterdayStart,
            timeline = buildDayTimeline(yesterdayStart, firstUse, online, scan.gaps, sleepWindows = sleepWindows),
            pauses = pauses,
            onlineBySlot = online.toList(),
            // Пауза може бути склеєна з двох разом із короткою сесією між ними — цей час уже є в Online.
            pauseMinutes = scan.gaps.sumOf { gap ->
                val end = gap.startTime + gap.durationMinutes * 60_000L
                (gap.durationMinutes - balanceRepository.getOnlineMinutes(gap.startTime, end)).coerceAtLeast(0)
            },
            comparison = comparison,
            onlineMinutes = balanceRepository.getOnlineMinutes(yesterdayStart, todayStart),
            firstUseMillis = firstUse,
            lastUseMillis = pauseRepository.lastPhoneUseForShiftedDay(System.currentTimeMillis(), daysBack = 0).lastUseMillis,
            unlockCount = if (unlockRepository.isSupported()) {
                unlockRepository.countUnlocks(yesterdayStart, todayStart, sleepWindows)
            } else {
                null
            }
        )
    }

    /** Викликається при вході на екран і при поверненні з системних Налаштувань. */
    fun refreshWeeklyTrend() {
        viewModelScope.launch {
            val access = balanceRepository.hasUsageAccess()
            hasUsageAccess.value = access
            if (!access) {
                if (period.value == StatsPeriod.DAY) dayDetails.value = computeDayDetails(false)
                weeklyTrend.value = emptyList()
                unlockStats.value = UnlockStatsUiState()
                lastPhoneUseStats.value = LastPhoneUseStatsUiState()
                return@launch
            }
            weeklyTrend.value = computeTrend(period.value)
            if (period.value == StatsPeriod.DAY) dayDetails.value = computeDayDetails(true)

            // T-14: "тижневий огляд" — звичайним рядком, не на Home. API < 28 →
            // isSupported() == false → лишається UnlockStatsUiState() (null).
            unlockStats.value = if (unlockRepository.isSupported()) {
                val sleepWindows = sleepWindowRepository.getEnabledWindows()
                UnlockStatsUiState(
                    weekCount = unlockRepository.countUnlocks(
                        startOfTodayMillis() - 6 * MS_PER_DAY, System.currentTimeMillis(), sleepWindows
                    )
                )
            } else {
                UnlockStatsUiState()
            }

            // T-10: "тижневий огляд" — медіана за 7 днів, той самий розрахунок, що другий рядок
            // LastPhoneUseEstimateCard.
            lastPhoneUseStats.value = LastPhoneUseStatsUiState(
                weekMedianMillis = pauseRepository.medianLastPhoneUseMillis(System.currentTimeMillis())
            )
        }
    }

    class Factory(
        private val balanceRepository: BalanceRepository,
        private val sleepWindowRepository: SleepWindowRepository,
        private val unlockRepository: UnlockRepository,
        private val pauseRepository: PauseRepository,
        private val settingsStore: SettingsStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            StatsViewModel(balanceRepository, sleepWindowRepository, unlockRepository, pauseRepository, settingsStore) as T
    }
}
