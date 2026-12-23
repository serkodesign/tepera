package com.serkodesign.tepera.ui.stats

import android.content.Intent
import com.serkodesign.tepera.ui.theme.TeperaCardVariant
import com.serkodesign.tepera.ui.theme.bottomNavClearance
import android.provider.Settings
import androidx.compose.ui.unit.sp
import com.serkodesign.tepera.ui.theme.TeperaPalette
import com.serkodesign.tepera.ui.theme.TeperaScreenTitle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.serkodesign.tepera.R
import com.serkodesign.tepera.ui.risk.RiskHomeViewModel
import com.serkodesign.tepera.ui.risk.WeekSection
import com.serkodesign.tepera.ui.risk.weekHasData
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.data.local.SettingsStore
import com.serkodesign.tepera.data.repository.BalanceRepository
import com.serkodesign.tepera.data.repository.PatternRepository
import com.serkodesign.tepera.data.repository.PauseRepository
import com.serkodesign.tepera.data.repository.SleepWindowRepository
import com.serkodesign.tepera.data.repository.UnlockRepository
import com.serkodesign.tepera.ui.pattern.HourlyHeatGridTall
import com.serkodesign.tepera.ui.pattern.PatternUiState
import com.serkodesign.tepera.ui.pattern.PatternViewModel
import com.serkodesign.tepera.ui.theme.PillSegmentedControl
import com.serkodesign.tepera.ui.theme.TeperaStatsBar
import com.serkodesign.tepera.ui.theme.TeperaCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    balanceRepository: BalanceRepository,
    patternRepository: PatternRepository,
    settingsStore: SettingsStore,
    sleepWindowRepository: SleepWindowRepository,
    unlockRepository: UnlockRepository,
    pauseRepository: PauseRepository,
    // Повторний тап по вкладці "Статистика" у навбарі, коли вже на ній (TeperaNavHost) —
    // прокручує вміст наверх; значення саме по собі не важливе, лише його зміна.
    scrollToTopSignal: Int = 0,
    // Тап по сповіщенню тижневого підсумку: відкрити вкладку «Тиждень» (після цього — [onWeekOpened]).
    openWeek: Boolean = false,
    onWeekOpened: () -> Unit = {},
    onOpenWhy: (String) -> Unit = {}
) {
    val viewModel: StatsViewModel = viewModel(
        factory = StatsViewModel.Factory(balanceRepository, sleepWindowRepository, unlockRepository, pauseRepository, settingsStore)
    )
    // Тиждень у години детоксу: ті самі вікна, що на першій вкладці.
    val app = LocalContext.current.applicationContext as com.serkodesign.tepera.TeperaApp
    val riskViewModel: RiskHomeViewModel = viewModel(factory = RiskHomeViewModel.Factory(app))
    val risk by riskViewModel.state.collectAsState()
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    // За прямим запитом користувача екран щоразу відкривається на "Вчора", а не на останньому
    // обраному періоді (ViewModel переживає перемикання вкладок навбару, тож без цього лишався б "Тиждень").
    LaunchedEffect(Unit) {
        if (!openWeek && state.period != StatsPeriod.DAY) viewModel.selectPeriod(StatsPeriod.DAY)
    }
    LaunchedEffect(openWeek) {
        if (openWeek) {
            viewModel.selectPeriod(StatsPeriod.WEEK)
            onWeekOpened()
        }
    }

    // FR-D.8/D.9: власний інстанс (окремий від Home, кожен зі своїм refresh-циклом). За прямим
    // запитом користувача тепер РЕАГУЄ на PeriodSelector — initialPeriodDays узгоджений із
    // дефолтним period == DAY у StatsUiState(), LaunchedEffect(state.period) нижче тримає їх
    // синхронізованими далі.
    val patternViewModel: PatternViewModel = viewModel(
        factory = PatternViewModel.Factory(
            patternRepository, balanceRepository, settingsStore,
            initialPeriodDays = daysForStatsPeriod(state.period),
            respectDismissal = false
        )
    )
    val patternState by patternViewModel.uiState.collectAsState()

    // Доступ до статистики використання надається поза застосунком — оновлюємо тренд при
    // поверненні з системних Налаштувань, так само як BalanceViewModel.refresh() на Home.
    LifecycleResumeEffect(Unit) {
        viewModel.refreshWeeklyTrend()
        patternViewModel.refresh()
        riskViewModel.refresh()
        onPauseOrDispose { }
    }

    // За прямим запитом користувача: зміна День/Тиждень/Місяць одразу перераховує патерн доби
    // (середнє Online-хвилин на годину за ВІДПОВІДНЕ вікно — 1/7/30 днів), не лише bar chart і
    // тренд нижче.
    LaunchedEffect(state.period) {
        patternViewModel.refresh(daysForStatsPeriod(state.period))
    }

    // Прозорий containerColor: градієнтний фон малює зовнішній Box у TeperaNavHost (а не тут) —
    // інакше він потрапляє під contentPadding зовнішнього Scaffold і не сягає країв екрана.
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TeperaScreenTitle(stringResource(R.string.stats_screen_title))
        }
    ) { padding ->
        // Прокручуваний Column, а не fillMaxSize() без скролу: NavHost більше не резервує нижній
        // відступ під навбар-"таблетку" (TeperaNavHost.kt, той самий фікс, що й для Home), тож без
        // прокрутки й запасу знизу графік тижневого тренду обрізався б під напівпрозорою
        // "таблеткою" на екранах, де вміст не влазить.
        // Перемикач День/Тиждень — sticky (за запитом користувача): стоїть ПОЗА прокручуваним
        // Column, тож лишається на місці, коли решта екрана гортається.
        val statsScrollState = rememberScrollState()
        LaunchedEffect(scrollToTopSignal) {
            if (scrollToTopSignal != 0) statsScrollState.animateScrollTo(0)
        }
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
        PeriodSelector(
            selected = state.period,
            onSelect = viewModel::selectPeriod,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(statsScrollState)
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottomNavClearance()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {

            val weekTop: @Composable () -> Unit = {
                // T-14 (tepera-dev-spec.md): "доступне... в тижневому огляді — звичайним рядком,
                // без виділення" — саме тут (Stats, period == WEEK), НЕ на Home (розділ 2.2 забороняє
                // пасивний показ на головному екрані). null = нема доступу/API < 28 — рядок відсутній,
                // не "0". За прямим запитом користувача — дві картки в ряд (`StatTile`), не чипи.
                // «Цей тиждень у години детоксу» (перенесено з першої вкладки). Поки триває спостереження — не показуємо.
                val observing = risk.windows.none { !it.isManual } && !risk.enoughData
                if (!risk.loading && risk.hasAccess && risk.feedCount > 0 && !observing &&
                    weekHasData(risk.windows, risk.daysSinceObservation)
                ) {
                    TeperaCard {
                        WeekSection(risk.windows, risk.daysSinceObservation, risk.windows.firstOrNull()?.let { w -> { onOpenWhy(w.id) } })
                    }
                }
                val weekStats = buildList {
                    state.unlockStats.weekCount?.let { add(stringResource(R.string.stats_unlock_week_label) to it.toString()) }
                    // T-10: та сама медіана, що другий (тихий) рядок LastPhoneUseEstimateCard — тут серед фактів Stats.
                    state.lastPhoneUseStats.weekMedianMillis?.let {
                        add(stringResource(R.string.stats_last_phone_use_week_label) to formatClockTime(it))
                    }
                }
                if (weekStats.isNotEmpty()) TeperaStatsBar(stats = weekStats)
            }
            val weekTrend: @Composable () -> Unit = {
                WeeklyTrendCard(
                    points = state.weeklyTrend,
                    period = state.period,
                    hasUsageAccess = state.hasUsageAccess,
                    onOpenUsageAccessSettings = {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    }
                )
            }

            if (state.period == StatsPeriod.WEEK && com.serkodesign.tepera.ui.theme.LocalNavRail.current) {
                // Широке вікно: ліворуч тиждень і тренд, праворуч тепловий патерн.
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        weekTop(); weekTrend()
                    }
                    Column(Modifier.weight(1f)) { PatternCard(state = patternState, period = state.period) }
                }
            } else if (state.period == StatsPeriod.WEEK) {
                weekTop()
                // За прямим запитом користувача: тепловий патерн одразу під картками вище.
                PatternCard(state = patternState, period = state.period)
                weekTrend()
            }

            // "День" = вчора: замість тренду з однією точкою — деталі доби (межі, хронологія, паузи,
            // порівняння зі своєю типовою добою). Тепловий патерн для Дня рендериться всередині
            // DayDetailsSection, одразу під картками меж дня (той самий принцип, що Тиждень вище).
            if (state.period == StatsPeriod.DAY) {
                DayDetailsSection(
                    details = state.dayDetails,
                    hasUsageAccess = state.hasUsageAccess,
                    onOpenUsageAccessSettings = {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    },
                    patternState = patternState
                )
            }
        }
        }
    }
}

