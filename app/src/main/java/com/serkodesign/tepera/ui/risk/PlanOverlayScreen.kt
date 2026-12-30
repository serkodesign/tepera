package com.serkodesign.tepera.ui.risk

import com.serkodesign.tepera.analytics.AnalyticsEvent
import com.serkodesign.tepera.analytics.intentionBucketFor
import com.serkodesign.tepera.analytics.track
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serkodesign.tepera.R
import com.serkodesign.tepera.TeperaApp
import com.serkodesign.tepera.data.SuggestionPicker
import com.serkodesign.tepera.data.suggestionTextRes
import com.serkodesign.tepera.data.repository.GateRepository
import com.serkodesign.tepera.domain.risk.ActivitySuggestions
import com.serkodesign.tepera.domain.risk.QuickPuzzles
import com.serkodesign.tepera.domain.risk.ReplyPass
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import com.serkodesign.tepera.ui.theme.TeperaSpacing
import com.serkodesign.tepera.util.PlanOverlayStore
import kotlinx.coroutines.launch

private data class OverlayContent(
    val appLabel: String,
    val startMinute: Int,
    val endMinute: Int,
    val suggestion: ActivitySuggestions.Suggestion,
    /** Людина щойно сказала «Так, роблю це» і знову відкрила стрічку: замість нової ідеї — «я бачу тебе». */
    val watching: Boolean = false,
    /** Скільки задачок треба розв'язати, перш ніж «Відкрити на 5 хв» спрацює (0 — жодної). Лише для екрана «я за тобою слідкую». */
    val puzzles: Int = 0,
    val puzzleLevel: QuickPuzzles.Level = QuickPuzzles.Level.NORMAL,
    /**
     * Скільки коротких відкриттів «Треба відповісти» лишилось на цю годину скролінгу. Пропонуємо їх лише тоді, коли «Відкрити на
     * 5 хв» коштує задачку ([puzzles] > 0): без задачки довше відкриття й так вільне, і друга кнопка нічого не додає.
     */
    val repliesLeft: Int = 0,
    /** Кінець цієї години на момент показу листа: дотик уже після кінця не має перенести рахунок на завтра. */
    val windowEndMillis: Long = 0L
)

private val DURATIONS_MINUTES = listOf(15, 30, 60)

/** Скільки діє обіцянка, коли для ідеї нема таймера (прогулянка тощо) і тривалість не питали. */
private const val DEFAULT_COMMITMENT_MINUTES = 30

/**
 * v3.0 MVP, Етап 8 (beta), макет `v3/PlanSheet`: підказка «що зробити замість» поверх стрічки, відкритої всередині
 * години ризику. Показує сервіс доступності ([com.serkodesign.tepera.gates.GateAccessibilityService]), ніколи — застосунок
 * сам. Одна пропозиція за порою доби ([SuggestionPicker]); без таймера очікування й оцінок — людина сама вирішує.
 *
 * «Так, роблю це» — для пропозиції з категорією спершу питаємо тривалість (15/30/60 хв) і запускаємо таймер категорії,
 * далі на робочий стіл. «Інша ідея» — інша пропозиція без виходу з листа. «Відкрити на 5 хв» — стрічка відкривається, а
 * за 5 хв починається м'який вихід ([com.serkodesign.tepera.gates.SoftExitController]). «Не сьогодні» — стрічка відкривається
 * й до кінця вечора підказка більше не показується. Відмова ховає саму пропозицію на кілька днів; усі вибори лише
 * рахуються для екрана тестувальників.
 */
