package com.serkodesign.tepera.screens

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.serkodesign.tepera.R
import com.serkodesign.tepera.TeperaApp
import com.serkodesign.tepera.domain.risk.DayType
import com.serkodesign.tepera.domain.risk.NextWindow
import com.serkodesign.tepera.domain.risk.PartOfDay
import com.serkodesign.tepera.gates.EdgeTimerView
import com.serkodesign.tepera.gates.ExitToastView
import com.serkodesign.tepera.gates.SoftExitStyle
import com.serkodesign.tepera.ui.gates.AccessibilityDisclosureScreen
import com.serkodesign.tepera.ui.gates.GatesScreen
import com.serkodesign.tepera.ui.risk.BerserkBlockScreen
import com.serkodesign.tepera.ui.risk.NextHourCard
import com.serkodesign.tepera.ui.risk.PlanOverlayPreview
import com.serkodesign.tepera.ui.risk.RiskHomeScreen
import com.serkodesign.tepera.ui.risk.RiskWindowUi
import com.serkodesign.tepera.ui.risk.V3WelcomeScreen
import com.serkodesign.tepera.ui.settings.FeedOpeningScreen
import com.serkodesign.tepera.ui.settings.SettingsScreen
import com.serkodesign.tepera.ui.stats.DayDetailsUiState
import com.serkodesign.tepera.ui.stats.PauseSummary
import com.serkodesign.tepera.ui.stats.TodayContent
import com.serkodesign.tepera.ui.stats.TodayUiState
import com.serkodesign.tepera.ui.stats.buildDayTimeline
import com.serkodesign.tepera.ui.theme.M3Background
import com.serkodesign.tepera.ui.theme.TeperaTheme
import java.time.LocalDateTime
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** У тестах WorkManagerInitializer не спрацьовує до `Application.onCreate`, тому піднімаємо WorkManager самі. */
class ScreensApp : TeperaApp() {
    override fun onCreate() {
        // Один процес на всі тести: вдруге `initialize` кидає помилку.
        if (!androidx.work.WorkManager.isInitialized()) {
            androidx.work.WorkManager.initialize(this, androidx.work.Configuration.Builder().build())
        }
        super.onCreate()
    }
}

