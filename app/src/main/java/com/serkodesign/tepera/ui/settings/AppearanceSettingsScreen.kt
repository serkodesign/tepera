package com.serkodesign.tepera.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serkodesign.tepera.BuildConfig
import com.serkodesign.tepera.R
import com.serkodesign.tepera.ui.theme.DebugClock
import com.serkodesign.tepera.ui.theme.GlassScreenHeader
import com.serkodesign.tepera.ui.theme.PillSegmentedControl
import com.serkodesign.tepera.ui.theme.TeperaButton
import com.serkodesign.tepera.ui.theme.TeperaButtonType
import com.serkodesign.tepera.ui.theme.TeperaCard
import com.serkodesign.tepera.ui.theme.TeperaPalette
import com.serkodesign.tepera.util.MoodStore
import com.serkodesign.tepera.util.ThemeStore

/** «Оформлення»: тема, настрій і додаткові анімації. */
@Composable
fun AppearanceSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    Scaffold(containerColor = Color.Transparent) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            GlassScreenHeader(title = stringResource(R.string.settings_general_section), onBack = onBack)
            // verticalScroll: без нього нижні картки виходять за межі екрана й лишаються недосяжними для дотику.
            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Тема — Системна / Світла / Темна / За часом (ThemeStore). Вимикається одним прапорем (THEME_CHOICE_ENABLED).
                if (ThemeStore.THEME_CHOICE_ENABLED) {
                    TeperaCard(title = stringResource(R.string.settings_theme_action)) {
                        PillSegmentedControl(
                            options = listOf(
                                ThemeStore.Mode.SYSTEM to stringResource(R.string.settings_theme_system),
                                ThemeStore.Mode.LIGHT to stringResource(R.string.settings_theme_light),
                                ThemeStore.Mode.DARK to stringResource(R.string.settings_theme_dark)
                            ) + (if (ThemeStore.TIME_THEME_ENABLED) listOf(ThemeStore.Mode.TIME to stringResource(R.string.settings_theme_time)) else emptyList()),
                            selected = ThemeStore.current(),
                            onSelect = { ThemeStore.set(context, it) }
                        )
                        if (ThemeStore.current() == ThemeStore.Mode.TIME) {
                            Text(
                                stringResource(R.string.settings_theme_time_hint),
                                color = TeperaPalette.textSecondary, fontSize = 14.sp, lineHeight = 20.sp
                            )
                            // Півкуля визначає, коли в році вечір настає раніше (взимку); без геолокації.
                            Text(
                                stringResource(R.string.settings_hemisphere_label),
                                color = TeperaPalette.textPrimary, fontSize = 14.sp, lineHeight = 20.sp,
                                fontWeight = FontWeight.Medium
                            )
                            PillSegmentedControl(
                                options = listOf(
                                    ThemeStore.Hemisphere.NORTH to stringResource(R.string.settings_hemisphere_north),
                                    ThemeStore.Hemisphere.SOUTH to stringResource(R.string.settings_hemisphere_south)
                                ),
                                selected = ThemeStore.hemisphere(),
                                onSelect = { ThemeStore.setHemisphere(context, it) }
                            )
                        }
                    }
                }
                // ТИМЧАСОВО (лише debug): повзунок години, щоб побачити тему «За часом» у будь-яку пору доби.
                if (BuildConfig.DEBUG && ThemeStore.TIME_THEME_ENABLED) {
                    val debugMinute = DebugClock.override.value
                    val shown = debugMinute ?: java.time.LocalTime.now().let { it.hour * 60 + it.minute }
                    TeperaCard(title = stringResource(R.string.settings_debug_clock_title)) {
                        Text(
                            String.format(java.util.Locale.ROOT, "%02d:%02d", shown / 60, shown % 60) +
                                if (debugMinute == null) " · " + stringResource(R.string.settings_debug_clock_real) else "",
                            color = TeperaPalette.textPrimary, fontSize = 20.sp, lineHeight = 28.sp
                        )
                        androidx.compose.material3.Slider(
                            value = shown.toFloat(),
                            onValueChange = { DebugClock.override.value = it.toInt().coerceIn(0, 1439) },
                            valueRange = 0f..1439f
                        )
                        TeperaButton(
                            text = stringResource(R.string.settings_debug_clock_reset),
                            onClick = { DebugClock.override.value = null },
                            type = TeperaButtonType.Secondary,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                // Настрій — Поточний / Світанок (MoodStore): новий стиль поряд зі старим, незалежно від теми вище.
                if (MoodStore.DAWN_MOOD_ENABLED) TeperaCard(title = stringResource(R.string.settings_mood_title)) {
                    PillSegmentedControl(
                        options = listOf(
                            MoodStore.Mood.CLASSIC to stringResource(R.string.settings_mood_classic),
                            MoodStore.Mood.DAWN to stringResource(R.string.settings_mood_dawn)
                        ),
                        selected = MoodStore.current(),
                        onSelect = { MoodStore.set(context, it) }
                    )
                }
                ExtraAnimationsToggle()
            }
        }
    }
}
