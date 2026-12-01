package com.serkodesign.tepera.ui.risk

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewModelScope
import com.serkodesign.tepera.R
import com.serkodesign.tepera.TeperaApp
import com.serkodesign.tepera.analytics.AnalyticsEvent
import com.serkodesign.tepera.analytics.hoursChosenBucketFor
import com.serkodesign.tepera.analytics.track
import com.serkodesign.tepera.data.Day2ReminderWorker
import com.serkodesign.tepera.domain.risk.DayType
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import com.serkodesign.tepera.ui.theme.TeperaDialog
import com.serkodesign.tepera.ui.theme.TeperaSpacing
import com.serkodesign.tepera.ui.theme.TeperaSymbols
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Година як пара «початок/кінець» у хвилинах доби (кінець 0 = північ). */
private typealias Hour = Pair<Int, Int>

/**
 * Крок онбордингу «Години» (одразу після вітання, ДО доступу до статистики): людина обирає одну чи кілька годин, коли
 * стрічки затягують. Вони працюють одразу й не потребують жодного дозволу, тож перша цінність приходить раніше за
 * найважчий запит (доступ до статистики просимо далі: «щоб самій знайти ще години»).
 *
 * Екран можна відкрити повторно (кнопка «назад» з наступних кроків, повернення з «Іншого часу»): уже створені ручні
 * години з'являються обраними, а «Далі» приводить набір у відповідність до вибору (додає нові, прибирає зняті).
 */
class V3HoursViewModel(private val app: TeperaApp) : ViewModel() {
    private val _selected = MutableStateFlow<Set<Hour>>(emptySet())
    private val _known = MutableStateFlow<Set<Hour>>(emptySet())

    /** Обрані години. Живуть тут, а не в екрані: екран знищується, коли людина йде в «Інший час», і вибір губився б. */
    val selected: StateFlow<Set<Hour>> = _selected.asStateFlow()

    /** Усі ручні години, про які екран уже знає (наявні в застосунку); власні (не з пресетів) показуються окремими рядками. */
    val known: StateFlow<Set<Hour>> = _known.asStateFlow()

    /** Перечитує наявні ручні години: нові (щойно створені в редакторі) додаються до вибору, власні зміни вибору лишаються. */
    fun refresh() {
        viewModelScope.launch {
            val keys = app.riskWindowRepository.getAll().filter { it.isManual }.map { it.startMinute to it.endMinute }.toSet()
            _selected.value = _selected.value + (keys - _known.value)
            _known.value = _known.value + keys
        }
    }

    fun toggle(hour: Hour) {
        _selected.value = if (hour in _selected.value) _selected.value - hour else _selected.value + hour
    }

    /** Приводить ручні години до [selected]: нові створює, зняті видаляє (інші, не ручні, не чіпає). */
    fun apply(selected: Set<Hour>, onApplied: () -> Unit) {
        app.track(AnalyticsEvent.OnboardingHoursChosen(hoursChosenBucketFor(selected.size)))
        viewModelScope.launch {
            val manual = app.riskWindowRepository.getAll().filter { it.isManual }
            val have = manual.map { it.startMinute to it.endMinute }.toSet()
            selected.filter { it !in have }.forEach { (s, e) -> app.riskWindowRepository.createManual(s, e, DayType.ALL) }
            manual.filter { (it.startMinute to it.endMinute) !in selected }.forEach { app.riskWindowRepository.deleteManual(it.id) }
            // Одне тихе нагадування завтра про найранішу з обраних (лише якщо службу доступності не ввімкнено на той момент —
            // перевіряє сам воркер).
            selected.minOfOrNull { it.first }?.let { Day2ReminderWorker.scheduleOnce(app, it) }
            onApplied()
        }
    }

    class Factory(private val app: TeperaApp) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = V3HoursViewModel(app) as T
    }
}

private data class PresetHour(val labelRes: Int, val startMinute: Int, val endMinute: Int)

