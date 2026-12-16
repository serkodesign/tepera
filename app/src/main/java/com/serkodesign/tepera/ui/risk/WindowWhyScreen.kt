package com.serkodesign.tepera.ui.risk

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.serkodesign.tepera.ui.theme.TeperaDialog
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.serkodesign.tepera.R
import com.serkodesign.tepera.ui.theme.TeperaCard
import com.serkodesign.tepera.TeperaApp
import com.serkodesign.tepera.domain.risk.DayType
import com.serkodesign.tepera.domain.risk.PartOfDay
import com.serkodesign.tepera.ui.theme.GlassScreenHeader
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import com.serkodesign.tepera.ui.theme.TeperaPalette
import com.serkodesign.tepera.ui.theme.TeperaSymbols
import com.serkodesign.tepera.ui.theme.teperaSwitchColors

/**
 * v3.0 MVP, Етап 3, M6 «Чому саме це вікно?» (Figma 912:1089): теплова карта з цим вікном, три речення-факти
 * (повторюваність і середній час, топ застосунків, дні без вікна), підпис «це не оцінка» і перемикач, який вимикає
 * вікно (вимкнене лишається в списку приглушеним, нагадувань про нього не буде).
 */
@Composable
fun WindowWhyScreen(windowId: String, onBack: () -> Unit, onEdit: (String) -> Unit = {}, embedded: Boolean = false) {
    val app = LocalContext.current.applicationContext as TeperaApp
    val vm: WindowWhyViewModel = viewModel(key = "why_$windowId", factory = WindowWhyViewModel.Factory(app, windowId))
    val ui by vm.ui.collectAsState()
    var confirmDelete by remember { mutableStateOf(false) }

    // embedded: панель деталей на широкому вікні — без системних відступів (вони вже враховані зовні).
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = if (embedded) androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0) else androidx.compose.material3.ScaffoldDefaults.contentWindowInsets
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            val data = ui
            GlassScreenHeader(
                title = if (data == null) "" else stringResource(R.string.v3_why_title_format, formatWindowTime(data.startMinute, data.endMinute)),
                onBack = onBack
            )
            if (data != null) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeatWeek(
                        data.dates, data.grid, listOf(data.startMinute to data.endMinute),
                        stringResource(
                            R.string.v3_heat_window_description, stringResource(R.string.v3_heat_description),
                            formatWindowTime(data.startMinute, data.endMinute)
                        )
                    )
                    Explanation(data)
                    Text(
                        stringResource(R.string.v3_why_footer), color = TeperaPalette.textSecondary,
                        fontSize = 12.sp, lineHeight = 16.sp
                    )
                    EnabledRow(data, onChange = vm::setEnabled)
                    if (data.enabled) PauseRow(data, onChange = vm::setPaused)
                    if (data.isManual) {
                        TeperaButton(
                            text = stringResource(R.string.v3_editor_edit_action),
                            onClick = { onEdit(data.windowId) },
                            type = TeperaButtonType.Secondary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    // Видалити можна будь-яке вікно, не лише поставити на паузу чи вимкнути.
                    TeperaButton(
                        text = stringResource(R.string.v3_editor_delete),
                        onClick = { confirmDelete = true },
                        type = TeperaButtonType.Secondary,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
    if (confirmDelete) {
        TeperaDialog(
            onDismissRequest = { confirmDelete = false },
            title = stringResource(R.string.v3_why_delete_title),
            text = stringResource(R.string.v3_why_delete_body),
            confirmText = stringResource(R.string.v3_editor_delete),
            dismissText = stringResource(R.string.dialog_cancel),
            onConfirm = { confirmDelete = false; vm.delete(onBack) }
        )
    }
}

/**
 * Пояснення «Чому це вікно?»: три секції з підписом (labelLarge, приглушений), головним фактом (крупно) і чіпами —
 * повторюваність із середнім часом, найчастіші застосунки, дні без вікна. Замість суцільного тексту одним шрифтом.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun Explanation(data: WhyUi) {
    val primary = TeperaPalette.textPrimary
    val secondary = TeperaPalette.textSecondary
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    TeperaCard {
        // 1. Повторюваність.
        WhySection(stringResource(R.string.v3_why_label_repeat)) {
            Text(
                stringResource(
                    if (data.dayType == DayType.WEEKDAYS) R.string.v3_card_recurrence_weekdays else R.string.v3_card_recurrence_days,
                    data.hitCount, data.observedDays
                ),
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = primary
            )
            Text(
                stringResource(R.string.v3_why_range_format, formatClock(data.startMinute), formatClock(data.endMinute)),
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = secondary
            )
            FactChip(stringResource(R.string.v3_why_avg_label), stringResource(R.string.v3_card_avg_value, data.avgMinutes), Modifier.padding(top = 4.dp))
        }
        // 2. Найчастіші застосунки.
        if (data.apps.isNotEmpty()) {
            androidx.compose.material3.HorizontalDivider(color = androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant)
            WhySection(stringResource(R.string.v3_why_label_apps)) {
                data.apps.forEach { (name, minutes) ->
                    FactChip(name, stringResource(R.string.v3_card_avg_value, minutes))
                }
            }
        }
        // 3. Дні без вікна.
        if (data.missedWeekdays.isNotEmpty()) {
            androidx.compose.material3.HorizontalDivider(color = androidx.compose.material3.MaterialTheme.colorScheme.outlineVariant)
            WhySection(stringResource(R.string.v3_why_label_missed)) {
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    data.missedWeekdays.forEach { day ->
                        val fill = if (com.serkodesign.tepera.ui.theme.LocalTeperaColors.current.isDark) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.10f)
                        Box(
                            Modifier.clip(CircleShape).background(fill).padding(horizontal = 10.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                day.getDisplayName(java.time.format.TextStyle.SHORT, locale),
                                style = androidx.compose.material3.MaterialTheme.typography.labelMedium, color = primary
                            )
                        }
                    }
                }
                Text(
                    stringResource(R.string.v3_why_missed_note),
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, color = secondary
                )
            }
        }
    }
}

/** Секція пояснення: приглушений підпис і вміст під ним (проміжок 6dp). */
@Composable
private fun WhySection(label: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            label,
            style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = TeperaPalette.textSecondary,
            modifier = Modifier.semantics { heading() }
        )
        content()
    }
}


