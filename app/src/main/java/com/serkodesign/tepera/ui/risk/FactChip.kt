package com.serkodesign.tepera.ui.risk

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.serkodesign.tepera.ui.theme.LocalTeperaColors

/**
 * «Значення в чіпсі + підпис»: рядки «Сьогодні вже було» й картки годин скролінгу. Чіп стоїть першим (значення в рядках
 * стають в одну колонку), компактний (24dp), без контуру й неклікабельний — це факт, а не дія; тап належить
 * усьому рядку чи картці.
 */
@Composable
internal fun FactChip(label: String, value: String, modifier: Modifier = Modifier) {
    // Темна тема — білий 15%, світла — чорний 10% (рішення власника): білий на світлій картці був би невидимим.
    val fill = if (LocalTeperaColors.current.isDark) Color.White.copy(alpha = 0.15f) else Color.Black.copy(alpha = 0.10f)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.heightIn(min = 24.dp).clip(CircleShape).background(fill).padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
        }
        // Довгий підпис (назви застосунків) переноситься у свій стовпчик, чіп лишається цілим.
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
