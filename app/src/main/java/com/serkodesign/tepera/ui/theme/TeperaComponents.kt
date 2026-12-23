package com.serkodesign.tepera.ui.theme

import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.foundation.focusable
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo

import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serkodesign.tepera.R
import kotlin.math.roundToInt

/**
 * Спільні "скляні" елементи для екранів другого рівня (Налаштування, Категорії, Виключені
 * застосунки, Резервне копіювання) з Figma-фрейму Everyday_Designs (сторінка "Tepera",
 * node 1951:909) — на відміну від Home/Статистики (TeperaPalette.teperaGradientBackground()),
 * ці екрани мають власний заголовок (кругла напівпрозора кнопка "назад" + текст) замість
 * TopAppBar, і "скляні" картки-рядки замість Material3 ListItem/Card.
 */

/**
 * Круглий напівпрозорий back-button + заголовок — замінює TopAppBar на цих екранах.
 * [trailing] — необов'язковий слот праворуч (напр. кнопка видалення на "Редагувати активність",
 * T-8+ styling pass) — порожній за замовчуванням, існуючі виклики без змін.
 */
@Composable
fun GlassScreenHeader(
    title: String,
    // null — екран-вкладка нижнього навбару: кнопки «назад» нема.
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        if (onBack != null) TeperaIconButton(
            icon = TeperaSymbols.ArrowBack,
            contentDescription = stringResource(R.string.nav_back),
            onClick = onBack,
            shape = CircleShape,
            containerColor = TeperaPalette.cardTranslucent,
            iconSize = 20.dp
        )
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Medium, fontSize = 24.sp),
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        trailing()
    }
}

/**
 * Єдиний стиль підзаголовка розділу поза картками (Figma «Tepera», «Наступна година», 1237:312): 19/24 Regular.
 * Колір задає місце виклику (на сторінці — колір тексту теми).
 */
@Composable
fun sectionTitleStyle(): androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 19.sp, lineHeight = 24.sp)

/** Заголовок секції списку ("Активні", "Архівовано", "Excluded", "All" тощо). */
@Composable
fun GlassSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    topPadding: Dp = 8.dp,
    bottomPadding: Dp = 8.dp
) {
    Text(
        text = title,
        style = sectionTitleStyle(),
        modifier = modifier.padding(start = 8.dp, end = 8.dp, top = topPadding, bottom = bottomPadding).semantics { heading() }
    )
}

/**
 * Один "скляний" рядок картки: іконка (будь-який слот — тонований вектор у кружку чи реальна
 * бітмапа застосунку), назва, і trailing-слот (шеврон для навігації або Switch для перемикача).
 */
@Composable
fun GlassRow(
    label: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    // 24dp — для рядків категорій (та сама форма, що рядок активності на Home); решта рядків Налаштувань — 16dp.
    cornerRadius: Dp = 16.dp,
    // Необов'язковий блок під рядком, усередині тієї самої картки (напр. кнопка «Увімкнути доступ»).
    below: (@Composable () -> Unit)? = null,
    // Короткий підпис одразу під назвою (4dp), усередині тієї ж колонки з назвою.
    supporting: String? = null,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cornerRadius))
            .background(TeperaPalette.settingsCardFill)
            // Обводка 1dp білим 100% (за запитом) — лише світла тема, як у картках активностей.
            .then(TeperaPalette.activityCardIdleBorder?.let { Modifier.border(1.dp, it, RoundedCornerShape(cornerRadius)) } ?: Modifier)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            leading()
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(text = label, style = MaterialTheme.typography.bodyLarge)
                if (supporting != null) Text(
                    text = supporting,
                    style = MaterialTheme.typography.bodySmall,
                    color = TeperaPalette.buttonBrandDark.copy(alpha = 0.7f)
                )
            }
            trailing()
        }
        if (below != null) {
            Box(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) { below() }
        }
    }
}

/** Іконка в кольоровому кружку — стандартний "тайл" для навігаційних рядків Налаштувань. */
@Composable
fun TeperaIconCircle(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    background: Color = TeperaPalette.brandAccentSoft,
    tint: Color = TeperaPalette.brandAccent,
    size: androidx.compose.ui.unit.Dp = 40.dp
) {
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(background),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint)
    }
}

/** Шеврон "перейти" для навігаційних GlassRow (Frame 9 у фреймі). */
@Composable
fun NavChevron(modifier: Modifier = Modifier) {
    Icon(
        TeperaSymbols.ChevronRight,
        contentDescription = null,
        modifier = modifier
    )
}

/** Кольори перемикача: увімкнений — фірмовий темно-зелений (як на toggle track у фреймі), вимкнений — за Material 3 (суцільний трек, рамка й ручка кольору outline). */
@Composable
fun teperaSwitchColors() = SwitchDefaults.colors(
    // «Світанок»: світлий персиковий трек (акцент) і темний движок для чіткого контрасту; решта — як було.
    // Макет «Нове в 1.3.0»: зелений трек (середина градієнта #27CC74→#14A657; M3-трек не вміє градієнт) і білий кружок.
    checkedTrackColor = M3Palette.feedGreen,
    checkedThumbColor = Color.White,
    checkedBorderColor = Color.Transparent,
    // Темна тема: без сірої заливки вимкненого треку — лише контур і кружок.
    uncheckedTrackColor = if (TeperaPalette.colors.isDark) Color.Transparent else TeperaPalette.switchTrackOff,
    uncheckedThumbColor = if (TeperaPalette.colors.isDark) TeperaPalette.switchOutlineOff else TeperaActionAccent,
    uncheckedBorderColor = if (TeperaPalette.colors.isDark) TeperaPalette.switchOutlineOff else TeperaActionAccent
)

/**
 * "Таблетка"-перемикач на кілька варіантів (мова, і будь-де ще) — власна реалізація, а не
 * Material3 SingleChoiceSegmentedButtonRow: у фреймі суцільна напівпрозора "капсула" з ОДНИМ
 * суцільним білим чіпом на вибраному варіанті, без розділових ліній між сегментами.
 */
