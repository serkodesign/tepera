package com.serkodesign.tepera.ui.risk

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serkodesign.tepera.R
import com.serkodesign.tepera.domain.risk.DayType
import com.serkodesign.tepera.domain.risk.HeatGrid
import com.serkodesign.tepera.domain.risk.PartOfDay
import com.serkodesign.tepera.ui.theme.LocalTeperaColors
import com.serkodesign.tepera.ui.theme.M3Palette
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.ui.theme.TeperaCard
import com.serkodesign.tepera.ui.theme.M3Extra
import com.serkodesign.tepera.ui.theme.TeperaExtraShapes
import com.serkodesign.tepera.ui.theme.TeperaRadius
import com.serkodesign.tepera.ui.theme.TeperaSpacing
import com.serkodesign.tepera.ui.theme.TeperaPalette
import com.serkodesign.tepera.ui.theme.TeperaSymbols
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Спільні елементи екранів v3.0 (Figma "App concept", сторінка v3.0: `v3/HeatWeek` 909:144, `v3/RiskWindowCard`
 * 909:380). Усі кольори — токени [TeperaPalette] (світла й темна тема), не значення з макета напряму.
 */


internal fun formatWindowTime(startMinute: Int, endMinute: Int): String =
    String.format(Locale.ROOT, "%02d:%02d – %02d:%02d", startMinute / 60 % 24, startMinute % 60, endMinute / 60 % 24, endMinute % 60)

/** Кольори теплової карти тижня — Figma «Tepera», node 1378:298 (темна) і 1384:1721 (світла). */
private class HeatWeekColors(
    val cardTop: Color,
    val cardBottom: Color,
    val line: Color,
    val text: Color,
    val empty: Color,
    val hour: Color
) {
    /** Рівень 0–5 ([HeatLevels]): 0 — порожньо, далі та сама зелень з наростанням непрозорості. */
    fun feed(level: Int): Color = if (level <= 0) empty else FEED.copy(alpha = FEED_ALPHAS[(level - 1).coerceAtMost(4)])

    companion object {
        private val FEED = M3Palette.feedGreen
        private val FEED_ALPHAS = floatArrayOf(0.34f, 0.50f, 0.66f, 0.83f, 0.96f)
        val DARK = HeatWeekColors(
            cardTop = Color(0xFF171D19), cardBottom = Color(0xFF0F1311), line = Color.White.copy(alpha = 0.10f),
            text = Color(0xFFC3C7C8), empty = Color.White.copy(alpha = 0.05f), hour = M3Palette.ExtraDark.signalVivid
        )
        val LIGHT = HeatWeekColors(
            cardTop = Color.White, cardBottom = Color(0xFFF7F6F4), line = Color(0xFF1A1C1C).copy(alpha = 0.08f),
            text = Color(0xFF434749), empty = Color(0xFF003926).copy(alpha = 0.06f), hour = M3Palette.ExtraLight.signalVivid
        )
    }
}

private val HeatCardShape = RoundedCornerShape(TeperaRadius.card)
private val HeatLabelWidth = 22.dp

/**
 * Теплова карта тижня: рядки — дні (підпис дня тижня), колонки — 24 години, інтенсивність зелені — хвилини в стрічках,
 * година скролінгу — суцільна жовта рамка на всю висоту (для вікна через північ — дві).
 */