/**
 * Скриншоти екранів без телефона, у світлій і темній темах. Запускаються лише з `-Pscreens` (автозбірка «Екрани»), файли — у
 * `app/build/screens`. Показують верстку, а не поведінку: дані тут вигадані або порожні. Новий екран — ще один `@Test`.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = ScreensApp::class)
class ScreensTest(private val theme: String) {

    private val app: TeperaApp get() = RuntimeEnvironment.getApplication() as TeperaApp

    private fun shot(name: String, content: @Composable () -> Unit) {
        RuntimeEnvironment.setQualifiers("uk-w412dp-h892dp-${if (theme == "dark") "night" else "notnight"}-xhdpi")
        captureRoboImage("build/screens/$name-$theme.png") { TeperaTheme { M3Background { content() } } }
    }

    private fun window(inside: Boolean) = RiskWindowUi(
        id = "w", startMinute = 22 * 60, endMinute = 24 * 60, dayType = DayType.ALL, recurrenceDays = 6, observedDays = 7, avgMinutes = 48,
        partOfDay = PartOfDay.EVENING, appLabels = listOf("Instagram"), dots = emptyList(), todayMinutes = if (inside) 12.0 else null
    )

    private fun nextHour(inside: Boolean) {
        val day = LocalDateTime.of(2026, 12, 26, 0, 0)
        val now = if (inside) day.plusHours(22).plusMinutes(40) else day.plusHours(19)
        shot(if (inside) "02-hodyna-zaraz" else "01-hodyna-poperedu") {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 48.dp)) {
                NextHourCard(window(inside), NextWindow.Occurrence("w", day.plusHours(22), day.plusHours(24)), now, now.toLocalDate())
            }
        }
    }

    @Test fun nextHourUpcoming() = nextHour(false)
    @Test fun nextHourInside() = nextHour(true)
    @Test fun home() = shot("03-persha-vkladka") { RiskHomeScreen({}, {}, {}, {}) }
    @Composable private fun FeedsCard(modifier: Modifier) = Box(modifier) {
        com.serkodesign.tepera.ui.risk.FeedAppsSection(
            app.getString(R.string.v3_home_feeds_row), List(24) { "app$it" }, app.getString(R.string.v3_home_feeds_settings_action), {}, {}
        )
    }
    /** Середня картка — вузький екран (360dp), дві нижні — він же й колонка 250dp зі шрифтом 200%. */
    @Test fun feedsRow() = shot("15-kartka-strichok") {
        androidx.compose.foundation.layout.Column(Modifier.padding(horizontal = 16.dp, vertical = 48.dp)) {
            FeedsCard(Modifier)
            FeedsCard(Modifier.padding(top = 24.dp).width(328.dp))
            val density = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, 2f)
            ) {
                FeedsCard(Modifier.padding(top = 24.dp).width(328.dp))
                FeedsCard(Modifier.padding(top = 24.dp).width(250.dp))
            }
        }
    }
    /** Іконка застосунку в круглій масці й у масці з кутами: видно центральні 72 зі 108 частин. */
    @Test fun launcherIcon() = shot("27-ikonka") {
        androidx.compose.foundation.layout.Column(Modifier.padding(48.dp)) {
            listOf(50, 28).forEach { corner ->
                Box(
                    Modifier.padding(bottom = 24.dp).size(144.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(corner)),
                    contentAlignment = androidx.compose.ui.Alignment.Center
                ) {
                    listOf(R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground).forEach {
                        androidx.compose.foundation.Image(
                            androidx.compose.ui.res.painterResource(it), null, Modifier.requiredSize(216.dp)
                        )
                    }
                }
            }
        }
    }
    @Test fun gates() = shot("04-zatrymky") { GatesScreen(app.gateRepository, app.installedAppsProvider, {}, {}) }
    @Test fun settings() = shot("05-nalashtuvannia") { SettingsScreen({}, {}, {}, {}, {}, {}, {}, {}) }
    @Test fun feedOpening() = shot("06-vidkryttia-strichky") { FeedOpeningScreen {} }
    @Test fun welcome() = shot("07-vitannia") { V3WelcomeScreen {} }
    @Test fun disclosure() = shot("08-rozkryttia") { AccessibilityDisclosureScreen({}, {}) }
    @Test fun today() = shot("09-sohodni") {
        val midnight = java.time.LocalDate.of(2026, 12, 30).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val slot = 30 * 60_000L
        val online = IntArray(48).also { it[15] = 12; it[16] = 25; it[22] = 8; it[26] = 30; it[27] = 17 }
        val gap = com.serkodesign.tepera.data.repository.GapCandidate(midnight + 17 * slot, 150)
        val firstUse = midnight + 15 * slot
        TodayContent(
            TodayUiState(
                loading = false, typicalMinutes = 104,
                details = DayDetailsUiState(
                    dayStartMillis = midnight, firstUseMillis = firstUse, onlineBySlot = online.toList(), onlineMinutes = 92,
                    timeline = buildDayTimeline(midnight, firstUse, online, listOf(gap), nowMillis = midnight + 28 * slot),
                    pauses = PauseSummary(1, gap), pauseMinutes = 150
                )
            ), {}, {}
        )
    }
    @Test fun sheetIdea() = shot("10-lyst-ideia") { PlanOverlayPreview("idea") {} }
    @Test fun sheetIdeaReply() = shot("16-lyst-ideia-vidpovisty") { PlanOverlayPreview("idea_reply") {} }
    @Test fun sheetWatching() = shot("11-lyst-znovu-tut") { PlanOverlayPreview("watching") {} }
    @Test fun sheetQuestion() = shot("12-lyst-ie-sprava") { PlanOverlayPreview("question") {} }
    @Test fun sheetPuzzle() = shot("13-lyst-zadachka") { PlanOverlayPreview("puzzle") {} }
    @Test fun grounding() = shot("14-zazemlennia") {
        BerserkBlockScreen("Стрічка почекає.", "Instagram", System.currentTimeMillis() + 25 * 60_000L, true, {}, {})
    }

    // --- Вікна служби поверх стрічки: звичайні View ---

    private fun overlay(name: String, gravity: Int, margin: Int, waitMillis: Long = 1_000, build: (Context, SoftExitStyle) -> View) {
        RuntimeEnvironment.setQualifiers("uk-w412dp-h892dp-${if (theme == "dark") "night" else "notnight"}-xhdpi")
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val style = SoftExitStyle(activity, dark = true)
        val root = FrameLayout(activity).apply { setBackgroundColor(if (theme == "dark") 0xFF101010.toInt() else 0xFFF2F2F2.toInt()) }
        val view = build(activity, style)
        val side = if (view is EdgeTimerView || view is ExitToastView) 0 else style.dp(16)
        val params = if (view is EdgeTimerView) {
            FrameLayout.LayoutParams(style.dp(EdgeTimerView.VIEW_WIDTH_DP), style.dp(EdgeTimerView.VIEW_HEIGHT_DP), gravity)
        } else if (view is ExitToastView) FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, gravity)
        else FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, gravity)
        root.addView(view, params.apply { setMargins(side, style.dp(margin), side, style.dp(margin)) })
        activity.setContentView(root)
        org.robolectric.shadows.ShadowLooper.idleMainLooper(waitMillis, java.util.concurrent.TimeUnit.MILLISECONDS)
        root.captureRoboImage("build/screens/$name-$theme.png")
    }

    @Test fun timerStart() = overlay("20-taimer-start", Gravity.TOP or Gravity.RIGHT, 160) { c, s ->
        EdgeTimerView(c, s, System.currentTimeMillis() + 119_500L)
    }

    /** Поява таймера: випин краю → росте → витягнувся. Час від початку вікна, разом із затримкою. */
    @Test fun timerBirth() = listOf(210L, 300L, 450L).forEachIndexed { i, millis ->
        overlay("26-taimer-poiava-${i + 1}", Gravity.TOP or Gravity.RIGHT, 160, millis) { c, s ->
            EdgeTimerView(c, s, System.currentTimeMillis() + 119_500L)
        }
    }

    @Test fun timerEnding() = overlay("21-taimer-kinets", Gravity.TOP or Gravity.RIGHT, 160) { c, s ->
        EdgeTimerView(c, s, System.currentTimeMillis() + 19_500L)
    }

    @Test fun pillReply() = overlay("22-plashka-2-khv", Gravity.BOTTOM, 72) { c, s ->
        s.exitPill(
            c.getString(R.string.soft_exit_title, 2), c.getString(R.string.soft_exit_reply_body),
            c.getString(R.string.soft_exit_reply_more), c.getString(R.string.soft_exit_leave), {}, {}
        ).root
    }

    @Test fun pillRegular() = overlay("23-plashka-5-khv", Gravity.BOTTOM, 72) { c, s ->
        s.exitPill(
            c.getString(R.string.soft_exit_title, 5),
            c.getString(R.string.soft_exit_body, "Instagram", c.getString(R.string.v3_sg_book)),
            c.getString(R.string.soft_exit_more), c.getString(R.string.soft_exit_leave), {}, {}
        ).root
    }

    private fun toast(name: String, time: String, subtitle: (Context) -> String) =
        overlay(name, Gravity.TOP or Gravity.CENTER_HORIZONTAL, ExitToastView.TOP_DP) { c, s ->
            ExitToastView(c, s, time, c.getString(R.string.soft_exit_toast_on_time), subtitle(c))
        }

    @Test fun toastRegular() = toast("24-tost-vchasno", "4:12") { it.getString(R.string.soft_exit_toast_of, 5) }
    @Test fun toastReply() = toast("25-tost-ne-rakhuietsia", "1:08") { it.getString(R.string.soft_exit_reply_toast) }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun themes() = listOf(arrayOf<Any>("light"), arrayOf<Any>("dark"))
    }
}
