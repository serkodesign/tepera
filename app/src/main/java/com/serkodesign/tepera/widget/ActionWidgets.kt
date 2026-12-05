package com.serkodesign.tepera.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.action.ActionParameters
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import com.serkodesign.tepera.MainActivity
import com.serkodesign.tepera.R
import com.serkodesign.tepera.TeperaApp
import com.serkodesign.tepera.data.SuggestionPicker
import com.serkodesign.tepera.data.suggestionTextRes
import com.serkodesign.tepera.domain.risk.ActivitySuggestions
import com.serkodesign.tepera.domain.risk.PartOfDay
import com.serkodesign.tepera.ui.risk.partOfDayRes
import com.serkodesign.tepera.util.AppShortcuts
import com.serkodesign.tepera.util.PlanOverlayStore
import com.serkodesign.tepera.util.WindowSkipStore
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

/**
 * Віджети в стилі останньої беты (капсули/картки з [infoColors], темна/світла тема): «Наступна година детоксу», «Замість
 * скролу», «Триває зараз», «Не сьогодні», «Пауза затримок», «Додати запис», «Цей тиждень», «Паузи без телефону».
 *
 * Чотири з них залежать від годин скролінгу (наступна година, ідея, «не сьогодні», тиждень) — у збірці без режиму
 * `V3_MVP` замість даних показується жартівливий плейсхолдер ([HolidayPlaceholder]). «Цей тиждень» і «Паузи» показують
 * числа, що можуть засмутити, тож пасивно з'являються лише після явного ввімкнення в налаштуваннях віджетів.
 */

/** Усе, що читають віджети цього файлу; зайве для конкретного віджета лишається порожнім ([ActionWidget.wants*]). */
internal data class ActionState(
    val next: NextHourInfo? = null,
    val idea: ActivitySuggestions.Id? = null,
    val gatePaused: Boolean = false,
    val week: WeekInfo? = null,
    val pauses: PauseTotals? = null
)