@Composable
fun PlanOverlayScreen(
    gateRepository: GateRepository,
    packageName: String,
    windowId: String,
    onDone: () -> Unit,
    /** Людина зробила вибір («Так», «Відкрити на 5 хв»); «назад» і вихід з листа вибором не вважаються. */
    onDecided: () -> Unit = {}
) {
    val context = LocalContext.current
    val resources = androidx.compose.ui.platform.LocalResources.current
    val app = context.applicationContext as TeperaApp
    val scope = rememberCoroutineScope()
    var content by remember { mutableStateOf<OverlayContent?>(null) }
    var shown by remember { mutableStateOf(emptySet<ActivitySuggestions.Id>()) }
    var finished by remember { mutableStateOf(false) }
    var solving by remember { mutableStateOf(false) }

    LaunchedEffect(windowId) {
        val window = app.riskWindowRepository.getWindow(windowId)
        val committed = PlanOverlayStore.activeCommitment(context)
        val suggestion = if (committed != null) ActivitySuggestions.Suggestion(committed, null) else SuggestionPicker.pickFor(context, windowId)
        content = if (window == null || suggestion == null) null else {
            shown = setOf(suggestion.id)
            // Рахуємо КОЖЕН показ листа для цих воріт (з обіцянкою чи без); з 3-го разу «Відкрити на 5 хв» вимагає задачки.
            val reentry = PlanOverlayStore.recordReentry(context, packageName)
            val puzzles = QuickPuzzles.puzzlesRequired(reentry.number, PlanOverlayStore.arePuzzlesEnabled(context))
            // Попереднє відкриття теж закінчувалось задачкою — наступна йде одразу за нею, без плашки з пропозицією
            // і кнопкою «Відкрити на 5 хв» (вона все одно вела б до задачки). «Назад» з задачки повертає до плашки.
            solving = puzzles > 0 && reentry.number > QuickPuzzles.FIRST_PUZZLE_REENTRY
            OverlayContent(
                resolveLabel(context.packageManager, packageName), window.startMinute, window.endMinute, suggestion,
                watching = committed != null,
                puzzles = puzzles,
                // Людина певний час не поверталась до стрічки — задачки легші.
                puzzleLevel = QuickPuzzles.levelFor(reentry.minutesSincePrevious),
                repliesLeft = PlanOverlayStore.repliesLeft(context),
                windowEndMillis = ReplyPass.windowEndMillis(System.currentTimeMillis(), window.endMinute, java.time.ZoneId.systemDefault())
            )
        }
        // Вікно зникло між показом сервісу й відкриттям екрана — нічого показувати; пускаємо людину в застосунок.
        if (content == null) {
            gateRepository.getLaunchIntent(packageName)?.let { context.startActivity(it) }
            finished = true
        }
    }

    fun leave() {
        // Підказку показано поверх вже запущеного застосунку, тому вихід веде на робочий стіл (як у воріт через доступність).
        context.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finished = true
    }

    fun commit(idea: ActivitySuggestions.Id, minutes: Int) =
        PlanOverlayStore.setCommitment(context, idea, System.currentTimeMillis() + minutes * 60_000L)

    // «Так, роблю це»: обіцянка на 30 хв і вихід зі стрічки — без вибору тривалості й без таймера.
    fun accept() {
        val suggestion = content?.suggestion ?: return
        onDecided()
        PlanOverlayStore.recordAccepted(context)
        context.track(AnalyticsEvent.IntentionSelected(intentionBucketFor(DEFAULT_COMMITMENT_MINUTES)))
        commit(suggestion.id, DEFAULT_COMMITMENT_MINUTES)
        leave()
    }

    fun anotherIdea() {
        val c = content ?: return
        PlanOverlayStore.recordDeclined(context, c.suggestion.id)
        scope.launch {
            val next = SuggestionPicker.pickFor(context, windowId, exclude = shown) ?: return@launch
            shown = shown + next.id
            content = c.copy(suggestion = next)
        }
    }

    fun openForFiveMinutes() {
        val c = content ?: return
        onDecided()
        // Обіцяну ідею не ховаємо на кілька днів: людина від неї не відмовлялась, лише зайшла раніше часу.
        if (!c.watching) PlanOverlayStore.recordDeclined(context, c.suggestion.id)
        PlanOverlayStore.recordContinued(context)
        PlanOverlayStore.setPendingSoftExit(
            context,
            PlanOverlayStore.PendingSoftExit(packageName, c.appLabel, resources.getString(suggestionTextRes(c.suggestion.id)), System.currentTimeMillis())
        )
        gateRepository.getLaunchIntent(packageName)?.let { context.startActivity(it) }
        finished = true
    }

    // «Треба відповісти на повідомлення»: 2 хв без задачки. Стрічку не перезапускаємо: під листом уже стоїть те, що людина
    // відкрила, зокрема чат зі сповіщення, — досить закрити лист.
    fun openToReply() {
        val c = content ?: return
        if (finished) return
        onDecided()
        val now = System.currentTimeMillis()
        PlanOverlayStore.takeReply(context, c.windowEndMillis, now)
        PlanOverlayStore.setPendingSoftExit(context, PlanOverlayStore.PendingSoftExit(packageName, c.appLabel, "", now, reply = true))
        finished = true
    }

    LaunchedEffect(finished) {
        if (finished) onDone()
    }

    BackHandler(enabled = content != null && !finished) {
        if (solving) solving = false else {
            PlanOverlayStore.recordLeft(context)
            leave()
        }
    }

    val c = content ?: return
    val reply = ReplyOption(if (c.puzzles > 0) c.repliesLeft else 0, formatClock(c.endMinute), ::openToReply)
    // Шторка за дизайн-системою v3.1 (3.4): бере поточну тему системи (вечірнє вікно зазвичай темне, обіднє світле).
    PlanSheetShell {
        PlanSheetAppRow(
            appLabel = c.appLabel,
            subtitle = formatClock(c.startMinute) + "–" + formatClock(c.endMinute)
        )
        if (solving) {
            PuzzleStep(
                total = c.puzzles,
                level = c.puzzleLevel,
                onAllSolved = ::openForFiveMinutes,
                onLeave = { onDecided(); leave() },
                appLabel = c.appLabel,
                reply = reply
            )
        } else if (c.watching) {
            WatchingStep(
                suggestion = c.suggestion,
                onLeave = { onDecided(); leave() },
                onOpenFive = { if (c.puzzles > 0) solving = true else openForFiveMinutes() },
                reply = reply
            )
        } else {
            SuggestionStep(
                suggestion = c.suggestion,
                onYes = ::accept,
                onAnother = ::anotherIdea,
                onOpenFive = { if (c.puzzles > 0) solving = true else openForFiveMinutes() },
                reply = reply
            )
        }
    }
}