private fun formatClock(minute: Int) = String.format(java.util.Locale.ROOT, "%02d:%02d", minute / 60 % 24, minute % 60)

/** `GlassRow` макета: коло з іконкою, підпис 16sp і перемикач; зміна одразу зберігається. */
@Composable
private fun EnabledRow(data: WhyUi, onChange: (Boolean) -> Unit) {
    TeperaCard {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(TeperaPalette.surfaceBrandLight),
                contentAlignment = Alignment.Center
            ) {
                val night = data.partOfDay == PartOfDay.EVENING || data.partOfDay == PartOfDay.NIGHT
                Icon(
                    if (night) TeperaSymbols.Bedtime else TeperaSymbols.Schedule, contentDescription = null,
                    tint = TeperaPalette.brandAccent, modifier = Modifier.size(24.dp)
                )
            }
            Text(
                stringResource(R.string.v3_why_toggle), color = TeperaPalette.textPrimary, fontSize = 16.sp, lineHeight = 20.sp,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = data.enabled, onCheckedChange = onChange, colors = teperaSwitchColors(),
                modifier = Modifier.semantics { role = Role.Switch }
            )
        }
    }
}

/** Пауза: вікно не показує підказок, поки людина не зніме її або не мине два тижні; на відміну від вимкнення, повертається саме. */
@Composable
private fun PauseRow(data: WhyUi, onChange: (Boolean) -> Unit) {
    TeperaCard {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(TeperaPalette.surfaceBrandLight),
                contentAlignment = Alignment.Center
            ) {
                Icon(TeperaSymbols.Schedule, contentDescription = null, tint = TeperaPalette.brandAccent, modifier = Modifier.size(24.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.v3_why_pause), color = TeperaPalette.textPrimary, fontSize = 16.sp, lineHeight = 20.sp)
                Text(stringResource(R.string.v3_why_pause_hint), color = TeperaPalette.textSecondary, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Switch(
                checked = data.paused, onCheckedChange = onChange, colors = teperaSwitchColors(),
                modifier = Modifier.semantics { role = Role.Switch }
            )
        }
    }
}

/** «а, б і в»: усе, крім останнього, через кому, останнє — через [and]; для одного й двох елементів — просто [and]. */
internal fun joinNatural(items: List<String>, and: String): String = when (items.size) {
    0 -> ""
    1 -> items[0]
    else -> items.dropLast(1).joinToString(", ") + and + items.last()
}
