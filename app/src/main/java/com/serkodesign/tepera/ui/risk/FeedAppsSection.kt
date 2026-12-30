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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.serkodesign.tepera.R
import com.serkodesign.tepera.ui.theme.M3Chevron
import com.serkodesign.tepera.ui.theme.M3GroupLabel
import com.serkodesign.tepera.ui.theme.M3ListGroup
import com.serkodesign.tepera.ui.theme.TeperaSpacing

private val ICON_SIZE = 32.dp
/** Іконки перекривають одна одну на 20% ширини, тож проміжок від'ємний. */
private val ICON_GAP = -(ICON_SIZE * 0.2f)
private val ROW_HEIGHT = 60.dp
private const val MAX_BADGE_SCALE = 1.3f

/**
 * Розділ «Застосунки-стрічки»: заголовок над карткою, як у «Годин скролінгу», а в картці самі іконки обраних по 32dp. Скільки
 * влізло в ширину, стільки й показуємо, решта — плашка «+N» (вона сама займає місце однієї іконки). Праворуч напис
 * [actionLabel] із шевроном. Уся картка — одна кнопка, що веде до вибору й налаштувань стрічок ([onClick]).
 */
@Composable
internal fun FeedAppsSection(
    title: String,
    packages: List<String>,
    actionLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Іконки без підписів: TalkBack каже, скільки застосунків обрано.
    val selectedLabel = pluralStringResource(R.plurals.v3_feeds_selected_count, packages.size, packages.size)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(HomeHeaderGap)) {
        // Дозволяємо перенос після дефіса: з великим шрифтом назва інакше рветься посеред слова.
        M3GroupLabel(title.replace("-", "-\u200B"), top = 0.dp, bottom = 0.dp)
        M3ListGroup {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = ROW_HEIGHT)
                    .clickable(role = Role.Button, onClick = onClick)
                    .padding(horizontal = TeperaSpacing.m),
                horizontalArrangement = Arrangement.spacedBy(TeperaSpacing.s),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.weight(1f).heightIn(min = ICON_SIZE).clearAndSetSemantics { contentDescription = selectedLabel },
                    contentAlignment = Alignment.CenterStart
                ) { FeedIcons(packages) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        actionLabel, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                    )
                    M3Chevron()
                }
            }
        }
    }
}

@Composable
private fun FeedIcons(packages: List<String>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Вужче за одну іконку (дуже великий шрифт у вузькій колонці) плашка обрізала б число, тож не малюємо нічого.
        if (maxWidth < ICON_SIZE) return@BoxWithConstraints
        // Скільки 32dp-плиток із проміжками влізає в ширину.
        val capacity = ((maxWidth + ICON_GAP) / (ICON_SIZE + ICON_GAP)).toInt().coerceAtLeast(1)
        val showAll = packages.size <= capacity
        val shown = if (showAll) packages.size else (capacity - 1).coerceAtLeast(0)
        // Окремий шар — щоб [cutout] вирізав лише сусідню іконку, а не картку під нею.
        Row(
            Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen },
            horizontalArrangement = Arrangement.spacedBy(ICON_GAP), verticalAlignment = Alignment.CenterVertically
        ) {
            packages.take(shown).forEach { FeedAppIcon(it) }
            if (!showAll) {
                // Коло сталого розміру, тож число росте разом зі шрифтом лише до 130%: далі двозначне обрізалося б.
                val style = MaterialTheme.typography.labelMedium
                val scale = LocalDensity.current.fontScale
                val fontSize = style.fontSize * (minOf(scale, MAX_BADGE_SCALE) / scale)
                Box(
                    Modifier.size(ICON_SIZE).cutout().clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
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
        Modifier.size(ICON_SIZE).cutout().clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) Image(bitmap, contentDescription = null, modifier = Modifier.size(ICON_SIZE).clip(CircleShape))
    }
}

/** Прозорий обідок 2dp довкола іконки: без нього дві білі іконки, що перекриваються, злились би в одну пляму. */
private fun Modifier.cutout(): Modifier = drawBehind {
    drawCircle(Color.Black, radius = size.minDimension / 2 + TeperaSpacing.xxs.toPx(), blendMode = BlendMode.Clear)
}
