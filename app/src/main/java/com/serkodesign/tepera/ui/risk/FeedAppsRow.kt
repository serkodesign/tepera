package com.serkodesign.tepera.ui.risk

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.serkodesign.tepera.ui.theme.M3Chevron
import com.serkodesign.tepera.ui.theme.TeperaSpacing

private val ICON_SIZE = 32.dp
private val ICON_GAP = 6.dp

/**
 * Рядок «Застосунки-стрічки: обрано N» з іконками обраних застосунків по 32dp під заголовком. Скільки іконок влізло в
 * ширину картки — стільки й показуємо, решта — плашка «+N» (вона сама займає місце однієї іконки).
 */
@Composable
internal fun FeedAppsRow(title: String, action: String, packages: List<String>, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Слово перед шевроном: всередині не лише список, а й налаштування. З великим шрифтом воно переходить під назву.
            FlowRow(
                Modifier.weight(1f).padding(end = TeperaSpacing.xs),
                horizontalArrangement = Arrangement.SpaceBetween, itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(end = TeperaSpacing.s)
                )
                Text(action, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            M3Chevron()
        }
        if (packages.isNotEmpty()) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val perSlot = ICON_SIZE + ICON_GAP
                // Скільки 32dp-плиток із проміжками влізає в ширину.
                val capacity = ((maxWidth + ICON_GAP) / perSlot).toInt().coerceAtLeast(1)
                val showAll = packages.size <= capacity
                val shown = if (showAll) packages.size else (capacity - 1).coerceAtLeast(0)
                Row(horizontalArrangement = Arrangement.spacedBy(ICON_GAP), verticalAlignment = Alignment.CenterVertically) {
                    packages.take(shown).forEach { FeedAppIcon(it) }
                    if (!showAll) {
                        Box(
                            Modifier.size(ICON_SIZE).clip(CircleShape).background(if (com.serkodesign.tepera.ui.theme.LocalTeperaColors.current.isDark) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceContainerHighest),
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
