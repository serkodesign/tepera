package com.serkodesign.tepera.util

import android.content.Context
import com.serkodesign.tepera.analytics.AnalyticsEvent
import com.serkodesign.tepera.analytics.SoftExitOutcome
import com.serkodesign.tepera.analytics.track
import com.serkodesign.tepera.domain.risk.ActivitySuggestions
import com.serkodesign.tepera.domain.risk.QuickPuzzles
import com.serkodesign.tepera.domain.risk.ReplyPass
import com.serkodesign.tepera.domain.risk.SoftExitSession

/**
 * v3.0 MVP, Етап 8 (лише beta): налаштування й лічильники «плану поверх стрічки». SharedPreferences, бо читається з
 * сервісу доступності синхронно, а лічильники не потрапляють у Room (міграція не потрібна, в експорт не входять).
 * Лічильники — лише для екрана тестувальників: скільки разів план показано і що людина зробила.
 */
object PlanOverlayStore {
    private const val PREFS = "plan_overlay"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_SHOWN = "shown"
    private const val KEY_CONTINUED = "continued"
    private const val KEY_LEFT = "left"
    private const val KEY_ACCEPTED = "accepted"
    private const val KEY_DECLINED = "declined"
    private const val KEY_COMMIT_IDEA = "commit_idea"
    private const val KEY_COMMIT_UNTIL = "commit_until"
    private const val KEY_PENDING_PACKAGE = "pending_pkg"
    private const val KEY_PENDING_LABEL = "pending_label"
    private const val KEY_PENDING_THEN = "pending_then"
    private const val KEY_PENDING_AT = "pending_at"
    private const val KEY_SE_STARTED = "se_started"
    private const val KEY_SE_ON_TIME = "se_on_time"
    private const val KEY_SE_EXTENDED = "se_extended"
    private const val KEY_PUZZLES_ENABLED = "puzzles_enabled"
    private const val KEY_DIM_STRONG = "dim_strong"
    private const val KEY_REENTRY_PREFIX = "reentry_"
    private const val KEY_REENTRY_AT_PREFIX = "reentry_t_"
    private const val KEY_LAST_PUZZLE = "last_puzzle"
    private const val REENTRY_RESET_MILLIS = 60 * 60_000L
    private const val KEY_HELD_PACKAGE = "held_pkg"
    private const val KEY_HELD_LABEL = "held_label"
    private const val KEY_HELD_THEN = "held_then"
    private const val KEY_HELD_STARTED = "held_started"
    private const val KEY_HELD_DEADLINE = "held_deadline"
    private const val KEY_HELD_EXTENSIONS = "held_extensions"
    private const val KEY_HELD_SUSPENDED = "held_suspended"
    private const val KEY_HELD_ON_TIME = "held_on_time"
    private const val KEY_HELD_REPLY = "held_reply"
    private const val KEY_HELD_REFUNDED = "held_refunded"
    private const val KEY_HELD_AWAY = "held_away"
    private const val KEY_PENDING_REPLY = "pending_reply"
    private const val KEY_REPLY_USED = "reply_used"
    private const val KEY_REPLY_REFUNDS = "reply_refunds"
    private const val KEY_REPLY_UNTIL = "reply_until"

    /** Скільки сесія «Відкрити на 5 хв» чекає на повернення в стрічку після виходу з неї; довша перерва — нова сесія. */
    const val HELD_SESSION_MILLIS = SoftExitSession.HELD_MILLIS

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** За замовчуванням увімкнено: це суть режиму тесту; сервіс доступності й так потребує окремого дозволу. */
    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()

    fun recordShown(context: Context) {
        bump(context, KEY_SHOWN)
        context.track(AnalyticsEvent.IntentionSheetShown)
    }