abstract class ActionWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    protected open val wantsNext: Boolean = false
    protected open val wantsIdea: Boolean = false
    protected open val wantsGate: Boolean = false
    protected open val wantsWeek: Boolean = false
    protected open val wantsPauses: Boolean = false

    @Composable
    internal abstract fun Content(context: Context, state: ActionState)

    /** Демо-дані для меню віджетів (Android 15+ генерує прев'ю тим самим [Content]). */
    internal open fun previewState(): ActionState = ActionState()

    /** Один збій окремого джерела не повинен робити віджет порожнім/помилковим — це джерело просто без даних. */
    private suspend fun <T> safely(block: suspend () -> T): T? = try {
        block()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private suspend fun load(context: Context, app: TeperaApp): ActionState {
        val next = if (wantsNext) safely { ActionWidgetData.nextHour(app) } else null
        val idea = if (wantsIdea) safely { WidgetIdeaStore.current(context) } else null
        val nextIdea = if (wantsNext && next != null) {
            safely { PlanOverlayStore.activeCommitment(context) ?: SuggestionPicker.pickFor(context, next.windowId)?.id }
        } else idea
        val gatePaused = if (wantsGate) safely { app.gateRepository.isPauseActive() } ?: false else false
        val week = if (wantsWeek) safely { ActionWidgetData.week(app) } else null
        val pauses = if (wantsPauses) safely { ActionWidgetData.pauses(app) } else null
        return ActionState(
            next = next, idea = nextIdea, gatePaused = gatePaused, week = week, pauses = pauses
        )
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as TeperaApp
        // Початкові значення завантажуються ДО першого кадру (причина — у TeperaWidget.provideGlance).
        val initial = load(context, app)
        val startTick = WidgetLiveData.refreshTick.value
        val startActionTick = WidgetLiveData.actionTick.value
        provideContent {
            val tick by WidgetLiveData.refreshTick.collectAsState()
            val actionTick by WidgetLiveData.actionTick.collectAsState()
            val loaded by produceState(initialValue = initial, tick, actionTick) {
                if (tick != startTick || actionTick != startActionTick) value = load(context, app)
            }
            GlanceTheme {
                Content(context, loaded)
            }
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        provideContent { GlanceTheme { Content(context, previewState()) } }
    }
}

// ---------- спільні елементи ----------

private fun openApp(context: Context): Action = actionStartActivity(Intent(context, MainActivity::class.java))

private fun clock(at: LocalDateTime): String = String.format(Locale.ROOT, "%02d:%02d", at.hour, at.minute)

/** Кружок із символом (м'ятна заливка теми). */
@Composable
private fun Badge(colors: InfoColors, iconRes: Int, size: Dp = 44.dp) {
    Box(modifier = GlanceModifier.size(size), contentAlignment = Alignment.Center) {
        Image(
            provider = ImageProvider(R.drawable.widget_circle_solid),
            contentDescription = null,
            colorFilter = ColorFilter.tint(glanceColor(colors.mint)),
            modifier = GlanceModifier.size(size)
        )
        Image(
            provider = ImageProvider(iconRes),
            contentDescription = null,
            colorFilter = ColorFilter.tint(glanceColor(colors.mintIcon)),
            modifier = GlanceModifier.size(size / 2)
        )
    }
}

/** Заголовок і значення двома рядками — спільна будова капсул. */
@Composable
private fun TwoLines(
    top: String,
    bottom: String,
    colors: InfoColors,
    modifier: GlanceModifier = GlanceModifier,
    third: String? = null,
    compact: Boolean = false
) {
    Column(modifier = modifier) {
        InfoText(top, if (compact) 11 else 12, colors.sub, FontWeight.Medium)
        InfoText(bottom, if (compact) 15 else 17, colors.text, FontWeight.Bold)
        if (third != null) InfoText(third, if (compact) 10 else 11, colors.sub, FontWeight.Medium)
    }
}

/** Вузький віджет: символ у кружку не вміщується поруч із текстом. */
private fun showBadge(width: Dp) = width >= 150.dp

/** На вузьких віджетах (2x1 на EMUI ~125dp) текст дрібніший і коротший. */
private fun isNarrow(width: Dp) = width < 150.dp

/**
 * Кругла кнопка 1x1 з символом і коротким підписом. [on] — залита акцентом (дія ввімкнена), інакше напівпрозорий круг теми.
 * Фон — завжди той самий drawable, лише тонування змінюється (умовний `background()` у RemoteViews ненадійний).
 */
@Composable
private fun RoundButton(context: Context, colors: InfoColors, iconRes: Int, label: String, on: Boolean, action: Action) {
    val size = LocalSize.current
    val d = minOf(CAPSULE_HEIGHT, size.width, size.height)
    val content = if (on) colors.btnIcon else colors.text
    // У вузькому колі (1x1 на EMUI ~50dp) підпис не вміщується — лишається лише символ (опис — для скрінрідера).
    val showLabel = d >= 72.dp
    Box(modifier = GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(modifier = GlanceModifier.size(d).clickable(action), contentAlignment = Alignment.Center) {
            Image(
                provider = ImageProvider(R.drawable.widget_circle_solid),
                contentDescription = null,
                colorFilter = ColorFilter.tint(glanceColor(if (on) colors.btn else colors.fill)),
                modifier = GlanceModifier.size(d)
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    provider = ImageProvider(iconRes),
                    contentDescription = label,
                    colorFilter = ColorFilter.tint(glanceColor(content)),
                    modifier = GlanceModifier.size(if (showLabel) 24.dp else 26.dp)
                )
                if (showLabel) InfoText(label, 10, content, FontWeight.Bold)
            }
        }
    }
}

// ---------- 1. Наступна година детоксу (2x1 / 4x1) ----------

class NextHourWidget : ActionWidget() {
    override val wantsNext = true

    override fun previewState(): ActionState {
        val start = LocalDateTime.now().withHour(21).withMinute(0).withSecond(0).withNano(0)
        return ActionState(
            next = NextHourInfo("preview", PartOfDay.EVENING, start, start.plusHours(2), inside = false, tomorrow = false, skipped = false, startMinute = 21 * 60, endMinute = 23 * 60),
            idea = ActivitySuggestions.Id.BOOK
        )
    }