@Composable
fun <T> PillSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    // Анімація M3: білий "чіп" ковзає від старого варіанта до нового (emphasized, 300 мс), а не
    // з'являється миттєво на новому місці.
    val gap = 4.dp
    val selectedIndex = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(TeperaRadius.card))
            .background(if (TeperaPalette.colors.isDark) Color.White.copy(alpha = 0.05f) else TeperaPalette.cardTranslucent)
            .then(if (TeperaPalette.colors.isDark) Modifier else Modifier.border(1.dp, TeperaPalette.fieldBorder, RoundedCornerShape(TeperaRadius.card)))
            .padding(4.dp)
    ) {
        val itemWidth = (maxWidth - gap * (options.size - 1)) / options.size
        val indicatorOffset by animateDpAsState(
            targetValue = (itemWidth + gap) * selectedIndex,
            animationSpec = TeperaSpecs.spatial(),
            label = "segmentIndicator"
        )
        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(itemWidth)
                .fillMaxHeight()
                .background(TeperaGreenGradient, RoundedCornerShape(TeperaRadius.control))
        )
        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
            options.forEach { (value, label) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(TeperaRadius.control))
                        .selectable(selected = value == selected, role = Role.RadioButton, onClick = { onSelect(value) }),
                    contentAlignment = Alignment.Center
                ) {
                    // ui-redesign: вибраний сегмент — головна дія (референси: вибраний чип), текст контрастний до неї.
                    Text(
                        label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = when {
                            value == selected -> Color.White
                            TeperaPalette.colors.isDark -> Color(0xFFA3AAA5)
                            else -> TeperaActionAccent
                        }
                    )
                }
            }
        }
    }
}

/**
 * Слайдер таргету Online-часу по цілих годинах (Settings, node 1951:1106) — за запитом
 * користувача, замість текстового поля з довільними хвилинами. Капсула з фрейму: ширина
 * заповненого чіпа = hours/maxHours від повної ширини (математично підтверджено самим
 * фреймом — приклад "3h" займає 128.64/343 ≈ 37.5% ширини, що дорівнює 3/8). Власна реалізація
 * через pointerInput, а не Material3 Slider: потрібен суцільний чіп-заповнення на всю висоту
 * капсули з текстом усередині, а не тонка лінія-трек + окремий кружок-повзунок.
 */
@Composable
fun HourRangeSlider(
    hours: Int,
    onHoursChange: (Int) -> Unit,
    valueLabel: @Composable (Int) -> String,
    modifier: Modifier = Modifier,
    minHours: Int = 1,
    maxHours: Int = 8,
    accessibilityLabel: String? = null
) {
    val valueText = valueLabel(hours)
    fun hoursFromFraction(fraction: Float) =
        (fraction * maxHours).roundToInt().coerceIn(minHours, maxHours)

    // Анімація M3: тап плавно "дотягує" заповнення до нового значення (emphasized, 300 мс);
    // під час перетягування чіп іде за пальцем миттєво, без відставання.
    var dragging by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(100.dp))
            .background(TeperaPalette.cardTranslucent)
            .padding(4.dp)
            // Доступність (WCAG 4.1.2/2.1.1): повзунок з роллю, значенням і кроком для скрінрідера (свайп вгору/вниз
            // змінює значення) та стрілками клавіатури; без цього кастомний жест був недоступний не-дотиковим способом.
            .semantics {
                accessibilityLabel?.let { contentDescription = it }
                stateDescription = valueText
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = hours.toFloat(),
                    range = minHours.toFloat()..maxHours.toFloat(),
                    steps = (maxHours - minHours - 1).coerceAtLeast(0)
                )
                setProgress { target ->
                    onHoursChange(target.roundToInt().coerceIn(minHours, maxHours))
                    true
                }
            }
            .focusable()
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.DirectionRight, Key.DirectionUp -> { onHoursChange((hours + 1).coerceAtMost(maxHours)); true }
                        Key.DirectionLeft, Key.DirectionDown -> { onHoursChange((hours - 1).coerceAtLeast(minHours)); true }
                        else -> false
                    }
                } else {
                    false
                }
            }
            .pointerInput(minHours, maxHours) {
                detectTapGestures { offset ->
                    onHoursChange(hoursFromFraction(offset.x / size.width.toFloat()))
                }
            }
            .pointerInput(minHours, maxHours) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false }
                ) { change, _ ->
                    change.consume()
                    onHoursChange(hoursFromFraction(change.position.x / size.width.toFloat()))
                }
            }
    ) {
        // T-12 (tepera-dev-spec.md): вікно сну ввело слайдери з minHours=0 (0:00 — цілком
        // звичайне значення початку вікна), де попередня нижня межа 0.05f давала чіп занадто
        // вузьким для власного підпису ("0:00" переносився на два рядки в капсулі 44dp,
        // підтверджено на Samsung S23) — попередній єдиний виклик з minHours=1 (таргет
        // Online-часу) ніколи не діставався до hours=0, тож цей край не проявлявся раніше.
        // 0.16f — емпіричний мінімум, що вміщує "23:00"/"0:00" в один рядок.
        val targetFraction = (hours.toFloat() / maxHours).coerceIn(0.16f, 1f)
        val fraction by animateFloatAsState(
            targetValue = targetFraction,
            animationSpec = if (dragging) snap() else TeperaSpecs.spatial(),
            label = "sliderFill"
        )
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction)
                .clip(RoundedCornerShape(100.dp))
                .background(TeperaPalette.cardActive),
            contentAlignment = Alignment.Center
        ) {
            Text(valueText, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
        }
        // За прямим запитом користувача: тихі стрілки по краях, щоб було видніше, що капсулу
        // можна тягнути вліво/вправо (самого "повзунка" тут нема — лише заповнення, тож
        // перетягуваність інакше не читається візуально). Суто декоративні (clearAndSetSemantics) —
        // сам Box вище вже має повну семантику повзунка.
        Icon(
            TeperaSymbols.ChevronRight,
            contentDescription = null,
            tint = TeperaPalette.buttonBrandDark.copy(alpha = 0.35f),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 6.dp)
                .size(18.dp)
                .graphicsLayer(scaleX = -1f)
                .clearAndSetSemantics {}
        )
        Icon(
            TeperaSymbols.ChevronRight,
            contentDescription = null,
            tint = TeperaPalette.buttonBrandDark.copy(alpha = 0.35f),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 6.dp)
                .size(18.dp)
                .clearAndSetSemantics {}
        )
    }
}

