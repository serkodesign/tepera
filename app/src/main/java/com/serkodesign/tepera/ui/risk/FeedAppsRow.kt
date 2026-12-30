package com.serkodesign.tepera.ui.risk

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.serkodesign.tepera.ui.theme.LocalTeperaColors
import com.serkodesign.tepera.ui.theme.TeperaIconButton
import com.serkodesign.tepera.ui.theme.TeperaIcons
import com.serkodesign.tepera.ui.theme.TeperaSpacing

private val ICON_SIZE = 32.dp
private val ICON_GAP = 6.dp
private val SETTINGS_SIZE = 44.dp

/**
 * Картка «Застосунки-стрічки»: назва, під нею іконки обраних по 32dp. Скільки влізло в ширину, стільки й показуємо, решта —
 * плашка «+N» (вона сама займає місце однієї іконки). Тап по картці веде до вибору застосунків ([onClick]), шестерня вгорі
 * праворуч — одразу до налаштувань ([onSettings]).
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
    Box(modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = TeperaSpacing.m, vertical = TeperaSpacing.s),
            verticalArrangement = Arrangement.spacedBy(TeperaSpacing.s)
        ) {
            // Рядок назви заввишки з шестерню, що лежить поверх нього: вона окрема кнопка, а не частина тапу по картці.
            Box(Modifier.fillMaxWidth().heightIn(min = SETTINGS_SIZE).padding(end = SETTINGS_SIZE + TeperaSpacing.s), contentAlignment = Alignment.CenterStart) {
                // Дозволяємо перенос після дефіса: з великим шрифтом назва інакше рветься посеред слова.
                Text(title.replace("-", "-\u200B"), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            }
            if (packages.isNotEmpty()) FeedIcons(packages)
        }
        TeperaIconButton(
            icon = TeperaIcons.Settings,
            contentDescription = settingsLabel,
            onClick = onSettings,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = TeperaSpacing.s, end = TeperaSpacing.m).width(SETTINGS_SIZE)
        )
    }
}

@Composable
private fun FeedIcons(packages: List<String>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Скільки 32dp-плиток із проміжками влізає в ширину.
        val capacity = ((maxWidth + ICON_GAP) / (ICON_SIZE + ICON_GAP)).toInt().coerceAtLeast(1)
        val showAll = packages.size <= capacity
        val shown = if (showAll) packages.size else (capacity - 1).coerceAtLeast(0)
        Row(horizontalArrangement = Arrangement.spacedBy(ICON_GAP), verticalAlignment = Alignment.CenterVertically) {
            packages.take(shown).forEach { FeedAppIcon(it) }
            if (!showAll) {
                Box(
                    Modifier.size(ICON_SIZE).clip(CircleShape).background(
                        if (LocalTeperaColors.current.isDark) Color.White.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceContainerHighest
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "+${packages.size - shown}", style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1
                    )
                }
            }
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
