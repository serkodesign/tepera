package com.serkodesign.tepera.gates

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import com.serkodesign.tepera.R
import com.serkodesign.tepera.domain.risk.EdgeTimerRules
import com.serkodesign.tepera.domain.risk.ReplyPass
import com.serkodesign.tepera.domain.risk.SoftExitSession
import com.serkodesign.tepera.domain.risk.SoftExitTiming
import com.serkodesign.tepera.util.PlanOverlayStore
import kotlin.math.roundToInt

/**
 * v3.0 MVP, Етап 8 (beta), макет «04 · М'який вихід»: після «Відкрити на 5 хв» стрічка працює без жодного втручання.
 * Коли 5 хв минуло, екран за 3 с темнішає й теплішає (дотики проходять крізь затемнення), знизу з'являється плашка з
 * планом людини її ж словами й кнопками «Ще 5» / «Вийти». Через +2 хв затемнення стає сильнішим, але далі не росте.
 * Друге «Ще 5» просить підтвердження. Усе малюється вікнами сервісу доступності ([WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY]):
 * додаткового дозволу не потрібно, вміст чужого екрана не читається.
 *
 * Вийшов сам раніше (на робочий стіл чи в інший застосунок) — таймер скасовується й сесія рахується вчасною. «Вчасно» =
 * вихід не пізніше ніж за [ON_TIME_GRACE_MILLIS] після поточного строку (він зсувається на 5 хв після кожного «Ще 5»).
 *
 * Коротке відкриття «Треба відповісти на повідомлення» ([ReplyPass]): 2 хв із таймером на краю ([EdgeTimerView]), плашка без
 * затемнення з «Ще 1 хв», далі — «До задачки». У лічильники вчасних виходів не входить.
 */
/** Зв'язок між [PlanOverlayActivity] (задачки перед «Ще 5») і [SoftExitController]: обидва в одному процесі. */
object SoftExitPuzzleBridge {
    enum class Result { SOLVED, LEAVE, BACK }

    @Volatile var listener: ((Result) -> Unit)? = null
}

class SoftExitController(private val service: AccessibilityService) {

    private val handler = Handler(Looper.getMainLooper())
    private val windowManager = service.getSystemService(AccessibilityService.WINDOW_SERVICE) as WindowManager
    private val density = service.resources.displayMetrics.density

    private var session: SoftExitSession? = null
    private var dimView: FrameLayout? = null
    private var strongLayer: View? = null
    private var pillView: View? = null
    private var exitPill: SoftExitStyle.ExitPillViews? = null
    private var toastView: View? = null
    private var timerView: View? = null

    /** Контекст служби з мовою, обраною в застосунку (сама служба її не знає): інакше затемнення лишалось англійським. */
    private fun localized() = com.serkodesign.tepera.util.LocaleStore.wrap(service)

    private var systemSurfaceHidden = false
    private var lastRestoreMillis = 0L
    private var fadeRunnable: Runnable? = null
    private var hiddenAsShade = false
    private val restoreAfterSystemSurface = Runnable {
        val s = session
        val fg = foregroundCheck?.invoke()
        // Людина вже не в застосунку сесії (була на робочому столі/в іншому) — оверлей не повертаємо, сесію завершуємо.
        if (s != null && fg != null && fg != s.packageName && fg != service.packageName) finish(onTime = isOnTime(s))
        else setOverlayVisible(true)
    }
    /** Нагадування заплановане й ще не спрацювало: після сну телефона його треба перепланувати. */
    private var deadlinePending = false
    private val onDeadline = Runnable {
        deadlinePending = false
        showReminder()
    }

    // --- Екран блокування ---
    // Вікна TYPE_ACCESSIBILITY_OVERLAY Android малює й поверх екрана блокування (відтворено на Moto G84: заблокував екран
    // у стрічці, натиснув кнопку живлення — плашка «5 хв минуло» на локскріні). Тому поки екран вимкнений чи заблокований,
    // затемнення й плашка сховані, а нагадування, що настало в цей час, чекає розблокування.
    private val powerManager = service.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager
    private val keyguardManager = service.getSystemService(android.content.Context.KEYGUARD_SERVICE) as android.app.KeyguardManager
    private var hiddenWhileLocked = false

    /** Коли екран заблокували під час сесії; 0 — не заблоковано. Час під блокуванням не є часом у стрічці. */
    private var lockedAtMillis = 0L
    private var reminderWaitsForUnlock = false

    /** Строк короткого відкриття настав під відкритою шторкою: нагадування чекає, поки її закриють. */
    private var reminderWaitsForSurface = false

