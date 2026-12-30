package com.serkodesign.tepera.ui.risk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.width
import com.serkodesign.tepera.ui.theme.TeperaCardVariant
import com.serkodesign.tepera.ui.theme.TeperaRadius
import com.serkodesign.tepera.ui.tutorial.TutorialOverlay
import com.serkodesign.tepera.ui.tutorial.TutorialStep
import com.serkodesign.tepera.ui.tutorial.TutorialTargets
import com.serkodesign.tepera.ui.tutorial.tutorialTarget
import com.serkodesign.tepera.util.TutorialStore
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.serkodesign.tepera.R
import com.serkodesign.tepera.TeperaApp
import com.serkodesign.tepera.ui.home.UpdateViewModel
import com.serkodesign.tepera.ui.theme.TeperaDialog
import com.serkodesign.tepera.util.ReviewPrompt
import com.serkodesign.tepera.util.findActivity
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.runtime.rememberCoroutineScope
import com.serkodesign.tepera.data.SuggestionPicker
import com.serkodesign.tepera.data.suggestionTextRes
import com.serkodesign.tepera.domain.risk.ActivitySuggestions
import com.serkodesign.tepera.util.PlanOverlayStore
import kotlinx.coroutines.launch
import com.serkodesign.tepera.ui.home.BalanceViewModel
import com.serkodesign.tepera.ui.home.formatBalanceDuration
import com.serkodesign.tepera.ui.theme.TeperaCard
import com.serkodesign.tepera.ui.theme.bottomNavClearance
import com.serkodesign.tepera.ui.theme.TeperaIconButton
import com.serkodesign.tepera.ui.theme.TeperaIcons
import com.serkodesign.tepera.ui.theme.M3ListGroup
import com.serkodesign.tepera.ui.theme.M3ListItem
import com.serkodesign.tepera.ui.theme.TeperaPalette
import com.serkodesign.tepera.ui.theme.TeperaSymbols
import com.serkodesign.tepera.domain.risk.NextWindow
import com.serkodesign.tepera.domain.risk.PartOfDay
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import java.util.Date

/**
 * v3.0 MVP, Етап 3: головний екран режиму v3 — L3 «Тиждень спостереження» (Figma 911:415), поки немає тижня даних, і
 * L4 «Знайдено вікна» (911:739), коли вікна є. Без вікон після тижня — спокійний порожній стан. Плану «якщо — то»
 * нема: підказки, що зробити замість стрічки, приходять самі (оверлей поверх стрічки й нагадування перед годиною).
 */
