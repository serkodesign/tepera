package com.serkodesign.tepera.ui.navigation

import androidx.compose.foundation.layout.size
import com.serkodesign.tepera.ui.theme.TeperaRadius
import com.serkodesign.tepera.ui.theme.TeperaSymbols
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.navigation.NavBackStackEntry
import com.serkodesign.tepera.ui.theme.TeperaMotion
import com.serkodesign.tepera.ui.theme.TeperaSpecs
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.serkodesign.tepera.R
import com.serkodesign.tepera.data.local.SettingsStore
import com.serkodesign.tepera.data.repository.ActivityRepository
import com.serkodesign.tepera.data.repository.BackupRepository
import com.serkodesign.tepera.data.repository.BalanceRepository
import com.serkodesign.tepera.data.repository.ExcludedAppRepository
import com.serkodesign.tepera.data.repository.GateEventRepository
import com.serkodesign.tepera.data.repository.GateRepository
import com.serkodesign.tepera.data.repository.InstalledAppsProvider
import com.serkodesign.tepera.data.repository.PatternRepository
import com.serkodesign.tepera.data.repository.PauseRepository
import com.serkodesign.tepera.data.repository.SleepWindowRepository
import com.serkodesign.tepera.data.repository.UnlockRepository
import com.serkodesign.tepera.util.ShortcutScreen
import com.serkodesign.tepera.ui.knowledge.KnowledgeBaseScreen
import com.serkodesign.tepera.ui.gates.GatePauseScreen
import com.serkodesign.tepera.ui.gates.GatesScreen
import com.serkodesign.tepera.ui.gates.GateScheduleScreen
import com.serkodesign.tepera.analytics.AnalyticsEvent
import com.serkodesign.tepera.analytics.OnboardingStep
import com.serkodesign.tepera.analytics.Tab
import com.serkodesign.tepera.analytics.analytics
import androidx.compose.ui.platform.LocalContext
import com.serkodesign.tepera.TeperaApp
import com.serkodesign.tepera.ui.settings.AboutScreen
import com.serkodesign.tepera.ui.settings.ProInterestScreen
import com.serkodesign.tepera.ui.settings.BackupRestoreScreen
import com.serkodesign.tepera.ui.settings.ExclusionListScreen
import com.serkodesign.tepera.debug.RiskSpikeScreen
import com.serkodesign.tepera.ui.risk.FeedPickerScreen
import com.serkodesign.tepera.ui.settings.BerserkScreen
import com.serkodesign.tepera.ui.settings.FeedOpeningScreen
import com.serkodesign.tepera.ui.risk.TesterStatsScreen
import com.serkodesign.tepera.ui.risk.RiskHomeScreen
import com.serkodesign.tepera.ui.risk.WindowWhyScreen
import com.serkodesign.tepera.ui.risk.WindowEditorScreen
import com.serkodesign.tepera.ui.risk.V3AccessScreen
import com.serkodesign.tepera.ui.risk.V3HoursScreen
import com.serkodesign.tepera.ui.risk.V3WelcomeScreen
import com.serkodesign.tepera.ui.settings.SettingsScreen
import com.serkodesign.tepera.ui.settings.AppearanceSettingsScreen
import com.serkodesign.tepera.ui.settings.TrackingSettingsScreen
import com.serkodesign.tepera.ui.stats.StatsScreen
import com.serkodesign.tepera.ui.splash.SplashScreen
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.ui.theme.TeperaButtonSize
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import com.serkodesign.tepera.ui.theme.TeperaIcons
import com.serkodesign.tepera.ui.theme.LocalTeperaColors
import com.serkodesign.tepera.ui.theme.SystemBarsAppearance
import com.serkodesign.tepera.ui.theme.TeperaPalette
import com.serkodesign.tepera.ui.theme.gatePauseBackground
import com.serkodesign.tepera.ui.theme.teperaGradientBackground
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

private object Routes {
    const val SPLASH = "splash"
    const val HOME = "home"
    const val A11Y_ONBOARDING = "a11y_onboarding"
    const val SETTINGS = "settings"
    const val APPEARANCE = "appearance"
    const val TRACKING_SETTINGS = "tracking_settings"
    const val EXCLUSION_LIST = "exclusion_list"
    const val BACKUP_RESTORE = "backup_restore"
    const val STATS_SHARE = "stats_share"
    const val ABOUT = "about"
    const val LANGUAGE_SETTINGS = "language_settings"
    const val RISK_SPIKE = "risk_spike"
    const val FEED_PICKER = "feed_picker"
    const val FEED_OPENING = "feed_opening"
    const val BERSERK_SETTINGS = "berserk_settings"
    const val TESTER_STATS = "tester_stats"
    const val V3_WELCOME = "v3_welcome"
    const val V3_ACCESS = "v3_access"
    const val V3_FEEDS = "v3_feeds"
    const val V3_HOURS = "v3_hours"
    const val V3_WHY = "v3_why/{windowId}"
    const val V3_WINDOW_NEW = "v3_window_new"
    const val V3_WINDOW_EDIT = "v3_window_edit/{windowId}"
    const val PRO_INTEREST = "pro_interest"
    const val GATE_SCHEDULE = "gate_schedule"
    const val GATE_FREE_OPENS = "gate_free_opens"
    const val STATS = "stats"
    const val TODAY = "today"
    const val GATES = "gates"
    const val KNOWLEDGE_BASE = "knowledge_base"
    const val KNOWLEDGE_SCROLLING = "knowledge_scrolling"

