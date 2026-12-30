package com.serkodesign.tepera.ui.stats

import androidx.compose.foundation.background
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serkodesign.tepera.R
import com.serkodesign.tepera.ui.pattern.PatternUiState
import com.serkodesign.tepera.ui.theme.TeperaCardVariant
import com.serkodesign.tepera.ui.theme.TeperaStatsBar
import com.serkodesign.tepera.ui.theme.TeperaCard
import com.serkodesign.tepera.ui.theme.TeperaChip
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import com.serkodesign.tepera.ui.theme.TeperaPalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

// Хронологія: порожні клітинки — ледь помітний темний відтінок, "до початку дня" — ще тихіший.
// ui-redesign: ті самі 8% / 3% основного тексту, що в legacy (#003926), але від кольору тексту теми.
private val SlotBlank: Color @Composable @ReadOnlyComposable get() = TeperaPalette.buttonBrandDark.copy(alpha = 0x14 / 255f)
private val SlotBeforeStart: Color @Composable @ReadOnlyComposable get() = TeperaPalette.buttonBrandDark.copy(alpha = 0x08 / 255f)
// Пауза без телефону — глибший відтінок зеленого за "Офлайн-життя" (#C5E2CB), бо пауза — його підвид.
private val SlotPause = Color(0xFF8AC396)

/** Рядок таблиці під стрічкою доби: [key] — "online" чи "pause", за ним підсвічується стрічка. */
private data class LegendEntry(val key: String, val color: Color, val name: String, val minutes: Int)

/**
 * Статистика → День (вчора): картки меж дня, тепловий патерн, хронологія доби, паузи, тихий
 * рядок порівняння з власною типовою добою. Усе — нейтральні факти (принцип "застосунок не
 * оцінює"): жодних слів-оцінок, traffic-light кольорів чи порівняння з нормою.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DayDetailsSection(
    details: DayDetailsUiState,
    hasUsageAccess: Boolean,
    onOpenUsageAccessSettings: () -> Unit,
    patternState: PatternUiState
) {
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    // Без доступу до статистики використання немає ні Online, ні пауз — чесний заклик, як в інших картках.
    if (!hasUsageAccess) {
        TeperaCard(variant = TeperaCardVariant.Action) {
            Text(stringResource(R.string.usage_access_prompt_title), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.usage_access_prompt_body), style = MaterialTheme.typography.bodyMedium)
            TeperaButton(
                text = stringResource(R.string.usage_access_open_settings),
                onClick = onOpenUsageAccessSettings,
                type = TeperaButtonType.Secondary
            )
        }
    }

    // Межі дня й розблокування — "деталі дня" (T-14/T-10): лише тут і в Щоденнику, не на Home.
    // За прямим запитом користувача — три картки в ряд (`StatTile`), не чипи в FlowRow.
    val boundaryStats = buildList {
        details.firstUseMillis?.let { add(stringResource(R.string.home_card_first_unlock_label) to timeFormat.format(Date(it))) }
        details.lastUseMillis?.let { add(stringResource(R.string.stats_day_last_use_label) to timeFormat.format(Date(it))) }
        details.unlockCount?.let { add(stringResource(R.string.diary_unlock_yesterday_label) to it.toString()) }
    }
    val boundaries: @Composable () -> Unit = {
        if (boundaryStats.isNotEmpty()) TeperaStatsBar(stats = boundaryStats)
        // Як визначено початок дня: від нього залежать усі підсумки, а при нетиповому ранку він може здивувати.
        if (details.firstUseMillis != null) {
            Text(
                text = stringResource(R.string.stats_day_start_note),
                color = TeperaPalette.buttonBrandDark.copy(alpha = 0.7f),
                fontFamily = TeperaPalette.headlineFont,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }

    // GAP-9: у день встановлення "вчора" ще не існує — один спокійний рядок замість порожнього екрана чи нулів
    // (розділ 4 SRS: без докору, "Поки порожньо", не "Ти нічого не зафіксував").
    val nothingYet = details.firstUseMillis == null && details.lastUseMillis == null &&
        details.unlockCount == null && !details.hasTimelineData && details.pauses == null
    val rest: @Composable () -> Unit = {
        if (hasUsageAccess && nothingYet) {
            TeperaCard {
                Text(
                    stringResource(R.string.stats_day_first_day_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TeperaPalette.buttonBrandDark.copy(alpha = 0.85f)
                )
            }
        }
        if (details.hasTimelineData) DayTimelineCard(details)
        details.pauses?.let { PausesCard(it, timeFormat) }
    }

    if (com.serkodesign.tepera.ui.theme.LocalNavRail.current) {
        // Широке вікно: ліворуч межі дня, хронологія й паузи, праворуч тепловий патерн.
        androidx.compose.foundation.layout.Row(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) { boundaries(); rest() }
            Column(Modifier.weight(1f)) { PatternCard(state = patternState, period = StatsPeriod.DAY) }
        }
    } else {
        boundaries()
        // За прямим запитом користувача: тепловий патерн переїхав одразу під картки меж дня — вище
        // хронології/пауз/порівняння, які раніше йшли одразу за чипами.
        PatternCard(state = patternState, period = StatsPeriod.DAY)
        rest()
    }
}

/**
 * Картка "Вчорашня доба" — організована за M3 (картка з заголовком і допоміжним текстом, секції через
 * розділювач, крок 8/16dp): (1) заголовок + дата вчорашнього дня; (2) хронологія — пігулка з 48 клітинок
 * по 30 хв із підписами 00/06/12/18/24; (3) легенда — рівні "чіпи" (кружок + назва, лише те, що є в добі),
 * що переносяться рядками, а не рваний рядок тексту; (4) через розділювач — порівняння з власною типовою
 * добою ([OnlineComparisonBar]), якщо є достатньо днів історії.
 */