/**
 * Тестовий перегляд листа плану (екран тестувальників, beta): той самий вигляд, що й справжній, але з вигаданими даними,
 * без вікон ризику й без запису в статистику. [kind]: "idea", "watching", "puzzle".
 */
@Composable
fun PlanOverlayPreview(kind: String, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val suggestion = remember { ActivitySuggestions.Suggestion(ActivitySuggestions.Id.WALK, null) }
    val reply = ReplyOption(ReplyPass.PER_WINDOW, "00:10", onClose)
    PlanSheetShell {
        PlanSheetAppRow(
            appLabel = "Instagram",
            subtitle = "22:40–00:10"
        )
        when (kind) {
            "watching" -> WatchingStep(suggestion, onLeave = onClose, onOpenFive = onClose, reply = reply)
            "puzzle", "question" -> PuzzleStep(
                total = 1, level = QuickPuzzles.Level.NORMAL, onAllSolved = onClose, onLeave = onClose, trackEvents = false,
                appLabel = "Instagram", reply = reply,
                only = if (kind == "question") QuickPuzzles.Kind.INTENTION else null
            )
            // "idea" — перший вхід, без задачки; "idea_reply" — коли «5 хв» уже коштує задачку.
            else -> SuggestionStep(
                suggestion, onYes = onClose, onAnother = onClose, onOpenFive = onClose,
                reply = if (kind == "idea_reply") reply else ReplyOption(0, reply.until, onClose)
            )
        }
    }
}

/**
 * Задачки на шляху «Ще 5» м'якого виходу (з 3-го натискання за сесію; те саме правило, що для «Відкрити на 5 хв» на екрані
 * «я за тобою слідкую»). «Гаразд, іду» вільний, «назад» — повернення до плашки.
 */
@Composable
fun SoftExitPuzzleScreen(
    appLabel: String,
    puzzles: Int,
    level: QuickPuzzles.Level,
    onSolved: () -> Unit,
    onLeave: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    PlanSheetShell {
        // Часу вікна тут нема (сесія вже йде в стрічці) — той самий хедер, але без часу.
        PlanSheetAppRow(appLabel = appLabel, subtitle = "")
        PuzzleStep(total = puzzles, level = level, onAllSolved = onSolved, onLeave = onLeave)
    }
}