private fun formatClockTime(millis: Long): String =
    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))

/**
 * FR-D.8/D.9: повна версія теплового патерну доби — той самий `HourlyHeatGrid`, що компактна
 * картка на Home (`PatternMiniCard`); за прямим рішенням користувача обидві версії ідентичні
 * (редизайн за Figma "App concept" k6s4prQ9oK9x2uUvzHRghR, node 154:287) — попередні годинні
 * підписи (0/6/12/18/23) під смугою прибрано, макет їх не показує.
 * **За прямим запитом користувача тепер РЕАГУЄ на `PeriodSelector` вище** (`StatsScreen`
 * передає `daysForStatsPeriod(period)` у `PatternViewModel.refresh()`) — кожен бакет це середнє
 * Online-хвилин на годину за відповідне вікно (1/7/30 днів), не сума, щоб довші періоди не
 * виглядали тривіально "гарячішими" лише через довжину вікна. Підпис періоду під заголовком —
 * щоб було видно, за яке саме вікно показано патерн, коли він відрізняється від дефолтного
 * тижня.
 * **Заголовок за прямим запитом користувача залежить від періоду:** `StatsPeriod.DAY` —
 * буквально вчорашня доба, лишається "Патерн екрану вчора"; `WEEK` — середнє за кілька
 * днів, не "вчора" — "Добовий патерн використання" (той самий рядок, що тепер завжди на Home).
 */
