package com.serkodesign.tepera.gates

import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.serkodesign.tepera.TeperaApp
import com.serkodesign.tepera.data.repository.GateRepository
import com.serkodesign.tepera.domain.risk.QuickPuzzles
import com.serkodesign.tepera.ui.risk.PlanOverlayScreen
import com.serkodesign.tepera.ui.risk.SoftExitPuzzleScreen
import com.serkodesign.tepera.ui.theme.TeperaTheme
import com.serkodesign.tepera.util.LocaleStore
import com.serkodesign.tepera.util.PlanOverlayStore
import com.serkodesign.tepera.util.ProvideAppLocale

/**
 * v3.0 MVP, Етап 8 (beta): лист плану поверх стрічки. Окрема прозора activity в власній задачі (`taskAffinity=""`), а не екран
 * `MainActivity`: стрічка лишається видимою під затемненням, а Tepera не виринає на передній план з чорним фоном. Закриття —
 * просто `finish()`: під листом уже стоїть сама стрічка (або робочий стіл, якщо людина обрала вихід).
 */
class PlanOverlayActivity : ComponentActivity() {

    private var windowId: String? = null
    private var decided = false

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LocaleStore.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Не в маніфесті: на Android 8.0 прозора activity з screenOrientation падає («Only fullscreen opaque activities can
        // request orientation»); з 8.1 це дозволено.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        // Верх — завжди світлі іконки (екран під шторкою затемнений на 45%). Низ — частина самої шторки, яка тепер йде за
        // темою (v3.1): auto дає темні іконки на світлій шторці й світлі на темній (за системною темою пристрою).
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        // Тестовий перегляд з екрана тестувальників: статичний вміст листа без вікон, стрічок і запису в статистику.
        intent.getStringExtra(EXTRA_PREVIEW)?.let { kind ->
            if (kind in SERVICE_PREVIEWS) return showOverlayPreview(kind)
            setContent {
                ProvideAppLocale {
                    TeperaTheme { com.serkodesign.tepera.ui.risk.PlanOverlayPreview(kind = kind, onClose = { finish() }) }
                }
            }
            return
        }
        val puzzles = intent.getIntExtra(EXTRA_SOFT_EXIT_PUZZLES, 0)
        if (puzzles > 0) {
            // Задачки на шляху «Ще 5» м'якого виходу: результат повертаємо контролеру через [SoftExitPuzzleBridge].
            setContent {
                ProvideAppLocale {
                    TeperaTheme {
                        SoftExitPuzzleScreen(
                            appLabel = intent.getStringExtra(EXTRA_APP_LABEL).orEmpty(),
                            puzzles = puzzles,
                            level = QuickPuzzles.Level.NORMAL,
                            onSolved = { puzzleResult(SoftExitPuzzleBridge.Result.SOLVED) },
                            onLeave = { puzzleResult(SoftExitPuzzleBridge.Result.LEAVE) },
                            onBack = { puzzleResult(SoftExitPuzzleBridge.Result.BACK) }
                        )
                    }
                }
            }
            return
        }
        val packageName = intent.getStringExtra(GateRepository.GATE_TARGET_PACKAGE_EXTRA)
        val windowId = intent.getStringExtra(GateRepository.PLAN_WINDOW_EXTRA)
        if (packageName == null || windowId == null) {
            finish()
            return
        }
        this.windowId = windowId
        val app = application as TeperaApp
        setContent {
            ProvideAppLocale {
                TeperaTheme {
                    PlanOverlayScreen(
                        gateRepository = app.gateRepository,
                        packageName = packageName,
                        windowId = windowId,
                        onDone = { finish() },
                        onDecided = { decided = true }
                    )
                }
            }
        }
    }

    /** Таймер на краю й плашка «2 хв минуло» без служби доступності: щоб вигляд можна було глянути, навіть коли її не підключено. */
    private fun showOverlayPreview(kind: String) {
        val style = SoftExitStyle(this, dark = true)
        val root = android.widget.FrameLayout(this).apply { setOnClickListener { finish() } }
        if (kind == "timer") {
            val height = style.dp(EdgeTimerView.VIEW_HEIGHT_DP)
            root.addView(
                EdgeTimerView(this, style, System.currentTimeMillis() + TIMER_PREVIEW_MILLIS),
                android.widget.FrameLayout.LayoutParams(style.dp(EdgeTimerView.VIEW_WIDTH_DP), height, android.view.Gravity.TOP or android.view.Gravity.RIGHT)
                    .apply { topMargin = (resources.displayMetrics.heightPixels * 0.28f - height / 2f).toInt() }
            )
            root.postDelayed({ finish() }, TIMER_PREVIEW_MILLIS + 2_000L)
        } else if (kind != "reply") {
            val reply = kind == "toast_reply"
            root.addView(
                ExitToastView(
                    this, style, if (reply) "1:08" else "4:12", getString(com.serkodesign.tepera.R.string.soft_exit_toast_on_time),
                    if (reply) getString(com.serkodesign.tepera.R.string.soft_exit_reply_toast)
                    else getString(com.serkodesign.tepera.R.string.soft_exit_toast_of, 5)
                ),
                android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.WRAP_CONTENT, android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                    android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL
                ).apply { topMargin = (ExitToastView.TOP_DP * resources.displayMetrics.density).toInt() }
            )
            root.postDelayed({ finish() }, TOAST_PREVIEW_MILLIS)
        } else {
            val pill = style.exitPill(
                title = getString(com.serkodesign.tepera.R.string.soft_exit_title, 2),
                body = getString(com.serkodesign.tepera.R.string.soft_exit_reply_body),
                moreText = getString(com.serkodesign.tepera.R.string.soft_exit_reply_more),
                leaveText = getString(com.serkodesign.tepera.R.string.soft_exit_leave),
                onMore = { finish() }, onLeave = { finish() }
            )
            root.addView(
                pill.root,
                android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                    android.view.Gravity.BOTTOM
                ).apply { setMargins(style.dp(16), 0, style.dp(16), style.dp(72)) }
            )
        }
        setContentView(root)
    }

    private var puzzleReported = false

    private fun puzzleResult(result: SoftExitPuzzleBridge.Result) {
        if (puzzleReported) return
        puzzleReported = true
        SoftExitPuzzleBridge.listener?.invoke(result)
        finish()
    }

    /** Людина пішла з листа (Home, «Недавні», блокування): нічого не лишаємо, наступне відкриття стрічки покаже свіжий. */
    override fun onStop() {
        super.onStop()
        // Задачки: пішов без вибору — плашка м'якого виходу повертається (Home сам завершить сесію через робочий стіл).
        if (intent.getIntExtra(EXTRA_SOFT_EXIT_PUZZLES, 0) > 0) puzzleResult(SoftExitPuzzleBridge.Result.BACK)
        if (!isFinishing) finish()
    }

    companion object {
        const val EXTRA_SOFT_EXIT_PUZZLES = "soft_exit_puzzles"
        const val EXTRA_PREVIEW = "plan_preview"
        private const val TIMER_PREVIEW_MILLIS = 26_000L
        private const val TOAST_PREVIEW_MILLIS = 5_000L
        private val SERVICE_PREVIEWS = setOf("timer", "reply", "toast", "toast_reply")
        const val EXTRA_APP_LABEL = "soft_exit_app_label"
    }
}