/** Online для таблиці/опису: точні хвилини доби; якщо їх нема — сума по слотах. */
private fun onlineMinutesForLegend(details: DayDetailsUiState): Int? =
    (details.onlineMinutes ?: details.onlineBySlot.sum()).takeIf { it > 0 }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DayTimelineCard(
    details: DayDetailsUiState,
    title: String = stringResource(R.string.stats_day_timeline_title),
    @androidx.annotation.StringRes descriptionRes: Int = R.string.timeline_description_prefix,
    /** Тихий рядок під таблицею (екран «Сьогодні»: «Зазвичай до цього часу»). */
    note: String? = null
) {
    val timeline = details.timeline
    val locale = LocalConfiguration.current.locales[0]
    val dateText = remember(details.dayStartMillis, locale) {
        SimpleDateFormat("EEEE, d MMMM", locale).format(Date(details.dayStartMillis)).replaceFirstChar { it.titlecase(locale) }
    }

    // Текстова альтернатива смузі (WCAG 1.1.1): сумарний час Online і пауз.
    val onlineLabel = stringResource(R.string.balance_online_label)
    val pauseLabel = stringResource(R.string.stats_day_legend_pause)
    val parts = buildList {
        onlineMinutesForLegend(details)?.let { add(onlineLabel to it) }
        details.pauseMinutes.takeIf { it > 0 }?.let { add(pauseLabel to it) }
    }
    val partsText = parts.map { (name, minutes) -> "$name ${durationText(minutes)}" }.joinToString("; ")
    val timelineDescription = stringResource(descriptionRes, partsText)

    // Обраний рядок таблиці підсвічується на стрічці (решта тьмяніє); повторний тап знімає вибір.
    var selectedKey by remember { mutableStateOf<String?>(null) }
    val slotColors = timeline.map { slotColor(it) }
    val onlineColor = TeperaPalette.onlineCard
    val axisColor = TeperaPalette.buttonBrandDark.copy(alpha = 0.75f)

    // Рядки таблиці: колір, назва, сумарний час за добу — за спаданням часу.
    val rows = buildList {
        onlineMinutesForLegend(details)?.let {
            add(LegendEntry("online", TeperaPalette.onlineCard, onlineLabel, it))
        }
        details.pauseMinutes.takeIf { it > 0 }?.let {
            add(LegendEntry("pause", SlotPause, pauseLabel, it))
        }
    }.sortedByDescending { it.minutes }

    TeperaCard(title = title, subtitle = dateText) {
        // Стрічка в два ряди (00–12 і 12–24): кожна година вдвічі ширша, сусідні однакові слоти зливаються в один блок.
        Column(
            modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = timelineDescription },
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(0 to listOf("00", "03", "06", "09", "12"), 24 to listOf("12", "15", "18", "21", "24")).forEach { (from, labels) ->
                val half = (from until from + 24).toList()
                androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(28.dp)) {
                    val slotW = size.width / 24f
                    val gap = 2.dp.toPx()
                    val radius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx())
                    // Спершу тло блоками (Online-слоти мають те саме нейтральне тло, що порожні), далі заповнення Online
                    // знизу пропорційно хвилинам, обрізане по формі блоків.
                    val blocks = androidx.compose.ui.graphics.Path()
                    var i = 0
                    while (i < half.size) {
                        val color = slotColors[half[i]]
                        val pause = timeline[half[i]] is TimelineSlot.Pause
                        var j = i
                        while (j + 1 < half.size && slotColors[half[j + 1]] == color && (timeline[half[j + 1]] is TimelineSlot.Pause) == pause) j++
                        val dim = selectedKey != null && !(pause && selectedKey == "pause")
                        val x0 = i * slotW + if (i == 0) 0f else gap / 2
                        val x1 = (j + 1) * slotW - if (j == half.size - 1) 0f else gap / 2
                        blocks.addRoundRect(androidx.compose.ui.geometry.RoundRect(x0, 0f, x1, size.height, radius))
                        drawRoundRect(
                            color = if (dim) color.copy(alpha = color.alpha * 0.25f) else color,
                            topLeft = androidx.compose.ui.geometry.Offset(x0, 0f),
                            size = androidx.compose.ui.geometry.Size(x1 - x0, size.height),
                            cornerRadius = radius
                        )
                        i = j + 1
                    }
                    val fill = if (selectedKey != null && selectedKey != "online") onlineColor.copy(alpha = onlineColor.alpha * 0.25f) else onlineColor
                    clipPath(blocks) {
                        half.forEachIndexed { index, slot ->
                            if (timeline[slot] !is TimelineSlot.Online) return@forEachIndexed
                            // Щонайменше 2dp: навіть хвилина лишається видимою.
                            val h = (size.height * onlineFillFraction(details.onlineBySlot.getOrElse(slot) { 0 })).coerceAtLeast(2.dp.toPx())
                            // Межі в цілих пікселях, щоб між сусідніми клітинками не було швів.
                            val left = (index * slotW).roundToInt().toFloat()
                            val right = ((index + 1) * slotW).roundToInt().toFloat()
                            drawRect(
                                color = fill,
                                topLeft = androidx.compose.ui.geometry.Offset(left, size.height - h),
                                size = androidx.compose.ui.geometry.Size(right - left, h)
                            )
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    labels.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = axisColor) }
                }
            }
        }

        // Таблиця замість чіпів: кружок, назва, час за добу. Тап підсвічує категорію на стрічці.
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            rows.forEach { r ->
                val selected = selectedKey == r.key
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) TeperaPalette.buttonBrandDark.copy(alpha = 0.10f) else Color.Transparent)
                        // Коротка пауза може не мати жодної клітинки на стрічці — тоді підсвічувати нічого.
                        .selectable(
                            selected = selected,
                            enabled = r.key != "pause" || timeline.any { it is TimelineSlot.Pause },
                            role = androidx.compose.ui.semantics.Role.Button
                        ) {
                            selectedKey = if (selected) null else r.key
                        }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(r.color))
                    Text(
                        r.name,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TeperaPalette.buttonBrandDark
                    )
                    Text(
                        durationText(r.minutes),
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = TeperaPalette.buttonBrandDark
                    )
                }
            }
        }

        // Порівняння зі своєю типовою добою — окрема секція під розділювачем (за прямим запитом користувача:
        // графічно, а не голий рядок тексту).
        details.comparison?.let { comparison ->
            SectionDivider()
            OnlineComparisonBar(comparison)
        }
        note?.let {
            SectionDivider()
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Тонкий розділювач секцій картки (M3 divider: 1dp, приглушений колір тексту). */
@Composable
private fun SectionDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(TeperaPalette.buttonBrandDark.copy(alpha = 0.12f)))
}

