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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.serkodesign.tepera.R
import com.serkodesign.tepera.ui.theme.LocalTeperaColors
import com.serkodesign.tepera.ui.theme.M3GroupLabel
import com.serkodesign.tepera.ui.theme.M3ListGroup
import com.serkodesign.tepera.ui.theme.TeperaIconButton
import com.serkodesign.tepera.ui.theme.TeperaIcons
import com.serkodesign.tepera.ui.theme.TeperaSpacing

private val ICON_SIZE = 32.dp
private val ICON_GAP = 6.dp
private val SETTINGS_SIZE = 44.dp
private const val MAX_BADGE_SCALE = 1.3f

/**
 * Розділ «Застосунки-стрічки»: заголовок над карткою, як у «Годин скролінгу», а в картці самі іконки обраних по 32dp. Скільки
 * влізло в ширину, стільки й показуємо, решта — плашка «+N» (вона сама займає місце однієї іконки). Тап по іконках веде до
 * вибору застосунків ([onClick]), шестерня праворуч — одразу до налаштувань ([onSettings]).
 */
@Composable
internal fun FeedAppsSection(
    title: String,
    packages: List<String>,
    settingsLabel: String,
    onClick: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Іконки без підписів: TalkBack каже, скільки застосунків обрано.
    val selectedLabel = pluralStringResource(R.plurals.v3_feeds_selected_count, packages.size, packages.size)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(HomeHeaderGap)) {
        // Дозволяємо перенос після дефіса: з великим шрифтом назва інакше рветься посеред слова.
        M3GroupLabel(title.replace("-", "-\u200B"), top = 0.dp, bottom = 0.dp)
        M3ListGroup {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = SETTINGS_SIZE + TeperaSpacing.s * 2)
                        .clickable(role = Role.Button, onClick = onClick)
                        .semantics { contentDescription = selectedLabel }
                        .padding(start = TeperaSpacing.m, end = TeperaSpacing.s),
                    contentAlignment = Alignment.CenterStart
                ) { FeedIcons(packages) }
                TeperaIconButton(
                    icon = TeperaIcons.Settings,
                    contentDescription = settingsLabel,
                    onClick = onSettings,
                    modifier = Modifier.padding(end = TeperaSpacing.m).width(SETTINGS_SIZE)
                )
            }
        }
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
                // Коло сталого розміру, тож число росте разом зі шрифтом лише до 130%: далі двозначне обрізалося б.
                val style = MaterialTheme.typography.labelMedium
                val scale = LocalDensity.current.fontScale
                val fontSize = style.fontSize * (minOf(scale, MAX_BADGE_SCALE) / scale)
                Box(
                    Modifier.size(ICON_SIZE).clip(CircleShape).background(
                        if (LocalTeperaColors.current.isDark) Color.White.copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceContainerHighest
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "+${packages.size - shown}", style = style, fontSize = fontSize,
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