/** Зелений градієнт основної дії й вибраного сегмента (Figma «Нове в 1.3.0», 1233:508): #27CC74 → #14A657, однаковий в обох темах. */
val TeperaGreenGradient: androidx.compose.ui.graphics.Brush =
    androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF27CC74), Color(0xFF14A657)))

/** Колір вторинних/текстових дій і контурів: м'ятний на темному, глибокий зелений із того ж градієнта на світлому (контраст ≥ 4.5:1 на білому). */
val TeperaActionAccent: Color
    @Composable get() = if (LocalTeperaColors.current.isDark) Color(0xFF5FD99A) else Color(0xFF0B7A40)

enum class TeperaButtonSize(val height: Dp, val textSize: TextUnit, val fontWeight: FontWeight) {
    Big(108.dp, 14.sp, FontWeight.Medium),
    Medium(48.dp, 14.sp, FontWeight.Medium),
    /** Кнопки поп-апів (макет 1.3.0, v32/Button S): 40dp, Label Large, ширина за вмістом. */
    Compact(40.dp, 14.sp, FontWeight.Medium),
    Small(32.dp, 12.sp, FontWeight.Normal)
}

/** [Filled] — тональна акцентна дія (M3 filled tonal button): фон #DCF6ED, текст і іконка #006944, повне заокруглення. */
enum class TeperaButtonType { Primary, Secondary, Tertiary, Filled }

/**
 * Кнопка дизайн-системи — Figma "App concept" k6s4prQ9oK9x2uUvzHRghR, node 190:639 (3 розміри x
 * 3 типи x enabled/disabled). Використовувати ЗАМІСТЬ ручного стилювання Material3
 * `Button`/`OutlinedButton`/`TextButton` (сталий запит користувача).
 *
 * - [TeperaButtonSize.Big] (108dp): Primary — суцільний #006944, білий текст, радіус 54dp
 *   (disabled — фон #003926); Secondary — рамка 1dp #003926, радіус 24dp. Tertiary у Big макет не
 *   містить — рендериться як Medium-стиль на висоті Big.
 * - [TeperaButtonSize.Medium] (48dp) / [TeperaButtonSize.Small] (32dp): Primary — білий фон, текст
 *   #006944; Secondary — рамка #003926; Tertiary — лише текст #003926, без фону й рамки. Радіус 24dp.
 * - Disabled — непрозорість 0.5 на всю кнопку (фон, рамку й текст разом, як у макеті), без кліків.
 * - Ширину задає виклик через [modifier] (макет: 163dp за замовчуванням, у рядках — weight(1f)).
 */