@Composable
internal fun PatternCard(state: PatternUiState, period: StatsPeriod) {
    if (!state.visible) return

    TeperaCard(
        title = stringResource(if (period == StatsPeriod.DAY) R.string.pattern_card_title else R.string.pattern_card_title_average),
        // Заголовок однаковий для обох періодів; для дня уточнюємо, що це вчорашня доба.
        subtitle = if (period == StatsPeriod.DAY) stringResource(R.string.pattern_card_subtitle_yesterday) else stringResource(periodLabelRes(period))
    ) {
        if (!state.hasEnoughData) {
            Text(stringResource(R.string.pattern_empty_state), style = MaterialTheme.typography.bodyMedium)
        }
        // Висока сітка 6×4 з підписами годин — той самий вигляд, що на Home; фіксована висота, бо в прокручуваному
        // Column нема "вільної" висоти для weight.
        Box(modifier = Modifier.fillMaxWidth().height(184.dp)) {
            HourlyHeatGridTall(
                hourlyMinutes = if (state.hasEnoughData) state.hourlyMinutes else null,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private fun periodLabelRes(period: StatsPeriod): Int = when (period) {
    StatsPeriod.DAY -> R.string.stats_period_day
    StatsPeriod.WEEK -> R.string.stats_period_week
}

@Composable
private fun PeriodSelector(selected: StatsPeriod, onSelect: (StatsPeriod) -> Unit, modifier: Modifier = Modifier) {
    val options = listOf(
        StatsPeriod.DAY to stringResource(R.string.stats_period_day),
        StatsPeriod.WEEK to stringResource(R.string.stats_period_week)
    )
    PillSegmentedControl(
        options = options,
        selected = selected,
        onSelect = onSelect,
        modifier = modifier.fillMaxWidth()
    )
}

/**
 * FR-5.3: тижневий тренд Online-часу за днями — абсолютні години (FR-P.6, SRS v2.5: голий %
 * без контексту читається як оцінка, не факт), не частка від знаменника Grace Period Buffer.
 */
@Composable
private fun WeeklyTrendCard(
    points: List<DailyBalancePoint>,
    period: StatsPeriod,
    hasUsageAccess: Boolean,
    onOpenUsageAccessSettings: () -> Unit
) {
    val hoursFormat = stringResource(R.string.hours_short_format)
    // Figma "App concept" node 210:1880: білий 80%, gap 8 (радіус і відступ — TeperaCardVariant); заголовок —
    // Golos Text Regular 16sp, line-height 1.3, letter-spacing 0.016, #003926.
    TeperaCard(
        title = stringResource(R.string.stats_weekly_trend_title),
        // Без доступу в картці є кнопка, тож радіус картки з дією.
        variant = if (hasUsageAccess) TeperaCardVariant.Standard else TeperaCardVariant.Action
    ) {
        if (!hasUsageAccess) {
            Text(stringResource(R.string.usage_access_prompt_title), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.usage_access_prompt_body), style = MaterialTheme.typography.bodyMedium)
            TeperaButton(
                text = stringResource(R.string.usage_access_open_settings),
                onClick = onOpenUsageAccessSettings,
                type = TeperaButtonType.Secondary
            )
        } else if (points.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.stats_no_data))
            }
        } else {
            val dayFormat = remember(period) {
                SimpleDateFormat("EEE", Locale.getDefault())
            }
            OnlineTrendChart(
                minutesPerDay = points.map { it.onlineMinutes },
                dayLabels = points.map { dayFormat.format(Date(it.dayStartMillis)) },
                hoursFormat = hoursFormat,
                // Тиждень закінчується сьогоднішнім (неповним) днем.
                lastIsPartial = period == StatsPeriod.WEEK
            )
            // Online ≠ екранний час у системі: пояснюємо різницю там, де число видно.
            Text(
                text = stringResource(R.string.stats_online_differs_note),
                color = TeperaPalette.buttonBrandDark.copy(alpha = 0.7f),
                fontFamily = TeperaPalette.headlineFont,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
    }
}