    // Чотири вкладки нижнього навбару (перебудова структури, Figma «Tepera», node 1237:461): стрічки й години,
    // застосунки з затримкою, статистика, налаштування.
    val BOTTOM_NAV_ROUTES = setOf(HOME, GATES, STATS, SETTINGS)

    const val GATE_PAUSE = "gate_pause/{packageName}"

    // Екрани, для яких уже є Figma-дизайн (сторінка "Tepera", node 1873:2567) — градієнтний фон
    // малює зовнішній Box у TeperaNavHost для ВСІХ них, не лише для вкладок навбару. **За прямим
    // запитом користувача Онбординг/Додати активність/паузу воріт теж переведено на "скляний"
    // стиль решти застосунку** — раніше вони свідомо лишались на дефолтній Material 3 темі
    // (доки для них не було Figma-фрейму), тепер стилізовані за зразком уже готових екранів
    // (Налаштування/Категорії), без окремого фрейму для кожного.
    val GRADIENT_ROUTES = BOTTOM_NAV_ROUTES + setOf(
        APPEARANCE, TRACKING_SETTINGS, EXCLUSION_LIST, BACKUP_RESTORE, STATS_SHARE, ABOUT, LANGUAGE_SETTINGS, RISK_SPIKE,
        FEED_PICKER, FEED_OPENING, BERSERK_SETTINGS, TESTER_STATS, V3_WELCOME, V3_ACCESS, V3_FEEDS, V3_HOURS, V3_WHY,
        V3_WINDOW_NEW, V3_WINDOW_EDIT, PRO_INTEREST, GATE_SCHEDULE, GATE_FREE_OPENS, A11Y_ONBOARDING, GATE_PAUSE, KNOWLEDGE_BASE,
        KNOWLEDGE_SCROLLING, TODAY
    )

    fun gatePause(packageName: String) = "gate_pause/$packageName"

    fun v3Why(windowId: String) = "v3_why/$windowId"
    fun v3WindowEdit(windowId: String) = "v3_window_edit/$windowId"
}

