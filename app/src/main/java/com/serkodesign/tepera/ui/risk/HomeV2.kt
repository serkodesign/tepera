package com.serkodesign.tepera.ui.risk

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.serkodesign.tepera.ui.theme.LocalTeperaColors
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.serkodesign.tepera.R
import com.serkodesign.tepera.data.SuggestionPicker
import com.serkodesign.tepera.data.suggestionTextRes
import com.serkodesign.tepera.domain.risk.ActivitySuggestions
import com.serkodesign.tepera.domain.risk.NextWindow
import com.serkodesign.tepera.domain.risk.RiskConfig
import com.serkodesign.tepera.ui.theme.M3Chevron
import com.serkodesign.tepera.ui.theme.M3Extra
import com.serkodesign.tepera.ui.theme.M3GroupLabel
import com.serkodesign.tepera.ui.theme.M3ListDivider
import com.serkodesign.tepera.ui.theme.M3ListGroup
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import com.serkodesign.tepera.ui.theme.TeperaCard
import com.serkodesign.tepera.ui.theme.TeperaIconButton
import com.serkodesign.tepera.ui.theme.TeperaIcons
import com.serkodesign.tepera.ui.theme.TeperaPalette
import com.serkodesign.tepera.ui.theme.TeperaSymbols
import com.serkodesign.tepera.util.PlanOverlayStore
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.roundToInt

/*
 * Головна v2 — Figma "Tepera", 07 · Головна v2 (1081:2166): наступна година, тиждень одним числом, сьогоднішні години
 * рядками. Планів «якщо — то» немає (рішення власника, 11.11.2026): головний текст картки — підказка, що зробити
 * замість стрічки, з того самого набору, що й лист поверх стрічки.
 */

private val HeroShape = RoundedCornerShape(28.dp)

/** `HomeHeader`: дата (Body Small) над «Сьогодні» (Headline Small) і кругла кнопка налаштувань 44dp на склі. */
@Composable
internal fun HomeV2Header(date: String, onOpenSettings: () -> Unit, settingsModifier: Modifier = Modifier) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(date, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                stringResource(R.string.v2_home_title), style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.semantics { heading() }
            )
        }
        TeperaIconButton(
            icon = TeperaIcons.Settings,
            contentDescription = stringResource(R.string.settings_nav_action),
            onClick = onOpenSettings,
            modifier = Modifier.width(44.dp).then(settingsModifier),
            shape = CircleShape,
            containerColor = M3Extra.colors.glass,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    }
}

/**
 * `next hour` (Figma «Tepera», 1237:183 / 1237:242 / 1237:313): розділ із заголовком над карткою. Три стани:
 *  — година триває: «Твоя година зараз»; частина доби, «до HH:MM», «Стан: ● зараз», підказка й факт зі стрічок;
 *  — година попереду: «Наступна година»; частина доби, діапазон, «Почнеться: через N», підказка;
 *  — сьогодні все: «На сьогодні все»; «Завтра · частина доби», діапазон, підказка (права колонка прибрана за
 *    рішенням власника: нагадування зараз вимкнені, тож «Нагадаю о …» не обіцяємо).
 * «Не сьогодні» з картки прибрано (макет її не має); дія лишилась у віджеті й на листі поверх стрічки.
 * Планів «якщо — то» немає: у панелі — наша підказка, що зробити замість стрічки.
 */