@Composable
fun HeatWeek(
    dates: List<LocalDate>,
    grid: Array<IntArray>,
    windows: List<Pair<Int, Int>>,
    description: String,
    modifier: Modifier = Modifier
) {
    val locale = LocalConfiguration.current.locales[0]
    val colors = if (LocalTeperaColors.current.isDark) HeatWeekColors.DARK else HeatWeekColors.LIGHT
    // Кошики HeatGrid 0–4 → рівні 0–5 через HeatLevels.
    val cellColors = List(5) { bucket -> colors.feed(HeatLevels.levelForBucket(bucket)) }
    val textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 15.sp, letterSpacing = 0.sp)
    val rows = dates.size

    Column(
        modifier
            .fillMaxWidth()
            .clip(HeatCardShape)
            .background(Brush.verticalGradient(listOf(colors.cardTop, colors.cardBottom)))
            .border(1.dp, colors.line, HeatCardShape)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(12.dp)
    ) {
        Row {
            Column(Modifier.width(HeatLabelWidth)) {
                dates.forEach { date ->
                    Box(Modifier.height(16.dp)) {
                        Text(
                            text = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).replaceFirstChar { it.uppercase() },
                            color = colors.text, style = textStyle, maxLines = 1
                        )
                    }
                }
            }
            // Рамка години виходить на 4dp за клітинки зверху й знизу — Canvas малює і поза своїми межами.
            Canvas(Modifier.weight(1f).height((rows * 16 - 2).coerceAtLeast(0).dp)) {
                val pitch = size.width / HeatGrid.HOURS
                val gap = 1.2.dp.toPx()
                val cell = Size(pitch - gap, 14.dp.toPx())
                val rowPitch = 16.dp.toPx()
                val radius = CornerRadius(2.dp.toPx())
                for (r in 0 until rows) for (c in 0 until HeatGrid.HOURS) {
                    val bucket = HeatGrid.bucket(grid.getOrNull(r)?.getOrNull(c) ?: 0)
                    drawRoundRect(
                        color = cellColors[bucket],
                        topLeft = Offset(c * pitch, r * rowPitch),
                        size = cell,
                        cornerRadius = radius
                    )
                }
                val stroke = 1.5.dp.toPx()
                for ((start, end) in windows) for (range in HeatGrid.windowColumns(start, end)) {
                    val left = range.first * pitch - 1.dp.toPx()
                    val width = (range.last - range.first + 1) * pitch + 0.6.dp.toPx()
                    // Рамка всередині прямокутника (як у макеті): відступаємо на половину товщини.
                    drawRoundRect(
                        color = colors.hour,
                        topLeft = Offset(left + stroke / 2, -4.dp.toPx() + stroke / 2),
                        size = Size(width - stroke, size.height + 8.dp.toPx() - stroke),
                        cornerRadius = CornerRadius(4.dp.toPx() - stroke / 2),
                        style = Stroke(stroke)
                    )
                }
            }
        }
        // Підпис години — від лівого краю її стовпця; останній не виходить за картку.
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 12.dp, start = HeatLabelWidth)) {
            val total = maxWidth
            listOf(0, 6, 12, 18, 23).forEach { hour ->
                Text(
                    text = String.format(Locale.ROOT, "%02d", hour),
                    color = colors.text, style = textStyle, maxLines = 1,
                    modifier = Modifier.offset(x = (total * (hour.toFloat() / HeatGrid.HOURS)).coerceAtMost(total - 14.dp))
                )
            }
        }
        Row(
            Modifier.padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HeatLegendItem(stringResource(R.string.v3_heat_legend_feeds), colors.text, textStyle) {
                HeatSwatch(colors.feed(5))
            }
            HeatLegendItem(stringResource(R.string.v3_heat_legend_window), colors.text, textStyle) {
                Box(Modifier.size(10.dp).border(1.5.dp, colors.hour, RoundedCornerShape(3.dp)))
            }
        }
        // Шкала «менше → більше» з тих самих рівнів, що й клітинки.
        Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.v3_heat_legend_less), color = colors.text, style = textStyle)
            Row(Modifier.padding(start = 6.dp, end = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                HeatLevels.USED_LEVELS.forEach { HeatSwatch(colors.feed(it)) }
            }
            Text(stringResource(R.string.v3_heat_legend_more), color = colors.text, style = textStyle)
        }
    }
}

@Composable
private fun HeatSwatch(color: Color) {
    Box(Modifier.size(10.dp).clip(TeperaExtraShapes.heatCell).background(color))
}

@Composable
private fun HeatLegendItem(label: String, color: Color, style: androidx.compose.ui.text.TextStyle, marker: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        marker()
        Text(label, color = color, style = style)
    }
}

/**
 * `v3/RiskWindowCard`: час і шеврон «Чому це вікно?» (уся верхня частина натискається), мета-рядок 14sp, чіп
 * повторюваності поруч із крапками останніх 7 днів (крапки мають текстовий опис для TalkBack, не лише колір) і
 * нижній рядок лише для вимкненого чи призупиненого вікна. Вимкнене вікно — без прозорості всієї картки: контраст
 * тексту лишається, стан каже чіп «Вимкнено».
 */
