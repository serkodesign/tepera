package com.serkodesign.tepera.ui.risk

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.serkodesign.tepera.R
import com.serkodesign.tepera.TeperaApp
import com.serkodesign.tepera.analytics.AnalyticsEvent
import com.serkodesign.tepera.analytics.hoursChosenBucketFor
import com.serkodesign.tepera.analytics.track
import com.serkodesign.tepera.data.Day2ReminderWorker
import com.serkodesign.tepera.data.FoundWindowsNotifier
import com.serkodesign.tepera.data.repository.ScanOutcome
import com.serkodesign.tepera.domain.risk.DayType
import com.serkodesign.tepera.domain.risk.HistorySummaries
import com.serkodesign.tepera.domain.risk.HistorySummary
import com.serkodesign.tepera.domain.risk.RiskConfig
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import com.serkodesign.tepera.ui.theme.TeperaCard
import com.serkodesign.tepera.ui.theme.TeperaLoadingIndicator
import com.serkodesign.tepera.ui.theme.TeperaSpacing
import com.serkodesign.tepera.ui.theme.TeperaSymbols
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/** Година, яку застосунок уже знайшов сам (з історії довшої за кілька діб): початок і кінець у хвилинах доби. */
data class FoundHour(val startMinute: Int, val endMinute: Int)

data class FirstValueState(
    val loading: Boolean = true,
    val summary: HistorySummary? = null,
    val found: List<FoundHour> = emptyList()
)

/**
 * Перша цінність у перший день: зі свіжою історією з системи одразу показуємо людині її ж числа (середнє на добу, пік),
 * а якщо історії вже досить, то й знайдені години; інакше просимо обрати годину самій. Лише власні дані, без оцінок.
 */
class V3FirstValueViewModel(private val app: TeperaApp) : ViewModel() {
    private val _state = MutableStateFlow(FirstValueState())
    val state: StateFlow<FirstValueState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val cfg = RiskConfig()
            val now = System.currentTimeMillis()
            val feed = app.feedAppRepository.packages()
            if (feed.isNotEmpty() && app.balanceRepository.hasUsageAccess()) {
                val outcome = runCatching { app.riskScanner.scan(cfg, now) }.getOrNull()
                // Знайдені вікна людина щойно побачить сама: окреме сповіщення «знайдено години» їй не потрібне.
                if (outcome is ScanOutcome.Done && outcome.windows.any { !it.isManual }) FoundWindowsNotifier.markSeen(app)
            }
            val zone = ZoneId.systemDefault()
            val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            val lastLogicalDay = Instant.ofEpochMilli(now).atZone(zone).minusHours(cfg.dayCutoffHour.toLong()).toLocalDate().minusDays(1)
            val logicalDays = (cfg.observationDays - 1 downTo 0).map { lastLogicalDay.minusDays(it.toLong()) }
            val covered = app.usageSlotRepository.coveredDays()
            val records = app.usageSlotRepository.readRecords(logicalDays.first(), today.plusDays(1), feed)
            val summary = HistorySummaries.compute(records, logicalDays.filter { it in covered && it.plusDays(1) in covered }, cfg)
            val found = app.riskWindowRepository.getAll()
                .filter { !it.isManual && !it.isUserDisabled }
                .map { FoundHour(it.startMinute, it.endMinute) }
            _state.update { it.copy(loading = false, summary = summary, found = found) }
        }
    }

    /** Обрані години (одна чи кілька): ручні вікна, працюють одразу, як і створені на Головній. */
    fun addWindows(hours: List<Pair<Int, Int>>, onAdded: () -> Unit) {
        app.track(AnalyticsEvent.OnboardingHoursChosen(hoursChosenBucketFor(hours.size)))
        viewModelScope.launch {
            hours.forEach { (s, e) -> app.riskWindowRepository.createManual(s, e, DayType.ALL) }
            // Одне тихе нагадування завтра про найранішу з обраних (лише якщо службу доступності не ввімкнено на той момент —
            // перевіряє сам воркер).
            hours.minOfOrNull { it.first }?.let { Day2ReminderWorker.schedule(app, it) }
            onAdded()
        }
    }

    /** Крок пройдено без власного вибору: або години вже знайдено самою Tepera, або людина відклала. */
    fun trackNoPick(found: Boolean) {
        app.track(AnalyticsEvent.OnboardingHoursChosen(hoursChosenBucketFor(0, auto = found)))
    }

    class Factory(private val app: TeperaApp) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = V3FirstValueViewModel(app) as T
    }
}

private data class PresetHour(val labelRes: Int, val startMinute: Int, val endMinute: Int) {
    /** Чи лежить година [start]–[end] (хвилини доби, кінець 0 = північ) повністю всередині цього пресета. */
    fun contains(start: Int, end: Int): Boolean {
        val presetEnd = if (endMinute == 0) 1440 else endMinute
        val otherEnd = if (end == 0) 1440 else end
        return start >= startMinute && otherEnd <= presetEnd
    }
}