@Composable
private fun SuggestionStep(
    suggestion: ActivitySuggestions.Suggestion,
    onYes: () -> Unit,
    onAnother: () -> Unit,
    onOpenFive: () -> Unit,
    reply: ReplyOption
) {
    // Спрощено за макетом: лише ідея й дві дії — «Так, роблю це» і тихе «Відкрити на 5 хв». Без підписів і «Іншої ідеї».
    Column(verticalArrangement = Arrangement.spacedBy(TeperaSpacing.xxl), modifier = Modifier.fillMaxWidth().padding(top = TeperaSpacing.s)) {
        Text(
            stringResource(suggestionTextRes(suggestion.id)), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() }
        )
        Column(verticalArrangement = Arrangement.spacedBy(TeperaSpacing.m), modifier = Modifier.fillMaxWidth()) {
            TeperaButton(stringResource(R.string.v3_sg_yes), onYes, Modifier.fillMaxWidth())
            // 0 — «5 хв» без задачки або короткі відкриття вичерпано: кнопки просто нема.
            if (reply.left > 0) ReplyAction(reply)
            TeperaButton(stringResource(R.string.v3_overlay_open_five), onOpenFive, Modifier.fillMaxWidth(), type = TeperaButtonType.Tertiary)
        }
    }
}

private class WatchVariant(val emoji: Int, val title: Int, val body: Int)

/** Екрани «я бачу тебе» для повторного входу в стрічку після «Так, роблю це»; щоразу випадковий. */
private val WATCH_VARIANTS = listOf(
    WatchVariant(R.string.v3_watch_1_emoji, R.string.v3_watch_1_title, R.string.v3_watch_1_body),
    WatchVariant(R.string.v3_watch_2_emoji, R.string.v3_watch_2_title, R.string.v3_watch_2_body),
    WatchVariant(R.string.v3_watch_3_emoji, R.string.v3_watch_3_title, R.string.v3_watch_3_body),
    WatchVariant(R.string.v3_watch_4_emoji, R.string.v3_watch_4_title, R.string.v3_watch_4_body),
    WatchVariant(R.string.v3_watch_5_emoji, R.string.v3_watch_5_title, R.string.v3_watch_5_body)
)

/** Людина пообіцяла зайнятись справою і вже знову відкрила стрічку: жартівливе, але чесне «я бачу тебе». */
@Composable
private fun WatchingStep(
    suggestion: ActivitySuggestions.Suggestion,
    onLeave: () -> Unit,
    onOpenFive: () -> Unit,
    reply: ReplyOption
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(TeperaSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        // Варіант обираємо один раз на показ листа, щоб він не мінявся при перекомпонуванні.
        val variant = remember { WATCH_VARIANTS.random() }
        Text(stringResource(variant.emoji), fontSize = 56.sp, lineHeight = 64.sp)
        Text(
            stringResource(variant.title), color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() }
        )
        Text(
            stringResource(variant.body, stringResource(suggestionTextRes(suggestion.id))),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
    // «Вийти» (Primary) на всю ширину, під нею текстова (Tertiary) на всю ширину.
    Column(verticalArrangement = Arrangement.spacedBy(TeperaSpacing.m), modifier = Modifier.fillMaxWidth()) {
        TeperaButton(stringResource(R.string.v3_watch_leave), onLeave, Modifier.fillMaxWidth())
        // 0 — «5 хв» без задачки або короткі відкриття вичерпано: кнопки просто нема.
        if (reply.left > 0) ReplyAction(reply)
        TeperaButton(stringResource(R.string.v3_overlay_open_five), onOpenFive, Modifier.fillMaxWidth(), type = TeperaButtonType.Tertiary)
    }
}

private fun resolveLabel(pm: PackageManager, packageName: String): String = try {
    pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
} catch (e: PackageManager.NameNotFoundException) {
    packageName
}

private fun formatClock(minute: Int) = String.format(java.util.Locale.ROOT, "%02d:%02d", minute / 60 % 24, minute % 60)