    @Composable
    override fun Content(context: Context, state: ActionState) {
        val colors = infoColors(context)
        val width = LocalSize.current.width
        val withIdea = width >= 260.dp && state.idea != null
        val compact = isNarrow(width) || withIdea
        // Години без хвилин: у вузькій капсулі (2x1) — від години, у широкій із підказкою — від трьох годин.
        val hoursOnlyFrom = if (isNarrow(width)) 60 else if (withIdea) 180 else Int.MAX_VALUE
        val (top, bottom) = nextTexts(context, state.next, hoursOnlyFrom)
        Capsule(context, colors, 12.dp) {
            if (showBadge(width)) {
                Badge(colors, R.drawable.ic_widget_info_schedule)
                Spacer(modifier = GlanceModifier.width(10.dp))
            }
            TwoLines(top, bottom, colors, GlanceModifier.defaultWeight(), compact = compact)
            // Широкий віджет (4x1) додає ще й підказку, що робити замість стрічки.
            val idea = state.idea
            if (width >= 260.dp && idea != null) {
                Spacer(modifier = GlanceModifier.width(10.dp))
                InfoText(context.getString(suggestionTextRes(idea)), 13, colors.text, FontWeight.Medium, GlanceModifier.defaultWeight(), maxLines = 3)
            }
        }
    }
}

private fun nextTexts(context: Context, info: NextHourInfo?, hoursOnlyFrom: Int): Pair<String, String> {
    if (info == null) return context.getString(R.string.widget_next_none_title) to context.getString(R.string.widget_next_none)
    val part = context.getString(partOfDayRes(info.part))
    return when {
        info.inside -> context.getString(R.string.v2_next_title_inside, part, clock(info.endAt)) to context.getString(R.string.widget_next_now)
        info.skipped -> context.getString(R.string.v2_next_title_upcoming, part, clock(info.startAt)) to context.getString(R.string.widget_next_skipped)
        info.tomorrow -> part to context.getString(R.string.widget_next_tomorrow_format, clock(info.startAt))
        else -> {
            val minutes = Duration.between(LocalDateTime.now(), info.startAt).toMinutes().coerceAtLeast(1).toInt()
            context.getString(R.string.v2_next_title_upcoming, part, clock(info.startAt)) to
                context.getString(R.string.widget_next_in_format, formatDuration(context, if (minutes >= hoursOnlyFrom) minutes - minutes % 60 else minutes))
        }
    }
}

// ---------- 2. Замість скролу (2x2) ----------

class IdeaWidget : ActionWidget() {
    override val wantsIdea = true

    override fun previewState() = ActionState(idea = ActivitySuggestions.Id.WALK)

    @Composable
    override fun Content(context: Context, state: ActionState) {
        val colors = infoColors(context)
        val text = state.idea?.let { context.getString(suggestionTextRes(it)) } ?: context.getString(R.string.widget_idea_fallback)
        Column(
            modifier = GlanceModifier.fillMaxSize().background(ImageProvider(colors.card)).padding(16.dp)
                .clickable(openApp(context))
        ) {
            InfoText(context.getString(R.string.widget_idea_header), 12, colors.sub, FontWeight.Medium)
            Spacer(modifier = GlanceModifier.height(8.dp))
            InfoText(text, 18, colors.text, FontWeight.Bold, GlanceModifier.defaultWeight(), maxLines = 4)
            Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = GlanceModifier.defaultWeight())
                Row(
                    modifier = GlanceModifier.background(ImageProvider(colors.chip))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .clickable(actionRunCallback<IdeaAnotherAction>()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_info_refresh),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(glanceColor(colors.mintIcon)),
                        modifier = GlanceModifier.size(16.dp)
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    InfoText(context.getString(R.string.widget_idea_other), 13, colors.mintIcon, FontWeight.Bold)
                }
            }
        }
    }
}

class IdeaAnotherAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        // Ідея, від якої людина відмовилась кнопкою «Інша», кілька днів не повторюється — як у підказок поверх стрічки.
        WidgetIdeaStore.current(context)?.let { PlanOverlayStore.recordDeclined(context, it) }
        WidgetIdeaStore.another(context)
        updateAllActionWidgets(context)
    }
}

// ---------- 3. Триває зараз (2x1) ----------

class QuietTodayWidget : ActionWidget() {
    override val wantsNext = true

    override fun previewState() = ActionState(
        next = LocalDateTime.now().let {
            NextHourInfo("preview", PartOfDay.EVENING, it.plusHours(2), it.plusHours(4), false, false, false, 21 * 60, 23 * 60)
        }
    )