private val PRESET_HOURS = listOf(
    PresetHour(R.string.v3_part_morning, 7 * 60, 9 * 60),
    PresetHour(R.string.v3_part_day, 12 * 60, 14 * 60),
    PresetHour(R.string.v3_part_evening, 19 * 60, 21 * 60),
    PresetHour(R.string.v3_part_night, 22 * 60, 0)
)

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

@Composable
fun V3HoursScreen(onDone: () -> Unit, onOtherTime: () -> Unit) {
    val app = LocalContext.current.applicationContext as TeperaApp
    val viewModel: V3HoursViewModel = viewModel(factory = V3HoursViewModel.Factory(app))
    val context = LocalContext.current
    val selected by viewModel.selected.collectAsState()
    val known by viewModel.known.collectAsState()

    // Повернення з «Іншого часу» (чи з наступних кроків): перечитуємо наявні години.
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose {}
    }

    var showRationale by remember { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.apply(selected, onDone)
    }
    val confirm: () -> Unit = {
        val needsPermission = selected.isNotEmpty() && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) showRationale = true else viewModel.apply(selected, onDone)
    }

    // Пояснення ПЕРЕД системним запитом: системне вікно каже лише «показувати сповіщення», а навіщо — ні. Відмова не блокує.
    if (showRationale) {
        TeperaDialog(
            onDismissRequest = { showRationale = false },
            title = stringResource(R.string.v3_notify_title),
            text = stringResource(R.string.v3_notify_body),
            confirmText = stringResource(R.string.v3_notify_allow),
            onConfirm = {
                showRationale = false
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            },
            dismissText = stringResource(R.string.v3_notify_skip),
            onDismiss = {
                showRationale = false
                viewModel.apply(selected, onDone)
            }
        )
    }

    // Пресети й власні години (створені через «Інший час»), що не збігаються з пресетами.
    val presetKeys = PRESET_HOURS.map { it.startMinute to it.endMinute }.toSet()
    val custom = (known - presetKeys).sortedBy { it.first }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().padding(horizontal = TeperaSpacing.screenHorizontal)) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = TeperaSpacing.xxl),
                verticalArrangement = Arrangement.spacedBy(TeperaSpacing.betweenCards)
            ) {
                Text(
                    text = stringResource(R.string.v3_first_title),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = stringResource(R.string.v3_first_ask),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge
                )
                Column(verticalArrangement = Arrangement.spacedBy(TeperaSpacing.betweenButtons)) {
                    PRESET_HOURS.forEach { p ->
                        val key = p.startMinute to p.endMinute
                        HourToggle(
                            text = stringResource(R.string.v3_first_preset_format, stringResource(p.labelRes), formatWindowTime(p.startMinute, p.endMinute)),
                            checked = key in selected,
                            onClick = { viewModel.toggle(key) }
                        )
                    }
                    custom.forEach { key ->
                        HourToggle(
                            text = formatWindowTime(key.first, key.second),
                            checked = key in selected,
                            onClick = { viewModel.toggle(key) }
                        )
                    }
                    TeperaButton(
                        text = stringResource(R.string.v3_first_other_time),
                        onClick = onOtherTime,
                        type = TeperaButtonType.Tertiary,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        stringResource(R.string.v3_first_reminder_note),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Column(Modifier.padding(vertical = TeperaSpacing.s)) {
                // «Далі» й тоді, коли вибір порожній, але години вже були (людина зняла їх усі): їх треба прибрати.
                val canContinue = selected.isNotEmpty() || known.isNotEmpty()
                TeperaButton(
                    text = stringResource(if (canContinue) R.string.v3_feeds_continue else R.string.v3_first_later),
                    onClick = if (canContinue) confirm else ({ viewModel.apply(emptySet(), onDone) }),
                    type = if (canContinue) TeperaButtonType.Primary else TeperaButtonType.Tertiary,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