@Composable
fun RiskWindowCard(window: RiskWindowUi, onOpenWhy: () -> Unit, modifier: Modifier = Modifier) {
    val primary = TeperaPalette.textPrimary
    val secondary = TeperaPalette.textSecondary
    val recurrence = stringResource(
        if (window.dayType == DayType.WEEKDAYS) R.string.v3_card_recurrence_weekdays else R.string.v3_card_recurrence_days,
        window.recurrenceDays, window.observedDays
    )
    val chip = when {
        window.isDisabled -> stringResource(R.string.v3_card_disabled_chip)
        window.isManual && window.observedDays == 0 -> stringResource(R.string.v3_card_manual)
        window.isManual -> stringResource(R.string.v3_card_manual_format, recurrence)
        else -> recurrence
    }
    val part = stringResource(partOfDayRes(window.partOfDay))
    // Своя година, про яку ще нема жодних даних (напр. без доступу до статистики): «0 хв» і порожні крапки вводили б в оману.
    val noData = window.isManual && window.observedDays == 0
    val meta = if (noData || window.appLabels.isEmpty()) part
    else stringResource(R.string.v3_card_meta_format, part, window.appLabels.joinToString(", "))
    val applicable = window.dots.count { it != DotState.NOT_APPLICABLE }
    val dotsDescription = stringResource(R.string.v3_card_dots_cd, window.dots.count { it == DotState.HIT }, applicable)
    // Дизайн-система v3.1 (3.3 плану): M3Card, час titleLarge + бейдж повторюваності праворуч, мета bodySmall і крапки
    // через 4dp. Блок «план / немає плану» зі специфікації не додано: у RiskWindowUi даних про план нема, а картка
    // свідомо про саме вікно (підказка приходить через оверлей і нагадування) — нова функція поза обсягом міграції.
    TeperaCard(modifier = modifier) {
        // Верхня частина відкриває «Чому це вікно?» (M6).
        Column(
            Modifier.fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.v3_why_action), role = Role.Button, onClick = onOpenWhy),
            verticalArrangement = Arrangement.spacedBy(TeperaSpacing.xs)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(TeperaSpacing.s)) {
                Text(
                    text = formatWindowTime(window.startMinute, window.endMinute),
                    style = MaterialTheme.typography.titleLarge,
                    color = if (window.isDisabled) secondary else primary
                )
                // Пауза — тег одразу після годин; зняти її можна лише з «Чому це вікно?».
                if (window.isPaused && !window.isDisabled) M3RecurrenceBadge(stringResource(R.string.v3_card_paused))
                Spacer(Modifier.weight(1f))
                Icon(TeperaSymbols.ChevronRight, contentDescription = null, tint = secondary, modifier = Modifier.size(24.dp))
            }
            if (noData) Text(meta, style = MaterialTheme.typography.bodyMedium, color = secondary)
            else FactChip(meta, stringResource(R.string.v3_card_avg_value, window.avgMinutes), Modifier.padding(top = TeperaSpacing.s))
            // Бейдж повторюваності — в одному рядку з крапками, а не поруч із часом (специфікація 3.3): картки каруселі
            // вузькі (~260dp), і в одному ряді з часом і шевроном бейдж обрізається. Без FlowRow: карусель вирівнює
            // висоту через IntrinsicSize.Max, а FlowRow дає для нього хибну висоту (картка обрізалась знизу).
            Row(
                Modifier.fillMaxWidth().padding(top = TeperaSpacing.xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Без Spacer із вагою: він ділив би вільне місце навпіл із бейджем і обрізав його («4 з 7 днів» → «4 з 7»).
                M3RecurrenceBadge(chip, modifier = Modifier.weight(1f, fill = false).padding(end = TeperaSpacing.m))
                if (!noData && !window.isDisabled && window.dots.isNotEmpty()) M3RecurrenceDots(window.dots, dotsDescription)
            }
        }
        if (window.isDisabled) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(stringResource(R.string.v3_card_disabled), style = MaterialTheme.typography.bodyMedium, color = secondary)
        }
    }
}

internal fun partOfDayRes(part: PartOfDay): Int = when (part) {
    PartOfDay.MORNING -> R.string.v3_part_morning
    PartOfDay.LUNCH -> R.string.v3_part_lunch
    PartOfDay.DAY -> R.string.v3_part_day
    PartOfDay.EVENING -> R.string.v3_part_evening
    PartOfDay.NIGHT -> R.string.v3_part_night
}