/**
 * Порівняння Online вчора зі своєю типовою добою — лише два рядки "підпис — значення" в годинах (за прямим запитом
 * користувача шкалу прибрано: вона показувала відносну довжину, а не частку доби, і легко читалась хибно).
 * Числа точні (FR-P.6), без слів-оцінок і кольорового "більше/менше".
 */
@Composable
private fun OnlineComparisonBar(comparison: OnlineComparison) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ComparisonRow(
            label = stringResource(R.string.stats_day_compare_yesterday),
            value = durationText(comparison.yesterdayMinutes),
            emphasized = true
        )
        ComparisonRow(
            label = stringResource(R.string.stats_day_compare_typical, comparison.daysCount),
            value = durationText(comparison.typicalMinutes),
            emphasized = false
        )
    }
}

/** Рядок "підпис · значення" з вирівнюванням значення праворуч. */
@Composable
private fun ComparisonRow(label: String, value: String, emphasized: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
            color = TeperaPalette.buttonBrandDark.copy(alpha = if (emphasized) 1f else 0.8f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = TeperaPalette.buttonBrandDark
        )
    }
}

@Composable
@ReadOnlyComposable
private fun slotColor(slot: TimelineSlot): Color = when (slot) {
    // Тло Online-слоту нейтральне: сам Online малюється заповненням поверх.
    is TimelineSlot.Online -> SlotBlank
    is TimelineSlot.Pause -> SlotPause
    is TimelineSlot.BeforeStart -> SlotBeforeStart
    is TimelineSlot.Offline, is TimelineSlot.Blank -> SlotBlank
}