@Composable
fun RiskHomeScreen(
    onOpenFeedPicker: () -> Unit,
    onOpenAccess: () -> Unit,
    onOpenWhy: (String) -> Unit,
    onAddWindow: () -> Unit,
    onEditWindow: (String) -> Unit = {},
    onOpenToday: () -> Unit = {},
    onOpenFeedSettings: () -> Unit = {}
) {
    val app = LocalContext.current.applicationContext as TeperaApp
    val vm: RiskHomeViewModel = viewModel(factory = RiskHomeViewModel.Factory(app))
    val state by vm.state.collectAsState()

    val balanceViewModel: BalanceViewModel = viewModel(
        factory = BalanceViewModel.Factory(
            app.balanceRepository, app.activityRepository, app.categoryRepository, app.settingsStore, app.sleepWindowRepository
        )
    )
    val balanceState by balanceViewModel.uiState.collectAsState()

    LifecycleResumeEffect(Unit) {
        vm.refresh()
        balanceViewModel.refresh()
        onPauseOrDispose {}
    }

    val observing = state.hasAccess && state.feedCount > 0 && state.windows.none { !it.isManual } && !state.enoughData
    val locale = LocalConfiguration.current.locales[0]
    val nowMillis by rememberNowMillis()
    val now = remember(nowMillis) { LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), ZoneId.systemDefault()) }
    val occurrences = remember(state.windows, now.withSecond(0).withNano(0)) {
        // Вікна на паузі не рахуємо: «Зараз твоя година» для вікна без нагадувань і підказок вводило б в оману.
        NextWindow.occurrences(state.windows.filter { !it.isPaused }.map { NextWindow.Spec(it.id, it.startMinute, it.endMinute, it.dayType) }, now)
    }
    // Шапка Головної v2: «Четвер, 8 жовтня» над «Сьогодні» (у тиждень спостереження — «День N з 7»).
    val dateText = remember(locale, now.toLocalDate()) {
        SimpleDateFormat("EEEE, d MMMM", locale).format(Date()).replaceFirstChar { it.titlecase(locale) }
    }
    val headerDate = if (observing && state.observedDays < PROGRESS_HIDE_FROM_DAYS) stringResource(R.string.v3_home_day_format, state.observedDays.coerceIn(1, OBSERVATION_DAYS), OBSERVATION_DAYS) else dateText
    val logicalToday = remember(now) { now.minusHours(com.serkodesign.tepera.domain.risk.RiskConfig().dayCutoffHour.toLong()).toLocalDate() }
    val ready = !state.loading && state.hasAccess && state.feedCount > 0
    val insideOcc = occurrences.firstOrNull { it.isInside(now) }
    val heroOcc = insideOcc ?: occurrences.firstOrNull()
    val byId = state.windows.associateBy { it.id }
    val heroWindow = heroOcc?.let { byId[it.id] }

    // Туторіал підказками (14.11.2026): ланцюжок один раз, коли Головна вже «жива» (є доступ і стрічки); затримка, щоб
    // не перекрити онбординг і діалоги, що відкриваються поверх Головної.
    val tutorialContext = LocalContext.current
    val targets = remember { TutorialTargets() }
    val scroll = rememberScrollState()
    var tutorialOn by remember { mutableStateOf(false) }
    // Картки-підказки (що далі, Спеціальні можливості): показуємо по одній і не поверх туру. Спочатку картки, тур — коли їх
    // закрито: три шари підказок на першому екрані забагато.
    var analysisDismissed by remember { mutableStateOf(isAnalysisHintDismissed(tutorialContext)) }
    val a11yPrompt = rememberA11yPromptState()
    val showA11yPrompt = ready && a11yPrompt.wanted
    val showAnalysis = ready && !showA11yPrompt && !analysisDismissed &&
        state.windows.any { it.isManual } && state.windows.none { !it.isManual }
    val hintCardVisible = showAnalysis || showA11yPrompt
    LaunchedEffect(ready, hintCardVisible) {
        if (ready && !hintCardVisible && !TutorialStore.isSeen(tutorialContext, TutorialStore.HOME_CHAIN)) {
            delay(1500)
            tutorialOn = true
        }
    }

    // М'яка пропозиція оновитись (Google Play In-App Updates) і системне вікно оцінки.
    val updateViewModel: UpdateViewModel = viewModel(
        factory = UpdateViewModel.Factory(app, app.settingsStore)
    )
    val updateState by updateViewModel.uiState.collectAsState()
    val activity = tutorialContext.findActivity()
    if (updateState.visible) {
        TeperaDialog(
            onDismissRequest = updateViewModel::dismiss,
            title = stringResource(R.string.update_dialog_title),
            text = updateState.whatsNew.ifBlank { stringResource(R.string.update_dialog_fallback_text) },
            confirmText = stringResource(R.string.update_dialog_confirm),
            onConfirm = { activity?.let(updateViewModel::startUpdate) ?: updateViewModel.dismiss() },
            dismissText = stringResource(R.string.update_dialog_dismiss),
            onDismiss = updateViewModel::dismiss
        )
    }
    if (updateState.restartReady) {
        TeperaDialog(
            onDismissRequest = updateViewModel::postponeRestart,
            title = stringResource(R.string.update_ready_title),
            text = stringResource(R.string.update_ready_text),
            confirmText = stringResource(R.string.update_ready_confirm),
            onConfirm = updateViewModel::completeUpdate,
            dismissText = stringResource(R.string.update_ready_dismiss),
            onDismiss = updateViewModel::postponeRestart
        )
    }
    // Оцінку просимо лише на спокійному екрані: без діалогу оновлення, карток-підказок і туру. Пауза 5 с: якщо екран
    // покинули чи щось з'явилось, корутина скасовується й запиту нема.
    val calm = ready && !updateState.visible && !updateState.restartReady && !hintCardVisible && !tutorialOn
    LaunchedEffect(calm) {
        if (!calm || activity == null) return@LaunchedEffect
        delay(5000)
        ReviewPrompt.maybeRequest(activity, app.settingsStore, calm)
    }

    Box(Modifier.fillMaxSize()) {
    // Широке вікно: «Чому це вікно?» відкривається панеллю праворуч, а не окремим екраном.
    var selectedWhy by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    Scaffold(containerColor = Color.Transparent) { padding ->
      // Ширина вікна, не екрана: розкладений складаний / планшет / розділений екран. Від 600dp — дві колонки.
      BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
        val wide = maxWidth >= com.serkodesign.tepera.ui.theme.MediumWindowWidth
        val openWhy: (String) -> Unit = { id -> if (wide) selectedWhy = id else onOpenWhy(id) }
        val headerBlock: @Composable () -> Unit = {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when {
                        state.loading -> HomeSkeleton()
                        // Без доступу чи стрічок: обрана година вже видима, а під нею — тиха пропозиція, що це відкриє.
                        !state.hasAccess || state.feedCount == 0 -> {
                            if (heroWindow != null && heroOcc != null) NextHourCard(heroWindow, heroOcc, now, logicalToday)
                            if (!state.hasAccess) NoticeCard(
                                R.string.v3_home_show_time_title, R.string.v3_home_show_time_body, R.string.v3_home_show_time_action, onOpenAccess
                            ) else NoticeCard(
                                R.string.v3_home_need_feeds_title, R.string.v3_home_need_feeds_body, R.string.v3_feed_picker_action, onOpenFeedPicker
                            )
                        }
                        observing -> ObservingContent(
                            state, onAddWindow, vm::addManualWindow, Modifier.tutorialTarget(targets, "observing")
                        )
                        else -> {
                            // 1. Картка ідеї: наступна година (або та, що триває; коли сьогодні все — перша завтра).
                            if (heroWindow != null && heroOcc != null) {
                                Box(Modifier.tutorialTarget(targets, "idea")) {
                                    NextHourCard(heroWindow, heroOcc, now, logicalToday)
                                }
                            }
                        }
                    }
                    // Спершу Спеціальні можливості: без служби ідея не з'являється поверх стрічки (лише beta). Наступна підказка —
                    // лише після того, як цю закрито чи службу ввімкнено: дві картки поспіль на першому екрані — забагато.
                    if (showA11yPrompt) {
                        A11yPromptCard(onDismiss = a11yPrompt.dismiss)
                    } else if (showAnalysis) {
                        // Лише власні години й нічого знайденого самою Tepera: пояснюємо, що спостереження триває й що буде далі.
                        AnalysisHintCard(onDismissed = { analysisDismissed = true })
                    }
                }
        }
        // 2. Рядок вибору стрічок. Без доступу чи без стрічок замість нього — заклик вище.
        val feedsBlock: @Composable () -> Unit = {
            if (ready) {
                Box(Modifier.padding(horizontal = 16.dp)) {
                    M3ListGroup {
                        FeedAppsRow(
                            title = stringResource(R.string.v3_home_feeds_row),
                            settingsLabel = stringResource(R.string.v3_home_feeds_settings_action),
                            packages = state.feedPackages,
                            onClick = onOpenFeedPicker,
                            onSettings = onOpenFeedSettings
                        )
                    }
                }
            }
        }
        // 3. Години скролінгу каруселлю з «+»: ручні вікна видно й у тиждень спостереження.
        val hoursBlock: @Composable () -> Unit = {
            if (ready || (!state.loading && state.windows.isNotEmpty())) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        WindowsHeader(onAddWindow, addModifier = Modifier.tutorialTarget(targets, "add"))
                    }
                    if (ready && state.windows.isEmpty() && !observing) {
                        Text(
                            stringResource(if (state.disabledWindows.isNotEmpty()) R.string.v3_windows_all_off else R.string.v3_windows_empty),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                    val ordered = occurrences.mapNotNull { byId[it.id] }.distinctBy { it.id }
                    Box(Modifier.tutorialTarget(targets, "hours")) {
                        WindowsCarousel(ordered + state.windows.filter { w -> ordered.none { it.id == w.id } } + state.disabledWindows, openWhy, vertical = wide || com.serkodesign.tepera.ui.theme.LocalNavRail.current)
                    }
                }
            }
        }
        // 4–5. Online сьогодні (тиждень — на Статистиці) і минулі за сьогодні години рядками.
        val todayBlock: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                if (!state.loading) {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        OnlineTodayCard(balanceState, state.feedMinutesToday, onClick = onOpenToday)
                    }
                }
                if (ready && !observing) {
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        TodayRows(state.windows, now, logicalToday, onOpenWhy = openWhy)
                    }
                }
            }
        }
        // 6. Пропозиція зсунути вікно — лише коли вона є.
        val shiftBlock: @Composable () -> Unit = {
            if (ready && !observing) {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ShiftSuggestions(state.windows, vm::applyShift, vm::dismissShift)
                }
            }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(top = 12.dp),
            // Порядок (перебудова структури): наступна година → рядок стрічок → години скролінгу → «Online сьогодні» →
            // «Сьогодні вже було». Тиждень — на Статистиці.
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            HomeV2Header(headerDate)
            if (wide) {
                // Дві колонки: ліворуч головне (ідея, години), праворуч довідка (стрічки, сьогодні).
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                        headerBlock(); hoursBlock(); shiftBlock()
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(24.dp)) {
                        feedsBlock(); todayBlock()
                    }
                }
            } else {
                headerBlock(); feedsBlock(); hoursBlock(); todayBlock(); shiftBlock()
            }
            // Запас під навбар-«таблетку», щоб останній рядок прокручувався над нею.
            // Підібрано замірами на пристрої: між останнім елементом і навбаром 40dp.
            Spacer(Modifier.height(if (com.serkodesign.tepera.ui.theme.LocalNavRail.current) 24.dp else 73.dp))
        }
        // Панель деталей (master–detail): «Чому це вікно?» поверх правої колонки.
        val whyId = selectedWhy
        // «Назад» спершу закриває панель деталей, а не Головну.
        androidx.activity.compose.BackHandler(enabled = wide && whyId != null) { selectedWhy = null }
        if (wide && whyId != null) {
            Box(
                Modifier.align(Alignment.TopEnd).fillMaxHeight().width(maxWidth / 2 - 4.dp)
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                WindowWhyScreen(
                    windowId = whyId,
                    onBack = { selectedWhy = null },
                    onEdit = { id -> selectedWhy = null; onEditWindow(id) },
                    embedded = true
                )
            }
        }
      }
    }
    if (tutorialOn) {
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        TutorialOverlay(
            steps = HOME_TUTORIAL,
            targets = targets,
            scrollTo = { target, viewport ->
                // Ціль має бути у видимій зоні й не під карткою підказки внизу.
                val margin = 120f
                if (target.top < viewport.top + margin || target.bottom > viewport.bottom - 360f) {
                    val wanted = scroll.value + (target.top - viewport.top - margin)
                    scroll.animateScrollTo(wanted.toInt().coerceIn(0, scroll.maxValue))
                }
            },
            onFinish = {
                tutorialOn = false
                TutorialStore.markSeen(tutorialContext, TutorialStore.HOME_CHAIN)
            }
        )
    }
    }
}

