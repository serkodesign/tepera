package com.serkodesign.tepera.ui.gates

import com.serkodesign.tepera.ui.theme.bottomNavClearance
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.serkodesign.tepera.ui.theme.TeperaSymbols
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import com.serkodesign.tepera.ui.theme.TeperaDialog

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import com.serkodesign.tepera.ui.theme.TeperaLoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.serkodesign.tepera.R
import com.serkodesign.tepera.ui.theme.TeperaIconButton
import com.serkodesign.tepera.ui.theme.TeperaButtonSize
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.data.repository.GateRepository
import com.serkodesign.tepera.domain.risk.GateSuggestions
import com.serkodesign.tepera.ui.theme.NavChevron
import com.serkodesign.tepera.ui.theme.TeperaIcons
import com.serkodesign.tepera.ui.theme.teperaSwitchColors
import com.serkodesign.tepera.ui.theme.TeperaDatePickerDialog
import com.serkodesign.tepera.ui.theme.TeperaIconCircle
import com.serkodesign.tepera.ui.theme.TeperaHint
import androidx.compose.ui.platform.LocalContext
import com.serkodesign.tepera.util.A11yFeatureState
import com.serkodesign.tepera.util.GateAccessibility
import com.serkodesign.tepera.util.PauseWindow
import com.serkodesign.tepera.util.startOfTodayMillis
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import com.serkodesign.tepera.data.repository.InstalledAppInfo
import com.serkodesign.tepera.data.repository.InstalledAppsProvider
import com.serkodesign.tepera.ui.theme.GlassRow
import com.serkodesign.tepera.ui.theme.GlassScreenHeader
import com.serkodesign.tepera.ui.theme.GlassSectionHeader
import com.serkodesign.tepera.ui.theme.PillSegmentedControl
import com.serkodesign.tepera.ui.theme.TeperaPalette
import com.serkodesign.tepera.ui.theme.TeperaSearchField
import kotlinx.coroutines.launch

// Тривалість затримки: чіп у списку воріт перемикає їх по колу; старе значення поза набором (20 с з
// попередньої версії) першим тапом переходить на перше (3 с).
private val DELAY_OPTIONS = listOf(3, 5, 10)