/**
 * Картка "Паузи без телефону": чипи (кількість/найдовша, той самий `TeperaChip`, що решта Статистики), тонка
 * 24-годинна вісь ([PausePositionBar]), що показує, коли в добі сталась найдовша пауза, і її проміжок.
 */
@Composable
internal fun PausesCard(summary: PauseSummary, timeFormat: SimpleDateFormat) {
    val start = summary.longest.startTime
    val end = start + summary.longest.durationMinutes * 60_000L
    val range = "${timeFormat.format(Date(start))}–${timeFormat.format(Date(end))}"

    TeperaCard(title = stringResource(R.string.stats_day_pauses_title)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TeperaChip(
                label = stringResource(R.string.stats_day_pauses_count_chip_label),
                value = summary.count.toString()
            )
            TeperaChip(
                label = stringResource(R.string.stats_day_pauses_longest_chip_label),
                value = durationText(summary.longest.durationMinutes)
            )
        }

        PausePositionBar(startMillis = start, endMillis = end)

        Text(range, style = MaterialTheme.typography.bodyMedium, color = TeperaPalette.buttonBrandDark)
    }
}

/**
 * Тонка вісь 00:00-24:00 із підсвіченим сегментом рівно там, де в добі сталась найдовша пауза —
 * та сама ідея, що хронологія доби вище, лише звужена до одного факту "коли". Трек — `SlotBlank`
 * (той самий нейтральний відтінок, що порожні клітинки хронології, тож обидва елементи картки
 * читаються як одна візуальна мова), підсвічений сегмент — `SlotPause`. Мінімальна вага сегмента
 * (0.008f ≈ 12 хв доби) — щоб навіть коротка (полюс мінімуму FR-D.1, 30 хв) пауза лишалась
 * видимою смужкою, а не зникала в заокругленні пікселя.
 */
@Composable
private fun PausePositionBar(startMillis: Long, endMillis: Long) {
    val calendar = remember { Calendar.getInstance() }
    fun fractionOfDay(millis: Long): Float {
        calendar.timeInMillis = millis
        val minutesOfDay = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
        return (minutesOfDay / 1440f).coerceIn(0f, 1f)
    }

    val startFraction = fractionOfDay(startMillis)
    val endFractionRaw = fractionOfDay(endMillis)
    // Пауза, що перетинає північ (напр. 23:50-00:20): "кінець" за годинником менший за "початок" —
    // трактуємо як таку, що триває до кінця цієї доби (наступна доба — вже інша картка).
    val endFraction = if (endFractionRaw <= startFraction) 1f else endFractionRaw

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(RoundedCornerShape(100.dp))
                .background(SlotBlank)
        ) {
            Box(modifier = Modifier.weight(startFraction.coerceAtLeast(0.001f)).fillMaxHeight())
            Box(
                modifier = Modifier
                    .weight((endFraction - startFraction).coerceAtLeast(0.008f))
                    .fillMaxHeight()
                    .background(SlotPause)
            )
            Box(modifier = Modifier.weight((1f - endFraction).coerceAtLeast(0.001f)).fillMaxHeight())
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("0", "6", "12", "18", "24").forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, color = TeperaPalette.buttonBrandDark.copy(alpha = 0.5f))
            }
        }
    }
}

/** "2 год 10 хв" / "45 хв" / "3 год" — точні хвилини (не заокруглення до чверті, як у записах). */
@Composable
fun durationText(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours <= 0 -> stringResource(R.string.minutes_short_format, rest)
        rest == 0 -> stringResource(R.string.hours_short_format, hours)
        else -> stringResource(R.string.hours_minutes_short_format, hours, rest)
    }
}
