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
import com.serkodesign.tepera.ui.theme.TeperaSpacing
import com.serkodesign.tepera.ui.theme.TeperaSymbols
import kotlinx.coroutines.launch

/**
 * Крок онбордингу «Години» (одразу після вітання, ДО доступу до статистики): людина обирає одну чи кілька годин, коли
 * стрічки затягують. Вони працюють одразу й не потребують жодного дозволу, тож перша цінність приходить раніше за
 * найважчий запит (доступ до статистики просимо далі: «щоб самій знайти ще години»).
 */
class V3HoursViewModel(private val app: TeperaApp) : ViewModel() {

    /** Обрані години (одна чи кілька): ручні вікна. Уже наявну таку саму годину не дублюємо (людина могла повернутись назад). */
    fun addWindows(hours: List<Pair<Int, Int>>, onAdded: () -> Unit) {
        app.track(AnalyticsEvent.OnboardingHoursChosen(hoursChosenBucketFor(hours.size)))
        viewModelScope.launch {
            val existing = app.riskWindowRepository.getAll().filter { it.isManual }.map { it.startMinute to it.endMinute }.toSet()
            hours.filter { it !in existing }.forEach { (s, e) -> app.riskWindowRepository.createManual(s, e, DayType.ALL) }
            // Одне тихе нагадування завтра про найранішу з обраних (лише якщо службу доступності не ввімкнено на той момент —
            // перевіряє сам воркер).
            hours.minOfOrNull { it.first }?.let { Day2ReminderWorker.schedule(app, it) }
            onAdded()
        }
    }

    /** Крок пройдено без вибору («Вирішу пізніше»). */
    fun trackNoPick() {
        app.track(AnalyticsEvent.OnboardingHoursChosen(hoursChosenBucketFor(0)))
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
fun V3HoursScreen(onDone: () -> Unit) {
    val app = LocalContext.current.applicationContext as TeperaApp
    val viewModel: V3HoursViewModel = viewModel(factory = V3HoursViewModel.Factory(app))
    val context = LocalContext.current

    // Обрані години (можна кілька): ключ — пара «початок/кінець» у хвилинах.
    var selected by remember { mutableStateOf<Set<Pair<Int, Int>>>(emptySet()) }
    // Дозвіл на сповіщення (Android 13+) просимо саме тут, бо лише тут зрозуміло, навіщо: одне нагадування завтра.
    // Відмова нічого не ламає, години створюються в будь-якому разі.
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
                            onClick = { selected = if (key in selected) selected - key else selected + key }
                        )
                    }
                    Text(
                        stringResource(R.string.v3_first_reminder_note),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            Column(Modifier.padding(vertical = TeperaSpacing.s)) {
                val hasPick = selected.isNotEmpty()
                TeperaButton(
                    text = stringResource(if (hasPick) R.string.v3_feeds_continue else R.string.v3_first_later),
                    onClick = if (hasPick) confirm else ({ viewModel.trackNoPick(); onDone() }),
                    type = if (hasPick) TeperaButtonType.Primary else TeperaButtonType.Tertiary,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