    /** «Так, роблю це»: до [untilMillis] повторне відкриття стрічки показує не нову ідею, а «я бачу тебе». */
    fun setCommitment(context: Context, ideaId: ActivitySuggestions.Id, untilMillis: Long) {
        val p = prefs(context)
        val edit = p.edit().putString(KEY_COMMIT_IDEA, ideaId.name).putLong(KEY_COMMIT_UNTIL, untilMillis)
        // Нова обіцянка — рахунок повторних входів (для задачок) починається спочатку.
        p.all.keys.filter { it.startsWith(KEY_REENTRY_PREFIX) }.forEach { edit.remove(it) }
        edit.apply()
    }

    /** Задачки на екрані «я за тобою слідкую» (з 3-го показу): за замовчуванням увімкнено. */
    fun arePuzzlesEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_PUZZLES_ENABLED, true)

    fun setPuzzlesEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean(KEY_PUZZLES_ENABLED, enabled).apply()

    /**
     * «Приглушення» в Налаштуваннях (Figma T2 · Налаштування): як сильно темніє екран, коли 5 хв минуло.
     * М'яке (за замовчуванням) — колишнє затемнення; Помітне — сильніше вже з першої секунди.
     */
    fun isDimStrong(context: Context): Boolean = prefs(context).getBoolean(KEY_DIM_STRONG, false)

    fun setDimStrong(context: Context, strong: Boolean) = prefs(context).edit().putBoolean(KEY_DIM_STRONG, strong).apply()

    /** Це вже який за рахунком показ екрана «я за тобою слідкую» для цих воріт у межах поточної обіцянки (повертає новий номер). */
    fun recordReentry(context: Context, packageName: String, nowMillis: Long = System.currentTimeMillis()): Reentry {
        val p = prefs(context)
        val key = KEY_REENTRY_PREFIX + packageName
        val atKey = KEY_REENTRY_AT_PREFIX + packageName
        val previousAt = p.getLong(atKey, 0L).takeIf { it > 0L }
        // Довга перерва (> години) — нова серія відкриттів, рахунок починається спочатку.
        val stale = previousAt != null && nowMillis - previousAt > REENTRY_RESET_MILLIS
        val next = (if (stale) 0 else p.getInt(key, 0)) + 1
        p.edit().putInt(key, next).putLong(atKey, nowMillis).apply()
        return Reentry(next, previousAt?.let { (nowMillis - it) / 60_000L })
    }

    /** [number] — за рахунком показ для цих воріт у межах обіцянки; [minutesSincePrevious] — скільки минуло від попереднього (`null` — перший). */
    data class Reentry(val number: Int, val minutesSincePrevious: Long?)

    /**
     * Сесія «Відкрити на 5 хв», збережена на диску. Вихід зі стрічки (на робочий стіл, у недавні, у системні налаштування,
     * вивантаження з пам'яті) її не закінчує: повернення в [HELD_SESSION_MILLIS] продовжує той самий відлік і той самий
     * лічильник «Ще 5» (від нього залежать задачки). Закінчує її лише «Вийти» або довша перерва. [suspendedAtMillis] = 0 —
     * сесія зараз іде.
     */
    data class HeldSoftExit(
        val packageName: String, val appLabel: String, val thenText: String,
        val startedAtMillis: Long, val deadlineMillis: Long, val extensions: Int,
        val suspendedAtMillis: Long, val onTimeCounted: Boolean,
        /** Коротке відкриття «Треба відповісти» ([ReplyPass]) і чи його вже повернуто після раннього виходу. */
        val reply: Boolean = false, val refunded: Boolean = false,
        val awayMillis: Long = 0L
    )

    fun saveHeldSoftExit(context: Context, h: HeldSoftExit) {
        prefs(context).edit()
            .putString(KEY_HELD_PACKAGE, h.packageName).putString(KEY_HELD_LABEL, h.appLabel).putString(KEY_HELD_THEN, h.thenText)
            .putLong(KEY_HELD_STARTED, h.startedAtMillis).putLong(KEY_HELD_DEADLINE, h.deadlineMillis)
            .putInt(KEY_HELD_EXTENSIONS, h.extensions).putLong(KEY_HELD_SUSPENDED, h.suspendedAtMillis)
            .putBoolean(KEY_HELD_ON_TIME, h.onTimeCounted)
            .putBoolean(KEY_HELD_REPLY, h.reply).putBoolean(KEY_HELD_REFUNDED, h.refunded)
            .putLong(KEY_HELD_AWAY, h.awayMillis).apply()
    }

    /** Збережена сесія, якщо вона ще не застаріла; застарілу прибирає. */
    fun heldSoftExit(context: Context, nowMillis: Long = System.currentTimeMillis()): HeldSoftExit? {
        val p = prefs(context)
        val pkg = p.getString(KEY_HELD_PACKAGE, null) ?: return null
        val suspended = p.getLong(KEY_HELD_SUSPENDED, 0L)
        val deadline = p.getLong(KEY_HELD_DEADLINE, 0L)
        val reply = p.getBoolean(KEY_HELD_REPLY, false)
        if (SoftExitSession.isHeldExpired(reply, suspended, deadline, nowMillis)) {
            clearHeldSoftExit(context)
            return null
        }
        return HeldSoftExit(
            pkg, p.getString(KEY_HELD_LABEL, pkg).orEmpty(), p.getString(KEY_HELD_THEN, "").orEmpty(),
            p.getLong(KEY_HELD_STARTED, 0L), deadline, p.getInt(KEY_HELD_EXTENSIONS, 0), suspended,
            p.getBoolean(KEY_HELD_ON_TIME, false), reply, p.getBoolean(KEY_HELD_REFUNDED, false),
            p.getLong(KEY_HELD_AWAY, 0L)
        )
    }

    fun clearHeldSoftExit(context: Context) {
        prefs(context).edit().remove(KEY_HELD_PACKAGE).remove(KEY_HELD_LABEL).remove(KEY_HELD_THEN).remove(KEY_HELD_STARTED)
            .remove(KEY_HELD_DEADLINE).remove(KEY_HELD_EXTENSIONS).remove(KEY_HELD_SUSPENDED).remove(KEY_HELD_ON_TIME)
            .remove(KEY_HELD_REPLY).remove(KEY_HELD_REFUNDED).remove(KEY_HELD_AWAY).apply()
    }

    // --- «Треба відповісти на повідомлення»: рахунок на поточну годину скролінгу, правила — [ReplyPass] ---

    private fun replyUsage(context: Context) = prefs(context).let {
        ReplyPass.Usage(it.getInt(KEY_REPLY_USED, 0), it.getInt(KEY_REPLY_REFUNDS, 0), it.getLong(KEY_REPLY_UNTIL, 0L))
    }

    private fun saveReplyUsage(context: Context, u: ReplyPass.Usage) = prefs(context).edit()
        .putInt(KEY_REPLY_USED, u.used).putInt(KEY_REPLY_REFUNDS, u.refunds).putLong(KEY_REPLY_UNTIL, u.untilMillis).apply()

    fun repliesLeft(context: Context, nowMillis: Long = System.currentTimeMillis()): Int = ReplyPass.left(replyUsage(context), nowMillis)

    fun takeReply(context: Context, windowEndMillis: Long, nowMillis: Long = System.currentTimeMillis()) =
        saveReplyUsage(context, ReplyPass.take(replyUsage(context), nowMillis, windowEndMillis))

    /** Вийшов раніше строку: відкриття повертається. `false` — ліміт повернень на цю годину вичерпано. */
    fun refundReply(context: Context, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val refunded = ReplyPass.refund(replyUsage(context), nowMillis) ?: return false
        saveReplyUsage(context, refunded)
        return true
    }

    fun undoReplyRefund(context: Context, nowMillis: Long = System.currentTimeMillis()) =
        saveReplyUsage(context, ReplyPass.undoRefund(replyUsage(context), nowMillis))

    fun lastPuzzleKind(context: Context): QuickPuzzles.Kind? =
        prefs(context).getString(KEY_LAST_PUZZLE, null)?.let { name -> QuickPuzzles.Kind.entries.firstOrNull { it.name == name } }

    fun setLastPuzzleKind(context: Context, kind: QuickPuzzles.Kind) = prefs(context).edit().putString(KEY_LAST_PUZZLE, kind.name).apply()

    /** Ідея, яку людина щойно пообіцяла зробити, поки обіцянка діє; інакше `null`. */
    fun activeCommitment(context: Context, nowMillis: Long = System.currentTimeMillis()): ActivitySuggestions.Id? {
        val p = prefs(context)
        if (nowMillis >= p.getLong(KEY_COMMIT_UNTIL, 0L)) return null
        val name = p.getString(KEY_COMMIT_IDEA, null) ?: return null
        return ActivitySuggestions.Id.entries.firstOrNull { it.name == name }
    }

    /** Підказка, від якої людина відмовилась («Інша ідея», «Відкрити на 5 хв», «Не сьогодні»): кілька днів її не повторюємо. */
    fun recordDeclined(context: Context, id: ActivitySuggestions.Id, nowMillis: Long = System.currentTimeMillis()) {
        val keep = nowMillis - ActivitySuggestions.DECLINE_DAYS * 24L * 3_600_000L
        val items = (declined(context).filterValues { it >= keep } + (id to nowMillis)).entries.joinToString(",") { "${it.key.name}:${it.value}" }
        prefs(context).edit().putString(KEY_DECLINED, items).apply()
    }

    fun declined(context: Context): Map<ActivitySuggestions.Id, Long> =
        prefs(context).getString(KEY_DECLINED, "").orEmpty().split(",").mapNotNull { part ->
            val (name, at) = part.split(":").takeIf { it.size == 2 } ?: return@mapNotNull null
            val id = ActivitySuggestions.Id.entries.firstOrNull { it.name == name } ?: return@mapNotNull null
            at.toLongOrNull()?.let { id to it }
        }.toMap()

    fun recordContinued(context: Context) = bump(context, KEY_CONTINUED)

    /** Лист закрито без вибору («назад»): лічильник для екрана тестувальників. */
    fun recordLeft(context: Context) = bump(context, KEY_LEFT)

    /** «Так, роблю це» (з тривалістю чи без). */
    fun recordAccepted(context: Context) = bump(context, KEY_ACCEPTED)

    /** Сесія «Відкрити на 5 хв», яку тільки-но започаткував лист плану; сервіс забирає її одразу, як лише вона записана. */
    data class PendingSoftExit(val packageName: String, val appLabel: String, val thenText: String, val startedAtMillis: Long, val reply: Boolean = false)

    fun setPendingSoftExit(context: Context, session: PendingSoftExit) {
        prefs(context).edit()
            .putString(KEY_PENDING_PACKAGE, session.packageName).putString(KEY_PENDING_LABEL, session.appLabel)
            .putString(KEY_PENDING_THEN, session.thenText).putLong(KEY_PENDING_AT, session.startedAtMillis)
            .putBoolean(KEY_PENDING_REPLY, session.reply).apply()
    }

    /** Слухач запису сесії «Відкрити на 5 хв»: сервіс не мусить чекати на подію застосунку, яка не завжди приходить. Тримати посилання, поки слухач потрібен. */
    fun listenForPendingSoftExit(context: Context, onPending: () -> Unit): android.content.SharedPreferences.OnSharedPreferenceChangeListener {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            // Android 11+ повідомляє лише про ЗМІНЕНЕ значення: якщо пакет той самий (неспожитий запис), реагуємо на час запису, що щоразу інший.
            if (key == KEY_PENDING_PACKAGE || key == KEY_PENDING_AT) onPending()
        }
        prefs(context).registerOnSharedPreferenceChangeListener(listener)
        return listener
    }

    fun stopListening(context: Context, listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs(context).unregisterOnSharedPreferenceChangeListener(listener)

    /** Забирає сесію незалежно від пакета (одноразово). Старша за хвилину — застаріла, ігнорується. */
    fun takeAnyPendingSoftExit(context: Context, nowMillis: Long = System.currentTimeMillis()): PendingSoftExit? {
        val pkg = prefs(context).getString(KEY_PENDING_PACKAGE, null) ?: return null
        return takePendingSoftExit(context, pkg, nowMillis)
    }

    /** Забирає сесію для [forPackage] (одноразово); для іншого пакета нічого не чіпає. Старша за хвилину — застаріла, ігнорується. */
    fun takePendingSoftExit(context: Context, forPackage: String, nowMillis: Long = System.currentTimeMillis()): PendingSoftExit? {
        val p = prefs(context)
        val pkg = p.getString(KEY_PENDING_PACKAGE, null) ?: return null
        if (pkg != forPackage) return null
        val at = p.getLong(KEY_PENDING_AT, 0L)
        val session = PendingSoftExit(pkg, p.getString(KEY_PENDING_LABEL, pkg).orEmpty(), p.getString(KEY_PENDING_THEN, "").orEmpty(), at, p.getBoolean(KEY_PENDING_REPLY, false))
        p.edit().remove(KEY_PENDING_PACKAGE).apply()
        return if (nowMillis - at <= 60_000L) session else null
    }

    /** М'який вихід: сесію розпочато / завершено вчасно (до кінця строку + 2 хв) / продовжено кнопкою «Ще 5». Час — для вікна «7 днів». */
    fun recordSoftExitStarted(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        appendTime(context, KEY_SE_STARTED, nowMillis)
        context.track(AnalyticsEvent.SoftExitShown)
    }

    fun recordSoftExitOnTime(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        appendTime(context, KEY_SE_ON_TIME, nowMillis)
        context.track(AnalyticsEvent.SoftExitOutcomeEvent(SoftExitOutcome.LEFT))
    }

    fun recordSoftExitExtended(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        appendTime(context, KEY_SE_EXTENDED, nowMillis)
        context.track(AnalyticsEvent.SoftExitOutcomeEvent(SoftExitOutcome.CONTINUED))
    }

    /** Скільки сесій розпочато / завершено вчасно / продовжено за останні [days] діб. */
    fun softExitCounts(context: Context, days: Int = 7, nowMillis: Long = System.currentTimeMillis()): Triple<Int, Int, Int> {
        val from = nowMillis - days * 24L * 3_600_000L
        return Triple(countSince(context, KEY_SE_STARTED, from), countSince(context, KEY_SE_ON_TIME, from), countSince(context, KEY_SE_EXTENDED, from))
    }

    private fun appendTime(context: Context, key: String, nowMillis: Long) {
        val keep = nowMillis - 31 * 24L * 3_600_000L
        val items = (readTimes(context, key).filter { it >= keep } + nowMillis).joinToString(",")
        prefs(context).edit().putString(key, items).apply()
    }

    private fun readTimes(context: Context, key: String): List<Long> =
        prefs(context).getString(key, "").orEmpty().split(",").mapNotNull { it.toLongOrNull() }

    private fun countSince(context: Context, key: String, from: Long) = readTimes(context, key).count { it >= from }

    fun shownCount(context: Context): Int = prefs(context).getInt(KEY_SHOWN, 0)
    fun continuedCount(context: Context): Int = prefs(context).getInt(KEY_CONTINUED, 0)
    fun leftCount(context: Context): Int = prefs(context).getInt(KEY_LEFT, 0)
    fun acceptedCount(context: Context): Int = prefs(context).getInt(KEY_ACCEPTED, 0)

    private fun bump(context: Context, key: String) {
        val p = prefs(context)
        p.edit().putInt(key, p.getInt(key, 0) + 1).apply()
    }
}
