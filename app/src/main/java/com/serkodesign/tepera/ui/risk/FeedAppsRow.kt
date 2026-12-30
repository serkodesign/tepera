package com.serkodesign.tepera.ui.risk

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.serkodesign.tepera.R
import com.serkodesign.tepera.ui.theme.LocalTeperaColors
import com.serkodesign.tepera.ui.theme.TeperaIconButton
import com.serkodesign.tepera.ui.theme.TeperaIcons
import com.serkodesign.tepera.ui.theme.TeperaSpacing

private val ICON_SIZE = 32.dp
private val ICON_OVERLAP = 8.dp
private val ICON_RING = 2.dp
private val SETTINGS_SIZE = 44.dp
private val DIVIDER_WIDTH = 1.dp
private const val STACK_SIZE = 3

/**
 * Картка «Застосунки-стрічки» в один рядок (Figma «WIP · Картка стрічок», варіант 3): стос перших [STACK_SIZE] іконок, назва й
 * скільки обрано — веде до вибору застосунків ([onClick]); кнопка-шестерня праворуч — одразу до налаштувань ([onSettings]).
 * На вузькому екрані чи з великим шрифтом іконок менше (аж до жодної), щоб назва лишалась в одному рядку.
 */
@Composable
internal fun FeedAppsRow(
    title: String,
    packages: List<String>,
    settingsLabel: String,
    onClick: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val titleStyle = MaterialTheme.typography.bodyLarge
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val titleWidth = remember(title, titleStyle, density) { with(density) { measurer.measure(title, titleStyle, maxLines = 1).size.width.toDp() } }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // Місце для назви без іконок: ширина мінус поля тексту, розділювач і кнопка з полями.
        val textSpace = maxWidth - TeperaSpacing.m * 4 - DIVIDER_WIDTH - SETTINGS_SIZE
        val shown = (minOf(STACK_SIZE, packages.size) downTo 1).firstOrNull { count ->
            titleWidth + TeperaSpacing.m + ICON_SIZE + (ICON_SIZE - ICON_OVERLAP) * (count - 1) <= textSpace
        } ?: 0
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = TeperaSpacing.m, vertical = TeperaSpacing.s),
                horizontalArrangement = Arrangement.spacedBy(TeperaSpacing.m),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (shown > 0) FeedIconStack(packages.take(shown))
                Column(Modifier.weight(1f)) {
                    // Дозволяємо перенос після дефіса: з великим шрифтом назва інакше рветься посеред слова.
                    Text(title.replace("-", "-\u200B"), style = titleStyle, color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        stringResource(R.string.v3_home_feeds_count_format, packages.size),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            VerticalDivider(
                Modifier.fillMaxHeight().padding(vertical = TeperaSpacing.m),
                thickness = DIVIDER_WIDTH,
                color = if (LocalTeperaColors.current.isDark) Color.White.copy(alpha = 0.15f) else MaterialTheme.colorScheme.outlineVariant
            )
            TeperaIconButton(
                icon = TeperaIcons.Settings,
                contentDescription = settingsLabel,
                onClick = onSettings,
                modifier = Modifier.padding(horizontal = TeperaSpacing.m).width(SETTINGS_SIZE)
            )
        }
    }
}

/** Іконки внахлест. Проміжок між ними вирізано до тла картки: вона напівпрозора, тож обвідка суцільним кольором була б помітна. */
@Composable
private fun FeedIconStack(packages: List<String>) {
    Row(
        Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
        horizontalArrangement = Arrangement.spacedBy(-ICON_OVERLAP)
    ) {
        packages.forEach { name ->
            Box(
                Modifier.drawBehind {
                    drawCircle(Color.Black, radius = size.minDimension / 2 + ICON_RING.toPx(), blendMode = BlendMode.Clear)
                }
            ) { FeedAppIcon(name) }
        }
    }
}

@Composable
private fun FeedAppIcon(packageName: String) {
    val context = LocalContext.current
    val bitmap = remember(packageName) {
        runCatching { context.packageManager.getApplicationIcon(packageName).toBitmap(96, 96).asImageBitmap() }.getOrNull()
    }
    Box(
        Modifier.size(ICON_SIZE).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) Image(bitmap, contentDescription = null, modifier = Modifier.size(ICON_SIZE).clip(CircleShape))
    }
}