/** Година-перемикач: обрана — заповнена кнопка з галочкою, необрана — контурна. */
@Composable
private fun HourToggle(text: String, checked: Boolean, onClick: () -> Unit) {
    TeperaButton(
        text = text,
        onClick = onClick,
        type = if (checked) TeperaButtonType.Primary else TeperaButtonType.Secondary,
        leadingIcon = if (checked) TeperaSymbols.Check else null,
        modifier = Modifier.fillMaxWidth()
    )
}

private val PRESET_HOURS = listOf(
    PresetHour(R.string.v3_part_morning, 7 * 60, 9 * 60),
    PresetHour(R.string.v3_part_day, 12 * 60, 14 * 60),
    PresetHour(R.string.v3_part_evening, 19 * 60, 21 * 60),
    PresetHour(R.string.v3_part_night, 22 * 60, 0)
)

/** Крок онбордингу після вибору стрічок: що Tepera вже бачить в історії й вибір години скролінгу. */
@Composable
fun V3FirstValueScreen(onDone: () -> Unit) {
    val app = LocalContext.current.applicationContext as TeperaApp
    val viewModel: V3FirstValueViewModel = viewModel(factory = V3FirstValueViewModel.Factory(app))
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    // Годину створюємо в будь-якому разі; дозвіл на сповіщення (Android 13+) просимо саме тут, бо лише тут зрозуміло, навіщо:
    // одне нагадування завтра. Відмова нічого не ламає.
    // Обрані години (можна кілька): порядок вибору не важливий, ключ — пара «початок/кінець» у хвилинах.
    var selected by remember { mutableStateOf<Set<Pair<Int, Int>>>(emptySet()) }
    var pendingPick by remember { mutableStateOf<List<Pair<Int, Int>>?>(null) }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pendingPick?.let { viewModel.addWindows(it, onDone) }
        pendingPick = null
    }
    val confirm: () -> Unit = {
        val hours = selected.sortedBy { it.first }
        val needsPermission = Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            pendingPick = hours
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.addWindows(hours, onDone)
        }
    }
    val toggle: (Pair<Int, Int>) -> Unit = { h -> selected = if (h in selected) selected - h else selected + h }

    Scaffold(containerColor = Color.Transparent) { padding ->
        if (state.loading) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) { TeperaLoadingIndicator() }
            return@Scaffold
        }
        val summary = state.summary
        val found = state.found
        // Пік з історії пропонуємо першим; пропозиції не дублюємо, якщо година вже знайдена сама.
        val peak = summary?.peakHour?.let { it * 60 to (it + 1) * 60 % 1440 }
        Column(Modifier.padding(padding).fillMaxSize().padding(horizontal = TeperaSpacing.screenHorizontal)) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = TeperaSpacing.xxl),
                verticalArrangement = Arrangement.spacedBy(TeperaSpacing.betweenCards)
            ) {
                Text(
                    text = stringResource(if (found.isNotEmpty()) R.string.v3_first_title_found else R.string.v3_first_title),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() }
                )
                if (summary != null) {
                    TeperaCard {
                        Text(stringResource(R.string.v3_history_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            stringResource(R.string.v3_history_body, feedDuration(summary.avgMinutesPerDay)),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium
                        )
                        peak?.let { (s, e) ->
                            Text(
                                stringResource(R.string.v3_history_peak, formatWindowTime(s, e)),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Text(
                            pluralStringResource(R.plurals.v3_history_days, summary.days, summary.days),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                if (found.isNotEmpty()) {
                    TeperaCard {
                        found.forEach { h ->
                            Text(formatWindowTime(h.startMinute, h.endMinute), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                        Text(
                            stringResource(R.string.v3_first_found_body),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium
                        )
                    }
                } else {
                    Text(
                        stringResource(R.string.v3_first_ask),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(TeperaSpacing.betweenButtons)) {
                        peak?.let { (s, e) ->
                            HourToggle(
                                text = stringResource(R.string.v3_first_peak_option, formatWindowTime(s, e)),
                                checked = (s to e) in selected,
                                onClick = { toggle(s to e) }
                            )
                        }
                        // Пропозицію-пік не дублюємо готовою: якщо вона вже лежить усередині пресета, той пресет не показуємо
                        // (інакше людина обрала б дві накладені години).
                        PRESET_HOURS.filterNot { p -> peak != null && p.contains(peak.first, peak.second) }.forEach { p ->
                            HourToggle(
                                text = stringResource(R.string.v3_first_preset_format, stringResource(p.labelRes), formatWindowTime(p.startMinute, p.endMinute)),
                                checked = (p.startMinute to p.endMinute) in selected,
                                onClick = { toggle(p.startMinute to p.endMinute) }
                            )
                        }
                        Text(
                            stringResource(R.string.v3_first_reminder_note),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            Column(Modifier.padding(vertical = TeperaSpacing.s)) {
                val hasPick = found.isEmpty() && selected.isNotEmpty()
                TeperaButton(
                    text = stringResource(if (found.isNotEmpty() || hasPick) R.string.v3_feeds_continue else R.string.v3_first_later),
                    onClick = if (hasPick) confirm else ({ viewModel.trackNoPick(found.isNotEmpty()); onDone() }),
                    type = if (found.isNotEmpty() || hasPick) TeperaButtonType.Primary else TeperaButtonType.Tertiary,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