@Composable
fun TeperaButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: TeperaButtonSize = TeperaButtonSize.Medium,
    type: TeperaButtonType = TeperaButtonType.Primary,
    enabled: Boolean = true,
    contentColorOverride: Color? = null, // для темних екранів (напр. онбординг дозволів), де тертиарний #003926 не читається
    textSizeOverride: TextUnit? = null,
    lineHeightOverride: TextUnit? = null,
    leadingIcon: ImageVector? = null
) {
    val big = size == TeperaButtonSize.Big
    // Один радіус для всіх розмірів (рішення власника 23.12.2026, Figma «DS · 1.6.8»).
    val shape = RoundedCornerShape(TeperaRadius.control)
    val isDark = LocalTeperaColors.current.isDark

    val background: Color = when (type) {
        TeperaButtonType.Primary -> Color.Transparent // градієнт малюється нижче
        // Темна тема — #DCF6ED 30% (за запитом), світла — як раніше.
        TeperaButtonType.Filled -> if (LocalTeperaColors.current.isDark) Color(0x4DDCF6ED) else TeperaPalette.surfaceBrandLight.copy(alpha = 0.5f)
        else -> Color.Transparent
    }
    val contentColor: Color = when {
        type == TeperaButtonType.Primary -> Color.White
        type == TeperaButtonType.Filled -> TeperaPalette.buttonBrand
        // Макет: вторинна/текстова дія — м'ятний #5FD99A на темному (на світлому лишається темно-зелений для контрасту).
        else -> TeperaActionAccent
    }

    // Без тіней (за прямим запитом користувача — у застосунку їх немає ніде); вимкнення плавне (M3 effects).
    val stateAlpha by animateFloatAsState(if (enabled) 1f else 0.5f, TeperaSpecs.effects(), label = "buttonAlpha")

    Box(
        modifier = modifier
            .heightIn(min = size.height)
            .alpha(stateAlpha)
            .clip(shape)
            .background(background)
            .then(
                if (type == TeperaButtonType.Primary) {
                    Modifier.background(TeperaGreenGradient, shape)
                } else Modifier
            )
            .then(
                if (type == TeperaButtonType.Secondary) {
                    Modifier.border(1.dp, if (isDark) Color.White.copy(alpha = 0.14f) else TeperaActionAccent, shape)
                } else {
                    Modifier
                }
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            // З іконкою ліворуч лівий відступ вдвічі менший (M3: іконка ближче до краю, ніж текст без іконки).
            .padding(start = if (leadingIcon != null) 8.dp else 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, tint = contentColorOverride ?: contentColor, modifier = Modifier.size(18.dp))
            }
            Text(
                text = text,
                color = contentColorOverride ?: contentColor,
                fontSize = textSizeOverride ?: size.textSize,
                lineHeight = lineHeightOverride ?: TextUnit.Unspecified,
                letterSpacing = if (textSizeOverride != null) 0.sp else TextUnit.Unspecified,
                fontWeight = if (type == TeperaButtonType.Primary || size == TeperaButtonSize.Compact) FontWeight.SemiBold else size.fontWeight,
                // Одна строка: текст у кнопці не переноситься (за запитом); задовгий обрізається "…", тож тексти
                // коротші (strings.xml). Раніше було 2 рядки — звідси перенос "Створити ворота".
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Степпер «− N год +» для орієнтиру Online-часу (меню "Відстеження") — замість [HourRangeSlider]
 * за вибором користувача: крок 1 година, кнопки — ті самі [TeperaIconButton] 44dp, значення
 * посередині. На межі відповідна кнопка стає неактивною (видима, але напівпрозора), щоб було
 * зрозуміло, що далі нема куди.
 */
@Composable
fun HourStepper(
    hours: Int,
    onHoursChange: (Int) -> Unit,
    valueLabel: @Composable (Int) -> String,
    decreaseDescription: String,
    increaseDescription: String,
    modifier: Modifier = Modifier,
    minHours: Int = 1,
    maxHours: Int = 8
) {
    val valueText = valueLabel(hours)
    val brand = TeperaPalette.buttonBrandDark
    // Figma node 405:1703 "Орієнтир часу" (оновлено): без зовнішньої капсули — темні круглі кнопки 44dp з боків,
    // посередині світлий чіп (surface-brand-light #DCF6ED) зі значенням 18sp Medium, проміжки 4dp.
    // На межі неактивна кнопка лишається напівпрозорою.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics { stateDescription = valueText },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TeperaIconButton(
            icon = TeperaSymbols.Remove,
            contentDescription = decreaseDescription,
            onClick = { onHoursChange((hours - 1).coerceAtLeast(minHours)) },
            modifier = Modifier.width(44.dp).border(1.dp, TeperaActionAccent.copy(alpha = if (hours > minHours) 0.6f else 0.3f), CircleShape),
            shape = CircleShape,
            containerColor = Color.Transparent,
            contentColor = TeperaActionAccent,
            enabled = hours > minHours,
            height = 44.dp,
            iconSize = 24.dp
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
                .clip(RoundedCornerShape(28.dp))
                // Світла тема — Surface/surface-brand-light з макета (#DCF6ED); surfaceBrandLight тут білий (#FEFEFE).
                // «Світанок» (світлий): білий чіп замість м'ятного (07.11.2026, за запитом власника).
                .background(
                    LocalTeperaColors.current.let {
                        if (it.isDark) TeperaPalette.surfaceBrandLight
                        else if (it.isDawn) Color.White
                        else Color(0xFFDCF6ED)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = TeperaPalette.headlineFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 18.sp,
                    lineHeight = 20.sp
                ),
                color = brand
            )
        }
        TeperaIconButton(
            icon = TeperaSymbols.Add,
            contentDescription = increaseDescription,
            onClick = { onHoursChange((hours + 1).coerceAtMost(maxHours)) },
            modifier = Modifier.width(44.dp).then(
                if (hours < maxHours) Modifier.background(TeperaGreenGradient, CircleShape) else Modifier
            ),
            shape = CircleShape,
            containerColor = if (hours < maxHours) Color.Transparent else TeperaActionAccent,
            contentColor = Color.White,
            enabled = hours < maxHours,
            height = 44.dp,
            iconSize = 24.dp
        )
    }
}

/**
 * Поле часу в стилі Material 3 (OutlinedTextField із лейблом і іконкою годинника) для екранів
 * налаштувань. Поле тільки для читання: тап відкриває [TeperaTimePickerDialog], а не клавіатуру.
 * Рамка темна (#003926, 1dp) і текст 22sp — щоб поле читалось як кнопка-вибір, а не як фон картки.
 */
@Composable
fun TeperaTimeField(
    label: String,
    minute: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var showPicker by remember { mutableStateOf(false) }
    val text = "%02d:%02d".format(minute / 60, minute % 60)
    // Стиль поля "Назва" (TeperaTextField): блок 56dp, радіус 8, заливка inputSurface, підпис 11sp і значення 16sp.
    val fieldShape = RoundedCornerShape(TeperaRadius.control)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(fieldShape)
            .background(TeperaPalette.inputSurface, fieldShape)
            .border(1.dp, TeperaPalette.inputSurface, fieldShape)
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                fontSize = 11.sp,
                lineHeight = 12.sp,
                color = TeperaPalette.textSecondary
            )
            Text(
                text = text,
                fontSize = 16.sp,
                lineHeight = 21.sp,
                color = TeperaPalette.textPrimary
            )
        }
        // Прозорий шар поверх поля перехоплює тап — поле тільки для читання, вибір іде через діалог часу.
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(role = Role.Button) { showPicker = true }
                .semantics { contentDescription = "$label $text" }
        )
    }
    if (showPicker) {
        TeperaTimePickerDialog(
            title = label,
            minuteOfDay = minute,
            onSelected = { onSelected(it); showPicker = false },
            onDismiss = { showPicker = false }
        )
    }
}

/**
 * Іконкова кнопка дизайн-системи (Figma "App concept" k6s4prQ9oK9x2uUvzHRghR: play/pause і
 * "more_time" на картках Home, книга/шестерня в шапці) — висота 44dp, іконка 24dp. Ширину задає
 * виклик через [modifier] (за замовчуванням квадрат 44dp; `Modifier.weight(1f)` для широкої),
 * форму — через [shape] (шапка Home має асиметричні радіуси).
 */
@Composable
fun TeperaIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.width(44.dp),
    shape: Shape = RoundedCornerShape(22.dp),
    containerColor: Color = TeperaPalette.roundButtonSurface,
    contentColor: Color = TeperaPalette.colors.chipContent,
    enabled: Boolean = true,
    height: Dp = 44.dp,
    iconSize: Dp = 24.dp,
    /** Прозорість усієї кнопки в неактивному стані (1f — стан передає сама пара кольорів). */
    disabledAlpha: Float = 0.5f
) {
    val stateAlpha by animateFloatAsState(if (enabled) 1f else disabledAlpha, TeperaSpecs.effects(), label = "iconButtonAlpha")
    Box(
        modifier = modifier
            .height(height)
            .alpha(stateAlpha)
            .clip(shape)
            .background(containerColor)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription, tint = contentColor, modifier = Modifier.size(iconSize))
    }
}