// Тур після онбордингу коротко: що чекає й де додати свою годину. Щоденник і Налаштування вже мають власні підказки при
// першому відкритті (TutorialHintCard), тож тут їх не повторюємо: довгий тур одразу після кількох екранів онбордингу втомлює.
private val HOME_TUTORIAL = listOf(
    TutorialStep("observing", R.string.tutorial_observing_title, R.string.tutorial_observing_body),
    TutorialStep("idea", R.string.tutorial_idea_title, R.string.tutorial_idea_body),
    TutorialStep("add", R.string.tutorial_add_title, R.string.tutorial_add_body)
)

/** Заголовок розділу зі списком вікон і кнопкою «+» поруч — додавання власного вікна було знайти важко внизу екрана. */
@Composable
private fun WindowsHeader(onAddWindow: () -> Unit, addModifier: Modifier = Modifier) {
    // Новий стиль (Головна v2): підпис групи — Title Small кольору primary, «+» на склі, як кнопка налаштувань у шапці.
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            stringResource(R.string.v3_windows_section), style = com.serkodesign.tepera.ui.theme.sectionTitleStyle(),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() }
        )
        TeperaIconButton(
            icon = TeperaSymbols.Add,
            contentDescription = stringResource(R.string.v3_add_window),
            onClick = onAddWindow,
            modifier = androidx.compose.ui.Modifier.width(44.dp).then(addModifier),
            shape = CircleShape,
            containerColor = com.serkodesign.tepera.ui.theme.M3Extra.colors.glass,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** Статичний скелетон, поки вантажиться стан: екран не блимає порожнім (без анімації — стабільніше на слабких пристроях). */
@Composable
private fun HomeSkeleton() {
    repeat(2) {
        Box(
            Modifier.fillMaxWidth().height(104.dp).clip(RoundedCornerShape(16.dp))
                .background(TeperaPalette.heatmapNoDataFill.copy(alpha = 0.35f))
        )
    }
}


@Composable
private fun NoticeCard(titleRes: Int, bodyRes: Int, buttonRes: Int, onClick: () -> Unit) {
    com.serkodesign.tepera.ui.theme.TeperaHintCard(title = stringResource(titleRes), body = stringResource(bodyRes)) {
        TeperaButton(text = stringResource(buttonRes), onClick = onClick, modifier = Modifier.weight(1f))
    }
}

/** L3: прогрес 7 днів, пояснення «нічого робити не треба», теплова карта й, якщо вже щось видно, підказка. */
@Composable
private fun ObservingContent(
    state: RiskHomeState,
    onAddWindow: () -> Unit,
    onMakeWindow: (Int, Int) -> Unit,
    cardModifier: Modifier = Modifier
) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val hasManual: (Int, Int) -> Boolean = { s, e ->
        (state.windows + state.disabledWindows).any { it.isManual && it.startMinute == s && it.endMinute == e }
    }
    TeperaCard(modifier = cardModifier) {
        // Смужка прогресу лише поки історії мало; коли її вже майже вистачає, відлік не показуємо.
        if (state.observedDays < PROGRESS_HIDE_FROM_DAYS) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            // Порожні сегменти: у темній темі білий 10% (рішення власника), у світлій — як було. Токен heatmapNoDataFill спільний
            // з тепловою картою, тому тут не змінюється.
            val emptyFill = if (com.serkodesign.tepera.ui.theme.LocalTeperaColors.current.isDark) Color.White.copy(alpha = 0.10f)
            else TeperaPalette.heatmapNoDataFill
            repeat(OBSERVATION_DAYS) { i ->
                Box(
                    Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp))
                        .background(if (i < state.observedDays) TeperaPalette.brandAccent else emptyFill)
                )
            }
        }
        Text(stringResource(R.string.v3_observing_hint), color = TeperaPalette.textSecondary, fontSize = 14.sp, lineHeight = 20.sp)
    }
    // Цінність одразу: що вже відомо з системної історії, не чекаючи кінця спостереження. Лише власні дані, без оцінок.
    state.historySummary?.let { h ->
        TeperaCard(variant = TeperaCardVariant.Action) {
            Text(stringResource(R.string.v3_history_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                stringResource(R.string.v3_history_body, feedDuration(h.avgMinutesPerDay)),
                color = TeperaPalette.textSecondary, fontSize = 14.sp, lineHeight = 20.sp
            )
            h.peakHour?.let { hour ->
                val start = hour * 60
                val end = (hour + 1) * 60 % 1440
                Text(
                    stringResource(R.string.v3_history_peak, formatWindowTime(start, end)),
                    color = TeperaPalette.textSecondary, fontSize = 14.sp, lineHeight = 20.sp
                )
                // Свою годину можна додати одним тапом з даних; якщо вже є підказка про знайдене вікно — кнопка там.
                if (state.teaser == null && !hasManual(start, end)) {
                    TeperaButton(
                        text = stringResource(R.string.v3_history_make_window), onClick = { onMakeWindow(start, end) },
                        type = TeperaButtonType.Secondary, modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Text(
                pluralStringResource(R.plurals.v3_history_days, h.days, h.days),
                color = TeperaPalette.textSecondary, fontSize = 12.sp, lineHeight = 16.sp
            )
        }
    }
    // Дія без жодних даних: ідея «що зробити замість стрічки» за порою доби (без листа поверх стрічки й нагадувань).
    ObservingIdeaCard()
    // Щойно людина сама створила першу годину (навіть вимкнену), «Не хочеш чекати» більше не потрібна.
    if ((state.windows + state.disabledWindows).none { it.isManual }) TeperaCard(variant = TeperaCardVariant.Action) {
        // Поки збираються дані, годину можна обрати самому — стрічки працюватимуть у неї вже зараз.
        Text(stringResource(R.string.v3_observing_manual_hint), color = TeperaPalette.textSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        TeperaButton(
            text = stringResource(R.string.v3_observing_manual_action), onClick = onAddWindow,
            type = TeperaButtonType.Secondary, modifier = Modifier.fillMaxWidth()
        )
    }
    // Теплова карта й підказка — одразу тут, а не десь нижче за години й Online.
    ObservingHeat(state, onMakeWindow, hasManual)
}

/** До години — точні хвилини (округлення до чверті з'їло б «3 хв»), далі — як на решті екрана. */
@Composable
internal fun feedDuration(minutes: Int): String =
    if (minutes < 60) stringResource(R.string.minutes_short_format, minutes) else formatBalanceDuration(minutes)

/**
 * Одна ідея «замість скролу» на екрані спостереження: пора доби — за поточним часом. Лише текст і «Інша ідея».
 */
@Composable
private fun ObservingIdeaCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var suggestion by remember { mutableStateOf<ActivitySuggestions.Suggestion?>(null) }
    var shown by remember { mutableStateOf(emptySet<ActivitySuggestions.Id>()) }
    LaunchedEffect(Unit) {
        suggestion = SuggestionPicker.pickForNow(context)
        shown = setOfNotNull(suggestion?.id)
    }
    val picked = suggestion ?: return
    TeperaCard(variant = TeperaCardVariant.Action) {
        Text(stringResource(R.string.v3_observing_idea_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(stringResource(suggestionTextRes(picked.id)), color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp, lineHeight = 22.sp)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            TeperaButton(
                text = stringResource(R.string.v3_sg_another),
                onClick = {
                    PlanOverlayStore.recordDeclined(context, picked.id)
                    scope.launch {
                        SuggestionPicker.pickForNow(context, exclude = shown)?.let { next ->
                            shown = shown + next.id
                            suggestion = next
                        }
                    }
                },
                type = TeperaButtonType.Secondary, modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** Теплова карта тижня спостереження й підказка про першу знайдену годину: нижче за години скролінгу. */
@Composable
private fun ObservingHeat(
    state: RiskHomeState,
    onMakeWindow: (Int, Int) -> Unit,
    hasManual: (Int, Int) -> Boolean
) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    HeatWeek(state.dates, state.grid, emptyList(), stringResource(R.string.v3_heat_description))
    state.teaser?.let { t ->
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(TeperaRadius.panel)).background(TeperaPalette.guessFill).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                Icon(TeperaSymbols.AutoAwesome, contentDescription = null, tint = TeperaPalette.textSecondary, modifier = Modifier.size(20.dp))
                Text(
                    stringResource(R.string.v3_teaser_format, formatWindowTime(t.startMinute, t.endMinute), t.daysLeft),
                    color = TeperaPalette.textSecondary, fontSize = 14.sp, lineHeight = 20.sp
                )
            }
            if (!hasManual(t.startMinute, t.endMinute)) {
                TeperaButton(
                    text = stringResource(R.string.v3_history_make_window), onClick = { onMakeWindow(t.startMinute, t.endMinute) },
                    type = TeperaButtonType.Secondary, modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/** Поточний час, що оновлюється раз на 30 с: відлік до наступної години на L6 не застигає. */
@Composable
private fun rememberNowMillis(): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        delay(30_000)
        value = System.currentTimeMillis()
    }
}

