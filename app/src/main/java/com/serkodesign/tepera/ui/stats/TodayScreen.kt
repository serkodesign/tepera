package com.serkodesign.tepera.ui.stats

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.serkodesign.tepera.R
import com.serkodesign.tepera.TeperaApp
import com.serkodesign.tepera.ui.home.heroDuration
import com.serkodesign.tepera.ui.risk.typicalOnlineNow
import com.serkodesign.tepera.ui.theme.GlassScreenHeader
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import com.serkodesign.tepera.ui.theme.TeperaCard
import com.serkodesign.tepera.ui.theme.TeperaCardVariant
import com.serkodesign.tepera.data.GapDetectionConfig
import com.serkodesign.tepera.util.startOfLogicalDayMillis
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TodayUiState(
    val loading: Boolean = true,
    val hasUsageAccess: Boolean = true,
    val details: DayDetailsUiState = DayDetailsUiState(),
    /** Скільки Online зазвичай набігає до цього часу; `null` — ще замало історії. */
    val typicalMinutes: Int? = null
)

/** Доба, що триває, з тих самих джерел, що «Вчора» у Статистиці. Online — рівно те число, що на картці першої вкладки. */
class TodayViewModel(private val app: TeperaApp) : ViewModel() {
    private val _state = MutableStateFlow(TodayUiState())
    val state: StateFlow<TodayUiState> = _state.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            val balance = app.balanceRepository
            if (!balance.hasUsageAccess()) {
                _state.value = TodayUiState(loading = false, hasUsageAccess = false)
                return@launch
            }
            val now = System.currentTimeMillis()
            val midnight = startOfLogicalDayMillis(now)
            val sleep = app.sleepWindowRepository.getEnabledWindows()
            val config = GapDetectionConfig.forSensitivity(app.settingsStore.gapSensitivity.first())
            // calculateDayStartMillis повертає кінець пошуку, коли день ще не почався.
            val dayStart = balance.calculateDayStartMillis(sleep, midnight, now)
            val firstUse = dayStart.takeIf { it < now }
            val online = balance.getOnlineMinutesPerSlot(midnight, 30, DAILY_GRID_SLOT_COUNT)
            val gaps = if (firstUse == null) emptyList() else app.pauseRepository.scan(firstUse, now, sleep, config).gaps
            // «Зазвичай» рахується довше: спершу показуємо добу, попереднє значення тримаємо, щоб рядок не блимав.
            _state.value = TodayUiState(
                loading = false,
                typicalMinutes = _state.value.typicalMinutes,
                // День ще не почався (ніч до 05:00) — порожній стан.
                details = if (firstUse == null) DayDetailsUiState(dayStartMillis = midnight) else DayDetailsUiState(
                    dayStartMillis = midnight,
                    timeline = buildDayTimeline(midnight, firstUse, online, gaps, sleepWindows = sleep, nowMillis = now),
                    pauses = gaps.maxByOrNull { it.durationMinutes }?.let { PauseSummary(gaps.size, it) },
                    onlineBySlot = online.toList(),
                    pauseMinutes = gaps.sumOf { gap ->
                        val end = gap.startTime + gap.durationMinutes * 60_000L
                        (gap.durationMinutes - balance.getOnlineMinutes(gap.startTime, end)).coerceAtLeast(0)
                    },
                    onlineMinutes = balance.getOnlineMinutes(dayStart, now),
                    firstUseMillis = firstUse
                )
            )
            val typical = typicalOnlineNow(app.patternRepository, now)
            _state.update { it.copy(typicalMinutes = typical) }
        }
    }

    class Factory(private val app: TeperaApp) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = TodayViewModel(app) as T
    }
}

/** Екран «Сьогодні»: відкривається тапом по «Online сьогодні» на першій вкладці. */
@Composable
fun TodayScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val viewModel: TodayViewModel = viewModel(factory = TodayViewModel.Factory(context.applicationContext as TeperaApp))
    val state by viewModel.state.collectAsState()
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        onPauseOrDispose { }
    }
    TodayContent(state, onBack) { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
}

@Composable
internal fun TodayContent(state: TodayUiState, onBack: () -> Unit, onOpenUsageAccess: () -> Unit) {
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val details = state.details
    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            GlassScreenHeader(title = stringResource(R.string.today_screen_title), onBack = onBack)
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when {
                    state.loading -> Unit
                    !state.hasUsageAccess -> TeperaCard(variant = TeperaCardVariant.Action) {
                        Text(stringResource(R.string.usage_access_prompt_title), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.usage_access_prompt_body), style = MaterialTheme.typography.bodyMedium)
                        TeperaButton(
                            text = stringResource(R.string.usage_access_open_settings),
                            onClick = onOpenUsageAccess,
                            type = TeperaButtonType.Secondary
                        )
                    }
                    !details.hasTimelineData -> TeperaCard {
                        Text(stringResource(R.string.stats_no_data), style = MaterialTheme.typography.bodyMedium)
                    }
                    else -> {
                        DayTimelineCard(
                            details,
                            title = stringResource(R.string.v3_online_today_title),
                            descriptionRes = R.string.timeline_description_today,
                            note = state.typicalMinutes?.let { stringResource(R.string.v3_online_typical_format, heroDuration(it)) }
                        )
                        details.pauses?.let { PausesCard(it, timeFormat) }
                    }
                }
                // Чому ніч не рахується: інакше число (або порожній екран уночі) може здивувати.
                if (!state.loading && state.hasUsageAccess) Text(
                    stringResource(R.string.today_start_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        }
    }
}