    @Composable
    override fun Content(context: Context, state: ActionState) {
        val colors = infoColors(context)
        val info = state.next
        when {
            info == null -> RoundButton(context, colors, R.drawable.ic_widget_info_quiet, context.getString(R.string.widget_quiet_none), false, openApp(context))
            info.inside -> RoundButton(context, colors, R.drawable.ic_widget_info_quiet, context.getString(R.string.widget_next_now), false, openApp(context))
            else -> RoundButton(
                context, colors, R.drawable.ic_widget_info_quiet,
                context.getString(if (info.skipped) R.string.widget_quiet_on else R.string.widget_quiet_off),
                info.skipped, actionRunCallback<QuietTodayAction>()
            )
        }
    }
}

/** Той самий вибір, що кнопка «Не сьогодні» на картці наступної години: вікно мовчить до кінця найближчого проходу. */
class QuietTodayAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as TeperaApp
        val info = ActionWidgetData.nextHour(app) ?: return
        if (info.inside) return
        if (info.skipped) {
            WindowSkipStore.undo(context, info.windowId)
        } else {
            WindowSkipStore.skipUntil(context, info.windowId, info.endAt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
        }
        updateAllActionWidgets(context)
    }
}

// ---------- 5. Пауза затримок на сьогодні (1x1) ----------

class GatePauseWidget : ActionWidget() {
    override val wantsGate = true

    @Composable
    override fun Content(context: Context, state: ActionState) {
        val colors = infoColors(context)
        RoundButton(
            context, colors, R.drawable.ic_widget_info_hourglass,
            context.getString(if (state.gatePaused) R.string.widget_gate_paused else R.string.widget_gate_on),
            state.gatePaused, actionRunCallback<GatePauseTodayAction>()
        )
    }
}

/** Та сама дія, що ярлик «Пауза затримок» і кнопка на екрані воріт: чинна пауза — скасувати, інакше — пауза на сьогодні. */
class GatePauseTodayAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext as TeperaApp
        app.gateRepository.toggleTodayPause()
        AppShortcuts.refresh(context, app.gateRepository.isPauseActive())
        updateAllActionWidgets(context)
    }
}

// ---------- 6. Додати запис (1x1 / 2x1) ----------

class WeekWidget : ActionWidget() {
    override val wantsWeek = true

    override fun previewState() = ActionState(week = WeekInfo(baseline = 95.0, current = 70.0, reference = false))

    @Composable
    override fun Content(context: Context, state: ActionState) {
        val colors = infoColors(context)
        val week = state.week
        val width = LocalSize.current.width
        Capsule(context, colors, 12.dp) {
            if (showBadge(width)) {
                Badge(colors, R.drawable.ic_widget_info_chart)
                Spacer(modifier = GlanceModifier.width(10.dp))
            }
            if (week == null) {
                TwoLines(
                    context.getString(R.string.widget_week_title), context.getString(R.string.widget_week_empty),
                    colors, GlanceModifier.defaultWeight()
                )
            } else {
                val minutes = (week.big ?: 0.0).toInt()
                TwoLines(
                    top = context.getString(if (week.reference) R.string.v2_week_reference_title else R.string.widget_week_title),
                    bottom = formatDuration(context, minutes),
                    colors = colors,
                    modifier = GlanceModifier.defaultWeight(),
                    third = context.getString(R.string.widget_week_unit)
                )
                // Дві смуги одного масштабу (спостереження й тиждень) — лише коли є з чим порівнювати й є місце.
                val baseline = week.baseline
                val current = week.current
                if (width >= 260.dp && !week.reference && baseline != null && current != null) {
                    val scale = maxOf(baseline, current, 1.0).toFloat()
                    val bars = renderWeekBars(
                        context.px(84.dp), context.px(28.dp), (baseline / scale).toFloat(), (current / scale).toFloat(),
                        colors.track.toArgb(), colors.sub.toArgb(), colors.btn.toArgb()
                    )
                    Spacer(modifier = GlanceModifier.width(10.dp))
                    Image(ImageProvider(bars), contentDescription = null, modifier = GlanceModifier.size(width = 84.dp, height = 28.dp))
                }
            }
        }
    }
}

// ---------- 8. Паузи без телефону (2x1) ----------

class PausesWidget : ActionWidget() {
    override val wantsPauses = true

    override fun previewState() = ActionState(pauses = PauseTotals(2, 95))