/**
 * Заголовок екрана верхнього рівня (Щоденник, Статистика) — Figma "App concept", node 208:1339:
 * Golos Text Medium 27sp, line-height 1.1, letter-spacing 0.027, #003926; контейнер висотою 60,
 * padding зліва 24 / справа 16, під статус-баром.
 */
@Composable
fun TeperaScreenTitle(title: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(
        modifier = modifier
            .statusBarsPadding()
            .fillMaxWidth()
            .height(60.dp)
            .padding(start = 24.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            // Вага: дія праворуч (напр. календар у Щоденнику) притискається до краю.
            modifier = Modifier.weight(1f).semantics { heading() },
            color = TeperaPalette.buttonBrandDark,
            fontFamily = TeperaPalette.headlineFont,
            fontWeight = FontWeight.Medium,
            fontSize = 27.sp,
            lineHeight = 29.7.sp,
            letterSpacing = 0.027.sp
        )
        trailing()
    }
}

/**
 * Поле пошуку (M3 "search bar" у виконанні застосунку): пігулка 56dp зі скляним фоном, лупа ліворуч, поле вводу,
 * кнопка "очистити" з'являється лише коли щось введено. Клавіатура з дією "Пошук" (закриває клавіатуру).
 *
 * **Активний режим** (M3 "expanded search"): коли поле в фокусі або в ньому є запит, викликач ховає решту екрана й
 * показує лише видачу під полем — [onFocusChange] повідомляє про фокус, [active] переключає лупу на кнопку
 * "назад", яка очищає запит і закриває пошук (те саме робить системна "назад"). Фільтрацію робить викликач.
 */
@Composable
fun TeperaSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onFocusChange: (Boolean) -> Unit = {},
    hazeState: HazeState? = null
) {
    // Матове скло під полем, коли список проїжджає під ним: непрозора підкладка кольору теми ховає чіткий
    // оригінал, поверх — розмиті рядки (джерела — [hazeState]) і напівпрозора заливка поля.
    val isDark = TeperaPalette.colors.isDark
    val backdrop = TeperaPalette.colors.backgroundTop ?: MaterialTheme.colorScheme.background
    val fill = when {
        isDark -> Color.White.copy(alpha = 0.10f)
        hazeState != null -> TeperaPalette.cardActive.copy(alpha = 0.65f)
        else -> TeperaPalette.cardActive
    }
    val blur = if (hazeState == null) Modifier else Modifier.hazeEffect(
        state = hazeState,
        style = HazeStyle(
            backgroundColor = backdrop,
            tint = null,
            blurRadius = 24.dp,
            noiseFactor = 0f,
            // Де розмиття недоступне (старі Android) — майже непрозора підкладка, щоб текст не проглядав.
            fallbackTint = HazeTint(backdrop.copy(alpha = 0.95f))
        )
    )
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focusSink = remember { androidx.compose.ui.focus.FocusRequester() }
    val closeSearch: () -> Unit = {
        onQueryChange("")
        keyboardController?.hide()
        // clearFocus() одразу повертав фокус у єдине текстове поле (на P9/Android 8: focus=false, через ~30 мс знову
        // true) — пошук лишався активним і з'являлась клавіатура. Явно віддаємо фокус нейтральному контейнеру.
        focusSink.requestFocus()
    }
    androidx.activity.compose.BackHandler(enabled = active) { closeSearch() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .focusRequester(focusSink)
            .focusable()
            .clip(RoundedCornerShape(28.dp))
            // Білий, як картки (cardActive): у світлій темі — білий, у темній — колір карток, а не сірий inputSurface.
            // Темна тема (за рішенням власника): білий 10% замість кольору карток.
            .then(blur)
            .background(fill)
            .padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (active) {
            TeperaIconButton(
                icon = TeperaSymbols.ArrowBack,
                contentDescription = stringResource(R.string.nav_back),
                onClick = closeSearch,
                modifier = Modifier.width(40.dp),
                shape = CircleShape,
                containerColor = Color.Transparent,
                contentColor = TeperaPalette.buttonBrandDark,
                height = 40.dp,
                iconSize = 24.dp
            )
        } else {
            Icon(TeperaSymbols.Search, contentDescription = null, tint = TeperaPalette.buttonBrandDark.copy(alpha = 0.75f))
        }
        androidx.compose.foundation.text.BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .weight(1f)
                .onFocusChanged { onFocusChange(it.isFocused) },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = TeperaPalette.buttonBrandDark),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(TeperaPalette.buttonBrand),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { focusManager.clearFocus() }),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TeperaPalette.buttonBrandDark.copy(alpha = 0.6f)
                        )
                    }
                    inner()
                }
            }
        )
        if (query.isNotEmpty()) {
            TeperaIconButton(
                icon = TeperaSymbols.Close,
                contentDescription = stringResource(R.string.search_clear),
                onClick = { onQueryChange("") },
                modifier = Modifier.width(40.dp),
                shape = CircleShape,
                containerColor = Color.Transparent,
                contentColor = TeperaPalette.buttonBrandDark,
                height = 40.dp,
                iconSize = 20.dp
            )
        }
    }
}

/**
 * Тихий вихід з усього ланцюжка онбордингу — за прямим запитом користувача. Кожен екран
 * онбордингу кладе цей контрол у правий верхній кут (поверх, не всередині вертикально
 * центрованої колонки контенту — інакше позиція "гуляла" б разом із центруванням різних екранів).
 * Приглушений колір і відсутність рамки/заливки — це не рівноцінна дія з "Продовжити"/"Пропустити"
 * конкретного кроку, а рідко потрібна втеча, тому візуально тихіша за решту кнопок.
 */
@Composable
fun OnboardingSkipAllButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.onboarding_skip_all),
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(12.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
}