@Composable
internal fun NextHourCard(
    window: RiskWindowUi,
    occurrence: NextWindow.Occurrence,
    now: LocalDateTime,
    logicalToday: LocalDate
) {
    val context = LocalContext.current
    val inside = occurrence.isInside(now)
    val tomorrow = !inside && occurrence.startAt.minusHours(RiskConfig().dayCutoffHour.toLong()).toLocalDate().isAfter(logicalToday)
    val part = stringResource(partOfDayRes(window.partOfDay))
    var idea by remember(window.id) { mutableStateOf<ActivitySuggestions.Id?>(null) }
    LaunchedEffect(window.id, inside) {
        idea = PlanOverlayStore.activeCommitment(context) ?: SuggestionPicker.pickFor(context, window.id)?.id
    }

    // Темна тема — точно за макетом; світла — та сама побудова на токенах теми.
    val dark = LocalTeperaColors.current.isDark
    val labelColor = if (dark) Color(0xFFA3AAA5) else MaterialTheme.colorScheme.onSurfaceVariant
    val textColor = if (dark) Color.White else MaterialTheme.colorScheme.onSurface
    val accent = if (dark) Color(0xFFF2C744) else M3Extra.colors.signalVivid
    val dividerColor = if (dark) Color(0xFF1F4A2E) else MaterialTheme.colorScheme.outlineVariant
    val panelColor = textColor.copy(alpha = 0.04f)
    val borderColor = when {
        inside && dark -> Color(0xFF1FB866)
        inside -> MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
        dark -> Color.White.copy(alpha = 0.07f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val cardShape = RoundedCornerShape(18.dp)
    val cardBackground = if (dark) {
        Modifier.background(Brush.verticalGradient(listOf(Color(0x4D415247), Color(0x4D131815))), cardShape)
    } else {
        Modifier.background(TeperaPalette.cardSurface, cardShape)
    }

    val sectionTitle = stringResource(
        when {
            inside -> R.string.v2_next_section_inside
            tomorrow -> R.string.v2_next_section_done
            else -> R.string.v2_next_section_upcoming
        }
    )
    val label = if (tomorrow) stringResource(R.string.v2_next_label_tomorrow, part) else part
    val big = if (inside) stringResource(R.string.v2_next_until, clock(occurrence.endAt)) else formatWindowTime(window.startMinute, window.endMinute)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            sectionTitle,
            style = com.serkodesign.tepera.ui.theme.sectionTitleStyle(),
            color = textColor,
            modifier = Modifier.semantics { heading() }
        )
        Column(
            Modifier.fillMaxWidth().clip(cardShape).then(cardBackground).border(1.dp, borderColor, cardShape)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Лівий блок (частина доби + час) має пріоритет за шириною; права колонка бере залишок і за потреби переноситься.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.padding(end = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(label, style = hourTextStyle(13, 16, FontWeight.Normal), color = labelColor)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(width = 6.dp, height = 20.dp).clip(RoundedCornerShape(3.dp)).background(accent))
                        Text(big, style = hourTextStyle(21, 26, FontWeight.Medium), color = textColor, maxLines = 1, softWrap = false)
                    }
                }
                if (!tomorrow) {
                    androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                    Box(Modifier.width(1.dp).height(46.dp).background(dividerColor))
                    Column(Modifier.padding(start = 16.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            stringResource(if (inside) R.string.v2_next_state else R.string.v2_next_starts),
                            style = hourTextStyle(13, 16, FontWeight.Normal), color = labelColor, textAlign = TextAlign.End
                        )
                        if (inside) {
                            Row(
                                Modifier.clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.14f))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(7.dp).clip(CircleShape).background(accent))
                                Text(stringResource(R.string.v2_when_now), style = hourTextStyle(13, 16, FontWeight.Medium), color = accent)
                            }
                        } else {
                            Text(
                                roughDurationText(Duration.between(now, occurrence.startAt).toMinutes().coerceAtLeast(1)),
                                style = hourTextStyle(18, 22, FontWeight.Medium), color = textColor, textAlign = TextAlign.End, maxLines = 1
                            )
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(panelColor).padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    idea?.let { suggestionIcon(it) } ?: TeperaSymbols.AutoAwesome, contentDescription = null,
                    tint = accent, modifier = Modifier.size(22.dp)
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = idea?.let { stringResource(suggestionTextRes(it)) } ?: stringResource(R.string.v2_next_idea_fallback),
                        style = hourTextStyle(15, 20, FontWeight.Medium), color = textColor
                    )
                    if (inside) {
                        Text(
                            stringResource(R.string.v2_next_fact, (window.todayMinutes ?: 0.0).roundToInt()),
                            style = hourTextStyle(13, 16, FontWeight.Normal), color = labelColor
                        )
                    }
                }
            }
        }
    }
}

/** Відлік до години коротко, як у макеті («через 3 год»): від години — повні години, менше — хвилини. */
@Composable
private fun roughDurationText(totalMinutes: Long): String =
    if (totalMinutes >= 60) stringResource(R.string.v3_dur_hours, (totalMinutes / 60).toInt())
    else stringResource(R.string.v3_dur_minutes, totalMinutes.toInt())

