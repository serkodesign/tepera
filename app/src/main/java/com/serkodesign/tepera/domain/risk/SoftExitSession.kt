package com.serkodesign.tepera.domain.risk

import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Правила сесії м'якого виходу без Android: що показати, коли строк минув, що робить «Ще», коли вихід вчасний і коли сесія
 * застаріла. Вікна, таймери й збереження — у `SoftExitController`. Змінюєш поведінку — спершу тест у `SoftExitSessionTest`.
 */
class SoftExitSession(
    // var: у режимі «усі стрічки разом» перехід в іншу стрічку продовжує ту саму сесію на новому пакеті.
    var packageName: String,
    val appLabel: String,
    val thenText: String,
    // var: після задачки коротке відкриття починає нові 5 хв.
    var startedAt: Long,
    var deadline: Long,
    var extensions: Int = 0,
    // Вчасний вихід уже пораховано (сесія могла перериватись і відновлюватись): щоб не рахувати двічі.
    var onTimeCounted: Boolean = false,
    // Коротке відкриття; після розв'язаної задачки стає звичайною сесією.
    var reply: Boolean = false,
    var refunded: Boolean = false,
    /** Скільки з [startedAt] людина була поза стрічкою (виходила й повернулась у ту саму сесію або блокувала екран). */
    var awayMillis: Long = 0L
) {
    /** Перша плашка короткого відкриття без затемнення; остання — із затемненням і дорогою до задачки. */
    enum class Reminder { REPLY_FIRST, REPLY_LAST, REGULAR }

    sealed interface More {
        data object ReplyMinute : More
        data object BecomeRegular : More
        data object Confirm : More
        data object Extend : More
        data class Puzzles(val count: Int) : More
    }

    enum class Move { KEEP, SWITCH_FEED, SUSPEND }

    val reminder: Reminder
        get() = if (!reply) Reminder.REGULAR else if (extensions == 0) Reminder.REPLY_FIRST else Reminder.REPLY_LAST

    /** Скільки хвилин людина собі дала — для тосту після «Вийти». */
    val plannedMinutes: Int get() = if (reply) ReplyPass.MINUTES + extensions else SESSION_MINUTES * (extensions + 1)

    /** Час саме в стрічці, без перерв. */
    fun inFeedMillis(nowMillis: Long) = (nowMillis - startedAt - awayMillis).coerceAtLeast(0L)

    fun isOnTime(nowMillis: Long) = SoftExitTiming.isOnTime(deadline, nowMillis)

    /**
     * Короткий відлік стоїть, поки людини нема в стрічці (вийшла чи заблокувала екран з [fromMillis]): строк зсувається на
     * перерву. Строк, що минув ще до перерви, і звичайні «5 хв» не зсуваються. `true` — строк змінився.
     */
    fun pauseCountdown(fromMillis: Long, nowMillis: Long): Boolean {
        if (!reply || fromMillis <= 0L || deadline <= fromMillis || nowMillis <= fromMillis) return false
        deadline += nowMillis - fromMillis
        return true
    }

    /** Для плашки «N хв минуло»: у «5 хв» разом із перервами (строк вони не зсувають), у короткому відкритті — без них. */
    fun minutesSinceStart(nowMillis: Long) =
        ((if (reply) inFeedMillis(nowMillis) else nowMillis - startedAt) / 60_000.0).roundToInt().coerceAtLeast(1)

    /** Перші секунди після старту йде перехід листа плану → стрічка: проміжні вікна виходом не вважаємо. */
    fun justStarted(nowMillis: Long) = nowMillis - startedAt < START_GRACE_MILLIS

    /** Вихід до кінця двох хвилин повертає коротке відкриття; скільки разів — вирішує [ReplyPass]. */
    fun canRefund(nowMillis: Long) = reply && !refunded && extensions == 0 && nowMillis < deadline

    /** Натиснуто «Ще…» на плашці. */
    fun more(puzzlesEnabled: Boolean): More {
        if (reply) return when {
            extensions == 0 -> More.ReplyMinute
            puzzlesEnabled -> More.Puzzles(1)
            else -> More.BecomeRegular
        }
        val puzzles = QuickPuzzles.puzzlesRequired(extensions + 1, puzzlesEnabled)
        return when {
            puzzles > 0 -> More.Puzzles(puzzles)
            extensions >= 1 -> More.Confirm
            else -> More.Extend
        }
    }

    /** Єдина додаткова хвилина короткого відкриття. */
    fun addReplyMinute(nowMillis: Long) {
        extensions = 1
        deadline = nowMillis + ReplyPass.EXTRA_MILLIS
    }

    /** Плашку лишили без відповіді на хвилину: додаткову хвилину використано, строк не зсувається. */
    fun ignoreReplyReminder() {
        extensions = 1
    }

    /** Після задачки коротке відкриття стає звичайною сесією з новими 5 хв. */
    fun becomeRegular(nowMillis: Long) {
        reply = false
        extensions = 0
        startedAt = nowMillis
        awayMillis = 0L
        deadline = nowMillis + SESSION_MILLIS
    }

    fun extend(nowMillis: Long) {
        extensions++
        deadline = nowMillis + SESSION_MILLIS
    }

    /** На передньому плані [foreground]. [continuesIntoFeed] — це теж стрічка, і відлік для всіх спільний. */
    fun onForeground(foreground: String, countsAsLeaving: Boolean, continuesIntoFeed: Boolean, nowMillis: Long): Move = when {
        foreground == packageName || !countsAsLeaving || justStarted(nowMillis) -> Move.KEEP
        continuesIntoFeed -> Move.SWITCH_FEED
        else -> Move.SUSPEND
    }

    /**
     * Вихід у перші секунди події не дає, тому сесія один раз звіряє, чи людина справді в стрічці. [realScreen] — застосунок з
     * іконкою чи робочий стіл: системний вибір фото або вікно дзвінка виходом не є.
     */
    fun leftDuringStart(foreground: String?, ownPackage: String, continuesIntoFeed: Boolean, realScreen: Boolean) =
        foreground != null && realScreen && foreground != packageName && foreground != ownPackage && !continuesIntoFeed

    companion object {
        const val SESSION_MINUTES = 5
        const val SESSION_MILLIS = SESSION_MINUTES * 60_000L
        const val START_GRACE_MILLIS = 4_000L

        /** Скільки перервана сесія «5 хв» чекає на повернення в стрічку; довша перерва — нова сесія. */
        const val HELD_MILLIS = 10 * 60_000L

        fun start(packageName: String, appLabel: String, thenText: String, startedAt: Long, reply: Boolean) = SoftExitSession(
            packageName, appLabel, thenText, startedAt, startedAt + if (reply) ReplyPass.LENGTH_MILLIS else SESSION_MILLIS, reply = reply
        )

        /**
         * Чи застаріла збережена сесія. [suspendedAt] = 0 — вона йшла, коли службу перестворили: перерву рахуємо від строку,
         * і короткий термін [ReplyPass.HELD_MILLIS] тут не діє, бо плашка й задачка живуть довше за нього.
         */
        fun isHeldExpired(reply: Boolean, suspendedAt: Long, deadline: Long, nowMillis: Long): Boolean {
            val idleSince = if (suspendedAt > 0L) suspendedAt else deadline
            return nowMillis - idleSince > if (reply && suspendedAt > 0L) ReplyPass.HELD_MILLIS else HELD_MILLIS
        }

        /** Перерви разом із тією, що закінчується зараз. [suspendedAt] = 0 — людина не виходила. */
        fun awayAfterReturn(awayMillis: Long, suspendedAt: Long, nowMillis: Long) =
            if (suspendedAt > 0L) awayMillis + (nowMillis - suspendedAt).coerceAtLeast(0L) else awayMillis

        /**
         * Чи піднімати збережену сесію, коли задачка дала відповідь, а сесії нема. Лише якщо службу перестворили ([suspendedAt] = 0).
         * Людина вийшла сама або просто закрила задачку — ні: плашка лягла б поверх іншого застосунку.
         */
        fun resumesAfterPuzzle(suspendedAt: Long, closedWithoutAnswer: Boolean) = suspendedAt == 0L && !closedWithoutAnswer
    }
}

/** Що показує таймер на краю екрана (`EdgeTimerView`): розгорнутий чи тихий, скільки крапок світиться, який напис. */
object EdgeTimerRules {
    const val INTRO_MILLIS = 4_000L
    const val ENDING_MILLIS = 20_000L
    const val DOT_MILLIS = 15_000L
    const val DOTS = 8

    fun isExpanded(shownMillis: Long, remainingMillis: Long) = shownMillis < INTRO_MILLIS || isEnding(remainingMillis)

    fun isEnding(remainingMillis: Long) = remainingMillis <= ENDING_MILLIS

    fun litDots(remainingMillis: Long) = ceil(remainingMillis / DOT_MILLIS.toDouble()).toInt().coerceIn(0, DOTS)

    /** Скільки лишилось: неповна секунда ще рахується. */
    fun label(remainingMillis: Long) = clock(ceil(remainingMillis.coerceAtLeast(0L) / 1000.0).toInt())

    /** Скільки минуло (тост після виходу): лише повні секунди. */
    fun elapsed(millis: Long) = clock((millis.coerceAtLeast(0L) / 1000L).toInt())

    private fun clock(seconds: Int) = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}