    private fun screenUsable(): Boolean = powerManager.isInteractive && !keyguardManager.isKeyguardLocked

    /**
     * Результат задачки слухає завжди чинний контролер: службу могли перестворити, поки людина розв'язувала, — тоді сесію
     * спершу піднімаємо зі збереженої. Оголошено до `init`, бо там його й підключаємо.
     */
    private val puzzleListener: (SoftExitPuzzleBridge.Result) -> Unit = { result ->
        if (session == null) {
            PlanOverlayStore.heldSoftExit(service)
                ?.takeIf { SoftExitSession.resumesAfterPuzzle(it.suspendedAtMillis, result == SoftExitPuzzleBridge.Result.BACK) }
                ?.let { resumeHeld(it.packageName) }
        }
        when (result) {
            SoftExitPuzzleBridge.Result.SOLVED -> session?.let { if (it.reply) continueAsSession(it) else extend() }
            SoftExitPuzzleBridge.Result.LEAVE ->
                if (session != null) leave() else service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            SoftExitPuzzleBridge.Result.BACK -> if (session != null) showReminder()
        }
    }

    private val screenReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: android.content.Intent) {
            when (intent.action) {
                android.content.Intent.ACTION_SCREEN_OFF -> onScreenLocked()
                // Без блокування USER_PRESENT може не прийти — тоді вистачає SCREEN_ON із уже знятим keyguard.
                android.content.Intent.ACTION_USER_PRESENT, android.content.Intent.ACTION_SCREEN_ON -> onScreenMaybeUsable()
            }
        }
    }

    init {
        val filter = android.content.IntentFilter().apply {
            addAction(android.content.Intent.ACTION_SCREEN_OFF)
            addAction(android.content.Intent.ACTION_SCREEN_ON)
            addAction(android.content.Intent.ACTION_USER_PRESENT)
        }
        androidx.core.content.ContextCompat.registerReceiver(
            service, screenReceiver, filter, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        )
        SoftExitPuzzleBridge.listener = puzzleListener
    }

    private fun onScreenLocked() {
        // Тост показують уже після кінця сесії, тож знімаємо його до перевірки: на екрані блокування йому не місце.
        handler.removeCallbacks(hideToast)
        hideToast.run()
        if (session == null) return
        if (lockedAtMillis == 0L) lockedAtMillis = System.currentTimeMillis()
        handler.removeCallbacks(restoreAfterSystemSurface)
        if (dimView != null || pillView != null || timerView != null) {
            setOverlayVisible(false)
            hiddenWhileLocked = true
        }
    }

    private fun onScreenMaybeUsable() {
        if (!screenUsable()) return
        val s = session ?: run { hiddenWhileLocked = false; reminderWaitsForUnlock = false; lockedAtMillis = 0L; return }
        val deadlineBefore = s.deadline
        if (addLockBreak(s)) persist(s, suspendedAtMillis = 0L)
        if (s.deadline != deadlineBefore) {
            // Короткий відлік стояв під блокуванням: нагадування чекає нового строку, таймер перемальовуємо з ним.
            reminderWaitsForUnlock = false
            schedule()
            showTimer()
        } else if (deadlinePending) {
            // Handler рахує час без сну телефона: інакше таймер стояв би на 0:00, а нагадування прийшло б пізніше.
            schedule()
        }
        if (!hiddenWhileLocked && !reminderWaitsForUnlock) return
        val fg = foregroundCheck?.invoke()
        // Після розблокування людина вже не в стрічці сесії — сесію завершуємо, оверлей не повертаємо.
        if (fg != null && fg != s.packageName && fg != service.packageName) {
            hiddenWhileLocked = false
            reminderWaitsForUnlock = false
            finish(onTime = isOnTime(s))
            return
        }
        if (reminderWaitsForUnlock) {
            reminderWaitsForUnlock = false
            hiddenWhileLocked = false
            systemSurfaceHidden = false
            showReminder()
        } else {
            hiddenWhileLocked = false
            setOverlayVisible(true)
        }
    }

    /** Додає до перерв час від блокування екрана. `true` — було що додати. */
    private fun addLockBreak(s: SoftExitSession): Boolean {
        if (lockedAtMillis == 0L) return false
        val now = System.currentTimeMillis()
        s.awayMillis = SoftExitSession.awayAfterReturn(s.awayMillis, lockedAtMillis, now)
        // Як і після виходу, відлік чекає лише коротко: після довгого блокування строк лишається, яким був.
        if (now - lockedAtMillis <= ReplyPass.HELD_MILLIS) s.pauseCountdown(lockedAtMillis, now)
        lockedAtMillis = 0L
        return true
    }

    private val onStrong = Runnable { strengthenDim() }

    /** Плашку «2 хв минуло» лишили без відповіді на хвилину: вважаємо, що додаткову хвилину використано. */
    private val onReplyIgnored = Runnable {
        session?.takeIf { it.reply }?.let {
            it.ignoreReplyReminder()
            persist(it, suspendedAtMillis = 0L)
            showReminder()
        }
    }

    private fun cancelStages() {
        handler.removeCallbacks(onStrong)
        handler.removeCallbacks(onReplyIgnored)
    }
    private val hideToast = Runnable { removeView(toastView).also { toastView = null } }

    /** Застосунок [packageName] вийшов на передній план: починає сесію, якщо її щойно замовив лист плану, інакше — перевіряє вихід. */
    fun onForeground(packageName: String, countsAsLeaving: Boolean) {
        val current = session
        if (current == null) {
            val pending = PlanOverlayStore.takePendingSoftExit(service, packageName)
            if (pending != null) start(pending) else resumeHeld(packageName)
        } else {
            when (current.onForeground(packageName, countsAsLeaving, continuesIntoFeed(packageName), System.currentTimeMillis())) {
                SoftExitSession.Move.KEEP -> Unit
                // «Усі стрічки разом»: перехід в іншу стрічку — не вихід, відлік 5 хвилин спільний.
                SoftExitSession.Move.SWITCH_FEED -> current.packageName = packageName
                SoftExitSession.Move.SUSPEND -> suspend()
            }
        }
    }

    /** Пакет стрічки, для якої зараз іде сесія «Відкрити на 5 хв» (у тому числі щойно відновлена), інакше null. */
    fun sessionPackage(): String? = session?.packageName

    /**
     * Повернення в стрічку, з якої вийшли в межах [PlanOverlayStore.HELD_SESSION_MILLIS]: відновлюємо ту саму сесію з
     * тим самим дедлайном і лічильником «Ще 5». Так вихід, вивантаження з пам'яті чи системні налаштування не скидають
     * таймер і не обнуляють задачки. Дедлайн уже минув — плашка «Ще 5 / Вийти» з'являється одразу.
     */
    private fun resumeHeld(packageName: String) {
        val h = PlanOverlayStore.heldSoftExit(service) ?: return
        if (h.packageName != packageName && !continuesIntoFeed(packageName)) return
        session = SoftExitSession(packageName, h.appLabel, h.thenText, h.startedAtMillis, h.deadlineMillis, h.extensions, h.onTimeCounted, h.reply)
        val now = System.currentTimeMillis()
        session!!.awayMillis = SoftExitSession.awayAfterReturn(h.awayMillis, h.suspendedAtMillis, now)
        session!!.pauseCountdown(h.suspendedAtMillis, now)
        if (h.reply && h.refunded) PlanOverlayStore.undoReplyRefund(service)
        persist(session!!, suspendedAtMillis = 0L)
        schedule()
        showTimer()
    }

    /**
     * Людина вийшла (робочий стіл, недавні, інший застосунок, системні налаштування): затемнення й плашка зникають, але
     * сесія зберігається на диску — повернення протягом [PlanOverlayStore.HELD_SESSION_MILLIS] її продовжує. Закінчує
     * сесію лише [finish] («Вийти») або довша перерва.
     */
    private fun suspend() {
        val s = session ?: return
        if (previewActive) return finish(onTime = false)
        addLockBreak(s)
        if (s.reply) {
            refundIfEarly(s)
        } else if (!s.onTimeCounted && isOnTime(s)) {
            PlanOverlayStore.recordSoftExitOnTime(service)
            s.onTimeCounted = true
        }
        persist(s, suspendedAtMillis = System.currentTimeMillis())
        session = null
        handler.removeCallbacks(onDeadline)
        cancelStages()
        removeAll()
    }

    private fun persist(s: SoftExitSession, suspendedAtMillis: Long) {
        if (previewActive) return
        PlanOverlayStore.saveHeldSoftExit(
            service,
            PlanOverlayStore.HeldSoftExit(
                s.packageName, s.appLabel, s.thenText, s.startedAt, s.deadline, s.extensions, suspendedAtMillis, s.onTimeCounted,
                s.reply, s.refunded, s.awayMillis
            )
        )
    }

    /** Чи перехід у [packageName] продовжує поточну сесію (спільний підрахунок і це теж стрічка). Задає служба. */
    var continuesInto: ((String) -> Boolean)? = null

    private fun continuesIntoFeed(packageName: String) = continuesInto?.invoke(packageName) == true

    fun hasSession(): Boolean = session != null

    /**
     * Лист плану записав сесію «Відкрити на 5 хв»: стартуємо одразу, не чекаючи на подію застосунку (вона не завжди
     * приходить, коли стрічка вже була відкрита під листом — тоді таймер не запускався взагалі). Стару сесію, якщо вона
     * ще висить, замінюємо без підрахунку.
     */
    fun onPendingSessionWritten() {
        val pending = PlanOverlayStore.takeAnyPendingSoftExit(service) ?: return
        if (session != null) {
            session = null
            handler.removeCallbacks(onDeadline)
            cancelStages()
            removeAll()
        }
        start(pending)
    }

    /** Людина перейшла на робочий стіл. */
    /** Пакет сесії, що стартувала щойно (триває перехід лист → стрічка), інакше null. */
    fun startingPackage(): String? = session?.takeIf { justStarted(it) }?.packageName

    fun onLeftToLauncher() {
        val s = session ?: return
        if (justStarted(s)) return
        suspend()
        if (s.refunded) {
            showToast(onTime = true, s.inFeedMillis(System.currentTimeMillis()), localized().getString(R.string.soft_exit_reply_toast))
        }
    }

    private fun justStarted(s: SoftExitSession) = s.justStarted(System.currentTimeMillis())

    /** Системний екран або головний екран Tepera: сесію завершено, затемнення й плашка прибираються одразу (без стримування «щойно стартувала»).
     *  `true` — закінчилось коротке відкриття: служба має забути останній пакет, інакше повернення обійшло б лист. */
    fun endNow(): Boolean {
        val reply = session?.reply == true
        suspend()
        return reply
    }

    /**
     * Шторка сповіщень, швидкі налаштування чи інша системна панель відкрились поверх застосунку: затемнення й плашка
     * ховаються (сесія триває), щоб не лежати над системним інтерфейсом. Повертаються, коли застосунок знову на екрані
     * ([restoreFromSystemSurface]) або через [SYSTEM_SURFACE_MAX_HIDE_MILLIS] — запобіжник, щоб затемнення не зникло назавжди.
     * Таймер не ховається: жест «назад» дає таку саму подію, і таймер зникав би посеред стрічки.
     */
    fun hideForSystemSurface(shadeLike: Boolean = true) {
        if (session == null || (dimView == null && pillView == null && timerView == null)) return
        if (!systemSurfaceHidden) {
            // Шторка — довго (повернемось по закриттю); решта подій systemui (жест «назад» тощо) — лише на мить.
            setOverlayVisible(false, includeTimer = false)
            hiddenAsShade = shadeLike
        } else if (shadeLike && !hiddenAsShade) {
            hiddenAsShade = true
        } else {
            return // уже сховано: повторні події таймер не продовжують
        }
        handler.removeCallbacks(restoreAfterSystemSurface)
        handler.postDelayed(
            restoreAfterSystemSurface,
            if (hiddenAsShade) SYSTEM_SURFACE_MAX_HIDE_MILLIS else SYSTEM_SURFACE_SHORT_HIDE_MILLIS
        )
    }

    /** Перевірка реального переднього плану (задає служба): `null` — не вдалось визначити. */
    var foregroundCheck: (() -> String?)? = null

    fun isHiddenForSystemSurface() = systemSurfaceHidden

    /** Затемнення щойно повернулось: наступна «подія лаунчера» — залишок того самого закриття шторки, а не нове відкриття. */
    fun restoredRecently() = System.currentTimeMillis() - lastRestoreMillis < RESTORE_IGNORE_MILLIS

    fun restoreFromSystemSurface() {
        if (!systemSurfaceHidden) return
        handler.removeCallbacks(restoreAfterSystemSurface)
        setOverlayVisible(true)
    }

    private fun setOverlayVisible(visible: Boolean, includeTimer: Boolean = true) {
        // Повернути на екрані блокування не можна: лишаємо схованим до розблокування (onScreenMaybeUsable).
        if (visible && !screenUsable()) {
            hiddenWhileLocked = true
            return
        }
        systemSurfaceHidden = !visible
        if (visible) lastRestoreMillis = System.currentTimeMillis()
        val v = if (visible) View.VISIBLE else View.INVISIBLE
        fadeRunnable?.let { handler.removeCallbacks(it) }
        fadeRunnable = null
        // Таймер, який лишався видимим, повторно не проявляємо — інакше блимав би.
        val timer = timerView?.takeIf { includeTimer && !(visible && it.visibility == View.VISIBLE) }
        val views = listOfNotNull(dimView, pillView, timer)
        for (view in views) {
            view.animate().cancel()
            view.visibility = v
            view.alpha = if (visible) 0f else 1f
        }
        if (visible && views.isNotEmpty()) {
            // Повернення після шторки — плавне, а не різке. Кроки робимо самі через Handler: ні ViewPropertyAnimator, ні
            // ValueAnimator на цих вікнах після сховування не просувались, і затемнення лишалось прозорим.
            val startAt = android.os.SystemClock.uptimeMillis()
            val step = object : Runnable {
                override fun run() {
                    val f = ((android.os.SystemClock.uptimeMillis() - startAt).toFloat() / RESTORE_FADE_MILLIS).coerceIn(0f, 1f)
                    views.forEach { it.alpha = f }
                    if (f < 1f) handler.postDelayed(this, 16L) else fadeRunnable = null
                }
            }
            fadeRunnable = step
            step.run()
        }
        // Невидиме вікно лишається в системі й само перехоплює дотики у своїх межах (плашка внизу): поки ховаємо —
        // робимо його непроникним для дотиків, щоб не блокувати застосунок під ним.
        pillView?.let { setNotTouchable(it, !visible) }
        if (visible && reminderWaitsForSurface) {
            reminderWaitsForSurface = false
            handler.post { showReminder() }
        }
    }

    private fun setNotTouchable(view: View, notTouchable: Boolean) {
        val lp = view.layoutParams as? WindowManager.LayoutParams ?: return
        val flag = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        lp.flags = if (notTouchable) lp.flags or flag else lp.flags and flag.inv()
        try {
            windowManager.updateViewLayout(view, lp)
        } catch (e: RuntimeException) {
            // Вікно вже знято системою.
        }
    }

    fun destroy() {
        // Новий контролер міг уже підключитись: чужого слухача не знімаємо.
        if (SoftExitPuzzleBridge.listener === puzzleListener) SoftExitPuzzleBridge.listener = null
        session = null
        handler.removeCallbacksAndMessages(null)
        removeAll()
        try {
            service.unregisterReceiver(screenReceiver)
        } catch (e: IllegalArgumentException) {
            // Уже знято.
        }
    }

    private fun start(pending: PlanOverlayStore.PendingSoftExit) {
        if (!pending.reply) PlanOverlayStore.recordSoftExitStarted(service)
        session = SoftExitSession.start(
            pending.packageName, pending.appLabel, pending.thenText, pending.startedAtMillis, pending.reply
        )
        persist(session!!, suspendedAtMillis = 0L)
        schedule()
        showTimer()
        verifyStartLater()
    }

    /** Вихід у перші секунди подією не вважається (йде закриття листа), тож один раз звіряємо, чи людина справді в стрічці. */
    private val verifyStart = Runnable {
        val s = session
        val fg = foregroundCheck?.invoke()
        if (s != null && !previewActive &&
            s.leftDuringStart(fg, service.packageName, fg != null && continuesIntoFeed(fg), fg != null && isRealScreen(fg))
        ) suspend()
    }

    private fun verifyStartLater() {
        handler.removeCallbacks(verifyStart)
        handler.postDelayed(verifyStart, SoftExitSession.START_GRACE_MILLIS + 500L)
    }

    /** Застосунок з іконкою запуску або робочий стіл. Системні вікна (вибір фото, дзвінок) виходом не вважаємо — як і служба. */
    private fun isRealScreen(packageName: String): Boolean {
        val pm = service.packageManager
        if (pm.getLaunchIntentForPackage(packageName) != null) return true
        val home = android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME)
        return pm.queryIntentActivities(home, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY).any { it.activityInfo.packageName == packageName }
    }

    private fun schedule() {
        val s = session ?: return
        handler.removeCallbacks(onDeadline)
        deadlinePending = true
        handler.postDelayed(onDeadline, (s.deadline - System.currentTimeMillis()).coerceAtLeast(0L))
    }

    private fun isOnTime(s: SoftExitSession) = s.isOnTime(System.currentTimeMillis())

    private fun minutesSinceStart(s: SoftExitSession) = s.minutesSinceStart(System.currentTimeMillis())

    /** Вихід до кінця двох хвилин повертає коротке відкриття (не більше [ReplyPass.MAX_REFUNDS] разів на годину скролінгу). */
    private fun refundIfEarly(s: SoftExitSession) {
        if (previewActive || !s.canRefund(System.currentTimeMillis())) return
        s.refunded = PlanOverlayStore.refundReply(service)
    }

    /** Таймер на правому краю, у верхній третині: нижче в стрічок свої кнопки. Дотики проходять крізь нього. */
    private fun showTimer() {
        val s = session ?: return
        if (!s.reply || s.deadline <= System.currentTimeMillis()) return
        removeView(timerView)
        timerView = null
        val view = EdgeTimerView(service, SoftExitStyle(service, dark = true), s.deadline)
        val height = dp(EdgeTimerView.VIEW_HEIGHT_DP)
        val params = WindowManager.LayoutParams(
            dp(EdgeTimerView.VIEW_WIDTH_DP), height,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.RIGHT
            y = (service.resources.displayMetrics.heightPixels * TIMER_CENTER - height / 2f).roundToInt().coerceAtLeast(0)
            // Запобіжник: деякі оболонки додають вікну власну анімацію зняття; ховаємо самі, вбік (slideTimerAway).
            windowAnimations = android.R.style.Animation
        }
        if (!addView(view, params)) return
        timerView = view
        if (!screenUsable()) {
            setOverlayVisible(false)
            hiddenWhileLocked = true
        }
    }

    /** Кінець часу: вікно таймера виїжджає вбік і прибирається саме; [removeAll] його вже не чіпає. */
    private fun slideTimerAway() {
        val view = timerView as? EdgeTimerView ?: return
        timerView = null
        view.slideOut { removeView(view) }
    }

    // --- Нагадування ---

    private fun showReminder() {
        val s = session ?: return
        // 5 хв минуло, поки екран заблокований: покажемо після розблокування, якщо людина повернеться в цю стрічку.
        if (!screenUsable()) {
            reminderWaitsForUnlock = true
            return
        }
        if (s.reply && systemSurfaceHidden) {
            reminderWaitsForSurface = true
            return
        }
        slideTimerAway()
        removeAll()
        cancelStages()
        if (s.reminder == SoftExitSession.Reminder.REPLY_FIRST) {
            // Людина, можливо, дописує повідомлення: перша плашка без затемнення.
            showPill(s)
            handler.postDelayed(onReplyIgnored, ReplyPass.EXTRA_MILLIS)
            return
        }
        showDim()
        showPill(s)
        handler.postDelayed(onStrong, ON_TIME_GRACE_MILLIS)
    }

    private fun showDim() {
        val base = FrameLayout(service).apply {
            // Дизайн-система v3.1 (3.6): чорний 50% + теплий шар signalVivid 18%.
            // «Приглушення» в Налаштуваннях: М'яке — 50%, Помітне — 70% (далі +2 хв додає той самий шар, що й раніше).
            background = SoftExitStyle(service, dark = true).dimBackground(strong = PlanOverlayStore.isDimStrong(service))
            alpha = 0f
        }
        val extra = View(service).apply {
            setBackgroundColor(0x33000000)
            alpha = 0f
        }
        base.addView(extra, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        if (!addView(base, params)) return
        dimView = base
        strongLayer = extra
        base.animate().alpha(1f).setDuration(FADE_MILLIS).start()
    }

    private fun strengthenDim() {
        if (session == null) return
        strongLayer?.animate()?.alpha(1f)?.setDuration(FADE_MILLIS)?.start()
        // Стадія «+2 хв» (3.6): кнопки плашки розтягуються порівну.
        exitPill?.expand()
    }

    private fun showPill(s: SoftExitSession) {
        // Дизайн-система v3.1 (3.6 плану): плашка завжди темна (лежить на затемненні), токени — див. SoftExitStyle.
        val text = localized()
        val views = SoftExitStyle(service, dark = true).exitPill(
            title = text.getString(R.string.soft_exit_title, minutesSinceStart(s)),
            body = if (s.reminder == SoftExitSession.Reminder.REPLY_FIRST) text.getString(R.string.soft_exit_reply_body)
            else text.getString(R.string.soft_exit_body, s.appLabel, s.thenText).trim(),
            moreText = text.getString(
                when (s.reminder) {
                    SoftExitSession.Reminder.REPLY_FIRST -> R.string.soft_exit_reply_more
                    SoftExitSession.Reminder.REPLY_LAST ->
                        if (PlanOverlayStore.arePuzzlesEnabled(service)) R.string.soft_exit_reply_puzzle else R.string.soft_exit_more
                    SoftExitSession.Reminder.REGULAR -> R.string.soft_exit_more
                }
            ),
            leaveText = text.getString(R.string.soft_exit_leave),
            onMore = { onMore() },
            onLeave = { leave() }
        )
        val params = touchable(width = service.resources.displayMetrics.widthPixels - dp(32)).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(72)
        }
        if (addView(views.root, params)) {
            pillView = views.root
            exitPill = views
        }
    }

    private fun onMore() {
        val s = session ?: return
        if (s.reply && previewActive) return endPreview.run()
        when (val more = s.more(PlanOverlayStore.arePuzzlesEnabled(service))) {
            SoftExitSession.More.ReplyMinute -> extendReply(s)
            SoftExitSession.More.BecomeRegular -> continueAsSession(s)
            SoftExitSession.More.Confirm -> showConfirm(s)
            SoftExitSession.More.Extend -> extend()
            is SoftExitSession.More.Puzzles -> askPuzzles(s, more.count)
        }
    }

    /** З 3-го «Ще 5» за сесію: спершу задачка (та сама механіка, що на екрані «я за тобою слідкую»); «Гаразд, іду» вільний. */
    private fun askPuzzles(s: SoftExitSession, puzzles: Int) {
        removeAll()
        cancelStages()
        service.startActivity(
            android.content.Intent(service, PlanOverlayActivity::class.java)
                .putExtra(PlanOverlayActivity.EXTRA_SOFT_EXIT_PUZZLES, puzzles)
                .putExtra(PlanOverlayActivity.EXTRA_APP_LABEL, s.appLabel)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
    }

    /** Єдина додаткова хвилина короткого відкриття. */
    private fun extendReply(s: SoftExitSession) {
        s.addReplyMinute(System.currentTimeMillis())
        restartTimer(s)
        showTimer()
    }

    /** Після задачки коротке відкриття стає звичайною сесією на 5 хв. */
    private fun continueAsSession(s: SoftExitSession) {
        s.becomeRegular(System.currentTimeMillis())
        PlanOverlayStore.recordSoftExitStarted(service)
        restartTimer(s)
        verifyStartLater()
    }

    /** Строк уже новий: зберегти, прибрати вікна й чекати його. */
    private fun restartTimer(s: SoftExitSession) {
        persist(s, suspendedAtMillis = 0L)
        cancelStages()
        removeAll()
        schedule()
    }

    private fun extend() {
        val s = session ?: return
        s.extend(System.currentTimeMillis())
        if (!previewActive) PlanOverlayStore.recordSoftExitExtended(service)
        restartTimer(s)
    }

    /** Друге й наступні «Ще 5»: коротке підтвердження без оцінок — «можна, просто вирішуєш свідомо». */
    private fun showConfirm(s: SoftExitSession) {
        removeView(pillView)
        pillView = null
        exitPill = null
        // Дизайн-система v3.1 (3.5 плану): шторка на токенах теми, див. SoftExitStyle.
        val text = localized()
        val sheet = SoftExitStyle(service).confirmSheet(
            title = text.getString(R.string.soft_exit_confirm_title),
            body = text.getString(R.string.soft_exit_confirm_body, minutesSinceStart(s)),
            leaveText = text.getString(R.string.soft_exit_leave),
            moreText = text.getString(R.string.soft_exit_confirm_more),
            onLeave = { leave() },
            onMore = { extend() }
        )
        val params = touchable(width = WindowManager.LayoutParams.MATCH_PARENT).apply { gravity = Gravity.BOTTOM }
        if (addView(sheet, params)) pillView = sheet
    }

    private fun leave() {
        val s = session ?: return
        val onTime = isOnTime(s)
        val elapsed = s.inFeedMillis(System.currentTimeMillis())
        val planned = s.plannedMinutes
        finish(onTime = onTime)
        service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
        showToast(onTime, elapsed, plannedText(planned))
    }

    // --- Тестовий перегляд (екран тестувальників) ---
    // Показує ті самі вікна, що й справжній вихід, але без очікування й без запису в статистику.
    private var previewActive = false
    private val endPreview = Runnable {
        previewActive = false
        session = null
        handler.removeCallbacks(onDeadline)
        cancelStages()
        removeAll()
    }

    /** [kind]: "pill" — плашка, "pill_strong" — стадія «+2 хв», "confirm" — «Ще 5 хвилин?», "toast" — тост після виходу,
     *  "timer" — таймер короткого відкриття (26 с: старт, тихий, кінець), "reply" — плашка «2 хв минуло». */
    fun showPreview(kind: String) {
        handler.removeCallbacks(endPreview)
        endPreview.run()
        val now = System.currentTimeMillis()
        val s = SoftExitSession(service.packageName, "Instagram", localized().getString(R.string.v3_sg_walk), now - SESSION_MILLIS, now)
        previewActive = true
        session = s
        when (kind) {
            "toast" -> { session = null; showToast(onTime = true, 4 * 60_000L + 12_000L, plannedText(SESSION_MINUTES)) }
            "confirm" -> { showDim(); showConfirm(s) }
            "timer" -> { s.reply = true; s.deadline = now + TIMER_PREVIEW_MILLIS; showTimer(); schedule() }
            "reply" -> {
                session = SoftExitSession(s.packageName, s.appLabel, "", now - ReplyPass.LENGTH_MILLIS, now, reply = true).also { showPill(it) }
            }
            else -> { showDim(); showPill(s); if (kind == "pill_strong") strengthenDim() }
        }
        handler.postDelayed(endPreview, PREVIEW_MILLIS)
    }

    private fun finish(onTime: Boolean) {
        val s = session ?: return
        if (s.reply) refundIfEarly(s)
        else if (onTime && !previewActive && !s.onTimeCounted) PlanOverlayStore.recordSoftExitOnTime(service)
        // «Вийти» (або тестовий перегляд) — справжній кінець сесії: збережену копію прибираємо.
        if (!previewActive) PlanOverlayStore.clearHeldSoftExit(service)
        previewActive = false
        session = null
        handler.removeCallbacks(onDeadline)
        cancelStages()
        removeAll()
    }

    // --- Вікна ---

    /** Скільки людина була в стрічці й скільки собі дала; для короткого відкриття — що воно не рахується. */
    private fun showToast(onTime: Boolean, elapsedMillis: Long, subtitle: String) {
        // Вихід помічаємо із затримкою: екран могли вже заблокувати.
        if (!screenUsable()) return
        removeView(toastView)
        val view = ExitToastView(
            service, SoftExitStyle(service, dark = true), EdgeTimerRules.elapsed(elapsedMillis),
            localized().getString(if (onTime) R.string.soft_exit_toast_on_time else R.string.soft_exit_toast_late), subtitle
        )
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER_HORIZONTAL or Gravity.TOP; y = dp(ExitToastView.TOP_DP) }
        toastView = if (addView(view, params)) view else null
        handler.removeCallbacks(hideToast)
        handler.postDelayed(hideToast, TOAST_MILLIS)
    }

    private fun plannedText(minutes: Int) = localized().getString(R.string.soft_exit_toast_of, minutes)

    private fun touchable(width: Int) = WindowManager.LayoutParams(
        width, WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    )

    private fun addView(view: View, params: WindowManager.LayoutParams): Boolean = try {
        windowManager.addView(view, params)
        true
    } catch (e: RuntimeException) {
        false
    }

    private fun removeView(view: View?) {
        if (view == null) return
        try {
            windowManager.removeView(view)
        } catch (e: RuntimeException) {
            // Вікно вже знято системою.
        }
    }

    private fun removeAll() {
        systemSurfaceHidden = false
        reminderWaitsForSurface = false
        handler.removeCallbacks(restoreAfterSystemSurface)
        fadeRunnable?.let { handler.removeCallbacks(it) }
        fadeRunnable = null
        removeView(dimView); dimView = null; strongLayer = null
        removeView(pillView); pillView = null; exitPill = null
        removeView(timerView); timerView = null
    }

    // --- Дрібниці вигляду ---

    private fun dp(value: Int) = (value * density).roundToInt()

    private companion object {
        const val SESSION_MINUTES = SoftExitSession.SESSION_MINUTES
        const val SESSION_MILLIS = SoftExitSession.SESSION_MILLIS
        const val ON_TIME_GRACE_MILLIS = SoftExitTiming.GRACE_MILLIS
        const val FADE_MILLIS = 3_000L
        const val TOAST_MILLIS = 3_000L
        const val PREVIEW_MILLIS = 30_000L
        const val TIMER_PREVIEW_MILLIS = 26_000L
        const val TIMER_CENTER = 0.28f
        const val RESTORE_FADE_MILLIS = 700L
        const val RESTORE_IGNORE_MILLIS = 2_000L
        const val SYSTEM_SURFACE_MAX_HIDE_MILLIS = 30_000L
        const val SYSTEM_SURFACE_SHORT_HIDE_MILLIS = 2_500L
    }
}