    @Composable
    override fun Content(context: Context, state: ActionState) {
        val colors = infoColors(context)
        val width = LocalSize.current.width
        Capsule(context, colors, 12.dp) {
            if (showBadge(width)) {
                Badge(colors, R.drawable.ic_widget_info_pause)
                Spacer(modifier = GlanceModifier.width(10.dp))
            }
            val pauses = state.pauses
            if (pauses != null) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    InfoText(context.getString(R.string.widget_pauses_count, pauses.count), if (isNarrow(width)) 15 else 17, colors.text, FontWeight.Bold)
                    InfoText(context.getString(R.string.widget_pauses_longest, formatDuration(context, pauses.longestMinutes)), if (isNarrow(width)) 11 else 12, colors.sub, FontWeight.Medium)
                }
            } else {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    InfoText(context.getString(R.string.widget_pauses_none), if (isNarrow(width)) 13 else 14, colors.text, FontWeight.Bold, maxLines = 2)
                    InfoText(context.getString(R.string.widget_pauses_none_hint), if (isNarrow(width)) 11 else 12, colors.sub, FontWeight.Medium)
                }
            }
        }
    }
}

// ---------- ресівери й оновлення ----------

class NextHourWidgetReceiver : TrackedWidgetReceiver(com.serkodesign.tepera.analytics.WidgetKind.NEXT_HOUR) { override val glanceAppWidget: GlanceAppWidget = NextHourWidget() }
class IdeaWidgetReceiver : TrackedWidgetReceiver(com.serkodesign.tepera.analytics.WidgetKind.IDEA) { override val glanceAppWidget: GlanceAppWidget = IdeaWidget() }
class QuietTodayWidgetReceiver : TrackedWidgetReceiver(com.serkodesign.tepera.analytics.WidgetKind.SKIP_TODAY) { override val glanceAppWidget: GlanceAppWidget = QuietTodayWidget() }
class GatePauseWidgetReceiver : TrackedWidgetReceiver(com.serkodesign.tepera.analytics.WidgetKind.GATE_PAUSE) { override val glanceAppWidget: GlanceAppWidget = GatePauseWidget() }
class WeekWidgetReceiver : TrackedWidgetReceiver(com.serkodesign.tepera.analytics.WidgetKind.WEEK) { override val glanceAppWidget: GlanceAppWidget = WeekWidget() }
class PausesWidgetReceiver : TrackedWidgetReceiver(com.serkodesign.tepera.analytics.WidgetKind.PAUSES) { override val glanceAppWidget: GlanceAppWidget = PausesWidget() }

/** Оновлює всі віджети цього файлу — викликається разом з іншими інформаційними (воркери, таймери) і після власних дій. */
suspend fun updateAllActionWidgets(context: Context) {
    WidgetLiveData.actionTick.value++
    updateWidgetInstances(context, NextHourWidget(), NextHourWidgetReceiver::class.java)
    updateWidgetInstances(context, IdeaWidget(), IdeaWidgetReceiver::class.java)
    updateWidgetInstances(context, QuietTodayWidget(), QuietTodayWidgetReceiver::class.java)
    updateWidgetInstances(context, GatePauseWidget(), GatePauseWidgetReceiver::class.java)
    updateWidgetInstances(context, WeekWidget(), WeekWidgetReceiver::class.java)
    updateWidgetInstances(context, PausesWidget(), PausesWidgetReceiver::class.java)
}

/**
 * Оновлює екземпляри саме ЦЬОГО віджета: appWidgetId беруться в системи за його ресівером, а не зі сховища Glance
 * (`updateAll`) — на пристрої (Huawei P9) після оновлення застосунку `updateAll` одного класу перемальовував
 * екземпляри інших віджетів, і всі вони показували вміст «Наступної години».
 */
private suspend fun updateWidgetInstances(context: Context, widget: GlanceAppWidget, receiver: Class<out GlanceAppWidgetReceiver>) {
    val ids = android.appwidget.AppWidgetManager.getInstance(context)
        .getAppWidgetIds(android.content.ComponentName(context, receiver))
    if (ids.isEmpty()) return
    val manager = androidx.glance.appwidget.GlanceAppWidgetManager(context)
    ids.forEach { widget.update(context, manager.getGlanceIdBy(it)) }
}
