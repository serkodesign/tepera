package com.serkodesign.tepera.ui.gates

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import com.serkodesign.tepera.ui.theme.TeperaActionAccent
import com.serkodesign.tepera.ui.theme.TeperaCard
import com.serkodesign.tepera.ui.theme.TeperaCardVariant
import com.serkodesign.tepera.ui.theme.TeperaGreenGradient
import com.serkodesign.tepera.ui.theme.TeperaSelectedGreen
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.ui.theme.TeperaButtonSize
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.serkodesign.tepera.R
import com.serkodesign.tepera.data.repository.GateRepository
import com.serkodesign.tepera.ui.theme.GlassScreenHeader
import com.serkodesign.tepera.ui.theme.M3ListGroup
import com.serkodesign.tepera.ui.theme.TeperaDialog
import com.serkodesign.tepera.ui.theme.TeperaIcons
import com.serkodesign.tepera.ui.theme.TeperaSymbols
import com.serkodesign.tepera.ui.theme.TeperaTextField
import com.serkodesign.tepera.ui.theme.teperaSwitchColors
import kotlinx.coroutines.launch

private const val MAX_FREE_OPENS = 99
private val FREE_OPENS_PRESETS = listOf(5, 10, 20)

/** Текст поточного значення: той самий на рядку вкладки «Затримки» й на цьому екрані. */
@Composable
internal fun freeOpensValue(perDay: Int): String =
    if (perDay == 0) stringResource(R.string.free_opens_off) else pluralStringResource(R.plurals.free_opens_count, perDay, perDay)

/**
 * «Відкриття без затримки» (Material 3): головний перемикач, велике число з «−»/«+», пресети-чіпи,
 * використане за сьогодні й скидання. Кольори лише з [MaterialTheme.colorScheme] — обидві теми.
 * Лічильник спільний на всі застосунки з затримкою.
 */
@Composable
fun FreeOpensScreen(gateRepository: GateRepository, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val perDay by gateRepository.freeOpensPerDay.collectAsState(initial = 0)
    val used by remember { gateRepository.freeOpensUsedToday() }.collectAsState(initial = 0)
    var showInput by remember { mutableStateOf(false) }
    fun set(count: Int) { scope.launch { gateRepository.setFreeOpensPerDay(count.coerceIn(0, MAX_FREE_OPENS)) } }

    if (showInput) {
        FreeOpensInputDialog(onDismiss = { showInput = false }, onConfirm = { set(it); showInput = false })
    }

    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            GlassScreenHeader(title = stringResource(R.string.free_opens_title), onBack = onBack)
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MainSwitch(checked = perDay > 0, onCheckedChange = { set(if (it) 1 else 0) })
                if (perDay > 0) {
                    CountCard(perDay = perDay, onSet = ::set, onInput = { showInput = true })
                    TodayCard(used = used.coerceAtMost(perDay), perDay = perDay)
                }
                Text(
                    text = stringResource(R.string.free_opens_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

/** Головний перемикач розділу: уся плашка — одна кнопка. */
@Composable
private fun MainSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(if (checked) scheme.primaryContainer else scheme.surfaceContainerHighest)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.free_opens_allow),
            style = MaterialTheme.typography.titleMedium,
            color = if (checked) scheme.onPrimaryContainer else scheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = null, colors = teperaSwitchColors())
    }
}

@Composable
private fun CountCard(perDay: Int, onSet: (Int) -> Unit, onInput: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    TeperaCard(variant = TeperaCardVariant.Action) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedIconButton(
                    onClick = { onSet(perDay - 1) }, enabled = perDay > 1, modifier = Modifier.size(56.dp),
                    colors = IconButtonDefaults.outlinedIconButtonColors(contentColor = TeperaActionAccent),
                    border = BorderStroke(1.dp, TeperaActionAccent.copy(alpha = if (perDay > 1) 0.6f else 0.2f))
                ) {
                    Icon(TeperaSymbols.Remove, contentDescription = stringResource(R.string.free_opens_decrease))
                }
                // Тап по числу — ввести своє; олівець підказує, що значення редагується.
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(role = Role.Button, onClickLabel = stringResource(R.string.free_opens_input_title), onClick = onInput)
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = perDay.toString(), style = MaterialTheme.typography.displayMedium, color = scheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = pluralStringResource(R.plurals.free_opens_unit, perDay),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant
                        )
                        Icon(TeperaIcons.Edit, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                    }
                }
                FilledIconButton(
                    onClick = { onSet(perDay + 1) }, enabled = perDay < MAX_FREE_OPENS,
                    modifier = Modifier.size(56.dp).then(
                        if (perDay < MAX_FREE_OPENS) Modifier.background(TeperaGreenGradient, CircleShape) else Modifier
                    ),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Color.Transparent, contentColor = Color.White)
                ) {
                    Icon(TeperaSymbols.Add, contentDescription = stringResource(R.string.free_opens_increase))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FREE_OPENS_PRESETS.forEach { preset ->
                    val selected = perDay == preset
                    FilterChip(
                        selected = selected,
                        onClick = { onSet(preset) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TeperaSelectedGreen,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White
                        ),
                        label = { Text(pluralStringResource(R.plurals.free_opens_times, preset, preset)) },
                        leadingIcon = if (selected) {
                            { Icon(TeperaSymbols.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                        } else null
                    )
                }
            }
            // 0 = вимкнено: картка ховається, головний перемикач гасне.
            TeperaButton(
                text = stringResource(R.string.free_opens_reset), onClick = { onSet(0) },
                size = TeperaButtonSize.Compact, type = TeperaButtonType.Tertiary
            )
        }
    }
}

@Composable
private fun TodayCard(used: Int, perDay: Int) {
    val scheme = MaterialTheme.colorScheme
    M3ListGroup {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.free_opens_used_format, used, perDay),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface
            )
            LinearProgressIndicator(
                progress = { used / perDay.toFloat() },
                modifier = Modifier.fillMaxWidth(),
                trackColor = scheme.surfaceContainerHighest,
                color = if (com.serkodesign.tepera.ui.theme.LocalTeperaColors.current.isDark) com.serkodesign.tepera.ui.theme.TeperaSelectedGreen else scheme.primary
            )
        }
    }
}

/** Своє число: лише цифри, від 1 до [MAX_FREE_OPENS]. */
@Composable
private fun FreeOpensInputDialog(onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    // Порожнє поле з клавіатурою одразу: набрав число — «Зберегти», без стирання старого.
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val value = text.toIntOrNull()?.takeIf { it in 1..MAX_FREE_OPENS }
    TeperaDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.free_opens_input_title),
        confirmText = stringResource(R.string.dialog_save),
        confirmEnabled = value != null,
        onConfirm = { value?.let(onConfirm) },
        dismissText = stringResource(R.string.dialog_cancel)
    ) {
        LaunchedEffect(Unit) { focus.requestFocus() }
        TeperaTextField(
            modifier = Modifier.focusRequester(focus),
            value = text,
            onValueChange = { new -> text = new.filter { it.isDigit() }.take(2) },
            label = stringResource(R.string.free_opens_input_label, MAX_FREE_OPENS),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
    }
}