/** Кількість кроків онбордингу в індикаторі прогресу: Welcome → Категорії → Оцінка → Орієнтир → Затримка → Дозволи. */
const val ONBOARDING_STEP_COUNT = 6

/**
 * Верхній рядок кроку онбордингу за Figma "App concept" (Onb/Progress, node 564:8635): "N/6", сегменти прогресу
 * й тихе "Пропустити все" праворуч. Висота 48dp — контент кроку має починатися нижче (padding top ≥ 48dp).
 */
@Composable
fun OnboardingTopBar(step: Int, onSkipAll: () -> Unit, modifier: Modifier = Modifier) {
    // Дизайн-система v3.1 (I18b): кольори з colorScheme, поле екрана 16dp, «N/6» — labelLarge (14/20 Medium).
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = TeperaSpacing.screenHorizontal, end = TeperaSpacing.xs)
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$step/$ONBOARDING_STEP_COUNT",
            color = scheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.clearAndSetSemantics {
                contentDescription = "$step / $ONBOARDING_STEP_COUNT"
            }
        )
        Row(
            modifier = Modifier.padding(start = 12.dp).weight(1f),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            repeat(ONBOARDING_STEP_COUNT) { index ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(100.dp))
                        .background(if (index < step) scheme.primary else scheme.outlineVariant)
                )
            }
        }
        OnboardingSkipAllButton(onClick = onSkipAll)
    }
}

/**
 * Заголовок екрана онбордингу по центру. Дизайн-система v3.1 (I18b): `headlineLarge` (Onboarding/Title, 32/40 Medium)
 * кольору `primary` (text/brand-dark → primary). Раніше — Golos Medium 27sp, #003926.
 */
@Composable
fun TeperaOnboardingTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.semantics { heading() },
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.headlineLarge,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center
    )
}

/**
 * Єдина картка застосунку (M3 "Filled" без тіні у фірмовому "скляному" виконанні): білий 80%,
 * радіус 16 (M3 large), внутрішній відступ 16 і проміжок 12 між блоками — крок 4/8dp за M3.
 * Заголовок — M3 titleMedium (16sp/24sp Medium, tracking 0.15) шрифтом застосунку, необов'язковий
 * підзаголовок — bodySmall приглушеним кольором. Вміст — колонка, тож блоки самі отримують проміжок.
 *
 * Єдиний стандарт карток: один компонент, два варіанти ([TeperaCardVariant]), проміжок між блоками завжди 12,
 * одна рамка [TeperaPalette.cardBorder]. Зовнішніх відступів картка не має — їх задає екран
 * (`TeperaSpacing.screenHorizontal` з боків, `TeperaSpacing.betweenCards` між картками).
 * [containerColor]/[borderColor] — лише для карток із власною тонуванням (напр. `NextHourCard`).
 */
@Composable
fun TeperaCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    variant: TeperaCardVariant = TeperaCardVariant.Standard,
    containerColor: Color? = null,
    borderColor: Color? = null,
    /** Проміжок між заголовком/підзаголовком і вмістом (принцип близькості: заголовок ближче до свого вмісту). */
    headerGap: Dp = TeperaSpacing.cardGroups,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(variant.radius)
    val border = borderColor ?: TeperaPalette.cardBorder
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerColor ?: TeperaPalette.cardSurface)
            .then(if (border != null) Modifier.border(1.dp, border, shape) else Modifier)
            .padding(variant.padding),
        verticalArrangement = Arrangement.spacedBy(TeperaSpacing.cardGroups)
    ) {
        if (title != null || subtitle != null) {
            Column(verticalArrangement = Arrangement.spacedBy(headerGap)) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    title?.let {
                        Text(
                            text = it,
                            modifier = Modifier.semantics { heading() },
                            color = TeperaPalette.buttonBrandDark,
                            fontFamily = TeperaPalette.headlineFont,
                            fontWeight = FontWeight.Medium,
                            fontSize = 16.sp,
                            lineHeight = 24.sp,
                            letterSpacing = 0.15.sp
                        )
                    }
                    subtitle?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = TeperaPalette.buttonBrandDark.copy(alpha = 0.7f)
                        )
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(TeperaSpacing.cardGroups)
                ) { content() }
            }
        } else {
            content()
        }
    }
}

/**
 * Єдиний чіп "підпис значення" (M3 assist chip у фірмовому виконанні) — Figma "App concept",
 * node 408:2185 (темна тема)/407:1882 (світла): фон+рамка [TeperaPalette.labelChipFill]/
 * [TeperaPalette.labelChipBorder], 16dp заокруглення (клипить у пігулку на висоті компонента),
 * текст — [TeperaPalette.textPrimary] (не брендовий зелений — Figma показує нейтральний
 * text/primary в обох варіантах підпису й значення, без двотонової схеми). Компактний розмір —
 * буквальний Golos Text Regular 12sp/lh 1.3 з Figma (Body 2); некомпактний (14sp) зберігає раніше
 * підібрану вагу Medium/SemiBold — ці два вузли Figma показують лише компактний варіант. Групування
 * відступів теж з Figma: крапка+підпис — gap 4dp, ця група до значення — gap 8dp. Без значення —
 * просто чіп-підпис. Лише відображення (не натискається) — для дій є [TeperaButton].
 */
@Composable
fun TeperaChip(
    label: String,
    modifier: Modifier = Modifier,
    value: String? = null,
    compact: Boolean = false, // 24dp заввишки, 12sp — для щільних списків (напр. значення в легенді картки дня)
    leading: (@Composable () -> Unit)? = null // необов'язковий елемент перед підписом (напр. кольорова крапка сегмента)
) {
    val labelStyle = androidx.compose.ui.text.TextStyle(
        fontFamily = TeperaPalette.headlineFont,
        fontWeight = if (compact) FontWeight.Normal else FontWeight.Medium,
        fontSize = if (compact) 12.sp else 14.sp,
        lineHeight = if (compact) 16.sp else 20.sp,
        letterSpacing = 0.1.sp
    )
    val shape = RoundedCornerShape(16.dp)
    val textColor = TeperaPalette.textPrimary
    Row(
        modifier = modifier
            .heightIn(min = if (compact) 24.dp else 32.dp)
            .clip(shape)
            .background(TeperaPalette.labelChipFill)
            .border(1.dp, TeperaPalette.labelChipBorder, shape)
            .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 4.dp else 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            leading?.invoke()
            Text(label, style = labelStyle, color = textColor, maxLines = 1)
        }
        value?.let {
            Text(it, style = if (compact) labelStyle else labelStyle.copy(fontWeight = FontWeight.SemiBold), color = textColor, maxLines = 1)
        }
    }
}