/** Типографіка картки наступної години: розміри з макета (13/15/18/21sp) поверх шрифту теми. */
@Composable
private fun hourTextStyle(size: Int, line: Int, weight: FontWeight): TextStyle =
    MaterialTheme.typography.bodyMedium.copy(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

/** Іконка підказки в панелі картки (з наявного набору; у макеті показано лише книгу й ходьбу). */
private fun suggestionIcon(id: ActivitySuggestions.Id): ImageVector = when (id) {
    ActivitySuggestions.Id.BOOK -> TeperaSymbols.MenuBook
    ActivitySuggestions.Id.PODCAST -> TeperaSymbols.MusicNote
    ActivitySuggestions.Id.TODO_TOMORROW -> TeperaSymbols.Checklist
    ActivitySuggestions.Id.CHARGE_PHONE -> TeperaSymbols.PhonelinkOff
    ActivitySuggestions.Id.BREATHE -> TeperaSymbols.Spa
    ActivitySuggestions.Id.WALK -> TeperaSymbols.Hiking
    ActivitySuggestions.Id.WATER -> TeperaSymbols.Coffee
    ActivitySuggestions.Id.STRETCH -> TeperaSymbols.SelfImprovement
    ActivitySuggestions.Id.EAT_NO_PHONE -> TeperaSymbols.Nutrition
    ActivitySuggestions.Id.CALL_FRIEND -> TeperaSymbols.Call
    ActivitySuggestions.Id.HOBBY -> TeperaSymbols.Palette
}

/**
 * `week`: середнє на день у стрічках у твої години. Дві смуги одного масштабу — тиждень спостереження (signalVivid) і
 * останні 7 діб (primary); поки після спостереження не минув тиждень — лише «Точка відліку» однією смугою.
 */
/** Чи є що показувати в розділі тижня (інакше він не рендериться й розділювач не потрібен). */
internal fun weekHasData(windows: List<RiskWindowUi>, daysSinceObservation: Int?): Boolean {
    val baseline = windows.mapNotNull { it.baselineMinutes }.takeIf { it.isNotEmpty() }?.sum()
    val current = windows.mapNotNull { it.currentMinutes }.takeIf { it.isNotEmpty() }?.sum()
    val reference = daysSinceObservation == null || daysSinceObservation < 7 || current == null
    return (if (reference) baseline else current) != null
}

/** Розділ тижня без власної картки: його вставляють під «Online сьогодні» в одну спільну картку. */
@Composable
internal fun WeekSection(windows: List<RiskWindowUi>, daysSinceObservation: Int?, onOpen: (() -> Unit)?) {
    val baseline = windows.mapNotNull { it.baselineMinutes }.takeIf { it.isNotEmpty() }?.sum()
    val current = windows.mapNotNull { it.currentMinutes }.takeIf { it.isNotEmpty() }?.sum()
    val reference = daysSinceObservation == null || daysSinceObservation < 7 || current == null
    val big = (if (reference) baseline else current) ?: return
    val scale = maxOf(baseline ?: 0.0, current ?: 0.0, 1.0)
    Column(
        modifier = Modifier.fillMaxWidth().then(if (onOpen != null) Modifier.clickable(role = Role.Button, onClick = onOpen) else Modifier),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Близькість: заголовок → число 4; число → смуги 12 (між групами); смуги між собою 4.
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (reference) R.string.v2_week_reference_title else R.string.v2_week_title),
                    style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (onOpen != null) M3Chevron()
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                Text(
                    durationText(big.roundToInt().toLong()), style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    stringResource(if (reference) R.string.v2_week_reference_unit else R.string.v2_week_unit),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
        }
        Column(Modifier.fillMaxWidth().padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (baseline != null) WeekBar(stringResource(R.string.v2_week_baseline), baseline, scale, M3Extra.colors.signalVivid)
            if (!reference && current != null) {
                WeekBar(stringResource(R.string.v2_week_current), current, scale, MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun WeekBar(label: String, minutes: Double, scale: Double, color: androidx.compose.ui.graphics.Color) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, modifier = Modifier.width(104.dp))
        Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(999.dp)).background(if (LocalTeperaColors.current.isDark) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.15f) else M3Extra.colors.dataTrack)) {
            val fraction = (minutes / scale).toFloat().coerceIn(0f, 1f)
            if (fraction > 0f) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(fraction.coerceAtLeast(0.03f)).clip(RoundedCornerShape(999.dp)).background(color))
            }
        }
        Text(
            stringResource(R.string.v3_dur_minutes, minutes.roundToInt()),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End, modifier = Modifier.width(48.dp)
        )
    }
}

/** Рядок години сьогодні (`today/row`): час 48dp (Title Medium), назва й підпис, шеврон; веде в «Чому саме це вікно». */
@Composable
private fun TodayRow(window: RiskWindowUi, onClick: () -> Unit, supporting: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onClick)
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            clockOf(window.startMinute), style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.width(48.dp)
        )
        Column(Modifier.weight(1f)) {
            Text(stringResource(partOfDayRes(window.partOfDay)), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            supporting()
        }
        M3Chevron()
    }
}

/**
 * Сьогоднішні години рядками: «Сьогодні вже було» — факт без оцінки (хвилини в стрічках · зазвичай N); «Далі сьогодні» —
 * години, що ще попереду (крім тієї, що вже в картці зверху). Коли все минуло — один список «Сьогодні».
 */