@Composable
fun TeperaNavHost(
    activityRepository: ActivityRepository,
    balanceRepository: BalanceRepository,
    excludedAppRepository: ExcludedAppRepository,
    installedAppsProvider: InstalledAppsProvider,
    pauseRepository: PauseRepository,
    patternRepository: PatternRepository,
    settingsStore: SettingsStore,
    sleepWindowRepository: SleepWindowRepository,
    unlockRepository: UnlockRepository,
    backupRepository: BackupRepository,
    gateRepository: GateRepository,
    gateEventRepository: GateEventRepository,
    navController: NavHostController = rememberNavController(),
    // T-5 (tepera-dev-spec.md): тап по закріпленому ярлику воріт (T-4). pendingGateRequestNonce —
    // ключ LaunchedEffect: на відміну від разових дій при вході,
    // ворота можуть відкриватись повторно з ТИМ САМИМ packageName (MainActivity.onNewIntent()) —
    // без унікального nonce на кожен тап LaunchedEffect(pendingGateTargetPackage) не перезапустився
    // б, якщо застосунок збігається з попереднім.
    pendingGateTargetPackage: String? = null,
    pendingGateRequestNonce: Long? = null,
    pendingWeeklySummaryNonce: Long? = null,
    // Ярлик "Статистика" (довгий тап по іконці). Nonce — як у воріт: повторний тап по
    // тому самому ярлику має знову перейти на екран.
    pendingShortcutScreen: ShortcutScreen? = null,
    pendingShortcutNonce: Long? = null
) {
    // Заставка — лише при першому запуску (за прямим запитом користувача): системний
    // Android-спалах (MainActivity, windowSplashScreenBackground/AnimatedIcon) уже показується
    // при КОЖНОМУ холодному старті, тож власна Compose-заставка поверх нього на звичайному
    // перезапуску (застосунок вивантажено з пам'яті) дублювала б той самий момент двома різними
    // екранами поспіль. `settingsStore.splashScreenSeen` (DataStore) вирішує старт NavHost — поки
    // перше значення не прийшло (один кадр), NavHost узагалі не композиться: той самий підхід
    // "мовчати, доки не знаємо", що вже є для `hasUsageAccess == null` на Home.
    val splashScreenSeen by settingsStore.splashScreenSeen.collectAsState(initial = null)
    if (splashScreenSeen == null) return
    val startDestination = if (splashScreenSeen == true) Routes.HOME else Routes.SPLASH
    val splashScope = rememberCoroutineScope()

    // Заставка (Routes.SPLASH) — стартова точка NavHost, тож ці "натяки" (тап по кнопці
    // категорії на віджеті/Quick Settings, тап по ярлику воріт) можуть спрацювати ДО того, як
    // Home взагалі побував у стеку. skipSplash() вставляє Home під цільовий екран замість неї —
    // інакше системна "назад" повернула б на ще не показану заставку (і повторно запустила б її
    // таймер), а popBackStack(Routes.HOME, ...) нижче (ворота/тижневе сповіщення) не знайшов би
    // HOME у стеку взагалі.
    fun skipSplash() {
        if (navController.currentDestination?.route == Routes.SPLASH) {
            navController.navigate(Routes.HOME) { popUpTo(Routes.SPLASH) { inclusive = true } }
        }
    }

    LaunchedEffect(pendingGateRequestNonce) {
        if (pendingGateTargetPackage != null) {
            skipSplash()
            navController.navigate(Routes.gatePause(pendingGateTargetPackage))
        }
    }

    // Ворота, з яких пішли без вибору («Додому», інший застосунок, блокування екрана), не лишаються в стеку: інакше
    // наступне відкриття Tepera з лаунчера показало б стару паузу замість Home. Подію рішення не пишемо — вибору не було.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (navController.currentDestination?.route == Routes.GATE_PAUSE) {
            navController.popBackStack(Routes.HOME, inclusive = false)
        }
    }

    // CC-8: тап по тижневому сповіщенню — Статистика, вкладка «Тиждень» (там «Цей тиждень»).
    var openStatsWeek by remember { mutableStateOf(false) }
    LaunchedEffect(pendingWeeklySummaryNonce) {
        if (pendingWeeklySummaryNonce != null) {
            skipSplash()
            openStatsWeek = true
            navController.navigate(Routes.STATS) {
                popUpTo(Routes.HOME) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    // Ярлик "Статистика": перехід як тап по вкладці навбару (та сама схема popUpTo/restoreState).
    LaunchedEffect(pendingShortcutNonce) {
        if (pendingShortcutScreen == null) return@LaunchedEffect
        skipSplash()
        navController.navigate(Routes.STATS) {
            popUpTo(Routes.HOME) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val onboardingScope = rememberCoroutineScope()
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // Онбординг ще не пройдено: Головна під «Вітанням» не має блимати з активним навбаром
    // (на першому запуску вітання з'являється лише за кілька секунд, і тап по навбару виводив би людину з потоку).
    val seenForBar by settingsStore.v3OnboardingSeen.collectAsState(initial = null)
    val hideBarForOnboarding = seenForBar != true

    // Аналітика (лише локальні лічильники): вкладки й проходження онбордингу — за зміною маршруту.
    // Онбординг: «розпочато» — перший екран ланцюжка; «крок пройдено» — перехід на інший крок; «завершено» — вихід на Home
    // (звичайний, «Пропустити все» чи повторно відкритий з Налаштувань крок теж потрапляють сюди — відоме спрощення).
    var lastOnboardingStep by remember { mutableStateOf<com.serkodesign.tepera.analytics.OnboardingStep?>(null) }
    LaunchedEffect(currentRoute) {
        val route = currentRoute ?: return@LaunchedEffect
        val analytics = appContext.analytics
        analyticsTabFor(route)?.let { analytics.track(AnalyticsEvent.TabViewed(it)) }
        val step = analyticsOnboardingStepFor(route)
        val last = lastOnboardingStep
        if (step != null) {
            if (last == null) analytics.track(AnalyticsEvent.OnboardingStarted)
            else if (last != step) analytics.track(AnalyticsEvent.OnboardingStepCompleted(last))
            lastOnboardingStep = step
        } else if (route == Routes.HOME && last != null) {
            analytics.track(AnalyticsEvent.OnboardingStepCompleted(last))
            analytics.track(AnalyticsEvent.OnboardingCompleted)
            lastOnboardingStep = null
        }
    }

    // Повторний тап по вже вибраній вкладці навбару (за прямим запитом користувача) прокручує
    // той екран наверх замість нічого не робити — кожен лічильник передається у відповідний
    // екран (HomeScreen/DiaryScreen/StatsScreen) як scrollToTopSignal, і зміна значення (не саме
    // значення) запускає LaunchedEffect(scrollToTopSignal) там.
    var homeScrollToTopSignal by remember { mutableStateOf(0) }
    var statsScrollToTopSignal by remember { mutableStateOf(0) }

    // Градієнт застосовується ТУТ, на самому зовнішньому Box (а не всередині HomeScreen/
    // StatsScreen) — інакше він потрапляє під contentPadding зовнішнього Scaffold і не сягає
    // країв екрана (status bar/навбар лишаються білою смугою поверх, підтверджено на
    // Samsung S23). Умовний, не глобальний: Налаштування/Категорії/Додати активність — досі
    // дефолтна Material 3 тема, для них Figma-дизайну ще нема.
    // Екран дозволів (ONBOARDING) — раніше єдиний темний виняток застосунку (#12171F +
    // PermissionsBackground()); за наданим Figma-редизайном (node 292:1587) перестилізований на той
    // самий світлий градієнт, що решта GRADIENT_ROUTES — окремого прапорця більше не потрібно.
    val useGradientBackground = currentRoute in Routes.GRADIENT_ROUTES

    // ui-redesign (TeperaColors.kt): набір кольорів задає TeperaTheme за системним світлим/темним режимом; тут лише
    // іконки системних барів під нього.
    SystemBarsAppearance(lightBars = LocalTeperaColors.current.lightSystemBars)
    // Матове скло навбару (Haze): джерело розмиття — фон і контент екрана (окремий Box нижче), навбар
    // малюється ПОВЕРХ нього, а не всередині Scaffold, інакше він потрапив би у власне джерело.
    val hazeState = remember { HazeState() }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val barVisible = currentRoute in Routes.BOTTOM_NAV_ROUTES && !hideBarForOnboarding
    val railMode = maxWidth >= com.serkodesign.tepera.ui.theme.MediumWindowWidth && barVisible
    androidx.compose.runtime.CompositionLocalProvider(com.serkodesign.tepera.ui.theme.LocalNavRail provides railMode) {
    Box(
        modifier = Modifier.hazeSource(hazeState).then(
            when {
                // Заставка малює власний повний фон (SplashScreen.kt) — тут лишень fillMaxSize,
                // без подвійного малювання позаду неї.
                currentRoute == Routes.SPLASH -> Modifier.fillMaxSize()
                currentRoute == Routes.GATE_PAUSE -> Modifier.gatePauseBackground()
                useGradientBackground -> Modifier.teperaGradientBackground()
                else -> Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            }
        )
    ) {
        Scaffold(
            containerColor = Color.Transparent
        ) { scaffoldPadding ->
            // Навмисно БЕЗ нижнього відступу scaffoldPadding: інакше екрани з навбаром-"таблеткою"
            // (Home, Статистика) отримують подвійний нижній inset (тут + власний Scaffold
            // усередині HomeScreen) і картки категорій обрізаються, не влазячи в стиснуту область.
            // Замість цього контент тепер сягає самого низу екрана, а те, що не влазить, за
            // запитом користувача просто заходить під напівпрозору "таблетку" навбару (вона
            // малюється поверх контенту, бо bottomBar розміщується останнім у Scaffold).
            val layoutDirection = LocalLayoutDirection.current
            // Переходи між екранами за патернами M3: між вкладками навбару — "fade through"
            // (зникнення + поява зі збільшенням 92% -> 100%), для решти — "shared axis X" (зсув на
            // 30dp разом із fade вперед/назад). Тривалість/криві — з [TeperaMotion].
            val slidePx = with(LocalDensity.current) { 30.dp.roundToPx() }
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier.padding(
                    top = scaffoldPadding.calculateTopPadding(),
                    start = scaffoldPadding.calculateStartPadding(layoutDirection) + if (railMode) 80.dp else 0.dp,
                    end = scaffoldPadding.calculateEndPadding(layoutDirection)
                )
                    // Широке вікно (розкладений складаний, планшет): контент не ширший за 640dp й по центру.
                    .fillMaxSize()
                    .wrapContentWidth(Alignment.CenterHorizontally)
                    .widthIn(max = if (currentRoute == Routes.HOME || currentRoute == Routes.STATS) 1000.dp else 640.dp),
                enterTransition = {
                    if (isTopLevelSwitch()) {
                        fadeIn(TeperaSpecs.enterFade()) +
                            scaleIn(tween(TeperaMotion.MEDIUM2, easing = TeperaMotion.Emphasized), initialScale = 0.92f)
                    } else {
                        slideInHorizontally(TeperaSpecs.spatial()) { slidePx } +
                            fadeIn(TeperaSpecs.enterFade())
                    }
                },
                exitTransition = {
                    if (isTopLevelSwitch()) {
                        fadeOut(TeperaSpecs.exitFade())
                    } else {
                        slideOutHorizontally(TeperaSpecs.spatial()) { -slidePx } + fadeOut(TeperaSpecs.exitFade())
                    }
                },
                popEnterTransition = {
                    if (isTopLevelSwitch()) {
                        fadeIn(TeperaSpecs.enterFade()) +
                            scaleIn(tween(TeperaMotion.MEDIUM2, easing = TeperaMotion.Emphasized), initialScale = 0.92f)
                    } else {
                        slideInHorizontally(TeperaSpecs.spatial()) { -slidePx } +
                            fadeIn(TeperaSpecs.enterFade())
                    }
                },
                popExitTransition = {
                    if (isTopLevelSwitch()) {
                        fadeOut(TeperaSpecs.exitFade())
                    } else {
                        slideOutHorizontally(TeperaSpecs.spatial()) { slidePx } + fadeOut(TeperaSpecs.exitFade())
                    }
                }
            ) {
            composable(Routes.SPLASH) {
                SplashScreen(
                    onFinished = {
                        splashScope.launch { settingsStore.setSplashScreenSeen() }
                        navController.navigate(Routes.HOME) {
                            popUpTo(Routes.SPLASH) { inclusive = true }
                        }
                    }
                )
            }
            composable(Routes.HOME) {
                val v3Seen by settingsStore.v3OnboardingSeen.collectAsState(initial = null)
                LaunchedEffect(v3Seen) { if (v3Seen == false) navController.navigate(Routes.V3_WELCOME) }
                // Той, хто вже пройшов онбординг до появи кроку з розкриттям, бачить його один раз (без згоди й без «Не зараз» раніше).
                val a11ySeen by settingsStore.a11yOnboardingSeen.collectAsState(initial = true)
                LaunchedEffect(v3Seen, a11ySeen) {
                    if (v3Seen == true && !a11ySeen && com.serkodesign.tepera.util.GateAccessibility.isAvailable &&
                        !com.serkodesign.tepera.util.A11yConsentStore.isAccepted(appContext)
                    ) {
                        delay(400)
                        // Лише якщо перша вкладка досі перед очима: онбординг міг уже сам перейти на цей крок.
                        if (navController.currentBackStackEntry?.destination?.route == Routes.HOME) {
                            navController.navigate(Routes.A11Y_ONBOARDING)
                        }
                    }
                }
                // Поки онбординг не пройдено, вкладку не показуємо: під «Вітанням» вона лише блимала б.
                if (v3Seen == true) {
                    RiskHomeScreen(
                        onOpenFeedPicker = { navController.navigate(Routes.FEED_PICKER) },
                        onOpenAccess = { navController.navigate(Routes.V3_ACCESS) },
                        onOpenWhy = { windowId -> navController.navigate(Routes.v3Why(windowId)) },
                        onAddWindow = { navController.navigate(Routes.V3_WINDOW_NEW) },
                        onEditWindow = { id -> navController.navigate(Routes.v3WindowEdit(id)) },
                        onOpenToday = { navController.navigate(Routes.TODAY) { launchSingleTop = true } }
                    )
                } else {
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize())
                }
                // Аналітика рівня 2: одноразовий вибір (нові й існуючі користувачі) — лише коли онбординг уже пройдено.
                AnalyticsConsentGate(settingsStore, activityRepository) {
                    val a11yPending = com.serkodesign.tepera.util.GateAccessibility.isAvailable &&
                        !settingsStore.a11yOnboardingSeen.first() &&
                        !com.serkodesign.tepera.util.A11yConsentStore.isAccepted(appContext)
                    settingsStore.v3OnboardingSeen.first() && !a11yPending
                }
            }
            composable(Routes.STATS) {
                StatsScreen(
                    balanceRepository = balanceRepository,
                    patternRepository = patternRepository,
                    settingsStore = settingsStore,
                    sleepWindowRepository = sleepWindowRepository,
                    unlockRepository = unlockRepository,
                    pauseRepository = pauseRepository,
                    scrollToTopSignal = statsScrollToTopSignal,
                    openWeek = openStatsWeek,
                    onWeekOpened = { openStatsWeek = false },
                    onOpenWhy = { windowId -> navController.navigate(Routes.v3Why(windowId)) }
                )
            }
            composable(Routes.TODAY) {
                com.serkodesign.tepera.ui.stats.TodayScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.KNOWLEDGE_BASE) {
                KnowledgeBaseScreen(
                    onOpenScrollingNotes = { navController.navigate(Routes.KNOWLEDGE_SCROLLING) },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.KNOWLEDGE_SCROLLING) {
                com.serkodesign.tepera.ui.knowledge.ScrollingNotesScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.A11Y_ONBOARDING) {
                com.serkodesign.tepera.ui.gates.AccessibilityOnboardingStep(
                    settingsStore = settingsStore,
                    onDone = {
                        onboardingScope.launch {
                            if (!settingsStore.v3OnboardingSeen.first()) {
                                // Онбординг ще триває: далі доступ до статистики; Welcome прибираємо зі стека.
                                navController.navigate(Routes.V3_ACCESS) { popUpTo(Routes.V3_WELCOME) { inclusive = true } }
                            } else {
                                navController.popBackStack(Routes.HOME, inclusive = false)
                            }
                        }
                    }
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onOpenAppearance = { navController.navigate(Routes.APPEARANCE) },
                    onOpenTracking = { navController.navigate(Routes.TRACKING_SETTINGS) },
                    onOpenDataPrivacy = { navController.navigate(Routes.BACKUP_RESTORE) },
                    onOpenProInterest = { navController.navigate(Routes.PRO_INTEREST) },
                    onOpenKnowledgeBase = { navController.navigate(Routes.KNOWLEDGE_BASE) },
                    onOpenLanguage = { navController.navigate(Routes.LANGUAGE_SETTINGS) },
                    onOpenAbout = { navController.navigate(Routes.ABOUT) },
                    onReplayTutorial = { navController.popBackStack(Routes.HOME, inclusive = false) }
                )
            }
            composable(Routes.APPEARANCE) {
                AppearanceSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.TRACKING_SETTINGS) {
                TrackingSettingsScreen(
                    settingsStore = settingsStore,
                    sleepWindowRepository = sleepWindowRepository,
                    balanceRepository = balanceRepository,
                    onOpenExclusionList = { navController.navigate(Routes.EXCLUSION_LIST) },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.GATES) {
                GatesScreen(
                    gateRepository = gateRepository,
                    installedAppsProvider = installedAppsProvider,
                    onOpenSchedule = { navController.navigate(Routes.GATE_SCHEDULE) },
                    onOpenFreeOpens = { navController.navigate(Routes.GATE_FREE_OPENS) }
                )
            }
            composable(Routes.GATE_FREE_OPENS) {
                com.serkodesign.tepera.ui.gates.FreeOpensScreen(
                    gateRepository = gateRepository,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(
                Routes.GATE_PAUSE,
                arguments = listOf(navArgument("packageName") { type = NavType.StringType })
            ) { entry ->
                GatePauseScreen(
                    gateRepository = gateRepository,
                    gateEventRepository = gateEventRepository,
                    packageName = entry.arguments?.getString("packageName").orEmpty(),
                    // popBackStack(HOME, inclusive = false) замість одного кроку назад: якщо
                    // ворота відкрились, поки застосунок уже стояв на іншому екрані (напр.
                    // GatesScreen), звичайний одиничний pop повернув би саме туди — а разом із
                    // moveTaskToBack() у GatePauseScreen це означало б, що НАСТУПНЕ відкриття
                    // Tepera з лаунчера показує проміжний екран замість Home.
                    onDone = { navController.popBackStack(Routes.HOME, inclusive = false) }
                )
            }
            composable(Routes.EXCLUSION_LIST) {
                ExclusionListScreen(
                    installedAppsProvider = installedAppsProvider,
                    excludedAppRepository = excludedAppRepository,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.GATE_SCHEDULE) {
                GateScheduleScreen(
                    gateRepository = gateRepository,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.PRO_INTEREST) {
                ProInterestScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.LANGUAGE_SETTINGS) {
                com.serkodesign.tepera.ui.settings.LanguageSettingsScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.ABOUT) {
                AboutScreen(
                    onOpenTesterStats = { navController.navigate(Routes.TESTER_STATS) },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.V3_WELCOME) {
                // Системне «назад» на першому екрані онбордингу виходить із застосунку (інакше Home одразу повертає сюди).
                val activity = androidx.compose.ui.platform.LocalContext.current.let { ctx ->
                    generateSequence(ctx) { (it as? android.content.ContextWrapper)?.baseContext }.filterIsInstance<android.app.Activity>().firstOrNull()
                }
                androidx.activity.compose.BackHandler { activity?.finish() }
                // Порядок (варіант «пізні дозволи»): вітання → години → Головна. Доступ до статистики й стрічки людина відкриває
                // сама з картки на Головній, службу доступності пропонує тиха картка там же. «Назад» з годин веде на вітання.
                V3WelcomeScreen(onStart = { navController.navigate(Routes.V3_HOURS) })
            }
            composable(Routes.V3_ACCESS) {
                V3AccessScreen(
                    // «Не зараз»: онбординг закрито, Головна покаже картку «Потрібен доступ» і поверне сюди, коли людина готова.
                    onSkip = {
                        appContext.analytics.track(AnalyticsEvent.OnboardingAccessSkipped)
                        onboardingScope.launch {
                            settingsStore.setV3OnboardingSeen(true)
                            // Людина щойно відмовила на перший складний дозвіл: другий (Спеціальні можливості) одразу не просимо.
                            // Про нього нагадає тиха картка на Головній (лише beta).
                            settingsStore.setA11yOnboardingSeen()
                            if (!navController.popBackStack(Routes.HOME, inclusive = false)) navController.popBackStack()
                        }
                    },
                    onGranted = {
                        // Сам екран доступу теж прибираємо зі стека: після кроку розкриття Welcome уже знятий, і без цього
                        // «Продовжити» на виборі застосунків поверталось на V3_ACCESS, який одразу відкривав вибір знову.
                        navController.navigate(Routes.V3_FEEDS) {
                            popUpTo(Routes.V3_ACCESS) { inclusive = true }
                        }
                    }
                )
            }
            composable(Routes.V3_FEEDS) {
                FeedPickerScreen(
                    onBack = { navController.popBackStack() },
                    onDone = {
                        onboardingScope.launch {
                            settingsStore.setV3OnboardingSeen(true)
                            // Збірка зі службою доступності: після годин і стрічок пропонуємо її (ідея поверх стрічки).
                            val a11yPending = com.serkodesign.tepera.util.GateAccessibility.isAvailable &&
                                !com.serkodesign.tepera.util.A11yConsentStore.isAccepted(appContext) &&
                                !settingsStore.a11yOnboardingSeen.first()
                            if (a11yPending) {
                                navController.navigate(Routes.A11Y_ONBOARDING) { popUpTo(Routes.V3_FEEDS) { inclusive = true } }
                            } else {
                                // Завжди на Home, незалежно від того, чи Welcome ще в стеку.
                                if (!navController.popBackStack(Routes.HOME, inclusive = false)) navController.popBackStack()
                            }
                        }
                    }
                )
            }
            composable(Routes.V3_HOURS) {
                V3HoursScreen(
                    // Онбординг завершено тут, без жодного дозволу на статистику.
                    onDone = {
                        onboardingScope.launch {
                            // Спершу «розкриття побачене»: інакше Головна сама перекинула б на крок служби доступності.
                            settingsStore.setA11yOnboardingSeen()
                            settingsStore.setV3OnboardingSeen(true)
                            navController.popBackStack(Routes.HOME, inclusive = false)
                        }
                    },
                    onOtherTime = { navController.navigate(Routes.V3_WINDOW_NEW) }
                )
            }
            composable(
                Routes.V3_WHY,
                arguments = listOf(navArgument("windowId") { type = NavType.StringType })
            ) { entry ->
                WindowWhyScreen(
                    onEdit = { id -> navController.navigate(Routes.v3WindowEdit(id)) },
                    windowId = entry.arguments?.getString("windowId").orEmpty(),
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.V3_WINDOW_NEW) { WindowEditorScreen(windowId = null, onBack = { navController.popBackStack() }) }
            composable(
                Routes.V3_WINDOW_EDIT,
                arguments = listOf(navArgument("windowId") { type = NavType.StringType })
            ) { entry ->
                WindowEditorScreen(
                    windowId = entry.arguments?.getString("windowId"),
                    onBack = { navController.popBackStack(Routes.HOME, inclusive = false) }
                )
            }
            composable(Routes.FEED_PICKER) { 
                FeedPickerScreen(
                    onBack = { navController.popBackStack() },
                    onOpenOpening = { navController.navigate(Routes.FEED_OPENING) },
                    onOpenBerserk = { navController.navigate(Routes.BERSERK_SETTINGS) }
                )
            }
            composable(Routes.FEED_OPENING) { FeedOpeningScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.BERSERK_SETTINGS) { BerserkScreen(onBack = { navController.popBackStack() }) }
            composable(Routes.TESTER_STATS) {
                TesterStatsScreen(
                    onBack = { navController.popBackStack() },
                    onOpenTools = { navController.navigate(Routes.RISK_SPIKE) },
                    onRestartOnboarding = {
                        onboardingScope.launch {
                            settingsStore.setV3OnboardingSeen(false)
                            // Щоб пройти й розкриття служби доступності ще раз (без цього крок вважається побаченим).
                            settingsStore.setA11yOnboardingSeen(false)
                            com.serkodesign.tepera.util.A11yConsentStore.reset(appContext)
                            navController.navigate(Routes.V3_WELCOME)
                        }
                    }
                )
            }
            composable(Routes.RISK_SPIKE) {
                RiskSpikeScreen(onBack = { navController.popBackStack() })
            }
            composable(Routes.BACKUP_RESTORE) {
                BackupRestoreScreen(
                    backupRepository = backupRepository,
                    onOpenStatsShare = { navController.navigate(Routes.STATS_SHARE) },
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.STATS_SHARE) {
                com.serkodesign.tepera.ui.settings.StatsShareScreen(onBack = { navController.popBackStack() })
            }
        }
    }
    }
    if (barVisible) {
        val onReselected: (String) -> Unit = { route ->
            when (route) {
                Routes.HOME -> homeScrollToTopSignal++
                Routes.STATS -> statsScrollToTopSignal++
            }
        }
        if (railMode) {
            // Широке вікно (розкладений складаний, планшет): вертикальна панель ліворуч замість нижньої «таблетки».
            TeperaNavRail(
                currentRoute = currentRoute,
                navController = navController,
                modifier = Modifier.align(Alignment.CenterStart),
                onReselected = onReselected
            )
        } else {
            TeperaBottomNavBar(
                currentRoute = currentRoute,
                navController = navController,
                hazeState = hazeState,
                modifier = Modifier.align(Alignment.BottomCenter),
                onReselected = onReselected
            )
        }
    }
    }
    }
}

/** Бічна навігаційна панель: ті самі чотири вкладки, що в нижній «таблетці», вертикально. */
@Composable
private fun TeperaNavRail(
    currentRoute: String?,
    navController: NavHostController,
    modifier: Modifier = Modifier,
    onReselected: (String) -> Unit
) {
    val isDark = com.serkodesign.tepera.ui.theme.LocalTeperaColors.current.isDark
    val shape = RoundedCornerShape(TeperaRadius.nav)
    androidx.compose.foundation.layout.Column(
        modifier = modifier
            .padding(start = 12.dp)
            .clip(shape)
            .background(if (isDark) Color(0xFF16201B).copy(alpha = 0.80f) else Color.White.copy(alpha = 0.78f))
            .border(1.dp, Color.White.copy(alpha = if (isDark) 0.12f else 0.7f), shape)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val tabs = listOf(
            NavTabSpec(Routes.HOME, TeperaSymbols.Schedule, R.string.nav_tab_hours),
            NavTabSpec(Routes.GATES, TeperaSymbols.PauseCircle, R.string.nav_tab_gates),
            NavTabSpec(Routes.STATS, TeperaIcons.LeaderboardFilled, R.string.stats_nav_action),
            NavTabSpec(Routes.SETTINGS, TeperaIcons.Settings, R.string.settings_screen_title)
        )
        tabs.forEach { tab ->
            NavPillTab(
                icon = tab.icon,
                label = stringResource(tab.label),
                selected = currentRoute == tab.route,
                // Квадрат за висотою вкладки (48): вибрана — рівне коло.
                modifier = Modifier.width(48.dp),
                onClick = {
                    if (currentRoute != tab.route) {
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    } else {
                        onReselected(tab.route)
                    }
                }
            )
        }
    }
}

/**
 * Наступний непройдений крок онбордингу або null, коли всі пройдені: Welcome → категорії → оцінка Online →
 * орієнтир → розкриття доступності (лише beta) → ворота → дозвіл (останній, лише без доступу). Пропозиція віджета — тепер картка Home, не крок.
 */
private fun analyticsTabFor(route: String): Tab? = when (route) {
    Routes.HOME -> Tab.TODAY
    Routes.GATES -> Tab.GATES
    Routes.STATS -> Tab.DATA
    Routes.SETTINGS -> Tab.SETTINGS
    else -> null
}

private fun analyticsOnboardingStepFor(route: String): OnboardingStep? = when (route) {
    Routes.V3_WELCOME -> OnboardingStep.WELCOME
    Routes.A11Y_ONBOARDING -> OnboardingStep.ACCESSIBILITY
    Routes.V3_FEEDS -> OnboardingStep.FEEDS
    Routes.V3_HOURS -> OnboardingStep.HOURS
    Routes.V3_ACCESS -> OnboardingStep.PERMISSIONS
    else -> null
}

/**
 * Вибір «Допомогти покращити Tepera». Нічого не показує, коли в збірці нема ключа віддаленої аналітики або вибір
 * уже зроблено. Питає не на старті, а після першого досвіду: є хоч один запис активності або минуло ≥ 2 діб від
 * першого запуску. «Не зараз» відкладає питання на 30 днів, другий «Не зараз» = «Ні, дякую».
 */
@Composable
private fun AnalyticsConsentGate(
    settingsStore: SettingsStore,
    activityRepository: ActivityRepository,
    isReady: suspend () -> Boolean
) {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as com.serkodesign.tepera.TeperaApp
    if (!app.remoteAnalyticsAvailable) return
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val now = System.currentTimeMillis()
        val opens = app.analyticsConsent.registerOpen()
        if (!app.analyticsConsent.isDue(now)) return@LaunchedEffect
        delay(2000)
        if (!isReady()) return@LaunchedEffect
        val firstLaunch = settingsStore.firstLaunchMillis.first()
        // Будь-який із сигналів «людина вже користується»: ≥ 2 доби, запис активності, налаштоване ядро
        // (обрані застосунки-стрічки або власноруч додана година), третє відкриття.
        val experienced = (firstLaunch > 0L && now - firstLaunch >= 2L * 24 * 60 * 60 * 1000) ||
            opens >= 3 ||
            activityRepository.observeEntriesInRange(0L, now).first().isNotEmpty() ||
            app.feedAppRepository.observeAll().first().isNotEmpty() ||
            app.riskWindowRepository.observeWindows().first().any { it.isManual }
        if (experienced) {
            app.analyticsConsent.markShown()
            app.analytics.track(com.serkodesign.tepera.analytics.AnalyticsEvent.ConsentPromptShown)
            show = true
        }
    }
    if (show) {
        com.serkodesign.tepera.ui.onboarding.AnalyticsConsentDialog { answer ->
            app.answerAnalyticsConsent(answer)
            show = false
        }
    }
}

/**
 * Нижній навбар — Figma «Tepera», node 1237:461: «пігулка» заввишки 66 з відступом 8, чотири рівні вкладки лише з
 * іконками, вибрана — капсула 48 заввишки. Кольори — з теми (темна й світла).
 */
@Composable
private fun TeperaBottomNavBar(
    currentRoute: String?,
    navController: NavHostController,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    onReselected: (String) -> Unit
) {
    // enableEdgeToEdge() (MainActivity) малює контент ПІД системними барами — без урахування інсету «пігулка»
    // ховалась під 3-кнопковим системним навбаром (Huawei P9).
    val navigationBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val isDark = com.serkodesign.tepera.ui.theme.LocalTeperaColors.current.isDark
    Row(
        modifier = modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp + navigationBarInset)
            .height(66.dp)
            .clip(RoundedCornerShape(TeperaRadius.nav))
            // Матове скло: розмите тло + ледь помітне зерно — лише там, де Haze розмиває сам (Android 12L+). На старіших
            // примусовий RenderScript-режим малює суцільну темну пластину, що не оновлюється при прокрутці (Huawei P9,
            // Android 8), тож там — напівпрозоре тло без розмиття: контент ледь просвічує.
            .then(
                if (android.os.Build.VERSION.SDK_INT >= 32) Modifier.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        tint = null,
                        blurRadius = 24.dp,
                        noiseFactor = 0.08f,
                        fallbackTint = HazeTint(if (isDark) Color(0xFF1E2622).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.85f))
                    )
                ) else Modifier.background(if (isDark) Color(0xFF16201B).copy(alpha = 0.80f) else Color.White.copy(alpha = 0.78f))
            )
            // Напівпрозорий відтінок поверх розмиття: зверху світліше — «відблиск» скла.
            .background(
                Brush.verticalGradient(
                    if (isDark) listOf(Color(0xFF9DB8A8).copy(alpha = 0.18f), Color(0xFF121714).copy(alpha = 0.40f))
                    else listOf(Color.White.copy(alpha = 0.50f), Color.White.copy(alpha = 0.22f))
                )
            )
            // Кромка скла: яскравіша зверху, майже зникає по боках і ледь повертається знизу.
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (isDark) 0.28f else 0.95f),
                        Color.White.copy(alpha = if (isDark) 0.04f else 0.35f),
                        Color.White.copy(alpha = if (isDark) 0.10f else 0.70f)
                    )
                ),
                RoundedCornerShape(TeperaRadius.nav)
            )
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val tabs = listOf(
            NavTabSpec(Routes.HOME, TeperaSymbols.Schedule, R.string.nav_tab_hours),
            NavTabSpec(Routes.GATES, TeperaSymbols.PauseCircle, R.string.nav_tab_gates),
            NavTabSpec(Routes.STATS, TeperaIcons.LeaderboardFilled, R.string.stats_nav_action),
            NavTabSpec(Routes.SETTINGS, TeperaIcons.Settings, R.string.settings_screen_title)
        )
        tabs.forEach { tab ->
            NavPillTab(
                icon = tab.icon,
                label = stringResource(tab.label),
                selected = currentRoute == tab.route,
                modifier = Modifier.weight(1f),
                onClick = {
                    if (currentRoute != tab.route) {
                        navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    } else {
                        onReselected(tab.route)
                    }
                }
            )
        }
    }
}

private data class NavTabSpec(val route: String, val icon: ImageVector, @androidx.annotation.StringRes val label: Int)

@Composable
private fun NavPillTab(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = com.serkodesign.tepera.ui.theme.LocalTeperaColors.current.isDark
    val contentColor by animateColorAsState(
        when {
            !selected -> if (isDark) Color(0xFF8C948E) else Color(0xFF505050)
            isDark -> Color(0xFF0C1A10)
            else -> TeperaPalette.navPillSelectedContent
        },
        TeperaSpecs.effects(), label = "navTabContent"
    )
    val fill by animateColorAsState(
        when {
            !selected -> Color.Transparent
            isDark -> Color.White
            else -> TeperaPalette.navPillSelected
        },
        TeperaSpecs.effects(), label = "navTabFill"
    )
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(fill)
            // Вкладка з роллю Tab і станом selected — скрінрідер озвучує "вкладка, вибрано" (WCAG 4.1.2).
            .selectable(selected = selected, role = androidx.compose.ui.semantics.Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = label, tint = contentColor, modifier = Modifier.size(24.dp))
    }
}

/** Перехід між двома вкладками навбару (Home/Diary/Stats) — для них M3 "fade through". */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isTopLevelSwitch(): Boolean =
    initialState.destination.route in Routes.BOTTOM_NAV_ROUTES && targetState.destination.route in Routes.BOTTOM_NAV_ROUTES