/**
 * Єдиний вигляд короткого пояснювального тексту (підказка під рядком/перемикачем, тіло
 * неруйнівного діалогу) — контурна ⓘ 16dp + bodySmall тим самим приглушеним кольором, що вже
 * використовує підзаголовок [TeperaCard] (`buttonBrandDark@70%`), замість дефолтного сірого
 * Material-кольору без іконки. Іконка вирівняна по першому рядку тексту, не по центру всього
 * блоку — інакше "пливе" вгору при двох і більше рядках.
 */
@Composable
fun TeperaHint(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            TeperaSymbols.Info,
            contentDescription = null,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp),
            tint = TeperaPalette.buttonBrandDark.copy(alpha = 0.7f)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = TeperaPalette.buttonBrandDark.copy(alpha = 0.7f)
        )
    }
}

/**
 * Кнопка ⓘ: пояснення до налаштування — у попапі, а не текстом під рядком. Ставиться в `trailing` рядка перед перемикачем.
 */
@Composable
fun TeperaInfoButton(title: String, text: String, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    androidx.compose.material3.IconButton(onClick = { open = true }, modifier = modifier.size(40.dp)) {
        Icon(
            TeperaSymbols.Info,
            contentDescription = title,
            modifier = Modifier.size(20.dp),
            tint = TeperaPalette.buttonBrandDark.copy(alpha = 0.7f)
        )
    }
    if (open) {
        TeperaDialog(
            onDismissRequest = { open = false },
            confirmText = stringResource(R.string.v3_dialog_close),
            onConfirm = { open = false },
            title = title,
            text = text
        )
    }
}

/**
 * Підсумок одним тональним блоком (замість двох окремих плиток, з яких одна на "Сьогодні" розтягувалась на
 * всю ширину майже порожньою): факти в рядок, розділені тонкою лінією; значення — першим і великим (28sp), підпис
 * під ним дрібніше — "число, а потім що це". Один факт займає блок зліва, без штучного розтягування.
 */
@Composable
fun TeperaStatsBar(stats: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    androidx.compose.ui.layout.Layout(
        modifier = modifier
            .fillMaxWidth()
            // Без тла, текст #003926 (за запитом користувача) — факти лежать прямо на градієнті сторінки.
            .padding(horizontal = 8.dp, vertical = 4.dp),
        content = {
            stats.forEachIndexed { index, (label, value) ->
                if (index > 0) {
                    Box(
                        Modifier
                            .padding(horizontal = 16.dp)
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(TeperaPalette.buttonBrandDark.copy(alpha = 0.25f))
                    )
                }
                StatsBarColumn(label = label, value = value)
            }
        }
    ) { measurables, constraints ->
        // Діти чергуються: факт, розділювач, факт, ... Колонки ділять ширину порівну, але жодна не стає вужчою
        // за своє найдовше слово (minIntrinsicWidth) — інакше на вузьких екранах (Sony XZ1 Compact, 360dp)
        // підпис "Розблокувань учора" рвався посеред слова. Різницю віддають ширші за потребу колонки.
        val columns = measurables.filterIndexed { i, _ -> i % 2 == 0 }
        val dividers = measurables.filterIndexed { i, _ -> i % 2 == 1 }
        val dividerWidths = dividers.map { it.maxIntrinsicWidth(0) }
        val available = (constraints.maxWidth - dividerWidths.sum()).coerceAtLeast(0)
        val widths = statsBarColumnWidths(columns.map { it.minIntrinsicWidth(Int.MAX_VALUE) }, available)
        val placedColumns = columns.mapIndexed { i, m ->
            m.measure(androidx.compose.ui.unit.Constraints.fixedWidth(widths[i]))
        }
        // Top: значення різних фактів стоять на одному рівні, навіть коли підпис одного займає кілька рядків.
        val height = placedColumns.maxOfOrNull { it.height } ?: 0
        val placedDividers = dividers.mapIndexed { i, m ->
            m.measure(androidx.compose.ui.unit.Constraints.fixed(dividerWidths[i], height))
        }
        layout(constraints.maxWidth, height) {
            var x = 0
            placedColumns.forEachIndexed { i, column ->
                column.placeRelative(x, 0)
                x += column.width
                placedDividers.getOrNull(i)?.let { divider ->
                    divider.placeRelative(x, 0)
                    x += divider.width
                }
            }
        }
    }
}

/**
 * Ширини колонок [TeperaStatsBar]: порівну, але не менше за [minWidths] (найдовше слово колонки). Якщо мінімуми
 * разом не вміщаються в [available] — просто порівну (рвати слово тоді неминуче, хай хоч рівномірно).
 */
internal fun statsBarColumnWidths(minWidths: List<Int>, available: Int): List<Int> {
    val n = minWidths.size
    if (n == 0) return emptyList()
    if (minWidths.sum() > available) return List(n) { available / n }
    val widths = IntArray(n)
    val fixed = BooleanArray(n)
    var remaining = available
    var flexible = n
    // Колонки, яким рівної частки замало, отримують свій мінімум; решта ділить залишок — повторюємо, доки
    // рівна частка залишку не стане достатньою для всіх, що лишились.
    while (true) {
        val share = remaining / flexible
        var changed = false
        for (i in 0 until n) {
            if (!fixed[i] && minWidths[i] > share) {
                widths[i] = minWidths[i]
                fixed[i] = true
                remaining -= minWidths[i]
                flexible--
                changed = true
            }
        }
        if (!changed || flexible == 0) break
    }
    if (flexible > 0) {
        val share = remaining / flexible
        for (i in 0 until n) if (!fixed[i]) widths[i] = share
    }
    return widths.toList()
}