@Composable
internal fun TodayRows(
    windows: List<RiskWindowUi>,
    now: LocalDateTime,
    logicalToday: LocalDate,
    heroWindowId: String?,
    onOpenWhy: (String) -> Unit
) {
    val cutoff = RiskConfig().dayCutoffHour
    val todays = windows.filter { !it.isPaused && it.todayMinutes != null }.map { w ->
        // Прохід вікна в поточній логічній добі: години до межі доби належать наступній календарній даті.
        val startDate = if (w.startMinute < cutoff * 60) logicalToday.plusDays(1) else logicalToday
        val start = startDate.atStartOfDay().plusMinutes(w.startMinute.toLong())
        val length = ((w.endMinute - w.startMinute + 1440) % 1440).toLong().let { if (it == 0L) 1440L else it }
        Triple(w, start, start.plusMinutes(length))
    }.sortedBy { it.second }
    val passed = todays.filter { !it.third.isAfter(now) }
    val upcoming = todays.filter { it.second.isAfter(now) && it.first.id != heroWindowId }
    if (passed.isEmpty() && upcoming.isEmpty()) return

    // Близькість: підпис групи на 8 від свого списку; між групами 24; від попередньої картки 12 + 12 = 24 (батьківський проміжок + padding).
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        if (passed.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                M3GroupLabel(
                    // Усі сьогоднішні години вже минули — один список «Сьогодні».
                    stringResource(if (todays.none { it.third.isAfter(now) }) R.string.v2_today_all else R.string.v2_today_was),
                    top = 0.dp, bottom = 0.dp
                )
                M3ListGroup {
                    passed.forEachIndexed { i, (w, _, _) ->
                        if (i > 0) M3ListDivider()
                        TodayRow(w, onClick = { onOpenWhy(w.id) }) {
                            Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                FactChip(
                                    stringResource(R.string.v2_row_in_feeds),
                                    stringResource(R.string.minutes_short_format, (w.todayMinutes ?: 0.0).roundToInt())
                                )
                                FactChip(stringResource(R.string.v2_row_usual), stringResource(R.string.minutes_short_format, w.avgMinutes))
                            }
                        }
                    }
                }
            }
        }
        if (upcoming.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                M3GroupLabel(stringResource(R.string.v2_today_next), top = 0.dp, bottom = 0.dp)
                M3ListGroup {
                    upcoming.forEachIndexed { i, (w, _, _) ->
                        if (i > 0) M3ListDivider()
                        TodayRow(w, onClick = { onOpenWhy(w.id) }) {
                            Text(
                                formatWindowTime(w.startMinute, w.endMinute), style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Пропозиція зсунути вікно — лише коли вона є (рішення власника): та сама дія, що була в тижневому підсумку. */
@Composable
internal fun ShiftSuggestions(windows: List<RiskWindowUi>, onApply: (String) -> Unit, onKeep: (String) -> Unit) {
    val withShift = windows.filter { it.shiftStart != null && it.shiftEnd != null }
    if (withShift.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        withShift.forEach { w ->
            TeperaCard {
                Text(
                    formatWindowTime(w.startMinute, w.endMinute), style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    stringResource(R.string.v3_summary_shift, formatWindowTime(w.shiftStart!!, w.shiftEnd!!)),
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    TeperaButton(stringResource(R.string.v3_summary_shift_apply), onClick = { onApply(w.id) }, modifier = Modifier.weight(1f))
                    TeperaButton(
                        stringResource(R.string.v3_summary_shift_keep), onClick = { onKeep(w.id) },
                        type = TeperaButtonType.Secondary, modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private fun clock(dt: LocalDateTime): String = String.format(Locale.ROOT, "%02d:%02d", dt.hour, dt.minute)

private fun clockOf(minuteOfDay: Int): String = String.format(Locale.ROOT, "%02d:%02d", minuteOfDay / 60 % 24, minuteOfDay % 60)

@Composable
private fun durationText(totalMinutes: Long): String {
    val days = totalMinutes / (24 * 60)
    val hours = (totalMinutes / 60) % 24
    val minutes = totalMinutes % 60
    return when {
        days > 0 -> stringResource(R.string.v3_dur_days_hours, days.toInt(), hours.toInt())
        hours > 0 && minutes > 0 -> stringResource(R.string.v3_dur_hours_minutes, hours.toInt(), minutes.toInt())
        hours > 0 -> stringResource(R.string.v3_dur_hours, hours.toInt())
        else -> stringResource(R.string.v3_dur_minutes, minutes.toInt())
    }
}
