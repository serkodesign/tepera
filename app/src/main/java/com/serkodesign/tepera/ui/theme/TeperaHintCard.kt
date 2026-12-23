package com.serkodesign.tepera.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Картка-підказка (тур, «Як користуватись», «Потрібен доступ», «Увімкни службу»): має виділятись серед звичайних карток,
 * які всі скляні з нейтральною рамкою. Тому: акцентна заливка теми (~18%) й акцентна рамка. Колір береться з `primary`
 * теми, тож у світлій і темній темах він свій. Без іконки (рішення власника), заголовок 18sp.
 *
 * Кнопки займають усю ширину картки: кожна в [actions] має отримати `Modifier.weight(1f)`.
 */
@Composable
fun TeperaHintCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    val accent = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(TeperaRadius.panel)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(accent.copy(alpha = 0.18f))
            .border(1.dp, accent.copy(alpha = 0.65f), shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 24.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.semantics { heading() }
        )
        Text(text = body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (actions != null) {
            // Разом із кроком колонки (8dp) від тексту до кнопок 20dp (TeperaSpacing.xl).
            Row(Modifier.fillMaxWidth().padding(top = TeperaSpacing.m), horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
        }
    }
}