@Composable
private fun StatsBarColumn(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = value,
            color = TeperaPalette.buttonBrandDark,
            fontFamily = TeperaPalette.headlineFont,
            fontWeight = FontWeight.Medium,
            fontSize = 28.sp,
            lineHeight = 32.sp,
            maxLines = 1
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TeperaPalette.buttonBrandDark
        )
    }
}

/**
 * Єдиний діалог застосунку (M3 basic dialog у фірмовому виконанні) — ЗАМІСТЬ `AlertDialog` з дефолтною
 * лілово-сірою поверхнею. Контейнер: тональний [TeperaPalette.surfaceBrandLight] (#DCF6ED, на ньому біла
 * Primary-кнопка дизайн-системи читається), радіус 28 (M3 extraLarge), відступ 24, проміжок 16.
 * Заголовок — Golos Medium 22/28 #003926, текст — M3 bodyMedium #003926 @85%. Дії — в один рядок на всю
 * ширину: [dismissText] — Secondary (рамка), [confirmText] — Primary; без [dismissText] (інформаційний
 * діалог) — одна широка Primary-кнопка. Кнопки — лише [TeperaButton], без ручного стилювання.
 * [content] — довільне тіло (поля, списки) під [text].
 */
@Composable
fun TeperaDialog(
    onDismissRequest: () -> Unit,
    confirmText: String,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    text: String? = null,
    dismissText: String? = null,
    onDismiss: () -> Unit = onDismissRequest,
    confirmEnabled: Boolean = true,
    /** Тип кнопки «відмова». За замовчуванням контурна; для вибору «так/ні» з однаковою вагою (згода) — [TeperaButtonType.Primary]. */
    dismissType: TeperaButtonType = TeperaButtonType.Secondary,
    /** Власний блок дій замість стандартного ряду кнопок (напр. рівні за шириною «так/ні» у згоді). */
    actions: (@Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit)? = null,
    content: (@Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit)? = null
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismissRequest,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        // Лист знизу (Figma 1268:152, PlanSheet): притиснутий до низу вікна, затемнення 45%.
        val dialogWindow = (androidx.compose.ui.platform.LocalView.current.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
        androidx.compose.runtime.SideEffect {
            dialogWindow?.setGravity(android.view.Gravity.BOTTOM)
            dialogWindow?.setDimAmount(0.45f)
        }
        // Вікно діалогу скидає LocalContext на Activity — повертаємо вибрану мову застосунку.
        com.serkodesign.tepera.util.ProvideAppLocale {
        // Відступ 8dp від країв екрана (знизу — над навігаційною панеллю й клавіатурою), радіус 24, «ручка» 32×4.
        Column(
            modifier = modifier
                // Широке вікно: лист не ширший за 560dp й по центру.
                .fillMaxWidth()
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(8.dp)
                .clip(RoundedCornerShape(TeperaRadius.panel))
                .background(TeperaPalette.dialogSurface)
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(bottom = 8.dp)
                    .size(width = 32.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(TeperaPalette.buttonBrandDark.copy(alpha = 0.3f))
            )
            title?.let {
                Text(
                    text = it,
                    modifier = Modifier.semantics { heading() },
                    color = TeperaPalette.buttonBrandDark,
                    fontFamily = TeperaPalette.headlineFont,
                    fontWeight = FontWeight.Medium,
                    fontSize = 22.sp,
                    lineHeight = 28.sp
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                text?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TeperaPalette.buttonBrandDark.copy(alpha = 0.85f)
                    )
                }
                content?.invoke(this)
            }
            if (actions != null) {
                actions()
                return@Column
            }
            // Лист (Figma 1268:152): кнопки на всю ширину стовпчиком — основна зверху, відмова текстовою під нею, проміжок 8dp.
            Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TeperaButton(
                    text = confirmText,
                    onClick = onConfirm,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = confirmEnabled,
                    size = TeperaButtonSize.Medium
                )
                if (dismissText != null) {
                    TeperaButton(
                        text = dismissText,
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        size = TeperaButtonSize.Medium,
                        type = if (dismissType == TeperaButtonType.Secondary) TeperaButtonType.Tertiary else dismissType
                    )
                }
            }
        }
        }
    }
}

/**
 * Висота, яку плаваюча "таблетка" нижнього навбару перекриває знизу екрана: сама таблетка (62dp) + відступи (8+8) +
 * системна навігаційна панель + запас 16dp. Раніше скрізь стояло фіксоване 100dp, і на пристроях з високою
 * 3-кнопковою панеллю (Huawei P9) нижні елементи залишались під таблеткою — WCAG 2.4.11 (Focus Not Obscured).
 */
@Composable
fun bottomNavClearance(): Dp = if (LocalNavRail.current) 24.dp else
    66.dp + 16.dp + androidx.compose.foundation.layout.WindowInsets.navigationBars
        .asPaddingValues().calculateBottomPadding() + 24.dp

/** Зелений вибраних елементів у темній темі — той самий, що трек увімкненого перемикача (замість м'ятного primary). */
val TeperaSelectedGreen = Color(0xFF1FB866)

/** Радіокнопка: у темній темі вибраний стан зелений (як у кнопок), у світлій — стандартні кольори теми. */
@Composable
fun teperaRadioColors(): androidx.compose.material3.RadioButtonColors =
    if (LocalTeperaColors.current.isDark) androidx.compose.material3.RadioButtonDefaults.colors(selectedColor = TeperaSelectedGreen)
    else androidx.compose.material3.RadioButtonDefaults.colors()

/** true, коли навігація — бічна панель (широке вікно): екрани не резервують місце під нижню «таблетку». */
val LocalNavRail = androidx.compose.runtime.compositionLocalOf { false }

/** Межа «середнього» класу розміру вікна (WindowSizeClass.Medium): від неї — бічна панель і широкі макети. */
val MediumWindowWidth = 600.dp