/**
 * T-4 (tepera-dev-spec.md, FR-G частина 1): "Застосунки з затримкою". Дії, недоступні до наступного
 * запуску застосунку (напр. якщо `isRequestPinShortcutSupported() == false`), показуються спокійним
 * поясненням замість краху — буквальна вимога приймання.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun GatesScreen(
    gateRepository: GateRepository,
    installedAppsProvider: InstalledAppsProvider,
    onOpenSchedule: () -> Unit,
    onOpenFreeOpens: () -> Unit,
    // null — екран відкрито як вкладку нижнього навбару.
    onBack: (() -> Unit)? = null
) {
    val app = LocalContext.current.applicationContext as com.serkodesign.tepera.TeperaApp
    val viewModel: GatesViewModel = viewModel(
        factory = GatesViewModel.Factory(gateRepository, installedAppsProvider, app.gateSuggestionProvider)
    )
    val recommended by viewModel.recommended.collectAsState()
    val state by viewModel.uiState.collectAsState()
    val growingDelay by viewModel.growingDelay.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // Тестова збірка a11y: чи ввімкнена служба доступності (змінюється в системних налаштуваннях — перечитуємо при поверненні).
    var a11yEnabled by remember { mutableStateOf(A11yFeatureState.current(context) == A11yFeatureState.Active) }
    val requestA11y = rememberAccessibilityRequest()
    // Спосіб воріт — лише доступність (рішення власника, 23.11.2026): таба «Ярлик» нема, нові ворота завжди через службу.
    // Збірка без служби (standard) лишає ярлик єдиним можливим способом. Ворота, створені раніше через ярлик, показуються
    // в тому самому списку, щоб їх можна було видалити.
    val viaA11y = GateAccessibility.isAvailable
    val tabGates = state.gates
    val freeOpensPerDay by viewModel.freeOpensPerDay.collectAsState()

    // Видалення ярлика воріт відбувається поза застосунком (long-press на робочому столі) — без
    // цього ефекту список лишався б "активним" до наступного повного перестворення ViewModel.
    LifecycleResumeEffect(Unit) {
        viewModel.refresh()
        a11yEnabled = A11yFeatureState.current(context) == A11yFeatureState.Active
        onPauseOrDispose { }
    }

    var query by rememberSaveable { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    // Пошук активний (в фокусі або є запит) — решта екрана зникає, видача одразу під полем (M3 expanded search).
    val searchActive = searchFocused || query.isNotEmpty()
    // Рядки під липким пошуком — джерела його розмиття.
    val searchHaze = remember { HazeState() }
    var pendingApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var instructionApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var pinFailed by remember { mutableStateOf(false) }

    var showPauseDialog by remember { mutableStateOf(false) }
    var showPauseDatePicker by remember { mutableStateOf(false) }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            if (!searchActive) {
                GlassScreenHeader(title = stringResource(R.string.gates_screen_title), onBack = onBack)
            }

            when {
                state.loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    TeperaLoadingIndicator()
                }

                else -> LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = bottomNavClearance()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!searchActive && GateAccessibility.isAvailable) {
                        if (viaA11y && !a11yEnabled) item {
                            AccessibilityGateCard(enabled = a11yEnabled, onOpen = requestA11y)
                        }
                        item {
                            GlassRow(
                                label = stringResource(R.string.free_opens_title),
                                supporting = freeOpensValue(freeOpensPerDay),
                                onClick = onOpenFreeOpens,
                                leading = { TeperaIconCircle(TeperaIcons.OpenFeed) },
                                trailing = { NavChevron() }
                            )
                        }
                    }
                    if (!searchActive && !viaA11y) item {
                        TeperaHint(
                            text = stringResource(R.string.gates_hint),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                        )
                    }
                    if (!searchActive) item {
                        // CC-5: ворота активні = зараз вікно розкладу І немає паузи.
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            GlassRow(
                                label = stringResource(R.string.gates_pause_label),
                                onClick = { showPauseDialog = true },
                                leading = { TeperaIconCircle(TeperaSymbols.PauseCircle) },
                                trailing = {
                                    Text(
                                        text = pauseSummary(state.pause),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    NavChevron()
                                }
                            )
                            GlassRow(
                                label = stringResource(R.string.gates_schedule_label),
                                onClick = onOpenSchedule,
                                leading = { TeperaIconCircle(TeperaSymbols.Schedule) },
                                trailing = {
                                    Text(
                                        text = stringResource(
                                            if (state.schedule == null) R.string.gates_schedule_always
                                            else R.string.gates_schedule_custom
                                        ),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    NavChevron()
                                }
                            )
                            // CC-6: опційна «зростаюча» затримка; лічильник повторних відкриттів ніде не показується.
                            GlassRow(
                                label = stringResource(R.string.gates_growing_delay_label),
                                supporting = stringResource(R.string.gates_growing_delay_hint),
                                leading = { TeperaIconCircle(TeperaSymbols.Timer) },
                                trailing = {
                                    Switch(
                                        checked = growingDelay,
                                        onCheckedChange = { viewModel.setGrowingDelay(it) },
                                        colors = teperaSwitchColors()
                                    )
                                }
                            )
                        }
                    }

                    // Пошук — під налаштуваннями, липкий: клавіатура не закриває список. Діє на обидва списки.
                    if (state.pinShortcutSupported || viaA11y) stickyHeader(key = "search") {
                        TeperaSearchField(
                            query = query,
                            onQueryChange = { query = it },
                            placeholder = stringResource(R.string.search_apps_placeholder),
                            modifier = Modifier.padding(vertical = 8.dp),
                            active = searchActive,
                            onFocusChange = { searchFocused = it },
                            hazeState = searchHaze
                        )
                    }

                    if (!state.pinShortcutSupported && !viaA11y) {
                        item {
                            Text(
                                text = stringResource(R.string.gates_unsupported),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp)
                            )
                        }
                        return@LazyColumn
                    }

                    val needle = query.trim()
                    val visibleGates = tabGates.filter { needle.isEmpty() || it.app.label.contains(needle, ignoreCase = true) }
                    val visibleApps = state.availableApps.filter { needle.isEmpty() || it.label.contains(needle, ignoreCase = true) }
                    if (needle.isNotEmpty() && visibleGates.isEmpty() && visibleApps.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.search_no_results),
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp)
                                    .semantics { liveRegion = LiveRegionMode.Polite }
                            )
                        }
                        return@LazyColumn
                    }

                    // Розділ «Застосунки з затримкою» (і порожній стан) не показуємо, поки там нема жодного застосунку.
                    if (visibleGates.isNotEmpty()) {
                        item { Box(Modifier.hazeSource(searchHaze)) { GlassSectionHeader(stringResource(R.string.gates_section_active)) } }
                    }
                    items(visibleGates, key = { it.gate.packageName }) { gateState ->
                        Box(Modifier.hazeSource(searchHaze)) {
                            GateRow(
                                gateState = gateState,
                                onMarkHandled = { viewModel.markOriginalIconHandled(gateState.gate.packageName) },
                                onRemove = { viewModel.removeGate(gateState.gate.packageName) },
                                onDelayChange = { viewModel.setDelaySeconds(gateState.gate.packageName, it) }
                            )
                        }
                    }

                    // Під час пошуку — один спільний список; інакше рекомендовані окремо, без повтору нижче.
                    val byPackage = visibleApps.associateBy { it.packageName }
                    val recommendedApps = if (searchActive) emptyList() else recommended.mapNotNull { byPackage[it] }.take(GateSuggestions.LIMIT)
                    val otherApps = visibleApps - recommendedApps.toSet()
                    if (recommendedApps.isNotEmpty()) {
                        item { Box(Modifier.hazeSource(searchHaze)) { GlassSectionHeader(stringResource(R.string.gates_section_recommended)) } }
                        items(recommendedApps, key = { "r_" + it.packageName }) { app ->
                            Box(Modifier.hazeSource(searchHaze)) { AddAppRow(app) { pendingApp = app } }
                        }
                    }

                    if (!searchActive || visibleApps.isNotEmpty()) {
                        item { Box(Modifier.hazeSource(searchHaze)) { GlassSectionHeader(stringResource(R.string.gates_section_add)) } }
                    }
                    items(otherApps, key = { it.packageName }) { app ->
                        Box(Modifier.hazeSource(searchHaze)) { AddAppRow(app) { pendingApp = app } }
                    }
                }
            }
        }
    }


    if (showPauseDialog) {
        PauseDialog(
            isPaused = state.pause != null,
            onChoose = { choice ->
                showPauseDialog = false
                when (choice) {
                    PauseChoice.TODAY -> viewModel.pauseToday()
                    PauseChoice.WEEKEND -> viewModel.pauseWeekend()
                    PauseChoice.UNTIL_DATE -> showPauseDatePicker = true
                }
            },
            onEndPause = {
                showPauseDialog = false
                viewModel.endPause()
            },
            onDismiss = { showPauseDialog = false }
        )
    }

    if (showPauseDatePicker) {
        val today = startOfTodayMillis()
        TeperaDatePickerDialog(
            dayMillis = today,
            minDayMillis = today,
            maxDayMillis = null,
            onSelected = { dayMillis ->
                showPauseDatePicker = false
                viewModel.pauseUntil(Instant.ofEpochMilli(dayMillis).atZone(ZoneId.systemDefault()).toLocalDate())
            },
            onDismiss = { showPauseDatePicker = false }
        )
    }

    pendingApp?.let { app ->
        DelayPickerDialog(
            app = app,
            onDismiss = { pendingApp = null },
            onConfirm = { delaySeconds ->
                pendingApp = null
                scope.launch {
                    val created = viewModel.createGate(app, delaySeconds, viaAccessibility = viaA11y)
                    if (created) { if (!viaA11y) instructionApp = app } else pinFailed = true
                }
            }
        )
    }

    instructionApp?.let { app ->
        InstructionDialog(
            app = app,
            onDone = {
                viewModel.markOriginalIconHandled(app.packageName)
                instructionApp = null
            },
            onLater = { instructionApp = null }
        )
    }

    if (pinFailed) {
        TeperaDialog(
            onDismissRequest = { pinFailed = false },
            text = stringResource(R.string.gates_pin_failed),
            confirmText = stringResource(R.string.gates_instruction_done),
            onConfirm = { pinFailed = false }
        )
    }
}

@Composable
private fun AddAppRow(app: InstalledAppInfo, onAdd: () -> Unit) {
    GlassRow(
        label = app.label,
        onClick = onAdd,
        leading = { AppIcon(app) },
        // "+" справа — підказка, що тап додає застосунок (весь рядок клікабельний, іконка декоративна).
        trailing = { Icon(TeperaSymbols.Add, contentDescription = null, tint = TeperaPalette.buttonBrand) }
    )
}

@Composable
private fun GateRow(gateState: GateUiState, onMarkHandled: () -> Unit, onRemove: () -> Unit, onDelayChange: (Int) -> Unit) {
    Column {
        GlassRow(
            label = gateState.app.label,
            leading = { AppIcon(gateState.app) },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val currentDelay = gateState.gate.delaySeconds
                    // Тап по чіпу перемикає тривалість по колу (DELAY_OPTIONS); indexOf == -1 для значення поза
                    // набором дає перший елемент.
                    TeperaButton(
                        text = stringResource(R.string.gates_delay_format, currentDelay),
                        onClick = {
                            onDelayChange(DELAY_OPTIONS[(DELAY_OPTIONS.indexOf(currentDelay) + 1) % DELAY_OPTIONS.size])
                        },
                        modifier = Modifier.width(72.dp),
                        size = TeperaButtonSize.Small,
                        type = TeperaButtonType.Secondary
                    )
                    Spacer(Modifier.width(8.dp))
                    TeperaIconButton(icon = TeperaSymbols.Close, contentDescription = stringResource(R.string.gates_remove_action), onClick = onRemove)
                }
            }
        )
        if (!gateState.gate.originalIconHandled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(TeperaPalette.cardTranslucent)
                    .clickable(role = Role.Button, onClick = onMarkHandled)
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    TeperaSymbols.Warning,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = TeperaPalette.brandAccent
                )
                Text(
                    text = stringResource(R.string.gates_icon_not_handled),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun DelayPickerDialog(app: InstalledAppInfo, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var selected by remember { mutableStateOf(DELAY_OPTIONS[1]) }
    TeperaDialog(
        onDismissRequest = onDismiss,
        title = app.label,
        text = stringResource(R.string.gates_delay_picker_title),
        confirmText = stringResource(R.string.gates_delay_picker_confirm),
        onConfirm = { onConfirm(selected) },
        dismissText = stringResource(R.string.gates_delay_picker_cancel)
    ) {
        PillSegmentedControl(
            options = DELAY_OPTIONS.map { it to stringResource(R.string.gates_delay_format, it) },
            selected = selected,
            onSelect = { selected = it }
        )
    }
}

@Composable
private fun InstructionDialog(app: InstalledAppInfo, onDone: () -> Unit, onLater: () -> Unit) {
    TeperaDialog(
        onDismissRequest = onLater,
        title = stringResource(R.string.gates_instruction_title),
        text = stringResource(R.string.gates_instruction_body, app.label),
        confirmText = stringResource(R.string.gates_instruction_done),
        onConfirm = onDone,
        dismissText = stringResource(R.string.gates_instruction_later)
    )
}

@Composable
private fun AppIcon(app: InstalledAppInfo) {
    val icon = app.resolvedIcon
    Box(
        modifier = Modifier.size(40.dp).clip(CircleShape).background(TeperaPalette.brandAccentSoft),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            Image(
                bitmap = icon.toBitmap().asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.size(40.dp).clip(CircleShape)
            )
        } else {
            Icon(TeperaSymbols.Apps, contentDescription = null, tint = TeperaPalette.brandAccent)
        }
    }
}

@Composable
private fun pauseSummary(pause: PauseWindow?): String {
    if (pause == null) return stringResource(R.string.gates_pause_none)
    val now = System.currentTimeMillis()
    val format = remember { SimpleDateFormat("d MMM", Locale.getDefault()) }
    // Кінець паузи — початок наступного дня, тож людині показуємо останній день паузи.
    val lastDay = format.format(Date(pause.untilMillis - 1))
    return if (pause.fromMillis > now) {
        stringResource(R.string.gates_pause_from_until_format, format.format(Date(pause.fromMillis)), lastDay)
    } else {
        stringResource(R.string.gates_pause_until_format, lastDay)
    }
}

private enum class PauseChoice { TODAY, WEEKEND, UNTIL_DATE }

/** CC-5: вибір паузи — "сьогодні", "на вихідні" або "до дати"; чинну паузу можна скасувати одним тапом. */
@Composable
private fun PauseDialog(
    isPaused: Boolean,
    onChoose: (PauseChoice) -> Unit,
    onEndPause: () -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember { mutableStateOf(PauseChoice.TODAY) }
    TeperaDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.gates_pause_dialog_title),
        confirmText = stringResource(R.string.gates_pause_dialog_confirm),
        onConfirm = { onChoose(selected) },
        dismissText = stringResource(R.string.dialog_cancel)
    ) {
        listOf(
            PauseChoice.TODAY to R.string.gates_pause_choice_today,
            PauseChoice.WEEKEND to R.string.gates_pause_choice_weekend,
            PauseChoice.UNTIL_DATE to R.string.gates_pause_choice_date
        ).forEach { (choice, label) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .selectable(selected = selected == choice, role = Role.RadioButton) { selected = choice },
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = selected == choice,
                    onClick = null,
                    modifier = Modifier.padding(12.dp),
                    colors = com.serkodesign.tepera.ui.theme.teperaRadioColors()
                )
                Text(text = stringResource(label), style = MaterialTheme.typography.bodyLarge)
            }
        }
        if (isPaused) {
            TeperaButton(
                text = stringResource(R.string.gates_pause_end_now),
                onClick = onEndPause,
                type = TeperaButtonType.Secondary,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
